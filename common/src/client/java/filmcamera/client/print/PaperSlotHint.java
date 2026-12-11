package filmcamera.client.print;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import filmcamera.client.hint.OutlineHints;

/**
 * The darkroom's empty paper slot shows the outline of paper as the game draws it, vanilla's or a resource pack's, in
 * the style of vanilla's own slot hints. Made at run time so the mod ships none of the paper texture.
 */
final class PaperSlotHint {
	private static final Identifier PAPER = Identifier.withDefaultNamespace("textures/item/paper.png");

	private PaperSlotHint() {
	}

	/** Remakes the hints from the current textures, so a resource pack change shows the next time the screen opens. */
	static void refresh() {
		OutlineHints.refresh();
	}

	/** Draws the hint over a 16 by 16 slot, as vanilla draws its slot hints. */
	static void draw(GuiGraphicsExtractor graphics, int x, int y) {
		OutlineHints.draw(graphics, PAPER, x, y);
	}
}
