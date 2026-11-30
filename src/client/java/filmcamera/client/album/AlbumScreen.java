package filmcamera.client.album;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import filmcamera.FilmCamera;
import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.net.ModPayloads.AlbumAddPayload;
import filmcamera.net.ModPayloads.AlbumCaptionPayload;
import filmcamera.net.ModPayloads.AlbumRemovePayload;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * A green leather album with brass rings, lying open on two pages: one photo per page held by photo
 * corners, its caption underneath, a page number at the foot, page arrows in the bottom corners, and the
 * buttons under the album. Editable for an album in hand (add, remove, caption — each change is a request
 * the server checks); read-only for one on a lectern.
 */
public class AlbumScreen extends Screen {
	private static final Identifier ALBUM_TEXTURE = FilmCamera.id("textures/gui/album.png");
	private static final int TEXTURE_W = 512;
	private static final int TEXTURE_H = 256;
	private static final int ALBUM_W = 300;
	private static final int ALBUM_H = 180;
	private static final int ALBUM_TOP = 2;
	/** Centre line of each page, from the album's left edge (pages run x 9-146 and 154-291, y 8-167). */
	private static final int[] PAGE_CENTRE = {78, 222};
	private static final int PAGE_TEXT_WIDTH = 114;
	private static final int PAGE_NUMBER_Y = 156;
	private static final int PAGE_BUTTON_Y = 152;
	private static final int PAGE_BACK_X = 15;
	private static final int PAGE_FORWARD_X = 262;
	private static final int MENU_BUTTON_WIDTH = 98;

	private static final int PHOTO = 96;
	private static final int BORDER = 2;
	private static final int PHOTO_Y = 22;
	private static final int CAPTION_Y = PHOTO_Y + PHOTO + BORDER + 7;
	private static final int CAPTION_LINES = 2;
	private static final int PHOTO_CORNER = 9;
	private static final int PRINT = 0xFFFBF9F3;
	private static final int SHADOW = 0x40000000;
	private static final int MOUNT = 0xFF1C2318;
	private static final int MOUNT_EDGE = 0xFF3A4733;
	private static final int INK = 0xFF000000;
	private static final int FAINT_INK = 0xFF6E685C;
	private static final int HINT = 0xFF8A8478;

	private final Supplier<AlbumContents> source;
	private final boolean editable;
	/** Captions typed but not yet sent, by entry index. */
	private final Map<Integer, String> pendingCaptions = new HashMap<>();
	/** Which pair of pages is open: entries 2 * spread and 2 * spread + 1. */
	private int spread;
	private List<UUID> shownPhotos = List.of();
	private Button addButton;
	private final EditBox[] captions = new EditBox[2];

	private AlbumScreen(Supplier<AlbumContents> source, boolean editable) {
		super(Component.translatable("filmcamera.album.title"));
		this.source = source;
		this.editable = editable;
	}

	/** The album the player is holding; changes are sent to the server. */
	public static AlbumScreen editing(Supplier<AlbumContents> heldAlbum) {
		return new AlbumScreen(heldAlbum, true);
	}

	/** An album on a lectern: look, don't touch. */
	public static AlbumScreen reading(AlbumContents contents) {
		return new AlbumScreen(() -> contents, false);
	}

	private AlbumContents contents() {
		AlbumContents contents = source.get();
		return contents == null ? AlbumContents.EMPTY : contents;
	}

	private int spreadCount() {
		return Math.max(1, (contents().entries().size() + 1) / 2);
	}

	private int left() {
		return (width - ALBUM_W) / 2;
	}

	private int top() {
		return ALBUM_TOP;
	}

	private int menuTop() {
		return top() + ALBUM_H + 2;
	}

	@Override
	protected void init() {
		AlbumContents contents = contents();
		spread = Math.min(spread, spreadCount() - 1);
		shownPhotos = photoIds(contents);
		int left = left();
		int top = top();

		addRenderableWidget(new PageButton(left + PAGE_FORWARD_X, top + PAGE_BUTTON_Y, true, b -> turn(1), true)).visible = spread < spreadCount() - 1;
		addRenderableWidget(new PageButton(left + PAGE_BACK_X, top + PAGE_BUTTON_Y, false, b -> turn(-1), true)).visible = spread > 0;

		captions[0] = null;
		captions[1] = null;
		if (!editable) {
			addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds((width - 200) / 2, menuTop(), 200, 20).build());
			return;
		}
		for (int side = 0; side < 2; side++) {
			int index = spread * 2 + side;
			int centre = left + PAGE_CENTRE[side];
			// One Remove under each page, for the photo on that page.
			addRenderableWidget(Button.builder(Component.translatable("filmcamera.album.remove"), b -> removePhoto(index))
				.bounds(centre - MENU_BUTTON_WIDTH / 2, menuTop(), MENU_BUTTON_WIDTH, 20).build())
				.active = index < contents.entries().size();
			if (index < contents.entries().size()) {
				// Typed straight onto the page; the hint is drawn by this screen so it matches the page text.
				EditBox caption = new EditBox(font, centre - PAGE_TEXT_WIDTH / 2, top + CAPTION_Y, PAGE_TEXT_WIDTH, 9,
					Component.translatable("filmcamera.album.caption_hint"));
				caption.setBordered(false);
				caption.setCentered(true);
				caption.setTextShadow(false);
				caption.setTextColor(INK);
				caption.setMaxLength(AlbumContents.MAX_CAPTION);
				caption.setValue(pendingCaptions.getOrDefault(index, contents.entries().get(index).caption()));
				caption.setResponder(text -> pendingCaptions.put(index, text));
				captions[side] = addRenderableWidget(caption);
			}
		}
		int menuLeft = (width - 200) / 2;
		addButton = addRenderableWidget(Button.builder(Component.translatable("filmcamera.album.add"), b -> addPhoto())
			.bounds(menuLeft, menuTop() + 24, MENU_BUTTON_WIDTH, 20).build());
		updateAddButton();
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
			.bounds(menuLeft + 200 - MENU_BUTTON_WIDTH, menuTop() + 24, MENU_BUTTON_WIDTH, 20).build());
	}

	private static List<UUID> photoIds(AlbumContents contents) {
		List<UUID> ids = new ArrayList<>();
		for (AlbumEntry entry : contents.entries()) {
			ids.add(entry.photo().id());
		}
		return ids;
	}

	private void turn(int delta) {
		flushCaptions();
		spread = Math.clamp(spread + delta, 0, spreadCount() - 1);
		rebuildWidgets();
	}

	/** The first slot holding a print that can go in the album, or -1. */
	private int photoSlot() {
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).is(ModItems.PHOTO) && inventory.getItem(slot).has(ModComponents.PHOTO)) {
				return slot;
			}
		}
		return -1;
	}

	/** Greyed out, with a reason on hover, when the album is full or there is nothing to add. */
	private void updateAddButton() {
		boolean full = contents().isFull();
		boolean noPhoto = photoSlot() < 0;
		addButton.active = !full && !noPhoto;
		addButton.setTooltip(noPhoto && !full ? Tooltip.create(Component.translatable("filmcamera.album.no_photo")) : null);
	}

	private void addPhoto() {
		int slot = photoSlot();
		if (slot < 0) {
			return;
		}
		flushCaptions();
		ClientPlayNetworking.send(new AlbumAddPayload(slot));
		// Open the pages the new photo lands on once the server's update arrives.
		spread = contents().entries().size() / 2;
	}

	private void removePhoto(int index) {
		flushCaptions();
		ClientPlayNetworking.send(new AlbumRemovePayload(index));
	}

	/** Sends captions that changed. Called before anything that rebuilds or shifts the entries. */
	private void flushCaptions() {
		if (!editable) {
			return;
		}
		List<AlbumEntry> entries = contents().entries();
		pendingCaptions.forEach((index, text) -> {
			if (index < entries.size() && !AlbumEntry.sanitize(text).equals(entries.get(index).caption())) {
				ClientPlayNetworking.send(new AlbumCaptionPayload(index, text));
			}
		});
		pendingCaptions.clear();
	}

	@Override
	public void tick() {
		super.tick();
		// The album changes when the server confirms an add or remove; redraw the widgets for it.
		if (!photoIds(contents()).equals(shownPhotos)) {
			pendingCaptions.clear();
			rebuildWidgets();
		} else if (addButton != null) {
			updateAddButton();
		}
	}

	@Override
	public void removed() {
		flushCaptions();
		super.removed();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		graphics.blit(RenderPipelines.GUI_TEXTURED, ALBUM_TEXTURE, left(), top(), 0, 0, ALBUM_W, ALBUM_H, TEXTURE_W, TEXTURE_H);
	}

	/** Four dark paper corners holding the print onto the page, like an old album. */
	private static void photoCorners(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
		for (int i = 0; i < PHOTO_CORNER; i++) {
			int run = PHOTO_CORNER - i;
			int colour = i == 0 ? MOUNT_EDGE : MOUNT;
			graphics.fill(x0, y0 + i, x0 + run, y0 + i + 1, colour);
			graphics.fill(x1 - run, y0 + i, x1, y0 + i + 1, colour);
			graphics.fill(x0, y1 - i - 1, x0 + run, y1 - i, colour);
			graphics.fill(x1 - run, y1 - i - 1, x1, y1 - i, colour);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		int left = left();
		int top = top();
		List<AlbumEntry> entries = contents().entries();
		if (entries.isEmpty()) {
			Component empty = Component.translatable("filmcamera.album.empty");
			graphics.text(font, empty, left + PAGE_CENTRE[0] - font.width(empty) / 2, top + PHOTO_Y + PHOTO / 2 - 4, INK, false);
		}
		for (int side = 0; side < 2; side++) {
			int index = spread * 2 + side;
			int centre = left + PAGE_CENTRE[side];
			String number = Integer.toString(index + 1);
			graphics.text(font, number, centre - font.width(number) / 2, top + PAGE_NUMBER_Y, FAINT_INK, false);
			if (index >= entries.size()) {
				continue;
			}
			AlbumEntry entry = entries.get(index);
			int px = centre - PHOTO / 2;
			int py = top + PHOTO_Y;
			graphics.fill(px - BORDER + 1, py - BORDER + 1, px + PHOTO + BORDER + 1, py + PHOTO + BORDER + 1, SHADOW);
			graphics.fill(px - BORDER, py - BORDER, px + PHOTO + BORDER, py + PHOTO + BORDER, PRINT);
			graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.get(entry.photo().id()), px, py, 0, 0, PHOTO, PHOTO, 256, 256, 256, 256);
			photoCorners(graphics, px - BORDER - 1, py - BORDER - 1, px + PHOTO + BORDER + 1, py + PHOTO + BORDER + 1);

			EditBox caption = captions[side];
			if (caption != null) {
				if (caption.getValue().isEmpty() && !caption.isFocused()) {
					Component hint = Component.translatable("filmcamera.album.caption_hint");
					graphics.text(font, hint, centre - font.width(hint) / 2, top + CAPTION_Y, HINT, false);
				}
				continue;
			}
			List<FormattedCharSequence> lines = font.split(Component.literal(entry.caption()), PAGE_TEXT_WIDTH);
			for (int i = 0; i < Math.min(CAPTION_LINES, lines.size()); i++) {
				FormattedCharSequence line = lines.get(i);
				graphics.text(font, line, centre - font.width(line) / 2, top + CAPTION_Y + i * 9, INK, false);
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
