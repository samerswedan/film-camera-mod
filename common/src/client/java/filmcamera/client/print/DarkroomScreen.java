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
 * Darkroom table, built from pieces of vanilla's stonecutter and cartography table: film and paper on the left, the
 * chosen frame as a print in the middle with the arrow to the result slot, and along the bottom the roll itself, one
 * long strip of negative film that scrolls sideways (mouse wheel, or drag it) to pick a frame from. The mod ships none
 * of the panel's textures.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final Identifier STONECUTTER = Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
	private static final Identifier CARTOGRAPHY = Identifier.withDefaultNamespace("textures/gui/container/cartography_table.png");
	/** Where the inventory part of the stonecutter's panel starts, in this screen and in the stonecutter's texture. */
	private static final int INVENTORY_TOP = 102;
	private static final int STONECUTTER_INVENTORY_TOP = 70;

	private static final int CELL_W = 16;
	/** The sunken slot the strip runs along, and the strip inside it: ten frames show at once. */
	private static final int STRIP_BOX_X = 7;
	private static final int STRIP_BOX_Y = 76;
	private static final int STRIP_X = 8;
	private static final int STRIP_Y = 77;
	private static final int STRIP_W = 160;
	private static final int STRIP_H = 18;
	/** The stonecutter's sunken recipe area: its shadowed and lit edges and its fill. */
	private static final int SUNKEN_DARK = 0xFF373737;
	private static final int SUNKEN_LIGHT = 0xFFFFFFFF;
	private static final int SUNKEN_FILL = 0xFF51493A;
	/** How far the mouse moves on the strip before a press is a drag rather than a click. */
	private static final int DRAG_SLOP = 2;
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
	private static final int PREVIEW_X = 64;
	private static final int PREVIEW_Y = 21;
	private static final int PREVIEW = 46;
	/** Colour negatives have the orange mask of real colour film. */
	private static final int COLOR_NEGATIVE_TINT = 0xFFFFB070;

	/** How far the strip is scrolled, in pixels from its first frame. */
	private int scrollPx;
	private boolean pressedOnStrip;
	private boolean dragging;
	private double pressX;
	private int pressScroll;
	private List<UUID> shownFrames = List.of();

	public DarkroomScreen(DarkroomMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 198);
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
		// A different roll starts the strip at its first frame, as the stonecutter starts a new input at the top.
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

		List<UUID> frames = frames();
		int selected = menu.selectedFrame();
		boolean color = isColor();
		int hovered = dragging ? -1 : frameAt(mouseX, mouseY);
		graphics.enableScissor(x + STRIP_X, y + STRIP_Y, x + STRIP_X + STRIP_W, y + STRIP_Y + STRIP_H);
		for (int index = scrollPx / CELL_W; index < frames.size() && frameX(index) < x + STRIP_X + STRIP_W; index++) {
			drawFrame(graphics, frameX(index), y + STRIP_Y, frames.get(index), index + 1, color, index == selected, index == hovered);
		}
		graphics.disableScissor();
		if (selected >= 0 && selected < frames.size()) {
			PrintPaper.draw(graphics, frames.get(selected), x + PREVIEW_X, y + PREVIEW_Y, PREVIEW);
		}
	}

	/**
	 * The stonecutter's panel made taller: its top edge, its plain middle row repeated, and its inventory half; then
	 * the film and paper slots, the cartography table's arrow and the stonecutter's big result slot, and the sunken
	 * slot the film strip runs along, drawn in the colours of the stonecutter's recipe area.
	 */
	private void drawPanel(GuiGraphicsExtractor graphics, int x, int y) {
		piece(graphics, STONECUTTER, x, y, 0, 0, imageWidth, 14);
		for (int row = 14; row < INVENTORY_TOP; row++) {
			piece(graphics, STONECUTTER, x, y + row, 0, 10, imageWidth, 1);
		}
		piece(graphics, STONECUTTER, x, y + INVENTORY_TOP, 0, STONECUTTER_INVENTORY_TOP, imageWidth, imageHeight - INVENTORY_TOP);
		piece(graphics, STONECUTTER, x + 15, y + 19, 7, 83, 18, 18);    // film slot
		piece(graphics, STONECUTTER, x + 15, y + 47, 7, 83, 18, 18);    // paper slot
		piece(graphics, CARTOGRAPHY, x + 118, y + 37, 38, 34, 22, 15);  // arrow to the result
		piece(graphics, STONECUTTER, x + 143, y + 32, 138, 28, 26, 26); // big result slot
		int bx = x + STRIP_BOX_X;
		int by = y + STRIP_BOX_Y;
		int bw = STRIP_W + 2;
		int bh = STRIP_H + 2;
		graphics.fill(bx, by, bx + bw - 1, by + 1, SUNKEN_DARK);
		graphics.fill(bx, by, bx + 1, by + bh - 1, SUNKEN_DARK);
		graphics.fill(bx + 1, by + bh - 1, bx + bw, by + bh, SUNKEN_LIGHT);
		graphics.fill(bx + bw - 1, by + 1, bx + bw, by + bh, SUNKEN_LIGHT);
		graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, SUNKEN_FILL);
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

	private int frameX(int index) {
		return leftPos + STRIP_X + index * CELL_W - scrollPx;
	}

	private boolean onStrip(double mouseX, double mouseY) {
		double dx = mouseX - (leftPos + STRIP_X);
		double dy = mouseY - (topPos + STRIP_Y);
		return dx >= 0 && dx < STRIP_W && dy >= 0 && dy < STRIP_H;
	}

	/** The frame under the mouse, or -1. */
	private int frameAt(double mouseX, double mouseY) {
		if (!onStrip(mouseX, mouseY)) {
			return -1;
		}
		int index = (int) Math.floor((mouseX - (leftPos + STRIP_X) + scrollPx) / CELL_W);
		return index >= 0 && index < frames().size() ? index : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && onStrip(event.x(), event.y())) {
			pressedOnStrip = true;
			dragging = false;
			pressX = event.x();
			pressScroll = scrollPx;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (pressedOnStrip) {
			if (Math.abs(event.x() - pressX) > DRAG_SLOP) {
				dragging = true;
			}
			if (dragging) {
				setScroll(pressScroll - (int) Math.round(event.x() - pressX));
			}
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (pressedOnStrip) {
			pressedOnStrip = false;
			boolean wasDrag = dragging;
			dragging = false;
			int index = frameAt(event.x(), event.y());
			if (!wasDrag && index >= 0 && menu.clickMenuButton(minecraft.player, index)) {
				minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (super.mouseScrolled(x, y, scrollX, scrollY)) {
			return true;
		}
		// A frame a notch, snapping to whole frames.
		double notches = scrollY != 0 ? scrollY : -scrollX;
		if (notches != 0) {
			int steps = Math.max(1, (int) Math.abs(Math.round(notches)));
			int frame = Math.round(scrollPx / (float) CELL_W) - (int) Math.signum(notches) * steps;
			setScroll(frame * CELL_W);
		}
		return true;
	}

	private int maxScroll() {
		return Math.max(0, frames().size() * CELL_W - STRIP_W);
	}

	private void setScroll(int px) {
		scrollPx = Mth.clamp(px, 0, maxScroll());
	}

	/** Scrolls the strip: 0 shows the first frames, 1 the last. Public for the screenshot test. */
	public void scrollTo(float offs) {
		setScroll(Math.round(Mth.clamp(offs, 0.0F, 1.0F) * maxScroll()));
	}

	/** The first frame shown whole on the strip. Public for the screenshot test. */
	public int firstShownFrame() {
		return (scrollPx + CELL_W - 1) / CELL_W;
	}
}
