package filmcamera.test.client;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.FilmCamera;
import filmcamera.client.camera.ShotCapture;
import filmcamera.client.watched.WatchedCapture;
import filmcamera.photo.ServerPhotos;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedShots;

/**
 * A watched picture end to end in a real game: the server picks a spot and asks, the player's game takes the picture
 * unseen and uploads it, and the server keeps it, developed and aged, for that player in that dimension. With the
 * inventory open the game answers busy, and the server asks again later.
 */
public class WatchedShotClientGameTest implements FabricClientGameTest {
	private static final String OVERWORLD = "minecraft:overworld";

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
				"gamerule send_command_feedback false", "difficulty peaceful", "time set 6000", "weather clear",
				"gamerule advance_time false", "gamerule advance_weather false",
				"place feature minecraft:oak -4 -60 -3", "place feature minecraft:birch 6 -60 9",
				"tp @a 0.5 -60 0.5 180 0")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			UUID player = ctx.computeOnClient(mc -> mc.player.getUUID());
			int shownBefore = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesShownForTests);

			// --- Busy: the inventory is open when the request comes, so it is turned down and asked again ---
			ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			ctx.waitTicks(2);
			int busyBefore = server.computeOnServer(s -> WatchedShots.busyAnswersForTests);
			server.runOnServer(s -> WatchedShots.setTimingForTests(0, 20, 20, 20));
			waitForServer(ctx, () -> server.computeOnServer(s -> WatchedShots.busyAnswersForTests) > busyBefore, 200, "answered busy");
			check(server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD)) == 0, "nothing kept while busy");
			ctx.setScreen(() -> null);

			// --- The picture: asked for again once the screen is closed, taken and kept ---
			waitForServer(ctx, () -> server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD)) > 0, 400, "a picture kept");
			server.runOnServer(s -> WatchedShots.setTimingForTests(0, 1_000_000, 1_000_000, 1_000_000));
			UUID id = server.computeOnServer(s -> WatchedData.get(s).oldest(player, OVERWORLD).orElseThrow().id());
			server.runOnServer(s -> ServerPhotos.developer(s).awaitIdle());
			byte[] png = server.computeOnServer(s -> ServerPhotos.get(s).developedPng(id).orElseThrow());
			check(!uniform(png), "the developed picture isn't one flat colour");
			write(Path.of("screenshots/watched_shot.png"), png);
			int shown = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesShownForTests) - shownBefore;
			check(shown == 0, "no hidden frame reached the screen: " + shown);

			// --- The dev command takes one at once, with the timer far off ---
			int kept = server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD));
			server.runCommand("filmcamera watched take @p");
			waitForServer(ctx, () -> server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD)) > kept, 200,
				"/filmcamera watched take kept a picture");

			// --- Through the window: indoors with a window, the draw forced, the picture is taken from outside ---
			for (String command : List.of("fill -3 -61 -3 3 -57 3 minecraft:stone hollow", "fill 0 -60 3 1 -59 3 minecraft:glass",
				"setblock 0 -61 0 minecraft:glowstone", "tp @a 0.5 -60 0.5 0 0")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			server.runOnServer(s -> WatchedShots.setWindowDrawForTests(Boolean.TRUE));
			int beforeWindow = server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD));
			server.runCommand("filmcamera watched take @p");
			waitForServer(ctx, () -> server.computeOnServer(s -> WatchedData.get(s).count(player, OVERWORLD)) > beforeWindow, 200,
				"a window picture kept");
			server.runOnServer(s -> WatchedShots.setWindowDrawForTests(null));
			double[] turn = ctx.computeOnClient(mc -> WatchedCapture.lastTurnForTests);
			check(turn[0] == 0 && turn[1] == 0, "a window picture is aimed straight at the player: " + turn[0] + ", " + turn[1]);
			Vec3 from = ctx.computeOnClient(mc -> WatchedCapture.lastRequestPosForTests);
			check(from.z > 4, "taken from outside the south window: " + from);
			UUID windowId = server.computeOnServer(s -> WatchedData.get(s).all(player).get(OVERWORLD).getLast().id());
			server.runOnServer(s -> ServerPhotos.developer(s).awaitIdle());
			write(Path.of("screenshots/watched_window.png"), server.computeOnServer(s -> ServerPhotos.get(s).developedPng(windowId).orElseThrow()));
			Vec3 chest = new Vec3(0.5, -59, 0.5);
			int[] withPlayer = WatchedCaptureClientGameTest.capture(ctx, from, chest, "watched_window_raw");
			int[] again = WatchedCaptureClientGameTest.capture(ctx, from, chest, "watched_window_again");
			server.runCommand("tp @a -1.5 -60 -1.5 0 0");
			ctx.waitTicks(10);
			int[] without = WatchedCaptureClientGameTest.capture(ctx, from, chest, "watched_window_moved");
			// Seen through glass from out in the yard the player is small, so compare with the picture's own noise
			double noise = WatchedCaptureClientGameTest.centreDifference(withPlayer, again);
			double diff = WatchedCaptureClientGameTest.centreDifference(withPlayer, without);
			check(noise < 1 && diff > 2 && diff > 4 * noise,
				"the player shows through the window (centre differs by " + diff + " with them moved aside, " + noise + " without)");
			server.runOnServer(s -> WatchedShots.setTimingForTests(-1, -1, -1, -1));
		}
	}

	/** Waits a tick at a time, on the test thread, until {@code done} (which asks the server) holds. */
	private static void waitForServer(ClientGameTestContext ctx, java.util.function.BooleanSupplier done, int ticks, String what) {
		for (int i = 0; i < ticks; i++) {
			if (done.getAsBoolean()) {
				FilmCamera.LOGGER.info("ok: {} after {} ticks", what, i);
				return;
			}
			ctx.waitTick();
		}
		throw new AssertionError("timed out waiting: " + what);
	}

	private static boolean uniform(byte[] png) {
		try {
			var img = ImageIO.read(new ByteArrayInputStream(png));
			int first = img.getRGB(128, 128);
			for (int y = 0; y < img.getHeight(); y += 4) {
				for (int x = 0; x < img.getWidth(); x += 4) {
					int p = img.getRGB(x, y);
					if ((p >>> 24) != 0 && Math.abs(((p >> 8) & 0xFF) - ((first >> 8) & 0xFF)) > 24) {
						return false;
					}
				}
			}
			return true;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void write(Path file, byte[] data) {
		try {
			Files.createDirectories(file.getParent());
			Files.write(file, data);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
		FilmCamera.LOGGER.info("ok: {}", what);
	}
}
