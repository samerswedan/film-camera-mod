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
 * Darkroom table, laid out like vanilla's stonecutter and cartography table: film and paper on the left, the roll as
 * strips of negative film to pick a frame from, and the chosen frame as a print above the result slot. The panel is
 * drawn piece by piece from vanilla's own stonecutter and cartography table textures, so the mod ships none of them.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final Identifier STONECUTTER = Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
	private static final Identifier CARTOGRAPHY = Identifier.withDefaultNamespace("textures/gui/container/cartography_table.png");
	/** Where the inventory part of the stonecutter's panel starts, in this screen and in the stonecutter's texture. */
	private static final int INVENTORY_TOP = 94;
	private static final int STONECUTTER_INVENTORY_TOP = 70;
	private static final Identifier SCROLLER = Identifier.withDefaultNamespace("container/stonecutter/scroller");
	private static final Identifier SCROLLER_DISABLED = Identifier.withDefaultNamespace("container/stonecutter/scroller_disabled");

	private static final int COLUMNS = 4;
	private static final int ROWS = 3;
	private static final int CELLS = COLUMNS * ROWS;
	private static final int CELL_W = 16;
	private static final int CELL_H = 18;
	private static final int SHEET_X = 40;
	private static final int SHEET_Y = 14;
	/** A frame's image inside its cell: 14 x 11, between the perforation rows. */
	private static final int FRAME_W = 14;
	private static final int FRAME_H = 11;
	private static final int FRAME_TOP = 3;
	/** How much of the square photo's height the frame shows, keeping the frame's shape. */
	private static final int FRAME_SOURCE_H = 256 * FRAME_H / FRAME_W;
	/** Colour negative film: the orange base and its darker edges and edge printing. */
	private static final int COLOR_BASE = 0xFFC77A43;
	private static final int COLOR_EDGE = 0xFFAE6534;
	private static final int COLOR_EDGE_PRINT = 0xFF7A3E1A;
	/** Black & white film: a clear, slightly fogged grey base. */
	private static final int BW_BASE = 0xFFB4B1A6;
	private static final int BW_EDGE = 0xFF99968C;
	private static final int BW_EDGE_PRINT = 0xFF56544E;
	/** The red grease pencil a chosen frame is marked with, and the pale ring of the frame under the mouse. */
	private static final int GREASE_PENCIL = 0xFFD8282A;
	private static final int HOVER_RING = 0xFFF2EFE6;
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
		boolean color = isColor();
		for (int index = startIndex; index < startIndex + CELLS && index < frames.size(); index++) {
			int cx = cellX(index);
			int cy = cellY(index);
			boolean hovered = mouseX >= cx && mouseY >= cy && mouseX < cx + CELL_W && mouseY < cy + CELL_H;
			drawFrame(graphics, cx, cy, frames.get(index), index + 1, color, index == selected, hovered);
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

	/**
	 * One frame of the roll as a piece of a real negative strip, 16 x 18: the film base (the rebate) with a row of
	 * perforations along the top and bottom, the frame's negative image in the middle, and edge printing under it.
	 * Consecutive frames line up into strips of four, cut where a row ends, with a dark gap between the strips. The
	 * chosen frame is ringed in red grease pencil, as on a real contact sheet; the frame under the mouse gets a pale
	 * ring.
	 */
	private static void drawFrame(GuiGraphicsExtractor graphics, int x, int y, UUID frame, int number, boolean color,
		boolean selected, boolean hovered) {
		int base = color ? COLOR_BASE : BW_BASE;
		int edge = color ? COLOR_EDGE : BW_EDGE;
		int print = color ? COLOR_EDGE_PRINT : BW_EDGE_PRINT;
		graphics.fill(x, y, x + CELL_W, y + 1, edge);
		perforations(graphics, x, y + 1, base);
		graphics.fill(x, y + 2, x + CELL_W, y + 3, base);
		graphics.fill(x, y + FRAME_TOP, x + 1, y + FRAME_TOP + FRAME_H, base);
		graphics.fill(x + CELL_W - 1, y + FRAME_TOP, x + CELL_W, y + FRAME_TOP + FRAME_H, base);
		// The middle of the square photo, cut to the frame's 35 mm-like shape.
		float v = (256 - FRAME_SOURCE_H) / 2.0F;
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.negative(frame), x + 1, y + FRAME_TOP, 0, v,
			FRAME_W, FRAME_H, 256, FRAME_SOURCE_H, 256, 256, color ? COLOR_NEGATIVE_TINT : 0xFFFFFFFF);
		graphics.fill(x, y + 14, x + CELL_W, y + 15, base);
		perforations(graphics, x, y + 15, base);
		graphics.fill(x, y + 16, x + CELL_W, y + 17, edge);
		// Edge printing: a dash and a dot or two for the frame number, too small to read, as on real film.
		graphics.fill(x + 2, y + 16, x + 5, y + 17, print);
		for (int dot = 0; dot < 1 + number % 2; dot++) {
			graphics.fill(x + 6 + dot * 2, y + 16, x + 7 + dot * 2, y + 17, print);
		}
		if (selected) {
			graphics.outline(x, y + 2, CELL_W, FRAME_H + 2, GREASE_PENCIL);
		} else if (hovered) {
			graphics.outline(x, y + 2, CELL_W, FRAME_H + 2, HOVER_RING);
		}
	}

	/** A row of film base with a perforation every 4 px; the sheet's dark background shows through the holes. */
	private static void perforations(GuiGraphicsExtractor graphics, int x, int y, int base) {
		for (int dx = 0; dx < CELL_W; dx += 4) {
			graphics.fill(x + dx, y, x + dx + 1, y + 1, base);
			graphics.fill(x + dx + 3, y, x + dx + 4, y + 1, base);
		}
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
