package filmcamera.client.photo;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.watched.WatchedPrints;

/** Shows one photo large and centred, as the same worn print you hold. Esc or right-click (the use button) closes. */
public class PhotoScreen extends Screen {
	/** The grey of a watched photo's note, written under the picture. */
	private static final int NOTE = 0xFFA0A0A0;
	private static final int NOTE_LINE = 10;

	/** The picture to show, read every frame: a held print may still be developing in. Null once the print is gone. */
	private final Supplier<Identifier> photo;
	/** The photo shown, read alongside {@link #photo}; it picks the paper and the note. */
	private final Supplier<@Nullable PhotoData> data;

	/** A developed print of the photo. */
	public PhotoScreen(UUID photoId) {
		this(new PhotoData(photoId, FilmType.COLOR));
	}

	/** A developed print of the photo, on worn paper with its note if it is a watched one. */
	public PhotoScreen(PhotoData photo) {
		this(() -> PhotoTextures.get(photo.id()), () -> photo);
	}

	/** The print in a player's hand, as it looks right now; the screen closes if the print leaves the hand. */
	public static PhotoScreen held(Supplier<ItemStack> print) {
		return new PhotoScreen(() -> {
			ItemStack stack = print.get();
			return stack.is(ModItems.PHOTO) && stack.has(ModComponents.PHOTO) ? PrintLook.photo(stack) : null;
		}, () -> print.get().get(ModComponents.PHOTO));
	}

	private PhotoScreen(Supplier<Identifier> photo, Supplier<@Nullable PhotoData> data) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photo = photo;
		this.data = data;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		Identifier picture = photo.get();
		if (picture == null) {
			onClose();
			return;
		}
		PhotoData shown = data.get();
		Identifier paper = WornPrints.paper(shown);
		Optional<Component> note = shown == null ? Optional.empty() : WatchedPrints.note(shown);
		// A note takes up to two lines under the print, so the print gives up that much room and moves up.
		int noteRoom = note.isPresent() ? 2 * NOTE_LINE + 4 : 0;
		int size = Math.max(32, Math.min(width, height - noteRoom) - 48);
		int x = (width - size) / 2;
		int y = (height - noteRoom - size) / 2;
		PrintPaper.draw(graphics, picture, paper, x, y, size);
		note.ifPresent(text -> {
			int margin = PrintPaper.margin(size);
			List<FormattedCharSequence> lines = font.split(text.copy().withStyle(ChatFormatting.ITALIC), size + 2 * margin);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				FormattedCharSequence line = lines.get(i);
				graphics.text(font, line, (width - font.width(line)) / 2, y + size + margin + 6 + i * NOTE_LINE, NOTE, false);
			}
		});
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (minecraft.options.keyUse.matchesMouse(event)) {
			onClose();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
