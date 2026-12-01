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
