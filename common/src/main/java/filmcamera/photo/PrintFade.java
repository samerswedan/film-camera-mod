package filmcamera.photo;

/**
 * How a print looks part way through developing in: it starts as blank paper and the image comes up, shadows first
 * and highlights last, like a print in the developer tray. When and how long is {@link PrintDevelopment}'s.
 */
public final class PrintFade {
	/** How far into its share of the fade the brightest pixel starts (darkest starts at 0). */
	private static final double HIGHLIGHT_DELAY = 0.4;

	private PrintFade() {
	}

	/**
	 * One pixel part way through developing. Both colours share a byte order (ARGB or ABGR alike: the
	 * brightness is the plain mean of the three colour bytes); alpha is the photo's.
	 */
	public static int blend(int photo, int paper, double t) {
		if (t <= 0) {
			return paper;
		}
		if (t >= 1) {
			return photo;
		}
		int a = photo >>> 24 & 0xFF;
		int c0 = photo >> 16 & 0xFF;
		int c1 = photo >> 8 & 0xFF;
		int c2 = photo & 0xFF;
		double brightness = (c0 + c1 + c2) / (3.0 * 255.0);
		double own = Math.clamp((t - HIGHLIGHT_DELAY * brightness) / (1.0 - HIGHLIGHT_DELAY), 0.0, 1.0);
		double q = own * own * (3 - 2 * own);
		return a << 24
			| mix(paper >> 16 & 0xFF, c0, q) << 16
			| mix(paper >> 8 & 0xFF, c1, q) << 8
			| mix(paper & 0xFF, c2, q);
	}

	private static int mix(int from, int to, double q) {
		return (int) Math.round(from + (to - from) * q);
	}
}
