package filmcamera.watched;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import filmcamera.FilmCamera;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmType;
import filmcamera.net.ModPayloads.WatchedBeginPayload;
import filmcamera.net.ModPayloads;
import filmcamera.net.ModPayloads.WatchedBusyPayload;
import filmcamera.net.ModPayloads.WatchedChunkPayload;
import filmcamera.net.ModPayloads.WatchedRequestPayload;
import filmcamera.net.UploadGuard;
import filmcamera.photo.PhotoDeveloper;
import filmcamera.photo.PhotoImages;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.platform.Platform;
import filmcamera.shot.ShotService;

/**
 * Watched pictures on the server: now and then, for each player, picks a hidden spot ({@link Viewpoints}), asks the
 * player's game to take a picture from there, and keeps what comes back, developed and aged, in {@link WatchedData}.
 *
 * <p>An upload is taken only against a live permit: the one request this player was sent, in the dimension they were
 * in, not yet used and not expired. The photo id is made here, never by the client. Server thread only.
 */
public final class WatchedShots {
	/** How long the player's game has to answer a request, in ticks. */
	public static final int PERMIT_TICKS = 100;
	static final int JOIN_GRACE_TICKS = 5 * 60 * 20;
	static final int RETRY_TICKS = 60 * 20;
	private static final int TICKS_PER_MINUTE = 60 * 20;

	/** One window picture in this many chances to take one (indoors, a window in view, the last one not a window). */
	static final int WINDOW_ONE_IN = 4;

	private record Permit(UUID requestId, ResourceKey<Level> dimension, Vec3 pos, int untilTick, boolean window) {
	}

	private static final class State {
		int joinedTick;
		int nextAttemptTick;
		Permit permit;
		/** The last picture kept of this player was taken through a window: the next one won't be. */
		boolean lastWasWindow;
		/** The player's game has turned watched pictures off: they aren't asked again until they next join. */
		boolean declined;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** Watched uploads' own assemblers, apart from camera shots'; a few a minute at most. */
	private static final ShotService UPLOADS = new ShotService(new UploadGuard(0, 6));
	private static final RandomSource RANDOM = RandomSource.create();

	/** How many times a player's game has answered busy; read by tests. */
	public static int busyAnswersForTests;
	private static Boolean testWindowDraw;
	private static int testJoinGrace = -1, testMinTicks = -1, testMaxTicks = -1, testRetryTicks = -1;

	private WatchedShots() {
	}

	public static void register() {
		Platform platform = Platform.get();
		platform.receive(WatchedBusyPayload.TYPE, (payload, player) -> busy(player, payload.requestId()));
		platform.receive(ModPayloads.WatchedDeclinedPayload.TYPE, (payload, player) -> declined(player, payload.requestId()));
		platform.receive(WatchedBeginPayload.TYPE, (payload, player) ->
			begin(player, payload.requestId(), payload.totalChunks(), payload.totalBytes()));
		platform.receive(WatchedChunkPayload.TYPE, (payload, player) ->
			UPLOADS.chunk(player.getUUID(), payload.requestId(), payload.index(), payload.data())
				.ifPresent(png -> complete(player, payload.requestId(), () -> PhotoImages.decodePng(png))));
		platform.onServerTickEnd(WatchedShots::tick);
		platform.onPlayerLeft(WatchedShots::left);
		platform.onServerStopping(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				left(player);
			}
			STATES.clear();
		});
	}

	/**
	 * The player left: drop their request and upload in flight, and keep how much more play is owed until their next
	 * picture, so short sessions add up.
	 */
	public static void left(ServerPlayer player) {
		State state = STATES.remove(player.getUUID());
		UPLOADS.disconnect(player.getUUID());
		if (state != null) {
			MinecraftServer server = player.level().getServer();
			WatchedData.get(server).setTicksToNext(player.getUUID(), Math.max(0, state.nextAttemptTick - server.getTickCount()));
		}
	}

	private static void tick(MinecraftServer server) {
		UPLOADS.tick(System.currentTimeMillis());
		int now = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!Platform.get().canSend(player, WatchedRequestPayload.TYPE)) {
				continue;
			}
			attempt(player, now, WatchedShots::pickSpot)
				.ifPresent(request -> Platform.get().send(player, request));
		}
	}

	/**
	 * Decides whether to ask this player for a picture now, and if so where from, recording the permit.
	 *
	 * @param picker finds the spot; {@link Viewpoints} in the game, a stand-in in tests
	 * @return the request to send, or empty if none is due or allowed
	 */
	public static Optional<WatchedRequestPayload> attempt(ServerPlayer player, int now, Function<ServerPlayer, Optional<WatchedSpot>> picker) {
		if (!FilmCamera.config().watchedPhotos) {
			return Optional.empty();
		}
		State state = state(player, now);
		if (state.declined) {
			return Optional.empty();
		}
		if (state.permit != null) {
			if (now <= state.permit.untilTick()) {
				return Optional.empty();
			}
			state.permit = null; // never answered: the next one comes at its time
		}
		if (player.isSpectator() || player.isDeadOrDying() || player.isSleeping() || player.isPassenger() || player.isFallFlying()
			|| player.hasEffect(MobEffects.BLINDNESS) || player.hasEffect(MobEffects.DARKNESS)) {
			return Optional.empty();
		}
		if (now - state.joinedTick < joinGrace() || now < state.nextAttemptTick) {
			return Optional.empty();
		}
		MinecraftServer server = player.level().getServer();
		if (WatchedData.get(server).isFull(player.getUUID(), dimension(player.level().dimension()))
			|| !filmcamera.photo.ServerPhotos.hasRoom(server)) {
			return Optional.empty();
		}
		Optional<WatchedSpot> spot = picker.apply(player);
		if (spot.isEmpty()) {
			state.nextAttemptTick = now + retryTicks();
			return Optional.empty();
		}
		UUID requestId = UUID.randomUUID();
		Vec3 pos = spot.get().pos();
		boolean window = spot.get().window();
		state.permit = new Permit(requestId, player.level().dimension(), pos, now + PERMIT_TICKS, window);
		state.nextAttemptTick = now + interval();
		return Optional.of(new WatchedRequestPayload(requestId, pos, window));
	}

	/** What came of asking for a picture at once ({@link #requestNow}). */
	public enum Now { SENT, OFF, CANT_RECEIVE, NOT_NOW, FULL, NO_SPOT }

	/**
	 * Asks this player's game for a picture straight away, skipping the timer and the time since joining (a development
	 * aid). Everything else still holds: the player's state, the light, the full list, finding a spot.
	 */
	public static Now requestNow(ServerPlayer player) {
		if (!FilmCamera.config().watchedPhotos) {
			return Now.OFF;
		}
		if (!Platform.get().canSend(player, WatchedRequestPayload.TYPE)) {
			return Now.CANT_RECEIVE;
		}
		if (player.isSpectator() || player.isDeadOrDying() || player.isSleeping() || player.isPassenger() || player.isFallFlying()
			|| player.hasEffect(MobEffects.BLINDNESS) || player.hasEffect(MobEffects.DARKNESS)) {
			return Now.NOT_NOW;
		}
		MinecraftServer server = player.level().getServer();
		if (WatchedData.get(server).isFull(player.getUUID(), dimension(player.level().dimension()))) {
			return Now.FULL;
		}
		int now = server.getTickCount();
		makeDueForTests(player, now);
		Optional<WatchedRequestPayload> request = attempt(player, now, WatchedShots::pickSpot);
		request.ifPresent(r -> Platform.get().send(player, r));
		return request.isPresent() ? Now.SENT : Now.NO_SPOT;
	}

	/**
	 * Through a window now and then: indoors, the last picture not a window picture, and one draw in
	 * {@link #WINDOW_ONE_IN}; otherwise, or with no window in view, an ordinary hidden spot.
	 */
	private static Optional<WatchedSpot> pickSpot(ServerPlayer player) {
		Viewpoints.World world = Viewpoints.of((ServerLevel) player.level());
		State state = STATES.get(player.getUUID());
		boolean lastWasWindow = state != null && state.lastWasWindow;
		boolean draw = testWindowDraw != null ? testWindowDraw : RANDOM.nextInt(WINDOW_ONE_IN) == 0;
		if (!lastWasWindow && draw && WindowViewpoints.indoors(world, player.position())) {
			Optional<Vec3> window = WindowViewpoints.pick(world, player.position(), RANDOM);
			if (window.isPresent()) {
				return Optional.of(new WatchedSpot(window.get(), true));
			}
		}
		return Viewpoints.pick(world, player.position(), player.getYRot(), RANDOM).map(pos -> new WatchedSpot(pos, false));
	}

	/** The player's game has watched pictures turned off: forget the request and don't ask them again this visit. */
	public static void declined(ServerPlayer player, UUID requestId) {
		State state = STATES.get(player.getUUID());
		if (state == null || state.permit == null || !state.permit.requestId().equals(requestId)) {
			return;
		}
		state.permit = null;
		state.declined = true;
	}

	/** The player's game can't take it now: forget the request and ask again in a minute. */
	public static void busy(ServerPlayer player, UUID requestId) {
		State state = STATES.get(player.getUUID());
		if (state == null || state.permit == null || !state.permit.requestId().equals(requestId)) {
			return;
		}
		state.permit = null;
		state.nextAttemptTick = player.level().getServer().getTickCount() + retryTicks();
		busyAnswersForTests++;
	}

	/** Starts an upload for this player's live request. False (and nothing started) otherwise. */
	public static boolean begin(ServerPlayer player, UUID requestId, int totalChunks, int totalBytes) {
		return livePermit(player, requestId).isPresent()
			&& UPLOADS.begin(player.getUUID(), requestId, totalChunks, totalBytes, System.currentTimeMillis(), 1);
	}

	/**
	 * Takes a finished upload against this player's live request, using the permit up. The picture is saved under a
	 * fresh id and developed aged; once developed it is kept for the player in the permit's dimension.
	 *
	 * @return the new photo's id, or empty if there was no live permit for this request
	 */
	public static Optional<UUID> complete(ServerPlayer player, UUID requestId, int[] pixels) {
		return complete(player, requestId, () -> pixels);
	}

	/** As above; the pixels are made, and the picture saved and developed, in the background. */
	private static Optional<UUID> complete(ServerPlayer player, UUID requestId, Supplier<int[]> pixels) {
		Optional<Permit> permit = livePermit(player, requestId);
		if (permit.isEmpty()) {
			return Optional.empty();
		}
		STATES.get(player.getUUID()).permit = null;
		MinecraftServer server = player.level().getServer();
		PhotoStore store = ServerPhotos.get(server);
		UUID id = UUID.randomUUID();
		UUID playerId = player.getUUID();
		long takenAt = player.level().getGameTime();
		String dimension = dimension(permit.get().dimension());
		Vec3 pos = permit.get().pos();
		boolean window = permit.get().window();
		PhotoDeveloper developer = ServerPhotos.developer(server);
		// One that can't be saved isn't developed either, and is forgotten below.
		developer.save(store, id, pixels, e -> FilmCamera.LOGGER.warn("Couldn't save a watched picture", e));
		developer.develop(store, List.of(id), FilmLook.forType(FilmType.COLOR), true, (frame, result) ->
			server.execute(() -> {
				if (result != PhotoStore.DevelopResult.DEVELOPED) {
					store.delete(frame);
					return;
				}
				var picture = new WaitingPictures.Picture(frame, takenAt, dimension, pos.x, pos.y, pos.z);
				WatchedData.get(server).add(playerId, picture).forEach(store::delete);
				State kept = STATES.get(playerId); // gone if they have left since: nothing to remember then
				if (kept != null) {
					kept.lastWasWindow = window;
				}
			}));
		return Optional.of(id);
	}

	private static Optional<Permit> livePermit(ServerPlayer player, UUID requestId) {
		State state = STATES.get(player.getUUID());
		if (state == null || state.permit == null) {
			return Optional.empty();
		}
		Permit permit = state.permit;
		int now = player.level().getServer().getTickCount();
		boolean live = permit.requestId().equals(requestId) && now <= permit.untilTick()
			&& player.level().dimension().equals(permit.dimension());
		return live ? Optional.of(permit) : Optional.empty();
	}

	private static State state(ServerPlayer player, int now) {
		return STATES.computeIfAbsent(player.getUUID(), id -> {
			State state = new State();
			state.joinedTick = now;
			int owed = WatchedData.get(player.level().getServer()).ticksToNext(id).orElseGet(WatchedShots::interval);
			state.nextAttemptTick = now + owed;
			return state;
		});
	}

	static String dimension(ResourceKey<Level> key) {
		return key.identifier().toString();
	}

	private static int interval() {
		int min = testMinTicks >= 0 ? testMinTicks : FilmCamera.config().watchedMinMinutes * TICKS_PER_MINUTE;
		int max = testMaxTicks >= 0 ? testMaxTicks : FilmCamera.config().watchedMaxMinutes * TICKS_PER_MINUTE;
		return min + (max > min ? RANDOM.nextInt(max - min + 1) : 0);
	}

	private static int joinGrace() {
		return testJoinGrace >= 0 ? testJoinGrace : JOIN_GRACE_TICKS;
	}

	private static int retryTicks() {
		return testRetryTicks >= 0 ? testRetryTicks : RETRY_TICKS;
	}

	// --- For tests ---

	/** The real picker, window pictures and all. */
	public static Optional<WatchedSpot> pickSpotForTests(ServerPlayer player) {
		return pickSpot(player);
	}

	/** The window draw: {@code TRUE} always passes, {@code FALSE} never, {@code null} back to one in {@link #WINDOW_ONE_IN}. */
	public static void setWindowDrawForTests(Boolean always) {
		testWindowDraw = always;
	}

	/** How many ticks until this player's next attempt (making their state if there is none). */
	public static int ticksToNextAttemptForTests(ServerPlayer player, int now) {
		return state(player, now).nextAttemptTick - now;
	}

	/** Records a permit for this player in their current dimension, as if a request had been sent. */
	public static void permitForTests(ServerPlayer player, UUID requestId, Vec3 pos, int untilTick) {
		state(player, player.level().getServer().getTickCount()).permit =
			new Permit(requestId, player.level().dimension(), pos, untilTick, false);
	}

	/** Makes a request due for this player now: joined long ago, the next attempt now, no permit out. */
	public static void makeDueForTests(ServerPlayer player, int now) {
		State state = state(player, now);
		state.joinedTick = now - JOIN_GRACE_TICKS - 1;
		state.nextAttemptTick = now;
		state.permit = null;
	}

	/**
	 * Shortens the timings (in ticks), and makes every player's next attempt come within the new interval. A negative
	 * value goes back to the default.
	 */
	public static void setTimingForTests(int joinGrace, int minTicks, int maxTicks, int retryTicks) {
		testJoinGrace = joinGrace;
		testMinTicks = minTicks;
		testMaxTicks = maxTicks;
		testRetryTicks = retryTicks;
		for (State state : STATES.values()) {
			state.nextAttemptTick = Math.min(state.nextAttemptTick, state.joinedTick + Math.max(0, minTicks));
		}
	}
}
