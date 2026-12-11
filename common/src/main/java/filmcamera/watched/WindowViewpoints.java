package filmcamera.watched;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Where the watcher can stand to photograph an indoor player through a window: sight lines are walked out from the
 * player's head through the room's air; one whose first obstacle is glass, and that comes out beyond it under the
 * sky, is a window looking at them, and the camera goes on that line, outside. Mostly well back (6-12 blocks past the
 * glass), now and then pressed close (1-2 blocks); no ground is needed under it. Darker spots are preferred.
 */
public final class WindowViewpoints {
	/** How far out the watcher stands: well back from the glass, or right at it. */
	public enum Kind { FAR, CLOSE }

	static final double YAW_STEP_DEGREES = 7.5;
	static final double[] PITCHES_DEGREES = {-10, 0, 10};
	static final double REACH = 10;
	/** How far past the glass the open sky must show. */
	static final double SKY_WITHIN = 2;
	static final double FAR_MIN = 6, FAR_MAX = 12, CLOSE_MIN = 1, CLOSE_MAX = 2;
	static final int CLOSE_ONE_IN = 4;
	static final int TRIES_PER_LINE = 4;
	private static final double STEP = 0.05;

	private record Found(Vec3 spot, int light) {
	}

	private WindowViewpoints() {
	}

	/** Under a roof: nothing but sky above the player's head would be outdoors. */
	public static boolean indoors(Viewpoints.World world, Vec3 playerFeet) {
		return !world.canSeeSky(BlockPos.containing(playerFeet.add(0, Viewpoints.EYE_HEIGHT, 0)));
	}

	/**
	 * A spot outside a window, for a player indoors in enough light: close one time in four, far otherwise, and the other
	 * kind if the chosen one finds nothing.
	 */
	public static Optional<Vec3> pick(Viewpoints.World world, Vec3 playerFeet, RandomSource random) {
		if (!indoors(world, playerFeet) || !Viewpoints.litEnough(world, playerFeet.add(0, Viewpoints.EYE_HEIGHT, 0))) {
			return Optional.empty();
		}
		Kind first = random.nextInt(CLOSE_ONE_IN) == 0 ? Kind.CLOSE : Kind.FAR;
		Optional<Vec3> spot = spot(world, playerFeet, first, random);
		return spot.isPresent() ? spot : spot(world, playerFeet, first == Kind.FAR ? Kind.CLOSE : Kind.FAR, random);
	}

	/** A spot of one kind outside a window that looks at the player, or empty. Checks neither indoors nor light. */
	public static Optional<Vec3> spot(Viewpoints.World world, Vec3 playerFeet, Kind kind, RandomSource random) {
		Vec3 head = playerFeet.add(0, Viewpoints.EYE_HEIGHT, 0);
		Vec3 chest = playerFeet.add(0, Viewpoints.CHEST_HEIGHT, 0);
		double min = kind == Kind.FAR ? FAR_MIN : CLOSE_MIN, max = kind == Kind.FAR ? FAR_MAX : CLOSE_MAX;
		List<Found> found = new ArrayList<>();
		for (double yaw = 0; yaw < 360; yaw += YAW_STEP_DEGREES) {
			for (double pitch : PITCHES_DEGREES) {
				Vec3 d = direction(yaw, pitch);
				double exit = glassExit(world, head, d);
				if (Double.isNaN(exit)) {
					continue;
				}
				Vec3 outside = head.add(d.scale(exit));
				for (int i = 0; i < TRIES_PER_LINE; i++) {
					Vec3 spot = head.add(d.scale(exit + min + random.nextDouble() * (max - min)));
					BlockPos at = BlockPos.containing(spot);
					// only open air out past the window: never through another pane into a building over the way
					if (world.isLoaded(at) && world.isClear(at) && onlyAir(world, outside, spot)
						&& onlyAirAndGlass(world, spot, head) && onlyAirAndGlass(world, spot, chest)) {
						found.add(new Found(spot, world.light(at)));
						break;
					}
				}
			}
		}
		if (found.isEmpty()) {
			return Optional.empty();
		}
		found.sort(Comparator.comparingInt(Found::light));
		return Optional.of(found.get(random.nextInt(Math.min(Viewpoints.BEST, found.size()))).spot());
	}

	/** Every block between the two points is air or glass, and loaded. */
	static boolean onlyAirAndGlass(Viewpoints.World world, Vec3 from, Vec3 to) {
		return crossesOnly(world, from, to, true);
	}

	/** Every block between the two points is air, and loaded. */
	static boolean onlyAir(Viewpoints.World world, Vec3 from, Vec3 to) {
		return crossesOnly(world, from, to, false);
	}

	private static boolean crossesOnly(Viewpoints.World world, Vec3 from, Vec3 to, boolean glassToo) {
		Vec3 step = to.subtract(from);
		int steps = (int) Math.ceil(step.length() / STEP);
		BlockPos last = null;
		for (int i = 0; i <= steps; i++) {
			BlockPos pos = BlockPos.containing(from.add(step.scale((double) i / steps)));
			if (pos.equals(last)) {
				continue;
			}
			last = pos;
			if (!world.isLoaded(pos) || !(world.isClear(pos) || (glassToo && world.isGlass(pos)))) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Walks out from the head along {@code d}: through air, then glass, then air again. Where the line leaves the glass,
	 * if it does and the sky shows within {@link #SKY_WITHIN} past it; NaN if this line is no window.
	 */
	private static double glassExit(Viewpoints.World world, Vec3 head, Vec3 d) {
		boolean inGlass = false;
		BlockPos last = null;
		for (double t = 0; t <= REACH; t += STEP) {
			BlockPos pos = BlockPos.containing(head.add(d.scale(t)));
			if (pos.equals(last)) {
				continue;
			}
			last = pos;
			if (!world.isLoaded(pos)) {
				return Double.NaN;
			}
			boolean glass = world.isGlass(pos), clear = world.isClear(pos);
			if (!inGlass) {
				if (glass) {
					inGlass = true;
				} else if (!clear) {
					return Double.NaN;
				}
			} else if (!glass) {
				if (!clear) {
					return Double.NaN;
				}
				return skyWithin(world, head, d, t) ? t : Double.NaN;
			}
		}
		return Double.NaN;
	}

	private static boolean skyWithin(Viewpoints.World world, Vec3 head, Vec3 d, double exit) {
		for (double s = exit; s <= exit + SKY_WITHIN; s += STEP) {
			BlockPos pos = BlockPos.containing(head.add(d.scale(s)));
			if (world.isLoaded(pos) && world.canSeeSky(pos)) {
				return true;
			}
		}
		return false;
	}

	/** Minecraft's look direction: yaw 0 looks south (+z), pitch positive looks down. */
	private static Vec3 direction(double yawDegrees, double pitchDegrees) {
		double yaw = Math.toRadians(yawDegrees), pitch = Math.toRadians(pitchDegrees);
		return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
	}
}
