package filmcamera.tripod;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.ServerFlash;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.TripodAimPayload;
import filmcamera.net.ModPayloads.TripodFirePayload;
import filmcamera.net.ModPayloads.TripodLeavePayload;
import filmcamera.net.ModPayloads.TripodTimerPayload;
import filmcamera.net.ModPayloads.TripodViewPayload;
import filmcamera.platform.Platform;

/**
 * The server side of tripods: who may look through or shoot with one, aim updates, and the self-timer's shot.
 * A player may use a tripod while standing within {@link #VIEW_RANGE} blocks of it, or once, for a few seconds, after
 * their self-timer on it ran out.
 */
public final class TripodService {
	/** How close a player looking through a tripod must stand to it. */
	public static final double VIEW_RANGE = 6.0;
	/** How close the player who set a self-timer must be when it runs out, for their game to take the shot. */
	public static final double TIMER_RANGE = 48.0;
	/** How long a self-timer's permission to shoot lasts: plenty for the light to show and the upload to start. */
	private static final int PERMIT_TICKS = 100;

	private record Permit(ResourceKey<Level> dimension, BlockPos pos, int untilTick) {
	}

	private static final Map<UUID, Permit> PERMITS = new HashMap<>();

	/** A tripod, wherever it is: its dimension and position. */
	private record TripodKey(ResourceKey<Level> dimension, BlockPos pos) {
	}

	/** Who is looking through each tripod. One player per tripod, and one tripod per player. */
	private static final Map<TripodKey, UUID> VIEWERS = new HashMap<>();
	/** How often, in ticks, viewers who walked off, left or lost the camera are let go of. */
	private static final int PRUNE_TICKS = 10;

	private TripodService() {
	}

	public static void register() {
		Platform.get().receive(TripodAimPayload.TYPE, (payload, player) -> nearbyTripod(player, payload.pos())
			.ifPresent(tripod -> tripod.setAim(payload.yaw(), payload.pitch(), payload.focalMm())));
		Platform.get().receive(TripodTimerPayload.TYPE, (payload, player) -> nearbyTripod(player, payload.pos()).ifPresent(tripod -> {
			if (!tripod.timerRunning()) {
				// No point counting down to a shot that can't be taken: say so now, not when the timer runs out.
				Optional<FilmRollContents> film = CameraItem.loadedFilm(tripod.camera());
				if (film.isEmpty() || film.get().isFull()) {
					player.sendOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"));
					return;
				}
				tripod.startTimer(player.getUUID());
				player.sendOverlayMessage(Component.translatable("filmcamera.tripod.timer_started"));
			}
		}));
		Platform.get().receive(TripodLeavePayload.TYPE, (payload, player) -> release(player, payload.pos()));
		Platform.get().onServerTickEnd(server -> {
			if (server.getTickCount() % PRUNE_TICKS == 0) {
				VIEWERS.entrySet().removeIf(entry -> !stillViewing(server, entry.getKey(), entry.getValue()));
			}
		});
		Platform.get().onPlayerLeft(left -> {
			PERMITS.remove(left.getUUID());
			VIEWERS.values().removeIf(left.getUUID()::equals);
		});
		Platform.get().onServerStopping(server -> VIEWERS.clear());
	}

	/**
	 * Lets {@code player} look through the tripod's camera, starting from its aim and lens, unless someone else is
	 * already looking through it.
	 */
	public static void startViewing(ServerPlayer player, TripodBlockEntity tripod) {
		if (!Platform.get().canSend(player, TripodViewPayload.TYPE)) {
			return;
		}
		if (!tryClaim(player, tripod)) {
			player.sendOverlayMessage(Component.translatable("filmcamera.tripod.in_use"));
			return;
		}
		Platform.get().send(player, new TripodViewPayload(tripod.getBlockPos(), tripod.yaw(), tripod.pitch(), tripod.focalMm()));
	}

	/**
	 * Makes {@code player} the one looking through the tripod, if nobody else is (a viewer who has walked off, left or
	 * lost the camera doesn't count). A player looks through one tripod at a time.
	 *
	 * @return whether the player is now its viewer
	 */
	public static boolean tryClaim(ServerPlayer player, TripodBlockEntity tripod) {
		TripodKey key = new TripodKey(player.level().dimension(), tripod.getBlockPos().immutable());
		UUID current = VIEWERS.get(key);
		if (current != null && !current.equals(player.getUUID()) && stillViewing(player.level().getServer(), key, current)) {
			return false;
		}
		VIEWERS.values().removeIf(player.getUUID()::equals);
		VIEWERS.put(key, player.getUUID());
		return true;
	}

	/** {@code player} stopped looking through the tripod at {@code pos}. */
	public static void release(ServerPlayer player, BlockPos pos) {
		VIEWERS.remove(new TripodKey(player.level().dimension(), pos), player.getUUID());
	}

	/** Whether {@code player} is the one looking through the tripod at {@code pos}. */
	public static boolean isViewer(ServerPlayer player, BlockPos pos) {
		return player.getUUID().equals(VIEWERS.get(new TripodKey(player.level().dimension(), pos)));
	}

	/** Whether the viewer is still online, in that dimension, close by, and the tripod still holds a camera. */
	private static boolean stillViewing(MinecraftServer server, TripodKey key, UUID viewerId) {
		ServerPlayer viewer = server.getPlayerList().getPlayer(viewerId);
		if (viewer == null || !viewer.level().dimension().equals(key.dimension())
			|| !viewer.position().closerThan(Vec3.atCenterOf(key.pos()), VIEW_RANGE)) {
			return false;
		}
		return viewer.level().isLoaded(key.pos()) && viewer.level().getBlockEntity(key.pos()) instanceof TripodBlockEntity tripod
			&& tripod.hasCamera();
	}

	/** Where the tripod's lens is: the top of its head, above the block. */
	public static Vec3 lensPosition(TripodBlockEntity tripod) {
		return Vec3.atBottomCenterOf(tripod.getBlockPos()).add(0, TripodBlockEntity.HEAD_HEIGHT, 0);
	}

	/**
	 * The tripod at {@code pos} with a camera, if the player is the one looking through it and stands close enough: they
	 * alone may aim it, shoot through it, change its flash or start its timer.
	 */
	public static Optional<TripodBlockEntity> nearbyTripod(ServerPlayer player, BlockPos pos) {
		if (!player.level().isLoaded(pos) || !(player.level().getBlockEntity(pos) instanceof TripodBlockEntity tripod) || !tripod.hasCamera()) {
			return Optional.empty();
		}
		if (!isViewer(player, pos)) {
			return Optional.empty();
		}
		return player.position().closerThan(Vec3.atCenterOf(pos), VIEW_RANGE) ? Optional.of(tripod) : Optional.empty();
	}

	/** The tripod at {@code pos}, if the player may shoot with it: standing close, or with a self-timer's permission for it. */
	public static Optional<TripodBlockEntity> usableTripod(ServerPlayer player, BlockPos pos) {
		Optional<TripodBlockEntity> near = nearbyTripod(player, pos);
		if (near.isPresent()) {
			return near;
		}
		Permit permit = PERMITS.get(player.getUUID());
		if (permit == null || !permit.pos().equals(pos) || !permit.dimension().equals(player.level().dimension())
			|| player.level().getServer().getTickCount() > permit.untilTick()) {
			return Optional.empty();
		}
		if (player.level().getBlockEntity(pos) instanceof TripodBlockEntity tripod && tripod.hasCamera()) {
			return Optional.of(tripod);
		}
		return Optional.empty();
	}

	/** Whether {@code player} holds a self-timer's permission for the tripod at {@code pos}: their next shot there is the timer's. */
	public static boolean hasPermit(ServerPlayer player, BlockPos pos) {
		Permit permit = PERMITS.get(player.getUUID());
		return permit != null && permit.pos().equals(pos) && permit.dimension().equals(player.level().dimension())
			&& player.level().getServer().getTickCount() <= permit.untilTick();
	}

	/** A timer shot was recorded: its permission is used up. */
	public static void permitUsed(ServerPlayer player, BlockPos pos) {
		Permit permit = PERMITS.get(player.getUUID());
		if (permit != null && permit.pos().equals(pos)) {
			PERMITS.remove(player.getUUID());
		}
	}

	/**
	 * The self-timer ran out: if the camera has room and the player who set it is close by, fire the flash if it is on
	 * and ask their game to take the frame from the tripod.
	 */
	public static void timerDone(ServerLevel level, TripodBlockEntity tripod, UUID ownerId) {
		MinecraftServer server = level.getServer();
		ServerPlayer owner = ownerId == null ? null : server.getPlayerList().getPlayer(ownerId);
		if (owner == null) {
			return;
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(tripod.camera());
		if (film.isEmpty() || film.get().isFull()) {
			owner.sendOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"));
			return;
		}
		Vec3 lens = lensPosition(tripod);
		if (owner.level() != level || !owner.position().closerThan(lens, TIMER_RANGE)) {
			owner.sendOverlayMessage(Component.translatable("filmcamera.tripod.too_far"));
			return;
		}
		BlockPos pos = tripod.getBlockPos();
		PERMITS.put(owner.getUUID(), new Permit(level.dimension(), pos, server.getTickCount() + PERMIT_TICKS));
		java.util.List<BlockPos> light = ServerFlash.fireForTimer(level, tripod, owner);
		Optional<AttachedFlash> flash = CameraItem.flash(tripod.camera());
		if (flash.isPresent() && flash.get().wantsToFire() && flash.get().charges() == 0) {
			// The flash would have gone off: say why it didn't. The shot still goes ahead, without it.
			owner.sendOverlayMessage(Component.translatable("filmcamera.flash.out_of_power"));
		}
		// The shutter goes as the timer runs out, heard by everyone near the tripod: the sign the photo is being taken.
		level.playSound(null, lens.x, lens.y, lens.z, CameraItem.shutterSound(tripod.camera()), SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!Platform.get().canSend(owner, TripodFirePayload.TYPE)) {
			return;
		}
		Platform.get().send(owner, new TripodFirePayload(pos, tripod.yaw(), tripod.pitch(), tripod.focalMm(), light));
	}
}
