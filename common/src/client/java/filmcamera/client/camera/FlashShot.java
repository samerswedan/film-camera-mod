package filmcamera.client.camera;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import filmcamera.client.platform.ClientPlatform;
import filmcamera.net.ModPayloads.FlashLitPayload;
import filmcamera.net.ModPayloads.FlashPayload;

/**
 * Holds a shot back until its flash has lit the world: asks the server to fire the flash, waits for its light blocks to
 * show here, then for the chunks around them to be redrawn with the new light, and only then lets the shot go.
 */
public final class FlashShot {
	/** Give up waiting for the server's answer after this long and shoot without the flash. */
	private static final long REPLY_TIMEOUT_MILLIS = 1_000;
	/** Once the light shows, wait this many frames and at least this long for the lit chunk to be redrawn. */
	private static final int SETTLE_FRAMES = 4;
	private static final long SETTLE_MILLIS = 80;
	/** If the light never shows (a lost packet), shoot anyway after this long. */
	private static final long LIGHT_TIMEOUT_MILLIS = 1_000;

	private enum Stage {
		IDLE, AWAIT_REPLY, AWAIT_LIGHT
	}

	private static Stage stage = Stage.IDLE;
	/** Takes the shot; told whether the flash lit it. */
	private static Consumer<Boolean> shoot;
	private static long since;
	private static List<BlockPos> lights = List.of();
	private static long lightSeenAt;
	private static int framesSinceSeen;

	private FlashShot() {
	}

	public static void register() {
		ClientPlatform.get().receive(FlashLitPayload.TYPE, payload -> {
			if (stage == Stage.AWAIT_REPLY) {
				awaitLight(payload.lights(), shoot);
			}
		});
		ClientPlatform.get().onDisconnect(() -> stage = Stage.IDLE);
	}

	public static boolean isBusy() {
		return stage != Stage.IDLE;
	}

	/** Asks the server to fire the flash of the camera in hand (or on {@code tripod}), then shoots. */
	static void request(Optional<BlockPos> tripod, Consumer<Boolean> then) {
		if (!ClientPlatform.get().canSend(FlashPayload.TYPE)) {
			then.accept(false);
			return;
		}
		shoot = then;
		stage = Stage.AWAIT_REPLY;
		since = CameraInput.now();
		ClientPlatform.get().sendToServer(new FlashPayload(tripod));
	}

	/** Shoots once the server's lights at {@code at} show here, or straight away if the flash didn't fire. */
	public static void awaitLight(List<BlockPos> at, Consumer<Boolean> then) {
		if (at.isEmpty()) {
			stage = Stage.IDLE;
			then.accept(false);
			return;
		}
		shoot = then;
		lights = List.copyOf(at);
		stage = Stage.AWAIT_LIGHT;
		since = CameraInput.now();
		lightSeenAt = 0;
		framesSinceSeen = 0;
	}

	/** Called once per rendered frame. */
	static void frame(Minecraft client) {
		long now = CameraInput.now();
		switch (stage) {
			case IDLE -> {
			}
			case AWAIT_REPLY -> {
				if (now - since > REPLY_TIMEOUT_MILLIS) {
					fire(false);
				}
			}
			case AWAIT_LIGHT -> {
				boolean shows = client.level != null && lights.stream().allMatch(pos -> client.level.getBlockState(pos).is(Blocks.LIGHT));
				boolean anyShows = client.level != null && lights.stream().anyMatch(pos -> client.level.getBlockState(pos).is(Blocks.LIGHT));
				if (shows && lightSeenAt == 0) {
					lightSeenAt = now;
				}
				if (lightSeenAt != 0) {
					framesSinceSeen++;
					// Gone already (a slow frame rate): take it now, the frame on screen is still the lit one.
					if (!anyShows || (framesSinceSeen >= SETTLE_FRAMES && now - lightSeenAt >= SETTLE_MILLIS)) {
						fire(true);
					}
				} else if (now - since > LIGHT_TIMEOUT_MILLIS) {
					fire(false);
				}
			}
		}
	}

	private static void fire(boolean lit) {
		stage = Stage.IDLE;
		Consumer<Boolean> then = shoot;
		shoot = null;
		if (then != null) {
			then.accept(lit);
		}
	}
}
