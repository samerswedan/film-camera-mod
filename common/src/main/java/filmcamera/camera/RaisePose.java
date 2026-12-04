package filmcamera.camera;

/**
 * Where the camera goes as you raise it in first person, in view space (blocks; x right, y up, -z ahead).
 * camera_in_hand.json holds the camera tilted up by {@link #HELD_PITCH} and turned by {@link #HELD_YAW} so its length
 * shows; raising it lifts it along {@link RaisePath}, turns it to face straight ahead about its own centre, and brings
 * its viewfinder's eyepiece onto your line of sight.
 *
 * The numbers here come from camera_in_hand.json and camera_shape.json; RaisePoseTest checks them against both. If
 * either file changes, rerun the numbers (see the test).
 */
public final class RaisePose {
	/** The hold's tilt and turn, in degrees, as the game applies them to the right hand. The left hand's turn is mirrored. */
	public static final double HELD_PITCH = 10.0;
	public static final double HELD_YAW = 30.0;

	/** Where the game rests a held item, for the right hand (FirstPersonHandsAndItemsRenderer.applyItemArmTransform). */
	private static final double[] REST = {0.56, -0.52, -0.72};
	/** The camera's centre relative to the item's origin as held, in model pixels: translation + rotation(centre - 8). */
	private static final double[] CENTRE_RIGHT = {1.221, 2.860, -1.312};
	private static final double[] CENTRE_LEFT = {-1.989, 2.860, -1.602};
	/** The viewfinder's eyepiece (the middle of its back face) relative to the camera's centre, in model pixels. */
	private static final double[] EYEPIECE = {1.5, 2.5, 4.0};
	/** How far the camera comes in toward your face. */
	private static final double IN = 0.45;

	private RaisePose() {
	}

	/**
	 * Apply as: translate(move), then rotate by yaw (about y) and pitch (about x), in that order, about pivot.
	 *
	 * @param move  view-space translation, blocks
	 * @param pivot the camera's centre as held, blocks
	 * @param yaw   degrees about y
	 * @param pitch degrees about x
	 */
	public record Pose(double[] move, double[] pivot, double yaw, double pitch) {
	}

	/** The pose for raise progress 0 (in the hand) to 1 (at the eye). */
	public static Pose at(double progress, boolean rightArm) {
		double[] path = RaisePath.at(progress);
		double invert = rightArm ? 1.0 : -1.0;
		double[] centre = rightArm ? CENTRE_RIGHT : CENTRE_LEFT;
		double[] pivot = {
			invert * REST[0] + centre[0] / 16.0,
			REST[1] + centre[1] / 16.0,
			REST[2] + centre[2] / 16.0,
		};
		double[] move = {
			(-pivot[0] - EYEPIECE[0] / 16.0) * path[RaisePath.ACROSS],
			(-pivot[1] - EYEPIECE[1] / 16.0) * path[RaisePath.UP],
			IN * path[RaisePath.IN],
		};
		double turned = path[RaisePath.UP];
		return new Pose(move, pivot, -invert * HELD_YAW * turned, -HELD_PITCH * turned);
	}
}
