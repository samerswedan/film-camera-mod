package filmcamera.test.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Visual check of the item art: held camera in first and third person, items in frames,
 * on the ground, and in the inventory. Screenshots land in the client game test run's screenshots folder.
 */
public class ItemsLookClientGameTest implements FabricClientGameTest {
	private static final String[] ITEMS = {
		"camera", "bw_film_roll", "color_film_roll", "exposed_bw_film_roll", "exposed_color_film_roll",
		"developed_bw_film", "developed_color_film", "photo", "album", "darkroom_table"
	};

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			var server = sp.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("time set noon");
			server.runCommand("weather clear");
			server.runCommand("tp @a 0 -60 0 180 10");
			server.runCommand("fill -6 -61 -5 6 -56 -5 minecraft:smooth_stone");
			server.runCommand("setblock 0 -60 -3 filmcamera:darkroom_table");
			for (int i = 0; i < ITEMS.length; i++) {
				int x = -5 + i;
				server.runCommand("summon minecraft:item_frame " + x + " -58 -4 {Facing:3b,Fixed:1b,Item:{id:\"filmcamera:" + ITEMS[i] + "\",count:1}}");
			}
			for (int i = 0; i < 4; i++) {
				server.runCommand("summon minecraft:item " + (-2 + i) + " -60 -2 {PickupDelay:32767,Item:{id:\"filmcamera:" + ITEMS[i] + "\",count:1}}");
			}
			for (int i = 0; i < 9; i++) {
				server.runCommand("item replace entity @a hotbar." + i + " with filmcamera:" + ITEMS[i]);
			}
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(40);

			ctx.takeScreenshot("task6_wall_and_firstperson");

			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(10);
			ctx.takeScreenshot("task6_thirdperson");
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));

			server.runCommand("gamemode survival @a");
			ctx.waitTicks(5);
			ctx.setScreen(() -> new InventoryScreen(sp.getConnection().getClientPlayer()));
			ctx.waitTicks(5);
			ctx.takeScreenshot("task6_inventory");
			ctx.setScreen(() -> null);
		}
	}
}
