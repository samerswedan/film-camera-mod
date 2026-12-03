package filmcamera.test;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

public class SmokeGameTest {
	@ModGameTest
	public void emptyTestSucceeds(GameTestHelper helper) {
		helper.succeed();
	}

	/** A shared test without a test instance would never run, on any loader, without saying so. */
	@ModGameTest
	public void everySharedTestHasAnInstance(GameTestHelper helper) {
		var instances = helper.getLevel().registryAccess().lookupOrThrow(Registries.TEST_INSTANCE);
		for (Identifier id : ModGameTests.functions().keySet()) {
			helper.assertTrue(instances.containsKey(id), "no test instance for " + id);
		}
		helper.succeed();
	}
}
