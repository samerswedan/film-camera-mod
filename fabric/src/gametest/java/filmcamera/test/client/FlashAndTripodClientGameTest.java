package filmcamera.test.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.block.TripodBlockEntity;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.tripod.TripodView;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashMode;
import filmcamera.item.CameraItem;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.tripod.TripodService;

/**
 * The flash and the tripod, played through: a shot in a dark room with the flash off and on (the flash's must come out
 * brighter), the flash mode key, then a tripod: the camera on it, looking through it, a shot, leaving, and a self-timer
 * shot with the player standing in front of the lens. Screenshots flash_tripod_* and the raw captures are the record.
 */
public class FlashAndTripodClientGameTest implements FabricClientGameTest {
	private static final BlockPos TRIPOD = new BlockPos(20, -60, 0);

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
				"gamerule send_command_feedback false", "difficulty peaceful", "time set 18000", "weather clear", "gamerule advance_time false",
				// A closed stone room, dark at midnight, with coloured wool on the far wall.
				"fill -6 -61 -12 6 -54 3 minecraft:stone hollow",
				"fill -3 -60 -11 -1 -57 -11 minecraft:red_wool", "fill 0 -60 -11 2 -56 -11 minecraft:yellow_wool",
				"fill 3 -60 -11 5 -58 -11 minecraft:blue_wool",
				"tp @a 0 -60 0 180 0")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();

			// --- Flash off, then on, in the dark room ---
			server.runOnServer(s -> hand(s, camera(FlashMode.OFF, 8)));
			UUID dark = shootInHand(ctx, server);
			server.runOnServer(s -> hand(s, camera(FlashMode.ON, 8)));
			UUID lit = shootInHand(ctx, server, "flash_tripod_flash_viewfinder");
			double darkLuma = luma(server, dark, "screenshots/flash_tripod_raw_flash_off.png");
			double litLuma = luma(server, lit, "screenshots/flash_tripod_raw_flash_on.png");
			check(litLuma > darkLuma + 40, "the flash shot is much brighter: " + darkLuma + " -> " + litLuma);
			int charges = server.computeOnServer(s -> CameraItem.flash(player(s).getMainHandItem()).orElseThrow().charges());
			check(charges == 7, "one flash used: " + charges);

			// --- A dead flash says so, and the shot still goes ahead ---
			server.runOnServer(s -> hand(s, camera(FlashMode.ON, 0)));
			shootInHand(ctx, server);
			String overlay = ctx.computeOnClient(mc -> overlayKey(mc.gui.hud));
			check("filmcamera.flash.out_of_power".equals(overlay), "dead flash message: " + overlay);

			// --- The flash mode key ---
			ctx.getInput().pressKey(CameraInput.FLASH_MODE_KEY);
			ctx.waitTicks(5);
			FlashMode mode = server.computeOnServer(s -> CameraItem.flash(player(s).getMainHandItem()).orElseThrow().mode());
			check(mode == FlashMode.OFF, "on -> off: " + mode);

			// --- How the camera looks in hand, with a flash and without, in daylight ---
			server.runCommand("time set 6000");
			server.runCommand("tp @a 30 -60 30 180 0");
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			ctx.takeScreenshot("flash_tripod_held_flash");
			server.runOnServer(s -> hand(s, camera(FlashMode.OFF, 0).copy()));
			server.runOnServer(s -> player(s).getMainHandItem().remove(ModComponents.FLASH));
			ctx.waitTicks(20);
			ctx.takeScreenshot("flash_tripod_held_plain");

			// --- The tripod, in daylight ---
			for (String command : List.of("time set 6000", "fill 17 -60 -8 23 -56 -8 minecraft:lime_wool",
				"fill 19 -60 -8 21 -58 -8 minecraft:magenta_wool", "tp @a 21.5 -60 2.5 150 20")) {
				server.runCommand(command);
			}
			server.runOnServer(s -> {
				s.overworld().setBlockAndUpdate(TRIPOD, ModBlocks.TRIPOD.defaultBlockState());
				TripodBlockEntity tripod = tripod(s);
				ItemStack camera = camera(FlashMode.OFF, 0);
				tripod.setCamera(camera);
				tripod.setAim(180.0F, 0.0F, 35);
				hand(s, ItemStack.EMPTY);
			});
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_tripod");
			// From the side, close up: the flash on the camera has no see-through faces.
			server.runCommand("tp @a 21.6 -60 0.5 90 25");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_tripod_side");
			server.runCommand("tp @a 20.5 -60 -1.4 0 25");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_tripod_front");
			server.runCommand("tp @a 19.4 -60 0.5 270 25");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_tripod_other_side");
			// An empty tripod, and one in the hotbar, to see the block and its icon on their own.
			server.runOnServer(s -> {
				s.overworld().setBlockAndUpdate(TRIPOD.east(3), ModBlocks.TRIPOD.defaultBlockState());
				hand(s, new ItemStack(ModItems.TRIPOD));
			});
			server.runCommand("tp @a 24.5 -60 2.2 160 25");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_empty_tripod");
			server.runCommand("tp @a 23.5 -58.4 1.2 180 72");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_empty_tripod_above");
			server.runOnServer(s -> hand(s, ItemStack.EMPTY));
			server.runCommand("tp @a 21.5 -60 2.5 150 20");
			ctx.waitTicks(5);

			server.runOnServer(s -> TripodService.startViewing(player(s), tripod(s)));
			ctx.waitFor(mc -> TripodView.isViewing() && CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
			check(ctx.computeOnClient(mc -> CameraInput.STATE.focalLengthMm() == 35), "the tripod's lens is handed over");
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_looking_through");
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(30);
			check(server.computeOnServer(s -> frames(s).size()) == 1, "the shot is on the tripod's roll");
			ctx.getInput().holdKeyFor(o -> o.keyShift, 5);
			ctx.waitTicks(5);
			check(!ctx.computeOnClient(mc -> TripodView.isViewing()), "sneaking leaves the view");

			// --- Looking through, the player isn't drawn, even with the tripod turned to where they stand ---
			server.runOnServer(s -> tripod(s).setAim(-26.6F, 15.0F, 35));
			server.runOnServer(s -> TripodService.startViewing(player(s), tripod(s)));
			ctx.waitFor(mc -> TripodView.isViewing() && CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
			ctx.waitTicks(10);
			ctx.takeScreenshot("flash_tripod_looking_back_at_the_player");
			ctx.getInput().holdKeyFor(o -> o.keyShift, 5);
			ctx.waitTicks(5);
			server.runOnServer(s -> tripod(s).setAim(180.0F, 0.0F, 35));

			// --- Self-timer: start it from the view, then walk in front of the lens ---
			server.runOnServer(s -> TripodService.startViewing(player(s), tripod(s)));
			ctx.waitFor(mc -> TripodView.isViewing(), 100);
			ctx.waitTicks(10);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(5);
			check(!ctx.computeOnClient(mc -> TripodView.isViewing()), "right-click starts the timer and steps away");
			check(server.computeOnServer(s -> tripod(s).timerRunning()), "timer running");
			int shownBefore = ctx.computeOnClient(mc -> filmcamera.client.camera.ShotCapture.hiddenFramesShownForTests);
			server.runCommand("tp @a 20.5 -60 -4 0 0");
			for (int i = 0; i < 26 && server.computeOnServer(s -> tripod(s).timerRunning()); i++) {
				ctx.waitTicks(10);
			}
			ctx.waitTicks(40);
			int shown = ctx.computeOnClient(mc -> filmcamera.client.camera.ShotCapture.hiddenFramesShownForTests) - shownBefore;
			check(shown == 0, "no frame drawn from the tripod reached the screen: " + shown);
			List<UUID> frames = server.computeOnServer(FlashAndTripodClientGameTest::frames);
			check(frames.size() == 2, "the self-timer took a frame: " + frames.size());
			copyRaw(server, frames.get(1), "screenshots/flash_tripod_raw_self_timer.png");
			copyRaw(server, frames.get(0), "screenshots/flash_tripod_raw_looking_through.png");
		}
	}

	private static UUID shootInHand(ClientGameTestContext ctx, TestServerContext server) {
		return shootInHand(ctx, server, null);
	}

	private static UUID shootInHand(ClientGameTestContext ctx, TestServerContext server, String screenshot) {
		ctx.waitTicks(5);
		ctx.getInput().holdKey(o -> o.keyUse);
		ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
		ctx.waitTicks(5);
		if (screenshot != null) {
			ctx.takeScreenshot(screenshot);
		}
		ctx.getInput().pressKey(o -> o.keyAttack);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(o -> o.keyUse);
		ctx.waitTicks(10);
		List<UUID> frames = server.computeOnServer(s -> CameraItem.loadedFilm(player(s).getMainHandItem()).orElseThrow().frames());
		check(frames.size() == 1, "shot recorded");
		return frames.get(0);
	}

	private static ItemStack camera(FlashMode mode, int charges) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		camera.set(ModComponents.FLASH, new AttachedFlash(charges, mode));
		return camera;
	}

	private static TripodBlockEntity tripod(MinecraftServer server) {
		return (TripodBlockEntity) server.overworld().getBlockEntity(TRIPOD);
	}

	private static List<UUID> frames(MinecraftServer server) {
		return CameraItem.loadedFilm(tripod(server).camera()).orElseThrow().frames();
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void hand(MinecraftServer server, ItemStack stack) {
		ServerPlayer player = player(server);
		player.getInventory().setSelectedSlot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static Path copyRaw(TestServerContext server, UUID id, String target) {
		Path raw = server.computeOnServer(s -> ServerPhotos.root(s).resolve("raw").resolve(id + ".png"));
		try {
			Files.createDirectories(Path.of(target).getParent());
			Files.copy(raw, Path.of(target), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return Path.of(target);
	}

	/** Copies the raw capture beside the screenshots and returns its mean brightness, 0 to 255. */
	private static double luma(TestServerContext server, UUID id, String target) {
		try {
			BufferedImage image = ImageIO.read(copyRaw(server, id, target).toFile());
			double sum = 0;
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					int rgb = image.getRGB(x, y);
					sum += 0.299 * (rgb >> 16 & 0xFF) + 0.587 * (rgb >> 8 & 0xFF) + 0.114 * (rgb & 0xFF);
				}
			}
			return sum / (image.getWidth() * image.getHeight());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The translation key of the action-bar message showing now, or null. Read by reflection: tests only. */
	private static String overlayKey(net.minecraft.client.gui.Hud hud) {
		try {
			java.lang.reflect.Field field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
			field.setAccessible(true);
			Object message = field.get(hud);
			return message instanceof net.minecraft.network.chat.Component c
				&& c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : null;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}
}
