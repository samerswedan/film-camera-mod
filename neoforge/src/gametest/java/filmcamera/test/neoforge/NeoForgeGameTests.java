package filmcamera.test.neoforge;

import net.minecraft.core.registries.Registries;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

import filmcamera.test.ModGameTests;

/** Registers the shared gametest functions on NeoForge; their test instances come from the test mod's data. NeoForge mod ids can't hold a hyphen, so the mod is filmcamera_test while its data stays in filmcamera-test. */
@Mod("filmcamera_test")
public final class NeoForgeGameTests {
	public NeoForgeGameTests(IEventBus modBus) {
		modBus.addListener(RegisterEvent.class, event -> event.register(Registries.TEST_FUNCTION, helper ->
			ModGameTests.functions().forEach(helper::register)));
	}
}
