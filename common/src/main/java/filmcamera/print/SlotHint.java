package filmcamera.print;

/**
 * Turns an item's texture into a slot hint in vanilla's style: the item's outline in flat grey, hollow inside. Pure
 * Java: pixels are ARGB, row by row.
 */
public final class SlotHint {
	/** The grey vanilla draws its slot hints in. */
	public static final int COLOR = 0xFF555555;

	private SlotHint() {
	}

	/** The outline of everything visible in {@code argb}: visible pixels that touch an empty pixel or the image's edge. */
	public static int[] outline(int[] argb, int width, int height) {
		int[] hint = new int[width * height];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				if (visible(argb, width, height, x, y) && !(visible(argb, width, height, x - 1, y)
					&& visible(argb, width, height, x + 1, y) && visible(argb, width, height, x, y - 1)
					&& visible(argb, width, height, x, y + 1))) {
					hint[y * width + x] = COLOR;
				}
			}
		}
		return hint;
	}

	private static boolean visible(int[] argb, int width, int height, int x, int y) {
		return x >= 0 && y >= 0 && x < width && y < height && argb[y * width + x] >>> 24 != 0;
	}
}
