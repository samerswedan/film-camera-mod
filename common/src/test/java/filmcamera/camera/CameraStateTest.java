package filmcamera.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CameraStateTest {
	@Test
	void startsAt18() {
		assertEquals(18, new CameraState().focalLengthMm());
	}

	@Test
	void scrollMovesOneStopPerNotch() {
		CameraState s = new CameraState();
		s.scroll(0);
		assertEquals(18, s.focalLengthMm());
		s.scroll(1);
		assertEquals(20, s.focalLengthMm());
		s.scroll(2);
		assertEquals(24, s.focalLengthMm(), "a two-notch delta moves two stops, as the hotbar does");
		s.scroll(-1);
		assertEquals(22, s.focalLengthMm());
		for (int i = 0; i < 40; i++) {
			s.scroll(1);
		}
		assertEquals(55, s.focalLengthMm());
		for (int i = 0; i < 40; i++) {
			s.scroll(-1);
		}
		assertEquals(18, s.focalLengthMm());
	}

	@Test
	void trackpadFractionsAddUpToOneStop() {
		CameraState s = new CameraState();
		for (int i = 0; i < 3; i++) {
			s.scroll(0.25);
		}
		assertEquals(18, s.focalLengthMm(), "three quarters of a notch: not yet");
		s.scroll(0.25);
		assertEquals(20, s.focalLengthMm(), "a whole notch: one stop");
	}

	@Test
	void reversingDropsTheLeftover() {
		CameraState s = new CameraState();
		s.scroll(1);
		s.scroll(0.5);
		s.scroll(-0.5);
		assertEquals(20, s.focalLengthMm(), "half a notch each way: no change");
		s.scroll(-0.5);
		assertEquals(18, s.focalLengthMm(), "a whole notch back");
	}

	@Test
	void stopsAreTheSpecList() {
		assertArrayEquals(new int[] {18, 20, 22, 24, 26, 28, 31, 35, 38, 42, 46, 50, 55}, CameraState.FOCAL_STOPS_MM);
	}

	@Test
	void angleOfView() {
		assertEquals(67.38, CameraState.angleOfViewDegrees(18), 0.01);
		assertEquals(37.85, CameraState.angleOfViewDegrees(35), 0.01);
		assertEquals(24.62, CameraState.angleOfViewDegrees(55), 0.01);
	}

	@Test
	void loweringKeepsTheLens() {
		CameraState s = new CameraState();
		s.raise(0);
		s.scroll(1);
		s.scroll(1);
		s.lower(0);
		assertEquals(22, s.focalLengthMm());
	}

	@Test
	void resetLensGoesBackTo18() {
		CameraState s = new CameraState();
		s.scroll(1);
		s.resetLens();
		assertEquals(18, s.focalLengthMm());
	}

	@Test
	void viewFovBlendsWithRaise() {
		CameraState s = new CameraState();
		assertEquals(110.0, s.viewFov(110.0, 1920, 1080, 0), 1e-9, "in the hand: the game's FOV");
		s.raise(0);
		double half = s.viewFov(110.0, 1920, 1080, CameraState.RAISE_MILLIS / 2);
		assertTrue(half < 110.0 && half > 67.38, "gliding: " + half);
		assertEquals(67.38, s.viewFov(110.0, 1920, 1080, CameraState.RAISE_MILLIS), 0.01, "at the eye: the lens");
		assertEquals(67.38, s.viewFov(30.0, 1920, 1080, CameraState.RAISE_MILLIS), 0.01, "whatever the FOV slider says");
	}

	@Test
	void viewFovGlidesBackWhenLowered() {
		CameraState s = new CameraState();
		long up = CameraState.RAISE_MILLIS;
		s.raise(0);
		s.lower(up);
		double half = s.viewFov(110.0, 1920, 1080, up + up / 2);
		assertTrue(half < 110.0 && half > 67.38, "gliding back: " + half);
		assertEquals(110.0, s.viewFov(110.0, 1920, 1080, 2 * up), 1e-9, "back in the hand: the game's FOV");
	}

	@Test
	void tallWindowWidensVerticalFov() {
		CameraState s = new CameraState();
		s.raise(0);
		double fov = s.viewFov(70.0, 1000, 2000, CameraState.RAISE_MILLIS);
		double expected = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(67.38) / 2) * 2.0));
		assertEquals(expected, fov, 0.01);
	}

	@Test
	void zeroSizeWindowIsTreatedAsSquare() {
		CameraState s = new CameraState();
		s.raise(0);
		assertEquals(67.38, s.viewFov(70.0, 0, 0, CameraState.RAISE_MILLIS), 0.01);
	}

	@Test
	void cooldownBlocksQuickShots() {
		CameraState s = new CameraState();
		assertTrue(s.tryShoot(10_000));
		assertFalse(s.tryShoot(10_000 + CameraState.COOLDOWN_MILLIS - 1));
		assertTrue(s.tryShoot(10_000 + CameraState.COOLDOWN_MILLIS));
	}

	@Test
	void raiseEasesUpOverRaiseMillis() {
		CameraState s = new CameraState();
		assertEquals(0.0, s.raiseProgress(0), 1e-9);
		s.raise(1000);
		assertEquals(0.0, s.raiseProgress(1000), 1e-9);
		double half = s.raiseProgress(1000 + CameraState.RAISE_MILLIS / 2);
		assertTrue(half > 0.2 && half < 0.8, "halfway: " + half);
		assertEquals(1.0, s.raiseProgress(1000 + CameraState.RAISE_MILLIS), 1e-9);
		assertTrue(s.isFullyRaised(1000 + CameraState.RAISE_MILLIS));
		assertFalse(s.isFullyRaised(1000 + CameraState.RAISE_MILLIS / 2));
	}

	@Test
	void loweringMidwayReversesFromWhereItIs() {
		CameraState s = new CameraState();
		s.raise(0);
		long mid = CameraState.RAISE_MILLIS / 2;
		double at = s.raiseProgress(mid);
		s.lower(mid);
		assertEquals(at, s.raiseProgress(mid), 1e-6, "no jump when reversing");
		assertTrue(s.raiseProgress(mid + 10) < at, "going back down");
		assertEquals(0.0, s.raiseProgress(mid + CameraState.RAISE_MILLIS), 1e-9);
	}

	@Test
	void shutterBlinkIsBlackThenFades() {
		CameraState s = new CameraState();
		assertEquals(0.0, s.blinkAlpha(5000), 1e-9);
		s.shotTaken(5000);
		assertEquals(1.0, s.blinkAlpha(5000), 1e-9);
		double later = s.blinkAlpha(5000 + CameraState.BLINK_MILLIS * 3 / 4);
		assertTrue(later > 0 && later < 1, "fading: " + later);
		assertEquals(0.0, s.blinkAlpha(5000 + CameraState.BLINK_MILLIS), 1e-9);
	}

	@Test
	void filmAdvancesOnceAfterTheShot() {
		CameraState s = new CameraState();
		s.shotTaken(0);
		assertFalse(s.takeAdvanceDue(CameraState.ADVANCE_DELAY_MILLIS - 1));
		assertEquals(0.0, s.advanceNudgeDegrees(CameraState.ADVANCE_DELAY_MILLIS - 1), 1e-9);
		assertTrue(s.takeAdvanceDue(CameraState.ADVANCE_DELAY_MILLIS));
		assertFalse(s.takeAdvanceDue(CameraState.ADVANCE_DELAY_MILLIS + 5), "only once per shot");
		double nudge = s.advanceNudgeDegrees(CameraState.ADVANCE_DELAY_MILLIS + CameraState.ADVANCE_MILLIS / 2);
		assertTrue(Math.abs(nudge) > 0.2 && Math.abs(nudge) < 3, "a small nudge: " + nudge);
		assertEquals(0.0, s.advanceNudgeDegrees(CameraState.ADVANCE_DELAY_MILLIS + CameraState.ADVANCE_MILLIS), 1e-9);
	}

	@Test
	void focalLengthSnapsToTheNearestStop() {
		CameraState s = new CameraState();
		s.setFocalLengthMm(36);
		assertEquals(35, s.focalLengthMm());
		s.setFocalLengthMm(1000);
		assertEquals(55, s.focalLengthMm());
		assertEquals(18, CameraState.nearestStopMm(-5));
	}

	@Test
	void flashBlinkIsWhiteAndLonger() {
		CameraState s = new CameraState();
		s.shotTaken(1000, true);
		assertTrue(s.blinkIsFlash());
		assertTrue(s.blinkAlpha(1000 + CameraState.BLINK_MILLIS + 10) > 0, "still showing after a plain blink would end");
		s.shotTaken(5000);
		assertFalse(s.blinkIsFlash());
	}

	/**
	 * The cooldown runs again from when the shot's upload goes out, as the server times it from then: a flash shot,
	 * which waits for its light, can't leave the next shot reaching the server too soon.
	 */
	@Test
	void theCooldownRestartsWhenTheUploadGoesOut() {
		CameraState s = new CameraState();
		assertTrue(s.tryShoot(10_000));
		s.uploadSent(10_300);
		assertFalse(s.tryShoot(10_000 + CameraState.COOLDOWN_MILLIS));
		assertTrue(s.tryShoot(10_300 + CameraState.COOLDOWN_MILLIS));
	}
}
