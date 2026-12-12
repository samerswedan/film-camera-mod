package filmcamera.shot;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import filmcamera.net.ChunkAssembler;
import filmcamera.net.UploadGuard;
import filmcamera.photo.PhotoImages;

/**
 * Tracks in-flight shot uploads, one per player. Never throws on bad input: a broken or hostile
 * upload is simply dropped. Pure Java: no Minecraft imports.
 */
public final class ShotService {
	private record Pending(UUID shotId, ChunkAssembler assembler) {
	}

	private final UploadGuard guard;
	private final Map<UUID, Pending> pending = new HashMap<>();

	public ShotService(UploadGuard guard) {
		this.guard = guard;
	}

	/** Whether an upload went ahead, and if not, why. */
	public enum Begin {
		STARTED, NO_FILM, INVALID, TOO_SOON, TOO_MANY;

		/** Whether the player should hear about it: the camera wasn't ready. A broken or hostile upload just fails. */
		public boolean tellsThePlayer() {
			return this == TOO_SOON || this == TOO_MANY;
		}
	}

	/** Starts an upload. Returns false if the roll is full, the player is rate-limited, or the sizes are invalid. */
	public boolean begin(UUID player, UUID shotId, int totalChunks, int totalBytes, long now, int shotsLeft) {
		return start(player, shotId, totalChunks, totalBytes, now, shotsLeft) == Begin.STARTED;
	}

	/** As {@link #begin}, saying why an upload was refused. */
	public synchronized Begin start(UUID player, UUID shotId, int totalChunks, int totalBytes, long now, int shotsLeft) {
		// Check everything cheap first: the buffer is only allocated for an upload that is going ahead.
		if (shotsLeft <= 0) {
			return Begin.NO_FILM;
		}
		if (!ChunkAssembler.isValidShape(totalChunks, totalBytes)) {
			return Begin.INVALID;
		}
		switch (guard.check(player, now)) {
			case TOO_SOON -> {
				return Begin.TOO_SOON;
			}
			case TOO_MANY -> {
				return Begin.TOO_MANY;
			}
			case OK -> {
			}
		}
		pending.put(player, new Pending(shotId, new ChunkAssembler(totalChunks, totalBytes, now)));
		return Begin.STARTED;
	}

	/**
	 * Adds one chunk. Returns the uploaded PNG once it is complete, if its header is a photo's. It isn't decoded here:
	 * that takes a good part of a tick, so it is done in the background (see PhotoDeveloper.save).
	 */
	public synchronized Optional<byte[]> chunk(UUID player, UUID shotId, int index, byte[] data) {
		Pending p = pending.get(player);
		if (p == null || !p.shotId().equals(shotId)) {
			return Optional.empty();
		}
		boolean complete;
		try {
			complete = p.assembler().accept(index, data);
		} catch (IllegalArgumentException e) {
			pending.remove(player);
			return Optional.empty();
		}
		if (!complete) {
			return Optional.empty();
		}
		pending.remove(player);
		return Optional.of(p.assembler().result()).filter(PhotoImages::looksLikePhoto);
	}

	/** Drops uploads that stalled. */
	public synchronized void tick(long now) {
		for (Iterator<Pending> it = pending.values().iterator(); it.hasNext(); ) {
			if (it.next().assembler().isExpired(now)) {
				it.remove();
			}
		}
	}

	public synchronized void disconnect(UUID player) {
		pending.remove(player);
	}

	public synchronized boolean hasPending(UUID player) {
		return pending.containsKey(player);
	}
}
