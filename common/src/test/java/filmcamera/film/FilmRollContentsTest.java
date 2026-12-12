package filmcamera.film;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class FilmRollContentsTest {
	@Test
	void emptyRollHasAllShots() {
		var r = FilmRollContents.empty(FilmType.COLOR, 16);
		assertEquals(16, r.shotsLeft());
		assertTrue(r.isEmpty());
		assertFalse(r.isFull());
	}

	@Test
	void withFrameAppendsAndIsImmutable() {
		var r = FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 2);
		var id = UUID.randomUUID();
		var r2 = r.withFrame(id);
		assertEquals(List.of(id), r2.frames());
		assertEquals(0, r.frames().size());
		assertEquals(1, r2.shotsLeft());
	}

	@Test
	void eachFrameKeepsWhoTookIt() {
		var a = UUID.randomUUID();
		var b = UUID.randomUUID();
		var r = FilmRollContents.empty(FilmType.COLOR, 4).withFrame(a, "Alex").withFrame(b);
		assertEquals(List.of("Alex", ""), r.photographers());
		assertEquals(java.util.Optional.of("Alex"), r.photographer(0));
		assertEquals(java.util.Optional.empty(), r.photographer(1));
		assertEquals(java.util.Optional.empty(), r.photographer(2));
	}

	@Test
	void namesAlwaysMatchTheFrames() {
		var frames = List.of(UUID.randomUUID(), UUID.randomUUID());
		assertEquals(List.of("", ""), new FilmRollContents(FilmType.COLOR, frames, 16).photographers(), "an old roll");
		assertEquals(List.of("A", "B"), new FilmRollContents(FilmType.COLOR, frames, 16, List.of("A", "B", "C")).photographers());
	}

	@Test
	void fullRollRejectsFrame() {
		var r = FilmRollContents.empty(FilmType.COLOR, 1).withFrame(UUID.randomUUID());
		assertTrue(r.isFull());
		assertThrows(IllegalStateException.class, () -> r.withFrame(UUID.randomUUID()));
	}

	@Test
	void serializedNamesRoundTrip() {
		for (var t : FilmType.values()) {
			assertEquals(t, FilmType.bySerializedName(t.serializedName()));
		}
	}

	@Test
	void framesListCannotBeModifiedFromOutside() {
		var r = FilmRollContents.empty(FilmType.COLOR, 4).withFrame(UUID.randomUUID());
		assertThrows(UnsupportedOperationException.class, () -> r.frames().add(UUID.randomUUID()));
	}

	@Test
	void aRollNeverHoldsMoreThanItCanSync() {
		// A /give or edited save can say anything; more than MAX_FRAMES would kick whoever holds the roll.
		assertEquals(FilmRollContents.MAX_FRAMES, new FilmRollContents(FilmType.COLOR, List.of(), 300).capacity());
		var frames = java.util.stream.Stream.generate(UUID::randomUUID).limit(300).toList();
		var full = new FilmRollContents(FilmType.COLOR, frames, 300);
		assertEquals(FilmRollContents.MAX_FRAMES, full.frames().size());
		assertEquals(frames.get(0), full.frames().get(0));
		assertTrue(full.isFull());
	}

	@Test
	void aRollHoldsAtLeastOneShot() {
		assertEquals(1, new FilmRollContents(FilmType.COLOR, List.of(), 0).capacity());
	}
}
