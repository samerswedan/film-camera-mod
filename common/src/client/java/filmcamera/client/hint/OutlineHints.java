package filmcamera.client.hint;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import filmcamera.FilmCamera;
import filmcamera.print.SlotHint;

/**
 * Slot hints in vanilla's style made from item textures as the game draws them (vanilla's or a resource pack's): the
 * item's outline in flat grey. Made at run time, once per texture, so the mod ships none of the textures it outlines.
 */
public final class OutlineHints {
	private record Hint(Identifier id, int size) {
	}

	private static final Map<Identifier, Hint> HINTS = new HashMap<>();

	private OutlineHints() {
	}

	/** Forgets every hint, so a resource pack change shows the next time one is drawn (registering a texture again
	 * under the same id replaces the old one). */
	public static void refresh() {
		HINTS.clear();
	}

	/** Draws the outline of {@code itemTexture} over a 16 by 16 slot at {@code x}, {@code y}. */
	public static void draw(GuiGraphicsExtractor graphics, Identifier itemTexture, int x, int y) {
		Hint hint = HINTS.computeIfAbsent(itemTexture, OutlineHints::make);
		if (hint.size() > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, hint.id(), x, y, 0, 0, 16, 16, hint.size(), hint.size(), hint.size(), hint.size());
		}
	}

	private static Hint make(Identifier itemTexture) {
		Identifier id = FilmCamera.id("slot_hint/" + itemTexture.getNamespace() + "/" + itemTexture.getPath().replace(".png", ""));
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(itemTexture); NativeImage source = NativeImage.read(in)) {
			int width = source.getWidth();
			// An animated texture stacks its frames downwards; the first frame will do.
			int height = Math.min(source.getHeight(), width);
			int[] pixels = new int[width * height];
			for (int y = 0, i = 0; y < height; y++) {
				for (int x = 0; x < width; x++, i++) {
					pixels[i] = source.getPixel(x, y);
				}
			}
			int[] outline = SlotHint.outline(pixels, width, height);
			NativeImage image = new NativeImage(width, height, false);
			for (int y = 0, i = 0; y < height; y++) {
				for (int x = 0; x < width; x++, i++) {
					image.setPixel(x, y, outline[i]);
				}
			}
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "filmcamera slot hint " + itemTexture, image));
			return new Hint(id, width);
		} catch (IOException e) {
			FilmCamera.LOGGER.warn("Couldn't read {} for a slot hint", itemTexture, e);
			return new Hint(id, 0);
		}
	}
}
