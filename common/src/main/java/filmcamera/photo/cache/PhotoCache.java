package filmcamera.photo.cache;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;

import filmcamera.net.ChunkAssembler;

/**
 * Client-side record of which photos have been asked for and which have arrived. Each photo is
 * requested once; a request that gets no answer for {@link #RETRY_MILLIS} may be asked again.
 * Pure Java: no Minecraft imports.
 */
public final class PhotoCache {
	public enum State { NONE, REQUESTED, READY, MISSING }

	public static final long RETRY_MILLIS = 30_000;

	private static final class Entry {
		State state = State.REQUESTED;
		long requestedAt;
		ChunkAssembler assembler;
		byte[] png;
	}

	private final LongSupplier clock;
	private final Map<UUID, Entry> entries = new HashMap<>();

	public PhotoCache() {
		this(System::currentTimeMillis);
	}

	public PhotoCache(LongSupplier clock) {
		this.clock = clock;
	}

	public synchronized State state(UUID id) {
		Entry e = entries.get(id);
		return e == null ? State.NONE : e.state;
	}

	/** True the first time a photo is wanted (and again if that request stalled); marks it requested. */
	public synchronized boolean shouldRequest(UUID id) {
		long now = clock.getAsLong();
		Entry e = entries.get(id);
		if (e != null && !(e.state == State.REQUESTED && now - e.requestedAt >= RETRY_MILLIS)) {
			return false;
		}
		Entry fresh = new Entry();
		fresh.requestedAt = now;
		entries.put(id, fresh);
		return true;
	}

	public synchronized void onChunk(UUID id, int index, int total, int totalBytes, byte[] data) {
		Entry e = entries.get(id);
		if (e == null || e.state != State.REQUESTED) {
			return;
		}
		try {
			if (e.assembler == null) {
				e.assembler = new ChunkAssembler(total, totalBytes, clock.getAsLong());
			}
			if (e.assembler.accept(index, data)) {
				e.png = e.assembler.result();
				e.assembler = null;
				e.state = State.READY;
			}
		} catch (IllegalArgumentException ex) {
			e.assembler = null;
			e.state = State.MISSING;
		}
	}

	public synchronized Optional<byte[]> png(UUID id) {
		Entry e = entries.get(id);
		return e == null || e.png == null ? Optional.empty() : Optional.of(e.png.clone());
	}

	public synchronized void onMissing(UUID id) {
		Entry e = entries.get(id);
		if (e != null && e.state == State.REQUESTED) {
			e.assembler = null;
			e.state = State.MISSING;
		}
	}

	public synchronized void clear() {
		entries.clear();
	}
}
