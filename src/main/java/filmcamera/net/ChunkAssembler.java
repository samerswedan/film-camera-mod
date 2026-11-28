package filmcamera.net;

/**
 * Reassembles one chunked transfer. Rejects anything that doesn't match the announced size,
 * so a broken or hostile sender can't make it allocate more than {@link Chunks#MAX_PHOTO_BYTES}.
 * Pure Java: no Minecraft imports.
 */
public final class ChunkAssembler {
	public static final long TIMEOUT_MILLIS = 15_000;

	private final int totalChunks;
	private final int totalBytes;
	private final long startedAtMillis;
	private final byte[] buffer;
	private final boolean[] received;
	private int receivedCount;

	/** Whether a transfer of this shape would be accepted. Allocates nothing. */
	public static boolean isValidShape(int totalChunks, int totalBytes) {
		return totalBytes > 0 && totalBytes <= Chunks.MAX_PHOTO_BYTES && totalChunks == Chunks.chunkCount(totalBytes);
	}

	public ChunkAssembler(int totalChunks, int totalBytes, long startedAtMillis) {
		if (totalBytes <= 0 || totalBytes > Chunks.MAX_PHOTO_BYTES) {
			throw new IllegalArgumentException("Bad size: " + totalBytes);
		}
		if (totalChunks != Chunks.chunkCount(totalBytes)) {
			throw new IllegalArgumentException("Chunk count " + totalChunks + " doesn't match size " + totalBytes);
		}
		this.totalChunks = totalChunks;
		this.totalBytes = totalBytes;
		this.startedAtMillis = startedAtMillis;
		this.buffer = new byte[totalBytes];
		this.received = new boolean[totalChunks];
	}

	/** @return true once every chunk has arrived */
	public boolean accept(int index, byte[] part) {
		if (index < 0 || index >= totalChunks) {
			throw new IllegalArgumentException("Chunk index out of range: " + index);
		}
		if (received[index]) {
			throw new IllegalArgumentException("Duplicate chunk: " + index);
		}
		int offset = index * Chunks.CHUNK_SIZE;
		int expected = Math.min(Chunks.CHUNK_SIZE, totalBytes - offset);
		if (part.length != expected) {
			throw new IllegalArgumentException("Chunk " + index + " has " + part.length + " bytes, expected " + expected);
		}
		System.arraycopy(part, 0, buffer, offset, part.length);
		received[index] = true;
		receivedCount++;
		return isComplete();
	}

	public boolean isComplete() {
		return receivedCount == totalChunks;
	}

	public byte[] result() {
		if (!isComplete()) {
			throw new IllegalStateException("Transfer incomplete");
		}
		return buffer;
	}

	public boolean isExpired(long nowMillis) {
		return nowMillis - startedAtMillis > TIMEOUT_MILLIS;
	}
}
