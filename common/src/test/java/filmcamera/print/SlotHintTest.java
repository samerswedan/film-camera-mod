package filmcamera.print;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SlotHintTest {
	private static final int O = 0;
	private static final int P = 0xFFE0E0E0;
	private static final int H = SlotHint.COLOR;

	@Test
	void hintIsTheItemsOutlineInVanillasHintGrey() {
		assertEquals(0xFF555555, SlotHint.COLOR, "the grey of vanilla's slot hints");
		int[] item = {
			O, O, O, O, O,
			O, P, P, P, O,
			O, P, P, P, O,
			O, P, P, P, O,
			O, O, O, O, O};

		assertArrayEquals(new int[] {
			O, O, O, O, O,
			O, H, H, H, O,
			O, H, O, H, O,
			O, H, H, H, O,
			O, O, O, O, O}, SlotHint.outline(item, 5, 5));
	}

	@Test
	void pixelsOnTheImageEdgeAreOutline() {
		int[] item = {
			P, P, P,
			P, P, P,
			P, P, P};

		assertArrayEquals(new int[] {
			H, H, H,
			H, O, H,
			H, H, H}, SlotHint.outline(item, 3, 3));
	}

	@Test
	void anyVisiblePixelIsPartOfTheShape() {
		int faint = 0x10FFFFFF;
		int[] item = {
			faint, faint, faint,
			faint, P, faint,
			faint, faint, faint};

		assertArrayEquals(new int[] {
			H, H, H,
			H, O, H,
			H, H, H}, SlotHint.outline(item, 3, 3));
	}

	@Test
	void outlineFollowsTheShapesSteps() {
		// A diagonal-ish sheet like vanilla paper: only pixels touching empty space are drawn.
		int[] item = {
			O, P, P, O,
			P, P, P, P,
			P, P, P, P,
			O, P, P, O};

		assertArrayEquals(new int[] {
			O, H, H, O,
			H, O, O, H,
			H, O, O, H,
			O, H, H, O}, SlotHint.outline(item, 4, 4));
	}
}
