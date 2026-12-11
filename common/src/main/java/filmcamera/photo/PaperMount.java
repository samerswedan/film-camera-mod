package filmcamera.photo;

/**
 * Lays a photo into its print paper, as one sheet: the paper fills it and shows around the photo by the same 7/128 of
 * its width as a held print (and a held map's background). The photo is printed on the paper rather than stuck to it,
 * as a Strange Photograph's is ({@link filmcamera.film.Ageing}), only fresh: the paper's tone and grain show through
 * it, so its whites are the paper, and its edge is soft and a little uneven, fading into the paper. Pixels are ARGB or
 * ABGR, so long as photo and paper agree: every channel is treated alike.
 */
public final class PaperMount {
	private static final int HELD_SIZE = 128;
	private static final int HELD_MARGIN = 7;
	/** On a 256-pixel photo: how many pixels the edge takes to ease in, and how far it wanders either way. */
	private static final double EDGE_RAMP = 2.2, EDGE_WANDER = 1.6;
	/** How far along the edge one wander runs, on a 256-pixel photo. */
	private static final double WANDER_LENGTH = 12;
	/** How much of the picture gives way to the paper right at its edge, and over what share of the sheet. */
	private static final double EDGE_FADE = 0.2, FADE_WIDTH = 0.035;

	private PaperMount() {
	}

	/** How much paper shows past each edge of a photo {@code photoSize} pixels across. */
	public static int margin(int photoSize) {
		return Math.round(photoSize * HELD_MARGIN / (float) HELD_SIZE);
	}

	/** The width of the mounted print: the photo and the paper either side of it. */
	public static int size(int photoSize) {
		return photoSize + 2 * margin(photoSize);
	}

	/** The paper scaled up to {@link #size} with nearest-neighbour sampling, the photo laid into it one margin in. */
	public static int[] mount(int[] photo, int photoSize, int[] paper, int paperSize) {
		int n = size(photoSize);
		int[] out = new int[n * n];
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				out[y * n + x] = paperAt(paper, paperSize, n, x, y);
			}
		}
		layPhoto(photo, photoSize, paper, paperSize, out);
		return out;
	}

	/**
	 * Lays {@code photo} again into a sheet {@link #mount} made with the same paper (a print developing in): the result
	 * is just as if it had been mounted with this photo from the start.
	 */
	public static void layPhoto(int[] photo, int photoSize, int[] paper, int paperSize, int[] mounted) {
		int n = size(photoSize), m = margin(photoSize);
		double scale = photoSize / 256.0;
		int reach = (int) Math.ceil(2 * scale);
		// the soft edge reaches past the photo, but never off the sheet: a tiny photo has next to no margin
		int from = Math.max(0, m - reach), to = Math.min(n, n - m + reach);
		for (int y = from; y < to; y++) {
			for (int x = from; x < to; x++) {
				int i = y * n + x;
				int base = paperAt(paper, paperSize, n, x, y);
				int inside = Math.min(Math.min(x - m, n - 1 - m - x), Math.min(y - m, n - 1 - m - y));
				double show = clamp01((inside + scale + (wander(x, y, scale) - 0.5) * EDGE_WANDER * scale) / (EDGE_RAMP * scale));
				int px = Math.clamp(x - m, 0, photoSize - 1), py = Math.clamp(y - m, 0, photoSize - 1);
				int p = photo[py * photoSize + px];
				if (inside >= 0 && p >>> 24 == 0) {
					mounted[i] = 0; // a see-through photo pixel stays see-through
					continue;
				}
				if (show <= 0) {
					mounted[i] = base;
					continue;
				}
				double fade = clamp01(1 - inside / (n * FADE_WIDTH)) * EDGE_FADE;
				int out = 0xFF000000;
				for (int shift = 0; shift <= 16; shift += 8) {
					int b = (base >> shift) & 255;
					double laid = ((p >> shift) & 255) * b / 255;   // printed on the paper: its whites are the paper
					laid += (b - laid) * fade;
					out |= (int) Math.round(b + (laid - b) * show) << shift;
				}
				mounted[i] = out;
			}
		}
	}

	private static int paperAt(int[] paper, int paperSize, int n, int x, int y) {
		return paper[(y * paperSize / n) * paperSize + x * paperSize / n];
	}

	/** A smooth, fixed wander from 0 to 1, the same for every print: value noise over a grid {@link #WANDER_LENGTH} wide. */
	private static double wander(int x, int y, double scale) {
		double cell = Math.max(1, WANDER_LENGTH * scale);
		double fx = x / cell, fy = y / cell;
		int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
		double tx = fx - ix, ty = fy - iy;
		double top = lerp(hash(ix, iy), hash(ix + 1, iy), tx), bottom = lerp(hash(ix, iy + 1), hash(ix + 1, iy + 1), tx);
		return lerp(top, bottom, ty);
	}

	private static double hash(int x, int y) {
		long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL;
		h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (h >>> 11) / (double) (1L << 53);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static double clamp01(double v) {
		return Math.max(0, Math.min(1, v));
	}
}
