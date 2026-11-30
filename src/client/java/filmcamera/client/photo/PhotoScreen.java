package filmcamera.client.photo;

import java.util.UUID;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import filmcamera.FilmCamera;

/**
 * Shows one photo large, centred, on the same worn paper a print has when you hold it: the paper reaches
 * 7/128 of the photo's width past each edge, exactly as vanilla lays a held map on its background. Esc or
 * right-click (the use button) closes.
 */
public class PhotoScreen extends Screen {
	private static final Identifier PAPER = FilmCamera.id("textures/misc/photo_print.png");
	private static final int PAPER_TEXTURE_SIZE = 64;
	/** A held map is 128 units across with its background running from -7 to 135. */
	private static final int HELD_SIZE = 128;
	private static final int HELD_MARGIN = 7;

	private final UUID photoId;

	public PhotoScreen(UUID photoId) {
		super(Component.translatable("item.filmcamera.photo"));
		this.photoId = photoId;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		int size = Math.max(32, Math.min(width, height) - 48);
		int margin = Math.round(size * HELD_MARGIN / (float) HELD_SIZE);
		int x = (width - size) / 2;
		int y = (height - size) / 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, PAPER, x - margin, y - margin, 0, 0, size + 2 * margin, size + 2 * margin,
			PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE, PAPER_TEXTURE_SIZE);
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
