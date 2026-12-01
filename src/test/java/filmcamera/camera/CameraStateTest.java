package filmcamera.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CameraStateTest {
	@Test
	void zoomClampsAndSteps() {
		CameraState s = new CameraState();
		s.scroll(1);
		assertEquals(1.25, s.zoom);
		for (int i = 0; i < 40; i++) {
			s.scroll(1);
		}
		assertEquals(4.0, s.zoom);
		for (int i = 0; i < 40; i++) {
			s.scroll(-1);
		}
		assertEquals(1.0, s.zoom);
	}

	@Test
	void fovShrinksWithZoom() {
		CameraState s = new CameraState();
		s.zoom = 2.0;
		assertEquals(0.5, s.fovMultiplier(), 1e-9);
	}

	@Test
	void loweringResetsZoom() {
		CameraState s = new CameraState();
		s.raise(0);
		s.scroll(3);
		s.lower(0);
		assertFalse(s.raised);
		assertEquals(1.0, s.zoom);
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
}
