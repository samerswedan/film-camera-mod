package filmcamera.flash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlashTest {
	@Test
	void modeCyclesOffAutoOn() {
		assertEquals(FlashMode.AUTO, FlashMode.OFF.next());
		assertEquals(FlashMode.ON, FlashMode.AUTO.next());
		assertEquals(FlashMode.OFF, FlashMode.ON.next());
	}

	@Test
	void unknownModeNameIsAutoOnTheWire() {
		assertEquals(FlashMode.AUTO, FlashMode.bySerializedName("strobe"));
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
		assertTrue(new AttachedFlash(0, FlashMode.ON).wantsToFireAt(15));
		assertFalse(new AttachedFlash(0, FlashMode.ON).firesAt(15));
		assertTrue(new AttachedFlash(0, FlashMode.AUTO).wantsToFireAt(3));
		assertFalse(new AttachedFlash(0, FlashMode.AUTO).wantsToFireAt(12));
		assertFalse(new AttachedFlash(5, FlashMode.OFF).wantsToFireAt(0));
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
		assertEquals(FlashMode.AUTO, new AttachedFlash(1, null).mode());
	}

	@Test
	void autoFiresInTheDarkOnly() {
		AttachedFlash auto = AttachedFlash.fitted(5);
		assertEquals(FlashMode.AUTO, auto.mode());
		assertTrue(auto.firesAt(0));
		assertTrue(auto.firesAt(7));
		assertFalse(auto.firesAt(8));
		assertFalse(auto.firesAt(15));
	}

	@Test
	void onAlwaysFiresOffNeverAndEmptyNever() {
		assertTrue(AttachedFlash.fitted(5).withMode(FlashMode.ON).firesAt(15));
		assertFalse(AttachedFlash.fitted(5).withMode(FlashMode.OFF).firesAt(0));
		assertFalse(AttachedFlash.fitted(0).withMode(FlashMode.ON).firesAt(0));
	}

	@Test
	void usingAFlashTakesOneCharge() {
		assertEquals(4, AttachedFlash.fitted(5).used().charges());
		assertEquals(0, AttachedFlash.fitted(0).used().charges());
	}
}
