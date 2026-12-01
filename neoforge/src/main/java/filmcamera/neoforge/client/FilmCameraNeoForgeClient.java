package filmcamera.neoforge.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

import filmcamera.FilmCamera;
import filmcamera.client.FilmCameraClient;

/** NeoForge's client entry point, constructed only on a client, after the common one. */
@Mod(value = FilmCamera.MOD_ID, dist = Dist.CLIENT)
public final class FilmCameraNeoForgeClient {
	public FilmCameraNeoForgeClient(IEventBus modBus) {
		MixinAudit.registerIfRequested();
		NeoForgeClientPlatform.bind(modBus);
		FilmCameraClient.init();
	}
}
