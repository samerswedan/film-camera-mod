package filmcamera.test.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.CameraType;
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

/**
 * The watched picture's trial: a frame drawn from a spot behind the player, aimed at them, never reaching the screen,
 * with the player's body in it; and what such a frame costs, against ordinary frames, in first person, with the HUD
 * hidden, in third person and with the inventory open. Screenshots watched_spike_* are the record; the timings are
 * logged and written to watched_spike_timings.txt.
 */
public class WatchedCaptureClientGameTest implements FabricClientGameTest {
	/** The player stands here, looking north (yaw 180); the spot is 12 blocks behind them and 2 to the side. */
	private static final Vec3 FEET = new Vec3(0.5, -60, 0.5);
	private static final Vec3 SPOT = new Vec3(2.5, -60 + 1.62, 12.5);
	private static final int CAPTURES = 20;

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
				// Something to stand among: trees beside the player, a wall far ahead.
				// Trees grow to a random height, and a short oak's leaves (2 blocks out from the trunk) hang at head height:
				// keep every trunk at least 3 blocks clear of the line from SPOT to the player, or they can hide the player.
				"place feature minecraft:oak -4 -60 -3", "place feature minecraft:birch 6 -60 -6",
				"place feature minecraft:oak 5 -60 3", "fill -10 -60 -30 10 -56 -30 minecraft:mossy_cobblestone",
				"tp @a 0.5 -60 0.5 180 0")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(20);

			// --- The picture: the player's body is in it, and it never reaches the screen ---
			int shownBefore = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesShownForTests);
			Vec3 chest = FEET.add(0, WatchedCapture.AIM_HEIGHT, 0);
			int[] withPlayer = capture(ctx, SPOT, chest, "watched_spike");
			server.runCommand("tp @a 7.5 -60 0.5 180 0");
			ctx.waitTicks(10);
			int[] without = capture(ctx, SPOT, chest, "watched_spike_player_moved");
			server.runCommand("tp @a 0.5 -60 0.5 180 0");
			ctx.waitTicks(10);
			int shown = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesShownForTests) - shownBefore;
			check(shown == 0, "no hidden frame reached the screen: " + shown);
			double diff = centreDifference(withPlayer, without);
			check(diff > 12, "the player's body is in the middle of the picture (centre differs by " + diff + " with them moved out)");
			ctx.takeScreenshot("watched_spike_player_view");

			// --- The player is looking at a block within reach: its outline must not be in the picture ---
			server.runCommand("setblock 0 -59 -2 minecraft:stone");
			ctx.waitTicks(5);
			check(ctx.computeOnClient(mc -> mc.hitResult != null && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK),
				"the player is looking at a block");
			int outlinedBefore = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesWithOutlineForTests);
			capture(ctx, SPOT, chest, "watched_spike_looking_at_block");
			int outlined = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesWithOutlineForTests) - outlinedBefore;
			check(outlined == 0, "no block outline in the hidden frame: " + outlined);
			check(ctx.computeOnClient(mc -> ((filmcamera.mixin.client.BlockOutlineAccessor) mc.gameRenderer).filmcamera$renderBlockOutline()),
				"the player's own view still draws the outline");
			server.runCommand("setblock 0 -59 -2 minecraft:air");
			ctx.waitTicks(5);

			// --- What it costs ---
			List<String> report = new ArrayList<>();
			report.add("Frame times, ms (software rendering: compare the ratio, not the numbers)");
			report.add(String.format("%-16s %8s %8s %8s %8s %6s", "condition", "med", "p95", "cap med", "cap p95", "ratio"));
			measure(ctx, "first person", mc -> { }, report);
			measure(ctx, "HUD hidden", mc -> mc.gui.hud.toggle(), report);
			ctx.runOnClient(mc -> mc.gui.hud.toggle());
			measure(ctx, "third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK), report);
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			measure(ctx, "inventory open", mc -> { }, report);
			ctx.setScreen(() -> null);
			shown = ctx.computeOnClient(mc -> ShotCapture.hiddenFramesShownForTests) - shownBefore;
			report.add("hidden frames shown on screen: " + shown);
			check(shown == 0, "no hidden frame reached the screen while measuring: " + shown);
			FilmCamera.LOGGER.info("Watched trial:\n{}", String.join("\n", report));
			write(Path.of("screenshots/watched_spike_timings.txt"), String.join("\n", report) + "\n");
		}
	}

	/** Takes a picture from {@code from} aimed at {@code at}, saves it as screenshots/{@code name}.png, and returns its pixels. */
	static int[] capture(ClientGameTestContext ctx, Vec3 from, Vec3 at, String name) {
		AtomicReference<int[]> pixels = new AtomicReference<>();
		ctx.runOnClient(mc -> WatchedCapture.requestLocal(from, at, image -> {
			try {
				Files.createDirectories(Path.of("screenshots"));
				image.writeToFile(Path.of("screenshots/" + name + ".png"));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			pixels.set(centre(image));
		}));
		ctx.waitFor(mc -> pixels.get() != null, 40);
		return pixels.get();
	}

	/** The middle eighth of the frame (a square, a quarter of its height on each side of the centre), as ARGB. */
	private static int[] centre(NativeImage image) {
		int size = image.getHeight() / 4;
		int x0 = image.getWidth() / 2 - size / 2;
		int y0 = image.getHeight() / 2 - size / 2;
		int[] out = new int[size * size];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				out[y * size + x] = image.getPixel(x0 + x, y0 + y);
			}
		}
		return out;
	}

	/** The mean difference per channel between two pictures' centres, 0 to 255. */
	static double centreDifference(int[] a, int[] b) {
		long total = 0;
		for (int i = 0; i < Math.min(a.length, b.length); i++) {
			for (int shift = 0; shift < 24; shift += 8) {
				total += Math.abs(((a[i] >> shift) & 0xFF) - ((b[i] >> shift) & 0xFF));
			}
		}
		return total / (3.0 * Math.min(a.length, b.length));
	}

	/**
	 * Logs ordinary frames for a while, then frames that each take a watched picture (one every few ticks), and
	 * reports both: median and 95th percentile, and how much longer a picture's frame is.
	 */
	private static void measure(ClientGameTestContext ctx, String condition, Consumer<Minecraft> setUp, List<String> report) {
		ctx.runOnClient(setUp::accept);
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> WatchedCapture.FRAMES_FOR_TESTS.clear());
		ctx.waitTicks(80);
		for (int i = 0; i < CAPTURES; i++) {
			ctx.runOnClient(mc -> WatchedCapture.requestLocal(SPOT, image -> { }));
			ctx.waitFor(mc -> !WatchedCapture.isPending(), 20);
			ctx.waitTicks(4);
		}
		long[] times = ctx.computeOnClient(mc -> WatchedCapture.FRAMES_FOR_TESTS.times());
		boolean[] captures = ctx.computeOnClient(mc -> WatchedCapture.FRAMES_FOR_TESTS.captures());
		List<Long> ordinary = new ArrayList<>();
		List<Long> withCapture = new ArrayList<>();
		for (int i = 0; i < times.length; i++) {
			// The frame after a capture reads the picture back; leave it out of the ordinary ones.
			boolean after = i > 0 && captures[i - 1];
			if (captures[i]) {
				withCapture.add(times[i]);
			} else if (!after) {
				ordinary.add(times[i]);
			}
		}
		check(withCapture.size() >= CAPTURES / 2, condition + ": the pictures were taken: " + withCapture.size());
		double med = percentile(ordinary, 0.5);
		double p95 = percentile(ordinary, 0.95);
		double capMed = percentile(withCapture, 0.5);
		double capP95 = percentile(withCapture, 0.95);
		report.add(String.format("%-16s %8.1f %8.1f %8.1f %8.1f %6.2f  (%d ordinary, %d with a picture)", condition, med, p95, capMed,
			capP95, capMed / med, ordinary.size(), withCapture.size()));
	}

	private static double percentile(List<Long> nanos, double p) {
		if (nanos.isEmpty()) {
			return Double.NaN;
		}
		long[] sorted = nanos.stream().mapToLong(Long::longValue).toArray();
		Arrays.sort(sorted);
		return sorted[(int) Math.min(sorted.length - 1, Math.round(p * (sorted.length - 1)))] / 1e6;
	}

	private static void write(Path file, String text) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, text);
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
