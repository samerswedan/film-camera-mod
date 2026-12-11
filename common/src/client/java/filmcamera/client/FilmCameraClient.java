package filmcamera.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import filmcamera.album.AlbumContents;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.camera.ClientCameraTooltip;
import filmcamera.client.camera.RemoteCameraPoses;
import filmcamera.client.camera.ViewfinderOverlay;
import filmcamera.client.photo.BlackAndWhitePhoto;
import filmcamera.client.photo.WornPhoto;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.print.DarkroomScreen;
import filmcamera.client.tripod.TripodRenderer;
import filmcamera.item.CameraTooltip;
import filmcamera.net.ModPayloads.AlbumViewPayload;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModBlockEntities;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.registry.ModMenus;

/** The mod's shared client start-up, run by each loader's client entrypoint. */
public final class FilmCameraClient {
	/** The baths are vanilla's water tinted, as a water cauldron is: dull yellow for B&W, reddish-orange for colour. */
	private static final int BW_DEVELOPER_TINT = 0xFFC3AA51;
	private static final int COLOR_DEVELOPER_TINT = 0xFFCD5B32;

	private static filmcamera.config.FilmCameraClientConfig config = new filmcamera.config.FilmCameraClientConfig();

	private FilmCameraClient() {
	}

	/** The player's own settings ({@code config/filmcamera-client.json}). */
	public static filmcamera.config.FilmCameraClientConfig config() {
		return config;
	}

	public static void init() {
		config = filmcamera.config.FilmCameraClientConfig.load(
			filmcamera.platform.Platform.get().configDir().resolve("filmcamera-client.json"));
		ClientPlatform platform = ClientPlatform.get();
		PhotoTextures.register();
		CameraInput.register();
		RemoteCameraPoses.register();
		ViewfinderOverlay.register();
		platform.menuScreen(() -> ModMenus.DARKROOM, DarkroomScreen::new);
		platform.tooltipComponent(CameraTooltip.class, ClientCameraTooltip::new);
		platform.blockEntityRenderer(() -> ModBlockEntities.TRIPOD, TripodRenderer::new);
		platform.tint(() -> ModBlocks.BW_DEVELOPER_CAULDRON, BW_DEVELOPER_TINT);
		platform.tint(() -> ModBlocks.COLOR_DEVELOPER_CAULDRON, COLOR_DEVELOPER_TINT);
		// A print's icon shows its film: colour, or black and white.
		platform.itemModelCondition(BlackAndWhitePhoto.ID, BlackAndWhitePhoto.MAP_CODEC);
		platform.itemModelCondition(WornPhoto.ID, WornPhoto.MAP_CODEC);

		// Using a printed photo opens it full-screen. Client-only: nothing to do on the server.
		platform.onUseItem((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!level.isClientSide() || !stack.is(ModItems.PHOTO)) {
				return InteractionResult.PASS;
			}
			PhotoData photo = stack.get(ModComponents.PHOTO);
			if (photo == null) {
				return InteractionResult.PASS;
			}
			Minecraft.getInstance().gui.setScreen(PhotoScreen.held(() -> player.getItemInHand(hand)));
			return InteractionResult.SUCCESS;
		});

		// Using an album in hand opens it for editing; the screen reads the live item so server updates show.
		platform.onUseItem((player, level, hand) -> {
			if (!level.isClientSide() || !player.getItemInHand(hand).is(ModItems.ALBUM)) {
				return InteractionResult.PASS;
			}
			Minecraft.getInstance().gui.setScreen(AlbumScreen.editing(() -> heldAlbum(Minecraft.getInstance().player)));
			return InteractionResult.SUCCESS;
		});

		// An album on a lectern: the server sends its contents and we show them read-only.
		platform.receive(AlbumViewPayload.TYPE,
			payload -> Minecraft.getInstance().gui.setScreen(AlbumScreen.reading(payload.contents())));
	}

	private static AlbumContents heldAlbum(Player player) {
		if (player == null) {
			return AlbumContents.EMPTY;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.is(ModItems.ALBUM)) {
				return stack.getOrDefault(ModComponents.ALBUM, AlbumContents.EMPTY);
			}
		}
		return AlbumContents.EMPTY;
	}
}
