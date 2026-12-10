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
	void tornPixelsAreClearAndTheRestOpaque() {
		int[] out = Ageing.age(scene(), S, 5);
		for (int y = 0; y < S; y++) {
			for (int x = 0; x < S; x++) {
				double[] u = Tear.photoUnits(x, y, S);
				int alpha = out[y * S + x] >>> 24;
				assertEquals(Tear.torn(u[0], u[1]) ? 0 : 255, alpha, "pixel " + x + "," + y);
			}
		}
	}

	@Test
	void midGreyStaysReadable() {
		int[] in = new int[S * S];
		Arrays.fill(in, 0xFF808080);
		for (long seed = 0; seed < 5; seed++) {
			double mean = meanLuminance(Ageing.age(in, S, seed));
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

	private static double meanLuminance(int[] px) {
		double sum = 0;
		int count = 0;
		for (int p : px) {
			if ((p >>> 24) == 0) {
				continue;
			}
			sum += 0.299 * ((p >> 16) & 255) + 0.587 * ((p >> 8) & 255) + 0.114 * (p & 255);
			count++;
		}
		return sum / count;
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
