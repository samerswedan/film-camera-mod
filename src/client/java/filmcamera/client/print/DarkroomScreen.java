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
 * built from vanilla's own textures by {@code tools/textures/darkroom_gui.py}, which documents the layout.
 */
public class DarkroomScreen extends AbstractContainerScreen<DarkroomMenu> {
	private static final Identifier BACKGROUND = FilmCamera.id("textures/gui/container/darkroom.png");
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
		graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0, 0, imageWidth, imageHeight, 256, 256);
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
		if (selected < frames.size()) {
			PrintPaper.draw(graphics, frames.get(selected), x + PREVIEW_X, y + PREVIEW_Y, PREVIEW);
		}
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
