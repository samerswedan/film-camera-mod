package filmcamera.photo.cache;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

import filmcamera.net.ChunkAssembler;

/**
 * Client-side record of which photos have been asked for and which have arrived. Each photo is
 * requested once; a request that gets no answer for {@link #RETRY_MILLIS} may be asked again.
 * Pure Java: no Minecraft imports.
 */
public final class PhotoCache {
	public enum State { NONE, REQUESTED, READY, MISSING }

	public static final long RETRY_MILLIS = 30_000;
	/** Photos asked for and not yet answered at once. The server takes no more, so the rest are asked for as these arrive. */
	public static final int MAX_WAITING = 64;

	private static final class Entry {
		State state = State.REQUESTED;
		long requestedAt;
		ChunkAssembler assembler;
		byte[] png;
		long pngUsedAt;
	}

	private final LongSupplier clock;
	private final Map<UUID, Entry> entries = new HashMap<>();
	/** When each photo still unanswered was asked for, oldest first. Ones past {@link #RETRY_MILLIS} no longer count. */
	private final LinkedHashMap<UUID, Long> waiting = new LinkedHashMap<>();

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

	/**
	 * True the first time a photo is wanted (and again if that request stalled); marks it requested. False while
	 * {@link #MAX_WAITING} others are unanswered: it stays unrequested, to be asked for the next time it is wanted.
	 */
	public synchronized boolean shouldRequest(UUID id) {
		long now = clock.getAsLong();
		Entry e = entries.get(id);
		if (e != null && !(e.state == State.REQUESTED && now - e.requestedAt >= RETRY_MILLIS)) {
			return false;
		}
		waiting.values().removeIf(since -> now - since >= RETRY_MILLIS);
		if (waiting.size() >= MAX_WAITING) {
			return false;
		}
		waiting.put(id, now);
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
				e.pngUsedAt = clock.getAsLong();
				waiting.remove(id);
			}
		} catch (IllegalArgumentException ex) {
			e.assembler = null;
			e.state = State.MISSING;
			waiting.remove(id);
		}
	}

	public synchronized Optional<byte[]> png(UUID id) {
		Entry e = entries.get(id);
		if (e == null || e.png == null) {
			return Optional.empty();
		}
		e.pngUsedAt = clock.getAsLong();
		return Optional.of(e.png.clone());
	}

	/**
	 * Forgets downloaded photos, those longest unused first, until the rest take at most {@code maxBytes}. Ones
	 * {@code inUse} are kept whatever the total. A forgotten photo is asked for again when it is next wanted.
	 */
	public synchronized void trim(long maxBytes, Predicate<UUID> inUse) {
		long total = 0;
		for (Entry e : entries.values()) {
			total += e.png == null ? 0 : e.png.length;
		}
		if (total <= maxBytes) {
			return;
		}
		List<Map.Entry<UUID, Entry>> spare = new ArrayList<>(entries.entrySet());
		spare.removeIf(e -> e.getValue().png == null || inUse.test(e.getKey()));
		spare.sort(Comparator.comparingLong(e -> e.getValue().pngUsedAt));
		for (Map.Entry<UUID, Entry> e : spare) {
			if (total <= maxBytes) {
				return;
			}
			total -= e.getValue().png.length;
			entries.remove(e.getKey());
		}
	}

	public synchronized void onMissing(UUID id) {
		Entry e = entries.get(id);
		if (e != null && e.state == State.REQUESTED) {
			e.assembler = null;
			e.state = State.MISSING;
			waiting.remove(id);
		}
	}

	public synchronized void clear() {
		entries.clear();
		waiting.clear();
	}
}
