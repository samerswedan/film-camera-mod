package filmcamera.test;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import filmcamera.net.ModPayloads.WatchedRequestPayload;
import filmcamera.photo.ServerPhotos;
import filmcamera.watched.Viewpoints;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedShots;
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

	/** The mock player standing in a lit room with a window; the light needs a few ticks to spread, so {@code then} waits. */
	private static void inLitRoom(GameTestHelper helper, java.util.function.Consumer<ServerPlayer> then) {
		Vec3 feet = buildRoom(helper, Blocks.GLASS);
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.GLOWSTONE);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(feet.x, feet.y, feet.z);
		helper.runAfterDelay(8, () -> {
			try {
				then.accept(player);
			} finally {
				WatchedShots.setWindowDrawForTests(null);
			}
		});
	}

	private static int now(GameTestHelper helper) {
		return helper.getLevel().getServer().getTickCount();
	}

	private static boolean notAWindowRequest(Optional<WatchedRequestPayload> request) {
		return request.isEmpty() || !request.get().centred();
	}

	@ModGameTest
	public void indoorsWithAWindowTheRequestIsCentred(GameTestHelper helper) {
		inLitRoom(helper, player -> {
			WatchedShots.setWindowDrawForTests(Boolean.TRUE);
			WatchedShots.makeDueForTests(player, now(helper));
			Optional<WatchedRequestPayload> request = WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests);
			helper.assertTrue(request.isPresent(), "a request from outside the window");
			helper.assertTrue(request.get().centred(), "aimed straight at the player");
			helper.succeed();
		});
	}

	@ModGameTest
	public void afterAWindowPictureTheNextIsNot(GameTestHelper helper) {
		inLitRoom(helper, player -> {
			WatchedShots.setWindowDrawForTests(Boolean.TRUE);
			WatchedShots.makeDueForTests(player, now(helper));
			WatchedRequestPayload request = WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests).orElseThrow();
			helper.assertTrue(request.centred(), "the first is a window picture");
			WatchedShots.complete(player, request.requestId(), ShotGameTest.pixels()).orElseThrow();
			ServerPhotos.developer(helper.getLevel().getServer()).awaitIdle();
			helper.runAfterDelay(2, () -> {
				WatchedShots.setWindowDrawForTests(Boolean.TRUE);
				WatchedShots.makeDueForTests(player, now(helper));
				helper.assertTrue(notAWindowRequest(WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests)),
					"never two window pictures in a row");
				WatchedShots.setWindowDrawForTests(null);
				helper.succeed();
			});
		});
	}

	@ModGameTest
	public void withTheDrawFailingNoWindowRequest(GameTestHelper helper) {
		inLitRoom(helper, player -> {
			WatchedShots.setWindowDrawForTests(Boolean.FALSE);
			WatchedShots.makeDueForTests(player, now(helper));
			helper.assertTrue(notAWindowRequest(WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests)),
				"no window picture when the draw fails");
			helper.succeed();
		});
	}

	@ModGameTest
	public void outdoorsNeverAWindowRequest(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos ground = helper.absolutePos(new BlockPos(3, 1, 3));
		player.setPos(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5);
		WatchedShots.setWindowDrawForTests(Boolean.TRUE);
		try {
			WatchedShots.makeDueForTests(player, now(helper));
			helper.assertTrue(notAWindowRequest(WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests)),
				"no window picture without a window");
		} finally {
			WatchedShots.setWindowDrawForTests(null);
		}
		helper.succeed();
	}

	@ModGameTest
	public void aWindowPictureKeptAfterLeavingDoesNotCrash(GameTestHelper helper) {
		inLitRoom(helper, player -> {
			var server = helper.getLevel().getServer();
			WatchedShots.setWindowDrawForTests(Boolean.TRUE);
			WatchedShots.makeDueForTests(player, now(helper));
			WatchedRequestPayload request = WatchedShots.attempt(player, now(helper), WatchedShots::pickSpotForTests).orElseThrow();
			java.util.UUID id = WatchedShots.complete(player, request.requestId(), ShotGameTest.pixels()).orElseThrow();
			WatchedShots.left(player);
			ServerPhotos.developer(server).awaitIdle();
			helper.runAfterDelay(2, () -> {
				var kept = WatchedData.get(server).all(player.getUUID());
				helper.assertTrue(kept.values().stream().flatMap(java.util.List::stream).anyMatch(p -> p.id().equals(id)),
					"the picture is kept though they left");
				helper.succeed();
			});
		});
	}
}
