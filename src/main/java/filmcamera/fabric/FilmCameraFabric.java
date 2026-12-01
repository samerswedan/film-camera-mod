package filmcamera.fabric;

import net.minecraft.core.Registry;

import net.fabricmc.api.ModInitializer;

import filmcamera.FilmCamera;
import filmcamera.platform.ModContent;

/** Fabric's entrypoint: the registries are open during initialisation, so everything registers at once. */
public final class FilmCameraFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		ModContent.registerAll(Registry::register);
		FilmCamera.init();
	}
}
