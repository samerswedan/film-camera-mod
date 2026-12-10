package filmcamera.film;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class TearTest {
	@Test
	void theCornerIsTornAndTheRestIsNot() {
		assertTrue(Tear.torn(141, 141));
		assertTrue(Tear.torn(125, 125));
		assertFalse(Tear.torn(0, 0));
		assertFalse(Tear.torn(71, 71));
		assertFalse(Tear.torn(141, 0));
		assertFalse(Tear.torn(0, 141));
	}

	@Test
	void matchesTheWornPapersSeeThroughTexels() throws IOException {
		BufferedImage paper;
		try (InputStream in = TearTest.class.getResourceAsStream("/assets/filmcamera/textures/misc/photo_print_worn.png")) {
			paper = ImageIO.read(in);
		}
		int size = paper.getWidth();
		int checked = 0;
		for (int ty = 0; ty < size; ty++) {
			for (int tx = 0; tx < size; tx++) {
				double x = (tx + 0.5) * Tear.PRINT / size, y = (ty + 0.5) * Tear.PRINT / size;
				if (Math.abs(Tear.depth(x, y)) < 3) {
					continue; // on the ragged edge, where a texel's centre decides
				}
				if (Math.min(Math.min(tx, size - 1 - tx), Math.min(ty, size - 1 - ty)) < 3) {
					continue; // the paper's worn edges have bites of their own
				}
				boolean clear = (paper.getRGB(tx, ty) >>> 24) == 0;
				assertEquals(Tear.torn(x, y), clear, "texel " + tx + "," + ty);
				checked++;
			}
		}
		assertTrue(checked > size * size / 2);
	}

	@Test
	void photoPixelsMapIntoThePrintsPhotoArea() {
		double[] first = Tear.photoUnits(0, 0, 256);
		double[] last = Tear.photoUnits(255, 255, 256);
		assertEquals(7.25, first[0], 1e-9);
		assertEquals(134.75, last[1], 1e-9);
	}
}
