package filmcamera.client.camera;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import filmcamera.registry.ModSounds;
import filmcamera.FilmCamera;
import filmcamera.client.compat.ShaderPacks;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.tripod.ShownFrame;
import filmcamera.client.tripod.TripodView;
import filmcamera.client.watched.WatchedCapture;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.item.CameraItem;
import filmcamera.net.Chunks;
import filmcamera.net.ModPayloads;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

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
	/** A self-timer's shot waiting for the end of the frame: the tripod and how it was aimed, and whether its flash fired. */
	private record TimerShot(BlockPos pos, float yaw, float pitch, int focalMm, boolean lit) {
	}

	private static TimerShot pendingTimerShot;
	/** A self-timer that ran out while another shot was being taken: its frame is taken straight after. */
	private static TripodFirePayload waitingTimer;
	/** A self-timer's shot is under way, from the timer running out until its frame is taken. */
	private static boolean takingTimerShot;
	/** The player shot while a self-timer's was under way: theirs is taken straight after. */
	private static boolean waitingShot;

	/**
	 * How many frames meant for the screen were drawn from a hidden pose (a self-timer's or a watched picture's). Must
	 * stay 0; client gametests check.
	 */
	public static int hiddenFramesShownForTests;
	/** Hidden frames drawn with the outline of the block the player looks at; tests check it stays 0. */
	public static int hiddenFramesWithOutlineForTests;

	private ShotCapture() {
	}

	public static void register() {
		FlashShot.register();
		ClientPlatform.get().receive(TripodFirePayload.TYPE, ShotCapture::timerShot);
		ClientPlatform.get().receive(ModPayloads.ShotRefusedPayload.TYPE, payload -> {
			Minecraft client = Minecraft.getInstance();
			client.gui.hud.setOverlayMessage(Component.translatable(
				payload.storageFull() ? "filmcamera.shot.storage_full" : "filmcamera.shot.not_ready"), false);
		});
		ClientPlatform.get().onDisconnect(() -> {
			waitingTimer = null;
			takingTimerShot = false;
			waitingShot = false;
		});
		WatchedCapture.register();
	}

	public static boolean isCapturing() {
		return pending || pendingTimerShot != null || FlashShot.isBusy();
	}

	static void shoot(Minecraft client) {
		if (client.player == null || client.level == null) {
			return;
		}
		if (isCapturing()) {
			waitingShot |= takingTimerShot;
			return;
		}
		Optional<BlockPos> tripod = TripodView.viewingPos();
		ItemStack camera = CameraInput.activeCamera(client);
		Optional<FilmRollContents> film = CameraItem.loadedFilm(camera);
		if (film.isEmpty() || film.get().isFull()) {
			client.gui.hud.setOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"), false);
			CameraInput.playLocal(client, ModSounds.NO_FILM);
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
		int brightness = client.level.getMaxLocalRawBrightness(BlockPos.containing(lens));
		if (tripod.isEmpty() && flash.isPresent() && flash.get().charges() == 0 && flash.get().wantsToFireAt(brightness)) {
			// The flash would have gone off: say why it didn't. The shot still goes ahead, without it.
			client.gui.hud.setOverlayMessage(Component.translatable("filmcamera.flash.out_of_power"), false);
		}
		if (flash.isPresent() && flash.get().firesAt(brightness)) {
			FlashShot.request(tripod, lit -> capture(tripod, lit));
		} else {
			capture(tripod, false);
		}
	}

	/**
	 * The server says a self-timer ran out: take one frame from that tripod, once its flash (if any) shows. If another
	 * shot is being taken just then, the timer's follows it.
	 */
	private static void timerShot(TripodFirePayload payload) {
		if (isCapturing()) {
			waitingTimer = payload;
			return;
		}
		waitingTimer = null;
		takingTimerShot = true;
		FlashShot.awaitLight(payload.lights(), lit ->
			pendingTimerShot = new TimerShot(payload.pos(), payload.yaw(), payload.pitch(), payload.focalMm(), lit));
	}

	private static void capture(Optional<BlockPos> tripod, boolean flashed) {
		pending = true;
		pendingTripod = tripod;
		pendingFlash = flashed;
	}

	/** Called once the world is drawn into the main target, before the HUD is drawn over it. */
	public static void onWorldRendered(Minecraft client) {
		if (TripodView.isCapturing()) {
			hiddenFramesShownForTests++;
		}
		if (waitingTimer != null && !isCapturing()) {
			timerShot(waitingTimer);
		}
		TimerShot timerShot = pendingTimerShot;
		if (timerShot != null) {
			pendingTimerShot = null;
			takingTimerShot = false;
			takeTimerShot(client, timerShot);
			return;
		}
		if (waitingShot && !isCapturing()) {
			waitingShot = false;
			if (CameraInput.STATE.isFullyRaised(CameraInput.now()) && CameraInput.activeCamera(client).getItem() instanceof CameraItem) {
				shoot(client);
			}
		}
		if (WatchedCapture.onWorldRendered(client)) {
			return;
		}
		if (!pending) {
			FlashShot.frame(client);
			return;
		}
		pending = false;
		Optional<BlockPos> tripod = pendingTripod;
		try {
			Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
				try (image) {
					upload(image, tripod, false);
				} catch (RuntimeException e) {
					FilmCamera.LOGGER.warn("Couldn't process a shot", e);
				}
			});
		} catch (RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't capture a shot", e);
		} finally {
			// The frame is taken: now the shutter blink (or the flash) and, shortly after, the film advance.
			CameraInput.STATE.shotTaken(CameraInput.now(), pendingFlash);
		}
	}

	/** Takes a self-timer's frame from its tripod, as {@link #renderHidden} draws it, and uploads it for that tripod. */
	private static void takeTimerShot(Minecraft client, TimerShot shot) {
		Optional<BlockPos> tripod = Optional.of(shot.pos());
		renderHidden(client, TripodView.lensPosition(shot.pos()), shot.yaw(), shot.pitch(), shot.focalMm(), image -> upload(image, tripod, true));
	}

	/**
	 * Draws one frame of the world from {@code pos}, looking this way through a lens of {@code focalMm}, with the
	 * player's own body drawn, and hands it to {@code done} (which needn't close it). Called inside the normal frame once
	 * the player's own view is drawn: that view is set aside ({@link ShownFrame}), the world is drawn again over it and read
	 * back, then the player's view, the camera and the snapshot of what to draw are put back for the rest of the frame (the
	 * HUD, post effects), so the picture never reaches the screen. Like vanilla's panorama screenshots, which draw several
	 * views in one frame.
	 *
	 * <p>A shader pack's motion blur smears the picture along the way from the last view drawn to this one. So with a pack
	 * on, the picture's view is drawn twice and the second kept, and the player's view is drawn once more, unseen, so their
	 * next frame isn't smeared either.
	 */
	public static void renderHidden(Minecraft client, Vec3 pos, float yaw, float pitch, int focalMm, Consumer<NativeImage> done) {
		var renderer = client.gameRenderer;
		boolean outline = ((filmcamera.mixin.client.BlockOutlineAccessor) renderer).filmcamera$renderBlockOutline();
		var main = renderer.mainRenderTarget();
		boolean shaderPack = ShaderPacks.inUse();
		try {
			ShownFrame.save(main);
		} catch (RuntimeException e) {
			// without a copy to put back, the picture would reach the screen
			FilmCamera.LOGGER.warn("Couldn't take a hidden frame", e);
			return;
		}
		TripodView.beginCapture(pos, yaw, pitch, focalMm);
		try {
			// The block the player is looking at is theirs alone: its outline isn't drawn into the picture.
			renderer.setRenderBlockOutline(false);
			if (shaderPack) {
				drawView(client, main);
			}
			drawView(client, main);
			if (((filmcamera.mixin.client.BlockOutlineAccessor) renderer).filmcamera$shouldRenderBlockOutline()) {
				hiddenFramesWithOutlineForTests++;
			}
			Screenshot.takeScreenshot(main, image -> {
				try (image) {
					done.accept(image);
				} catch (RuntimeException e) {
					FilmCamera.LOGGER.warn("Couldn't process a hidden frame", e);
				}
			});
		} catch (RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't take a hidden frame", e);
		} finally {
			TripodView.endCapture();
			renderer.setRenderBlockOutline(outline);
			try {
				if (shaderPack) {
					drawView(client, main);
				}
				prepareView(client);
			} catch (RuntimeException e) {
				FilmCamera.LOGGER.warn("Couldn't restore the view after a hidden frame", e);
			} finally {
				ShownFrame.restore(main);
			}
		}
	}

	/** Draws the world into {@code main} as the camera now stands, over whatever was there. */
	private static void drawView(Minecraft client, com.mojang.blaze3d.pipeline.RenderTarget main) {
		prepareView(client);
		com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder()
			.clearColorAndDepthTextures(main.getColorTexture(), new org.joml.Vector4f(0, 0, 0, 1), main.getDepthTexture(), 0.0);
		client.gameRenderer.renderLevel();
	}

	/** Places the camera and takes a new snapshot of what to draw: each draw uses the snapshot's entities up. */
	private static void prepareView(Minecraft client) {
		var renderer = client.gameRenderer;
		renderer.update(client.getDeltaTracker());
		renderer.extract(client.getDeltaTracker(), true);
		updateGlobalSettings(renderer);
	}

	/**
	 * Sets the shaders' global settings from the current snapshot, as GameRenderer.render does at the start of a frame.
	 * They hold the camera's position, which the world is drawn relative to.
	 */
	private static void updateGlobalSettings(net.minecraft.client.renderer.GameRenderer renderer) {
		var state = renderer.gameRenderState();
		((filmcamera.mixin.client.GlobalSettingsAccessor) renderer).filmcamera$globalSettings().update(
			state.windowRenderState.width,
			state.windowRenderState.height,
			state.optionsRenderState.glintStrength,
			state.shouldRenderLevel ? state.levelRenderState.gameTime : 0L,
			state.shouldRenderLevel ? state.levelRenderState.worldPartialTicks : 0.0F,
			state.optionsRenderState.menuBackgroundBlurriness,
			state.levelRenderState.cameraRenderState.pos,
			state.optionsRenderState.textureFiltering == net.minecraft.client.TextureFilteringMethod.RGSS);
	}

	private static void upload(NativeImage frame, Optional<BlockPos> tripod, boolean timer) {
		byte[] png = PhotoImages.encodePng(toPhotoPixels(frame));
		if (!ClientPlatform.get().canSend(ShotBeginPayload.TYPE)) {
			return;
		}
		UUID shotId = UUID.randomUUID();
		if (!timer) {
			// The server times the cooldown from when this arrives: run the camera's from now too. A self-timer's shot has none.
			CameraInput.STATE.uploadSent(System.currentTimeMillis());
		}
		sendChunks(png, (chunks, bytes) -> new ShotBeginPayload(shotId, chunks, bytes, tripod),
			(index, data) -> new ShotChunkPayload(shotId, index, data));
	}

	/** The middle square of a frame, scaled to a photo's 256 x 256, as opaque ARGB. */
	public static int[] toPhotoPixels(NativeImage frame) {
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
		return argb;
	}

	/**
	 * Sends a PNG to the server in chunks: {@code begin} makes the opening payload from the chunk count and byte count,
	 * {@code chunk} each piece from its index and bytes. Nothing is sent if the PNG is too big.
	 */
	public static void sendChunks(byte[] png, java.util.function.BiFunction<Integer, Integer, CustomPacketPayload> begin,
		java.util.function.BiFunction<Integer, byte[], CustomPacketPayload> chunk) {
		if (png.length > Chunks.MAX_PHOTO_BYTES) {
			return;
		}
		List<byte[]> parts = Chunks.split(png, Chunks.CHUNK_SIZE);
		ClientPlatform.get().sendToServer(begin.apply(parts.size(), png.length));
		for (int i = 0; i < parts.size(); i++) {
			ClientPlatform.get().sendToServer(chunk.apply(i, parts.get(i)));
		}
	}
}
