package filmcamera.test.neoforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

import filmcamera.FilmCamera;
import filmcamera.test.ModGameTests;

/**
 * Registers the shared gametest functions on NeoForge, plus the NeoForge-only ones below; their test instances come
 * from the test mod's data. NeoForge mod ids can't hold a hyphen, so the mod is filmcamera_test while its data stays in
 * filmcamera-test.
 */
@Mod("filmcamera_test")
public final class NeoForgeGameTests {
	public NeoForgeGameTests(IEventBus modBus) {
		modBus.addListener(RegisterEvent.class, event -> event.register(Registries.TEST_FUNCTION, helper -> {
			ModGameTests.functions().forEach(helper::register);
			helper.register(Identifier.fromNamespaceAndPath(ModGameTests.NAMESPACE, "neoforge_requires_the_tested_neoforge"),
				NeoForgeGameTests::requiresTheTestedNeoForge);
		}));
	}

	/**
	 * The mod asks for at least the NeoForge it is built and tested on, so an older build gets NeoForge's "needs a newer
	 * NeoForge" screen instead of a crash on an API it lacks.
	 */
	private static void requiresTheTestedNeoForge(GameTestHelper helper) {
		var mods = ModList.get();
		var running = mods.getModContainerById("neoforge").orElseThrow().getModInfo().getVersion();
		var dependency = mods.getModContainerById(FilmCamera.MOD_ID).orElseThrow().getModInfo().getDependencies().stream()
			.filter(d -> d.getModId().equals("neoforge")).findFirst().orElseThrow();
		var lowest = dependency.getVersionRange().getRestrictions().getFirst().getLowerBound();
		helper.assertValueEqual(String.valueOf(lowest), running.toString(), "lowest NeoForge the mod accepts");
		helper.succeed();
	}
}
