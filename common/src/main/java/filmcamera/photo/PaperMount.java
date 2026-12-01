package filmcamera.photo;

/**
 * Lays a photo on its print paper, for a print in an item frame: the paper fills the frame and shows around the
 * photo by the same 7/128 of its width as a held print (and a held map's background). Pixels are ARGB or ABGR,
 * so long as photo and paper agree; they are copied, never mixed.
 */
public final class PaperMount {
	private static final int HELD_SIZE = 128;
	private static final int HELD_MARGIN = 7;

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

	/** The paper scaled up to {@link #size} with nearest-neighbour sampling, the photo copied in one margin from each edge. */
	public static int[] mount(int[] photo, int photoSize, int[] paper, int paperSize) {
		int n = size(photoSize);
		int[] out = new int[n * n];
		for (int y = 0; y < n; y++) {
			int py = y * paperSize / n;
			for (int x = 0; x < n; x++) {
				out[y * n + x] = paper[py * paperSize + x * paperSize / n];
			}
		}
		copyPhoto(photo, photoSize, out);
		return out;
	}

	/** Copies a changed photo (one developing in) over the photo area of a mounted print. */
	public static void copyPhoto(int[] photo, int photoSize, int[] mounted) {
		int n = size(photoSize);
		int m = margin(photoSize);
		for (int y = 0; y < photoSize; y++) {
			System.arraycopy(photo, y * photoSize, mounted, (y + m) * n + m, photoSize);
		}
	}
}
