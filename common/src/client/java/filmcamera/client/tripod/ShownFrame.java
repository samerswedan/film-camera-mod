package filmcamera.client.tripod;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;

/**
 * A copy of the frame the player is about to see, kept while a hidden picture (a self-timer's or a watched one) is drawn
 * over it in the game's own frame buffer, and put back before anything reaches the screen.
 *
 * <p>The hidden picture is drawn in the game's own buffer because shader mods hold on to that buffer's textures: with the
 * world drawn into another one, Iris's passes read the wrong depth and paint the pack's clouds over trees and hills.
 */
public final class ShownFrame {
	private static TextureTarget copy;

	private ShownFrame() {
	}

	/** Copies {@code main}'s colour and depth. */
	public static void save(RenderTarget main) {
		if (copy == null) {
			// the formats of vanilla's MainTarget: a copy needs the same ones
			copy = new TextureTarget("filmcamera shown frame", main.width, main.height, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
		} else if (copy.width != main.width || copy.height != main.height) {
			copy.resize(main.width, main.height);
		}
		copy.copyColorFrom(main);
		copy.copyDepthFrom(main);
	}

	/** Puts back what {@link #save} copied. */
	public static void restore(RenderTarget main) {
		main.copyColorFrom(copy);
		main.copyDepthFrom(copy);
	}
}
