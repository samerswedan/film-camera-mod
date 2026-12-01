package filmcamera.fabric.client;

import net.fabricmc.api.ClientModInitializer;

import filmcamera.client.FilmCameraClient;

/** Fabric's client entrypoint. */
public final class FilmCameraFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		FilmCameraClient.init();
	}
}
