package filmcamera.test.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.FilmCamera;
import filmcamera.block.TripodBlockEntity;
import filmcamera.client.tripod.TripodView;
import filmcamera.client.watched.WatchedCapture;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.watched.WatchedData;

/**
 * A hidden picture with a shader pack on, against the same view shown on screen until the pack has settled. Only runs
 * with -PshaderPack (see fabric/build.gradle), since neither Iris nor a pack is in the repository.
 */
public class ShaderPackClientGameTest implements FabricClientGameTest {
	private static final Vec3 SPOT = new Vec3(2.5, -60 + 1.62, 12.5);
	/** Above the player's head, so about half the picture is sky. */
	private static final Vec3 AIM = new Vec3(0.5, -56, 0.5);

	/**
	 * Clouds drawn over the pillar made it 55 to 77, motion blur 100. A right picture is under 6 with most packs; AstraLex's
	 * textures are softer until it has settled, which makes it 19.
	 */
	private static final double MAX_DIFFERENCE = 30;

	@Override
	public void runTest(ClientGameTestContext ctx) {
		String pack = System.getProperty("filmcamera.shaderPack");
		if (pack == null || !ClientTests.selected(this)) {
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			var server = sp.getServer();
			for (String command : List.of(
				"gamerule send_command_feedback false", "difficulty peaceful", "time set 4000", "weather clear",
				"gamerule advance_time false", "gamerule advance_weather false",
				"fill -6 -60 -4 -4 -50 -4 minecraft:oak_log", "fill 6 -60 -8 9 -52 -8 minecraft:mossy_cobblestone",
				"tp @a 0.5 -60 0.5 120 -20")) {
				server.runCommand(command);
			}
			sp.getConnection().waitForChunksRender();
			ctx.runOnClient(mc -> turnOn(Path.of(pack)));
			ctx.waitFor(mc -> packInUse(), 200);
			ctx.runOnClient(mc -> mc.gui.hud.toggle());
			ctx.waitTicks(100);

			// Before the first picture, as when the player maximises the window: a hidden picture drawn in a buffer of its own
			// only came out wrong when the two had been resized a different number of times.
			ctx.getInput().resizeWindow(1000, 560);
			// The test API leaves this out of its resize; without it the game loses the device on Vulkan, with or without this mod.
			ctx.runOnClient(mc -> mc.framebufferSizeChanged());
			ctx.waitTicks(60);
			List<String> problems = new ArrayList<>();
			shots(ctx, "default_clouds", problems);
			requested(ctx, server, problems);
			if (Path.of(pack).getFileName().toString().startsWith("Complementary")) {
				// Its other cloud style.
				ctx.runOnClient(mc -> {
					try {
						Files.writeString(mc.gameDirectory.toPath().resolve("shaderpacks").resolve(Path.of(pack).getFileName() + ".txt"), "CLOUD_STYLE_DEFINE=3\n");
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
					turnOn(Path.of(pack));
				});
				ctx.waitTicks(100);
				shots(ctx, "soft_clouds", problems);
			}
			if (!problems.isEmpty()) {
				throw new AssertionError(String.join("; ", problems));
			}
		}
	}

	private static void shots(ClientGameTestContext ctx, String name, List<String> problems) {
		// What the picture should look like: its view, on screen until it has settled.
		float[] aim = WatchedCapture.aim(SPOT, AIM);
		ctx.runOnClient(mc -> TripodView.beginCapture(SPOT, aim[0], aim[1], WatchedCapture.FOCAL_MM));
		ctx.waitTicks(60);
		Path expected = ctx.takeScreenshot("shader_" + name + "_expected");
		ctx.waitTicks(20);
		Path again = ctx.takeScreenshot("shader_" + name + "_expected_again");
		ctx.runOnClient(mc -> TripodView.endCapture());
		ctx.waitTicks(60);
		Path before = ctx.takeScreenshot("shader_" + name + "_player_before");
		WatchedCaptureClientGameTest.capture(ctx, SPOT, AIM, "shader_" + name + "_hidden");
		Path after = ctx.takeScreenshot("shader_" + name + "_player_after");
		ctx.waitTicks(20);
		Path later = ctx.takeScreenshot("shader_" + name + "_player_later");
		double diff = pillarDifference(expected, Path.of("screenshots/shader_" + name + "_hidden.png"));
		FilmCamera.LOGGER.info("shader test: {}: hidden picture against the view on screen {}; that view against itself a second later {}; "
			+ "the player's own view just after {}, a second later {}", name, round(diff), round(pillarDifference(expected, again)),
			round(difference(before, after, 0, 1, 0, 1)), round(difference(before, later, 0, 1, 0, 1)));
		if (diff > MAX_DIFFERENCE) {
			problems.add(name + ": the hidden picture differs from the same view on screen by " + diff);
		}
	}

	/** A watched picture the server asks for, and a self-timer's, from request to what is saved on the server. */
	private static void requested(ClientGameTestContext ctx, TestServerContext server, List<String> problems) {
		UUID player = ctx.computeOnClient(mc -> mc.player.getUUID());
		server.runCommand("filmcamera watched take @p");
		for (int i = 0; i < 200 && server.computeOnServer(s -> WatchedData.get(s).count(player, "minecraft:overworld")) == 0; i++) {
			ctx.waitTick();
		}
		if (server.computeOnServer(s -> WatchedData.get(s).count(player, "minecraft:overworld")) == 0) {
			problems.add("no watched picture was kept");
		} else {
			UUID id = server.computeOnServer(s -> WatchedData.get(s).oldest(player, "minecraft:overworld").orElseThrow().id());
			server.runOnServer(s -> ServerPhotos.developer(s).awaitIdle());
			write("shader_watched", server.computeOnServer(s -> ServerPhotos.get(s).developedPng(id).orElseThrow()));
		}

		BlockPos at = BlockPos.containing(SPOT.x, -60, SPOT.z);
		float[] aim = WatchedCapture.aim(TripodView.lensPosition(at), AIM);
		server.runOnServer(s -> {
			s.overworld().setBlockAndUpdate(at, ModBlocks.TRIPOD.defaultBlockState());
			ItemStack camera = new ItemStack(ModItems.CAMERA);
			camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
			tripod(s, at).setCamera(camera);
			tripod(s, at).setAim(aim[0], aim[1], 35);
			tripod(s, at).startTimer(player);
		});
		for (int i = 0; i < 30 && server.computeOnServer(s -> tripod(s, at).timerRunning()); i++) {
			ctx.waitTicks(10);
		}
		ctx.waitTicks(40);
		List<UUID> frames = server.computeOnServer(s -> CameraItem.loadedFilm(tripod(s, at).camera()).orElseThrow().frames());
		if (frames.isEmpty()) {
			problems.add("the self-timer took no picture");
		} else {
			Path raw = server.computeOnServer(s -> ServerPhotos.root(s).resolve("raw").resolve(frames.get(0) + ".png"));
			try {
				write("shader_self_timer", Files.readAllBytes(raw));
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		server.runOnServer(s -> s.overworld().removeBlock(at, false));
	}

	private static TripodBlockEntity tripod(MinecraftServer server, BlockPos at) {
		return (TripodBlockEntity) server.overworld().getBlockEntity(at);
	}

	private static void write(String name, byte[] png) {
		try {
			Files.write(Path.of("screenshots/" + name + ".png"), png);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String round(double value) {
		return String.format(java.util.Locale.ROOT, "%.1f", value);
	}

	/** {@link #difference} over the log pillar: clouds drawn over it show up here. */
	private static double pillarDifference(Path a, Path b) {
		return difference(a, b, 0.125, 0.3, 0, 0.8);
	}

	/** The mean difference per channel, 0 to 255, over part of two pictures (from and to, as fractions of their size). */
	private static double difference(Path a, Path b, double x0, double x1, double y0, double y1) {
		try (InputStream inA = Files.newInputStream(a); InputStream inB = Files.newInputStream(b);
			NativeImage one = NativeImage.read(inA); NativeImage two = NativeImage.read(inB)) {
			long total = 0;
			int count = 0;
			for (int y = (int) (one.getHeight() * y0); y < (int) (one.getHeight() * y1); y++) {
				for (int x = (int) (one.getWidth() * x0); x < (int) (one.getWidth() * x1); x++) {
					for (int shift = 0; shift < 24; shift += 8) {
						total += Math.abs(((one.getPixel(x, y) >> shift) & 0xFF) - ((two.getPixel(x, y) >> shift) & 0xFF));
						count++;
					}
				}
			}
			return (double) total / count;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static boolean packInUse() {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			return (Boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("couldn't ask Iris whether the shader pack is on", e);
		}
	}

	/** Copies the pack into this run's shaderpacks folder and has Iris load it, with the pack's own default settings. */
	private static void turnOn(Path pack) {
		try {
			Path to = Minecraft.getInstance().gameDirectory.toPath().resolve("shaderpacks").resolve(pack.getFileName().toString());
			try (Stream<Path> files = Files.walk(pack)) {
				for (Path file : (Iterable<Path>) files::iterator) {
					Path copy = to.resolve(pack.relativize(file).toString());
					if (Files.isDirectory(file)) {
						Files.createDirectories(copy);
					} else {
						Files.createDirectories(copy.getParent());
						Files.copy(file, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					}
				}
			}
			Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
			Object config = iris.getMethod("getIrisConfig").invoke(null);
			config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack.getFileName().toString());
			config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, true);
			config.getClass().getMethod("save").invoke(config); // reload reads the file again
			iris.getMethod("reload").invoke(null);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("couldn't turn the shader pack on", e);
		}
	}
}
