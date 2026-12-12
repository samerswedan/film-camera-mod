package filmcamera.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import filmcamera.film.FilmRollContents;

/** Server config, stored as {@code config/filmcamera.json}. */
public final class FilmCameraConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public int shotsPerRoll = 16;
	public long shotCooldownMillis = 1000;
	public int maxUploadsPerMinute = 20;
	/**
	 * The most disk the world's photos may use, in megabytes; 0 for no limit. Once it is reached no new pictures are
	 * taken (players are told) until photo files are removed; the photos already kept are never touched.
	 */
	public int maxPhotoStorageMb = 1024;
	/** Whether the game now and then takes a picture of each player, unseen, that may turn up later in a chest. */
	public boolean watchedPhotos = true;
	/** The least and most time between two watched pictures of one player, in minutes of play. */
	public int watchedMinMinutes = 20;
	public int watchedMaxMinutes = 40;
	/**
	 * One structure chest in this many gets a watched-picture roll. Read when loot tables load: a change takes effect
	 * on /reload or a restart.
	 */
	public int watchedChestOneIn = 8;

	/** Reads the file, writing defaults if it is missing. Bad JSON falls back to defaults (and leaves the file alone). */
	public static FilmCameraConfig load(Path file) {
		FilmCameraConfig config = null;
		if (Files.exists(file)) {
			try {
				config = GSON.fromJson(Files.readString(file), FilmCameraConfig.class);
			} catch (IOException | JsonParseException e) {
				filmcamera.FilmCamera.LOGGER.warn("Film Camera: couldn't read {}, using the defaults: {}", file, e.getMessage());
				config = null;
			}
		} else {
			config = new FilmCameraConfig();
			try {
				Files.createDirectories(file.getParent());
				Files.writeString(file, GSON.toJson(config));
			} catch (IOException e) {
				// Running with defaults is fine if the file can't be written.
			}
		}
		if (config == null) {
			config = new FilmCameraConfig();
		}
		config.clamp();
		return config;
	}

	private void clamp() {
		shotsPerRoll = Math.clamp(shotsPerRoll, 1, FilmRollContents.MAX_FRAMES);
		shotCooldownMillis = Math.max(0, shotCooldownMillis);
		maxUploadsPerMinute = Math.max(1, maxUploadsPerMinute);
		maxPhotoStorageMb = Math.max(0, maxPhotoStorageMb);
		watchedMinMinutes = Math.max(1, watchedMinMinutes);
		watchedMaxMinutes = Math.max(watchedMinMinutes, watchedMaxMinutes);
		watchedChestOneIn = Math.max(1, watchedChestOneIn);
	}
}
