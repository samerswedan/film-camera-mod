package filmcamera.shot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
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
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.platform.Platform;

/** Receives shot uploads and records finished shots on the roll in the player's camera. */
public final class ServerShotHandler {
	private static ShotService service;

	private ServerShotHandler() {
	}

	/** Matches the client's film advance (CameraState.ADVANCE_DELAY_MILLIS ≈ 7 ticks). */
	private static final int ADVANCE_DELAY_TICKS = 7;

	/** {@code at} is where the advance sounds: a tripod's lens, or empty for the player's own camera. */
	private record PendingAdvance(UUID player, int dueTick, Optional<Vec3> at, SoundEvent sound) {
	}

	/** The tripod each player's upload in flight is for, if any, as their ShotBeginPayload said. */
	private static final java.util.Map<UUID, Optional<BlockPos>> UPLOAD_TRIPODS = new java.util.HashMap<>();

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
		service = new ShotService(new UploadGuard(FilmCamera.config().shotCooldownMillis, FilmCamera.config().maxUploadsPerMinute));

		Platform.get().receive(ShotBeginPayload.TYPE, (payload, player) -> {
			int shotsLeft = ShotTarget.resolve(player, payload.tripod())
				.flatMap(target -> CameraItem.loadedFilm(target.camera())).map(FilmRollContents::shotsLeft).orElse(0);
			if (!ServerPhotos.hasRoom(player.level().getServer())) {
				Platform.get().send(player, new ModPayloads.ShotRefusedPayload(true));
				return;
			}
			ShotService.Begin begin = service.start(player.getUUID(), payload.shotId(), payload.totalChunks(), payload.totalBytes(),
				System.currentTimeMillis(), shotsLeft);
			if (begin == ShotService.Begin.STARTED) {
				UPLOAD_TRIPODS.put(player.getUUID(), payload.tripod());
			} else if (begin.tellsThePlayer()) {
				Platform.get().send(player, new ModPayloads.ShotRefusedPayload(false));
			}
		});

		Platform.get().receive(ShotChunkPayload.TYPE, (payload, player) -> {
			service.chunk(player.getUUID(), payload.shotId(), payload.index(), payload.data())
				.ifPresent(pixels -> complete(player, pixels, UPLOAD_TRIPODS.getOrDefault(player.getUUID(), Optional.empty())));
		});

		Platform.get().onServerTickEnd(server -> {
			service.tick(System.currentTimeMillis());
			advanceFilm(server);
		});
		Platform.get().onPlayerLeft(left -> {
			service.disconnect(left.getUUID());
			UPLOAD_TRIPODS.remove(left.getUUID());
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
		// A self-timer's shot: its shutter already went when the timer ran out, and nobody is at the camera to wind it on.
		boolean timerShot = tripod.isPresent() && filmcamera.tripod.TripodService.hasPermit(player, tripod.get());
		Optional<ShotTarget> target = ShotTarget.resolve(player, tripod);
		if (target.isEmpty()) {
			return Optional.empty();
		}
		ItemStack camera = target.get().camera();
		Optional<FilmRollContents> film = CameraItem.loadedFilm(camera);
		if (film.isEmpty() || film.get().isFull()) {
			return Optional.empty();
		}
		UUID frameId = UUID.randomUUID();
		ServerPhotos.get(player.level().getServer()).saveRaw(frameId, pixels);
		camera.set(ModComponents.LOADED_FILM, film.get().withFrame(frameId));
		target.get().changed();
		int due = player.level().getServer().getTickCount() + ADVANCE_DELAY_TICKS;
		if (timerShot) {
			filmcamera.tripod.TripodService.permitUsed(player, tripod.get());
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
