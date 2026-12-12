package filmcamera.flash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlashTest {
	@Test
	void modeSwitchesBetweenOffAndOn() {
		assertEquals(FlashMode.ON, FlashMode.OFF.next());
		assertEquals(FlashMode.OFF, FlashMode.ON.next());
	}

	@Test
	void savedAutoIsReadAsOn() {
		assertEquals(FlashMode.ON, FlashMode.find("auto").orElseThrow());
		assertEquals(FlashMode.ON, FlashMode.bySerializedName("auto"));
	}

	@Test
	void unknownModeNameIsOnOnTheWire() {
		assertEquals(FlashMode.ON, FlashMode.bySerializedName("strobe"));
		assertTrue(FlashMode.find("strobe").isEmpty());
	}

	@Test
	void eachDustGivesFourFlashesUpToThirtyTwo() {
		assertEquals(3, FlashCharge.dustToUse(0, 3));
		assertEquals(12, FlashCharge.afterDust(0, 3));
		assertEquals(8, FlashCharge.dustToUse(0, 64), "only what fits");
		assertEquals(32, FlashCharge.afterDust(0, 8));
	}

	@Test
	void fullMeansNoRoomForOneDust() {
		assertTrue(FlashCharge.canTakeDust(28));
		assertFalse(FlashCharge.canTakeDust(29));
		assertFalse(FlashCharge.canTakeDust(32));
	}

	@Test
	void wantsToFireIgnoresCharge() {
		assertTrue(new AttachedFlash(0, FlashMode.ON).wantsToFire());
		assertFalse(new AttachedFlash(0, FlashMode.ON).fires());
		assertFalse(new AttachedFlash(5, FlashMode.OFF).wantsToFire());
	}

	@Test
	void onlyWholeDustIsTaken() {
		assertEquals(0, FlashCharge.dustToUse(30, 5), "two flashes of room is less than one dust");
		assertEquals(1, FlashCharge.dustToUse(28, 5));
		assertEquals(0, FlashCharge.dustToUse(32, 5));
	}

	@Test
	void chargeIsKeptInRange() {
		assertEquals(0, FlashCharge.clamp(-4));
		assertEquals(32, FlashCharge.clamp(500));
		assertEquals(32, new AttachedFlash(99, FlashMode.ON).charges());
		assertEquals(FlashMode.ON, new AttachedFlash(1, null).mode());
	}

	@Test
	void aFittedFlashStartsOn() {
		AttachedFlash fitted = AttachedFlash.fitted(5);
		assertEquals(FlashMode.ON, fitted.mode());
		assertTrue(fitted.fires());
	}

	@Test
	void onAlwaysFiresOffNeverAndEmptyNever() {
		assertTrue(AttachedFlash.fitted(5).withMode(FlashMode.ON).fires());
		assertFalse(AttachedFlash.fitted(5).withMode(FlashMode.OFF).fires());
		assertFalse(AttachedFlash.fitted(0).withMode(FlashMode.ON).fires());
	}

	@Test
	void usingAFlashTakesOneCharge() {
		assertEquals(4, AttachedFlash.fitted(5).used().charges());
		assertEquals(0, AttachedFlash.fitted(0).used().charges());
	}
}
