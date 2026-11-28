package filmcamera.camera;

/**
 * The path the camera takes from your hand to your eye, as a fraction of the way along each axis.
 * It lifts and moves to the middle first, then comes in to the face, slowing as it arrives,
 * like bringing a real camera up to look through it.
 */
public final class RaisePath {
	public static final int ACROSS = 0;
	public static final int UP = 1;
	public static final int IN = 2;

	/** How far into the raise the camera starts coming in toward the face. */
	private static final double IN_STARTS_AT = 0.3;

	private RaisePath() {
	}

	/** Fractions {across, up, in}, each 0 in the hand and 1 at the eye, for raise progress 0..1. */
	public static double[] at(double progress) {
		double p = Math.clamp(progress, 0.0, 1.0);
		double lift = easeOut(p);
		double in = easeOut(Math.max(0.0, (p - IN_STARTS_AT) / (1.0 - IN_STARTS_AT)));
		return new double[] {lift, lift, in};
	}

	private static double easeOut(double t) {
		double rest = 1.0 - t;
		return 1.0 - rest * rest * rest;
	}
}
