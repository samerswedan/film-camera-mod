package filmcamera.tripod;

/**
 * The tripod's self-timer: {@link #DURATION_TICKS} ticks, the length of the recorded clockwork whirr from the lever press
 * to where the shutter is released, so the shot comes as the whirr ends. The whirr plays once when the timer starts.
 * Pure Java: no Minecraft imports.
 */
public final class SelfTimer {
	/** 10.7 s: the owner's camera's mechanical self-timer, press to release (sounds/camera/timer1-3.ogg). */
	public static final int DURATION_TICKS = 214;

	public enum Event {
		NONE, FIRE
	}

	private SelfTimer() {
	}

	/** What happens on the tick that leaves {@code ticksLeft} ticks: the shot at 0, nothing before. */
	public static Event at(int ticksLeft) {
		return ticksLeft <= 0 ? Event.FIRE : Event.NONE;
	}
}
