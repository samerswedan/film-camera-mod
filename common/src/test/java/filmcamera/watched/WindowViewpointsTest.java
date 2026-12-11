package filmcamera.watched;

import static filmcamera.watched.RoomWorld.FEET;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

import filmcamera.watched.WindowViewpoints.Kind;

class WindowViewpointsTest {
	private static final Vec3 HEAD = FEET.add(0, 1.62, 0);
	private static final Vec3 CHEST = FEET.add(0, 1.0, 0);
	private static final BlockPos[] SOUTH = {new BlockPos(0, 1, 3), new BlockPos(1, 1, 3), new BlockPos(0, 2, 3), new BlockPos(1, 2, 3)};
	private static final BlockPos[] NORTH = {new BlockPos(0, 1, -3), new BlockPos(1, 1, -3), new BlockPos(0, 2, -3), new BlockPos(1, 2, -3)};

	private static RoomWorld withWindow() {
		return RoomWorld.room().window(SOUTH);
	}

	private static Optional<Vec3> spot(RoomWorld world, Vec3 feet, Kind kind, long seed) {
		return WindowViewpoints.spot(world, feet, kind, RandomSource.create(seed));
	}

	private static Optional<Vec3> pick(RoomWorld world, long seed) {
		return WindowViewpoints.pick(world, FEET, RandomSource.create(seed));
	}

	/** How far out past the window's outer face (z = 4) a south spot is. */
	private static double past(Vec3 spot) {
		return spot.z - 4;
	}

	private static boolean crossesGlass(RoomWorld world, Vec3 from, Vec3 to) {
		Vec3 step = to.subtract(from);
		int steps = (int) Math.ceil(step.length() * 20);
		for (int i = 0; i <= steps; i++) {
			if (world.isGlass(BlockPos.containing(from.add(step.scale((double) i / steps))))) {
				return true;
			}
		}
		return false;
	}

	@Test
	void insideARoomIsIndoorsAndOutsideIsNot() {
		assertTrue(WindowViewpoints.indoors(withWindow(), FEET));
		assertFalse(WindowViewpoints.indoors(withWindow().noRoof(), FEET));
	}

	@Test
	void aRoomWithAWindowGivesAFarSpotOutsideThroughIt() {
		RoomWorld world = withWindow();
		for (long seed = 0; seed < 20; seed++) {
			Vec3 spot = spot(world, FEET, Kind.FAR, seed).orElseThrow();
			String at = "seed " + seed + ": " + spot;
			assertTrue(spot.z > 4, at);
			// 6-12 blocks along the line from the glass; the line runs up to about 35 degrees off straight out
			assertTrue(past(spot) >= 4.5 && past(spot) <= 12.5, at);
			assertTrue(WindowViewpoints.onlyAirAndGlass(world, spot, HEAD) && WindowViewpoints.onlyAirAndGlass(world, spot, CHEST), at);
			assertTrue(crossesGlass(world, spot, HEAD), at);
		}
	}

	@Test
	void closeSpotsAreOneToTwoBlocksFromTheGlass() {
		for (long seed = 0; seed < 20; seed++) {
			Vec3 spot = spot(withWindow(), FEET, Kind.CLOSE, seed).orElseThrow();
			assertTrue(past(spot) >= 0.5 && past(spot) <= 2.5, "seed " + seed + ": " + spot);
		}
	}

	@Test
	void noWindowNoSpot() {
		for (long seed = 0; seed < 20; seed++) {
			assertTrue(pick(RoomWorld.room(), seed).isEmpty());
		}
	}

	@Test
	void outdoorsNoWindowSpot() {
		for (long seed = 0; seed < 20; seed++) {
			assertTrue(pick(withWindow().noRoof(), seed).isEmpty());
		}
	}

	@Test
	void ironBarsAreNotAWindow() {
		RoomWorld world = RoomWorld.room().bars(SOUTH);
		assertTrue(spot(world, FEET, Kind.FAR, 1).isEmpty());
		assertTrue(spot(world, FEET, Kind.CLOSE, 1).isEmpty());
	}

	private static RoomWorld wallAtSeven(RoomWorld world) {
		for (int x = -12; x <= 12; x++) {
			for (int y = 0; y <= 8; y++) {
				world.solid.add(new BlockPos(x, y, 7));
			}
		}
		return world;
	}

	@Test
	void aWallBeyondTheGlassIsNotSeenThrough() {
		RoomWorld world = wallAtSeven(withWindow());
		assertTrue(spot(world, FEET, Kind.FAR, 1).isEmpty());
		assertTrue(spot(world, FEET, Kind.CLOSE, 1).isPresent());
	}

	/** A glass wall across the courtyard: the camera must not end up past it, inside the building over the way. */
	@Test
	void aWindowAcrossTheCourtyardIsNotSeenThrough() {
		RoomWorld world = withWindow();
		for (int x = -12; x <= 12; x++) {
			for (int y = 0; y <= 10; y++) {
				world.glass.add(new BlockPos(x, y, 9));
			}
		}
		world.light = p -> p.getZ() > 9 ? 0 : 15; // the room over the way is dark, so it would be preferred
		for (long seed = 0; seed < 20; seed++) {
			Optional<Vec3> spot = spot(world, FEET, Kind.FAR, seed);
			assertTrue(spot.isEmpty() || spot.get().z < 9, "seed " + seed + ": " + spot);
		}
		assertTrue(spot(world, FEET, Kind.CLOSE, 1).isPresent(), "control: close to the window still works");
	}

	@Test
	void hiddenBelowTheSillIsNotUsed() {
		RoomWorld world = RoomWorld.room().window(new BlockPos(0, 3, 3), new BlockPos(1, 3, 3));
		for (long seed = 0; seed < 20; seed++) {
			assertTrue(pick(world, seed).isEmpty(), "seed " + seed);
		}
	}

	@Test
	void inTheDarkNoWindowPicture() {
		RoomWorld world = withWindow();
		world.light = p -> Viewpoints.MIN_LIGHT - 1;
		assertTrue(pick(world, 1).isEmpty());
		world.light = p -> Viewpoints.MIN_LIGHT;
		assertTrue(pick(world, 1).isPresent());
	}

	@Test
	void theDarkerSideIsPreferred() {
		RoomWorld world = withWindow().window(NORTH);
		world.light = p -> p.getZ() < 0 ? 0 : 15;
		for (long seed = 0; seed < 20; seed++) {
			assertTrue(spot(world, FEET, Kind.FAR, seed).orElseThrow().z < 0, "seed " + seed);
		}
	}

	@Test
	void pickFallsBackToTheOtherKind() {
		RoomWorld world = wallAtSeven(withWindow());
		for (long seed = 0; seed < 40; seed++) {
			assertTrue(pick(world, seed).isPresent(), "seed " + seed);
		}
	}

	@Test
	void aGlassHouseStillNeedsTheSkyBeyond() {
		RoomWorld world = RoomWorld.room();
		for (int x = -3; x <= 3; x++) {
			for (int y = 1; y <= 3; y++) {
				world.window(new BlockPos(x, y, 3));
			}
		}
		for (int x = -12; x <= 12; x++) {
			for (int z = 4; z <= 8; z++) {
				world.glass.add(new BlockPos(x, 4, z));
			}
		}
		assertTrue(spot(world, FEET, Kind.FAR, 1).isEmpty());
		assertTrue(spot(world, FEET, Kind.CLOSE, 1).isEmpty());
		for (int x = -12; x <= 12; x++) {
			for (int z = 4; z <= 8; z++) {
				world.glass.remove(new BlockPos(x, 4, z));
			}
		}
		assertTrue(spot(world, FEET, Kind.FAR, 1).isPresent());
		assertTrue(spot(world, FEET, Kind.CLOSE, 1).isPresent());
	}

	@Test
	void standingAtTheGlassStillWorks() {
		assertTrue(spot(withWindow(), new Vec3(0.5, 1, 2.5), Kind.FAR, 1).isPresent());
	}

	@Test
	void noSpotInUnloadedBlocks() {
		RoomWorld world = withWindow();
		world.loaded = p -> p.getZ() < 6;
		assertTrue(spot(world, FEET, Kind.FAR, 1).isEmpty());
	}

	@Test
	void sameSeedSameSpot() {
		assertEquals(spot(withWindow(), FEET, Kind.FAR, 5), spot(withWindow(), FEET, Kind.FAR, 5));
	}
}
