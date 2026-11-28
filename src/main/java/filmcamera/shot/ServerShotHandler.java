package filmcamera.shot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import filmcamera.FilmCamera;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.ShotBeginPayload;
import filmcamera.net.ModPayloads.ShotChunkPayload;
import filmcamera.net.UploadGuard;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModSounds;

/** Receives shot uploads and records finished shots on the roll in the player's camera. */
public final class ServerShotHandler {
	private static ShotService service;

	private ServerShotHandler() {
	}

	/** Matches the client's film advance (CameraState.ADVANCE_DELAY_MILLIS ≈ 7 ticks). */
	private static final int ADVANCE_DELAY_TICKS = 7;

	private record PendingAdvance(UUID player, int dueTick) {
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
			if (player != null) {
				player.level().playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.ADVANCE, SoundSource.PLAYERS, 1.0F, 1.0F);
				player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			}
			return true;
		});
	}

	public static void register() {
		service = new ShotService(new UploadGuard(FilmCamera.config().shotCooldownMillis, FilmCamera.config().maxUploadsPerMinute));

		ServerPlayNetworking.registerGlobalReceiver(ShotBeginPayload.TYPE, (payload, ctx) -> {
			ServerPlayer player = ctx.player();
			int shotsLeft = CameraItem.loadedFilm(player.getMainHandItem()).map(FilmRollContents::shotsLeft).orElse(0);
			service.begin(player.getUUID(), payload.shotId(), payload.totalChunks(), payload.totalBytes(), System.currentTimeMillis(), shotsLeft);
		});

		ServerPlayNetworking.registerGlobalReceiver(ShotChunkPayload.TYPE, (payload, ctx) -> {
			ServerPlayer player = ctx.player();
			service.chunk(player.getUUID(), payload.shotId(), payload.index(), payload.data())
				.ifPresent(pixels -> complete(player, pixels));
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			service.tick(System.currentTimeMillis());
			advanceFilm(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> service.disconnect(handler.getPlayer().getUUID()));
	}

	/**
	 * Records a finished shot if the player still holds a camera with room on its roll. The frame id is
	 * made here, never taken from the client: the client's shot id only matches chunks to an upload, so a
	 * modified client can't overwrite another player's photo file.
	 *
	 * @return the new frame's id, or empty if nothing was recorded
	 */
	public static Optional<UUID> complete(ServerPlayer player, int[] pixels) {
		ItemStack camera = player.getMainHandItem();
		if (!(camera.getItem() instanceof CameraItem)) {
			return Optional.empty();
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(camera);
		if (film.isEmpty() || film.get().isFull()) {
			return Optional.empty();
		}
		UUID frameId = UUID.randomUUID();
		ServerPhotos.get(player.level().getServer()).saveRaw(frameId, pixels);
		camera.set(ModComponents.LOADED_FILM, film.get().withFrame(frameId));
		// The shooter already heard the shutter the instant they clicked (client side); everyone else hears
		// it now, and the film advance a moment later, with a winding motion of the camera hand.
		player.level().playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SHUTTER, SoundSource.PLAYERS, 1.0F, 1.0F);
		PENDING_ADVANCES.add(new PendingAdvance(player.getUUID(), player.level().getServer().getTickCount() + ADVANCE_DELAY_TICKS));
		return Optional.of(frameId);
	}
}
