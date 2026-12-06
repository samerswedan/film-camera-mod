package filmcamera.tripod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import filmcamera.tripod.SelfTimer.Event;

class SelfTimerTest {
	@Test
	void tenSecondsLong() {
		assertEquals(200, SelfTimer.DURATION_TICKS);
	}

	@Test
	void firesAtZero() {
		assertEquals(Event.FIRE, SelfTimer.at(0));
	}

	@Test
	void clicksEachSecondThenFasterInTheLastTwo() {
		int clicks = 0;
		int fastClicks = 0;
		for (int left = SelfTimer.DURATION_TICKS - 1; left > 0; left--) {
			if (SelfTimer.at(left) == Event.CLICK) {
				clicks++;
				if (left <= 40) {
					fastClicks++;
				}
			}
		}
		assertEquals(Event.CLICK, SelfTimer.at(180));
		assertEquals(Event.NONE, SelfTimer.at(179));
		assertEquals(8, fastClicks, "every quarter second over the last two");
		assertEquals(8 + 7, clicks, "seven slow clicks between 9 s and 3 s");
	}

	@Test
	void pitchRisesAtTheEnd() {
		assertTrue(SelfTimer.clickPitch(5) > SelfTimer.clickPitch(40));
	}
}
