package filmcamera.watched;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import filmcamera.camera.CameraState;

class FramingTest {
	private static final int FOCAL = 50;
	private static final double HALF_VIEW = CameraState.angleOfViewDegrees(FOCAL) / 2;

	@Test
	void sameSeedSameFraming() {
		assertArrayEquals(Framing.offset(11, 12, FOCAL), Framing.offset(11, 12, FOCAL));
	}

	/** Wherever the player is put in the picture, all of them stays in it: head, feet and both sides. */
	@Test
	void theWholeBodyStaysInFrame() {
		for (double distance = 8; distance <= 24; distance += 0.5) {
			for (long seed = 0; seed < 200; seed++) {
				double[] off = Framing.offset(seed, distance, FOCAL);
				double side = Math.toDegrees(Math.atan(Framing.HALF_WIDTH / distance));
				double head = Math.toDegrees(Math.atan(Framing.ABOVE / distance));
				double feet = Math.toDegrees(Math.atan(Framing.BELOW / distance));
				String at = "seed " + seed + " at " + distance + ": " + off[0] + ", " + off[1];
				assertTrue(Math.abs(off[0]) + side < HALF_VIEW, at);
				// pitch down (positive) lifts the player in the picture, towards the top edge; up lowers them
				assertTrue(off[1] + head < HALF_VIEW && -off[1] + feet < HALF_VIEW, at);
			}
		}
	}

	/** Not always in the middle: left and right, often near a third, sometimes higher or lower. */
	@Test
	void thePlayerIsNotAlwaysInTheMiddle() {
		int left = 0, right = 0, centred = 0, raised = 0, lowered = 0;
		for (long seed = 0; seed < 400; seed++) {
			double[] off = Framing.offset(seed, 14, FOCAL);
			if (off[0] < -2) {
				left++;
			} else if (off[0] > 2) {
				right++;
			} else {
				centred++;
			}
			if (off[1] > 1.5) {
				raised++;
			} else if (off[1] < -1.5) {
				lowered++;
			}
		}
		assertTrue(left > 80 && right > 80, "both sides: " + left + " left, " + right + " right");
		assertTrue(centred > 20 && centred < 200, "some centred, most not: " + centred);
		assertTrue(raised > 40 && lowered > 40, "higher and lower: " + raised + ", " + lowered);
	}
}
