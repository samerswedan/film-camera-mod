package filmcamera.client.tripod;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;

/**
 * An off-screen frame buffer, the size of the game's own, that a self-timer's frame is drawn into instead of the screen.
 * While it is in use, the world renderer and the sky are handed it in place of the main target (TimerTargetMixin), so
 * the tripod's view is never drawn where the player can see it.
 */
public final class TimerTarget {
	private static TextureTarget target;
	private static boolean active;

	private TimerTarget() {
	}

	/** From now until {@link #end()}, the world is drawn into the off-screen target. */
	public static RenderTarget begin(RenderTarget main) {
		if (target == null) {
			target = new TextureTarget("filmcamera self-timer", main.width, main.height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
		} else if (target.width != main.width || target.height != main.height) {
			target.resize(main.width, main.height);
		}
		active = true;
		return target;
	}

	public static void end() {
		active = false;
	}

	/** The target to draw the world into: the off-screen one while a self-timer frame is drawn, else {@code main}. */
	public static RenderTarget redirect(RenderTarget main) {
		return active && target != null ? target : main;
	}

	public static boolean isActive() {
		return active;
	}
}
