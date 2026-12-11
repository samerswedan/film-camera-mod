package filmcamera.test.client;

import java.util.UUID;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.photo.PrintDevelopment;
import filmcamera.print.DarkroomMenu;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * v1.1 playtest fixes, screenshotted (v11_*): the darkroom with no film, the camera on its way up, the
 * opaque viewfinder, the shutter blink, the third-person pose, and a print held like a map while it
 * develops in and once it has.
 */
public class PlaytestFixesClientGameTest implements FabricClientGameTest {
	private static final BlockPos TABLE = new BlockPos(0, -60, -3);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		UUID photoId = UUID.randomUUID();
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			var server = sp.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set 6000");
			server.runCommand("fill -3 -60 -8 3 -55 -8 minecraft:red_wool");
			server.runCommand("tp @a 0 -60 0 180 0");
			sp.getConnection().waitForChunksRender();

			// --- Darkroom with only paper: no arrows on top of the hint ---
			server.runOnServer(s -> {
				var level = s.overworld();
				level.setBlockAndUpdate(TABLE, ModBlocks.DARKROOM_TABLE.defaultBlockState());
				DarkroomTableBlockEntity table = (DarkroomTableBlockEntity) level.getBlockEntity(TABLE);
				table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 8));
				player(s).openMenu(table);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("v11_darkroom_no_film");
			ctx.setScreen(() -> null);
			server.runOnServer(s -> s.overworld().removeBlock(TABLE, false));

			// --- Photo and album icons next to vanilla's book and quill and map ---
			server.runOnServer(s -> {
				var inventory = player(s).getInventory();
				inventory.setItem(1, new ItemStack(ModItems.PHOTO));
				inventory.setItem(2, new ItemStack(ModItems.ALBUM));
				inventory.setItem(3, new ItemStack(Items.WRITABLE_BOOK));
				inventory.setItem(4, new ItemStack(Items.FILLED_MAP));
				inventory.setItem(5, new ItemStack(Items.BOOK));
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("v11_item_icons");

			// --- Raising the camera ---
			server.runOnServer(s -> hand(s, loadedCamera()));
			ctx.waitTicks(10);
			ctx.takeScreenshot("v11_camera_lowered");
			// Held but not raised, seen from outside: the lens should face where the player looks.
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(5);
			ctx.takeScreenshot("v11_camera_lowered_third_person_front");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(5);
			ctx.takeScreenshot("v11_camera_lowered_third_person_back");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			ctx.waitTicks(5);
			for (int percent : new int[] {25, 50, 75, 90}) {
				long into = filmcamera.camera.CameraState.RAISE_MILLIS * percent / 100;
				ctx.runOnClient(mc -> CameraInput.STATE.raise(CameraInput.now() - into));
				ctx.takeScreenshot("v11_camera_raise_" + percent);
				ctx.runOnClient(mc -> CameraInput.STATE.lower(CameraInput.now() - 10_000));
				ctx.waitTicks(5);
			}
			// A quick click does not leave the camera up: it is raised only while right-click is held.
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(5);
			check(!ctx.computeOnClient(mc -> CameraInput.STATE.raised), "a click alone does not keep the camera raised");
			ctx.getInput().holdKey(o -> o.keyUse);
			check(ctx.computeOnClient(mc -> mc.player.getCurrentSwing() == null), "raising the camera doesn't swing the arm");
			ctx.waitTicks(1);
			check(ctx.computeOnClient(PlaytestFixesClientGameTest::mainHandHeight) > 0.99F,
				"raising the camera doesn't drop it for vanilla's re-equip bob");
			ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
			ctx.waitTicks(5);
			ctx.takeScreenshot("v11_viewfinder_opaque");

			// --- At the eye, the camera slows you to a careful walk (not the spyglass's crawl), and you can't sprint ---
			double startZ = ctx.computeOnClient(mc -> mc.player.getZ());
			ctx.getInput().holdKey(o -> o.keySprint);
			ctx.getInput().holdKey(o -> o.keyUp);
			ctx.waitTicks(20);
			double walked = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - startZ);
			check(!ctx.computeOnClient(mc -> mc.player.isSprinting()), "no sprinting with the camera at the eye");
			ctx.getInput().releaseKey(o -> o.keyUp);
			ctx.getInput().releaseKey(o -> o.keySprint);
			check(walked > 1.5 && walked < 3.2, "the raised camera slows you to about half walking speed (walked " + walked + " blocks in 20 ticks)");
			server.runCommand("tp @a 0 -60 0 180 0");
			ctx.waitTicks(5);

			// --- Shutter blink (drawn just after the capture) ---
			ctx.runOnClient(mc -> CameraInput.STATE.shotTaken(CameraInput.now() - 10));
			ctx.takeScreenshot("v11_shutter_blink");
			ctx.waitTicks(20);

			// --- Seen from outside ---
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(10);
			ctx.takeScreenshot("v11_third_person_raised");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			ctx.getInput().releaseKey(o -> o.keyUse);
			ctx.waitTicks(10);
			check(!ctx.computeOnClient(mc -> CameraInput.STATE.raised), "lowered again");

			// --- A fresh print, held like a map, develops in; a finished copy of it framed on the wall stays whole ---
			server.runOnServer(s -> {
				PhotoStore store = ServerPhotos.get(s);
				store.saveRaw(photoId, PhotoViewClientGameTest.testCard());
				store.develop(photoId, FilmLook.BLACK_AND_WHITE);
				ItemStack framed = new ItemStack(ModItems.PHOTO);
				framed.set(ModComponents.PHOTO, new PhotoData(photoId, FilmType.BLACK_AND_WHITE));
				ItemFrame frame = new ItemFrame(s.overworld(), new BlockPos(0, -59, -7), Direction.SOUTH);
				frame.setItem(framed, false);
				s.overworld().addFreshEntity(frame);
			});
			ctx.waitTicks(20);
			server.runOnServer(s -> {
				ItemStack print = new ItemStack(ModItems.PHOTO);
				print.set(ModComponents.PHOTO, new PhotoData(photoId, FilmType.BLACK_AND_WHITE));
				print.set(ModComponents.UNDEVELOPED, Unit.INSTANCE);
				hand(s, print);
			});
			ctx.runOnClient(mc -> mc.player.setXRot(40));
			ctx.waitTicks(3);
			ctx.takeScreenshot("v11_held_print_developing");
			ctx.waitTicks(PrintDevelopment.DEVELOP_TICKS / 2 - 3);
			ctx.takeScreenshot("v11_held_print_halfway");
			ctx.runOnClient(mc -> mc.player.setXRot(0));
			ctx.waitTicks(2);
			ctx.takeScreenshot("print_develops_alone");
			ctx.runOnClient(mc -> mc.player.setXRot(40));
			// Through the end of the fade the print stays up: its marks changing must not replay the swap animation.
			float lowest = 1.0F;
			for (int tick = 0; tick < PrintDevelopment.DEVELOP_TICKS / 2 + 5; tick++) {
				ctx.waitTicks(1);
				lowest = Math.min(lowest, ctx.computeOnClient(PlaytestFixesClientGameTest::mainHandHeight));
			}
			check(lowest > 0.99F, "the print doesn't dip out of the hand when it finishes developing (lowest " + lowest + ")");
			check(server.computeOnServer(s -> !player(s).getMainHandItem().has(ModComponents.DEVELOPING)
				&& !player(s).getMainHandItem().has(ModComponents.UNDEVELOPED)), "the held print has developed");
			ctx.takeScreenshot("v11_held_print_two_hands");
			server.runOnServer(s -> player(s).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH)));
			ctx.runOnClient(mc -> mc.player.setXRot(0));
			ctx.waitTicks(10);
			ctx.takeScreenshot("v11_held_print_one_hand");

			// --- Right-click closes the full view of a print ---
			ctx.setScreen(() -> new PhotoScreen(photoId));
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitFor(mc -> mc.gui.screen() == null, 20);

			// --- Film items next to vanilla's spyglass, map and compass ---
			server.runOnServer(s -> {
				var inventory = player(s).getInventory();
				inventory.clearContent();
				ItemStack[] row = {new ItemStack(Items.SPYGLASS), new ItemStack(ModItems.COLOR_FILM_ROLL),
					new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL), new ItemStack(ModItems.DEVELOPED_COLOR_FILM),
					new ItemStack(ModItems.BW_FILM_ROLL), new ItemStack(ModItems.EXPOSED_BW_FILM_ROLL),
					new ItemStack(ModItems.DEVELOPED_BW_FILM), new ItemStack(Items.MAP), new ItemStack(Items.COMPASS)};
				for (int i = 0; i < row.length; i++) {
					inventory.setItem(i, row[i]);
				}
			});
			ctx.waitTicks(5);
			ctx.takeScreenshot("v11_film_items");

			// --- The table between a cartography table and a crafting table ---
			server.runOnServer(s -> {
				var level = s.overworld();
				player(s).getInventory().clearContent();
				level.setBlockAndUpdate(TABLE.west(2), net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
				level.setBlockAndUpdate(TABLE, ModBlocks.DARKROOM_TABLE.defaultBlockState());
				level.setBlockAndUpdate(TABLE.east(2), net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState());
			});
			server.runCommand("tp @a 1.5 -60 0.5 160 35");
			ctx.waitTicks(20);
			ctx.takeScreenshot("v11_darkroom_table_block");

			// --- The camera held in third person, close up: armor stands use the same held-item placement as players ---
			server.runOnServer(s -> {
				var level = s.overworld();
				for (int dx = -2; dx <= 2; dx += 2) {
					level.removeBlock(TABLE.east(dx), false);
				}
				standWithCamera(level, -0.7, -2.0, 0.0F);   // facing the player
				standWithCamera(level, 0.9, -2.0, -90.0F);  // right side towards the player
			});
			server.runCommand("tp @a 0.1 -60 0.5 180 22");
			ctx.waitTicks(20);
			ctx.takeScreenshot("v11_camera_held_closeup");
		}
	}

	private static ItemStack loadedCamera() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		return camera;
	}

	private static void standWithCamera(net.minecraft.server.level.ServerLevel level, double x, double z, float yaw) {
		var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, x, -60, z);
		stand.setYRot(yaw);
		stand.setYBodyRot(yaw);
		stand.setYHeadRot(yaw);
		stand.setShowArms(true);
		stand.setNoGravity(true);
		stand.setRightArmPose(new net.minecraft.core.Rotations(0, 0, 0));
		stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(ModItems.CAMERA));
		level.addFreshEntity(stand);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void hand(MinecraftServer server, ItemStack stack) {
		ServerPlayer player = player(server);
		player.getInventory().setSelectedSlot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	/** How far up the first-person main hand is: 1 at rest, dropping to 0 when vanilla re-equips the item. */
	private static float mainHandHeight(net.minecraft.client.Minecraft mc) {
		try {
			var handsField = net.minecraft.client.player.LocalPlayer.class.getDeclaredField("firstPersonHandsAndItems");
			handsField.setAccessible(true);
			Object hands = handsField.get(mc.player);
			var heightField = hands.getClass().getDeclaredField("mainHandHeight");
			heightField.setAccessible(true);
			return heightField.getFloat(hands);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Can't read the main hand height", e);
		}
	}


	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}
}
