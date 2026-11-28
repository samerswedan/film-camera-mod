package filmcamera.photo;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** One {@link PhotoStore} per running server, rooted at {@code <world>/data/filmcamera/photos}. */
public final class ServerPhotos {
	private static final Map<MinecraftServer, PhotoStore> STORES = Collections.synchronizedMap(new WeakHashMap<>());

	private ServerPhotos() {
	}

	public static PhotoStore get(MinecraftServer server) {
		return STORES.computeIfAbsent(server, s ->
			new PhotoStore(s.getWorldPath(LevelResource.ROOT).resolve("data").resolve("filmcamera").resolve("photos")));
	}
}
