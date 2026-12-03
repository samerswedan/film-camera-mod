package filmcamera.net;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player outgoing queue that hands out at most {@code chunksPerTick} items per drain, so a wall
 * of photos is sent gradually instead of all at once. Duplicate items are ignored.
 * Pure Java: no Minecraft imports.
 */
public final class SendQueue<T> {
	private final int chunksPerTick;
	private final Map<UUID, LinkedHashSet<T>> queues = new HashMap<>();

	public SendQueue(int chunksPerTick) {
		this.chunksPerTick = chunksPerTick;
	}

	public synchronized void enqueue(UUID player, T item) {
		queues.computeIfAbsent(player, p -> new LinkedHashSet<>()).add(item);
	}

	public synchronized List<T> drain(UUID player) {
		LinkedHashSet<T> queue = queues.get(player);
		List<T> out = new ArrayList<>();
		if (queue == null) {
			return out;
		}
		Iterator<T> it = queue.iterator();
		while (it.hasNext() && out.size() < chunksPerTick) {
			out.add(it.next());
			it.remove();
		}
		if (queue.isEmpty()) {
			queues.remove(player);
		}
		return out;
	}

	public synchronized void clear(UUID player) {
		queues.remove(player);
	}

	public synchronized List<UUID> playersWithWork() {
		return new ArrayList<>(queues.keySet());
	}
}
