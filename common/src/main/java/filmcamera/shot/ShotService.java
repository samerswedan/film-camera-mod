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

	/** Starts an upload. Returns false if the roll is full, the player is rate-limited, or the sizes are invalid. */
	public synchronized boolean begin(UUID player, UUID shotId, int totalChunks, int totalBytes, long now, int shotsLeft) {
		// Check everything cheap first: the buffer is only allocated for an upload that is going ahead.
		if (shotsLeft <= 0 || !ChunkAssembler.isValidShape(totalChunks, totalBytes) || !guard.tryBegin(player, now)) {
			return false;
		}
		pending.put(player, new Pending(shotId, new ChunkAssembler(totalChunks, totalBytes, now)));
		return true;
	}

	/** Adds one chunk. Returns the decoded 256x256 pixels once the upload is complete and valid. */
	public synchronized Optional<int[]> chunk(UUID player, UUID shotId, int index, byte[] data) {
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
		try {
			return Optional.of(PhotoImages.decodePng(p.assembler().result()));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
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
