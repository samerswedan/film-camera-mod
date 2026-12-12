package filmcamera;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import filmcamera.album.AlbumService;
import filmcamera.config.FilmCameraConfig;
import filmcamera.develop.DeveloperInteractions;
import filmcamera.flash.ServerFlash;
import filmcamera.item.CameraHighlights;
import filmcamera.net.ModPayloads;
import filmcamera.net.PhotoServing;
import filmcamera.photo.cleanup.PhotoCleanup;
import filmcamera.photo.cleanup.PhotoCommands;
import filmcamera.platform.Platform;
import filmcamera.pose.CameraPoseSync;
import filmcamera.registry.ModItems;
import filmcamera.shot.ServerShotHandler;
import filmcamera.print.PrintDeveloping;
import filmcamera.tripod.TripodService;

/** The mod's shared start-up, run by each loader's entrypoint once the loader has registered {@code ModContent}. */
public final class FilmCamera {
	public static final String MOD_ID = "filmcamera";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static FilmCameraConfig config;

	private FilmCamera() {
	}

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

	/** Loads the config, declares the payloads and hooks up the server-side handlers. */
	public static void init() {
		Platform platform = Platform.get();
		config = FilmCameraConfig.load(platform.configDir().resolve("filmcamera.json"));
		platform.addToToolsTab(ModItems::toolsTab);
		ModPayloads.register();
		ServerShotHandler.register();
		DeveloperInteractions.register();
		PhotoServing.register();
		AlbumService.register();
		CameraPoseSync.register();
		ServerFlash.register();
		CameraHighlights.register();
		TripodService.register();
		PrintDeveloping.register();
		filmcamera.watched.WatchedShots.register();
		filmcamera.watched.WatchedLoot.register();
		if (platform.isDevelopment()) {
			platform.onRegisterCommands(filmcamera.watched.WatchedCommands::register);
		}
		// After those: the first to register /filmcamera decides who may use it at all, and theirs are for game masters too.
		platform.onRegisterCommands(PhotoCommands::register);
		platform.onServerStopping(PhotoCleanup::stop);
		LOGGER.info("Film Camera loaded");
	}
}
