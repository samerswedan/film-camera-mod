package filmcamera.photo;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import filmcamera.film.FilmLook;

/**
 * Develops frames on one background thread, so a full roll (about half a second of image processing)
 * never stalls the server tick. While a frame is being developed, {@link #isDeveloping} says so, letting
 * photo requests wait for it instead of being told the photo is missing. Pure Java: no Minecraft imports.
 */
public final class PhotoDeveloper implements AutoCloseable {
	private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "filmcamera-develop");
		thread.setDaemon(true);
		return thread;
	});
	private final Set<UUID> developing = ConcurrentHashMap.newKeySet();

	/**
	 * Queues the frames for developing and returns at once.
	 *
	 * @param onResult told each frame's result, on the developer thread
	 */
	public CompletableFuture<Void> develop(PhotoStore store, List<UUID> frames, FilmLook look,
		BiConsumer<UUID, PhotoStore.DevelopResult> onResult) {
		return develop(store, frames, look, false, onResult);
	}

	/** As above; when {@code aged}, each frame is aged after the film look, as a watched picture is. */
	public CompletableFuture<Void> develop(PhotoStore store, List<UUID> frames, FilmLook look, boolean aged,
		BiConsumer<UUID, PhotoStore.DevelopResult> onResult) {
		developing.addAll(frames);
		return CompletableFuture.runAsync(() -> {
			for (UUID frame : frames) {
				try {
					onResult.accept(frame, store.develop(frame, look, aged));
				} catch (RuntimeException e) {
					onResult.accept(frame, PhotoStore.DevelopResult.CORRUPT);
				} finally {
					developing.remove(frame);
				}
			}
		}, executor);
	}

	/** Blocks until everything queued so far has been developed. */
	public void awaitIdle() {
		CompletableFuture.runAsync(() -> { }, executor).join();
	}

	public boolean isDeveloping(UUID frame) {
		return developing.contains(frame);
	}

	/** Finishes the queued work (so no roll is left half-developed on shutdown), then stops the thread. */
	@Override
	public void close() {
		executor.shutdown();
		try {
			if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
				executor.shutdownNow();
			}
		} catch (InterruptedException e) {
			executor.shutdownNow();
			Thread.currentThread().interrupt();
		}
	}
}
