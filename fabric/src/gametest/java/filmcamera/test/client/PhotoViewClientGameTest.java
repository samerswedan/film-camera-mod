package filmcamera.test.client;

import java.util.UUID;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.client.photo.PhotoScreen;
import filmcamera.film.FilmLook;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;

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

	/** A print seen for the first time develops in over a few seconds of real time; let it finish. */
	static void waitOutDevelopingIn(ClientGameTestContext ctx) {
		try {
			Thread.sleep(filmcamera.photo.PrintFade.FADE_MILLIS + 300);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		ctx.waitTicks(3);
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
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
			waitOutDevelopingIn(ctx);
			ctx.takeScreenshot("task9_color_photo");

			ctx.setScreen(() -> new PhotoScreen(bw));
			ctx.waitTicks(10);
			waitOutDevelopingIn(ctx);
			ctx.takeScreenshot("task9_bw_photo");

			ctx.setScreen(() -> new PhotoScreen(undeveloped));
			ctx.waitTicks(40);
			ctx.takeScreenshot("task9_undeveloped_stays_blank");
			ctx.setScreen(() -> null);
		}
	}
}
