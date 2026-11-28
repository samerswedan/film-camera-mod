package filmcamera.client.camera;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import filmcamera.FilmCamera;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;
import filmcamera.net.Chunks;
import filmcamera.net.ModPayloads.ShotBeginPayload;
import filmcamera.net.ModPayloads.ShotChunkPayload;
import filmcamera.photo.PhotoImages;
import filmcamera.registry.ModSounds;

/**
 * Takes a shot: hides the HUD (which also hides the hand and the viewfinder), lets frames render clean,
 * reads the world view back, crops the center square, scales it to 256×256 and uploads it in chunks.
 */
public final class ShotCapture {
	/** Frames to render with the HUD hidden before reading pixels, so every layer has caught up. */
	private static final int CLEAN_FRAMES = 2;

	private static int framesLeft = -1;
	private static boolean hudWasHidden;

	private ShotCapture() {
	}

	public static boolean isCapturing() {
		return framesLeft >= 0;
	}

	static void shoot(Minecraft client) {
		if (client.player == null || isCapturing()) {
			return;
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(client.player.getMainHandItem());
		if (film.isEmpty() || film.get().isFull()) {
			client.gui.hud.setOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"), false);
			client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 0.4F));
			return;
		}
		if (!CameraInput.STATE.tryShoot(System.currentTimeMillis())) {
			return;
		}
		CameraInput.playLocal(client, ModSounds.SHUTTER);
		hudWasHidden = client.gui.hud.isHidden();
		if (!hudWasHidden) {
			client.gui.hud.toggle();
		}
		framesLeft = CLEAN_FRAMES;
	}

	/** Called at the end of every rendered frame. */
	public static void onFrameEnd(Minecraft client) {
		if (framesLeft < 0) {
			return;
		}
		if (framesLeft-- > 0) {
			return;
		}
		try {
			Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					upload(image);
				} catch (RuntimeException e) {
					FilmCamera.LOGGER.warn("Couldn't process a shot", e);
				}
			});
		} catch (RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't capture a shot", e);
		} finally {
			if (!hudWasHidden && client.gui.hud.isHidden()) {
				client.gui.hud.toggle();
			}
			framesLeft = -1;
			// The frame is taken: now the shutter blink and, shortly after, the film advance.
			CameraInput.STATE.shotTaken(CameraInput.now());
		}
	}

	private static void upload(NativeImage frame) {
		int size = Math.min(frame.getWidth(), frame.getHeight());
		int[] argb = new int[PhotoImages.SIZE * PhotoImages.SIZE];
		try (NativeImage square = new NativeImage(PhotoImages.SIZE, PhotoImages.SIZE, false)) {
			frame.resizeSubRectTo((frame.getWidth() - size) / 2, (frame.getHeight() - size) / 2, size, size, square);
			for (int y = 0; y < PhotoImages.SIZE; y++) {
				for (int x = 0; x < PhotoImages.SIZE; x++) {
					argb[y * PhotoImages.SIZE + x] = square.getPixel(x, y) | 0xFF000000;
				}
			}
		}
		byte[] png = PhotoImages.encodePng(argb);
		if (png.length > Chunks.MAX_PHOTO_BYTES || !ClientPlayNetworking.canSend(ShotBeginPayload.TYPE)) {
			return;
		}
		UUID shotId = UUID.randomUUID();
		List<byte[]> parts = Chunks.split(png, Chunks.CHUNK_SIZE);
		ClientPlayNetworking.send(new ShotBeginPayload(shotId, parts.size(), png.length));
		for (int i = 0; i < parts.size(); i++) {
			ClientPlayNetworking.send(new ShotChunkPayload(shotId, i, parts.get(i)));
		}
	}
}
