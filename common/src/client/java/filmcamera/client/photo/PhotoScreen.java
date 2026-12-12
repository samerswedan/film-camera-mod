package filmcamera.client.photo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import filmcamera.FilmCamera;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.watched.WatchedPrints;

/**
 * Shows one photo large and centred, as the same worn print you hold, with a small button in the corner that saves it to
 * the player's computer. Esc or right-click (the use button) closes.
 */
public class PhotoScreen extends Screen {
	/** The grey of a watched photo's note, written under the picture. */
	private static final int NOTE = 0xFFA0A0A0;
	private static final int NOTE_LINE = 10;
	private static final int BUTTON = 20;
	private static final int BUTTON_MARGIN = 6;
	private static final int ICON = 16;
	private static final WidgetSprites SAVE_ICON = new WidgetSprites(
		FilmCamera.id("icon/save_photo"), FilmCamera.id("icon/photo_saved"), FilmCamera.id("icon/save_photo"));
	private static final Component SAVE = Component.translatable("filmcamera.photo.save");
	private static final Component SAVED = Component.translatable("filmcamera.photo.save_done");

	/** The whole print to show, read every frame: a held print may still be developing in. Null once the print is gone. */
	private final Supplier<Identifier> photo;
	/** The photo shown, read alongside {@link #photo}; it picks the paper and the note. */
	private final Supplier<@Nullable PhotoData> data;
	/** Whether the print shows its whole photo yet; only then can it be saved. */
	private final BooleanSupplier developed;
	private @Nullable Button saveButton;
	/** The photo last saved from this screen (or being saved), so it isn't saved twice over by accident. */
	private @Nullable UUID saved;

	/** A developed print of the photo. */
	public PhotoScreen(UUID photoId) {
		this(new PhotoData(photoId, FilmType.COLOR));
	}

	/** A developed print of the photo, on worn paper with its note if it is a watched one. */
	public PhotoScreen(PhotoData photo) {
		this(() -> PhotoTextures.onPaper(photo.id(), WornPrints.isWorn(photo)), () -> photo, () -> true);
	}

	/** The print in a player's hand, as it looks right now; the screen closes if the print leaves the hand. */
	public static PhotoScreen held(Supplier<ItemStack> print) {
		return new PhotoScreen(() -> {
			ItemStack stack = print.get();
			return stack.is(ModItems.PHOTO) && stack.has(ModComponents.PHOTO) ? PrintLook.onPaper(stack) : null;
		}, () -> print.get().get(ModComponents.PHOTO), () -> PrintLook.isDeveloped(print.get()));
	}

	private PhotoScreen(Supplier<Identifier> photo, Supplier<@Nullable PhotoData> data, BooleanSupplier developed) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photo = photo;
		this.data = data;
		this.developed = developed;
	}

	@Override
	protected void init() {
		saveButton = addRenderableWidget(SpriteIconButton.builder(SAVE, button -> save(), true)
			.size(BUTTON, BUTTON).sprite(SAVE_ICON, ICON, ICON).withTootip().build());
		saveButton.setPosition(width - BUTTON - BUTTON_MARGIN, height - BUTTON - BUTTON_MARGIN);
		updateSaveButton();
	}

	/** Nothing is picked out when the screen opens: it is there to look at a photo. Tab still reaches the button. */
	@Override
	protected void setInitialFocus() {
	}

	@Override
	public void tick() {
		updateSaveButton();
	}

	/** The button is there once the photo is, and turns into a tick when the photo has been saved. */
	private void updateSaveButton() {
		PhotoData shown = data.get();
		saveButton.visible = shown != null && developed.getAsBoolean() && PhotoTextures.hasArrived(shown.id());
		boolean done = shown != null && shown.id().equals(saved);
		Component text = done ? SAVED : SAVE;
		saveButton.active = !done;
		if (saveButton.getMessage() != text) {
			saveButton.setMessage(text);
			saveButton.setTooltip(Tooltip.create(text));
		}
	}

	private void save() {
		PhotoData shown = data.get();
		if (shown == null || !developed.getAsBoolean()) {
			return;
		}
		UUID id = shown.id();
		PhotoTextures.png(id).ifPresent(png -> {
			saved = id;
			updateSaveButton();
			PhotoSaver.save(png, worked -> {
				if (!worked && id.equals(saved)) {
					saved = null;
				}
			});
		});
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Identifier picture = photo.get();
		if (picture == null) {
			onClose();
			return;
		}
		PhotoData shown = data.get();
		Optional<Component> note = shown == null ? Optional.empty() : WatchedPrints.note(shown);
		// A note takes up to two lines under the print, so the print gives up that much room and moves up.
		int noteRoom = note.isPresent() ? 2 * NOTE_LINE + 4 : 0;
		int size = Math.max(32, Math.min(width, height - noteRoom) - 48);
		int x = (width - size) / 2;
		int y = (height - noteRoom - size) / 2;
		PrintPaper.draw(graphics, picture, x, y, size);
		note.ifPresent(text -> {
			int margin = PrintPaper.margin(size);
			List<FormattedCharSequence> lines = font.split(text.copy().withStyle(ChatFormatting.ITALIC), size + 2 * margin);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				FormattedCharSequence line = lines.get(i);
				graphics.text(font, line, (width - font.width(line)) / 2, y + size + margin + 6 + i * NOTE_LINE, NOTE, false);
			}
		});
		// Last, so that in a narrow window the button is over the print's corner and not under it.
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// The button first: the use button may be the left one.
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (minecraft.options.keyUse.matchesMouse(event)) {
			onClose();
			return true;
		}
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
