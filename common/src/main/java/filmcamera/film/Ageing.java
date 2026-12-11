package filmcamera.film;

import java.util.SplittableRandom;

/**
 * Makes a developed picture into a print found years later, for watched prints: the whole sheet, a border of old paper
 * included, as one picture. The picture is laid into the paper (scaled to fit inside a border of 3 texels, close to a
 * held print's 7/142), yellowed, its blacks lifted and its colour drained a little, its edge sinking into the paper; then the
 * print's own {@link Wear} is drawn over paper and picture alike (stains, creases, foxing) and torn away see-through.
 * Where it is paper the print is drawn like a vanilla texture, on a grid of {@link #TEXELS} texels across: the border,
 * the tears and the pale torn edges are flat texels; the picture inside stays fine.
 * Begun as a port of the explorer's ageing in the found photos' old {@code found_photos.py} (git history, efa8147),
 * at the strength of its first pictures, so the player in the picture stays easy to make out. The old script's faint
 * paper bloom (mottling) is left out, at the owner's request.
 *
 * <p>Pure Java: no Minecraft imports. Deterministic for equal input and seed.
 */
public final class Ageing {
	/** Old paper. The player's print paper ({@link PaperTexture}) is toned from {@link #FRESH} towards this. */
	private static final float[] PAPER = {226, 213, 180};
	/** The main tone of the fresh print paper, as {@code tools/textures/photo_print.py} draws it. */
	private static final float[] FRESH = {239, 232, 216};
	private static final float[] GRIME = {150, 128, 88};
	private static final float[] STAIN_RIM = {140, 108, 58};
	private static final float[] STAIN_INSIDE = {170, 140, 80};
	private static final float[] BLOTCH = {160, 122, 68};
	private static final float[] FADED = {236, 226, 200};
	private static final float[] CREASE_LIGHT = {214, 200, 168};
	private static final float[] CREASE_SHADOW = {30, 24, 14};
	private static final float[] FOXING = {140, 100, 50};
	/** The fresh paper's dark edge, aged: a tear is outlined in it, as the sheet's own edge is. */
	private static final float[] OUTLINE = {149, 136, 109};
	/** No channel of an old print goes darker than this: its blacks have faded. */
	private static final int FLOOR = 20;
	/** The paper border, in texels: 3 of 64, close to the 7/142 of a held print. */
	private static final int BORDER_TEXELS = 3;

	private Ageing() {
	}

	/** How wide the paper border is on a print {@code size} pixels across. */
	public static int border(int size) {
		return BORDER_TEXELS * texel(size);
	}

	/** The print is drawn on a grid of this many texels across, as a vanilla texture: tears and paper follow it. */
	public static final int TEXELS = 64;

	/** How many pixels across one texel is, on a print {@code size} pixels across. */
	public static int texel(int size) {
		return Math.max(1, size / TEXELS);
	}

	/**
	 * Whether pixel (x, y) of a print {@code size} across is torn away: nicked in the print paper, or torn by the wear,
	 * read at the centre of its texel.
	 */
	public static boolean tornAt(Wear wear, int x, int y, int size) {
		int texel = texel(size);
		double across = (double) size / texel;
		int tx = x / texel, ty = y / texel;
		return PaperTexture.nicked(paperTexel(tx, across), paperTexel(ty, across))
			|| wear.torn((tx + 0.5) / across, (ty + 0.5) / across);
	}

	/** The print paper's texel under texel {@code t} of a print {@code across} texels wide. */
	private static int paperTexel(int t, double across) {
		return Math.clamp((int) (t * TEXELS / across), 0, TEXELS - 1);
	}

	public static int[] age(int[] argb, int size, long seed) {
		if (size <= 0 || argb.length != size * size) {
			throw new IllegalArgumentException("Expected " + size + "x" + size + " pixels, got " + argb.length);
		}
		Wear wear = Wear.of(seed);
		SplittableRandom rnd = new SplittableRandom(seed ^ 0x5DEECE66DL);
		int n = size * size;
		float[] r = new float[n], g = new float[n], b = new float[n];

		paper(rnd, size, r, g, b);
		picture(rnd, argb, size, r, g, b);
		for (Wear.Stain stain : wear.stains()) {
			stain(rnd, stain, size, r, g, b);
		}
		for (Wear.Crease crease : wear.creases()) {
			crease(rnd, crease, size, r, g, b);
		}
		foxing(rnd, wear.foxing(), size, r, g, b);

		// Paper, tears and torn edges are drawn on the texel grid, as a vanilla texture is; the picture stays fine.
		int texel = texel(size), across = size / texel, border = border(size);
		boolean[] torn = new boolean[across * across];
		for (int ty = 0; ty < across; ty++) {
			for (int tx = 0; tx < across; tx++) {
				torn[ty * across + tx] = tornAt(wear, tx * texel, ty * texel, size);
			}
		}
		int[] out = new int[n];
		for (int ty = 0; ty < across; ty++) {
			for (int tx = 0; tx < across; tx++) {
				int x0 = tx * texel, y0 = ty * texel;
				if (torn[ty * across + tx]) {
					continue; // stays see-through
				}
				boolean paper = x0 < border || x0 >= size - border || y0 < border || y0 >= size - border;
				boolean edge = tornNear(torn, across, tx, ty);
				if (paper || edge) {
					// one flat colour: the texel's mean, a little noise, and outlined along a tear
					float mr = 0, mg = 0, mb = 0;
					for (int y = y0; y < y0 + texel; y++) {
						for (int x = x0; x < x0 + texel; x++) {
							mr += r[y * size + x];
							mg += g[y * size + x];
							mb += b[y * size + x];
						}
					}
					float count = texel * texel, jitter = (float) (rnd.nextGaussian() * 4);
					mr = mr / count + jitter;
					mg = mg / count + jitter;
					mb = mb / count + jitter;
					if (edge) {
						mr += (OUTLINE[0] - mr) * 0.7f;
						mg += (OUTLINE[1] - mg) * 0.7f;
						mb += (OUTLINE[2] - mb) * 0.7f;
					}
					int flat = 0xFF000000 | channel(mr) << 16 | channel(mg) << 8 | channel(mb);
					for (int y = y0; y < y0 + texel; y++) {
						for (int x = x0; x < x0 + texel; x++) {
							out[y * size + x] = flat;
						}
					}
					continue;
				}
				for (int y = y0; y < y0 + texel; y++) {
					for (int x = x0; x < x0 + texel; x++) {
						int i = y * size + x;
						double grain = rnd.nextGaussian() * 5;
						out[i] = 0xFF000000 | channel(r[i] + grain) << 16 | channel(g[i] + grain) << 8 | channel(b[i] + grain);
					}
				}
			}
		}
		return out;
	}

	/** The print paper, gone old: toned yellow, unevenly, with a fine fibre and grubby edges. */
	private static void paper(SplittableRandom rnd, int size, float[] r, float[] g, float[] b) {
		int[] fresh = PaperTexture.texels();
		float[] tone = noise(rnd, size, 90, 2);
		float[] fibre = noise(rnd, size, 3, 2);
		float[] grime = noise(rnd, size, 24, 2);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				double shade = (tone[i] - 0.5) * 16 + (fibre[i] - 0.5) * 8;
				int f = fresh[(y * TEXELS / size) * TEXELS + x * TEXELS / size];
				r[i] = (float) (((f >> 16) & 255) * PAPER[0] / FRESH[0] + shade);
				g[i] = (float) (((f >> 8) & 255) * PAPER[1] / FRESH[1] + shade);
				b[i] = (float) ((f & 255) * PAPER[2] / FRESH[2] + shade * 1.2);
				double edge = Math.min(Math.min(x, size - 1 - x), Math.min(y, size - 1 - y));
				blend(r, g, b, i, GRIME, clamp01(1 - edge / (size * 0.025)) * (0.1 + 0.3 * grime[i]));
			}
		}
	}

	/** The picture, scaled into the paper's border, aged, its edge soft and its tone taken from the paper. */
	private static void picture(SplittableRandom rnd, int[] argb, int size, float[] r, float[] g, float[] b) {
		int border = border(size);
		int inner = size - 2 * border;
		float[] wobble = noise(rnd, size, 12, 2);
		for (int y = border - 2; y < size - border + 2; y++) {
			for (int x = border - 2; x < size - border + 2; x++) {
				int i = y * size + x;
				double inside = Math.min(Math.min(x - border, size - 1 - border - x), Math.min(y - border, size - 1 - border - y));
				double show = clamp01((inside + 1 + (wobble[i] - 0.5) * 1.6) / 2.2);
				if (show <= 0) {
					continue;
				}
				double sx = (x - border + 0.5) * size / inner - 0.5, sy = (y - border + 0.5) * size / inner - 0.5;
				float[] p = sample(argb, size, sx, sy);
				float lum = (p[0] + p[1] + p[2]) / 3f;
				float pr = p[0] * 0.75f + lum * 0.25f, pg = p[1] * 0.75f + lum * 0.25f, pb = p[2] * 0.75f + lum * 0.25f;
				// yellowed, the blacks lifted, and the paper's own unevenness showing through faintly
				float tone = (r[i] - PAPER[0]) * 0.35f;
				float ar = pr * 0.88f + 32 + tone, ag = pg * 0.88f * 0.95f + 27 + tone, ab = pb * 0.88f * 0.82f + 22 + tone;
				// the picture fades into the paper towards its edge
				double fade = clamp01(1 - inside / (size * 0.035)) * 0.3;
				ar += (PAPER[0] - ar) * fade;
				ag += (PAPER[1] - ag) * fade;
				ab += (PAPER[2] - ab) * fade;
				r[i] += (float) ((ar - r[i]) * show);
				g[i] += (float) ((ag - g[i]) * show);
				b[i] += (float) ((ab - b[i]) * show);
			}
		}
	}

	private static void stain(SplittableRandom rnd, Wear.Stain stain, int size, float[] r, float[] g, float[] b) {
		double cx = stain.x() * size, cy = stain.y() * size, radius = stain.radius() * size;
		float[] wobble = noise(rnd, size, Math.max(8, radius * 0.6), 2);
		float[] rim = warmed(STAIN_RIM, stain.warmth()), inside = warmed(STAIN_INSIDE, stain.warmth());
		float[] blotch = warmed(BLOTCH, stain.warmth());
		double squash = 0.8 + 0.2 * stain.warmth();
		int x0 = (int) Math.max(0, cx - radius * 1.5), x1 = (int) Math.min(size - 1, cx + radius * 1.5);
		int y0 = (int) Math.max(0, cy - radius * 1.5), y1 = (int) Math.min(size - 1, cy + radius * 1.5);
		for (int y = y0; y <= y1; y++) {
			for (int x = x0; x <= x1; x++) {
				int i = y * size + x;
				double w = wobble[i] * 0.3 + 0.85;
				double dx = (x - cx) / (radius * w), dy = (y - cy) / (radius * squash * w);
				double d = Math.sqrt(dx * dx + dy * dy);
				switch (stain.mark()) {
					case RING -> {
						blend(r, g, b, i, rim, clamp01(1 - Math.abs(d - 1) * 14) * 0.2 * stain.strength());
						blend(r, g, b, i, inside, (d < 1 ? Math.pow(clamp01(1 - d), 0.3) : 0) * 0.07 * stain.strength());
					}
					case BLOTCH -> blend(r, g, b, i, blotch, smooth(clamp01((1 - d) * 2.5)) * stain.strength());
					case FADED -> blend(r, g, b, i, FADED, smooth(clamp01((1 - d) * 1.6)) * stain.strength());
				}
			}
		}
	}

	/** A crease: a pale ridge with a sharp shadow on one side and a soft dip on the other, wandering a little. */
	private static void crease(SplittableRandom rnd, Wear.Crease crease, int size, float[] r, float[] g, float[] b) {
		float[] wander = noise(rnd, size, 40, 2);
		float[] fade = noise(rnd, size, 60, 1);
		double cx = crease.x() * size, cy = crease.y() * size;
		double nx = -Math.sin(crease.angle()), ny = Math.cos(crease.angle());
		double tx = Math.cos(crease.angle()), ty = Math.sin(crease.angle());
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				double along = ((x - cx) * tx + (y - cy) * ty) / size;
				double d = (x - cx) * nx + (y - cy) * ny - crease.bend() * size * along * along * 4 + (wander[i] - 0.5) * 4;
				if (Math.abs(d) > 8) {
					continue;
				}
				double s = crease.strength() * (0.55 + 0.45 * fade[i]);
				blend(r, g, b, i, CREASE_LIGHT, clamp01(1 - Math.abs(d) / 1.2) * 0.34 * s);
				blend(r, g, b, i, CREASE_SHADOW, clamp01(1 - Math.abs(d - 2.2) / 1.8) * 0.26 * s);
				blend(r, g, b, i, CREASE_SHADOW, clamp01(1 - Math.abs(d + 3.5) / 4) * 0.06 * s);
			}
		}
	}

	/** A texel next to a torn one (sides or corners): where the paper's pale core shows. */
	private static boolean tornNear(boolean[] torn, int across, int tx, int ty) {
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				int nx = tx + dx, ny = ty + dy;
				if (nx >= 0 && ny >= 0 && nx < across && ny < across && torn[ny * across + nx]) {
					return true;
				}
			}
		}
		return false;
	}

	/** Foxing: small brown spots, sometimes gathered in a cluster. */
	private static void foxing(SplittableRandom rnd, int spots, int size, float[] r, float[] g, float[] b) {
		boolean cluster = rnd.nextDouble() < 0.4;
		double ccx = uniform(rnd, 0.15, 0.85) * size, ccy = uniform(rnd, 0.15, 0.85) * size;
		for (int s = 0; s < spots; s++) {
			double cx, cy;
			if (cluster && s % 2 == 0) {
				cx = ccx + rnd.nextGaussian() * size * 0.06;
				cy = ccy + rnd.nextGaussian() * size * 0.06;
			} else {
				cx = uniform(rnd, 0, size);
				cy = uniform(rnd, 0, size);
			}
			double radius = uniform(rnd, 0.6, 3.5) * size / 256.0, strength = uniform(rnd, 0.25, 0.5);
			int x0 = (int) Math.max(0, cx - radius - 1), x1 = (int) Math.min(size - 1, cx + radius + 1);
			int y0 = (int) Math.max(0, cy - radius - 1), y1 = (int) Math.min(size - 1, cy + radius + 1);
			for (int y = y0; y <= y1; y++) {
				for (int x = x0; x <= x1; x++) {
					blend(r, g, b, y * size + x, FOXING, clamp01(1 - Math.hypot(x - cx, y - cy) / radius) * strength);
				}
			}
		}
	}

	/** The input picture at (x, y) in its own pixels, bilinear, as {r, g, b}. */
	private static float[] sample(int[] argb, int size, double x, double y) {
		int x0 = clampIndex((int) Math.floor(x), size), y0 = clampIndex((int) Math.floor(y), size);
		int x1 = clampIndex(x0 + 1, size), y1 = clampIndex(y0 + 1, size);
		float fx = (float) Math.max(0, Math.min(1, x - Math.floor(x))), fy = (float) Math.max(0, Math.min(1, y - Math.floor(y)));
		float[] out = new float[3];
		for (int c = 0; c < 3; c++) {
			int shift = 16 - 8 * c;
			float top = ((argb[y0 * size + x0] >> shift) & 255) * (1 - fx) + ((argb[y0 * size + x1] >> shift) & 255) * fx;
			float bottom = ((argb[y1 * size + x0] >> shift) & 255) * (1 - fx) + ((argb[y1 * size + x1] >> shift) & 255) * fx;
			out[c] = top * (1 - fy) + bottom * fy;
		}
		return out;
	}

	private static float[] warmed(float[] colour, double warmth) {
		return new float[] {colour[0], colour[1], (float) Math.max(0, Math.min(255, colour[2] / warmth))};
	}

	private static int channel(double v) {
		return (int) Math.round(Math.max(FLOOR, Math.min(255, v)));
	}

	private static void blend(float[] r, float[] g, float[] b, int i, float[] colour, double amount) {
		if (amount <= 0) {
			return;
		}
		float a = (float) Math.min(1, amount);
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
