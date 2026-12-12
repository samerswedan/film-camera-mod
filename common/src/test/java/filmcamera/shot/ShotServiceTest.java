package filmcamera.shot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import filmcamera.net.Chunks;
import filmcamera.net.UploadGuard;

class ShotServiceTest {
	private final UUID player = UUID.randomUUID();

	static byte[] pngBytes(int w, int h) {
		var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				img.setRGB(x, y, (x * 7 + y * 13) * 0x010203);
			}
		}
		var out = new ByteArrayOutputStream();
		try {
			ImageIO.write(img, "png", out);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		return out.toByteArray();
	}

	private Optional<byte[]> upload(ShotService s, UUID shotId, byte[] png) {
		List<byte[]> parts = Chunks.split(png, Chunks.CHUNK_SIZE);
		assertTrue(s.begin(player, shotId, parts.size(), png.length, 0, 5));
		Optional<byte[]> r = Optional.empty();
		for (int i = 0; i < parts.size(); i++) {
			r = s.chunk(player, shotId, i, parts.get(i));
		}
		return r;
	}

	@Test
	void completeUploadReturnsThePng() {
		var s = new ShotService(new UploadGuard(0, 100));
		byte[] png = pngBytes(256, 256);
		org.junit.jupiter.api.Assertions.assertArrayEquals(png, upload(s, UUID.randomUUID(), png).orElseThrow());
	}

	@Test
	void rateLimitedBeginsAllocateNothing() {
		var s = new ShotService(new UploadGuard(1000, 100));
		assertTrue(s.begin(player, UUID.randomUUID(), Chunks.chunkCount(Chunks.MAX_PHOTO_BYTES), Chunks.MAX_PHOTO_BYTES, 0, 5));
		var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
		long tid = Thread.currentThread().threadId();
		long before = threads.getThreadAllocatedBytes(tid);
		for (int i = 0; i < 200; i++) {
			assertFalse(s.begin(player, UUID.randomUUID(), Chunks.chunkCount(Chunks.MAX_PHOTO_BYTES), Chunks.MAX_PHOTO_BYTES, 1, 5));
		}
		long allocated = threads.getThreadAllocatedBytes(tid) - before;
		// 200 refused begins at the max size would be ~100 MB if each built its buffer.
		assertTrue(allocated < 5_000_000, "refused begins allocated " + allocated + " bytes");
	}

	@Test
	void rejectsWhenRollFull() {
		assertFalse(new ShotService(new UploadGuard(0, 100)).begin(player, UUID.randomUUID(), 1, 10, 0, 0));
	}

	@Test
	void rejectsWrongSizeImage() {
		var s = new ShotService(new UploadGuard(0, 100));
		assertTrue(upload(s, UUID.randomUUID(), pngBytes(100, 100)).isEmpty());
	}

	@Test
	void rejectsWhatIsntAPng() {
		var s = new ShotService(new UploadGuard(0, 100));
		assertTrue(upload(s, UUID.randomUUID(), new byte[5]).isEmpty());
		assertTrue(upload(s, UUID.randomUUID(), new byte[5000]).isEmpty());
	}

	@Test
	void rejectsBadSizesWithoutThrowing() {
		var s = new ShotService(new UploadGuard(0, 100));
		assertFalse(s.begin(player, UUID.randomUUID(), 99, Chunks.MAX_PHOTO_BYTES + 1, 0, 5));
		assertFalse(s.begin(player, UUID.randomUUID(), 7, 10, 0, 5));
	}

	@Test
	void incompleteUploadConsumesNoShot() {
		var s = new ShotService(new UploadGuard(0, 100));
		var id = UUID.randomUUID();
		byte[] png = pngBytes(256, 256);
		byte[] padded = new byte[Math.max(png.length, Chunks.CHUNK_SIZE + 10)];
		System.arraycopy(png, 0, padded, 0, png.length);
		List<byte[]> parts = Chunks.split(padded, Chunks.CHUNK_SIZE);
		assertTrue(s.begin(player, id, parts.size(), padded.length, 0, 5));
		assertTrue(s.chunk(player, id, 0, parts.get(0)).isEmpty());
		s.tick(16_000);
		assertTrue(s.chunk(player, id, 1, parts.get(1)).isEmpty(), "expired upload must be dropped");
	}

	@Test
	void unknownShotIdIgnored() {
		var s = new ShotService(new UploadGuard(0, 100));
		assertTrue(s.chunk(player, UUID.randomUUID(), 0, new byte[5]).isEmpty());
	}

	@Test
	void badChunkDiscardsUpload() {
		var s = new ShotService(new UploadGuard(0, 100));
		var id = UUID.randomUUID();
		assertTrue(s.begin(player, id, 2, 40_000, 0, 5));
		assertTrue(s.chunk(player, id, 9, new byte[5]).isEmpty());
		assertTrue(s.chunk(player, id, 0, new byte[30_000]).isEmpty(), "upload was discarded after a bad chunk");
		assertFalse(s.hasPending(player));
	}

	@Test
	void disconnectDropsPending() {
		var s = new ShotService(new UploadGuard(0, 100));
		var id = UUID.randomUUID();
		assertTrue(s.begin(player, id, 2, 40_000, 0, 5));
		s.disconnect(player);
		assertFalse(s.hasPending(player));
	}

	@Test
	void guardLimitsShots() {
		var s = new ShotService(new UploadGuard(1000, 100));
		assertTrue(s.begin(player, UUID.randomUUID(), 1, 10, 0, 5));
		assertFalse(s.begin(player, UUID.randomUUID(), 1, 10, 500, 5));
	}

	/** Starting an upload says whether it went ahead, and if not, why. */
	@Test
	void startingSaysWhyAShotWasRefused() {
		ShotService s = new ShotService(new UploadGuard(1000, 100));
		assertEquals(ShotService.Begin.NO_FILM, s.start(player, UUID.randomUUID(), 1, 10, 0, 0));
		assertEquals(ShotService.Begin.INVALID, s.start(player, UUID.randomUUID(), 7, 10, 0, 5));
		assertEquals(ShotService.Begin.STARTED, s.start(player, UUID.randomUUID(), 1, 10, 0, 5));
		assertEquals(ShotService.Begin.TOO_SOON, s.start(player, UUID.randomUUID(), 1, 10, 500, 5));
		assertTrue(ShotService.Begin.TOO_SOON.tellsThePlayer() && !ShotService.Begin.INVALID.tellsThePlayer());
	}
}
