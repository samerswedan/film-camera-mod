package filmcamera.client.print;

import java.io.IOException;
import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import filmcamera.FilmCamera;
import filmcamera.print.SlotHint;

/**
 * The darkroom's empty paper slot shows the outline of paper as the game draws it, vanilla's or a resource pack's, in
 * the style of vanilla's own slot hints. Made at run time so the mod ships none of the paper texture.
 */
final class PaperSlotHint {
	private static final Identifier PAPER = Identifier.withDefaultNamespace("textures/item/paper.png");
	private static final Identifier HINT = FilmCamera.id("darkroom_paper_slot_hint");

	/** The hint texture's width and height, or 0 when there is none. */
	private static int size;

	private PaperSlotHint() {
	}

	/** Remakes the hint from the current paper texture, so a resource pack change shows the next time the screen opens. */
	static void refresh() {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(PAPER);
				NativeImage paper = NativeImage.read(in)) {
			int width = paper.getWidth();
			// An animated texture stacks its frames downwards; the first frame will do.
			int height = Math.min(paper.getHeight(), width);
			int[] pixels = new int[width * height];
			for (int y = 0, i = 0; y < height; y++) {
				for (int x = 0; x < width; x++, i++) {
					pixels[i] = paper.getPixel(x, y);
				}
			}
			int[] hint = SlotHint.outline(pixels, width, height);
			NativeImage image = new NativeImage(width, height, false);
			for (int y = 0, i = 0; y < height; y++) {
				for (int x = 0; x < width; x++, i++) {
					image.setPixel(x, y, hint[i]);
				}
			}
			Minecraft.getInstance().getTextureManager().register(HINT, new DynamicTexture(() -> "filmcamera paper slot hint", image));
			size = width;
		} catch (IOException e) {
			FilmCamera.LOGGER.warn("Couldn't read the paper texture for the darkroom's slot hint", e);
			size = 0;
		}
	}

	/** Draws the hint over a 16 by 16 slot, as vanilla draws its slot hints. */
	static void draw(GuiGraphicsExtractor graphics, int x, int y) {
		if (size > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, HINT, x, y, 0, 0, 16, 16, size, size, size, size);
		}
	}
}
