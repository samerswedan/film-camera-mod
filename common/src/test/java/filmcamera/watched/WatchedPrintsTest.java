package filmcamera.watched;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The day written on the back of a watched print, counted from the world's game time as Minecraft counts days. */
class WatchedPrintsTest {
	@Test
	void daysStartAtOne() {
		assertEquals(1, WatchedPrints.day(0));
		assertEquals(1, WatchedPrints.day(23_999));
		assertEquals(2, WatchedPrints.day(24_000));
		assertEquals(14, WatchedPrints.day(13 * 24_000 + 6_000));
	}
}
