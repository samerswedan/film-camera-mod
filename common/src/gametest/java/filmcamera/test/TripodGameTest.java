package filmcamera.test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashMode;
import filmcamera.item.CameraItem;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.shot.ServerShotHandler;
import filmcamera.tripod.TripodService;

public class TripodGameTest {
	private static final BlockPos TRIPOD = new BlockPos(3, 1, 3);

	static ItemStack loadedCamera() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 16));
		return camera;
	}

	static TripodBlockEntity tripod(GameTestHelper helper) {
		helper.setBlock(TRIPOD, ModBlocks.TRIPOD);
		return (TripodBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(TRIPOD));
	}

	static ServerPlayer playerAt(GameTestHelper helper, double dx, double dz) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(TRIPOD)).add(dx, 0, dz);
		player.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
		return player;
	}

	static void use(GameTestHelper helper, ServerPlayer player) {
		BlockPos abs = helper.absolutePos(TRIPOD);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
	}

	@ModGameTest
	public void cameraGoesOnAndComesBack(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		ServerPlayer player = playerAt(helper, 1.5, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, loadedCamera());
		use(helper, player);
		helper.assertTrue(tripod.hasCamera(), "camera on the tripod");

		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setShiftKeyDown(true);
		use(helper, player);
		helper.assertFalse(tripod.hasCamera(), "camera taken off");
		helper.assertTrue(player.getMainHandItem().getItem() instanceof CameraItem, "camera in hand");
		helper.succeed();
	}

	@ModGameTest
	public void breakingDropsTheCamera(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		helper.getLevel().destroyBlock(helper.absolutePos(TRIPOD), true);
		helper.succeedWhen(() -> {
			helper.assertItemEntityPresent(ModItems.CAMERA);
			helper.assertItemEntityPresent(ModItems.TRIPOD);
		});
	}

	@ModGameTest
	public void shotLooksThroughToTheTripodsCamera(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer player = playerAt(helper, 1.5, 0);
		ItemStack held = loadedCamera();
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.assertTrue(TripodService.tryClaim(player, tripod), "looking through it");

		UUID id = ServerShotHandler.complete(player, ShotGameTest.pixels(), Optional.of(helper.absolutePos(TRIPOD))).orElseThrow();
		helper.assertValueEqual(CameraItem.loadedFilm(tripod.camera()).orElseThrow().frames(), List.of(id), "frame on the tripod's roll");
		helper.assertTrue(CameraItem.loadedFilm(held).orElseThrow().isEmpty(), "the camera in hand is untouched");
		helper.succeed();
	}

	/** One player looks through a tripod at a time; the next may once the first steps away. */
	@ModGameTest
	public void oneViewerAtATime(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer alice = playerAt(helper, 1.5, 0);
		ServerPlayer bob = playerAt(helper, -1.5, 0);
		BlockPos abs = helper.absolutePos(TRIPOD);

		helper.assertTrue(TripodService.tryClaim(alice, tripod), "Alice looks through it");
		helper.assertFalse(TripodService.tryClaim(bob, tripod), "Bob has to wait");
		helper.assertTrue(ServerShotHandler.complete(bob, ShotGameTest.pixels(), Optional.of(abs)).isEmpty(), "Bob can't shoot through it");
		helper.assertTrue(TripodService.nearbyTripod(bob, abs).isEmpty(), "nor aim it or start its timer");
		helper.assertTrue(ServerShotHandler.complete(alice, ShotGameTest.pixels(), Optional.of(abs)).isPresent(), "Alice can");

		TripodService.release(alice, abs);
		helper.assertTrue(TripodService.tryClaim(bob, tripod), "Bob's turn once Alice steps away");
		helper.assertFalse(TripodService.tryClaim(alice, tripod), "and now Alice waits");
		helper.succeed();
	}

	/** A viewer who walks off (or loses the camera) no longer holds the tripod. */
	@ModGameTest
	public void viewerWhoWalksOffLetsGo(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer alice = playerAt(helper, 1.5, 0);
		ServerPlayer bob = playerAt(helper, -1.5, 0);
		helper.assertTrue(TripodService.tryClaim(alice, tripod), "Alice looks through it");
		Vec3 far = Vec3.atBottomCenterOf(helper.absolutePos(TRIPOD)).add(30, 0, 0);
		alice.snapTo(far.x, far.y, far.z, 0.0F, 0.0F);
		helper.assertTrue(TripodService.tryClaim(bob, tripod), "Alice walked off, so Bob may");
		helper.succeed();
	}

	@ModGameTest
	public void tripodShotRefusedFromFarAway(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer player = playerAt(helper, 30, 0);
		helper.assertTrue(ServerShotHandler.complete(player, ShotGameTest.pixels(), Optional.of(helper.absolutePos(TRIPOD))).isEmpty(),
			"too far to be looking through it");
		helper.assertTrue(CameraItem.loadedFilm(tripod.camera()).orElseThrow().isEmpty(), "nothing recorded");
		helper.succeed();
	}

	/** A self-timer lets the player who set it shoot once from where they stand, as long as they're within 48 blocks. */
	@ModGameTest
	public void selfTimerAllowsOneShotFromAway(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer player = playerAt(helper, 20, 0);
		BlockPos abs = helper.absolutePos(TRIPOD);

		tripod.startTimer(player.getUUID());
		for (int i = 0; i < filmcamera.tripod.SelfTimer.DURATION_TICKS && tripod.timerRunning(); i++) {
			TripodBlockEntity.serverTick(helper.getLevel(), abs, tripod.getBlockState(), tripod);
		}
		helper.assertFalse(tripod.timerRunning(), "timer ran out");
		helper.assertTrue(TripodService.usableTripod(player, abs).isPresent(), "permission given");

		helper.assertTrue(ServerShotHandler.complete(player, ShotGameTest.pixels(), Optional.of(abs)).isPresent(), "first shot");
		helper.assertTrue(ServerShotHandler.complete(player, ShotGameTest.pixels(), Optional.of(abs)).isEmpty(), "only one");
		helper.assertValueEqual(CameraItem.loadedFilm(tripod.camera()).orElseThrow().frames().size(), 1, "one frame");
		helper.succeed();
	}

	@ModGameTest
	public void selfTimerCancelledByUsingTheTripod(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setCamera(loadedCamera());
		ServerPlayer player = playerAt(helper, 1.5, 0);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		tripod.startTimer(player.getUUID());
		use(helper, player);
		helper.assertFalse(tripod.timerRunning(), "timer stopped");
		helper.succeed();
	}

	@ModGameTest
	public void timerFlashLightsAboveTheTripod(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		ItemStack camera = loadedCamera();
		camera.set(ModComponents.FLASH, new AttachedFlash(2, FlashMode.ON));
		tripod.setCamera(camera);
		ServerPlayer player = playerAt(helper, 3, 0);
		TripodService.timerDone(helper.getLevel(), tripod, player.getUUID());
		helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(TRIPOD).above()).is(Blocks.LIGHT), "light over the tripod");
		helper.assertValueEqual(CameraItem.flash(tripod.camera()).orElseThrow().charges(), 1, "charge used");
		helper.succeed();
	}

	@ModGameTest
	public void aimIsSavedAndKeptInRange(GameTestHelper helper) {
		TripodBlockEntity tripod = tripod(helper);
		tripod.setAim(370.0F, 120.0F, 36);
		helper.assertValueEqual(tripod.yaw(), 10.0F, "yaw wrapped");
		helper.assertValueEqual(tripod.pitch(), 90.0F, "pitch clamped");
		helper.assertValueEqual(tripod.focalMm(), 35, "nearest lens stop");
		helper.succeed();
	}
}
