package filmcamera.camera;

/**
 * The local player's camera: raised to the eye or not, the lens's focal length, shot cooldown, and the timing of the
 * raise, shutter-blink and film-advance animations. Times are wall-clock milliseconds so animations stay
 * smooth at any frame rate. Pure Java: no Minecraft imports.
 */
public final class CameraState {
	/** The built-in 18-55 mm lens's stops, one per scroll notch: roughly even steps in how big things look. */
	public static final int[] FOCAL_STOPS_MM = {18, 20, 22, 24, 26, 28, 31, 35, 38, 42, 46, 50, 55};
	/** Half the short side of a 35 mm film frame (24 mm), which the viewfinder square stands for. */
	private static final double HALF_FRAME_MM = 12.0;
	/** A little longer than the server's default 1 s, so network jitter never makes the server refuse a shot. */
	public static final long COOLDOWN_MILLIS = 1_100;
	/** Time to bring the camera from the hand to the eye (and back). */
	public static final long RAISE_MILLIS = 250;
	/** Walking speed with the camera at the eye: a careful walk, gentler than the spyglass's crawl (0.2). */
	public static final float RAISED_WALK_SPEED = 0.5F;
	/** The shutter blink: fully black for the first third, then fading. */
	public static final long BLINK_MILLIS = 120;
	/** With the flash, the screen goes white instead, and fades a little slower. */
	public static final long FLASH_BLINK_MILLIS = 220;
	/** The film advance starts this long after the shot and lasts {@link #ADVANCE_MILLIS}. */
	public static final long ADVANCE_DELAY_MILLIS = 350;
	public static final long ADVANCE_MILLIS = 450;
	/** How far the view tips while the film is wound on. */
	private static final double ADVANCE_DEGREES = 1.2;

	public boolean raised;
	/** Volatile, as is the leftover: {@link #resetLens()} may run on the network thread as the player disconnects. */
	private volatile int stop;
	/** Part of a scroll notch not yet turned into a stop (trackpads send fractions). */
	private volatile double scrollLeftover;
	private long lastShotMillis = Long.MIN_VALUE / 2;

	private long raiseChangedAt = Long.MIN_VALUE / 2;
	private double progressAtChange;
	private long shotAt = Long.MIN_VALUE / 2;
	private boolean flashed;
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

	public int focalLengthMm() {
		return FOCAL_STOPS_MM[stop];
	}

	/**
	 * Turns the lens by a scroll delta already scaled as vanilla scales it (discrete scrolling and wheel sensitivity):
	 * each whole notch moves one stop, positive lengthening the lens (zooming in). Fractions from a trackpad add up
	 * until they make a notch, and turning back drops the leftover, the way vanilla's {@code ScrollWheelHandler}
	 * moves the hotbar.
	 */
	public void scroll(double delta) {
		if (scrollLeftover != 0 && Math.signum(delta) != Math.signum(scrollLeftover)) {
			scrollLeftover = 0;
		}
		scrollLeftover += delta;
		int notches = (int) scrollLeftover;
		scrollLeftover -= notches;
		stop = Math.clamp((long) stop + notches, 0, FOCAL_STOPS_MM.length - 1);
	}

	/** Sets the lens to the stop nearest {@code mm}: a tripod hands over the lens it was left at. */
	public void setFocalLengthMm(int mm) {
		stop = nearestStopIndex(mm);
		scrollLeftover = 0;
	}

	/** The lens stop nearest {@code mm}, in millimetres. */
	public static int nearestStopMm(int mm) {
		return FOCAL_STOPS_MM[nearestStopIndex(mm)];
	}

	private static int nearestStopIndex(int mm) {
		int best = 0;
		for (int i = 1; i < FOCAL_STOPS_MM.length; i++) {
			if (Math.abs(FOCAL_STOPS_MM[i] - mm) < Math.abs(FOCAL_STOPS_MM[best] - mm)) {
				best = i;
			}
		}
		return best;
	}

	/** Back to the widest stop, for a new world. The lens otherwise keeps its setting, raised or lowered. */
	public void resetLens() {
		stop = 0;
		scrollLeftover = 0;
	}

	/** The angle a lens of this focal length covers across the viewfinder square, in degrees. */
	public static double angleOfViewDegrees(int focalMm) {
		return Math.toDegrees(2 * Math.atan(HALF_FRAME_MM / focalMm));
	}

	/**
	 * The vertical field of view to draw with: the game's own while the camera is in the hand, the lens's while it is
	 * at the eye, gliding between the two as it comes up or goes down. The lens's angle ignores the player's FOV
	 * setting, so a focal length looks the same for everyone. The square spans the window's shorter side; in a window
	 * taller than wide, the vertical FOV is widened so the square still gets the lens's angle.
	 */
	public double viewFov(double gameFov, int width, int height, long nowMillis) {
		double lens = lensFov(focalLengthMm(), width, height);
		return gameFov + (lens - gameFov) * raiseProgress(nowMillis);
	}

	/** The vertical field of view that gives the viewfinder square a {@code focalMm} lens's angle in this window. */
	public static double lensFov(int focalMm, int width, int height) {
		double lens = angleOfViewDegrees(focalMm);
		if (height > width && width > 0) {
			lens = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(lens) / 2) * height / width));
		}
		return lens;
	}

	/** Returns true and starts the cooldown if a shot is allowed now. */
	public boolean tryShoot(long nowMillis) {
		if (nowMillis - lastShotMillis < COOLDOWN_MILLIS) {
			return false;
		}
		lastShotMillis = nowMillis;
		return true;
	}

	/**
	 * The shot's upload has gone out: the cooldown runs again from now, as the server times it from when the upload
	 * arrives. A flash shot waits for its light before it is taken, so this keeps the next shot from arriving too soon.
	 */
	public void uploadSent(long nowMillis) {
		lastShotMillis = Math.max(lastShotMillis, nowMillis);
	}

	/** The frame was captured: start the shutter blink and schedule the film advance. */
	public void shotTaken(long nowMillis) {
		shotTaken(nowMillis, false);
	}

	/** As {@link #shotTaken(long)}; {@code withFlash} makes the blink white. */
	public void shotTaken(long nowMillis, boolean withFlash) {
		shotAt = nowMillis;
		flashed = withFlash;
		advancePending = true;
	}

	/** Whether the last shot's blink is the flash's white rather than the shutter's black. */
	public boolean blinkIsFlash() {
		return flashed;
	}

	/** Opacity of the shutter blink (or the flash). */
	public double blinkAlpha(long nowMillis) {
		long t = nowMillis - shotAt;
		long length = flashed ? FLASH_BLINK_MILLIS : BLINK_MILLIS;
		if (t < 0 || t >= length) {
			return 0.0;
		}
		long full = length / 3;
		return t < full ? 1.0 : 1.0 - (double) (t - full) / (length - full);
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
