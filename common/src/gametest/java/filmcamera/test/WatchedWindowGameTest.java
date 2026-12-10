package filmcamera.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import filmcamera.watched.Viewpoints;
import filmcamera.watched.WindowViewpoints;
import filmcamera.watched.WindowViewpoints.Kind;

/** Pictures through the window: glass and sky as the window picker sees a real level, and the requests it leads to. */
public class WatchedWindowGameTest {
	@ModGameTest
	public void glassCountsAndBarsDoNot(GameTestHelper helper) {
		var world = Viewpoints.of(helper.getLevel());
		BlockPos at = new BlockPos(2, 2, 2);
		for (Block glass : new Block[] {Blocks.GLASS, Blocks.STAINED_GLASS.white(), Blocks.TINTED_GLASS, Blocks.GLASS_PANE, Blocks.STAINED_GLASS_PANE.red()}) {
			helper.setBlock(at, glass);
			helper.assertTrue(world.isGlass(helper.absolutePos(at)), glass + " is glass");
		}
		for (Block other : new Block[] {Blocks.IRON_BARS, Blocks.OAK_LEAVES, Blocks.ICE, Blocks.STONE}) {
			helper.setBlock(at, other);
			helper.assertFalse(world.isGlass(helper.absolutePos(at)), other + " is not glass");
		}
		helper.succeed();
	}

	@ModGameTest
	public void aRealRoomWithAGlassWindowGivesASpot(GameTestHelper helper) {
		roomWithWindow(helper, Blocks.GLASS);
		helper.succeed();
	}

	@ModGameTest
	public void aRealRoomWithAPaneWindowGivesASpot(GameTestHelper helper) {
		roomWithWindow(helper, Blocks.GLASS_PANE);
		helper.succeed();
	}

	/** The player's feet (absolute) inside a stone room in the test area, with a 2 x 2 window of {@code glass} south. */
	static Vec3 buildRoom(GameTestHelper helper, Block glass) {
		for (int x = 1; x <= 5; x++) {
			for (int z = 1; z <= 5; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
				helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
				for (int y = 2; y <= 4; y++) {
					boolean wall = x == 1 || x == 5 || z == 1 || z == 5;
					helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : Blocks.AIR);
				}
			}
		}
		for (BlockPos pane : new BlockPos[] {new BlockPos(3, 2, 5), new BlockPos(4, 2, 5), new BlockPos(3, 3, 5), new BlockPos(4, 3, 5)}) {
			helper.setBlock(pane, glass);
		}
		// The test area is boxed in by barriers; open its ceiling over the strip outside the window, so that is outdoors.
		for (int x = 0; x <= 7; x++) {
			for (int z = 6; z <= 7; z++) {
				for (int y = 1; y <= 24; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					if (helper.getBlockState(pos).is(Blocks.BARRIER)) {
						helper.setBlock(pos, Blocks.AIR);
					}
				}
			}
		}
		BlockPos feet = helper.absolutePos(new BlockPos(3, 2, 3));
		return new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
	}

	private static void roomWithWindow(GameTestHelper helper, Block glass) {
		Vec3 feet = buildRoom(helper, glass);
		var world = Viewpoints.of(helper.getLevel());
		helper.assertTrue(WindowViewpoints.indoors(world, feet), "inside the room is indoors");
		var spot = WindowViewpoints.spot(world, feet, Kind.CLOSE, RandomSource.create(1));
		helper.assertTrue(spot.isPresent(), "a spot outside the " + glass + " window");
		BlockPos wall = helper.absolutePos(new BlockPos(3, 2, 5));
		helper.assertTrue(spot.get().z > wall.getZ() + 1, "outside the room: " + spot.get());
	}
}
