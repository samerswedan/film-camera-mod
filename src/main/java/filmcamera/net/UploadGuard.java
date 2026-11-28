package filmcamera.net;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player cooldown and per-minute cap on photo uploads. Pure Java: no Minecraft imports. */
public final class UploadGuard {
	private static final long MINUTE = 60_000;

	private final long cooldownMillis;
	private final int maxPerMinute;
	private final Map<UUID, Deque<Long>> history = new HashMap<>();

	public UploadGuard(long cooldownMillis, int maxPerMinute) {
		this.cooldownMillis = cooldownMillis;
		this.maxPerMinute = maxPerMinute;
	}

	public synchronized boolean tryBegin(UUID player, long nowMillis) {
		Deque<Long> times = history.computeIfAbsent(player, p -> new ArrayDeque<>());
		while (!times.isEmpty() && nowMillis - times.peekFirst() >= MINUTE) {
			times.pollFirst();
		}
		if (!times.isEmpty() && nowMillis - times.peekLast() < cooldownMillis) {
			return false;
		}
		if (times.size() >= maxPerMinute) {
			return false;
		}
		times.addLast(nowMillis);
		return true;
	}

	public synchronized void forget(UUID player) {
		history.remove(player);
	}
}
