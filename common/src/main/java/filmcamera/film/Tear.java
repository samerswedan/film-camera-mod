package filmcamera.film;

/**
 * The tear shared by every watched (worn) print: a ragged bite out of the bottom-right corner. A port of
 * {@code tools/textures/worn_wear.py}, which cuts the same tear out of the worn paper texture.
 *
 * <p>Positions are in print units, as a held map lays out: the paper runs from 0 to 142 and the photo from 7 to 135.
 * Pure Java: no Minecraft imports.
 */
public final class Tear {
	public static final double PRINT = 142.0;
	public static final double MARGIN = 7.0;
	public static final double PHOTO = 128.0;
	/** How far along the edges the bite's outline is shaped. */
	private static final double SPAN = 90.0;

	private Tear() {
	}

	/** How far (x, y) lies outside the tear, in units; negative inside it. */
	public static double depth(double x, double y) {
		double across = (PRINT - x) + (PRINT - y);
		double t = Math.max(0.0, Math.min(1.0, ((PRINT - x) - (PRINT - y)) / SPAN + 0.5));
		return across - edge(t);
	}

	public static boolean torn(double x, double y) {
		return depth(x, y) < 0;
	}

	/** A photo pixel's centre in print units, as {x, y}. */
	public static double[] photoUnits(int px, int py, int size) {
		return new double[] {MARGIN + (px + 0.5) * PHOTO / size, MARGIN + (py + 0.5) * PHOTO / size};
	}

	/** How deep the bite is, in units along the diagonal from the corner, at t from 0 to 1 across it. */
	private static double edge(double t) {
		return 44.0 + 4.0 * Math.sin(t * 13.0) + 2.5 * Math.sin(t * 41.0 + 1.3) + 1.5 * Math.sin(t * 97.0);
	}
}
