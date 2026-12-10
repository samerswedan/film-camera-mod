package filmcamera.test.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;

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
 * The tripod on a dedicated server, through the real network, with real inputs where the test harness has them:
 * right-clicking a camera onto the tripod, right-clicking to look through, turning to aim (the other players see the
 * camera turn), shooting, sneaking away (the tripod is free again), and a self-timer shot at night with the flash.
 * The raw captures are copied next to the screenshots (tripod_mp_*).
 */
public class TripodMultiplayerClientGameTest implements FabricClientGameTest {
	private static final BlockPos TRIPOD = new BlockPos(0, -60, -2);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		Properties properties = new Properties();
		properties.setProperty("gamemode", "creative");
		properties.setProperty("difficulty", "peaceful");
		try (TestDedicatedServerContext server = ctx.worldBuilder().createServer(properties)) {
			try (TestDedicatedServerConnection connection = server.connect()) {
				for (String command : List.of("gamerule send_command_feedback false", "time set 6000", "weather clear",
					"gamerule advance_time false", "fill -3 -60 -9 3 -56 -9 minecraft:orange_wool",
					"setblock 0 -60 -2 filmcamera:tripod", "tp @a 0.5 -60 0.5 180 30")) {
					server.runCommand(command);
				}
				connection.waitForChunksRender();
				ctx.waitTicks(10);

				// --- A real right-click puts the camera on the tripod ---
				server.runOnServer(s -> hand(s, camera()));
				ctx.waitTicks(5);
				ctx.getInput().lookAt(TRIPOD);
				ctx.waitTicks(2);
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitTicks(10);
				check(server.computeOnServer(s -> tripod(s).hasCamera()), "the camera went onto the tripod");

				// --- A real right-click with an empty hand looks through it ---
				server.runOnServer(s -> hand(s, ItemStack.EMPTY));
				ctx.waitTicks(5);
				ctx.getInput().lookAt(TRIPOD);
				ctx.waitTicks(2);
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitFor(mc -> TripodView.isViewing() && CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
				check(server.computeOnServer(s -> TripodService.isViewer(player(s), TRIPOD)), "the server knows who is looking through");

				// --- Turning aims the camera, and the server (so every other player) sees it ---
				ctx.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 25.0F));
				ctx.waitTicks(15);
				float yaw = server.computeOnServer(s -> tripod(s).yaw());
				float wanted = ctx.computeOnClient(mc -> net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()));
				check(Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - wanted)) < 1.0F, "the tripod aims where the viewer looks: " + yaw + " vs " + wanted);
				ctx.takeScreenshot("tripod_mp_looking_through");

				// --- A shot through it lands on the tripod's roll ---
				ctx.getInput().pressKey(o -> o.keyAttack);
				ctx.waitTicks(40);
				check(server.computeOnServer(s -> frames(s).size()) == 1, "the shot reached the dedicated server");

				// --- Sneaking away frees the tripod for someone else ---
				ctx.getInput().holdKeyFor(o -> o.keyShift, 5);
				ctx.waitTicks(10);
				check(!ctx.computeOnClient(mc -> TripodView.isViewing()), "sneaking leaves the view");
				check(!server.computeOnServer(s -> TripodService.isViewer(player(s), TRIPOD)), "and the server lets go of the tripod");

				// --- A self-timer shot at night, with the flash, the player in front of the lens ---
				server.runCommand("time set 18000");
				server.runOnServer(s -> tripod(s).camera().set(ModComponents.FLASH, new AttachedFlash(4, FlashMode.ON)));
				server.runOnServer(s -> tripod(s).changed());
				ctx.getInput().lookAt(TRIPOD);
				ctx.waitTicks(2);
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitFor(mc -> TripodView.isViewing(), 100);
				ctx.waitTicks(10);
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitTicks(10);
				check(server.computeOnServer(s -> tripod(s).timerRunning()), "the timer started over the network");
				check(!server.computeOnServer(s -> TripodService.isViewer(player(s), TRIPOD)), "starting the timer let go of the tripod");
				float aim = server.computeOnServer(s -> tripod(s).yaw());
				// Stand three blocks out along the tripod's aim, facing it.
				double ax = TRIPOD.getX() + 0.5 - Math.sin(Math.toRadians(aim)) * 3;
				double az = TRIPOD.getZ() + 0.5 + Math.cos(Math.toRadians(aim)) * 3;
				server.runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f -60 %.2f %.1f 0", ax, az, aim + 180));
				int shownBefore = ctx.computeOnClient(mc -> filmcamera.client.camera.ShotCapture.hiddenFramesShownForTests);
				for (int i = 0; i < 30 && server.computeOnServer(s -> tripod(s).timerRunning()); i++) {
					ctx.waitTicks(10);
				}
				ctx.waitTicks(60);
				int shown = ctx.computeOnClient(mc -> filmcamera.client.camera.ShotCapture.hiddenFramesShownForTests) - shownBefore;
				check(shown == 0, "no frame drawn from the tripod reached the screen: " + shown);
				List<UUID> frames = server.computeOnServer(TripodMultiplayerClientGameTest::frames);
				check(frames.size() == 2, "the self-timer's shot reached the dedicated server: " + frames.size());
				int charges = server.computeOnServer(s -> CameraItem.flash(tripod(s).camera()).orElseThrow().charges());
				check(charges == 3, "the flash fired for the timer: " + charges);
				copyRaw(server, frames.get(0), "screenshots/tripod_mp_raw_looking_through.png");
				copyRaw(server, frames.get(1), "screenshots/tripod_mp_raw_self_timer_flash.png");
			}
		}
	}

	private static ItemStack camera() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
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

	private static void copyRaw(TestServerContext server, UUID id, String target) {
		Path raw = server.computeOnServer(s -> ServerPhotos.root(s).resolve("raw").resolve(id + ".png"));
		try {
			Files.createDirectories(Path.of(target).getParent());
			Files.copy(raw, Path.of(target), StandardCopyOption.REPLACE_EXISTING);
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
