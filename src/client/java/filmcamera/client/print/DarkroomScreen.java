package filmcamera.client.print;

import java.util.List;
import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

import filmcamera.client.photo.PhotoTextures;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.print.DarkroomMenu;
import filmcamera.print.PrintService;
import filmcamera.registry.ModComponents;

/**
 * Darkroom table: a strip of negatives along the bottom, the selected frame as a positive in the middle,
 * prev/next/print buttons, and slots for film, paper and the print.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final int PANEL = 0xFFC6C6C6;
	private static final int LIGHT = 0xFFFFFFFF;
	private static final int DARK = 0xFF555555;
	private static final int SLOT = 0xFF8B8B8B;
	private static final int SLOT_DARK = 0xFF373737;
	private static final int SAFELIGHT = 0xFF2A0B0B;
	private static final int PREVIEW = 56;
	private static final int THUMB = 18;

	private Button previous;
	private Button next;
	private Button print;

	public DarkroomScreen(DarkroomMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 222);
		inventoryLabelY = imageHeight - 94;
	}

	@Override
	protected void init() {
		super.init();
		previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> press(DarkroomMenu.BUTTON_PREVIOUS))
			.bounds(leftPos + 34, topPos + 35, 16, 20).build());
		next = addRenderableWidget(Button.builder(Component.literal(">"), b -> press(DarkroomMenu.BUTTON_NEXT))
			.bounds(leftPos + 126, topPos + 35, 16, 20).build());
		print = addRenderableWidget(Button.builder(Component.translatable("filmcamera.darkroom.print"), b -> press(DarkroomMenu.BUTTON_PRINT))
			.bounds(leftPos + 60, topPos + 106, 56, 20).build());
		updateButtons();
	}

	private void press(int button) {
		minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateButtons();
	}

	private void updateButtons() {
		int frames = PrintService.frameCount(menu.film());
		previous.active = frames > 1;
		next.active = frames > 1;
		// With no film there is nothing to step through, and the arrows would cover the hint text.
		previous.visible = frames > 0;
		next.visible = frames > 0;
		print.active = frames > 0 && menu.getSlot(DarkroomMenu.PAPER_SLOT).getItem().is(Items.PAPER);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int x = leftPos;
		int y = topPos;
		bevel(graphics, x, y, imageWidth, imageHeight, PANEL, LIGHT, DARK);
		// Safelit work area behind the preview and the strip.
		graphics.fill(x + 7, y + 14, x + imageWidth - 7, y + 105, SAFELIGHT);
		for (Slot slot : menu.slots) {
			bevel(graphics, x + slot.x - 1, y + slot.y - 1, 18, 18, SLOT, SLOT_DARK, LIGHT);
		}

		FilmRollContents film = menu.film().get(ModComponents.FILM_ROLL);
		int frames = PrintService.frameCount(menu.film());
		if (film == null || frames == 0) {
			graphics.centeredText(font, Component.translatable("filmcamera.darkroom.insert_film"), x + imageWidth / 2, y + 50, 0xFFD08080);
			return;
		}
		int selected = Math.min(menu.selectedFrame(), frames - 1);
		List<UUID> ids = film.frames();

		// Selected frame as a print.
		int px = x + (imageWidth - PREVIEW) / 2;
		int py = y + 17;
		graphics.fill(px - 2, py - 2, px + PREVIEW + 2, py + PREVIEW + 2, 0xFFF4F0E6);
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.peek(ids.get(selected)), px, py, 0, 0, PREVIEW, PREVIEW, 256, 256, 256, 256);
		graphics.centeredText(font, (selected + 1) + " / " + frames, x + imageWidth / 2, py + PREVIEW + 4, 0xFFE0C0C0);

		// Neighbouring frames as negatives on a film strip: two either side of the selected one.
		int stripY = y + 86;
		int tint = film.type() == FilmType.COLOR ? 0xFFFFB070 : 0xFFFFFFFF;
		for (int offset = -2; offset <= 2; offset++) {
			int index = selected + offset;
			int tx = x + imageWidth / 2 - THUMB / 2 + offset * (THUMB + 4);
			if (index < 0 || index >= frames || offset == 0) {
				continue;
			}
			graphics.fill(tx - 1, stripY - 1, tx + THUMB + 1, stripY + THUMB + 1, 0xFF1A1410);
			graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.negative(ids.get(index)), tx, stripY, 0, 0, THUMB, THUMB, 256, 256, 256, 256, tint);
		}
	}

	private static void bevel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int fill, int topLeft, int bottomRight) {
		graphics.fill(x, y, x + w, y + h, topLeft);
		graphics.fill(x + 1, y + 1, x + w, y + h, bottomRight);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
		graphics.text(font, title, titleLabelX, titleLabelY - 2, 0xFF404040, false);
		graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
	}
}
