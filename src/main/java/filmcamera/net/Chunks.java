package filmcamera.net;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Splits photo data into packet-sized pieces. Pure Java: no Minecraft imports. */
public final class Chunks {
	/** Kept under the 32 KiB limit on client-to-server custom payloads. */
	public static final int CHUNK_SIZE = 30_000;
	/** A 256x256 PNG is ~50-150 KB, so anything far larger is refused. */
	public static final int MAX_PHOTO_BYTES = 512 * 1024;

	private Chunks() {
	}

	public static List<byte[]> split(byte[] data, int chunkSize) {
		if (chunkSize <= 0) {
			throw new IllegalArgumentException("chunkSize must be positive");
		}
		List<byte[]> parts = new ArrayList<>();
		for (int off = 0; off < data.length; off += chunkSize) {
			parts.add(Arrays.copyOfRange(data, off, Math.min(data.length, off + chunkSize)));
		}
		return parts;
	}

	public static int chunkCount(int totalBytes) {
		return (totalBytes + CHUNK_SIZE - 1) / CHUNK_SIZE;
	}
}
