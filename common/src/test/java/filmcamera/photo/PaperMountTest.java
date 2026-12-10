package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class PaperMountTest {
	private static final int PAPER_A = 0xFFEEEEEE;
	private static final int PAPER_B = 0xFFDDDDDD;
	private static final int PHOTO = 0xFF336699;

	@Test
	void marginIsWhatAHeldPrintShows() {
		// A held map's background runs 7 units past each edge of its 128.
		assertEquals(14, PaperMount.margin(256));
		assertEquals(7, PaperMount.margin(128));
		assertEquals(284, PaperMount.size(256));
	}

	@Test
	void photoSitsInsideAPaperBorder() {
		int photoSize = 256;
		int[] photo = new int[photoSize * photoSize];
		Arrays.fill(photo, PHOTO);
		int[] paper = {PAPER_A, PAPER_B, PAPER_B, PAPER_A}; // 2 x 2: A B / B A
		int n = PaperMount.size(photoSize);

		int[] out = PaperMount.mount(photo, photoSize, paper, 2);

		assertEquals(n * n, out.length);
		assertEquals(PAPER_A, out[0], "top-left corner is paper");
		assertEquals(PAPER_B, out[n - 1], "top-right corner is the paper's top-right");
		assertEquals(PAPER_A, out[(n - 1) * n + n - 1], "bottom-right corner is the paper's bottom-right");
		int m = PaperMount.margin(photoSize);
		assertEquals(PAPER_A, out[(m - 1) * n + (m - 1)], "just outside the photo is still paper");
		assertEquals(PHOTO, out[m * n + m], "the photo starts one margin in");
		assertEquals(PHOTO, out[(m + photoSize - 1) * n + (m + photoSize - 1)], "and ends one margin from the far edge");
		assertEquals(PAPER_A, out[(m + photoSize) * n + (m + photoSize)], "with paper after it");
	}

	@Test
	void remountingCopiesANewPhotoOverTheSamePaper() {
		int photoSize = 128;
		int[] paper = {PAPER_A};
		int[] out = PaperMount.mount(new int[photoSize * photoSize], photoSize, paper, 1);
		int[] developed = new int[photoSize * photoSize];
		Arrays.fill(developed, PHOTO);

		PaperMount.copyPhoto(developed, photoSize, out);

		int n = PaperMount.size(photoSize);
		int m = PaperMount.margin(photoSize);
		assertEquals(PHOTO, out[m * n + m]);
		assertEquals(PAPER_A, out[0]);
	}

	@Test
	void transparentPhotoPixelsStayTransparentWhenMounted() {
		// A watched print's tear runs through its photo: those pixels must stay see-through on the frame, not paper.
		int[] photo = new int[32 * 32];
		Arrays.fill(photo, PHOTO);
		photo[0] = 0x00000000;
		int[] paper = new int[16];
		Arrays.fill(paper, PAPER_A);
		int[] mounted = PaperMount.mount(photo, 32, paper, 4);
		int m = PaperMount.margin(32);
		assertEquals(2, m);
		assertEquals(0x00000000, mounted[m * PaperMount.size(32) + m]);
		assertEquals(PHOTO, mounted[m * PaperMount.size(32) + m + 1]);
		assertEquals(PAPER_A, mounted[0]);
	}
}
