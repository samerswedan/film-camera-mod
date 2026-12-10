package filmcamera.film;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * What the years have done to one watched print, chosen from its seed: torn corners and nicks out of its edges,
 * creases, stains and foxing. {@link Ageing} draws it. Positions are fractions of the print's width, 0 to 1 from the
 * top-left, so the same wear fits a print of any size.
 *
 * <p>Pure Java: no Minecraft imports. Equal seeds give equal wear.
 */
public record Wear(List<Tear> tears, List<Nick> nicks, List<Crease> creases, List<Stain> stains, int foxing) {
	/** Which way a crease runs: across the print, down it, or folded over a corner. */
	public enum Fold {
		ACROSS, DOWN, CORNER
	}

	/** A stain's kind: a water ring with a dark tide line, a soft brown blotch, or a patch faded pale. */
	public enum Mark {
		RING, BLOTCH, FADED
	}

	/** A small bite out of an edge. {@code side} 0 top, 1 right, 2 bottom, 3 left; {@code at} along it, 0 to 1. */
	public record Nick(int side, double at, double radius, double phase) {
		public boolean torn(double u, double v) {
			double x, y;
			switch (side) {
				case 0 -> { x = u - at; y = v; }
				case 1 -> { x = v - at; y = 1 - u; }
				case 2 -> { x = u - at; y = 1 - v; }
				default -> { x = v - at; y = u; }
			}
			double r = radius * (1 + 0.3 * Math.sin(Math.atan2(y, x) * 5 + phase));
			return x * x + y * y < r * r;
		}
	}

	/**
	 * A crease: a line through (x, y) at {@code angle} radians, bowed by {@code bend} (a fraction of the width at its
	 * ends), as strong as {@code strength} (0 to 1).
	 */
	public record Crease(Fold fold, double x, double y, double angle, double bend, double strength) {
	}

	/** A stain centred on (x, y), {@code radius} across, as strong as {@code strength}, its colour warmed by {@code warmth}. */
	public record Stain(Mark mark, double x, double y, double radius, double strength, double warmth) {
	}

	public Wear {
		tears = List.copyOf(tears);
		nicks = List.copyOf(nicks);
		creases = List.copyOf(creases);
		stains = List.copyOf(stains);
	}

	/** Whether (u, v) has been torn away. */
	public boolean torn(double u, double v) {
		for (Tear tear : tears) {
			if (tear.torn(u, v)) {
				return true;
			}
		}
		for (Nick nick : nicks) {
			if (nick.torn(u, v)) {
				return true;
			}
		}
		return false;
	}

	public static Wear of(long seed) {
		SplittableRandom rnd = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L);

		List<Tear> tears = new ArrayList<>();
		double chance = rnd.nextDouble();
		if (chance < 0.82) {
			int corner = rnd.nextInt(4);
			tears.add(tear(rnd, corner, uniform(rnd, 0.14, 0.36)));
			if (chance < 0.12) {
				tears.add(tear(rnd, (corner + 1 + rnd.nextInt(3)) % 4, uniform(rnd, 0.08, 0.18)));
			}
		}

		List<Nick> nicks = new ArrayList<>();
		int nickCount = weighted(rnd, 0.5, 0.3, 0.15, 0.05);
		for (int i = 0; i < nickCount; i++) {
			nicks.add(new Nick(rnd.nextInt(4), uniform(rnd, 0.1, 0.9), uniform(rnd, 0.006, 0.016), uniform(rnd, 0, 2 * Math.PI)));
		}

		List<Crease> creases = new ArrayList<>();
		int creaseCount = weighted(rnd, 0.1, 0.55, 0.35);
		for (int i = 0; i < creaseCount; i++) {
			creases.add(crease(rnd));
		}

		List<Stain> stains = new ArrayList<>();
		int stainCount = 1 + weighted(rnd, 0.3, 0.35, 0.25, 0.1);
		for (int i = 0; i < stainCount; i++) {
			Mark mark = Mark.values()[weighted(rnd, 0.45, 0.35, 0.2)];
			double radius = switch (mark) {
				case RING -> uniform(rnd, 0.08, 0.28);
				case BLOTCH -> uniform(rnd, 0.05, 0.2);
				case FADED -> uniform(rnd, 0.1, 0.3);
			};
			double strength = switch (mark) {
				case RING -> uniform(rnd, 0.6, 1.3);
				case BLOTCH -> uniform(rnd, 0.08, 0.2);
				case FADED -> uniform(rnd, 0.15, 0.32);
			};
			stains.add(new Stain(mark, uniform(rnd, 0.05, 0.95), uniform(rnd, 0.05, 0.95), radius, strength, uniform(rnd, 0.85, 1.15)));
		}

		int foxing = 2 + rnd.nextInt(13);
		return new Wear(tears, nicks, creases, stains, foxing);
	}

	private static Tear tear(SplittableRandom rnd, int corner, double reach) {
		List<Tear.Wave> waves = List.of(
			new Tear.Wave(uniform(rnd, 0.03, 0.07), uniform(rnd, 8, 18), uniform(rnd, 0, 2 * Math.PI)),
			new Tear.Wave(uniform(rnd, 0.015, 0.045), uniform(rnd, 30, 50), uniform(rnd, 0, 2 * Math.PI)),
			new Tear.Wave(uniform(rnd, 0.005, 0.02), uniform(rnd, 80, 110), uniform(rnd, 0, 2 * Math.PI)));
		return new Tear(corner, reach, uniform(rnd, -0.6, 0.6), waves);
	}

	private static Crease crease(SplittableRandom rnd) {
		Fold fold = Fold.values()[weighted(rnd, 0.45, 0.3, 0.25)];
		double bend = uniform(rnd, -0.012, 0.012), strength = uniform(rnd, 0.75, 1.15);
		return switch (fold) {
			case ACROSS -> new Crease(fold, 0.5, uniform(rnd, 0.3, 0.7), uniform(rnd, -0.1, 0.1), bend, strength);
			case DOWN -> new Crease(fold, uniform(rnd, 0.3, 0.7), 0.5, Math.PI / 2 + uniform(rnd, -0.1, 0.1), bend, strength);
			case CORNER -> {
				int corner = rnd.nextInt(4);
				double cut = uniform(rnd, 0.15, 0.35);
				double cx = (corner & 1) == 0 ? cut / 2 : 1 - cut / 2, cy = (corner & 2) == 0 ? cut / 2 : 1 - cut / 2;
				double angle = ((corner == 0 || corner == 3) ? -Math.PI / 4 : Math.PI / 4) + uniform(rnd, -0.15, 0.15);
				yield new Crease(fold, cx, cy, angle, bend, strength);
			}
		};
	}

	/** An index chosen with the given weights, which sum to 1. */
	private static int weighted(SplittableRandom rnd, double... weights) {
		double pick = rnd.nextDouble();
		for (int i = 0; i < weights.length - 1; i++) {
			pick -= weights[i];
			if (pick < 0) {
				return i;
			}
		}
		return weights.length - 1;
	}

	private static double uniform(SplittableRandom rnd, double from, double to) {
		return from + rnd.nextDouble() * (to - from);
	}
}
