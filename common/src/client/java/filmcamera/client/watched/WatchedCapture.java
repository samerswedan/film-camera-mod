package filmcamera.client.watched;

import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.phys.Vec3;

import filmcamera.client.camera.ShotCapture;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.net.ModPayloads.WatchedBeginPayload;
import filmcamera.net.ModPayloads.WatchedBusyPayload;
import filmcamera.net.ModPayloads.WatchedChunkPayload;
import filmcamera.net.ModPayloads.WatchedRequestPayload;
import filmcamera.photo.PhotoImages;
import filmcamera.watched.Framing;

/**
 * Watched pictures: one frame of the world drawn from a hidden spot near the player, aimed at them, with their body
 * drawn, and never shown on screen. The frame is drawn on the next frame after it is asked for, once the player's own
 * view is drawn, as a self-timer's is ({@link ShotCapture#renderHidden}).
 */
public final class WatchedCapture {
	/**
	 * The lens a watched picture is taken through: a 35 mm camera's normal lens, as the eye sees, so a figure 8 to 24
	 * blocks away fills a fair part of the frame. (The camera's own widest stop, 18 mm, would leave them tiny.)
	 */
	public static final int FOCAL_MM = 50;
	/** Where on the player the picture is aimed: their chest, so the whole body is in frame. */
	public static final double AIM_HEIGHT = 1.0;

	/**
	 * A picture to take on the next frame: from where, aimed at what (null: the player's chest), turned how far from
	 * that ({@link Framing}), and what to do with it.
	 */
	private record Request(Vec3 pos, Vec3 aimAt, double[] turn, Consumer<NativeImage> done) {
	}

	private static Request pending;

	/** Frame times, for the client tests that measure what a watched picture costs. */
	public static final FrameLog FRAMES_FOR_TESTS = new FrameLog(4096);
	/** How far the last server request's picture was turned from the chest ({yaw, pitch}), and where from; for tests. */
	public static volatile double[] lastTurnForTests = {0, 0};
	public static volatile Vec3 lastRequestPosForTests;

	private WatchedCapture() {
	}

	/** Answers the server's requests for a watched picture. */
	public static void register() {
		ClientPlatform.get().receive(WatchedRequestPayload.TYPE, WatchedCapture::onRequest);
	}

	/**
	 * Takes the picture on the next frame and uploads it against the request, or says busy if a screen (other than
	 * chat) is open or the game is paused: the picture would show the player standing still in a menu.
	 */
	private static void onRequest(WatchedRequestPayload request) {
		if (!filmcamera.client.FilmCameraClient.config().allowWatchedPictures) {
			ClientPlatform.get().sendToServer(new filmcamera.net.ModPayloads.WatchedDeclinedPayload(request.requestId()));
			return;
		}
		Minecraft client = Minecraft.getInstance();
		// A shader pack draws the world its own way, which the hidden view doesn't go through: ask again later. Not in a
		// development game, so what a picture taken with shaders on looks like can be tried there.
		boolean busy = client.player == null || client.isPaused()
			|| (client.gui.screen() != null && !(client.gui.screen() instanceof ChatScreen)) || isPending()
			|| filmcamera.client.compat.ShaderPacks.inUse() && !filmcamera.platform.Platform.get().isDevelopment();
		if (busy) {
			ClientPlatform.get().sendToServer(new WatchedBusyPayload(request.requestId()));
			return;
		}
		UUID requestId = request.requestId();
		double distance = request.pos().distanceTo(client.player.position().add(0, AIM_HEIGHT, 0));
		// a window picture is aimed straight at the player: turned, the wall beside the window could hide them
		double[] turn = request.centred() ? new double[] {0, 0}
			: Framing.offset(requestId.getMostSignificantBits() ^ requestId.getLeastSignificantBits(), distance, FOCAL_MM);
		lastTurnForTests = turn;
		lastRequestPosForTests = request.pos();
		pending = new Request(request.pos(), null, turn, image -> {
			byte[] png = PhotoImages.encodePng(ShotCapture.toPhotoPixels(image));
			ShotCapture.sendChunks(png, (chunks, bytes) -> new WatchedBeginPayload(requestId, chunks, bytes),
				(index, data) -> new WatchedChunkPayload(requestId, index, data));
		});
	}

	/**
	 * Takes a picture from {@code pos} on the next frame, aimed straight at the player's chest (the server's requests
	 * are framed off centre instead), and hands it to {@code done}.
	 */
	public static void requestLocal(Vec3 pos, Consumer<NativeImage> done) {
		requestLocal(pos, null, done);
	}

	/** As {@link #requestLocal(Vec3, Consumer)}, aimed at {@code aimAt} instead (tests use it to frame the same view twice). */
	public static void requestLocal(Vec3 pos, Vec3 aimAt, Consumer<NativeImage> done) {
		pending = new Request(pos, aimAt, new double[] {0, 0}, done);
	}

	public static boolean isPending() {
		return pending != null;
	}

	/** Called once the player's own view is drawn: takes the pending picture, if any. True if one was taken. */
	public static boolean onWorldRendered(Minecraft client) {
		Request request = pending;
		if (request == null) {
			return false;
		}
		pending = null;
		if (client.player == null || client.level == null) {
			return false;
		}
		Vec3 target = request.aimAt() != null ? request.aimAt() : client.player.position().add(0, AIM_HEIGHT, 0);
		float[] aim = aim(request.pos(), target);
		FRAMES_FOR_TESTS.markCapture();
		ShotCapture.renderHidden(client, request.pos(), aim[0] + (float) request.turn()[0], aim[1] + (float) request.turn()[1],
			FOCAL_MM, request.done());
		return true;
	}

	/** The yaw and pitch (Minecraft's: yaw 0 looks south, pitch positive looks down) that look from {@code from} at {@code target}. */
	public static float[] aim(Vec3 from, Vec3 target) {
		double dx = target.x - from.x;
		double dy = target.y - from.y;
		double dz = target.z - from.z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return new float[] {yaw, pitch};
	}

	/**
	 * How long each whole frame took to draw (GameRenderer.render, start to end), and which frames took a watched
	 * picture. Two clock reads a frame; read only by tests.
	 */
	public static final class FrameLog {
		private final long[] nanos;
		private final boolean[] capture;
		private int count;
		private long start;
		private boolean captureThisFrame;

		FrameLog(int size) {
			nanos = new long[size];
			capture = new boolean[size];
		}

		public void frameStart() {
			start = System.nanoTime();
			captureThisFrame = false;
		}

		void markCapture() {
			captureThisFrame = true;
		}

		public void frameEnd() {
			if (start == 0) {
				return;
			}
			int i = count % nanos.length;
			nanos[i] = System.nanoTime() - start;
			capture[i] = captureThisFrame;
			count++;
			start = 0;
		}

		public synchronized void clear() {
			count = 0;
		}

		/** The frame times logged since {@link #clear()}, oldest first, in nanoseconds; and whether each took a picture. */
		public long[] times() {
			int n = Math.min(count, nanos.length);
			long[] out = new long[n];
			for (int k = 0; k < n; k++) {
				out[k] = nanos[(count - n + k) % nanos.length];
			}
			return out;
		}

		public boolean[] captures() {
			int n = Math.min(count, nanos.length);
			boolean[] out = new boolean[n];
			for (int k = 0; k < n; k++) {
				out[k] = capture[(count - n + k) % nanos.length];
			}
			return out;
		}
	}
}
