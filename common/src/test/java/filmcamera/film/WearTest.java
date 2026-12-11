package filmcamera.film;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class WearTest {
	private static final int SEEDS = 300;

	@Test
	void sameSeedSameWear() {
		assertEquals(Wear.of(7), Wear.of(7));
		assertFalse(Wear.of(7).equals(Wear.of(8)));
	}

	@Test
	void tornCornersVary() {
		Set<Integer> corners = new HashSet<>();
		int untorn = 0, nicked = 0, twice = 0;
		double least = 1, most = 0;
		for (long seed = 0; seed < SEEDS; seed++) {
			Wear wear = Wear.of(seed);
			if (wear.tears().isEmpty()) {
				untorn++;
			}
			if (wear.tears().size() > 1) {
				twice++;
			}
			if (!wear.nicks().isEmpty()) {
				nicked++;
			}
			for (Tear tear : wear.tears()) {
				corners.add(tear.corner());
				least = Math.min(least, tear.reach());
				most = Math.max(most, tear.reach());
			}
		}
		assertEquals(Set.of(0, 1, 2, 3), corners, "every corner gets torn on some print");
		assertTrue(untorn > SEEDS / 20 && untorn < SEEDS / 2, "some prints keep their corners: " + untorn);
		assertTrue(twice > 0, "a few lose two corners");
		assertTrue(nicked > SEEDS / 5, "edges get nicked: " + nicked);
		assertTrue(most - least > 0.12, "tears come small and large: " + least + ".." + most);
	}

	@Test
	void creasesAndStainsVary() {
		Set<Wear.Fold> folds = new HashSet<>();
		Set<Wear.Mark> marks = new HashSet<>();
		Set<Integer> creaseCounts = new HashSet<>(), stainCounts = new HashSet<>(), foxing = new HashSet<>();
		for (long seed = 0; seed < SEEDS; seed++) {
			Wear wear = Wear.of(seed);
			wear.creases().forEach(c -> folds.add(c.fold()));
			wear.stains().forEach(s -> marks.add(s.mark()));
			creaseCounts.add(wear.creases().size());
			stainCounts.add(wear.stains().size());
			foxing.add(wear.foxing());
		}
		assertEquals(Set.of(Wear.Fold.values()), folds, "creases across, down and over a corner");
		assertEquals(Set.of(Wear.Mark.values()), marks, "rings, blotches and faded patches");
		assertTrue(creaseCounts.size() >= 2, "crease counts vary: " + creaseCounts);
		assertTrue(stainCounts.size() >= 3, "stain counts vary: " + stainCounts);
		assertTrue(foxing.size() >= 5, "foxing varies: " + foxing);
	}

	@Test
	void aTearStaysInItsCorner() {
		for (long seed = 0; seed < SEEDS; seed++) {
			for (Tear tear : Wear.of(seed).tears()) {
				double cx = (tear.corner() & 1) == 0 ? 0 : 1, cy = (tear.corner() & 2) == 0 ? 0 : 1;
				assertTrue(tear.torn(Math.abs(cx - 0.005), Math.abs(cy - 0.005)), "seed " + seed + ": the corner itself goes");
				for (double u = 0; u <= 1; u += 0.02) {
					for (double v = 0; v <= 1; v += 0.02) {
						if (tear.torn(u, v)) {
							double across = Math.abs(u - cx) + Math.abs(v - cy);
							assertTrue(across < tear.reach() * 1.4, "seed " + seed + ": torn at " + u + "," + v);
						}
					}
				}
			}
		}
	}

	@Test
	void theMiddleIsNeverTornAndNicksStayAtTheEdge() {
		for (long seed = 0; seed < SEEDS; seed++) {
			Wear wear = Wear.of(seed);
			for (double u = 0.3; u <= 0.7; u += 0.01) {
				for (double v = 0.3; v <= 0.7; v += 0.01) {
					assertFalse(wear.torn(u, v), "seed " + seed + ": " + u + "," + v);
				}
			}
			for (Wear.Nick nick : wear.nicks()) {
				for (double u = 0; u <= 1; u += 0.004) {
					for (double v = 0; v <= 1; v += 0.004) {
						if (nick.torn(u, v)) {
							double edge = Math.min(Math.min(u, 1 - u), Math.min(v, 1 - v));
							assertTrue(edge < 0.025, "seed " + seed + ": nick reaches " + edge);
						}
					}
				}
			}
		}
	}
}
