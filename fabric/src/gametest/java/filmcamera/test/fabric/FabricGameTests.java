package filmcamera.test.fabric;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

import net.fabricmc.api.ModInitializer;

import filmcamera.test.ModGameTests;

/** Registers the shared gametest functions on Fabric; their test instances come from the test mod's data. */
public final class FabricGameTests implements ModInitializer {
	@Override
	public void onInitialize() {
		ModGameTests.functions().forEach((id, function) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, id, function));
	}
}
