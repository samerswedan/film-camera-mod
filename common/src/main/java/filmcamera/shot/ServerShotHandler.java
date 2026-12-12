package filmcamera.shot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;


import filmcamera.FilmCamera;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads;
import filmcamera.net.ModPayloads.ShotBeginPayload;
import filmcamera.net.ModPayloads.ShotChunkPayload;
import filmcamera.net.UploadGuard;
import filmcamera.photo.PhotoImages;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.platform.Platform;
import filmcamera.tripod.TripodService;

/** Receives shot uploads and records finished shots on the roll in the player's camera. */
public final class ServerShotHandler {
	/** The shots players take themselves. */
	private static Uploads shots;
	/**
	 * Self-timers' shots, apart from their owners' own: one ran out on its own time, so a shot in hand just before or after
	 * neither holds it back nor replaces it. The timer's permission (TripodService) allows one each.
	 */
	private static Uploads timerShots;

	/** Uploads in flight, one per player, and the tripod each is for, if any, as its ShotBeginPayload said. */
	private record Uploads(ShotService service, Map<UUID, Optional<BlockPos>> tripods) {
		Uploads(UploadGuard guard) {
			this(new ShotService(guard), new HashMap<>());
		}

		ShotService.Begin start(ServerPlayer player, ShotBeginPayload payload, int shotsLeft) {
			ShotService.Begin begin = service.start(player.getUUID(), payload.shotId(), payload.totalChunks(), payload.totalBytes(),
				System.currentTimeMillis(), shotsLeft);
			if (begin == ShotService.Begin.STARTED) {
				tripods.put(player.getUUID(), payload.tripod());
			}
			return begin;
		}

		/** Adds a chunk to the upload it belongs to, if that is one of these, and records the shot once it is whole. */
		void chunk(ServerPlayer player, ShotChunkPayload payload) {
			service.chunk(player.getUUID(), payload.shotId(), payload.index(), payload.data()).ifPresent(png ->
				complete(player, () -> PhotoImages.decodePng(png), tripods.getOrDefault(player.getUUID(), Optional.empty())));
		}

		void forget(UUID player) {
			service.disconnect(player);
			tripods.remove(player);
		}
	}

	private ServerShotHandler() {
	}

	/** Matches the client's film advance (CameraState.ADVANCE_DELAY_MILLIS ≈ 7 ticks). */
	private static final int ADVANCE_DELAY_TICKS = 7;

	/** {@code at} is where the advance sounds: a tripod's lens, or empty for the player's own camera. */
	private record PendingAdvance(UUID player, int dueTick, Optional<Vec3> at, SoundEvent sound) {
	}

	private static final List<PendingAdvance> PENDING_ADVANCES = new ArrayList<>();

	private static void advanceFilm(MinecraftServer server) {
		if (PENDING_ADVANCES.isEmpty()) {
			return;
		}
		int now = server.getTickCount();
		PENDING_ADVANCES.removeIf(advance -> {
			if (advance.dueTick() > now) {
				return false;
			}
			ServerPlayer player = server.getPlayerList().getPlayer(advance.player());
			if (player != null && advance.at().isPresent()) {
				Vec3 at = advance.at().get();
				player.level().playSound(player, at.x, at.y, at.z, advance.sound(), SoundSource.BLOCKS, 1.0F, 1.0F);
			} else if (player != null) {
				player.level().playSound(player, player.getX(), player.getY(), player.getZ(), advance.sound(), SoundSource.PLAYERS, 1.0F, 1.0F);
				player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			}
			return true;
		});
	}

	public static void register() {
		shots = new Uploads(new UploadGuard(FilmCamera.config().shotCooldownMillis, FilmCamera.config().maxUploadsPerMinute));
		timerShots = new Uploads(new UploadGuard(0, FilmCamera.config().maxUploadsPerMinute));

		Platform.get().receive(ShotBeginPayload.TYPE, (payload, player) -> {
			int shotsLeft = ShotTarget.resolve(player, payload.tripod())
				.flatMap(target -> CameraItem.loadedFilm(target.camera())).map(FilmRollContents::shotsLeft).orElse(0);
			if (!ServerPhotos.hasRoom(player.level().getServer())) {
				Platform.get().send(player, new ModPayloads.ShotRefusedPayload(true));
				return;
			}
			boolean timer = payload.tripod().isPresent() && TripodService.hasPermit(player, payload.tripod().get());
			ShotService.Begin begin = (timer ? timerShots : shots).start(player, payload, shotsLeft);
			if (begin == ShotService.Begin.TOO_MANY) {
				// The server's limit on shots a minute, not the camera's own cooldown: say so, so it isn't a mystery.
				player.sendOverlayMessage(Component.translatable("filmcamera.shot.too_many"));
			} else if (begin.tellsThePlayer()) {
				Platform.get().send(player, new ModPayloads.ShotRefusedPayload(false));
			}
		});

		Platform.get().receive(ShotChunkPayload.TYPE, (payload, player) -> {
			// Only the one with this shot's id takes it.
			shots.chunk(player, payload);
			timerShots.chunk(player, payload);
		});

		Platform.get().onServerTickEnd(server -> {
			shots.service().tick(System.currentTimeMillis());
			timerShots.service().tick(System.currentTimeMillis());
			advanceFilm(server);
		});
		Platform.get().onPlayerLeft(left -> {
			shots.forget(left.getUUID());
			timerShots.forget(left.getUUID());
		});
	}

	/**
	 * Records a finished shot if the player still holds a camera with room on its roll. The frame id is
	 * made here, never taken from the client: the client's shot id only matches chunks to an upload, so a
	 * modified client can't overwrite another player's photo file.
	 *
	 * @return the new frame's id, or empty if nothing was recorded
	 */
	public static Optional<UUID> complete(ServerPlayer player, int[] pixels) {
		return complete(player, pixels, Optional.empty());
	}

	/** As {@link #complete(ServerPlayer, int[])}, for the camera on the tripod at {@code tripod} if one is given. */
	public static Optional<UUID> complete(ServerPlayer player, int[] pixels, Optional<BlockPos> tripod) {
		return complete(player, () -> pixels, tripod);
	}

	/**
	 * The name written beside a frame: the player's in multiplayer (a server, or a world open to LAN), so a print says
	 * who took it; nothing in single player, where every photo is the player's own.
	 */
	static String photographerName(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		return server.isDedicatedServer() || server.isPublished() ? player.getPlainTextName() : "";
	}

	/** As above; the pixels are made, and the photo saved, in the background. */
	private static Optional<UUID> complete(ServerPlayer player, Supplier<int[]> pixels, Optional<BlockPos> tripod) {
		// A self-timer's shot: its shutter already went when the timer ran out, and nobody is at the camera to wind it on.
		boolean timerShot = tripod.isPresent() && TripodService.hasPermit(player, tripod.get());
		Optional<ShotTarget> target = ShotTarget.resolve(player, tripod);
		Optional<FilmRollContents> film = target.flatMap(t -> CameraItem.loadedFilm(t.camera()));
		if (target.isEmpty() || film.isEmpty() || film.get().isFull()) {
			// The shutter was heard, so say the picture didn't make it: the camera left the hand or the tripod, or the
			// roll filled, while it was on its way.
			player.sendOverlayMessage(Component.translatable("filmcamera.shot.lost"));
			return Optional.empty();
		}
		ItemStack camera = target.get().camera();
		UUID frameId = UUID.randomUUID();
		MinecraftServer server = player.level().getServer();
		ServerPhotos.developer(server).save(ServerPhotos.get(server), frameId, pixels,
			e -> FilmCamera.LOGGER.error("A photo {} took couldn't be saved; its frame {} will be blank", player.getPlainTextName(), frameId, e));
		camera.set(ModComponents.LOADED_FILM, film.get().withFrame(frameId, photographerName(player)));
		target.get().changed();
		int due = player.level().getServer().getTickCount() + ADVANCE_DELAY_TICKS;
		if (timerShot) {
			TripodService.permitUsed(player, tripod.get());
			return Optional.of(frameId);
		}
		SoundEvent shutter = CameraItem.shutterSound(camera);
		if (target.get().tripod().isPresent()) {
			// Looking through a tripod: its shutter is heard at the tripod, by everyone (the shooter's game didn't play it),
			// and the film advance too, everyone but the shooter, whose game plays it as they wind on.
			Vec3 lens = target.get().lens();
			player.level().playSound(null, lens.x, lens.y, lens.z, shutter, SoundSource.BLOCKS, 1.0F, 1.0F);
			PENDING_ADVANCES.add(new PendingAdvance(player.getUUID(), due, Optional.of(lens), CameraItem.advanceSound(camera)));
			return Optional.of(frameId);
		}
		// The shooter already heard the shutter the instant they clicked (client side); everyone else hears
		// it now, and the film advance a moment later, with a winding motion of the camera hand.
		player.level().playSound(player, player.getX(), player.getY(), player.getZ(), shutter, SoundSource.PLAYERS, 1.0F, 1.0F);
		PENDING_ADVANCES.add(new PendingAdvance(player.getUUID(), due, Optional.empty(), CameraItem.advanceSound(camera)));
		return Optional.of(frameId);
	}
}
