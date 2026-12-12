package filmcamera.photo.cleanup;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.IntConsumer;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import filmcamera.photo.PhotoDeveloper;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;

/**
 * Sets aside photos nothing in the world uses any more: no print, roll, album or waiting picture, anywhere it is saved.
 * The world is saved and read through on a background thread, and photos not met are looked for a second time, in case
 * what holds one was carried from a place not read yet to one already read. Nothing is deleted: a photo set aside comes
 * back the moment anyone looks at it.
 */
public final class PhotoCleanup {
	/** Photos newer than this are left alone: what holds them may still be on the move. */
	public static final Duration MIN_AGE = Duration.ofHours(1);

	/** The cleanup running on each server, if any. */
	private static final Map<MinecraftServer, PhotoCleanup> RUNNING = Collections.synchronizedMap(new WeakHashMap<>());

	/** How many photos were looked for, and how many of them were set aside. */
	public record Result(int checked, int setAside) {
	}

	private volatile boolean cancelled;

	private PhotoCleanup() {
	}

	/**
	 * Starts a cleanup. Server thread only.
	 *
	 * @param progress told how far it is, in percent, on the background thread
	 * @return its result, completed on the background thread; or null if one is running already
	 */
	public static CompletableFuture<Result> start(MinecraftServer server, Duration minAge, IntConsumer progress) {
		PhotoCleanup cleanup = new PhotoCleanup();
		if (RUNNING.putIfAbsent(server, cleanup) != null) {
			return null;
		}
		CompletableFuture<Result> result = new CompletableFuture<>();
		Thread thread = new Thread(() -> {
			try {
				Result done = cleanup.run(server, minAge, progress);
				RUNNING.remove(server, cleanup);
				result.complete(done);
			} catch (Throwable e) {
				RUNNING.remove(server, cleanup);
				result.completeExceptionally(e);
			}
		}, "filmcamera-cleanup");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
		return result;
	}

	private Result run(MinecraftServer server, Duration minAge, IntConsumer progress) throws IOException {
		PhotoStore store = ServerPhotos.get(server);
		PhotoDeveloper developer = ServerPhotos.developer(server);
		Set<UUID> photos = store.writtenBefore(Instant.now().minus(minAge));
		photos.removeIf(id -> !IdFinder.canFind(id));
		Set<UUID> unused = new HashSet<>(photos);
		for (int look = 0; look < 2 && !unused.isEmpty(); look++) {
			int before = look * 50;
			unused.removeAll(look(server, unused, percent -> progress.accept(before + percent / 2)));
		}
		int setAside = 0;
		for (UUID id : unused) {
			if (cancelled) {
				throw new WorldScan.Cancelled();
			}
			if (!developer.isDeveloping(id) && store.setAside(id)) {
				setAside++;
			}
		}
		return new Result(photos.size(), setAside);
	}

	/** Saves the world and reads it through. Returns the photos met. */
	private Set<UUID> look(MinecraftServer server, Set<UUID> photos, IntConsumer progress) throws IOException {
		// Forced: with saving turned off (/save-off), what is on disk could be hours old.
		CompletableFuture<Void> saved = server.submit(() -> {
			server.saveEverything(true, true, true);
		});
		while (true) {
			if (cancelled) {
				throw new WorldScan.Cancelled();
			}
			try {
				saved.get(100, TimeUnit.MILLISECONDS);
				break;
			} catch (TimeoutException e) {
				// The server is still at it; it may also be closing, and never get to it.
			} catch (InterruptedException e) {
				throw new WorldScan.Cancelled();
			} catch (ExecutionException e) {
				throw new IOException("the world couldn't be saved (" + e.getCause() + ")", e);
			}
		}
		IdFinder finder = new IdFinder(photos);
		Path world = server.getWorldPath(LevelResource.ROOT);
		WorldScan.run(world, ServerPhotos.root(server), finder, progress, () -> cancelled);
		return finder.found();
	}

	/** Stops a cleanup still running as the server closes. Nothing is set aside from a world only partly read. */
	public static void stop(MinecraftServer server) {
		PhotoCleanup cleanup = RUNNING.remove(server);
		if (cleanup != null) {
			cleanup.cancelled = true;
		}
	}
}
