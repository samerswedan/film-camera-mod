package filmcamera.photo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;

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

	public PhotoStore(Path root) {
		this.root = root;
		this.rawDir = root.resolve("raw");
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
		if (Files.exists(developedPath(id))) {
			return DevelopResult.ALREADY_DEVELOPED;
		}
		Path raw = rawPath(id);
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
		try {
			Files.deleteIfExists(raw);
		} catch (IOException e) {
			// The developed file exists, so a leftover raw file is harmless.
		}
		return DevelopResult.DEVELOPED;
	}

	/** Removes a photo's files, raw and developed, if they exist. */
	public synchronized void delete(UUID id) {
		try {
			Files.deleteIfExists(rawPath(id));
			Files.deleteIfExists(developedPath(id));
		} catch (IOException e) {
			// A leftover file is harmless: nothing refers to it any more.
		}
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

	private static void write(Path target, byte[] data) {
		try {
			Files.createDirectories(target.getParent());
			Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
			Files.write(tmp, data);
			try {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
