package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SeenPhotosTest {
	@TempDir
	Path dir;

	@Test
	void nothingIsSeenWithoutAFile() {
		SeenPhotos seen = new SeenPhotos(dir.resolve("seen.txt"));
		assertFalse(seen.isSeen(UUID.randomUUID()));
	}

	@Test
	void aPhotoMarkedSeenStaysSeenAfterRestart() {
		Path file = dir.resolve("sub/seen.txt");
		UUID id = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		new SeenPhotos(file).markSeen(id);

		SeenPhotos again = new SeenPhotos(file);
		assertTrue(again.isSeen(id));
		assertFalse(again.isSeen(other));
	}

	@Test
	void garbageLinesAreIgnored() throws IOException {
		Path file = dir.resolve("seen.txt");
		UUID id = UUID.randomUUID();
		Files.writeString(file, "not a uuid\n\n" + id + "\n");
		assertTrue(new SeenPhotos(file).isSeen(id));
	}

	@Test
	void markingTwiceWritesOnce() throws IOException {
		Path file = dir.resolve("seen.txt");
		UUID id = UUID.randomUUID();
		SeenPhotos seen = new SeenPhotos(file);
		seen.markSeen(id);
		seen.markSeen(id);
		assertTrue(Files.readAllLines(file).size() == 1);
	}
}
