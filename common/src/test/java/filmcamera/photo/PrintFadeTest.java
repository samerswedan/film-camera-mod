package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PrintFadeTest {
	private static final int PAPER = 0xFFF4F0E5;

	@Test
	void atTheStartItIsBlankPaper() {
		assertEquals(PAPER, PrintFade.blend(0xFF102030, PAPER, 0.0));
		assertEquals(PAPER, PrintFade.blend(0xFFE0E0E0, PAPER, 0.0));
	}

	@Test
	void atTheEndItIsExactlyThePhoto() {
		assertEquals(0xFF102030, PrintFade.blend(0xFF102030, PAPER, 1.0));
		assertEquals(0xFFE0E0E0, PrintFade.blend(0xFFE0E0E0, PAPER, 1.0));
		assertEquals(0xFF000000, PrintFade.blend(0xFF000000, PAPER, 1.0));
	}

	@Test
	void shadowsComeUpBeforeHighlights() {
		double t = 0.4;
		int dark = PrintFade.blend(0xFF000000, PAPER, t);
		int light = PrintFade.blend(0xFFB0B0B0, PAPER, t);
		double darkDone = (0xF4 - (dark >> 16 & 0xFF)) / (double) 0xF4;
		double lightDone = (0xF4 - (light >> 16 & 0xFF)) / (double) (0xF4 - 0xB0);
		assertTrue(darkDone > lightDone, "dark " + darkDone + " vs light " + lightDone);
	}

	@Test
	void outOfRangeTimesAreClamped() {
		assertEquals(PAPER, PrintFade.blend(0xFF102030, PAPER, -1.0));
		assertEquals(0xFF102030, PrintFade.blend(0xFF102030, PAPER, 2.0));
	}

	@Test
	void progressRunsOverTheFadeTime() {
		assertEquals(0.0, PrintFade.progress(1000, 1000), 1e-9);
		assertEquals(0.5, PrintFade.progress(1000, 1000 + PrintFade.FADE_MILLIS / 2), 1e-9);
		assertEquals(1.0, PrintFade.progress(1000, 1000 + PrintFade.FADE_MILLIS * 3), 1e-9);
	}
}
