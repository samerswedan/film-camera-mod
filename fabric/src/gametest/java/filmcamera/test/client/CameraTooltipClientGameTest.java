package filmcamera.test.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.camera.CameraSlot;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashMode;
import filmcamera.item.CameraItem;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * The camera's bundle-style tooltip, hovered in the survival inventory: a full camera, an empty one and one with its
 * film slot highlighted. Screenshots camera_tooltip_* are the record; a tooltip the client can't draw crashes the test.
 */
public class CameraTooltipClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL))
			.create()) {
			var server = sp.getServer();
			for (String command : List.of("gamerule send_command_feedback false", "difficulty peaceful", "time set noon", "weather clear")) {
				server.runCommand(command);
			}
			server.runOnServer(s -> {
				ServerPlayer player = player(s);
				player.getInventory().setItem(0, fullCamera());
				player.getInventory().setItem(1, new ItemStack(ModItems.CAMERA));
				ItemStack highlighted = new ItemStack(ModItems.CAMERA);
				highlighted.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
				CameraItem.setHighlight(highlighted, Optional.of(CameraSlot.FILM));
				player.getInventory().setItem(2, highlighted);
			});
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(20);
			ctx.setScreen(() -> new InventoryScreen(sp.getConnection().getClientPlayer()));
			ctx.waitTicks(5);

			hoverHotbar(ctx, 0);
			ctx.takeScreenshot("camera_tooltip_full");
			hoverHotbar(ctx, 1);
			ctx.takeScreenshot("camera_tooltip_empty");
			hoverHotbar(ctx, 2);
			ctx.takeScreenshot("camera_tooltip_highlight");

			// Scrolling down over a camera highlights film, then flash; moving off clears it. The server must agree.
			server.runOnServer(s -> player(s).getInventory().setItem(3, loadedCameraWithFlash()));
			ctx.waitTicks(5);
			hoverHotbar(ctx, 3);
			ctx.getInput().scroll(-1);
			ctx.waitTicks(5);
			check(server.computeOnServer(s -> CameraItem.highlight(player(s).getInventory().getItem(3))).equals(Optional.of(CameraSlot.FILM)),
				"first scroll highlights film");
			ctx.takeScreenshot("camera_tooltip_scrolled");
			ctx.getInput().scroll(-1);
			ctx.waitTicks(5);
			check(server.computeOnServer(s -> CameraItem.highlight(player(s).getInventory().getItem(3))).equals(Optional.of(CameraSlot.FLASH)),
				"second scroll highlights the flash");
			hoverHotbar(ctx, 5);
			ctx.waitTicks(5);
			check(server.computeOnServer(s -> CameraItem.highlight(player(s).getInventory().getItem(3))).isEmpty(), "moving off clears it");
			ctx.setScreen(() -> null);
		}
	}

	/** A B&W roll with 5 frames shot (11 left) and a flash with no charge. */
	private static ItemStack fullCamera() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		FilmRollContents film = FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 16);
		for (int i = 0; i < 5; i++) {
			film = film.withFrame(UUID.randomUUID());
		}
		camera.set(ModComponents.LOADED_FILM, film);
		camera.set(ModComponents.FLASH, new AttachedFlash(0, FlashMode.AUTO));
		return camera;
	}

	/** A fresh colour roll and a charged flash. */
	private static ItemStack loadedCameraWithFlash() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		camera.set(ModComponents.FLASH, new AttachedFlash(20, FlashMode.AUTO));
		return camera;
	}

	static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}

	/** Puts the cursor over hotbar slot {@code index} of the open survival inventory. */
	static void hoverHotbar(ClientGameTestContext ctx, int index) {
		double[] pos = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			int left = (mc.getWindow().getGuiScaledWidth() - 176) / 2;
			int top = (mc.getWindow().getGuiScaledHeight() - 166) / 2;
			return new double[] {(left + 8 + index * 18 + 8) * scale, (top + 142 + 8) * scale};
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(3);
	}

	static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}
}
