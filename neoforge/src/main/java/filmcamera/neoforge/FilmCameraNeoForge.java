package filmcamera.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

import filmcamera.FilmCamera;

/** NeoForge's entry point: registration happens as NeoForge opens each registry, then the shared start-up runs. */
@Mod(FilmCamera.MOD_ID)
public final class FilmCameraNeoForge {
	public FilmCameraNeoForge(IEventBus modBus) {
		NeoForgePlatform.bind(modBus);
		FilmCamera.init();
	}
}
