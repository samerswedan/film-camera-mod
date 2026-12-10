package filmcamera.film;

import java.util.SplittableRandom;

/**
 * Makes a developed picture look years old, for watched prints: yellowed, blacks lifted, colour drained a little,
 * a water stain or two, a crease across the middle, worn edges, foxing spots and grain, with the shared
 * {@link Tear} cut out see-through. A port of the explorer's ageing in the found photos' old
 * {@code found_photos.py} (git history, efa8147), at the strength of its first pictures, so the player in the
 * picture stays easy to make out.
 *
 * <p>Pure Java: no Minecraft imports. Deterministic for equal input and seed.
 */
public final class Ageing {
	private static final float[] PAPER = {226, 212, 178};
	private static final float[] STAIN_RIM = {140, 108, 58};
	private static final float[] STAIN_INSIDE = {170, 140, 80};
	private static final float[] CREASE_LIGHT = {210, 196, 164};
	private static final float[] CREASE_SHADOW = {30, 24, 14};
	private static final float[] FOXING = {140, 100, 50};
	/** No channel of an old print goes darker than this: its blacks have faded. */
	private static final int FLOOR = 20;

	private Ageing() {
	}

	public static int[] age(int[] argb, int size, long seed) {
		if (size <= 0 || argb.length != size * size) {
			throw new IllegalArgumentException("Expected " + size + "x" + size + " pixels, got " + argb.length);
		}
		SplittableRandom rnd = new SplittableRandom(seed ^ 0x5DEECE66DL);
		int n = size * size;
		float[] r = new float[n], g = new float[n], b = new float[n];
		for (int i = 0; i < n; i++) {
			int p = argb[i];
			float pr = (p >> 16) & 255, pg = (p >> 8) & 255, pb = p & 255;
			// colour drained a little towards grey
			float lum = (pr + pg + pb) / 3f;
			pr = pr * 0.75f + lum * 0.25f;
			pg = pg * 0.75f + lum * 0.25f;
			pb = pb * 0.75f + lum * 0.25f;
			// yellowed, with the blacks lifted
			r[i] = pr * 0.88f + 32;
			g[i] = pg * 0.88f * 0.95f + 27;
			b[i] = pb * 0.88f * 0.82f + 22;
		}

		// one or two water-stain rings: a dark tide line round a faintly darker inside
		int stains = 1 + rnd.nextInt(2);
		for (int s = 0; s < stains; s++) {
			double cx = uniform(rnd, 30, size - 30), cy = uniform(rnd, 30, size - 30);
			double radius = uniform(rnd, 28, 70) * size / 256.0;
			float[] wobble = noise(rnd, size, 40, 2);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					int i = y * size + x;
					double w = wobble[i] * 0.25 + 0.88;
					double dx = (x - cx) / (radius * w), dy = (y - cy) / (radius * 0.85 * w);
					double d = Math.sqrt(dx * dx + dy * dy);
					double rim = clamp01(1 - Math.abs(d - 1) * 14);
					double inside = d < 1 ? Math.pow(clamp01(1 - d), 0.3) : 0;
					blend(r, g, b, i, STAIN_RIM, rim * 0.22);
					blend(r, g, b, i, STAIN_INSIDE, inside * 0.07);
				}
			}
		}

		// a crease across the middle: a pale line with a shadow on one side
		double slope = uniform(rnd, -0.08, 0.08);
		float[] creaseNoise = noise(rnd, size, 50, 2);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				double lineY = size * 0.52 + (x - size / 2.0) * slope + (creaseNoise[i] - 0.5) * 4;
				double d = y - lineY;
				blend(r, g, b, i, CREASE_LIGHT, clamp01(1 - Math.abs(d) / 0.9) * 0.3);
				blend(r, g, b, i, CREASE_SHADOW, clamp01(1 - Math.abs(d - 1.8) / 1.4) * 0.25);
			}
		}

		// worn, faded edges
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double edge = Math.min(Math.min(x, size - 1 - x), Math.min(y, size - 1 - y)) / (size / 2.0);
				blend(r, g, b, y * size + x, PAPER, clamp01(1 - edge * 11) * 0.35);
			}
		}

		// foxing spots
		for (int s = 0; s < 4; s++) {
			double cx = uniform(rnd, 0, size), cy = uniform(rnd, 0, size), radius = uniform(rnd, 1, 3.5);
			int x0 = (int) Math.max(0, cx - radius - 1), x1 = (int) Math.min(size - 1, cx + radius + 1);
			int y0 = (int) Math.max(0, cy - radius - 1), y1 = (int) Math.min(size - 1, cy + radius + 1);
			for (int y = y0; y <= y1; y++) {
				for (int x = x0; x <= x1; x++) {
					double spot = clamp01(1 - Math.hypot(x - cx, y - cy) / radius);
					blend(r, g, b, y * size + x, FOXING, spot * 0.4);
				}
			}
		}

		// a faint, uneven bloom of the paper showing through
		float[] bloom = noise(rnd, size, 100, 3);
		for (int i = 0; i < n; i++) {
			blend(r, g, b, i, PAPER, bloom[i] * 0.04);
		}

		int[] out = new int[n];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				double[] units = Tear.photoUnits(x, y, size);
				if (Tear.torn(units[0], units[1])) {
					out[i] = 0;
					rnd.nextGaussian(); // keep the grain's sequence the same whatever the tear covers
					continue;
				}
				double grain = rnd.nextGaussian() * 5;
				int cr = channel(r[i] + grain), cg = channel(g[i] + grain), cb = channel(b[i] + grain);
				out[i] = 0xFF000000 | cr << 16 | cg << 8 | cb;
			}
		}
		return out;
	}

	private static int channel(double v) {
		return (int) Math.round(Math.max(FLOOR, Math.min(255, v)));
	}

	private static void blend(float[] r, float[] g, float[] b, int i, float[] colour, double amount) {
		if (amount <= 0) {
			return;
		}
		float a = (float) amount;
		r[i] += (colour[0] - r[i]) * a;
		g[i] += (colour[1] - g[i]) * a;
		b[i] += (colour[2] - b[i]) * a;
	}

	private static double clamp01(double v) {
		return Math.max(0, Math.min(1, v));
	}

	private static double uniform(SplittableRandom rnd, double from, double to) {
		return from + rnd.nextDouble() * (to - from);
	}

	/**
	 * Smooth value noise in 0..1: random grids, smoothly blown up to the picture's size and summed, each octave
	 * twice as fine and half as strong as the last.
	 */
	static float[] noise(SplittableRandom rnd, int size, double scale, int octaves) {
		float[] total = new float[size * size];
		double amp = 1;
		for (int o = 0; o < octaves; o++) {
			int cells = Math.max(2, (int) (size / scale * (1 << o)));
			double[] grid = new double[cells * cells];
			for (int k = 0; k < grid.length; k++) {
				grid[k] = rnd.nextDouble();
			}
			for (int y = 0; y < size; y++) {
				double gy = (y + 0.5) * cells / size - 0.5;
				int y0 = clampIndex((int) Math.floor(gy), cells), y1 = clampIndex(y0 + 1, cells);
				double ty = smooth(gy - Math.floor(gy));
				for (int x = 0; x < size; x++) {
					double gx = (x + 0.5) * cells / size - 0.5;
					int x0 = clampIndex((int) Math.floor(gx), cells), x1 = clampIndex(x0 + 1, cells);
					double tx = smooth(gx - Math.floor(gx));
					double top = grid[y0 * cells + x0] * (1 - tx) + grid[y0 * cells + x1] * tx;
					double bottom = grid[y1 * cells + x0] * (1 - tx) + grid[y1 * cells + x1] * tx;
					total[y * size + x] += (float) (amp * (top * (1 - ty) + bottom * ty));
				}
			}
			amp /= 2;
		}
		float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
		for (float v : total) {
			min = Math.min(min, v);
			max = Math.max(max, v);
		}
		float range = max - min + 1e-9f;
		for (int i = 0; i < total.length; i++) {
			total[i] = (total[i] - min) / range;
		}
		return total;
	}

	private static int clampIndex(int i, int cells) {
		return Math.max(0, Math.min(cells - 1, i));
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}
}
