package filmcamera.photo.cache;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import filmcamera.net.Chunks;
import filmcamera.photo.cache.PhotoCache.State;

class PhotoCacheTest {
	private static byte[] png(int size) {
		byte[] b = new byte[size];
		for (int i = 0; i < size; i++) {
			b[i] = (byte) (i * 31);
		}
		return b;
	}

	@Test
	void cacheRequestsEachIdOnce() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		assertTrue(c.shouldRequest(id));
		for (int i = 0; i < 50; i++) {
			assertFalse(c.shouldRequest(id));
		}
		assertEquals(State.REQUESTED, c.state(id));
	}

	@Test
	void chunksBecomeReady() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		byte[] png = png(Chunks.CHUNK_SIZE + 500);
		c.shouldRequest(id);
		var parts = Chunks.split(png, Chunks.CHUNK_SIZE);
		c.onChunk(id, 0, 2, png.length, parts.get(0));
		assertEquals(State.REQUESTED, c.state(id));
		c.onChunk(id, 1, 2, png.length, parts.get(1));
		assertEquals(State.READY, c.state(id));
		assertArrayEquals(png, c.png(id).orElseThrow());
		assertFalse(c.shouldRequest(id));
	}

	@Test
	void missingPhotoMarksPlaceholder() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		c.shouldRequest(id);
		c.onMissing(id);
		assertEquals(State.MISSING, c.state(id));
		assertFalse(c.shouldRequest(id));
		assertTrue(c.png(id).isEmpty());
	}

	@Test
	void clearResets() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		c.shouldRequest(id);
		c.onMissing(id);
		c.clear();
		assertEquals(State.NONE, c.state(id));
		assertTrue(c.shouldRequest(id));
	}

	@Test
	void trimForgetsTheLongestUnusedButNotOnesInUse() {
		AtomicLong now = new AtomicLong(1_000);
		PhotoCache c = new PhotoCache(now::get);
		UUID[] ids = new UUID[4];
		byte[] png = png(100);
		for (int i = 0; i < ids.length; i++) {
			ids[i] = UUID.randomUUID();
			now.incrementAndGet();
			c.shouldRequest(ids[i]);
			c.onChunk(ids[i], 0, 1, png.length, png);
		}
		c.trim(400, id -> false);
		assertEquals(State.READY, c.state(ids[0]), "they all fit");
		now.incrementAndGet();
		c.png(ids[1]);
		c.trim(200, id -> id.equals(ids[0]));
		assertEquals(State.READY, c.state(ids[0]), "in use");
		assertEquals(State.READY, c.state(ids[1]), "used most recently");
		assertEquals(State.NONE, c.state(ids[2]));
		assertEquals(State.NONE, c.state(ids[3]));
		assertTrue(c.shouldRequest(ids[2]), "asked for again when wanted");
	}

	@Test
	void unrequestedChunksIgnored() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		byte[] png = png(100);
		c.onChunk(id, 0, 1, png.length, png);
		assertEquals(State.NONE, c.state(id));
	}

	@Test
	void badChunkMarksMissing() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		c.shouldRequest(id);
		c.onChunk(id, 0, 1, Chunks.MAX_PHOTO_BYTES + 1, new byte[10]);
		assertEquals(State.MISSING, c.state(id));
	}

	@Test
	void stalledRequestIsRetried() {
		AtomicLong now = new AtomicLong(1_000);
		PhotoCache c = new PhotoCache(now::get);
		UUID id = UUID.randomUUID();
		assertTrue(c.shouldRequest(id));
		now.addAndGet(PhotoCache.RETRY_MILLIS - 1);
		assertFalse(c.shouldRequest(id));
		now.addAndGet(2);
		assertTrue(c.shouldRequest(id), "a request with no answer is asked again");
	}

	/** The server answers only so many at once, so the rest wait here and are asked for as soon as one is answered. */
	@Test
	void asksForOnlyAsManyAsTheServerTakes() {
		AtomicLong now = new AtomicLong(1_000);
		PhotoCache c = new PhotoCache(now::get);
		UUID[] wall = new UUID[PhotoCache.MAX_WAITING + 2];
		for (int i = 0; i < wall.length; i++) {
			wall[i] = UUID.randomUUID();
			assertEquals(i < PhotoCache.MAX_WAITING, c.shouldRequest(wall[i]), "photo " + i);
		}
		UUID next = wall[PhotoCache.MAX_WAITING];
		UUID last = wall[PhotoCache.MAX_WAITING + 1];
		assertEquals(State.NONE, c.state(next), "not asked for yet");
		byte[] png = png(10);
		c.onChunk(wall[0], 0, 1, png.length, png);
		assertTrue(c.shouldRequest(next), "one arrived, so the next is asked for at once");
		assertFalse(c.shouldRequest(last));
		c.onMissing(wall[1]);
		assertTrue(c.shouldRequest(last), "a missing one makes room too");
		UUID another = UUID.randomUUID();
		assertFalse(c.shouldRequest(another));
		now.addAndGet(PhotoCache.RETRY_MILLIS);
		assertTrue(c.shouldRequest(another), "requests nobody answered don't hold the others up for good");
	}

	@Test
	void readyPhotoKeepsItsBytes() {
		PhotoCache c = new PhotoCache();
		UUID id = UUID.randomUUID();
		byte[] png = png(10);
		c.shouldRequest(id);
		c.onChunk(id, 0, 1, png.length, png);
		byte[] got = c.png(id).orElseThrow();
		Arrays.fill(got, (byte) 0);
		assertArrayEquals(png(10), c.png(id).orElseThrow());
	}
}
