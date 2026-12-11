package filmcamera.client.photo;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import filmcamera.photo.PhotoData;

/**
 * A print drawn flat in a screen the way it looks in your hand: its whole sheet, the photo laid into its paper, with
 * the paper reaching 7/128 of the photo's width past each edge, exactly as vanilla lays a held map on its background.
 */
public final class PrintPaper {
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
		draw(graphics, PhotoTextures.onPaper(photo.id(), WornPrints.isWorn(photo)), x, y, size);
	}

	/** Draws a print's whole {@code sheet} (as {@link PrintLook#onPaper} gives it), its picture's top-left corner at (x, y). */
	public static void draw(GuiGraphicsExtractor graphics, Identifier sheet, int x, int y, int size) {
		int margin = margin(size);
		graphics.blit(RenderPipelines.GUI_TEXTURED, sheet, x - margin, y - margin, 0, 0, size + 2 * margin, size + 2 * margin,
			256, 256, 256, 256);
	}
}
