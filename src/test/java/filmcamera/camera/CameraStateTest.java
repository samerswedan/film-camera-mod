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
		s.raise();
		s.scroll(3);
		s.lower();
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
}
