package filmcamera.test.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.photo.ServerPhotos;
import filmcamera.print.DarkroomMenu;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Task 11, Steps 5-6, scripted: raise the camera with a real right-click, zoom with the wheel, shoot with
 * real left-clicks, check the counter and the raw files, try with no film, then develop, print and view
 * a B&W and a color roll. Screenshots task11_* are the record; the raw capture is copied next to them.
 */
public class ShootingClientGameTest implements FabricClientGameTest {
	private static final BlockPos BATH = new BlockPos(5, -60, 2);
	private static final BlockPos TABLE = new BlockPos(-5, -60, 2);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			var server = sp.getServer();
			for (String command : List.of(
				"gamerule send_command_feedback false", "time set 6000", "weather clear", "gamerule advance_time false",
				"fill -4 -60 -10 -2 -55 -10 minecraft:red_wool", "fill -1 -60 -10 1 -57 -10 minecraft:yellow_wool",
				"fill 2 -60 -10 4 -54 -10 minecraft:blue_wool", "fill -6 -60 -14 6 -52 -14 minecraft:white_concrete",
				"tp @a 0 -60 0 180 0")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();

			// --- B&W roll: raise, zoom, shoot three ---
			server.runOnServer(s -> hand(s, loadedCamera(FilmType.BLACK_AND_WHITE)));
			ctx.waitTicks(5);
			ctx.getInput().holdKey(o -> o.keyUse);
			ctx.waitFor(mc -> filmcamera.client.camera.CameraInput.STATE.isFullyRaised(filmcamera.client.camera.CameraInput.now()), 100);
			check(ctx.computeOnClient(mc -> filmcamera.client.camera.CameraInput.STATE.raised), "holding right-click raises the camera");
			ctx.takeScreenshot("task11_viewfinder");
			ctx.getInput().scroll(1);
			ctx.getInput().scroll(1);
			ctx.waitTicks(5);
			check(ctx.computeOnClient(mc -> filmcamera.client.camera.CameraInput.STATE.focalLengthMm() == 22), "two notches: 22 mm");
			ctx.takeScreenshot("task11_viewfinder_zoomed");
			for (int i = 0; i < 3; i++) {
				ctx.getInput().pressKey(o -> o.keyAttack);
				ctx.waitTicks(30);
			}
			int shotsLeft = ctx.computeOnClient(mc -> CameraItem.loadedFilm(mc.player.getMainHandItem()).orElseThrow().shotsLeft());
			check(shotsLeft == 13, "counter went 16 -> " + shotsLeft);
			check(server.computeOnServer(ShootingClientGameTest::rawCount) == 3, "three raw files");
			server.runOnServer(s -> copyOneRaw(s, "screenshots/task11_raw_capture.png"));

			// --- No film: message, nothing written ---
			ItemStack bwCamera = server.computeOnServer(s -> player(s).getMainHandItem().copy());
			server.runOnServer(s -> hand(s, new ItemStack(ModItems.CAMERA)));
			ctx.waitTicks(30);
			check(ctx.computeOnClient(mc -> filmcamera.client.camera.CameraInput.STATE.raised), "still raised with an empty camera");
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(5);
			ctx.takeScreenshot("task11_no_film");
			check(server.computeOnServer(ShootingClientGameTest::rawCount) == 3, "no film writes nothing");
			ctx.getInput().releaseKey(o -> o.keyUse);

			// --- Develop in a sulfur bath, print, view ---
			developPrintAndView(ctx, server, bwCamera, "bw");

			// --- Color roll: one shot, sulfur + cinnabar bath ---
			server.runOnServer(s -> hand(s, loadedCamera(FilmType.COLOR)));
			ctx.waitTicks(5);
			ctx.getInput().holdKey(o -> o.keyUse);
			ctx.waitFor(mc -> filmcamera.client.camera.CameraInput.STATE.isFullyRaised(filmcamera.client.camera.CameraInput.now()), 100);
			check(ctx.computeOnClient(mc -> filmcamera.client.camera.CameraInput.STATE.focalLengthMm() == 22), "the lens keeps its setting when lowered");
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(30);
			ctx.getInput().releaseKey(o -> o.keyUse);
			ItemStack colorCamera = server.computeOnServer(s -> player(s).getMainHandItem().copy());
			check(CameraItem.loadedFilm(colorCamera).orElseThrow().frames().size() == 1, "color shot recorded");
			developPrintAndView(ctx, server, colorCamera, "color");
		}
	}

	private static void developPrintAndView(ClientGameTestContext ctx, TestServerContext server, ItemStack camera, String label) {
		server.runOnServer(s -> {
			ServerPlayer player = player(s);
			var level = s.overworld();
			level.setBlockAndUpdate(BATH, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
			use(player, new ItemStack(Items.SULFUR));
			if (label.equals("color")) {
				use(player, new ItemStack(Items.CINNABAR));
			}
			use(player, CameraItem.unloadFilm(camera.copy()));
			ItemStack developed = player.getMainHandItem().copy();
			level.setBlockAndUpdate(TABLE, Blocks.AIR.defaultBlockState());
			level.removeBlockEntity(TABLE);
			level.setBlockAndUpdate(TABLE, ModBlocks.DARKROOM_TABLE.defaultBlockState());
			DarkroomTableBlockEntity table = (DarkroomTableBlockEntity) level.getBlockEntity(TABLE);
			table.setItem(DarkroomMenu.FILM_SLOT, developed);
			table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 4));
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			player.openMenu(table);
			if (player.containerMenu instanceof DarkroomMenu menu) {
				// Take one print, as a player would, and put it in the first inventory slot.
				menu.broadcastChanges();
				menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
				menu.clicked(3, 0, ContainerInput.PICKUP, player);
			}
		});
		ctx.waitTicks(60);
		ctx.takeScreenshot("task11_" + label + "_darkroom");
		ctx.setScreen(() -> null);
		ItemStack print = server.computeOnServer(s -> {
			for (ItemStack stack : player(s).getInventory()) {
				if (stack.is(ModItems.PHOTO)) {
					return stack.copy();
				}
			}
			return ItemStack.EMPTY;
		});
		check(server.computeOnServer(s -> ((DarkroomTableBlockEntity) s.overworld().getBlockEntity(TABLE)).getItem(DarkroomMenu.PAPER_SLOT).getCount()) == 3,
			label + " print used one paper");
		check(print.is(ModItems.PHOTO), label + " print made");
		server.runOnServer(s -> hand(s, print.copy()));
		ctx.waitTicks(5);
		ctx.getInput().pressKey(o -> o.keyUse);
		ctx.waitFor(mc -> mc.gui.screen() instanceof PhotoScreen, 40);
		ctx.waitTicks(20);
		ctx.takeScreenshot("task11_" + label + "_print_view");
		ctx.setScreen(() -> null);
	}

	private static void use(ServerPlayer player, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(BATH), Direction.UP, BATH, false));
	}

	private static ItemStack loadedCamera(FilmType type) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(type, 16));
		return camera;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void hand(MinecraftServer server, ItemStack stack) {
		ServerPlayer player = player(server);
		player.getInventory().setSelectedSlot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static long rawCount(MinecraftServer server) {
		try {
			return rawCountOrThrow(server);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static long rawCountOrThrow(MinecraftServer server) throws IOException {
		Path raw = ServerPhotos.root(server).resolve("raw");
		if (!Files.isDirectory(raw)) {
			return 0;
		}
		try (Stream<Path> files = Files.list(raw)) {
			return files.filter(p -> p.toString().endsWith(".png")).count();
		}
	}

	private static void copyOneRaw(MinecraftServer server, String target) {
		try (Stream<Path> files = Files.list(ServerPhotos.root(server).resolve("raw"))) {
			Path first = files.findFirst().orElseThrow();
			Files.createDirectories(Path.of(target).getParent());
			Files.copy(first, Path.of(target), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}
}
