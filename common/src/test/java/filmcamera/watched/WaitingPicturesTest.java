package filmcamera.watched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.JsonOps;

import org.junit.jupiter.api.Test;

import filmcamera.watched.WaitingPictures.Picture;

class WaitingPicturesTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final long DAY = 24000;
	private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
	private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	private static Picture picture(long takenAt, String dimension) {
		return new Picture(UUID.randomUUID(), takenAt, dimension, 1.5, 64, -3.25);
	}

	@Test
	void theNinthKeepsTheNewestEightAndDropsTheFirst() {
		var waiting = new WaitingPictures();
		Picture first = picture(0, OVERWORLD);
		assertEquals(List.of(), waiting.add(A, first));
		for (int i = 1; i < 8; i++) {
			assertEquals(List.of(), waiting.add(A, picture(i, OVERWORLD)));
		}
		assertTrue(waiting.isFull(A, OVERWORLD));
		assertEquals(List.of(first.id()), waiting.add(A, picture(8, OVERWORLD)));
		assertEquals(1, waiting.takeOldest(A, OVERWORLD, 100 * DAY, DAY).orElseThrow().takenAt());
	}

	@Test
	void dimensionsDontCrowdEachOther() {
		var waiting = new WaitingPictures();
		for (int i = 0; i < 8; i++) {
			waiting.add(A, picture(i, OVERWORLD));
		}
		assertTrue(waiting.isFull(A, OVERWORLD));
		assertFalse(waiting.isFull(A, NETHER));
		assertEquals(List.of(), waiting.add(A, picture(9, NETHER)));
		assertTrue(waiting.takeOldest(A, OVERWORLD, 100 * DAY, DAY).isPresent());
	}

	@Test
	void takesTheOldestFromThatDimensionOnly() {
		var waiting = new WaitingPictures();
		Picture nether = picture(0, NETHER);
		Picture old = picture(10, OVERWORLD);
		Picture newer = picture(20, OVERWORLD);
		waiting.add(A, nether);
		waiting.add(A, old);
		waiting.add(A, newer);
		assertEquals(Optional.of(old), waiting.takeOldest(A, OVERWORLD, 3 * DAY, DAY));
		assertEquals(Optional.of(nether), waiting.takeOldest(A, NETHER, 3 * DAY, DAY));
	}

	@Test
	void aPictureUnderADayOldIsNotGiven() {
		var waiting = new WaitingPictures();
		Picture young = picture(5 * DAY, OVERWORLD);
		waiting.add(A, young);
		assertEquals(Optional.empty(), waiting.takeOldest(A, OVERWORLD, 6 * DAY - 1, DAY));
		assertEquals(Optional.of(young), waiting.takeOldest(A, OVERWORLD, 6 * DAY, DAY));
	}

	@Test
	void aPictureTakenIsGoneAndTheNextComes() {
		var waiting = new WaitingPictures();
		Picture first = picture(0, OVERWORLD);
		Picture second = picture(1, OVERWORLD);
		waiting.add(A, first);
		waiting.add(A, second);
		assertEquals(Optional.of(first), waiting.takeOldest(A, OVERWORLD, 2 * DAY, DAY));
		assertEquals(Optional.of(second), waiting.takeOldest(A, OVERWORLD, 2 * DAY, DAY));
		assertEquals(Optional.empty(), waiting.takeOldest(A, OVERWORLD, 2 * DAY, DAY));
	}

	@Test
	void anotherPlayersPicturesAreNeverReturned() {
		var waiting = new WaitingPictures();
		waiting.add(A, picture(0, OVERWORLD));
		assertEquals(Optional.empty(), waiting.takeOldest(B, OVERWORLD, 10 * DAY, DAY));
		assertFalse(waiting.isFull(B, OVERWORLD));
		assertTrue(waiting.takeOldest(A, OVERWORLD, 10 * DAY, DAY).isPresent());
	}

	@Test
	void oldestAndCountLeaveTheListAlone() {
		var waiting = new WaitingPictures();
		assertEquals(Optional.empty(), waiting.oldest(A, OVERWORLD));
		Picture first = picture(1, OVERWORLD);
		waiting.add(A, picture(2, OVERWORLD));
		waiting.add(A, first);
		assertEquals(2, waiting.count(A, OVERWORLD));
		assertEquals(Optional.of(first), waiting.oldest(A, OVERWORLD));
		assertEquals(2, waiting.count(A, OVERWORLD));
		assertEquals(0, waiting.count(A, NETHER));
	}

	@Test
	void ripenMakesOnlyThatPlayersPicturesOlder() {
		var waiting = new WaitingPictures();
		Picture a1 = picture(5 * DAY, OVERWORLD), a2 = picture(5 * DAY, NETHER), b1 = picture(5 * DAY, OVERWORLD);
		waiting.add(A, a1);
		waiting.add(A, a2);
		waiting.add(B, b1);
		assertEquals(Optional.empty(), waiting.oldest(A, OVERWORLD).filter(p -> 5 * DAY + 10 - p.takenAt() >= DAY));
		assertEquals(2, waiting.ripen(A, DAY));
		assertEquals(4 * DAY, waiting.oldest(A, OVERWORLD).orElseThrow().takenAt());
		assertEquals(4 * DAY, waiting.oldest(A, NETHER).orElseThrow().takenAt());
		assertEquals(a1.id(), waiting.oldest(A, OVERWORLD).orElseThrow().id());
		assertEquals(5 * DAY, waiting.oldest(B, OVERWORLD).orElseThrow().takenAt(), "B untouched");
		assertTrue(waiting.takeOldest(A, OVERWORLD, 5 * DAY + 10, DAY).isPresent(), "a day old now");
	}

	@Test
	void allListsEveryDimensionOldestFirst() {
		var waiting = new WaitingPictures();
		Picture n = picture(3, NETHER), o1 = picture(1, OVERWORLD), o2 = picture(2, OVERWORLD);
		waiting.add(A, o2);
		waiting.add(A, n);
		waiting.add(A, o1);
		var all = waiting.all(A);
		assertEquals(List.of(o1, o2), all.get(OVERWORLD));
		assertEquals(List.of(n), all.get(NETHER));
		assertTrue(waiting.all(B).isEmpty());
	}

	@Test
	void codecRoundTripKeepsEverything() {
		var waiting = new WaitingPictures();
		Picture a1 = picture(3, OVERWORLD), a2 = picture(7, NETHER), b1 = picture(4, OVERWORLD);
		waiting.add(A, a1);
		waiting.add(A, a2);
		waiting.add(B, b1);
		var json = WaitingPictures.CODEC.encodeStart(JsonOps.INSTANCE, waiting).getOrThrow();
		WaitingPictures back = WaitingPictures.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		assertEquals(waiting, back);
		assertEquals(Optional.of(a1), back.takeOldest(A, OVERWORLD, 10 * DAY, DAY));
		assertEquals(Optional.of(a2), back.takeOldest(A, NETHER, 10 * DAY, DAY));
		assertEquals(Optional.of(b1), back.takeOldest(B, OVERWORLD, 10 * DAY, DAY));
	}
}
