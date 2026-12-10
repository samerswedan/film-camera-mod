package filmcamera.watched;

import java.util.SplittableRandom;

import filmcamera.camera.CameraState;

/**
 * Where the player sits in a watched picture: the camera is aimed at their chest and then turned a little, so they
 * are often on a third of the picture, sometimes in the middle, sometimes higher or lower, but always whole in it.
 *
 * <p>Pure Java: no Minecraft imports beyond the lens maths. Equal seeds frame alike.
 */
public final class Framing {
	/** Half the player's width, arms included, in blocks. */
	public static final double HALF_WIDTH = 0.4;
	/** How far the top of their head is above the chest the camera aims at, and their feet below it, in blocks. */
	public static final double ABOVE = 0.85, BELOW = 1.0;
	/** Room kept between the player and the picture's edge, as a share of half the view. */
	private static final double ROOM = 0.1;

	private Framing() {
	}

	/**
	 * How far to turn the camera from aiming straight at the chest, as {yaw, pitch} in degrees (pitch positive turns
	 * it down, which lifts the player in the picture), for a camera {@code distance} blocks away.
	 */
	public static double[] offset(long seed, double distance, int focalMm) {
		SplittableRandom rnd = new SplittableRandom(seed * 0xBF58476D1CE4E5B9L + 0x94D049BB133111EBL);
		double half = CameraState.angleOfViewDegrees(focalMm) / 2;
		double room = half * (1 - ROOM);

		// across: on a third most often, in the middle sometimes, now and then anywhere
		double pick = rnd.nextDouble(), across;
		if (pick < 0.2) {
			across = (rnd.nextDouble() - 0.5) * 0.1;
		} else if (pick < 0.8) {
			across = (rnd.nextBoolean() ? 1 : -1) * (1 / 3.0 + (rnd.nextDouble() - 0.5) * 0.2);
		} else {
			across = (rnd.nextDouble() * 2 - 1) * 0.6;
		}
		double yaw = Math.toDegrees(Math.atan(across * Math.tan(Math.toRadians(half))));
		double side = Math.toDegrees(Math.atan(HALF_WIDTH / distance));
		yaw = clamp(yaw, room - side);

		// up and down: less, as the player is taller than wide
		double up = (rnd.nextDouble() * 2 - 1) * 0.35;
		double pitch = Math.toDegrees(Math.atan(up * Math.tan(Math.toRadians(half))));
		double head = Math.toDegrees(Math.atan(ABOVE / distance)), feet = Math.toDegrees(Math.atan(BELOW / distance));
		pitch = Math.max(-(room - feet), Math.min(room - head, pitch));
		return new double[] {yaw, pitch};
	}

	private static double clamp(double v, double limit) {
		limit = Math.max(0, limit);
		return Math.max(-limit, Math.min(limit, v));
	}
}
