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
