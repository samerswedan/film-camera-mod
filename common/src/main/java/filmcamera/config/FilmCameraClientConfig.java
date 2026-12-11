package filmcamera.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import filmcamera.FilmCamera;

/** The player's own settings, stored as {@code config/filmcamera-client.json} on their computer. */
public final class FilmCameraClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/**
	 * Whether servers may ask this game for watched pictures: now and then, one unseen frame of the world drawn from a
	 * spot near the player, aimed at them, and sent to the server, where it may turn up later as a Strange Photograph.
	 * Turned off, the game says no and the server doesn't ask again that visit.
	 */
	public boolean allowWatchedPictures = true;

	/** Reads the file, writing defaults if it is missing. A file that can't be read falls back to defaults (and is left alone). */
	public static FilmCameraClientConfig load(Path file) {
		if (Files.exists(file)) {
			try {
				FilmCameraClientConfig config = GSON.fromJson(Files.readString(file), FilmCameraClientConfig.class);
				if (config != null) {
					return config;
				}
			} catch (IOException | JsonParseException e) {
				FilmCamera.LOGGER.warn("Film Camera: couldn't read {}, using the defaults: {}", file, e.getMessage());
			}
			return new FilmCameraClientConfig();
		}
		FilmCameraClientConfig config = new FilmCameraClientConfig();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(config));
		} catch (IOException e) {
			// Running with defaults is fine if the file can't be written.
		}
		return config;
	}
}
