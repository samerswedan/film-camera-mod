package filmcamera.client.camera;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import filmcamera.FilmCamera;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.tripod.TripodView;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.item.CameraItem;
import filmcamera.net.Chunks;
import filmcamera.net.ModPayloads.ShotBeginPayload;
import filmcamera.net.ModPayloads.ShotChunkPayload;
import filmcamera.net.ModPayloads.TripodFirePayload;
import filmcamera.photo.PhotoImages;

/**
 * Takes a shot: on the next frame, reads the world view back straight after the world is drawn and before the
 * HUD and viewfinder go on top (the camera is at the eye, so the hand isn't drawn either), crops the centre
 * square, scales it to 256×256 and uploads it in chunks. Nothing is hidden, so the viewfinder stays up throughout.
 * With a flash, the shot waits until the flash's light shows (see {@link FlashShot}). A shot can be for the camera in
 * hand or for one on a tripod, looked through or fired by its self-timer.
 */
public final class ShotCapture {
	private static boolean pending;
	/** The tripod the pending shot is for, if any; read again when its upload starts. */
	private static Optional<BlockPos> pendingTripod = Optional.empty();
	private static boolean pendingFlash;
	/** For client gametests only: given the frame that goes to the screen just after a self-timer shot. */
	public static java.util.function.Consumer<NativeImage> timerFrameProbeForTests;
	/** The pending shot is a self-timer's, taken from a tripod while the player may be anywhere near it. */
	private static boolean pendingTimer;

	private ShotCapture() {
	}

	public static void register() {
		FlashShot.register();
		ClientPlatform.get().receive(TripodFirePayload.TYPE, ShotCapture::timerShot);
	}

	public static boolean isCapturing() {
		return pending || FlashShot.isBusy();
	}

	static void shoot(Minecraft client) {
		if (client.player == null || client.level == null || isCapturing()) {
			return;
		}
		Optional<BlockPos> tripod = TripodView.viewingPos();
		ItemStack camera = CameraInput.activeCamera(client);
		Optional<FilmRollContents> film = CameraItem.loadedFilm(camera);
		if (film.isEmpty() || film.get().isFull()) {
			client.gui.hud.setOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"), false);
			client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.6F, 0.4F));
			return;
		}
		if (!CameraInput.STATE.tryShoot(System.currentTimeMillis())) {
			return;
		}
		if (tripod.isEmpty()) {
			// A tripod's shutter is heard at the tripod, played by the server for everyone.
			CameraInput.playLocal(client, CameraItem.shutterSound(camera));
		}
		Vec3 lens = tripod.map(TripodView::lensPosition).orElse(client.player.getEyePosition());
		Optional<AttachedFlash> flash = CameraItem.flash(camera);
		if (flash.isPresent() && flash.get().firesAt(client.level.getMaxLocalRawBrightness(BlockPos.containing(lens)))) {
			FlashShot.request(tripod, lit -> capture(tripod, lit));
		} else {
			capture(tripod, false);
		}
	}

	/** The server says a self-timer ran out: take one frame from that tripod, once its flash (if any) shows. */
	private static void timerShot(TripodFirePayload payload) {
		if (pending || FlashShot.isBusy()) {
			return;
		}
		FlashShot.awaitLight(payload.lights(), lit -> {
			TripodView.beginCapture(payload.pos(), payload.yaw(), payload.pitch(), payload.focalMm());
			capture(Optional.of(payload.pos()), lit);
			pendingTimer = true;
		});
	}

	private static void capture(Optional<BlockPos> tripod, boolean flashed) {
		pending = true;
		pendingTripod = tripod;
		pendingFlash = flashed;
		pendingTimer = false;
	}

	/** Called once the world is drawn into the main target, before the HUD is drawn over it. */
	public static void onWorldRendered(Minecraft client) {
		if (!pending) {
			FlashShot.frame(client);
			return;
		}
		pending = false;
		Optional<BlockPos> tripod = pendingTripod;
		try {
			Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					upload(image, tripod);
				} catch (RuntimeException e) {
					FilmCamera.LOGGER.warn("Couldn't process a shot", e);
				}
			});
		} catch (RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't capture a shot", e);
		} finally {
			TripodView.endCapture();
			if (pendingTimer) {
				// The player wasn't looking through the camera: no blink, no winding on. And the frame just drawn was
				// the tripod's view, so draw the player's own over it before it reaches the screen.
				pendingTimer = false;
				redrawPlayersView(client);
			} else {
				// The frame is taken: now the shutter blink (or the flash) and, shortly after, the film advance.
				CameraInput.STATE.shotTaken(CameraInput.now(), pendingFlash);
			}
		}
	}

	/**
	 * Draws the world again from the player's own eyes, over the self-timer's frame, the way vanilla's panorama
	 * screenshots draw the world several times in one frame: work out the camera, take a fresh snapshot of what to draw,
	 * clear the frame and draw it. The screenshot above has already been queued, so it keeps the tripod's view.
	 */
	private static void redrawPlayersView(Minecraft client) {
		try {
			var renderer = client.gameRenderer;
			renderer.update(client.getDeltaTracker());
			renderer.extract(client.getDeltaTracker(), true);
			var target = renderer.mainRenderTarget();
			com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
				.clearColorAndDepthTextures(target.getColorTexture(), new org.joml.Vector4f(0, 0, 0, 1), target.getDepthTexture(), 0.0);
			renderer.renderLevel();
			if (timerFrameProbeForTests != null) {
				Screenshot.takeScreenshot(target, timerFrameProbeForTests);
			}
		} catch (RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't redraw the view after a self-timer shot", e);
		}
	}

	private static void upload(NativeImage frame, Optional<BlockPos> tripod) {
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
		if (png.length > Chunks.MAX_PHOTO_BYTES || !ClientPlatform.get().canSend(ShotBeginPayload.TYPE)) {
			return;
		}
		UUID shotId = UUID.randomUUID();
		List<byte[]> parts = Chunks.split(png, Chunks.CHUNK_SIZE);
		ClientPlatform.get().sendToServer(new ShotBeginPayload(shotId, parts.size(), png.length, tripod));
		for (int i = 0; i < parts.size(); i++) {
			ClientPlatform.get().sendToServer(new ShotChunkPayload(shotId, i, parts.get(i)));
		}
	}
}
