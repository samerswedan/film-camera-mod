package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class PaperMountTest {
	private static final int PAPER_A = 0xFFEEE8D8;
	private static final int PAPER_B = 0xFFDDD6C4;
	private static final int PHOTO = 0xFF336699;
	private static final int SIZE = 256;

	@Test
	void marginIsWhatAHeldPrintShows() {
		// A held map's background runs 7 units past each edge of its 128.
		assertEquals(14, PaperMount.margin(256));
		assertEquals(7, PaperMount.margin(128));
		assertEquals(284, PaperMount.size(256));
	}

	@Test
	void thePaperShowsRoundThePhoto() {
		int[] paper = {PAPER_A, PAPER_B, PAPER_B, PAPER_A}; // 2 x 2: A B / B A
		int n = PaperMount.size(SIZE);
		int[] out = PaperMount.mount(filled(PHOTO), SIZE, paper, 2);
		assertEquals(n * n, out.length);
		assertEquals(PAPER_A, out[0], "top-left corner is paper");
		assertEquals(PAPER_B, out[n - 1], "top-right corner is the paper's top-right");
		assertEquals(PAPER_A, out[(n - 1) * n + n - 1], "bottom-right corner is the paper's bottom-right");
		int m = PaperMount.margin(SIZE);
		assertEquals(PAPER_A, out[(m - 3) * n + (m - 3)], "just outside the photo is still paper");
	}

	/** Printed on the paper, not stuck to it: a white photo is the paper itself, grain and all. */
	@Test
	void whitesAreThePaper() {
		int[] paper = {PAPER_A, PAPER_B, PAPER_B, PAPER_A};
		int n = PaperMount.size(SIZE);
		int[] out = PaperMount.mount(filled(0xFFFFFFFF), SIZE, paper, 2);
		for (int y = n / 4; y < 3 * n / 4; y += 7) {
			for (int x = n / 4; x < 3 * n / 4; x += 7) {
				int expected = paper[(y * 2 / n) * 2 + x * 2 / n];
				assertEquals(expected, out[y * n + x], "pixel " + x + "," + y);
			}
		}
	}

	/** Away from its edge the photo is its own colours, only toned by the paper under it. */
	@Test
	void insideThePhotoIsThePhotoOnThePaper() {
		int n = PaperMount.size(SIZE);
		int[] out = PaperMount.mount(filled(PHOTO), SIZE, new int[] {PAPER_A}, 1);
		int p = out[(n / 2) * n + n / 2];
		assertEquals(0xFF, p >>> 24);
		assertEquals(0x33 * 0xEE / 255, (p >> 16) & 255, 1);
		assertEquals(0x66 * 0xE8 / 255, (p >> 8) & 255, 1);
		assertEquals(0x99 * 0xD8 / 255, p & 255, 1);
	}

	/** The photo's edge is soft: it eases into the paper over a pixel or two rather than being cut. */
	@Test
	void theEdgeIsSoft() {
		int n = PaperMount.size(SIZE), m = PaperMount.margin(SIZE);
		int[] out = PaperMount.mount(filled(0xFF000000), SIZE, new int[] {0xFFFFFFFF}, 1);
		int between = 0;
		for (int k = m + 20; k < n - m - 20; k++) {
			int edge = out[(m) * n + k] & 255; // the photo's top row
			if (edge > 20 && edge < 235) {
				between++;
			}
		}
		assertTrue(between > (n - 2 * m - 40) / 2, between + " edge pixels part way between paper and photo");
	}

	/** And uneven, as a real print's is: how far the picture reaches varies along the edge. */
	@Test
	void theEdgeIsUneven() {
		int n = PaperMount.size(SIZE), m = PaperMount.margin(SIZE);
		int[] out = PaperMount.mount(filled(0xFF000000), SIZE, new int[] {0xFFFFFFFF}, 1);
		Set<Integer> shades = new HashSet<>();
		for (int k = m + 20; k < n - m - 20; k++) {
			shades.add((out[m * n + k] & 255) / 16);
		}
		assertTrue(shades.size() >= 4, "edge shades " + shades);
	}

	/** Near its edge the picture fades a little into the paper. */
	@Test
	void thePictureFadesIntoThePaperAtItsEdge() {
		int n = PaperMount.size(SIZE), m = PaperMount.margin(SIZE);
		int[] out = PaperMount.mount(filled(0xFF000000), SIZE, new int[] {0xFFFFFFFF}, 1);
		int near = out[(n / 2) * n + m + 4] & 255, middle = out[(n / 2) * n + n / 2] & 255;
		assertTrue(near > middle + 10, "near the edge " + near + ", in the middle " + middle);
	}

	@Test
	void sameInputSameMount() {
		int[] photo = filled(PHOTO);
		assertArrayEquals(PaperMount.mount(photo, SIZE, new int[] {PAPER_A}, 1), PaperMount.mount(photo, SIZE, new int[] {PAPER_A}, 1));
	}

	/** A photo developing in is laid again over the same paper, ending exactly as if mounted from the start. */
	@Test
	void relayingANewPhotoMatchesMountingIt() {
		int[] paper = {PAPER_A, PAPER_B, PAPER_B, PAPER_A};
		int[] out = PaperMount.mount(filled(0xFFFFFFFF), SIZE, paper, 2);
		PaperMount.layPhoto(filled(PHOTO), SIZE, paper, 2, out);
		assertArrayEquals(PaperMount.mount(filled(PHOTO), SIZE, paper, 2), out);
	}

	@Test
	void transparentPhotoPixelsStayTransparentWhenMounted() {
		int[] photo = filled(PHOTO);
		int at = 100 * SIZE + 100;
		photo[at] = 0x00000000;
		int[] mounted = PaperMount.mount(photo, SIZE, new int[] {PAPER_A}, 1);
		int m = PaperMount.margin(SIZE), n = PaperMount.size(SIZE);
		assertEquals(0, mounted[(100 + m) * n + 100 + m] >>> 24);
		assertEquals(0xFF, mounted[(101 + m) * n + 101 + m] >>> 24);
	}

	/** A photo of any size mounts without running off the sheet, however little margin it gets. */
	@Test
	void anySizeOfPhotoMounts() {
		for (int size = 1; size <= 40; size++) {
			int[] photo = new int[size * size];
			Arrays.fill(photo, PHOTO);
			assertEquals(PaperMount.size(size) * PaperMount.size(size), PaperMount.mount(photo, size, new int[] {PAPER_A}, 1).length);
		}
	}

	private static int[] filled(int argb) {
		int[] px = new int[SIZE * SIZE];
		Arrays.fill(px, argb);
		return px;
	}
}
