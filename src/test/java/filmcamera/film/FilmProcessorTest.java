package filmcamera.film;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class FilmProcessorTest {
	private static final int S = 256;

	@Test
	void sameSeedSameOutput() {
		int[] in = scene();
		assertArrayEquals(FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 7), FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 7));
	}

	@Test
	void differentSeedDifferentGrain() {
		int[] in = solid(0xFF808080);
		assertFalse(Arrays.equals(FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 1), FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 2)));
	}

	@Test
	void outputIsOpaqueAndSized() {
		int[] out = FilmProcessor.develop(scene(), S, FilmLook.BLACK_AND_WHITE, 3);
		assertEquals(S * S, out.length);
		for (int p : out) {
			assertEquals(0xFF, p >>> 24);
		}
	}

	@Test
	void inputIsNotModified() {
		int[] in = scene();
		int[] copy = in.clone();
		FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 3);
		assertArrayEquals(copy, in);
	}

	@Test
	void blackAndWhiteIsGray() {
		int[] out = FilmProcessor.develop(scene(), S, FilmLook.BLACK_AND_WHITE, 3);
		for (int p : out) {
			int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
			assertEquals(r, g);
			assertEquals(g, b);
		}
	}

	@Test
	void colorWarmsMidGray() {
		int[] out = FilmProcessor.develop(solid(0xFF999999), S, FilmLook.COLOR_WARM, 3);
		assertTrue(avg(out, 16) - avg(out, 0) > 8, "red should exceed blue on warm film");
	}

	@Test
	void blacksAreLifted() {
		int[] out = FilmProcessor.develop(solid(0xFF000000), S, FilmLook.COLOR_WARM, 3);
		assertTrue(avgCenter(out) > 8);
	}

	@Test
	void cornersDarkerThanCenter() {
		int[] out = FilmProcessor.develop(solid(0xFFB0B0B0), S, FilmLook.BLACK_AND_WHITE, 3);
		assertTrue(avgCorner(out) < avgCenter(out) - 10);
	}

	@Test
	void halationReddensAroundBrightSpot() {
		int[] in = solid(0xFF404040);
		fillSquare(in, 120, 120, 16, 0xFFFFFFFF);
		int[] out = FilmProcessor.develop(in, S, FilmLook.COLOR_WARM, 3);
		// Average a short column just outside the bright square so grain noise cancels out.
		double redMinusBlue = 0;
		for (int y = 122; y <= 134; y++) {
			int p = out[y * S + 138];
			redMinusBlue += ((p >> 16) & 255) - (p & 255);
		}
		assertTrue(redMinusBlue / 13 > 15, "glow around bright areas should be red");
	}

	@Test
	void rejectsWrongLength() {
		assertThrows(IllegalArgumentException.class, () -> FilmProcessor.develop(new int[10], S, FilmLook.COLOR_WARM, 1));
	}

	@Test
	void forTypePicksMatchingLook() {
		assertEquals(FilmLook.COLOR_WARM, FilmLook.forType(FilmType.COLOR));
		assertEquals(FilmLook.BLACK_AND_WHITE, FilmLook.forType(FilmType.BLACK_AND_WHITE));
	}

	// ---- helpers ----

	static int[] solid(int argb) {
		int[] px = new int[S * S];
		Arrays.fill(px, argb);
		return px;
	}

	static int[] scene() {
		int[] px = new int[S * S];
		for (int y = 0; y < S; y++) {
			for (int x = 0; x < S; x++) {
				int r = x, g = y, b = (x * y) & 255;
				px[y * S + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
			}
		}
		return px;
	}

	static void fillSquare(int[] px, int x0, int y0, int size, int argb) {
		for (int y = y0; y < y0 + size; y++) {
			for (int x = x0; x < x0 + size; x++) {
				px[y * S + x] = argb;
			}
		}
	}

	static double avg(int[] px, int shift) {
		double sum = 0;
		for (int p : px) {
			sum += (p >> shift) & 255;
		}
		return sum / px.length;
	}

	static double lum(int p) {
		return 0.299 * ((p >> 16) & 255) + 0.587 * ((p >> 8) & 255) + 0.114 * (p & 255);
	}

	static double avgRegion(int[] px, int x0, int y0, int size) {
		double sum = 0;
		for (int y = y0; y < y0 + size; y++) {
			for (int x = x0; x < x0 + size; x++) {
				sum += lum(px[y * S + x]);
			}
		}
		return sum / (size * size);
	}

	static double avgCenter(int[] px) {
		return avgRegion(px, 112, 112, 32);
	}

	static double avgCorner(int[] px) {
		return avgRegion(px, 0, 0, 16);
	}

	/** Grass, wool and stone in daylight sit around 0.35 luminance; B&W film must keep them grey, not black. */
	@Test
	void bwKeepsMinecraftMidtonesOffBlack() {
		int grey = 0xFF000000 | 0x5A5A5A; // 90/255 ≈ 0.35
		int[] px = new int[256 * 256];
		Arrays.fill(px, grey);
		int[] out = FilmProcessor.develop(px, 256, FilmLook.BLACK_AND_WHITE, 3);
		long sum = 0;
		int count = 0;
		for (int y = 96; y < 160; y++) {
			for (int x = 96; x < 160; x++) {
				sum += out[y * 256 + x] & 0xFF;
				count++;
			}
		}
		double mean = (double) sum / count;
		assertTrue(mean > 50, "mid-grey developed to " + mean + "/255");
	}

	private static double centreMean(int argb, FilmLook look) {
		int[] px = new int[256 * 256];
		Arrays.fill(px, argb);
		int[] out = FilmProcessor.develop(px, 256, look, 3);
		long sum = 0;
		int count = 0;
		for (int y = 96; y < 160; y++) {
			for (int x = 96; x < 160; x++) {
				sum += out[y * 256 + x] & 0xFF;
				count++;
			}
		}
		return (double) sum / count;
	}

	/** Playtest: B&W prints were too dark. A typical in-game midtone (grass, stone) should print as a midtone. */
	@Test
	void bwPrintsMinecraftMidtonesAsMidtones() {
		double mean = centreMean(0xFF5A5A5A, FilmLook.BLACK_AND_WHITE); // 90/255, about 0.35
		assertTrue(mean >= 105 && mean <= 160, "mid-grey developed to " + mean + "/255");
	}

	/** Brighter overall must not wash out the shadows: near-black stays deep black. */
	@Test
	void bwKeepsDeepBlacks() {
		double mean = centreMean(0xFF101010, FilmLook.BLACK_AND_WHITE);
		assertTrue(mean < 25, "near-black developed to " + mean + "/255");
	}

	/** And bright areas still reach near white, so the contrast stays. */
	@Test
	void bwKeepsBrightHighlights() {
		double mean = centreMean(0xFFD0D0D0, FilmLook.BLACK_AND_WHITE);
		assertTrue(mean > 220, "light grey developed to " + mean + "/255");
	}
}
