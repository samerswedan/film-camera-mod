package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import filmcamera.film.FilmLook;
import filmcamera.photo.PhotoStore.DevelopResult;

class PhotoStoreTest {
	@TempDir
	Path dir;

	@Test
	void rawIsNotServed() {
		var s = new PhotoStore(dir);
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		assertFalse(s.isDeveloped(id));
		assertTrue(s.developedPng(id).isEmpty());
	}

	@Test
	void developProducesPngAndRemovesRaw() {
		var s = new PhotoStore(dir);
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		assertEquals(DevelopResult.DEVELOPED, s.develop(id, FilmLook.COLOR_WARM));
		assertEquals(256 * 256, PhotoImages.decodePng(s.developedPng(id).orElseThrow()).length);
		assertFalse(Files.exists(dir.resolve("raw").resolve(id + ".png")));
	}

	@Test
	void photosSetAsideDontCountAndComeBackWhenWanted() {
		var s = new PhotoStore(dir);
		var developed = UUID.randomUUID();
		var raw = UUID.randomUUID();
		s.saveRaw(developed, gray());
		s.develop(developed, FilmLook.COLOR_WARM);
		s.saveRaw(raw, gray());
		long before = s.usedBytes();
		byte[] png = s.developedPng(developed).orElseThrow();

		assertTrue(s.setAside(developed));
		assertTrue(s.setAside(raw));
		assertFalse(s.setAside(UUID.randomUUID()), "nothing to move");
		assertEquals(0, s.usedBytes());
		assertEquals(0, new PhotoStore(dir).usedBytes(), "nor after a restart");
		assertEquals(new PhotoStore.Usage(2, before), s.unused());
		assertEquals(0, s.developed().count() + s.undeveloped().count());

		assertArrayEquals(png, s.developedPng(developed).orElseThrow(), "someone looked at it");
		assertEquals(DevelopResult.DEVELOPED, s.develop(raw, FilmLook.COLOR_WARM), "its roll was developed");
		assertEquals(0, s.unused().count());
		assertEquals(2, s.developed().count());
		assertEquals(s.developed().bytes(), s.usedBytes());
	}

	@Test
	void deletingUnusedLeavesTheRest() {
		var s = new PhotoStore(dir);
		var gone = UUID.randomUUID();
		var kept = UUID.randomUUID();
		s.saveRaw(gone, gray());
		s.saveRaw(kept, gray());
		s.setAside(gone);
		assertEquals(1, s.deleteUnused());
		assertEquals(DevelopResult.MISSING, s.develop(gone, FilmLook.COLOR_WARM));
		assertTrue(s.hasRaw(kept));
		assertEquals(s.undeveloped().bytes(), s.usedBytes());
	}

	@Test
	void onlyOlderPhotosAreListed() throws IOException {
		var s = new PhotoStore(dir);
		var old = UUID.randomUUID();
		var fresh = UUID.randomUUID();
		s.saveRaw(old, gray());
		s.saveRaw(fresh, gray());
		Files.write(dir.resolve("not-a-photo.png"), new byte[1]);
		Instant hourAgo = Instant.now().minusSeconds(3600);
		for (String name : new String[] {"raw/" + old + ".png", "not-a-photo.png"}) {
			Files.setLastModifiedTime(dir.resolve(name), FileTime.from(hourAgo.minusSeconds(60)));
		}
		assertEquals(Set.of(old), s.writtenBefore(hourAgo));
	}

	@Test
	void developTwiceIsHarmless() {
		var s = new PhotoStore(dir);
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		s.develop(id, FilmLook.COLOR_WARM);
		assertEquals(DevelopResult.ALREADY_DEVELOPED, s.develop(id, FilmLook.COLOR_WARM));
	}

	@Test
	void missingRawReportsMissing() {
		assertEquals(DevelopResult.MISSING, new PhotoStore(dir).develop(UUID.randomUUID(), FilmLook.COLOR_WARM));
	}

	@Test
	void corruptRawIsReportedNotThrown() throws IOException {
		var id = UUID.randomUUID();
		Files.createDirectories(dir.resolve("raw"));
		Files.write(dir.resolve("raw").resolve(id + ".png"), new byte[] {1, 2, 3});
		assertEquals(DevelopResult.CORRUPT, new PhotoStore(dir).develop(id, FilmLook.COLOR_WARM));
	}

	@Test
	void storeSurvivesReopen() {
		var id = UUID.randomUUID();
		new PhotoStore(dir).saveRaw(id, gray());
		assertEquals(DevelopResult.DEVELOPED, new PhotoStore(dir).develop(id, FilmLook.BLACK_AND_WHITE));
		assertTrue(new PhotoStore(dir).isDeveloped(id));
	}

	@Test
	void decodeRejectsWrongSize() throws IOException {
		assertThrows(IllegalArgumentException.class, () -> PhotoImages.decodePng(pngOfSize(100, 100)));
	}

	@Test
	void decodeRejectsGarbage() {
		assertThrows(IllegalArgumentException.class, () -> PhotoImages.decodePng(new byte[] {9, 9, 9}));
	}

	@Test
	void encodeDecodeRoundTrip() {
		int[] px = gray();
		px[5] = 0xFF123456;
		assertArrayEquals(px, PhotoImages.decodePng(PhotoImages.encodePng(px)));
	}

	@Test
	void developedPhotoUsesTheLook() {
		var s = new PhotoStore(dir);
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		s.develop(id, FilmLook.BLACK_AND_WHITE);
		int[] out = PhotoImages.decodePng(s.developedPng(id).orElseThrow());
		assertFalse(Arrays.equals(gray(), out), "developed photo should differ from the raw capture");
	}

	@Test
	void agedDevelopKeepsWhatIsTornSeeThrough() throws IOException {
		var s = new PhotoStore(dir);
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		assertEquals(DevelopResult.DEVELOPED, s.develop(id, FilmLook.COLOR_WARM, true));
		BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(s.developedPng(id).orElseThrow()));
		filmcamera.film.Wear wear = filmcamera.film.Wear.of(id.getMostSignificantBits() ^ id.getLeastSignificantBits());
		int size = img.getWidth();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				boolean torn = filmcamera.film.Ageing.tornAt(wear, x, y, size);
				assertEquals(torn ? 0 : 255, img.getRGB(x, y) >>> 24, "pixel " + x + "," + y);
			}
		}
	}

	@Test
	void agedDiffersFromPlainAndPlainIsUnchanged() {
		var plainId = UUID.fromString("00000000-0000-0000-0000-000000000001");
		var plain = new PhotoStore(dir.resolve("a"));
		plain.saveRaw(plainId, gray());
		plain.develop(plainId, FilmLook.COLOR_WARM);
		var aged = new PhotoStore(dir.resolve("b"));
		aged.saveRaw(plainId, gray());
		aged.develop(plainId, FilmLook.COLOR_WARM, true);
		var explicit = new PhotoStore(dir.resolve("c"));
		explicit.saveRaw(plainId, gray());
		explicit.develop(plainId, FilmLook.COLOR_WARM, false);
		assertArrayEquals(plain.developedPng(plainId).orElseThrow(), explicit.developedPng(plainId).orElseThrow());
		assertFalse(Arrays.equals(plain.developedPng(plainId).orElseThrow(), aged.developedPng(plainId).orElseThrow()));
	}

	@Test
	void opaquePhotosStillEncodeWithoutAlpha() throws IOException {
		BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(PhotoImages.encodePng(gray())));
		assertFalse(img.getColorModel().hasAlpha());
	}

	@Test
	void deleteRemovesRawAndDeveloped() {
		var s = new PhotoStore(dir);
		var raw = UUID.randomUUID();
		var developed = UUID.randomUUID();
		s.saveRaw(raw, gray());
		s.saveRaw(developed, gray());
		s.develop(developed, FilmLook.COLOR_WARM);
		s.delete(raw);
		s.delete(developed);
		s.delete(UUID.randomUUID()); // nothing there: harmless
		assertFalse(s.hasRaw(raw));
		assertFalse(s.isDeveloped(developed));
	}

	static int[] gray() {
		int[] px = new int[256 * 256];
		Arrays.fill(px, 0xFF808080);
		return px;
	}

	static byte[] pngOfSize(int w, int h) throws IOException {
		var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		var out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return out.toByteArray();
	}

	/** The store keeps count of how much disk its photos use, raw and developed, and of what was already there. */
	@Test
	void itCountsTheSpaceItsPhotosUse() throws IOException {
		var s = new PhotoStore(dir);
		assertEquals(0, s.usedBytes());
		var id = UUID.randomUUID();
		s.saveRaw(id, gray());
		long raw = Files.size(dir.resolve("raw").resolve(id + ".png"));
		assertEquals(raw, s.usedBytes());
		assertEquals(DevelopResult.DEVELOPED, s.develop(id, FilmLook.COLOR_WARM));
		long developed = Files.size(dir.resolve(id + ".png"));
		assertEquals(developed, s.usedBytes(), "the raw file went when it was developed");
		assertEquals(developed, new PhotoStore(dir).usedBytes(), "a new store counts what's on disk");
		s.delete(id);
		assertEquals(0, s.usedBytes());
	}

	/** Past its limit the store has no room for more photos; no limit (0 or less) always has room. */
	@Test
	void ithasNoRoomPastItsLimit() {
		var s = new PhotoStore(dir);
		assertTrue(s.hasRoom(1));
		s.saveRaw(UUID.randomUUID(), gray());
		assertFalse(s.hasRoom(s.usedBytes()));
		assertTrue(s.hasRoom(s.usedBytes() + 1));
		assertTrue(s.hasRoom(0));
	}
}
