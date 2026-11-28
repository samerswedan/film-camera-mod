package filmcamera.client.photo;

import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** Shows one photo large, centered on a dark backdrop, as a white-bordered print. Esc or right-click (the use button) closes. */
public class PhotoScreen extends Screen {
	private static final int BORDER_COLOR = 0xFFF4F0E6;

	private final UUID photoId;

	public PhotoScreen(UUID photoId) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photoId = photoId;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		int size = Math.max(32, Math.min(width, height) - 64);
		int border = Math.max(3, size / 24);
		int x = (width - size) / 2;
		int y = (height - size) / 2 - border;
		graphics.fill(x - border, y - border, x + size + border, y + size + border * 3, BORDER_COLOR);
		graphics.blit(RenderPipelines.GUI_TEXTURED, PhotoTextures.get(photoId), x, y, 0, 0, size, size, 256, 256, 256, 256);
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
