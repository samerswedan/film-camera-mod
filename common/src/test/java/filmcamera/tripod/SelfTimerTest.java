package filmcamera.tripod;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import filmcamera.tripod.SelfTimer.Event;

class SelfTimerTest {
	/** The timer is as long as the recorded whirr (10.7 s), so the shot comes as it ends. */
	@Test
	void asLongAsTheWhirr() {
		assertEquals(214, SelfTimer.DURATION_TICKS);
	}

	@Test
	void firesAtZeroAndNotBefore() {
		assertEquals(Event.FIRE, SelfTimer.at(0));
		for (int left = 1; left <= SelfTimer.DURATION_TICKS; left++) {
			assertEquals(Event.NONE, SelfTimer.at(left), "nothing at " + left);
		}
	}
}
