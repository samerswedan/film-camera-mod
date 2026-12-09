package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import filmcamera.photo.PrintDevelopment.Step;

class PrintDevelopmentTest {
	@Test
	void anUndevelopedPrintStartsWhenHeld() {
		assertEquals(Step.START, PrintDevelopment.step(true, null, true, 500));
		assertEquals(Step.NONE, PrintDevelopment.step(true, null, false, 500));
	}

	@Test
	void aDevelopingPrintFinishesAfterEightyTicks() {
		assertEquals(Step.NONE, PrintDevelopment.step(false, 100L, true, 179));
		assertEquals(Step.FINISH, PrintDevelopment.step(false, 100L, true, 180));
		assertEquals(Step.FINISH, PrintDevelopment.step(false, 100L, false, 10_000));
	}

	@Test
	void aPlainPrintNeverChanges() {
		assertEquals(Step.NONE, PrintDevelopment.step(false, null, true, 500));
	}

	@Test
	void progressFollowsGameTime() {
		assertEquals(0.0, PrintDevelopment.progress(true, null, 1000), 1e-9);
		assertEquals(0.0, PrintDevelopment.progress(false, 1000L, 1000), 1e-9);
		assertEquals(0.5, PrintDevelopment.progress(false, 1000L, 1040), 1e-9);
		assertEquals(1.0, PrintDevelopment.progress(false, 1000L, 99_999), 1e-9);
		assertEquals(1.0, PrintDevelopment.progress(false, null, 1000), 1e-9);
	}

	@Test
	void aStartAheadOfTheWorldsTimeCountsAsDeveloped() {
		// Carried into a world whose clock is behind (creative saved hotbars, /give): don't leave it blank for days.
		assertEquals(Step.FINISH, PrintDevelopment.step(false, 1000L, true, 500));
		assertEquals(1.0, PrintDevelopment.progress(false, 1000L, 500), 1e-9);
	}

	@Test
	void undevelopedWinsOverDeveloping() {
		assertEquals(0.0, PrintDevelopment.progress(true, 1000L, 5000), 1e-9);
	}
}
