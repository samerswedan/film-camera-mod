package filmcamera.film;

import java.util.List;

/**
 * A ragged bite torn out of one corner of a watched print. Positions are fractions of the print's width, 0 to 1 from
 * the top-left; the bite's outline wanders by a few seeded waves, and leans one way or the other by {@code skew}.
 *
 * @param corner 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right (bit 0 the right side, bit 1 the bottom)
 * @param reach how deep the bite goes, measured as distance along one edge plus distance along the other
 * @param skew how far the deepest part leans towards one edge, from -1 to 1
 * @param waves the wobbles of the torn edge, each as a fraction of {@code reach}
 *
 * <p>Pure Java: no Minecraft imports.
 */
public record Tear(int corner, double reach, double skew, List<Wave> waves) {
	/** One wobble of the torn edge. */
	public record Wave(double amount, double frequency, double phase) {
	}

	public Tear {
		waves = List.copyOf(waves);
	}

	/** How far (u, v) lies outside the bite, as a fraction of the width; negative inside it. */
	public double depth(double u, double v) {
		double across = (corner & 1) == 0 ? u : 1 - u;
		double down = (corner & 2) == 0 ? v : 1 - v;
		double t = Math.max(0, Math.min(1, (across - down) / (2 * reach) + 0.5));
		double edge = 1 + skew * 0.25 * (t - 0.5) * 2;
		for (Wave wave : waves) {
			edge += wave.amount() * Math.sin(t * wave.frequency() + wave.phase());
		}
		return across + down - reach * edge;
	}

	public boolean torn(double u, double v) {
		return depth(u, v) < 0;
	}
}
