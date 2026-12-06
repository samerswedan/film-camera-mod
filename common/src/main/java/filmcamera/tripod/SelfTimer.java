package filmcamera.tripod;

/**
 * The tripod's self-timer: {@link #DURATION_TICKS} ticks, a click each second and faster clicks over the last two
 * seconds, then the shot. Pure Java: no Minecraft imports.
 */
public final class SelfTimer {
	public static final int DURATION_TICKS = 200;
	private static final int FAST_FROM = 40;
	private static final int SLOW_EVERY = 20;
	private static final int FAST_EVERY = 5;

	public enum Event {
		NONE, CLICK, FIRE
	}

	private SelfTimer() {
	}

	/**
	 * What happens on the tick that leaves {@code ticksLeft} ticks: the shot at 0, a click on each whole second, and
	 * every quarter-second in the last two.
	 */
	public static Event at(int ticksLeft) {
		if (ticksLeft <= 0) {
			return Event.FIRE;
		}
		int every = ticksLeft <= FAST_FROM ? FAST_EVERY : SLOW_EVERY;
		return ticksLeft % every == 0 ? Event.CLICK : Event.NONE;
	}

	/** The pitch of a click: rising over the last two seconds. */
	public static float clickPitch(int ticksLeft) {
		return ticksLeft <= FAST_FROM ? 1.5F + 0.5F * (FAST_FROM - ticksLeft) / FAST_FROM : 1.2F;
	}
}
