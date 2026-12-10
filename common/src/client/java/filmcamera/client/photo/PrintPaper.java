package filmcamera.client.photo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import filmcamera.photo.PhotoData;

/**
 * A print drawn flat in a screen the way it looks in your hand: the photo on its paper, with the paper reaching 7/128
 * of the photo's width past each edge, exactly as vanilla lays a held map on its background. A worn print's picture is
 * the whole sheet ({@link WornPrints}), so it is drawn over all of that, paper and photo alike.
 */
public final class PrintPaper {
	private static final int PAPER_TEXTURE_SIZE = 64;
	/** A held map is 128 units across with its background running from -7 to 135. */
	private static final int HELD_SIZE = 128;
	private static final int HELD_MARGIN = 7;

	private PrintPaper() {
	}

	/** How far the paper shows past each edge of a photo {@code size} pixels across. */
	public static int margin(int size) {
		return Math.round(size * HELD_MARGIN / (float) HELD_SIZE);
	}

	/** Draws a developed print of the photo, with its picture's top-left corner at (x, y). */
	public static void draw(GuiGraphicsExtractor graphics, PhotoData photo, int x, int y, int size) {
		draw(graphics, PhotoTextures.get(photo.id()), WornPrints.isWorn(photo), x, y, size);
	}

	/**
	 * Draws a print showing {@code photo} (as {@link PrintLook} gives it), with its picture's top-left corner at (x, y):
	 * on clean paper, or, when {@code whole} (a worn print), over the whole sheet with no paper of its own.
	 */
	public static void draw(GuiGraphicsExtractor graphics, Identifier photo, boolean whole, int x, int y, int size) {
		int margin = margin(size);
		if (whole) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, photo, x - margin, y - margin, 0, 0, size + 2 * margin, size + 2 * margin,
				256, 256, 256, 256);
			return;
		}
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.PRINT_PAPER, x - margin, y - margin, 0, 0, size + 2 * margin,
			size + 2 * margin, PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE);
		graphics.blit(RenderPipelines.GUI_TEXTURED, photo, x, y, 0, 0, size, size, 256, 256, 256, 256);
	}
}
