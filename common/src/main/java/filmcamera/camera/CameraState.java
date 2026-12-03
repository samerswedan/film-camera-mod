package filmcamera.camera;

/**
 * The local player's camera: raised to the eye or not, zoom level, shot cooldown, and the timing of the
 * raise, shutter-blink and film-advance animations. Times are wall-clock milliseconds so animations stay
 * smooth at any frame rate. Pure Java: no Minecraft imports.
 */
public final class CameraState {
	public static final double MIN_ZOOM = 1.0;
	public static final double MAX_ZOOM = 4.0;
	public static final double ZOOM_STEP = 0.25;
	/** A little longer than the server's default 1 s, so network jitter never makes the server refuse a shot. */
	public static final long COOLDOWN_MILLIS = 1_100;
	/** Time to bring the camera from the hand to the eye (and back). */
	public static final long RAISE_MILLIS = 250;
	/** The shutter blink: fully black for the first third, then fading. */
	public static final long BLINK_MILLIS = 120;
	/** The film advance starts this long after the shot and lasts {@link #ADVANCE_MILLIS}. */
	public static final long ADVANCE_DELAY_MILLIS = 350;
	public static final long ADVANCE_MILLIS = 450;
	/** How far the view tips while the film is wound on. */
	private static final double ADVANCE_DEGREES = 1.2;

	public boolean raised;
	public double zoom = MIN_ZOOM;
	private long lastShotMillis = Long.MIN_VALUE / 2;

	private long raiseChangedAt = Long.MIN_VALUE / 2;
	private double progressAtChange;
	private long shotAt = Long.MIN_VALUE / 2;
	private boolean advancePending;

	public void raise(long nowMillis) {
		progressAtChange = raiseProgress(nowMillis);
		raiseChangedAt = nowMillis;
		raised = true;
	}

	public void lower(long nowMillis) {
		progressAtChange = raiseProgress(nowMillis);
		raiseChangedAt = nowMillis;
		raised = false;
		zoom = MIN_ZOOM;
	}

	/** 0 = in the hand, 1 = at the eye. Continues smoothly if reversed halfway. */
	public double raiseProgress(long nowMillis) {
		double step = (double) (nowMillis - raiseChangedAt) / RAISE_MILLIS;
		double linear = raised ? progressAtChange + step : progressAtChange - step;
		return Math.clamp(linear, 0.0, 1.0);
	}

	public boolean isFullyRaised(long nowMillis) {
		return raised && raiseProgress(nowMillis) >= 1.0;
	}

	/** One scroll notch zooms by {@link #ZOOM_STEP}; positive zooms in. */
	public void scroll(double delta) {
		zoom = Math.clamp(zoom + Math.signum(delta) * ZOOM_STEP, MIN_ZOOM, MAX_ZOOM);
	}

	public double fovMultiplier() {
		return 1.0 / zoom;
	}

	/** Returns true and starts the cooldown if a shot is allowed now. */
	public boolean tryShoot(long nowMillis) {
		if (nowMillis - lastShotMillis < COOLDOWN_MILLIS) {
			return false;
		}
		lastShotMillis = nowMillis;
		return true;
	}

	/** The frame was captured: start the shutter blink and schedule the film advance. */
	public void shotTaken(long nowMillis) {
		shotAt = nowMillis;
		advancePending = true;
	}

	/** Opacity of the black shutter blink. */
	public double blinkAlpha(long nowMillis) {
		long t = nowMillis - shotAt;
		if (t < 0 || t >= BLINK_MILLIS) {
			return 0.0;
		}
		long black = BLINK_MILLIS / 3;
		return t < black ? 1.0 : 1.0 - (double) (t - black) / (BLINK_MILLIS - black);
	}

	/** True exactly once per shot, when the film advance starts (time to play its sound). */
	public boolean takeAdvanceDue(long nowMillis) {
		if (advancePending && nowMillis - shotAt >= ADVANCE_DELAY_MILLIS) {
			advancePending = false;
			return true;
		}
		return false;
	}

	/** The small tip of the view while winding on: one smooth push and return. */
	public double advanceNudgeDegrees(long nowMillis) {
		long t = nowMillis - shotAt - ADVANCE_DELAY_MILLIS;
		if (t < 0 || t >= ADVANCE_MILLIS) {
			return 0.0;
		}
		return Math.sin(Math.PI * t / ADVANCE_MILLIS) * ADVANCE_DEGREES;
	}
}
