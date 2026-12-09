package filmcamera.client.print;

import java.util.List;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;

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
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.print.DarkroomMenu;
import filmcamera.registry.ModComponents;

/**
 * Darkroom table, built from pieces of vanilla's stonecutter and cartography table: film and paper on the left, the
 * chosen frame as a big negative in the middle with the arrow to the result slot (the picture itself shows only once
 * the print is in your hand and develops in), and along the bottom the roll itself, one
 * long strip of negative film that scrolls sideways (mouse wheel, drag the strip, or the scroll bar under it) to pick a
 * frame from. The mod ships none of the panel's textures.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final Identifier STONECUTTER = Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
	private static final Identifier CARTOGRAPHY = Identifier.withDefaultNamespace("textures/gui/container/cartography_table.png");
	/** Where the inventory part of the stonecutter's panel starts, in this screen and in the stonecutter's texture. */
	private static final int INVENTORY_TOP = 110;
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
	/** The scroll bar under the strip: a sunken track and a handle as long as the share of the roll on show. */
	private static final int TRACK_Y = 98;
	private static final int TRACK_H = 8;
	private static final int HANDLE_MIN_W = 12;
	private static final int HANDLE_LIGHT = 0xFFFFFFFF;
	private static final int HANDLE_FILL = 0xFFC6C6C6;
	private static final int HANDLE_SHADOW = 0xFF555555;
	private static final int HANDLE_DISABLED = 0xFF8B8B8B;
	/** How far the mouse moves on the strip before a press is a drag rather than a click. */
	private static final int DRAG_SLOP = 2;
	/** A frame's image inside its cell: 14 x 9, between the perforations and the edge printing. */
	private static final int FRAME_W = 14;
	private static final int FRAME_H = 9;
	private static final int FRAME_TOP = 5;
	/** The unexposed film after the last frame, cut square, and the shadow of its cut end. */
	private static final int TAIL_W = 7;
	/** How much of the square photo's height the frame shows, keeping the frame's shape. */
	private static final int FRAME_SOURCE_H = 256 * FRAME_H / FRAME_W;
	/**
	 * Colour negative film: the orange base, its shadow line, edge printing, the lit top edge, the shadowed bottom
	 * edge, and the far wall of each perforation.
	 */
	private static final int[] COLOR_FILM = {0xFFC77A43, 0xFFAE6534, 0xFF7A3E1A, 0xFFD6925C, 0xFF965428, 0xFFA05C2E};
	/** Black & white film: a clear, slightly fogged grey base, in the same order. */
	private static final int[] BW_FILM = {0xFFB4B1A6, 0xFF99968C, 0xFF56544E, 0xFFC8C5BB, 0xFF85837A, 0xFF9F9C92};
	private static final int BASE = 0;
	private static final int EDGE = 1;
	private static final int PRINT = 2;
	private static final int EDGE_LIGHT = 3;
	private static final int EDGE_SHADOW = 4;
	private static final int HOLE_RIM = 5;
	/** The chosen frame is pressed into the strip, in the colours of the stonecutter's chosen recipe. */
	private static final int PRESSED_DARK = 0xFF211D17;
	private static final int PRESSED_LIGHT = 0xFF6B614C;
	private static final int PRESSED_SHADE = 0x50000000;
	/** The frame under the mouse is lightened the way an inventory slot is (vanilla's slot highlight). */
	private static final int HOVER_HIGHLIGHT = 0x60FFFFFF;
	/** The chosen frame, big: a piece of the film 54 x 54 with its 48 x 38 image. */
	private static final int NEGATIVE_X = 60;
	private static final int NEGATIVE_Y = 17;
	private static final int NEGATIVE_W = 54;
	private static final int NEGATIVE_H = 54;
	private static final int BIG_FRAME_W = 48;
	private static final int BIG_FRAME_H = 38;
	/** Colour negatives have the orange mask of real colour film. */
	private static final int COLOR_NEGATIVE_TINT = 0xFFFFB070;

	/** How far the strip is scrolled, in pixels from its first frame. */
	private int scrollPx;
	private boolean pressedOnStrip;
	private boolean pressedOnTrack;
	private double handleGrab;
	private boolean dragging;
	private double pressX;
	private int pressScroll;
	private List<UUID> shownFrames = List.of();

	public DarkroomScreen(DarkroomMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 206);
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
		int[] film = color ? COLOR_FILM : BW_FILM;
		for (int index = scrollPx / CELL_W; index < frames.size() && frameX(index) < x + STRIP_X + STRIP_W; index++) {
			drawFrame(graphics, frameX(index), y + STRIP_Y, frames.get(index), index + 1, color, film);
		}
		if (!frames.isEmpty()) {
			drawTail(graphics, frameX(frames.size()), y + STRIP_Y, film);
		}
		if (selected >= 0 && selected < frames.size()) {
			drawPressed(graphics, frameX(selected) + 1, y + STRIP_Y + FRAME_TOP, frames.get(selected), color);
		}
		// The frame under the mouse is lightened the way a hovered inventory slot is.
		if (hovered >= 0 && hovered != selected) {
			int hx = frameX(hovered) + 1;
			int hy = y + STRIP_Y + FRAME_TOP;
			graphics.fill(hx, hy, hx + FRAME_W, hy + FRAME_H, HOVER_HIGHLIGHT);
		}
		graphics.disableScissor();
		drawScrollBar(graphics, x, y);
		if (selected >= 0 && selected < frames.size()) {
			drawBigNegative(graphics, x + NEGATIVE_X, y + NEGATIVE_Y, frames.get(selected), color);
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
		sunken(graphics, x + STRIP_BOX_X, y + STRIP_BOX_Y, STRIP_W + 2, STRIP_H + 2);
	}

	/**
	 * One frame of the roll as a piece of a real negative strip, 16 x 18, lit from above like the rest of the GUI: a
	 * light top edge, square perforations whose far wall catches the light, a shadow line over the frame's negative
	 * image, edge printing under it, a second row of perforations and a shadowed bottom edge. Consecutive frames line
	 * up into one strip.
	 */
	private static void drawFrame(GuiGraphicsExtractor graphics, int x, int y, UUID frame, int number, boolean color,
		int[] film) {
		graphics.fill(x, y, x + CELL_W, y + STRIP_H, film[BASE]);
		graphics.fill(x, y, x + CELL_W, y + 1, film[EDGE_LIGHT]);
		perforations(graphics, x, y + 1);
		for (int dx = 1; dx < CELL_W; dx += 4) {
			graphics.fill(x + dx, y + 3, x + dx + 2, y + 4, film[HOLE_RIM]);
		}
		graphics.fill(x + 1, y + 4, x + CELL_W - 1, y + 5, film[EDGE]);
		image(graphics, x + 1, y + FRAME_TOP, frame, color);
		// Edge printing: a dash and a dot or two for the frame number, too small to read, as on real film.
		graphics.fill(x + 2, y + 14, x + 5, y + 15, film[PRINT]);
		for (int dot = 0; dot < 1 + number % 2; dot++) {
			graphics.fill(x + 7 + dot * 2, y + 14, x + 8 + dot * 2, y + 15, film[PRINT]);
		}
		perforations(graphics, x, y + 15);
		graphics.fill(x, y + STRIP_H - 1, x + CELL_W, y + STRIP_H, film[EDGE_SHADOW]);
	}

	/** The end of the roll: a little unexposed film with a perforation top and bottom, cut square. */
	private static void drawTail(GuiGraphicsExtractor graphics, int x, int y, int[] film) {
		int w = TAIL_W - 1;
		graphics.fill(x, y, x + w, y + STRIP_H, film[BASE]);
		graphics.fill(x, y, x + w, y + 1, film[EDGE_LIGHT]);
		graphics.fill(x, y + STRIP_H - 1, x + w, y + STRIP_H, film[EDGE_SHADOW]);
		graphics.fill(x + 1, y + 1, x + 3, y + 3, SUNKEN_FILL);
		graphics.fill(x + 1, y + 15, x + 3, y + 17, SUNKEN_FILL);
		graphics.fill(x + w, y, x + TAIL_W, y + STRIP_H, film[EDGE_SHADOW]);
	}

	/**
	 * The chosen frame pressed into the strip, as the stonecutter draws its chosen recipe: dark above and to the left,
	 * a lighter lip below and to the right, and the image a shade darker.
	 */
	private static void drawPressed(GuiGraphicsExtractor graphics, int fx, int fy, UUID frame, boolean color) {
		graphics.fill(fx - 1, fy - 1, fx + FRAME_W + 1, fy + FRAME_H + 1, PRESSED_DARK);
		graphics.fill(fx, fy + FRAME_H, fx + FRAME_W + 1, fy + FRAME_H + 1, PRESSED_LIGHT);
		graphics.fill(fx + FRAME_W, fy, fx + FRAME_W + 1, fy + FRAME_H + 1, PRESSED_LIGHT);
		image(graphics, fx, fy, frame, color);
		graphics.fill(fx, fy, fx + FRAME_W, fy + FRAME_H, PRESSED_SHADE);
	}

	/** The middle of the square photo's negative, cut to the frame's 35 mm-like shape. */
	private static void image(GuiGraphicsExtractor graphics, int x, int y, UUID frame, boolean color) {
		float v = (256 - FRAME_SOURCE_H) / 2.0F;
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.negative(frame), x, y, 0, v,
			FRAME_W, FRAME_H, 256, FRAME_SOURCE_H, 256, 256, color ? COLOR_NEGATIVE_TINT : 0xFFFFFFFF);
	}

	/**
	 * The chosen frame as a big piece of the same film, as you would look at a negative over a light: the film base
	 * with a row of perforations above and below, and the frame's negative image between them.
	 */
	private static void drawBigNegative(GuiGraphicsExtractor graphics, int x, int y, UUID frame, boolean color) {
		int[] film = color ? COLOR_FILM : BW_FILM;
		graphics.fill(x, y, x + NEGATIVE_W, y + NEGATIVE_H, film[BASE]);
		graphics.fill(x, y, x + NEGATIVE_W, y + 1, film[EDGE_LIGHT]);
		graphics.fill(x, y + NEGATIVE_H - 1, x + NEGATIVE_W, y + NEGATIVE_H, film[EDGE_SHADOW]);
		for (int hx = x + 2; hx + 3 <= x + NEGATIVE_W - 1; hx += 6) {   // perforations: 3 x 3, every 6 px
			graphics.fill(hx, y + 2, hx + 3, y + 5, SUNKEN_FILL);
			graphics.fill(hx, y + 5, hx + 3, y + 6, film[HOLE_RIM]);
			graphics.fill(hx, y + NEGATIVE_H - 6, hx + 3, y + NEGATIVE_H - 3, SUNKEN_FILL);
		}
		int ix = x + (NEGATIVE_W - BIG_FRAME_W) / 2;
		int iy = y + (NEGATIVE_H - BIG_FRAME_H) / 2;
		int sourceH = 256 * BIG_FRAME_H / BIG_FRAME_W;
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.negative(frame), ix, iy, 0, (256 - sourceH) / 2.0F,
			BIG_FRAME_W, BIG_FRAME_H, 256, sourceH, 256, 256, color ? COLOR_NEGATIVE_TINT : 0xFFFFFFFF);
	}

	/** Two rows of square 2 x 2 perforations every 4 px; the sheet's dark background shows through the holes. */
	private static void perforations(GuiGraphicsExtractor graphics, int x, int y) {
		for (int dx = 1; dx < CELL_W; dx += 4) {
			graphics.fill(x + dx, y, x + dx + 2, y + 2, SUNKEN_FILL);
		}
	}

	/** A sunken box in the colours of the stonecutter's recipe area. */
	private static void sunken(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh) {
		graphics.fill(bx, by, bx + bw - 1, by + 1, SUNKEN_DARK);
		graphics.fill(bx, by, bx + 1, by + bh - 1, SUNKEN_DARK);
		graphics.fill(bx + 1, by + bh - 1, bx + bw, by + bh, SUNKEN_LIGHT);
		graphics.fill(bx + bw - 1, by + 1, bx + bw, by + bh, SUNKEN_LIGHT);
		graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, SUNKEN_FILL);
	}

	/**
	 * The scroll bar under the strip, in vanilla's button colours: its handle is as long as the share of the roll the
	 * strip shows, and sits where the strip is scrolled to. Greyed out when the whole roll fits.
	 */
	private void drawScrollBar(GuiGraphicsExtractor graphics, int x, int y) {
		sunken(graphics, x + STRIP_BOX_X, y + TRACK_Y, STRIP_W + 2, TRACK_H);
		int hx = handleX();
		int hy = y + TRACK_Y + 1;
		int hw = handleW();
		int hh = TRACK_H - 2;
		if (maxScroll() == 0) {
			graphics.fill(hx, hy, hx + hw, hy + hh, HANDLE_DISABLED);
			return;
		}
		graphics.fill(hx, hy, hx + hw, hy + hh, HANDLE_SHADOW);
		graphics.fill(hx, hy, hx + hw - 1, hy + hh - 1, HANDLE_LIGHT);
		graphics.fill(hx + 1, hy + 1, hx + hw - 1, hy + hh - 1, HANDLE_FILL);
	}

	private int handleW() {
		int total = Math.max(1, frames().size() * CELL_W);
		return Mth.clamp(STRIP_W * STRIP_W / Math.max(total, STRIP_W), HANDLE_MIN_W, STRIP_W);
	}

	private int handleX() {
		int travel = STRIP_W - handleW();
		int max = maxScroll();
		return leftPos + STRIP_X + (max == 0 ? 0 : Math.round(travel * scrollPx / (float) max));
	}

	private boolean onTrack(double mouseX, double mouseY) {
		double dx = mouseX - (leftPos + STRIP_X);
		double dy = mouseY - (topPos + TRACK_Y);
		return dx >= 0 && dx < STRIP_W && dy >= 0 && dy < TRACK_H;
	}

	/** Scrolls so the handle's grabbed point is under the mouse. */
	private void dragHandle(double mouseX) {
		int travel = STRIP_W - handleW();
		if (travel > 0) {
			double left = mouseX - handleGrab - (leftPos + STRIP_X);
			setScroll((int) Math.round(left / travel * maxScroll()));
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
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && onStrip(event.x(), event.y())) {
			pressedOnStrip = true;
			dragging = false;
			pressX = event.x();
			pressScroll = scrollPx;
			return true;
		}
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && onTrack(event.x(), event.y()) && maxScroll() > 0) {
			pressedOnTrack = true;
			// Grabbing the handle keeps the point grabbed under the mouse; clicking the track centres the handle there.
			double into = event.x() - handleX();
			handleGrab = into >= 0 && into < handleW() ? into : handleW() / 2.0;
			dragHandle(event.x());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (pressedOnTrack) {
			dragHandle(event.x());
			return true;
		}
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
		if (pressedOnTrack) {
			pressedOnTrack = false;
			return true;
		}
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
		// Up to the tail, so the end of a long roll shows where the film is cut.
		int frames = frames().size();
		return frames == 0 ? 0 : Math.max(0, frames * CELL_W + TAIL_W - STRIP_W);
	}

	private void setScroll(int px) {
		scrollPx = Mth.clamp(px, 0, maxScroll());
	}

	/** Scrolls the strip: 0 shows the first frames, 1 the last. Public for the screenshot test. */
	public void scrollTo(float offs) {
		setScroll(Math.round(Mth.clamp(offs, 0.0F, 1.0F) * maxScroll()));
	}

	/** The middle of frame {@code index} on screen, as {x, y}, wherever the strip is scrolled. Public for the test. */
	public int[] frameCentre(int index) {
		return new int[] {frameX(index) + CELL_W / 2, topPos + STRIP_Y + STRIP_H / 2};
	}

	/** The middle of the scroll bar's track, at a fraction {@code along} of its width, as {x, y}. Public for the test. */
	public int[] trackPoint(float along) {
		return new int[] {leftPos + STRIP_X + Math.round(along * (STRIP_W - 1)), topPos + TRACK_Y + TRACK_H / 2};
	}

	/** The first frame shown whole on the strip. Public for the screenshot test. */
	public int firstShownFrame() {
		return (scrollPx + CELL_W - 1) / CELL_W;
	}
}
