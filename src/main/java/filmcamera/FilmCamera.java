package filmcamera;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import filmcamera.album.AlbumService;
import filmcamera.config.FilmCameraConfig;
import filmcamera.develop.DeveloperInteractions;
import filmcamera.net.ModPayloads;
import filmcamera.pose.CameraPoseSync;
import filmcamera.net.PhotoServing;
import filmcamera.shot.ServerShotHandler;
import filmcamera.registry.ModBlockEntities;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModMenus;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.registry.ModSounds;

public class FilmCamera implements ModInitializer {
	public static final String MOD_ID = "filmcamera";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static FilmCameraConfig config;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	/** The loaded config, or defaults if the mod hasn't initialised (e.g. in unit tests). */
	public static FilmCameraConfig config() {
		if (config == null) {
			config = new FilmCameraConfig();
		}
		return config;
	}

	@Override
	public void onInitialize() {
		config = FilmCameraConfig.load(FabricLoader.getInstance().getConfigDir().resolve("filmcamera.json"));
		ModComponents.init();
		ModSounds.init();
		ModBlocks.init();
		ModBlockEntities.init();
		ModMenus.init();
		ModItems.init();
		ModPayloads.register();
		ServerShotHandler.register();
		DeveloperInteractions.register();
		PhotoServing.register();
		AlbumService.register();
		CameraPoseSync.register();
		LOGGER.info("Film Camera loaded");
	}
}
