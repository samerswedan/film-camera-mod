package filmcamera.camera;

/**
 * The local player's camera: raised to the eye or not, zoom level, and shot cooldown.
 * Pure Java: no Minecraft imports.
 */
public final class CameraState {
	public static final double MIN_ZOOM = 1.0;
	public static final double MAX_ZOOM = 4.0;
	public static final double ZOOM_STEP = 0.25;
	/** A little longer than the server's default 1 s, so network jitter never makes the server refuse a shot. */
	public static final long COOLDOWN_MILLIS = 1_100;

	public boolean raised;
	public double zoom = MIN_ZOOM;
	private long lastShotMillis = Long.MIN_VALUE / 2;

	public void raise() {
		raised = true;
	}

	public void lower() {
		raised = false;
		zoom = MIN_ZOOM;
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
}
