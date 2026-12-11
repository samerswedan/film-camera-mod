package filmcamera.film;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class AgeingTest {
	private static final int S = 256;

	@Test
	void sameInputAndSeedSameOutput() {
		int[] in = scene();
		assertArrayEquals(Ageing.age(in, S, 42), Ageing.age(in, S, 42));
	}

	@Test
	void differentSeedsDiffer() {
		int[] in = scene();
		assertFalse(Arrays.equals(Ageing.age(in, S, 1), Ageing.age(in, S, 2)));
	}

	@Test
	void sizeUnchangedAndInputUntouched() {
		int[] in = scene();
		int[] copy = in.clone();
		assertEquals(S * S, Ageing.age(in, S, 3).length);
		assertArrayEquals(copy, in);
	}

	@Test
	void whatTheWearTearsIsClearAndTheRestOpaque() {
		for (long seed = 0; seed < 6; seed++) {
			Wear wear = Wear.of(seed);
			int[] out = Ageing.age(scene(), S, seed);
			for (int y = 0; y < S; y++) {
				for (int x = 0; x < S; x++) {
					int alpha = out[y * S + x] >>> 24;
					assertEquals(Ageing.tornAt(wear, x, y, S) ? 0 : 255, alpha, "seed " + seed + ": pixel " + x + "," + y);
				}
			}
		}
	}

	/** The print is the whole sheet: a pale, warm paper border round the picture, even round a black picture. */
	@Test
	void aPaperBorderRunsRoundThePicture() {
		int[] in = new int[S * S];
		Arrays.fill(in, 0xFF000000);
		int border = Ageing.border(S);
		assertEquals(12, border, "three paper texels, close to the 7/142 of a held print");
		for (long seed = 0; seed < 5; seed++) {
			int[] out = Ageing.age(in, S, seed);
			int paper = 0, sampled = 0;
			for (int k = 40; k < S - 40; k += 4) {
				for (int[] at : new int[][] {{border / 2, k}, {S - 1 - border / 2, k}, {k, border / 2}, {k, S - 1 - border / 2}}) {
					int p = out[at[1] * S + at[0]];
					if ((p >>> 24) == 0) {
						continue;
					}
					sampled++;
					int r = (p >> 16) & 255, b = p & 255;
					if (luminance(p) > 150 && r > b + 15) {
						paper++;
					}
				}
			}
			assertTrue(paper > sampled * 0.85, "seed " + seed + ": " + paper + " of " + sampled + " border pixels are paper");
			assertTrue(luminance(out[(S / 2) * S + S / 2]) < 90, "seed " + seed + ": the black picture is inside");
		}
	}

	/**
	 * Drawn like a vanilla texture where it is paper: the print is a 64 x 64 grid of texels (4 x 4 pixels at 256), and
	 * every texel of the border, and every torn or torn-edge texel, is one flat colour; tears follow the texels too.
	 */
	@Test
	void thePaperAndTearsAreBlocky() {
		int texel = S / 64, border = Ageing.border(S);
		for (long seed = 0; seed < 6; seed++) {
			int[] out = Ageing.age(scene(), S, seed);
			for (int ty = 0; ty < 64; ty++) {
				for (int tx = 0; tx < 64; tx++) {
					int first = out[(ty * texel) * S + tx * texel];
					boolean paper = tx * texel < border || tx * texel >= S - border || ty * texel < border || ty * texel >= S - border;
					for (int y = 0; y < texel; y++) {
						for (int x = 0; x < texel; x++) {
							int p = out[(ty * texel + y) * S + tx * texel + x];
							String at = "seed " + seed + ": texel " + tx + "," + ty;
							assertEquals(first >>> 24, p >>> 24, at + " is torn or not all through");
							if (paper) {
								assertEquals(first, p, at + " is one flat colour");
							}
						}
					}
				}
			}
		}
	}

	/** The picture is laid into the paper, not on it: it runs right up to the border, the right way round. */
	@Test
	void thePictureFillsTheInside() {
		int[] in = new int[S * S];
		for (int y = 0; y < S; y++) {
			for (int x = 0; x < S; x++) {
				in[y * S + x] = x < S / 2 ? 0xFFFF0000 : 0xFF0000FF;
			}
		}
		int border = Ageing.border(S);
		for (long seed = 0; seed < 5; seed++) {
			int[] out = Ageing.age(in, S, seed);
			int left = out[(S / 2) * S + border + 4], right = out[(S / 2) * S + S - 1 - border - 4];
			assertTrue(((left >> 16) & 255) > (left & 255) + 40, "seed " + seed + ": red on the left " + Integer.toHexString(left));
			assertTrue((right & 255) > ((right >> 16) & 255) + 40, "seed " + seed + ": blue on the right " + Integer.toHexString(right));
		}
	}

	@Test
	void midGreyStaysReadable() {
		int[] in = new int[S * S];
		Arrays.fill(in, 0xFF808080);
		for (long seed = 0; seed < 5; seed++) {
			int[] out = Ageing.age(in, S, seed);
			double sum = 0;
			int count = 0;
			for (int y = S / 4; y < 3 * S / 4; y++) {
				for (int x = S / 4; x < 3 * S / 4; x++) {
					sum += luminance(out[y * S + x]);
					count++;
				}
			}
			double mean = sum / count;
			assertTrue(Math.abs(mean - 128) <= 128 * 0.15, "seed " + seed + ": mean " + mean);
		}
	}

	@Test
	void blacksAreLifted() {
		int[] in = new int[S * S];
		Arrays.fill(in, 0xFF000000);
		for (long seed = 0; seed < 5; seed++) {
			for (int p : Ageing.age(in, S, seed)) {
				if ((p >>> 24) == 0) {
					continue;
				}
				assertTrue(((p >> 16) & 255) >= 20 && ((p >> 8) & 255) >= 20 && (p & 255) >= 20,
					"seed " + seed + ": " + Integer.toHexString(p));
			}
		}
	}

	private static double luminance(int p) {
		return 0.299 * ((p >> 16) & 255) + 0.587 * ((p >> 8) & 255) + 0.114 * (p & 255);
	}

	private static int[] scene() {
		int[] px = new int[S * S];
		for (int y = 0; y < S; y++) {
			for (int x = 0; x < S; x++) {
				int r = x, g = y, b = (x + y) / 2;
				px[y * S + x] = 0xFF000000 | r << 16 | g << 8 | b;
			}
		}
		return px;
	}
}
