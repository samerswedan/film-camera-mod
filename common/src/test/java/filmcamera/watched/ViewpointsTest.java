package filmcamera.watched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

class ViewpointsTest {
	private static final int FLOOR = 63;
	/** The player stands on the floor at the origin, looking south (+z, yaw 0). */
	private static final Vec3 FEET = new Vec3(0.5, FLOOR + 1, 0.5);
	private static final float YAW = 0;

	/** A small test world: solid blocks in a set, everything loaded unless told otherwise, full sky light. */
	private static final class TestWorld implements Viewpoints.World {
		final Set<BlockPos> solid = new HashSet<>();
		Predicate<BlockPos> loaded = p -> true;
		/** Blocks a body passes through but that would fill the lens (tall grass, cobwebs). */
		final Set<BlockPos> plants = new HashSet<>();
		int light = 15;
		boolean ambient = false;

		TestWorld flat() {
			for (int x = -40; x <= 40; x++) {
				for (int z = -40; z <= 40; z++) {
					solid.add(new BlockPos(x, FLOOR, z));
				}
			}
			return this;
		}

		@Override
		public boolean isAir(BlockPos pos) {
			return !solid.contains(pos);
		}

		@Override
		public boolean isClear(BlockPos pos) {
			return isAir(pos) && !plants.contains(pos);
		}

		@Override
		public int light(BlockPos pos) {
			return light;
		}

		@Override
		public boolean ambientLit() {
			return ambient;
		}

		@Override
		public boolean isSolidFloor(BlockPos pos) {
			return solid.contains(pos);
		}

		@Override
		public boolean isLoaded(BlockPos pos) {
			return loaded.test(pos);
		}

		@Override
		public boolean clearLine(Vec3 from, Vec3 to) {
			Vec3 step = to.subtract(from);
			int steps = (int) Math.ceil(step.length() * 20);
			for (int i = 1; i < steps; i++) {
				if (solid.contains(BlockPos.containing(from.add(step.scale((double) i / steps))))) {
					return false;
				}
			}
			return true;
		}

		@Override
		public int skyLight(BlockPos pos) {
			return 15;
		}

		@Override
		public boolean underLeaves(BlockPos pos) {
			return false;
		}
	}

	private static Optional<Vec3> pick(TestWorld world, long seed) {
		return Viewpoints.pick(world, FEET, YAW, RandomSource.create(seed));
	}

	@Test
	void onOpenGroundASpotBehindOrBesideIsFound() {
		TestWorld world = new TestWorld().flat();
		for (long seed = 0; seed < 20; seed++) {
			Vec3 eye = pick(world, seed).orElseThrow();
			Vec3 look = new Vec3(0, 0, 1);
			Vec3 toSpot = new Vec3(eye.x - FEET.x, 0, eye.z - FEET.z);
			double angle = Math.toDegrees(Math.acos(toSpot.normalize().dot(look)));
			assertTrue(angle > 50, "seed " + seed + ": " + angle + "°");
			double distance = toSpot.length();
			assertTrue(distance >= 8 && distance <= 24, "seed " + seed + ": " + distance);
			BlockPos eyeBlock = BlockPos.containing(eye);
			assertTrue(world.isAir(eyeBlock) && world.isAir(eyeBlock.below()));
			assertTrue(world.isSolidFloor(eyeBlock.below(2)));
		}
	}

	@Test
	void enclosedInASmallRoomNothingIsFound() {
		TestWorld world = new TestWorld().flat();
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				for (int y = FLOOR; y <= FLOOR + 4; y++) {
					boolean inside = Math.abs(x) <= 1 && Math.abs(z) <= 1 && y > FLOOR && y < FLOOR + 4;
					if (!inside) {
						world.solid.add(new BlockPos(x, y, z));
					}
				}
			}
		}
		for (long seed = 0; seed < 20; seed++) {
			assertEquals(Optional.empty(), pick(world, seed), "seed " + seed);
		}
	}

	@Test
	void noSpotIsChosenBehindAWall() {
		TestWorld world = new TestWorld().flat();
		for (int x = -40; x <= 40; x++) {
			for (int y = FLOOR + 1; y <= FLOOR + 30; y++) {
				world.solid.add(new BlockPos(x, y, -4));
			}
		}
		int found = 0;
		for (long seed = 0; seed < 20; seed++) {
			Optional<Vec3> eye = pick(world, seed);
			if (eye.isPresent()) {
				found++;
				assertTrue(eye.get().z > -4, "behind the wall: " + eye.get());
			}
		}
		assertTrue(found > 10, "found " + found);
	}

	@Test
	void anUnloadedAreaIsNeverChosen() {
		TestWorld world = new TestWorld().flat();
		world.loaded = p -> p.getX() < 0;
		int found = 0;
		for (long seed = 0; seed < 20; seed++) {
			Optional<Vec3> eye = pick(world, seed);
			if (eye.isPresent()) {
				found++;
				assertTrue(eye.get().x < 0, "unloaded: " + eye.get());
			}
		}
		assertTrue(found > 10, "found " + found);
	}

	@Test
	void inTheDarkNothingIsFound() {
		TestWorld world = new TestWorld().flat();
		world.light = Viewpoints.MIN_LIGHT - 1;
		for (long seed = 0; seed < 20; seed++) {
			assertEquals(Optional.empty(), pick(world, seed), "seed " + seed);
		}
		world.light = Viewpoints.MIN_LIGHT;
		assertTrue(pick(world, 0).isPresent(), "control: found once it's light enough");
	}

	/** Where the dimension has a glow of its own (the Nether, the End) the dark is no reason to wait. */
	@Test
	void inAnAmbientLitDimensionTheDarkDoesNotStopIt() {
		TestWorld world = new TestWorld().flat();
		world.light = 0;
		world.ambient = true;
		assertTrue(pick(world, 0).isPresent(), "found in the dark of an ambient-lit dimension");
	}

	@Test
	void theCameraIsNeverInsideAPlant() {
		TestWorld world = new TestWorld().flat();
		for (int x = -40; x <= 40; x++) {
			for (int z = -40; z <= 40; z++) {
				if (Math.abs(x) > 3 || Math.abs(z) > 3) {
					world.plants.add(new BlockPos(x, FLOOR + 2, z)); // tall grass's upper half, at eye height
				}
			}
		}
		for (long seed = 0; seed < 20; seed++) {
			pick(world, seed).ifPresent(eye -> assertTrue(world.isClear(BlockPos.containing(eye)), "in a plant: " + eye));
		}
	}

	@Test
	void theSameSeedGivesTheSameSpot() {
		TestWorld world = new TestWorld().flat();
		assertEquals(pick(world, 7), pick(world, 7));
	}
}
