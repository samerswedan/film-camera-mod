package filmcamera.test.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoImages;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Task 9 check: a photo developed on the server downloads to the client and shows in the photo view.
 * Also opens a view of an undeveloped id, which must stay the blank placeholder.
 */
public class PhotoViewClientGameTest implements FabricClientGameTest {
	/** A sky-over-grass test card so the film look is easy to judge. */
	static int[] testCard() {
		int[] px = new int[256 * 256];
		for (int y = 0; y < 256; y++) {
			for (int x = 0; x < 256; x++) {
				int argb;
				if (y < 150) {
					int t = y * 255 / 150;
					argb = 0xFF000000 | (90 + t / 3) << 16 | (150 + t / 4) << 8 | 235;
				} else {
					argb = 0xFF000000 | (70 + (x * 7 % 30)) << 16 | (140 + (y * 3 % 40)) << 8 | 50;
				}
				if (Math.hypot(x - 190, y - 60) < 22) {
					argb = 0xFFFFF4D0;
				}
				px[y * 256 + x] = argb;
			}
		}
		return px;
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Failed: " + what);
		}
	}

	private static Button saveButton(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> (Button) mc.gui.screen().children().getFirst());
	}

	private static Set<Path> savedPhotos(Path folder) {
		if (!Files.isDirectory(folder)) {
			return Set.of();
		}
		try (Stream<Path> files = Files.list(folder)) {
			return files.filter(file -> file.getFileName().toString().startsWith("photo_")).collect(Collectors.toSet());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** With the photo's screen open: one click writes one file, the photo four times as large, and another click none. */
	private static void savesToTheComputer(ClientGameTestContext ctx, UUID photo) {
		Path folder = ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots"));
		Set<Path> before = savedPhotos(folder);
		Button button = saveButton(ctx);
		check(button.visible && button.active && !button.isFocused(), "the button is there, and not picked out");
		double[] at = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			return new double[] {(button.getX() + 10) * scale, (button.getY() + 10) * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(5);
		ctx.takeScreenshot("photo_save_button");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitFor(mc -> savedPhotos(folder).size() > before.size(), 100);
		ctx.waitTicks(5);
		ctx.takeScreenshot("photo_save_done");
		check(!button.active, "once saved, the button is spent");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(20);
		List<Path> written = savedPhotos(folder).stream().filter(file -> !before.contains(file)).toList();
		check(written.size() == 1, "one file for two clicks: " + written);
		try {
			BufferedImage file = ImageIO.read(written.getFirst().toFile());
			check(file.getWidth() == 1024 && file.getHeight() == 1024, "saved " + file.getWidth() + "x" + file.getHeight());
			int[] shown = PhotoImages.decodePng(ctx.computeOnClient(mc -> PhotoTextures.png(photo).orElseThrow()));
			for (int y = 0; y < 1024; y += 3) {
				for (int x = 0; x < 1024; x += 3) {
					check(file.getRGB(x, y) == shown[y / 4 * 256 + x / 4], "the file is the photo at " + x + "," + y);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		ctx.takeScreenshot("photo_save_chat");
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		UUID color = UUID.randomUUID();
		UUID bw = UUID.randomUUID();
		UUID undeveloped = UUID.randomUUID();
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				store.saveRaw(color, testCard());
				store.saveRaw(bw, testCard());
				store.saveRaw(undeveloped, testCard());
				store.develop(color, FilmLook.COLOR_WARM);
				store.develop(bw, FilmLook.BLACK_AND_WHITE);
			});
			sp.getConnection().waitForChunksRender();

			ctx.setScreen(() -> new PhotoScreen(color));
			ctx.waitTicks(10);
			ctx.takeScreenshot("task9_color_photo");
			savesToTheComputer(ctx, color);

			ctx.setScreen(() -> new PhotoScreen(bw));
			ctx.waitTicks(10);
			ctx.takeScreenshot("task9_bw_photo");

			ctx.setScreen(() -> new PhotoScreen(undeveloped));
			ctx.waitTicks(40);
			ctx.takeScreenshot("task9_undeveloped_stays_blank");
			check(!saveButton(ctx).visible, "a photo that isn't there can't be saved");

			// A print in hand can be saved only once it has come up all the way.
			ItemStack print = new ItemStack(ModItems.PHOTO);
			print.set(ModComponents.PHOTO, new PhotoData(color, FilmType.COLOR));
			print.set(ModComponents.UNDEVELOPED, Unit.INSTANCE);
			ctx.setScreen(() -> PhotoScreen.held(() -> print));
			ctx.waitTicks(5);
			check(!saveButton(ctx).visible, "a blank print can't be saved");
			ctx.runOnClient(mc -> {
				print.remove(ModComponents.UNDEVELOPED);
				print.set(ModComponents.DEVELOPING, mc.level.getGameTime());
			});
			ctx.waitTicks(5);
			check(!saveButton(ctx).visible, "a print still developing in can't be saved");
			ctx.runOnClient(mc -> print.remove(ModComponents.DEVELOPING));
			ctx.waitTicks(5);
			check(saveButton(ctx).visible, "a print that has come up can be saved");
			ctx.setScreen(() -> null);
		}
	}
}
