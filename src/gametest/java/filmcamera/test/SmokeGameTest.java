package filmcamera.test;

import net.minecraft.gametest.framework.GameTestHelper;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

public class SmokeGameTest {
	@GameTest
	public void emptyTestSucceeds(GameTestHelper helper) {
		helper.succeed();
	}
}
