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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.net.ModPayloads.AlbumAddPayload;
import filmcamera.net.ModPayloads.AlbumCaptionPayload;
import filmcamera.net.ModPayloads.AlbumRemovePayload;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Two photos per page with captions. Editable for an album in hand (add, remove, caption — each change is
 * a request the server checks); read-only for one on a lectern.
 */
public class AlbumScreen extends Screen {
	private static final int PANEL_W = 264;
	private static final int PANEL_H = 188;
	private static final int PHOTO = 96;
	private static final int BORDER = 4;
	private static final int COVER = 0xFF5A3A22;
	private static final int PAGE = 0xFFE8DFC8;
	private static final int PRINT = 0xFFF8F5EE;
	private static final int SHADOW = 0xFFA89C82;
	private static final int INK = 0xFF3A2E22;

	private final Supplier<AlbumContents> source;
	private final boolean editable;
	/** Captions typed but not yet sent, by entry index. */
	private final Map<Integer, String> pendingCaptions = new HashMap<>();
	private int page;
	private List<UUID> shownPhotos = List.of();
	private Component status = Component.empty();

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

	private int pageCount() {
		return Math.max(1, (contents().entries().size() + 1) / 2);
	}

	private int left() {
		return (width - PANEL_W) / 2;
	}

	private int top() {
		return (height - PANEL_H) / 2;
	}

	private int photoX(int slot) {
		return left() + 22 + slot * (PHOTO + 2 * BORDER + 20);
	}

	private int photoY() {
		return top() + 22;
	}

	@Override
	protected void init() {
		AlbumContents contents = contents();
		page = Math.min(page, pageCount() - 1);
		shownPhotos = photoIds(contents);
		int bottom = top() + PANEL_H - 24;

		addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1))
			.bounds(left() + 8, bottom, 20, 16).build()).active = page > 0;
		addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1))
			.bounds(left() + PANEL_W - 28, bottom, 20, 16).build()).active = page < pageCount() - 1;

		if (!editable) {
			return;
		}
		Button add = addRenderableWidget(Button.builder(Component.translatable("filmcamera.album.add"), b -> addPhoto())
			.bounds(left() + PANEL_W / 2 - 45, bottom, 90, 16).build());
		add.active = !contents.isFull();

		for (int slot = 0; slot < 2; slot++) {
			int index = page * 2 + slot;
			if (index >= contents.entries().size()) {
				break;
			}
			int x = photoX(slot) - BORDER;
			int w = PHOTO + 2 * BORDER;
			EditBox caption = new EditBox(font, x, photoY() + PHOTO + BORDER + 4, w, 14, Component.translatable("filmcamera.album.caption_hint"));
			caption.setMaxLength(AlbumContents.MAX_CAPTION);
			caption.setValue(pendingCaptions.getOrDefault(index, contents.entries().get(index).caption()));
			caption.setHint(Component.translatable("filmcamera.album.caption_hint"));
			caption.setResponder(text -> pendingCaptions.put(index, text));
			addRenderableWidget(caption);
			addRenderableWidget(Button.builder(Component.translatable("filmcamera.album.remove"), b -> removePhoto(index))
				.bounds(x, photoY() + PHOTO + BORDER + 20, w, 14).build());
		}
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
		page = Math.clamp(page + delta, 0, pageCount() - 1);
		rebuildWidgets();
	}

	private void addPhoto() {
		flushCaptions();
		Inventory inventory = minecraft.player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).is(ModItems.PHOTO) && inventory.getItem(slot).has(ModComponents.PHOTO)) {
				ClientPlayNetworking.send(new AlbumAddPayload(slot));
				status = Component.empty();
				// Show the page the new photo lands on once the server's update arrives.
				page = contents().entries().size() / 2;
				return;
			}
		}
		status = Component.translatable("filmcamera.album.no_photo");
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
		int x = left();
		int y = top();
		graphics.fill(x, y, x + PANEL_W, y + PANEL_H, COVER);
		graphics.fill(x + 4, y + 4, x + PANEL_W - 4, y + PANEL_H - 4, PAGE);
		graphics.fill(x + PANEL_W / 2, y + 20, x + PANEL_W / 2 + 1, y + PANEL_H - 30, SHADOW);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		List<AlbumEntry> entries = contents().entries();
		Component pageLabel = Component.translatable("filmcamera.album.page", page + 1, pageCount());
		graphics.text(font, pageLabel, width / 2 - font.width(pageLabel) / 2, top() + 8, INK, false);
		if (entries.isEmpty()) {
			Component empty = Component.translatable("filmcamera.album.empty");
			graphics.text(font, empty, width / 2 - font.width(empty) / 2, photoY() + PHOTO / 2, INK, false);
		}
		for (int slot = 0; slot < 2; slot++) {
			int index = page * 2 + slot;
			if (index >= entries.size()) {
				break;
			}
			AlbumEntry entry = entries.get(index);
			int px = photoX(slot);
			int py = photoY();
			graphics.fill(px - BORDER + 1, py - BORDER + 1, px + PHOTO + BORDER + 1, py + PHOTO + BORDER + 1, SHADOW);
			graphics.fill(px - BORDER, py - BORDER, px + PHOTO + BORDER, py + PHOTO + BORDER, PRINT);
			graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.get(entry.photo().id()), px, py, 0, 0, PHOTO, PHOTO, 256, 256, 256, 256);
			if (!editable) {
				String caption = font.plainSubstrByWidth(entry.caption(), PHOTO + 2 * BORDER);
				graphics.text(font, caption, px + PHOTO / 2 - font.width(caption) / 2, py + PHOTO + BORDER + 6, INK, false);
			}
		}
		if (!status.getString().isEmpty()) {
			graphics.centeredText(font, status, width / 2, top() + PANEL_H - 40, 0xFFA03020);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
