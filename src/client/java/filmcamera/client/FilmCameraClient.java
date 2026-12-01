package filmcamera.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import filmcamera.album.AlbumContents;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.camera.RemoteCameraPoses;
import filmcamera.client.camera.ViewfinderOverlay;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.client.print.DarkroomScreen;
import filmcamera.net.ModPayloads.AlbumViewPayload;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModMenus;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class FilmCameraClient implements ClientModInitializer {
	/** The baths are vanilla's water tinted, as a water cauldron is: dull yellow for B&W, reddish-orange for colour. */
	private static final int BW_DEVELOPER_TINT = 0xFFC3AA51;
	private static final int COLOR_DEVELOPER_TINT = 0xFFCD5B32;

	@Override
	public void onInitializeClient() {
		PhotoTextures.register();
		CameraInput.register();
		RemoteCameraPoses.register();
		ViewfinderOverlay.register();
		MenuScreens.register(ModMenus.DARKROOM, DarkroomScreen::new);
		BlockColorRegistry.register(List.of(BlockTintSources.constant(BW_DEVELOPER_TINT)), ModBlocks.BW_DEVELOPER_CAULDRON);
		BlockColorRegistry.register(List.of(BlockTintSources.constant(COLOR_DEVELOPER_TINT)), ModBlocks.COLOR_DEVELOPER_CAULDRON);

		// Using a printed photo opens it full-screen. Client-only: nothing to do on the server.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!level.isClientSide() || !stack.is(ModItems.PHOTO)) {
				return InteractionResult.PASS;
			}
			PhotoData photo = stack.get(ModComponents.PHOTO);
			if (photo == null) {
				return InteractionResult.PASS;
			}
			Minecraft.getInstance().gui.setScreen(new PhotoScreen(photo.id()));
			return InteractionResult.SUCCESS;
		});

		// Using an album in hand opens it for editing; the screen reads the live item so server updates show.
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() || !player.getItemInHand(hand).is(ModItems.ALBUM)) {
				return InteractionResult.PASS;
			}
			Minecraft.getInstance().gui.setScreen(AlbumScreen.editing(() -> heldAlbum(Minecraft.getInstance().player)));
			return InteractionResult.SUCCESS;
		});

		// An album on a lectern: the server sends its contents and we show them read-only.
		ClientPlayNetworking.registerGlobalReceiver(AlbumViewPayload.TYPE,
			(payload, ctx) -> ctx.client().gui.setScreen(AlbumScreen.reading(payload.contents())));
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
