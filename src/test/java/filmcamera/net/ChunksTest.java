package filmcamera.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class ChunksTest {
	static byte[] randomBytes(int n) {
		byte[] b = new byte[n];
		new Random(1).nextBytes(b);
		return b;
	}

	@Test
	void splitAndReassembleRoundTrip() {
		byte[] d = randomBytes(70_001);
		var parts = Chunks.split(d, Chunks.CHUNK_SIZE);
		assertEquals(3, parts.size());
		var a = new ChunkAssembler(3, d.length, 0);
		for (int i = 0; i < 3; i++) {
			assertEquals(i == 2, a.accept(i, parts.get(i)));
		}
		assertArrayEquals(d, a.result());
	}

	@Test
	void chunksMayArriveOutOfOrder() {
		byte[] d = randomBytes(65_000);
		var parts = Chunks.split(d, Chunks.CHUNK_SIZE);
		var a = new ChunkAssembler(parts.size(), d.length, 0);
		assertFalse(a.accept(2, parts.get(2)));
		assertFalse(a.accept(0, parts.get(0)));
		assertTrue(a.accept(1, parts.get(1)));
		assertArrayEquals(d, a.result());
	}

	@Test
	void assemblerRejectsOversize() {
		assertThrows(IllegalArgumentException.class, () -> new ChunkAssembler(100, Chunks.MAX_PHOTO_BYTES + 1, 0));
	}

	@Test
	void assemblerRejectsMismatchedChunkCount() {
		assertThrows(IllegalArgumentException.class, () -> new ChunkAssembler(5, 40_000, 0));
	}

	@Test
	void assemblerRejectsDuplicateAndOutOfRange() {
		var a = new ChunkAssembler(2, 40_000, 0);
		a.accept(0, new byte[30_000]);
		assertThrows(IllegalArgumentException.class, () -> a.accept(0, new byte[30_000]));
		assertThrows(IllegalArgumentException.class, () -> a.accept(5, new byte[1]));
	}

	@Test
	void assemblerRejectsOverflowingPart() {
		var a = new ChunkAssembler(2, 40_000, 0);
		assertThrows(IllegalArgumentException.class, () -> a.accept(1, new byte[20_000]));
	}

	@Test
	void assemblerTimesOut() {
		var a = new ChunkAssembler(1, 10, 0);
		assertFalse(a.isExpired(14_999));
		assertTrue(a.isExpired(15_001));
	}

	@Test
	void resultBeforeCompleteThrows() {
		var a = new ChunkAssembler(2, 40_000, 0);
		assertThrows(IllegalStateException.class, a::result);
	}
}
