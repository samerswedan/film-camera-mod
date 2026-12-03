package filmcamera.net;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class UploadGuardTest {
	@Test
	void guardEnforcesCooldown() {
		var g = new UploadGuard(1000, 20);
		var p = UUID.randomUUID();
		assertTrue(g.tryBegin(p, 0));
		assertFalse(g.tryBegin(p, 500));
		assertTrue(g.tryBegin(p, 1000));
	}

	@Test
	void guardEnforcesPerMinuteCap() {
		var g = new UploadGuard(0, 3);
		var p = UUID.randomUUID();
		for (int i = 0; i < 3; i++) {
			assertTrue(g.tryBegin(p, i));
		}
		assertFalse(g.tryBegin(p, 10));
		assertTrue(g.tryBegin(p, 60_011));
	}

	@Test
	void playersAreLimitedSeparately() {
		var g = new UploadGuard(1000, 20);
		assertTrue(g.tryBegin(UUID.randomUUID(), 0));
		assertTrue(g.tryBegin(UUID.randomUUID(), 0));
	}
}
