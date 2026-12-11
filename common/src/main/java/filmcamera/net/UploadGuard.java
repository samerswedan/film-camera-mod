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

	/** Whether an upload may start now, and if not, why. */
	public enum Result {
		OK, TOO_SOON, TOO_MANY
	}

	public boolean tryBegin(UUID player, long nowMillis) {
		return check(player, nowMillis) == Result.OK;
	}

	/** Starts an upload if one is allowed now ({@link Result#OK}), counting it; otherwise says why not. */
	public synchronized Result check(UUID player, long nowMillis) {
		Deque<Long> times = history.computeIfAbsent(player, p -> new ArrayDeque<>());
		while (!times.isEmpty() && nowMillis - times.peekFirst() >= MINUTE) {
			times.pollFirst();
		}
		if (!times.isEmpty() && nowMillis - times.peekLast() < cooldownMillis) {
			return Result.TOO_SOON;
		}
		if (times.size() >= maxPerMinute) {
			return Result.TOO_MANY;
		}
		times.addLast(nowMillis);
		return Result.OK;
	}

	public synchronized void forget(UUID player) {
		history.remove(player);
	}
}
