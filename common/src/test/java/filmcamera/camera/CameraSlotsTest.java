package filmcamera.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import filmcamera.camera.CameraSlots.Roll;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;

class CameraSlotsTest {
	@Test
	void plainRightClickTakesFreshOrFinishedRollFirst() {
		assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.empty(), Roll.FRESH, true));
		assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.empty(), Roll.FINISHED, true));
	}

	@Test
	void plainRightClickNeverTakesAStartedRoll() {
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.toTake(Optional.empty(), Roll.STARTED, true));
		assertEquals(Optional.empty(), CameraSlots.toTake(Optional.empty(), Roll.STARTED, false));
		assertEquals(Optional.empty(), CameraSlots.toTake(Optional.empty(), Roll.NONE, false));
	}

	@Test
	void highlightedSlotComesOutEvenIfStarted() {
		assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.of(CameraSlot.FILM), Roll.STARTED, true));
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.toTake(Optional.of(CameraSlot.FLASH), Roll.FRESH, true));
	}

	@Test
	void highlightOnEmptySlotFallsBackToPlainRule() {
		assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.of(CameraSlot.FLASH), Roll.FRESH, false));
		assertEquals(Optional.empty(), CameraSlots.toTake(Optional.of(CameraSlot.FILM), Roll.NONE, false));
	}

	@Test
	void rollStates() {
		FilmRollContents fresh = FilmRollContents.empty(FilmType.COLOR, 16);
		FilmRollContents finished = fresh;
		for (int i = 0; i < 16; i++) {
			finished = finished.withFrame(UUID.randomUUID());
		}
		assertEquals(Roll.NONE, CameraSlots.roll(Optional.empty()));
		assertEquals(Roll.FRESH, CameraSlots.roll(Optional.of(fresh)));
		assertEquals(Roll.STARTED, CameraSlots.roll(Optional.of(fresh.withFrame(UUID.randomUUID()))));
		assertEquals(Roll.FINISHED, CameraSlots.roll(Optional.of(finished)));
	}

	@Test
	void scrollCyclesThroughFilledSlotsAndOff() {
		assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.nextHighlight(Optional.empty(), 1, true, true));
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.of(CameraSlot.FILM), 1, true, true));
		assertEquals(Optional.empty(), CameraSlots.nextHighlight(Optional.of(CameraSlot.FLASH), 1, true, true));
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.empty(), -1, true, true));
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.empty(), 1, false, true), "skips empty film");
		assertEquals(Optional.empty(), CameraSlots.nextHighlight(Optional.empty(), 1, false, false));
	}

	@Test
	void slotIds() {
		assertEquals(0, CameraSlot.FILM.id());
		assertEquals(Optional.of(CameraSlot.FLASH), CameraSlot.byId(1));
		assertEquals(Optional.empty(), CameraSlot.byId(-1));
		assertEquals(Optional.empty(), CameraSlot.byId(7));
	}
}
