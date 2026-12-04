package filmcamera.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

/**
 * The camera's art follows the vanilla look agreed in docs/superpowers/specs/2026-12-03-vanilla-camera-look-design.md:
 * only the wood, brass, bellows and glass palettes, every pixel either fully opaque or fully clear.
 */
class CameraArtTest {
	static final List<Integer> WOOD = rgb(0xb08a52, 0xa07a46, 0x886539, 0x70522e, 0x553a1f, 0x3a2411);
	static final List<Integer> BRASS = rgb(0xfffde0, 0xfdf55f, 0xfad64a, 0xe9b115, 0xb26411, 0x752802);
	static final List<Integer> BELLOWS = rgb(0x5a4a42, 0x463a34, 0x352c28, 0x282120, 0x1a1514);
	static final List<Integer> GLASS = rgb(0xffffff, 0xa8e6e6, 0x68bdbd, 0x339090, 0x1e6566);
	static final Set<Integer> PALETTE = new HashSet<>();

	static {
		PALETTE.addAll(WOOD);
		PALETTE.addAll(BRASS);
		PALETTE.addAll(BELLOWS);
		PALETTE.addAll(GLASS);
	}

	private static List<Integer> rgb(int... colours) {
		return java.util.Arrays.stream(colours).map(c -> 0xFF000000 | c).boxed().toList();
	}

	static BufferedImage texture(String name) {
		String path = "/assets/filmcamera/textures/item/" + name + ".png";
		try (InputStream in = CameraArtTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is on the classpath");
			return ImageIO.read(in);
		} catch (IOException e) {
			throw new AssertionError("reading " + path, e);
		}
	}

	static void assertPaletteOnly(BufferedImage img, String what) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				int argb = img.getRGB(x, y);
				int alpha = argb >>> 24;
				if (alpha == 0) {
					continue;
				}
				if (alpha != 255) {
					fail(what + " pixel (" + x + "," + y + ") is half see-through: alpha " + alpha);
				}
				if (!PALETTE.contains(argb)) {
					fail(what + " pixel (" + x + "," + y + ") is " + String.format("%06x", argb & 0xFFFFFF)
						+ ", which is not in the camera's palettes");
				}
			}
		}
	}

	private static boolean uses(BufferedImage img, List<Integer> palette) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if (palette.contains(img.getRGB(x, y))) {
					return true;
				}
			}
		}
		return false;
	}

	@Test
	void iconIsSixteenSquareInThePaletteOnly() {
		BufferedImage icon = texture("camera");
		assertEquals(16, icon.getWidth());
		assertEquals(16, icon.getHeight());
		assertPaletteOnly(icon, "camera.png");
	}

	@Test
	void iconShowsAllFourMaterials() {
		BufferedImage icon = texture("camera");
		assertTrue(uses(icon, WOOD), "the icon has wood");
		assertTrue(uses(icon, BRASS), "the icon has brass");
		assertTrue(uses(icon, BELLOWS), "the icon has bellows");
		assertTrue(uses(icon, GLASS), "the icon has glass");
	}
}
