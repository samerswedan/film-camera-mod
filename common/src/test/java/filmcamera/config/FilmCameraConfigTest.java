package filmcamera.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FilmCameraConfigTest {
	@TempDir
	Path dir;

	@Test
	void missingFileWritesDefaults() {
		var c = FilmCameraConfig.load(dir.resolve("filmcamera.json"));
		assertEquals(16, c.shotsPerRoll);
		assertEquals(1000, c.shotCooldownMillis);
		assertEquals(20, c.maxUploadsPerMinute);
		assertTrue(Files.exists(dir.resolve("filmcamera.json")));
	}

	@Test
	void badJsonFallsBack() throws IOException {
		Files.writeString(dir.resolve("filmcamera.json"), "{not json");
		assertEquals(16, FilmCameraConfig.load(dir.resolve("filmcamera.json")).shotsPerRoll);
	}

	@Test
	void readsCustomValues() throws IOException {
		Files.writeString(dir.resolve("filmcamera.json"), "{\"shotsPerRoll\": 24, \"shotCooldownMillis\": 500, \"maxUploadsPerMinute\": 5}");
		var c = FilmCameraConfig.load(dir.resolve("filmcamera.json"));
		assertEquals(24, c.shotsPerRoll);
		assertEquals(500, c.shotCooldownMillis);
		assertEquals(5, c.maxUploadsPerMinute);
	}

	@Test
	void nonsenseValuesAreClamped() throws IOException {
		Files.writeString(dir.resolve("filmcamera.json"), "{\"shotsPerRoll\": 0, \"shotCooldownMillis\": -5, \"maxUploadsPerMinute\": 0}");
		var c = FilmCameraConfig.load(dir.resolve("filmcamera.json"));
		assertEquals(1, c.shotsPerRoll);
		assertEquals(0, c.shotCooldownMillis);
		assertEquals(1, c.maxUploadsPerMinute);
	}

	@Test
	void shotsPerRollIsCappedAtWhatARollCanSync() throws IOException {
		// The roll's frame list is sent to clients with a 256-entry limit; more kicks the player.
		Files.writeString(dir.resolve("filmcamera.json"), "{\"shotsPerRoll\": 1000}");
		assertEquals(filmcamera.film.FilmRollContents.MAX_FRAMES, FilmCameraConfig.load(dir.resolve("filmcamera.json")).shotsPerRoll);
		assertEquals(256, filmcamera.film.FilmRollContents.MAX_FRAMES);
	}
}
