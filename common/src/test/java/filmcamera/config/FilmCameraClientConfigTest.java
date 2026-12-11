package filmcamera.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FilmCameraClientConfigTest {
	@TempDir
	Path dir;

	/** With no file, watched pictures are allowed, and a file is written so the player can find the setting. */
	@Test
	void aMissingFileAllowsWatchedPicturesAndIsWritten() {
		Path file = dir.resolve("filmcamera-client.json");
		assertTrue(FilmCameraClientConfig.load(file).allowWatchedPictures);
		assertTrue(Files.exists(file));
	}

	@Test
	void aPlayerCanTurnWatchedPicturesOff() throws IOException {
		Path file = dir.resolve("filmcamera-client.json");
		Files.writeString(file, "{\"allowWatchedPictures\": false}");
		assertFalse(FilmCameraClientConfig.load(file).allowWatchedPictures);
	}

	/** A broken file falls back to the default rather than stopping the game. */
	@Test
	void aBrokenFileFallsBackToTheDefault() throws IOException {
		Path file = dir.resolve("filmcamera-client.json");
		Files.writeString(file, "{allowWatchedPictures: ");
		assertTrue(FilmCameraClientConfig.load(file).allowWatchedPictures);
	}
}
