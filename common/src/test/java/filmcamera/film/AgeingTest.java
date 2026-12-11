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

	/** A Strange Photograph is the player's print paper, aged: where that paper is nicked, the old print is too. */
	@Test
	void theFreshPapersNicksAreTornToo() {
		int[] fresh = PaperTexture.texels();
		int texel = S / 64, nicks = 0;
		for (long seed = 0; seed < 6; seed++) {
			int[] out = Ageing.age(scene(), S, seed);
			for (int ty = 0; ty < 64; ty++) {
				for (int tx = 0; tx < 64; tx++) {
					if ((fresh[ty * 64 + tx] >>> 24) == 0) {
						nicks++;
						assertEquals(0, out[(ty * texel + 1) * S + tx * texel + 1] >>> 24, "seed " + seed + ": texel " + tx + "," + ty);
					}
				}
			}
		}
		assertTrue(nicks > 0, "the print paper has nicks to check");
	}

	/** Aged from the same paper, an old print's border is darker and yellower than a fresh print's: never newer. */
	@Test
	void theAgedPaperIsDarkerAndYellowerThanFresh() {
		int[] fresh = PaperTexture.texels();
		int texel = S / 64;
		for (long seed = 0; seed < 6; seed++) {
			int[] out = Ageing.age(scene(), S, seed);
			double agedLum = 0, freshLum = 0, agedWarm = 0, freshWarm = 0;
			int count = 0;
			for (int ty = 0; ty < 64; ty++) {
				for (int tx = 0; tx < 64; tx++) {
					boolean border = tx < 3 || tx >= 61 || ty < 3 || ty >= 61;
					int a = out[(ty * texel) * S + tx * texel], f = fresh[ty * 64 + tx];
					if (!border || (a >>> 24) == 0 || (f >>> 24) == 0) {
						continue;
					}
					agedLum += luminance(a);
					freshLum += luminance(f);
					agedWarm += ((a >> 16) & 255) - (a & 255);
					freshWarm += ((f >> 16) & 255) - (f & 255);
					count++;
				}
			}
			assertTrue(agedLum / count < freshLum / count - 8, "seed " + seed + ": darker, " + agedLum / count + " vs " + freshLum / count);
			assertTrue(agedWarm / count > freshWarm / count + 10, "seed " + seed + ": yellower, " + agedWarm / count + " vs " + freshWarm / count);
		}
	}

	/** The sheet keeps the print paper's darker outline round its edge, as a vanilla texture is outlined. */
	@Test
	void theSheetEdgeKeepsThePapersOutline() {
		int texel = S / 64;
		for (long seed = 0; seed < 6; seed++) {
			int[] out = Ageing.age(scene(), S, seed);
			double outer = 0, inner = 0;
			int count = 0;
			for (int k = 8; k < 56; k++) {
				int[][] pairs = {{k, 0, k, 1}, {k, 63, k, 62}, {0, k, 1, k}, {63, k, 62, k}};
				for (int[] at : pairs) {
					int o = out[(at[1] * texel) * S + at[0] * texel], i = out[(at[3] * texel) * S + at[2] * texel];
					if ((o >>> 24) == 0 || (i >>> 24) == 0) {
						continue;
					}
					outer += luminance(o);
					inner += luminance(i);
					count++;
				}
			}
			assertTrue(count > 0 && outer / count < inner / count - 20, "seed " + seed + ": " + outer / count + " vs " + inner / count);
		}
	}

	/** A tear is outlined the same way: the paper along it darkens, rather than going pale. */
	@Test
	void tearsAreOutlined() {
		int[] in = new int[S * S];
		Arrays.fill(in, 0xFFFFFFFF);
		int texel = S / 64, seedsWithTears = 0;
		for (long seed = 0; seed < 12; seed++) {
			Wear wear = Wear.of(seed);
			int[] out = Ageing.age(in, S, seed);
			double along = 0, away = 0;
			int alongCount = 0, awayCount = 0;
			for (int ty = 4; ty < 60; ty++) {
				for (int tx = 4; tx < 60; tx++) {
					int p = out[(ty * texel) * S + tx * texel];
					if ((p >>> 24) == 0) {
						continue;
					}
					boolean nearTear = false;
					for (int dy = -1; dy <= 1; dy++) {
						for (int dx = -1; dx <= 1; dx++) {
							nearTear |= Ageing.tornAt(wear, (tx + dx) * texel, (ty + dy) * texel, S);
						}
					}
					if (nearTear) {
						along += luminance(p);
						alongCount++;
					} else {
						away += luminance(p);
						awayCount++;
					}
				}
			}
			if (alongCount > 0) {
				seedsWithTears++;
				assertTrue(along / alongCount < away / awayCount - 20, "seed " + seed + ": " + along / alongCount + " vs " + away / awayCount);
			}
		}
		assertTrue(seedsWithTears > 0, "some seeds tear inside the sheet");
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
