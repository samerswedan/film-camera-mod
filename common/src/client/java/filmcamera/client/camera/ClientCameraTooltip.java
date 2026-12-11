package filmcamera.client.camera;

import java.util.Optional;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import filmcamera.FilmCamera;
import filmcamera.camera.CameraSlot;
import filmcamera.client.hint.OutlineHints;
import filmcamera.item.CameraTooltip;
import filmcamera.registry.ModItems;

/**
 * Draws a camera's tooltip slots in the bundle's style: film, then flash, each with its count (shots left, charges
 * left) and, when empty, a grey outline of what goes there. No fill bar: a camera holds one of each.
 */
public final class ClientCameraTooltip implements ClientTooltipComponent {
	private static final Identifier SLOT_BACKGROUND = Identifier.withDefaultNamespace("container/bundle/slot_background");
	private static final Identifier SLOT_HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/bundle/slot_highlight_back");
	private static final Identifier SLOT_HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/bundle/slot_highlight_front");
	private static final Identifier FILM_HINT = FilmCamera.id("textures/item/color_film_roll.png");
	private static final Identifier FLASH_HINT = FilmCamera.id("textures/item/flash.png");
	private static final Identifier DUST_HINT = Identifier.withDefaultNamespace("textures/item/glowstone_dust.png");
	private static final int SLOT_SIZE = 24;
	private static final int MARGIN_Y = 4;

	private final CameraTooltip contents;

	public ClientCameraTooltip(CameraTooltip contents) {
		this.contents = contents;
	}

	@Override
	public int getHeight(Font font) {
		return SLOT_SIZE + MARGIN_Y;
	}

	@Override
	public int getWidth(Font font) {
		return SLOT_SIZE * 2;
	}

	@Override
	public boolean showTooltipWithItemInHand() {
		return true;
	}

	@Override
	public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor graphics) {
		Optional<ItemStack> film = contents.film().map(f -> new ItemStack(ModItems.freshRoll(f.type())));
		slot(graphics, font, x, y, CameraSlot.FILM, film, contents.film().map(f -> f.shotsLeft()).orElse(0), FILM_HINT, false);
		Optional<ItemStack> flash = contents.flash().map(f -> new ItemStack(ModItems.FLASH));
		int charges = contents.flash().map(f -> f.charges()).orElse(0);
		slot(graphics, font, x + SLOT_SIZE, y, CameraSlot.FLASH, flash, charges, FLASH_HINT, flash.isPresent() && charges == 0);
	}

	private void slot(GuiGraphicsExtractor graphics, Font font, int x, int y, CameraSlot slot, Optional<ItemStack> item, int count,
		Identifier emptyHint, boolean dustHint) {
		boolean highlighted = contents.highlight().equals(Optional.of(slot));
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, highlighted ? SLOT_HIGHLIGHT_BACK : SLOT_BACKGROUND, x, y, SLOT_SIZE, SLOT_SIZE);
		if (item.isEmpty()) {
			OutlineHints.draw(graphics, emptyHint, x + 4, y + 4);
		} else {
			if (dustHint) {
				// A flash with no charge shows what it runs on behind it.
				OutlineHints.draw(graphics, DUST_HINT, x + 4, y + 4);
			}
			graphics.item(item.get(), x + 4, y + 4);
			graphics.itemDecorations(font, item.get(), x + 4, y + 4, String.valueOf(count));
		}
		if (highlighted) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_FRONT, x, y, SLOT_SIZE, SLOT_SIZE);
		}
	}
}
