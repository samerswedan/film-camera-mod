package filmcamera.photo;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** One {@link PhotoStore} per running server, rooted at {@code <world>/data/filmcamera/photos}. */
public final class ServerPhotos {
	private static final Map<MinecraftServer, PhotoStore> STORES = Collections.synchronizedMap(new WeakHashMap<>());
	private static final Map<MinecraftServer, PhotoDeveloper> DEVELOPERS = Collections.synchronizedMap(new WeakHashMap<>());

	private ServerPhotos() {
	}

	public static PhotoStore get(MinecraftServer server) {
		return STORES.computeIfAbsent(server, s -> new PhotoStore(root(s)));
	}

	private static final Map<MinecraftServer, Boolean> WARNED_FULL = Collections.synchronizedMap(new WeakHashMap<>());

	/**
	 * Whether the world has room for another photo under {@code maxPhotoStorageMb}. The first time it hasn't, the
	 * server owner is told in the log.
	 */
	public static boolean hasRoom(MinecraftServer server) {
		int limitMb = filmcamera.FilmCamera.config().maxPhotoStorageMb;
		PhotoStore store = get(server);
		boolean room = store.hasRoom(limitMb * 1024L * 1024L);
		if (!room && WARNED_FULL.put(server, true) == null) {
			filmcamera.FilmCamera.LOGGER.warn("Film Camera: this world's photos have reached maxPhotoStorageMb ({} MB, using {} MB);"
				+ " no new pictures will be taken until the limit is raised in config/filmcamera.json or photo files are removed",
				limitMb, store.usedBytes() / (1024 * 1024));
		}
		return room;
	}

	/** The background developer for this server. */
	public static PhotoDeveloper developer(MinecraftServer server) {
		return DEVELOPERS.computeIfAbsent(server, s -> new PhotoDeveloper());
	}

	/** Lets queued developing finish before the world is saved and closed. */
	public static void stop(MinecraftServer server) {
		PhotoDeveloper developer = DEVELOPERS.remove(server);
		if (developer != null) {
			developer.close();
		}
	}

	/** The photo directory for this server's world. */
	public static Path root(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("filmcamera").resolve("photos");
	}
}
