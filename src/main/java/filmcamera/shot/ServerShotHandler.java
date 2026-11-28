package filmcamera.shot;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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

/** Receives shot uploads and records finished shots on the roll in the player's camera. */
public final class ServerShotHandler {
	private static ShotService service;

	private ServerShotHandler() {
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
				.ifPresent(pixels -> complete(player, payload.shotId(), pixels));
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> service.tick(System.currentTimeMillis()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> service.disconnect(handler.getPlayer().getUUID()));
	}

	/**
	 * Records a finished shot if the player still holds a camera with room on its roll.
	 *
	 * @return true if the frame was recorded
	 */
	public static boolean complete(ServerPlayer player, UUID shotId, int[] pixels) {
		ItemStack camera = player.getMainHandItem();
		if (!(camera.getItem() instanceof CameraItem)) {
			return false;
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(camera);
		if (film.isEmpty() || film.get().isFull()) {
			return false;
		}
		ServerPhotos.get(player.level().getServer()).saveRaw(shotId, pixels);
		camera.set(ModComponents.LOADED_FILM, film.get().withFrame(shotId));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
			SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 1.8F);
		return true;
	}
}
