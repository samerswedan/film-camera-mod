package filmcamera.client.print;

import java.util.List;
import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import filmcamera.FilmCamera;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.client.photo.PrintPaper;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.print.DarkroomMenu;
import filmcamera.registry.ModComponents;

/**
 * Darkroom table, laid out like vanilla's stonecutter and cartography table: film and paper on the left, the roll as a
 * contact sheet of negatives to pick a frame from, and the chosen frame as a print above the result slot. The panel is
 * drawn piece by piece from vanilla's own stonecutter and cartography table textures, so the mod ships none of them.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final Identifier STONECUTTER = Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
	private static final Identifier CARTOGRAPHY = Identifier.withDefaultNamespace("textures/gui/container/cartography_table.png");
	/** Where the inventory part of the stonecutter's panel starts, in this screen and in the stonecutter's texture. */
	private static final int INVENTORY_TOP = 94;
	private static final int STONECUTTER_INVENTORY_TOP = 70;
	private static final Identifier CELL = Identifier.withDefaultNamespace("container/stonecutter/recipe");
	private static final Identifier CELL_SELECTED = Identifier.withDefaultNamespace("container/stonecutter/recipe_selected");
	private static final Identifier CELL_HIGHLIGHTED = Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted");
	private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/stonecutter/scroller");
	private static final Identifier SCROLLER_DISABLED = Identifier.withDefaultNamespace("container/stonecutter/scroller_disabled");

	private static final int COLUMNS = 4;
	private static final int ROWS = 3;
	private static final int CELLS = COLUMNS * ROWS;
	private static final int CELL_W = 16;
	private static final int CELL_H = 18;
	private static final int SHEET_X = 40;
	private static final int SHEET_Y = 14;
	private static final int NEGATIVE = 14;
	private static final int SCROLLER_X = 107;
	private static final int SCROLLER_Y = 15;
	private static final int SCROLLER_W = 12;
	private static final int SCROLLER_H = 15;
	private static final int TRACK_H = 54;
	private static final int PREVIEW_X = 125;
	private static final int PREVIEW_Y = 17;
	private static final int PREVIEW = 40;
	/** Colour negatives have the orange mask of real colour film. */
	private static final int COLOR_NEGATIVE_TINT = 0xFFFFB070;

	private float scrollOffs;
	private boolean scrolling;
	private int startIndex;
	private List<UUID> shownFrames = List.of();

	public DarkroomScreen(DarkroomMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 190);
		inventoryLabelY = imageHeight - 94;
		titleLabelY--;
	}

	private List<UUID> frames() {
		FilmRollContents film = menu.film().get(ModComponents.FILM_ROLL);
		return film == null ? List.of() : film.frames();
	}

	private boolean isColor() {
		FilmRollContents film = menu.film().get(ModComponents.FILM_ROLL);
		return film != null && film.type() == FilmType.COLOR;
	}

	@Override
	protected void init() {
		super.init();
		PaperSlotHint.refresh();
	}

	@Override
	protected void extractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
		if (slot.index == DarkroomMenu.PAPER_SLOT && slot.getItem().isEmpty()) {
			PaperSlotHint.draw(graphics, slot.x, slot.y);
		}
		super.extractSlot(graphics, slot, mouseX, mouseY);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		// A different roll starts the sheet from the top, as the stonecutter does with a new input.
		List<UUID> frames = frames();
		if (!frames.equals(shownFrames)) {
			shownFrames = List.copyOf(frames);
			scrollTo(0);
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int x = leftPos;
		int y = topPos;
		drawPanel(graphics, x, y);
		int travel = TRACK_H - SCROLLER_H;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, isScrollBarActive() ? SCROLLER : SCROLLER_DISABLED,
			x + SCROLLER_X, y + SCROLLER_Y + (int) (travel * scrollOffs), SCROLLER_W, SCROLLER_H);

		List<UUID> frames = frames();
		int selected = menu.selectedFrame();
		int tint = isColor() ? COLOR_NEGATIVE_TINT : 0xFFFFFFFF;
		for (int index = startIndex; index < startIndex + CELLS && index < frames.size(); index++) {
			int cx = cellX(index);
			int cy = cellY(index);
			boolean hovered = mouseX >= cx && mouseY >= cy && mouseX < cx + CELL_W && mouseY < cy + CELL_H;
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, index == selected ? CELL_SELECTED : hovered ? CELL_HIGHLIGHTED : CELL,
				cx, cy, CELL_W, CELL_H);
			graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.negative(frames.get(index)), cx + 1, cy + 2, 0, 0,
				NEGATIVE, NEGATIVE, 256, 256, 256, 256, tint);
		}
		if (selected >= 0 && selected < frames.size()) {
			PrintPaper.draw(graphics, frames.get(selected), x + PREVIEW_X, y + PREVIEW_Y, PREVIEW);
		}
	}

	/**
	 * The stonecutter's panel made taller: its top edge, its plain middle row repeated, and its inventory half; then
	 * the film and paper slots, the sunken contact sheet and scroller track, the cartography table's arrow and the
	 * stonecutter's big result slot.
	 */
	private void drawPanel(GuiGraphicsExtractor graphics, int x, int y) {
		piece(graphics, STONECUTTER, x, y, 0, 0, imageWidth, 14);
		for (int row = 14; row < INVENTORY_TOP; row++) {
			piece(graphics, STONECUTTER, x, y + row, 0, 10, imageWidth, 1);
		}
		piece(graphics, STONECUTTER, x, y + INVENTORY_TOP, 0, STONECUTTER_INVENTORY_TOP, imageWidth, imageHeight - INVENTORY_TOP);
		piece(graphics, STONECUTTER, x + 15, y + 19, 7, 83, 18, 18);    // film slot
		piece(graphics, STONECUTTER, x + 15, y + 47, 7, 83, 18, 18);    // paper slot
		piece(graphics, STONECUTTER, x + 39, y + 14, 51, 14, 66, 56);   // contact sheet
		piece(graphics, STONECUTTER, x + 106, y + 14, 118, 14, 14, 56); // scroller track
		piece(graphics, CARTOGRAPHY, x + 107, y + 71, 38, 34, 22, 15);  // arrow to the result
		piece(graphics, STONECUTTER, x + 132, y + 64, 138, 28, 26, 26); // big result slot
	}

	private static void piece(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int u, int v, int width, int height) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, 256, 256);
	}

	private int cellX(int index) {
		return leftPos + SHEET_X + (index - startIndex) % COLUMNS * CELL_W;
	}

	private int cellY(int index) {
		return topPos + SHEET_Y + 1 + (index - startIndex) / COLUMNS * CELL_H;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int frames = frames().size();
		for (int index = startIndex; index < startIndex + CELLS && index < frames; index++) {
			double dx = event.x() - cellX(index);
			double dy = event.y() - cellY(index);
			if (dx >= 0 && dy >= 0 && dx < CELL_W && dy < CELL_H && menu.clickMenuButton(minecraft.player, index)) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
				return true;
			}
		}
		double sx = event.x() - (leftPos + SCROLLER_X);
		double sy = event.y() - (topPos + SCROLLER_Y);
		if (sx >= 0 && sx < SCROLLER_W && sy >= 0 && sy < TRACK_H) {
			scrolling = true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (scrolling && isScrollBarActive()) {
			float top = topPos + SCROLLER_Y;
			scrollTo(((float) event.y() - top - SCROLLER_H / 2.0F) / (TRACK_H - SCROLLER_H));
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		scrolling = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (super.mouseScrolled(x, y, scrollX, scrollY)) {
			return true;
		}
		if (isScrollBarActive()) {
			scrollTo(scrollOffs - (float) scrollY / offscreenRows());
		}
		return true;
	}

	/** Scrolls the sheet: 0 shows the first rows, 1 the last. Public for the screenshot test. */
	public void scrollTo(float offs) {
		scrollOffs = isScrollBarActive() ? Mth.clamp(offs, 0.0F, 1.0F) : 0.0F;
		startIndex = (int) (scrollOffs * offscreenRows() + 0.5) * COLUMNS;
	}

	/** The first frame shown on the sheet. Public for the screenshot test. */
	public int firstShownFrame() {
		return startIndex;
	}

	private boolean isScrollBarActive() {
		return frames().size() > CELLS;
	}

	private int offscreenRows() {
		return Math.max(1, (frames().size() + COLUMNS - 1) / COLUMNS - ROWS);
	}
}
