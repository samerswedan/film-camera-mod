package filmcamera.client.photo;

import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Shows one photo large and centred, as the same worn print you hold. Esc or right-click (the use button) closes. */
public class PhotoScreen extends Screen {
	private final UUID photoId;

	public PhotoScreen(UUID photoId) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photoId = photoId;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		int size = Math.max(32, Math.min(width, height) - 48);
		PrintPaper.draw(graphics, photoId, (width - size) / 2, (height - size) / 2, size);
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
