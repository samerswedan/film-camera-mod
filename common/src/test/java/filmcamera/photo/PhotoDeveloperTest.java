package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import filmcamera.film.FilmLook;
import filmcamera.film.FilmType;

class PhotoDeveloperTest {
	@TempDir
	Path root;

	/** A shot is decoded and saved off the caller's thread, and a roll developed straight after still has it. */
	@Test
	void aShotIsSavedInTheBackgroundAndBeforeItIsDeveloped() {
		PhotoStore store = new PhotoStore(root);
		UUID id = UUID.randomUUID();
		CountDownLatch slow = new CountDownLatch(1);
		AtomicReference<Thread> savedOn = new AtomicReference<>();
		AtomicReference<PhotoStore.DevelopResult> result = new AtomicReference<>();
		try (PhotoDeveloper developer = new PhotoDeveloper()) {
			developer.save(store, id, () -> {
				savedOn.set(Thread.currentThread());
				try {
					slow.await();
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
				return new int[PhotoImages.SIZE * PhotoImages.SIZE];
			}, e -> { });
			developer.develop(store, List.of(id), FilmLook.forType(FilmType.COLOR), (frame, r) -> result.set(r));
			assertFalse(store.hasRaw(id), "the caller didn't wait for it");
			slow.countDown();
			developer.awaitIdle();
		}
		assertNotSame(Thread.currentThread(), savedOn.get());
		assertEquals(PhotoStore.DevelopResult.DEVELOPED, result.get());
		assertTrue(store.isDeveloped(id));
	}

	@Test
	void aShotThatCantBeReadIsReportedAndLaterOnesGoOn() {
		PhotoStore store = new PhotoStore(root);
		UUID bad = UUID.randomUUID();
		UUID good = UUID.randomUUID();
		AtomicReference<RuntimeException> failure = new AtomicReference<>();
		try (PhotoDeveloper developer = new PhotoDeveloper()) {
			developer.save(store, bad, () -> PhotoImages.decodePng(new byte[] {1, 2, 3}), failure::set);
			developer.save(store, good, () -> new int[PhotoImages.SIZE * PhotoImages.SIZE], failure::set);
			developer.awaitIdle();
		}
		assertTrue(failure.get() instanceof IllegalArgumentException);
		assertFalse(store.hasRaw(bad));
		assertTrue(store.hasRaw(good));
	}
}
