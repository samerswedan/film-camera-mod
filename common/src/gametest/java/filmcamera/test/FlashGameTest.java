package filmcamera.test;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import filmcamera.camera.CameraSlot;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashMode;
import filmcamera.flash.ServerFlash;
import filmcamera.item.CameraItem;
import filmcamera.item.FlashItem;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class FlashGameTest {
	static ItemStack flash(int charges) {
		ItemStack flash = new ItemStack(ModItems.FLASH);
		flash.set(ModComponents.FLASH_CHARGE, charges);
		return flash;
	}

	static ItemStack cameraWithFlash(int charges, FlashMode mode) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		camera.set(ModComponents.FLASH, new AttachedFlash(charges, mode));
		return camera;
	}

	/** Clicks {@code carried} onto {@code target} in an inventory slot, as a left (or right) click does. Returns what is carried after. */
	static ItemStack click(ItemStack target, ItemStack carried, ClickAction action, ServerPlayer player) {
		ItemStack[] cursor = {carried};
		target.getItem().overrideOtherStackedOnMe(target, carried, new Slot(new SimpleContainer(1), 0, 0, 0), action, player,
			SlotAccess.of(() -> cursor[0], stack -> cursor[0] = stack));
		return cursor[0];
	}

	@ModGameTest
	public void fittingAndRemovingKeepsTheCharge(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack left = click(camera, flash(12), ClickAction.PRIMARY, player);
		// With no film in, a right-click takes the flash off.
		helper.assertTrue(left.isEmpty(), "flash used up");
		helper.assertValueEqual(CameraItem.flash(camera).orElseThrow(), new AttachedFlash(12, FlashMode.AUTO), "fitted on auto");

		ItemStack back = click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player);
		helper.assertTrue(back.is(ModItems.FLASH), "flash back");
		helper.assertValueEqual(FlashItem.charges(back), 12, "charge kept");
		helper.assertTrue(CameraItem.flash(camera).isEmpty(), "camera has no flash");
		helper.succeed();
	}

	/** A plain right-click takes a fresh roll out before the flash. */
	@ModGameTest
	public void plainRightClickTakesAFreshRollBeforeTheFlash(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithFlash(4, FlashMode.ON);
		ItemStack first = click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player);
		helper.assertTrue(first.is(ModItems.COLOR_FILM_ROLL), "film first");
		helper.assertTrue(CameraItem.flash(camera).isPresent(), "flash still on");
		ItemStack second = click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player);
		helper.assertTrue(second.is(ModItems.FLASH), "then the flash");
		helper.succeed();
	}

	static ItemStack cameraWithStartedRoll(int frames) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		FilmRollContents film = FilmRollContents.empty(FilmType.COLOR, 16);
		for (int i = 0; i < frames; i++) {
			film = film.withFrame(UUID.randomUUID());
		}
		camera.set(ModComponents.LOADED_FILM, film);
		return camera;
	}

	/** A plain right-click never opens the camera on a partly shot roll: the flash comes off, then nothing. */
	@ModGameTest
	public void plainRightClickLeavesAStartedRoll(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithStartedRoll(1);
		camera.set(ModComponents.FLASH, new AttachedFlash(4, FlashMode.ON));
		helper.assertTrue(click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player).is(ModItems.FLASH), "flash first");
		helper.assertTrue(click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player).isEmpty(), "then nothing");
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElseThrow().frames().size(), 1, "roll still in");
		helper.succeed();
	}

	@ModGameTest
	public void highlightedStartedRollComesOutExposed(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithStartedRoll(3);
		FilmRollContents film = CameraItem.loadedFilm(camera).orElseThrow();
		CameraItem.setHighlight(camera, Optional.of(CameraSlot.FILM));
		ItemStack out = click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player);
		helper.assertTrue(out.is(ModItems.EXPOSED_COLOR_FILM_ROLL), "exposed roll");
		helper.assertValueEqual(out.get(ModComponents.FILM_ROLL), film, "frames kept");
		helper.assertTrue(camera.get(ModComponents.CAMERA_HIGHLIGHT) == null, "highlight cleared");
		helper.succeed();
	}

	@ModGameTest
	public void highlightOnEmptySlotIsIgnored(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithStartedRoll(2);
		camera.set(ModComponents.CAMERA_HIGHLIGHT, CameraSlot.FLASH.id());
		helper.assertTrue(CameraItem.highlight(camera).isEmpty(), "no flash to highlight");
		helper.assertTrue(click(camera, ItemStack.EMPTY, ClickAction.SECONDARY, player).isEmpty(), "nothing comes out");
		helper.assertTrue(CameraItem.loadedFilm(camera).isPresent(), "roll still in");
		helper.succeed();
	}

	@ModGameTest
	public void refusedCameraItemsDontSwap(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack loaded = cameraWithFlash(29, FlashMode.AUTO);
		ItemStack exposed = new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL);
		helper.assertTrue(handled(loaded, exposed, ClickAction.PRIMARY, player), "exposed roll claimed");
		helper.assertValueEqual(click(loaded, exposed, ClickAction.PRIMARY, player), exposed, "exposed roll stays on the cursor");
		ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST, 5);
		helper.assertTrue(handled(loaded, dust, ClickAction.PRIMARY, player), "dust claimed");
		helper.assertValueEqual(dust.getCount(), 5, "full flash takes no dust");
		helper.assertValueEqual(CameraItem.flash(loaded).orElseThrow().charges(), 29, "charge unchanged");
		ItemStack plain = new ItemStack(ModItems.CAMERA);
		ItemStack moreDust = new ItemStack(Items.GLOWSTONE_DUST, 3);
		helper.assertTrue(handled(plain, moreDust, ClickAction.PRIMARY, player), "dust claimed without flash");
		helper.assertValueEqual(moreDust.getCount(), 3, "no flash, no dust used");
		helper.succeed();
	}

	@ModGameTest
	public void unrelatedItemsStillSwap(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithFlash(4, FlashMode.ON);
		helper.assertFalse(handled(camera, new ItemStack(Items.STICK), ClickAction.PRIMARY, player), "stick onto camera swaps");
		helper.assertFalse(clickWith(camera, new ItemStack(Items.STICK), ClickAction.PRIMARY, player), "camera onto stick swaps");
		helper.succeed();
	}

	@ModGameTest
	public void carriedCameraTakesFromSlots(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack rolls = new ItemStack(ModItems.BW_FILM_ROLL, 3);
		helper.assertTrue(clickWith(camera, rolls, ClickAction.PRIMARY, player), "roll claimed");
		helper.assertValueEqual(rolls.getCount(), 2, "one roll taken");
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElseThrow().type(), FilmType.BLACK_AND_WHITE, "B&W loaded");
		ItemStack flash = flash(8);
		helper.assertTrue(clickWith(camera, flash, ClickAction.PRIMARY, player), "flash claimed");
		helper.assertTrue(flash.isEmpty(), "flash taken");
		helper.assertValueEqual(CameraItem.flash(camera).orElseThrow().charges(), 8, "charge carried");
		ItemStack dust = new ItemStack(Items.GLOWSTONE_DUST, 64);
		helper.assertTrue(clickWith(camera, dust, ClickAction.PRIMARY, player), "dust claimed");
		helper.assertValueEqual(dust.getCount(), 58, "six dust used");
		helper.assertValueEqual(CameraItem.flash(camera).orElseThrow().charges(), 32, "full");
		helper.succeed();
	}

	@ModGameTest
	public void lockedSlotChangesNothing(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithStartedRoll(0);
		Slot locked = new Slot(new SimpleContainer(1), 0, 0, 0) {
			@Override
			public boolean allowModification(Player p) {
				return false;
			}
		};
		ItemStack[] cursor = {new ItemStack(ModItems.FLASH)};
		SlotAccess access = SlotAccess.of(() -> cursor[0], stack -> cursor[0] = stack);
		camera.getItem().overrideOtherStackedOnMe(camera, cursor[0], locked, ClickAction.PRIMARY, player, access);
		helper.assertTrue(CameraItem.flash(camera).isEmpty(), "no flash fitted");
		cursor[0] = ItemStack.EMPTY;
		camera.getItem().overrideOtherStackedOnMe(camera, cursor[0], locked, ClickAction.SECONDARY, player, access);
		helper.assertTrue(cursor[0].isEmpty() && CameraItem.loadedFilm(camera).isPresent(), "roll stays in");
		helper.succeed();
	}

	static boolean handled(ItemStack target, ItemStack carried, ClickAction action, ServerPlayer player) {
		ItemStack[] cursor = {carried};
		return target.getItem().overrideOtherStackedOnMe(target, carried, new Slot(new SimpleContainer(1), 0, 0, 0), action, player,
			SlotAccess.of(() -> cursor[0], stack -> cursor[0] = stack));
	}

	/** Clicks the carried {@code camera} onto {@code inSlot} in an inventory slot. Returns whether the camera claimed the click. */
	static boolean clickWith(ItemStack camera, ItemStack inSlot, ClickAction action, ServerPlayer player) {
		SimpleContainer container = new SimpleContainer(1);
		container.setItem(0, inSlot);
		return camera.getItem().overrideStackedOnOther(camera, new Slot(container, 0, 0, 0), action, player);
	}

	@ModGameTest
	public void secondFlashIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = cameraWithFlash(4, FlashMode.ON);
		ItemStack left = click(camera, flash(20), ClickAction.PRIMARY, player);
		helper.assertTrue(left.is(ModItems.FLASH), "second flash stays on the cursor");
		helper.assertValueEqual(CameraItem.flash(camera).orElseThrow().charges(), 4, "first flash unchanged");
		helper.succeed();
	}

	@ModGameTest
	public void glowstoneChargesALooseFlashOrAFittedOne(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack loose = flash(26);
		ItemStack dust = click(loose, new ItemStack(Items.GLOWSTONE_DUST, 5), ClickAction.PRIMARY, player);
		helper.assertValueEqual(FlashItem.charges(loose), 30, "one dust fits");
		helper.assertValueEqual(dust.getCount(), 4, "the rest kept");

		ItemStack camera = cameraWithFlash(0, FlashMode.AUTO);
		dust = click(camera, new ItemStack(Items.GLOWSTONE_DUST, 64), ClickAction.PRIMARY, player);
		helper.assertValueEqual(CameraItem.flash(camera).orElseThrow().charges(), 32, "charged to full");
		helper.assertValueEqual(dust.getCount(), 56, "eight dust used");

		ItemStack plain = new ItemStack(ModItems.CAMERA);
		dust = click(plain, new ItemStack(Items.GLOWSTONE_DUST, 3), ClickAction.PRIMARY, player);
		helper.assertValueEqual(dust.getCount(), 3, "no flash, no dust used");
		helper.succeed();
	}

	private static ServerPlayer playerAt(GameTestHelper helper, BlockPos relative) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(relative));
		player.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
		return player;
	}

	@ModGameTest
	public void flashLightsTheEyeBlockForAMomentAndUsesACharge(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(3, FlashMode.ON));

		BlockPos light = ServerFlash.fireForShot(player, Optional.empty()).get(0);
		helper.assertTrue(helper.getLevel().getBlockState(light).is(Blocks.LIGHT), "light placed");
		helper.assertValueEqual(light, BlockPos.containing(player.getEyePosition()), "at the eye");
		helper.assertValueEqual(CameraItem.flash(player.getMainHandItem()).orElseThrow().charges(), 2, "one charge used");
		helper.assertTrue(ServerFlash.fireForShot(player, Optional.empty()).isEmpty(), "one light at a time");

		helper.runAfterDelay(ServerFlash.LIGHT_TICKS + 2, () -> {
			helper.assertTrue(helper.getLevel().getBlockState(light).isAir(), "light gone again");
			helper.succeed();
		});
	}

	@ModGameTest
	public void flashWithoutChargeOrSwitchedOffDoesNothing(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(0, FlashMode.ON));
		helper.assertTrue(ServerFlash.fireForShot(player, Optional.empty()).isEmpty(), "empty flash");
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(5, FlashMode.OFF));
		helper.assertTrue(ServerFlash.fireForShot(player, Optional.empty()).isEmpty(), "flash off");
		helper.assertValueEqual(CameraItem.flash(player.getMainHandItem()).orElseThrow().charges(), 5, "no charge used");
		helper.succeed();
	}

	/** With no free block at the eye or in front of the lens, the flash doesn't fire and keeps its charge. */
	@ModGameTest
	public void flashNeedsRoomForItsLight(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(5, FlashMode.ON));
		BlockPos eye = BlockPos.containing(player.getEyePosition());
		BlockPos front = BlockPos.containing(player.getEyePosition().add(player.getLookAngle()));
		helper.getLevel().setBlockAndUpdate(eye, Blocks.GLASS.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(front, Blocks.GLASS.defaultBlockState());
		helper.assertTrue(ServerFlash.fireForShot(player, Optional.empty()).isEmpty(), "nowhere for the light");
		helper.assertValueEqual(CameraItem.flash(player.getMainHandItem()).orElseThrow().charges(), 5, "no charge used");
		helper.succeed();
	}

	@ModGameTest
	public void flashInWaterIsWaterlogged(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(5, FlashMode.ON));
		BlockPos eye = BlockPos.containing(player.getEyePosition());
		helper.getLevel().setBlockAndUpdate(eye, Blocks.WATER.defaultBlockState());
		BlockPos light = ServerFlash.fireForShot(player, Optional.empty()).get(0);
		helper.assertTrue(helper.getLevel().getBlockState(light).getFluidState().isSource(), "still water there");
		helper.runAfterDelay(ServerFlash.LIGHT_TICKS + 2, () -> {
			helper.assertTrue(helper.getLevel().getBlockState(eye).is(Blocks.WATER), "water put back");
			helper.succeed();
		});
	}

	/** The flash lights what the lens points at, not only the camera: a light in front of the wall it faces. */
	@ModGameTest
	public void flashLightsTheWayToTheSubject(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(3, 1, 0));
		// Facing south (+Z), toward a wall 7 blocks away at the far side of the structure.
		Vec3 at = player.position();
		player.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
		BlockPos wall = helper.absolutePos(new BlockPos(3, 2, 7));
		helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
		player.setItemInHand(InteractionHand.MAIN_HAND, cameraWithFlash(3, FlashMode.ON));

		java.util.List<BlockPos> lights = ServerFlash.fireForShot(player, Optional.empty());
		helper.assertValueEqual(lights.get(0), BlockPos.containing(player.getEyePosition()), "first at the eye");
		helper.assertTrue(lights.contains(wall.north()), "one in front of the wall: " + lights);
		for (BlockPos light : lights) {
			helper.assertTrue(helper.getLevel().getBlockState(light).is(Blocks.LIGHT), "light at " + light);
		}
		helper.assertValueEqual(CameraItem.flash(player.getMainHandItem()).orElseThrow().charges(), 2, "still one charge for all of them");
		helper.runAfterDelay(ServerFlash.LIGHT_TICKS + 2, () -> {
			for (BlockPos light : lights) {
				helper.assertTrue(helper.getLevel().getBlockState(light).isAir(), "gone again at " + light);
			}
			helper.succeed();
		});
	}
}
