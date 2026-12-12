package filmcamera.photo.cleanup;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import net.minecraft.world.level.chunk.storage.RegionFileVersion;

import filmcamera.FilmCamera;

/**
 * Reads every file of a saved world into an {@link IdFinder}: chunks and entities in region files, players, maps and other
 * data. The world may be running: what is being written as it is read is read again. A save that can't be read stops the
 * scan with an exception, since whatever is in it might have been using photos.
 */
public final class WorldScan {
	private static final int SECTOR = 4096;
	private static final int CHUNKS = 1024;
	/** Set on a chunk's compression byte when the chunk is in a file of its own. */
	private static final int OWN_FILE = 0x80;
	private static final int TRIES = 5;
	private static final long RETRY_MILLIS = 50;
	/** Files up to this size are read in one go and closed at once: on Windows the game can't replace a file while it is open. */
	private static final long READ_AT_ONCE = 64L * 1024 * 1024;

	/** Stopped before the end, because the server is closing. */
	public static final class Cancelled extends IOException {
		Cancelled() {
			super("cancelled");
		}
	}

	private final IdFinder finder;
	private final BooleanSupplier cancelled;

	private WorldScan(IdFinder finder, BooleanSupplier cancelled) {
		this.finder = finder;
		this.cancelled = cancelled;
	}

	/**
	 * @param skip a folder to leave out: the photos themselves
	 * @param progress told each new whole percent of the world's size that has been read
	 */
	public static void run(Path world, Path skip, IdFinder finder, IntConsumer progress, BooleanSupplier cancelled) throws IOException {
		Path skipped = skip.toAbsolutePath().normalize();
		List<Path> files;
		try (Stream<Path> walk = Files.walk(world, FileVisitOption.FOLLOW_LINKS)) {
			files = walk.filter(file -> !file.toAbsolutePath().normalize().startsWith(skipped))
				.filter(Files::isRegularFile)
				.filter(file -> !file.getFileName().toString().equals("session.lock"))
				.toList();
		} catch (UncheckedIOException e) {
			throw e.getCause();
		}
		long total = files.stream().mapToLong(WorldScan::size).sum();
		long done = 0;
		int percent = 0;
		WorldScan scan = new WorldScan(finder, cancelled);
		for (Path file : files) {
			long size = size(file);
			scan.readFile(file);
			done += size;
			int now = total == 0 ? 100 : (int) Math.min(100, done * 100 / total);
			if (now > percent) {
				percent = now;
				progress.accept(now);
			}
		}
	}

	private static long size(Path file) {
		try {
			return Files.size(file);
		} catch (IOException e) {
			return 0;
		}
	}

	private void readFile(Path file) throws IOException {
		String name = file.getFileName().toString();
		if (name.endsWith(".mcc")) {
			return; // a chunk too big for its region file: read with that
		}
		boolean region = name.endsWith(".mca");
		for (int tries = 1; ; tries++) {
			checkCancelled();
			try {
				if (region) {
					readRegion(file);
				} else {
					readPlain(file);
				}
				return;
			} catch (Cancelled e) {
				throw e;
			} catch (NoSuchFileException e) {
				if (!Files.exists(file)) {
					return; // removed since the files were listed
				}
				throw e; // a region file's chunk is missing its own file
			} catch (IOException e) {
				// A region file's chunks have been tried again one by one.
				if (!region && tries < TRIES) {
					pause();
					continue;
				}
				if (region || name.endsWith(".dat")) {
					throw new IOException("couldn't read " + file.getFileName() + " (" + e.getMessage() + ")", e);
				}
				// Not one of the game's saves (another mod's database, held open, say).
				FilmCamera.LOGGER.warn("The photo cleanup skips {}, which can't be read: {}", file, e.toString());
				return;
			}
		}
	}

	private void checkCancelled() throws Cancelled {
		if (cancelled.getAsBoolean()) {
			throw new Cancelled();
		}
	}

	private static void pause() throws Cancelled {
		try {
			Thread.sleep(RETRY_MILLIS);
		} catch (InterruptedException e) {
			throw new Cancelled();
		}
	}

	/** A player, a map, other data: the whole file, compressed or not. */
	private void readPlain(Path file) throws IOException {
		try (InputStream in = open(file)) {
			in.mark(2);
			boolean gzip = in.read() == 0x1F && in.read() == 0x8B;
			in.reset();
			finder.read(gzip ? new GZIPInputStream(in) : in);
		}
	}

	private static InputStream open(Path file) throws IOException {
		return Files.size(file) <= READ_AT_ONCE ? new ByteArrayInputStream(Files.readAllBytes(file))
			: new BufferedInputStream(Files.newInputStream(file));
	}

	private void readRegion(Path file) throws IOException {
		try (FileChannel region = FileChannel.open(file, StandardOpenOption.READ)) {
			if (region.size() < 2 * SECTOR) {
				return; // nothing in it yet
			}
			for (int chunk = 0; chunk < CHUNKS; chunk++) {
				checkCancelled();
				for (int tries = 1; !readChunk(file, region, chunk, tries == TRIES); tries++) {
					pause();
				}
			}
		}
	}

	/** Reads one chunk of a region file. False if it seems to have been written meanwhile and should be read again. */
	private boolean readChunk(Path file, FileChannel region, int chunk, boolean lastTry) throws IOException {
		int place = read(region, chunk * 4L, 4).getInt();
		long start = (place >>> 8) * (long) SECTOR;
		int length = (place & 0xFF) * SECTOR;
		if (start < 2 * SECTOR || length == 0 || start >= region.size()) {
			return true; // no chunk there, or none the game would load either
		}
		try {
			ByteBuffer data = read(region, start, (int) Math.min(length, region.size() - start));
			if (data.remaining() < 5) {
				throw new EOFException("chunk " + chunk + " is cut short");
			}
			int size = data.getInt() - 1;
			int type = data.get() & 0xFF;
			RegionFileVersion compression = RegionFileVersion.fromId(type & ~OWN_FILE);
			if (compression == null || size < 0 || size > data.remaining()) {
				throw new IOException("chunk " + chunk + " is damaged");
			}
			InputStream in = (type & OWN_FILE) == 0 ? new ByteArrayInputStream(data.array(), data.position(), size)
				: open(ownFile(file, chunk));
			try (in; InputStream chunkData = compression.wrap(in)) {
				finder.read(chunkData);
			}
		} catch (IOException e) {
			if (lastTry) {
				throw e;
			}
			return false;
		}
		// If the chunk has been written somewhere else since, what was read there may have been another chunk's.
		if (read(region, chunk * 4L, 4).getInt() == place) {
			return true;
		}
		if (lastTry) {
			throw new IOException("chunk " + chunk + " keeps changing");
		}
		return false;
	}

	/** Where a chunk too big for {@code r.x.z.mca} is kept: {@code c.x.z.mcc} beside it. */
	private static Path ownFile(Path file, int chunk) throws IOException {
		String[] name = file.getFileName().toString().split("\\.");
		try {
			int x = Integer.parseInt(name[1]) * 32 + (chunk & 31);
			int z = Integer.parseInt(name[2]) * 32 + (chunk >> 5);
			return file.resolveSibling("c." + x + "." + z + ".mcc");
		} catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
			throw new IOException("no file for chunk " + chunk, e);
		}
	}

	private static ByteBuffer read(FileChannel file, long at, int length) throws IOException {
		ByteBuffer buffer = ByteBuffer.allocate(length);
		while (buffer.hasRemaining()) {
			if (file.read(buffer, at + buffer.position()) < 0) {
				throw new EOFException("cut short");
			}
		}
		return buffer.flip();
	}
}
