package filmcamera.photo.cleanup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

class WorldScanTest {
	@TempDir
	Path world;

	private final UUID id = UUID.randomUUID();

	/** An id as NBT keeps it, with something either side. */
	private static byte[] nbt(UUID id) {
		return ByteBuffer.allocate(23).put(new byte[] {11, 0, 4}).putLong(id.getMostSignificantBits())
			.putLong(id.getLeastSignificantBits()).putInt(7).array();
	}

	private static boolean finds(UUID id, byte[] data) throws IOException {
		IdFinder finder = new IdFinder(List.of(id));
		finder.read(new ByteArrayInputStream(data));
		return finder.found().contains(id);
	}

	private Set<UUID> scan(UUID... ids) throws IOException {
		IdFinder finder = new IdFinder(List.of(ids));
		WorldScan.run(world, world.resolve("photos"), finder, percent -> { }, () -> false);
		return finder.found();
	}

	private void region(ChunkPos pos, RegionFileVersion compression, byte[] chunk) throws IOException {
		var info = new RegionStorageInfo("test", null, "chunk");
		try (RegionFile region = new RegionFile(info, world.resolve("r.0.-1.mca"), world, compression, false);
			DataOutputStream out = region.getChunkDataOutputStream(pos)) {
			out.write(chunk);
		}
	}

	@Test
	void findsIdsAsBytesAndAsText() throws IOException {
		assertTrue(finds(id, nbt(id)));
		assertTrue(finds(id, ("{\"photo\":\"" + id + "\"}").getBytes()));
		assertTrue(finds(id, id.toString().replace("-", "").toUpperCase().getBytes()));
		assertFalse(finds(id, nbt(UUID.randomUUID())));
		assertFalse(finds(id, UUID.randomUUID().toString().getBytes()));
	}

	@Test
	void findsAnIdAcrossTheEdgeOfABuffer() throws IOException {
		byte[] data = new byte[64 * 1024 + 100];
		System.arraycopy(nbt(id), 0, data, 64 * 1024 - 7, 23);
		assertTrue(finds(id, data));
	}

	@Test
	void looksInPlainAndCompressedFilesButNotTheSkippedFolder() throws IOException {
		UUID zipped = UUID.randomUUID();
		UUID skipped = UUID.randomUUID();
		Files.write(world.resolve("plain.json"), id.toString().getBytes());
		Files.createDirectories(world.resolve("players/data"));
		try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(world.resolve("players/data/someone.dat")))) {
			out.write(nbt(zipped));
		}
		Files.createDirectories(world.resolve("photos"));
		Files.write(world.resolve("photos").resolve("x"), nbt(skipped));
		assertEquals(Set.of(id, zipped), scan(id, zipped, skipped));
	}

	@Test
	void looksInChunksHoweverTheyAreCompressed() throws IOException {
		List<UUID> ids = new ArrayList<>();
		int x = 0;
		for (RegionFileVersion compression : List.of(RegionFileVersion.VERSION_GZIP, RegionFileVersion.VERSION_DEFLATE,
			RegionFileVersion.VERSION_LZ4, RegionFileVersion.VERSION_NONE)) {
			ids.add(UUID.randomUUID());
			region(new ChunkPos(x++, -3), compression, nbt(ids.getLast()));
		}
		assertEquals(Set.copyOf(ids), scan(ids.toArray(UUID[]::new)));
	}

	/** A chunk over a megabyte is kept in a file of its own. */
	@Test
	void looksInChunksTooBigForTheirRegion() throws IOException {
		byte[] big = new byte[2_000_000];
		new Random(1).nextBytes(big);
		System.arraycopy(nbt(id), 0, big, 1_500_000, 23);
		region(new ChunkPos(5, -2), RegionFileVersion.VERSION_DEFLATE, big);
		assertTrue(Files.exists(world.resolve("c.5.-2.mcc")));
		assertEquals(Set.of(id), scan(id));
	}

	@Test
	void aChunkThatCantBeReadStopsTheScan() throws IOException {
		region(new ChunkPos(0, -1), RegionFileVersion.VERSION_DEFLATE, nbt(id));
		try (var file = Files.newByteChannel(world.resolve("r.0.-1.mca"), StandardOpenOption.WRITE)) {
			file.position(2 * 4096 + 5);
			file.write(ByteBuffer.wrap(new byte[] {9, 9, 9, 9}));
		}
		assertThrows(IOException.class, () -> scan(id));
	}

	@Test
	void aPlayerThatCantBeReadStopsTheScanButOtherFilesDont() throws IOException {
		byte[] notReallyGzip = {0x1F, (byte) 0x8B, 1, 2, 3};
		Files.write(world.resolve("other.db"), notReallyGzip);
		assertEquals(Set.of(), scan(id));
		Files.write(world.resolve("player.dat"), notReallyGzip);
		assertThrows(IOException.class, () -> scan(id));
	}

	@Test
	void stopsWhenCancelled() throws IOException {
		Files.write(world.resolve("plain.json"), id.toString().getBytes());
		assertThrows(WorldScan.Cancelled.class,
			() -> WorldScan.run(world, world.resolve("photos"), new IdFinder(List.of(id)), percent -> { }, () -> true));
	}
}
