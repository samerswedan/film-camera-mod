package filmcamera.client.photo;

import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/** Shows one photo large and centred, as the same worn print you hold. Esc or right-click (the use button) closes. */
public class PhotoScreen extends Screen {
	/** The picture to show, read every frame: a held print may still be developing in. Null once the print is gone. */
	private final Supplier<Identifier> photo;
	/** The id of the photo shown, read alongside {@link #photo}; it picks the paper. */
	private final Supplier<@Nullable UUID> id;

	/** A developed print of the photo. */
	public PhotoScreen(UUID photoId) {
		this(() -> PhotoTextures.get(photoId), () -> photoId);
	}

	/** The print in a player's hand, as it looks right now; the screen closes if the print leaves the hand. */
	public static PhotoScreen held(Supplier<ItemStack> print) {
		return new PhotoScreen(() -> {
			ItemStack stack = print.get();
			return stack.is(ModItems.PHOTO) && stack.has(ModComponents.PHOTO) ? PrintLook.photo(stack) : null;
		}, () -> {
			PhotoData photo = print.get().get(ModComponents.PHOTO);
			return photo == null ? null : photo.id();
		});
	}

	private PhotoScreen(Supplier<Identifier> photo, Supplier<@Nullable UUID> id) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photo = photo;
		this.id = id;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		Identifier picture = photo.get();
		if (picture == null) {
			onClose();
			return;
		}
		UUID shown = id.get();
		Identifier paper = shown == null ? PhotoTextures.PRINT_PAPER : FoundPrints.paper(shown);
		int size = Math.max(32, Math.min(width, height) - 48);
		PrintPaper.draw(graphics, picture, paper, (width - size) / 2, (height - size) / 2, size);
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
