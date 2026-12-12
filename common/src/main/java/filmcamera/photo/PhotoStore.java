package filmcamera.photo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import filmcamera.film.Ageing;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmProcessor;

/**
 * Server-side photo files. Undeveloped captures live in {@code raw/<id>.png} and are never served.
 * Developing applies the film look and writes {@code <id>.png}. Pure Java: no Minecraft imports.
 */
public final class PhotoStore {
	public enum DevelopResult { DEVELOPED, ALREADY_DEVELOPED, MISSING, CORRUPT }

	private final Path root;
	private final Path rawDir;
	/**
	 * Photos a cleanup found nothing using, laid out as {@link #root} is. They don't count towards the limit, and are put
	 * back if one is wanted after all.
	 */
	private final Path unusedDir;
	private final Path unusedRawDir;
	/** Bytes of photo files on disk, raw and developed: counted once at start, then kept up as files come and go. */
	private final AtomicLong used = new AtomicLong();

	public PhotoStore(Path root) {
		this.root = root;
		this.rawDir = root.resolve("raw");
		this.unusedDir = root.resolve("unused");
		this.unusedRawDir = unusedDir.resolve("raw");
		used.set(usage(root).bytes() + usage(rawDir).bytes());
	}

	/** How much disk the photos use, in bytes. */
	public long usedBytes() {
		return used.get();
	}

	/** Whether there is room for another photo under a limit of {@code limitBytes}; 0 or less is no limit. */
	public boolean hasRoom(long limitBytes) {
		return limitBytes <= 0 || used.get() < limitBytes;
	}

	/** How many photos there are of a kind, and the disk they take. */
	public record Usage(int count, long bytes) {
	}

	/** Developed photos in use, as far as is known. */
	public Usage developed() {
		return usage(root);
	}

	/** Shots not developed yet. */
	public Usage undeveloped() {
		return usage(rawDir);
	}

	/** Photos set aside as unused, of both kinds. */
	public Usage unused() {
		Usage developed = usage(unusedDir);
		Usage raw = usage(unusedRawDir);
		return new Usage(developed.count() + raw.count(), developed.bytes() + raw.bytes());
	}

	private static Usage usage(Path dir) {
		List<Path> photos = photosIn(dir);
		return new Usage(photos.size(), photos.stream().mapToLong(PhotoStore::sizeOf).sum());
	}

	private static List<Path> photosIn(Path dir) {
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(f -> f.getFileName().toString().endsWith(".png")).toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	/** Every photo in use, developed or not, whose file was last written before {@code time}. */
	public Set<UUID> writtenBefore(Instant time) {
		Set<UUID> ids = new HashSet<>();
		for (Path dir : List.of(root, rawDir)) {
			for (Path file : photosIn(dir)) {
				String name = file.getFileName().toString();
				try {
					if (Files.getLastModifiedTime(file).toInstant().isBefore(time)) {
						ids.add(UUID.fromString(name.substring(0, name.length() - ".png".length())));
					}
				} catch (IOException | IllegalArgumentException e) {
					// Gone already, or not one of ours: leave it alone.
				}
			}
		}
		return ids;
	}

	/** Takes a photo nothing uses out of the count, keeping its file. True if there was one to move. */
	public synchronized boolean setAside(UUID id) {
		boolean developed = move(developedPath(id), unusedDir, -1);
		boolean raw = move(rawPath(id), unusedRawDir, -1);
		return developed || raw;
	}

	/** Puts back a photo that was set aside, now that something wants it. */
	private synchronized void putBack(UUID id) {
		move(unusedDir.resolve(id + ".png"), root, 1);
		move(unusedRawDir.resolve(id + ".png"), rawDir, 1);
	}

	/** Moves a file into {@code dir}, adding {@code sign} times its size to the count. One that can't be moved stays. */
	private boolean move(Path file, Path dir, int sign) {
		if (!Files.exists(file)) {
			return false;
		}
		try {
			long size = sizeOf(file);
			Files.createDirectories(dir);
			Files.move(file, dir.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
			used.addAndGet(sign * size);
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	/** Deletes the photos set aside as unused, for good. Returns how many went. */
	public synchronized int deleteUnused() {
		int deleted = 0;
		for (Path dir : List.of(unusedDir, unusedRawDir)) {
			for (Path file : photosIn(dir)) {
				try {
					deleted += Files.deleteIfExists(file) ? 1 : 0;
				} catch (IOException e) {
					// Left for the next time.
				}
			}
		}
		return deleted;
	}

	private static long sizeOf(Path file) {
		try {
			return Files.isRegularFile(file) ? Files.size(file) : 0;
		} catch (IOException e) {
			return 0;
		}
	}

	public synchronized void saveRaw(UUID id, int[] argb) {
		write(rawPath(id), PhotoImages.encodePng(argb));
	}

	/**
	 * Develops one frame. Not synchronized: it runs on the developer thread and takes tens of milliseconds,
	 * and serving must not wait on it. File writes are atomic moves, so readers never see a partial file.
	 */
	public DevelopResult develop(UUID id, FilmLook look) {
		return develop(id, look, false);
	}

	/**
	 * As {@link #develop(UUID, FilmLook)}; when {@code aged}, the picture is then aged ({@link Ageing}) with the
	 * same seed, as a watched picture is, and its torn corner is kept see-through in the PNG.
	 */
	public DevelopResult develop(UUID id, FilmLook look, boolean aged) {
		Path raw = rawPath(id);
		if (!Files.exists(developedPath(id)) && !Files.exists(raw)) {
			putBack(id);
		}
		if (Files.exists(developedPath(id))) {
			return DevelopResult.ALREADY_DEVELOPED;
		}
		if (!Files.exists(raw)) {
			return DevelopResult.MISSING;
		}
		int[] pixels;
		try {
			pixels = PhotoImages.decodePng(Files.readAllBytes(raw));
		} catch (IOException | IllegalArgumentException e) {
			return DevelopResult.CORRUPT;
		}
		long seed = id.getMostSignificantBits() ^ id.getLeastSignificantBits();
		int[] developed = FilmProcessor.develop(pixels, PhotoImages.SIZE, look, seed);
		if (aged) {
			developed = Ageing.age(developed, PhotoImages.SIZE, seed);
		}
		write(developedPath(id), PhotoImages.encodePng(developed));
		remove(raw); // the developed file exists, so a leftover raw file would be harmless
		return DevelopResult.DEVELOPED;
	}

	/** Removes a photo's files, raw and developed, if they exist. */
	public synchronized void delete(UUID id) {
		remove(rawPath(id));
		remove(developedPath(id));
	}

	public synchronized boolean hasRaw(UUID id) {
		return Files.exists(rawPath(id));
	}

	public synchronized boolean isDeveloped(UUID id) {
		return Files.exists(developedPath(id));
	}

	public synchronized Optional<byte[]> developedPng(UUID id) {
		Path path = developedPath(id);
		if (!Files.exists(path)) {
			putBack(id);
		}
		if (!Files.exists(path)) {
			return Optional.empty();
		}
		try {
			return Optional.of(Files.readAllBytes(path));
		} catch (IOException e) {
			return Optional.empty();
		}
	}

	private Path rawPath(UUID id) {
		return rawDir.resolve(id + ".png");
	}

	private Path developedPath(UUID id) {
		return root.resolve(id + ".png");
	}

	/** Deletes a file if it is there, counting the space it frees. A file that can't be deleted is left, harmless. */
	private void remove(Path file) {
		long size = sizeOf(file);
		try {
			if (Files.deleteIfExists(file)) {
				used.addAndGet(-size);
			}
		} catch (IOException e) {
			// Nothing refers to it any more: a leftover file is harmless.
		}
	}

	private void write(Path target, byte[] data) {
		long replaced = sizeOf(target);
		try {
			Files.createDirectories(target.getParent());
			Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
			Files.write(tmp, data);
			try {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
			}
			used.addAndGet(data.length - replaced);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
