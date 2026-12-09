package filmcamera.test.client;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Visual check of the developer baths (Task 8): water, B&W and color baths at each level. */
public class BathsLookClientGameTest implements FabricClientGameTest {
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
			server.runCommand("setblock 0 -54 3 minecraft:barrier");
			server.runCommand("tp @a 0.5 -53 3.5 180 55");
			String[] blocks = {"minecraft:water_cauldron", "filmcamera:bw_developer_cauldron", "filmcamera:color_developer_cauldron"};
			for (int row = 0; row < 3; row++) {
				for (int level = 1; level <= 3; level++) {
					server.runCommand("setblock " + (level - 2) * 2 + " -60 " + (-2 - row * 2) + " " + blocks[row] + "[level=" + level + "]");
				}
			}
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(40);
			ctx.takeScreenshot("task8_baths");
		}
	}
}
