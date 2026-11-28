package filmcamera.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RaisePathTest {
	@Test
	void startsInTheHandAndEndsAtTheEye() {
		assertArrayEquals(new double[] {0, 0, 0}, RaisePath.at(0.0), 1e-9);
		assertArrayEquals(new double[] {1, 1, 1}, RaisePath.at(1.0), 1e-9);
	}

	@Test
	void liftsBeforeItComesIn() {
		double[] early = RaisePath.at(0.35);
		assertTrue(early[RaisePath.UP] > 2 * early[RaisePath.IN], "up " + early[RaisePath.UP] + " vs in " + early[RaisePath.IN]);
	}

	@Test
	void slowsDownAsItArrives() {
		double firstTenth = RaisePath.at(0.1)[RaisePath.UP] - RaisePath.at(0.0)[RaisePath.UP];
		double lastTenth = RaisePath.at(1.0)[RaisePath.UP] - RaisePath.at(0.9)[RaisePath.UP];
		assertTrue(firstTenth > 4 * lastTenth, firstTenth + " vs " + lastTenth);
	}

	@Test
	void neverOvershootsOrGoesBack() {
		double[] previous = RaisePath.at(0.0);
		for (int i = 1; i <= 100; i++) {
			double[] now = RaisePath.at(i / 100.0);
			for (int axis = 0; axis < 3; axis++) {
				assertTrue(now[axis] >= previous[axis] - 1e-12 && now[axis] <= 1.0 + 1e-12, "axis " + axis + " at " + i);
			}
			previous = now;
		}
	}
}
