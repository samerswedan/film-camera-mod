package filmcamera.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import filmcamera.client.camera.CameraInput;
import filmcamera.client.camera.ViewfinderOverlay;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.client.print.DarkroomScreen;
import filmcamera.registry.ModMenus;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class FilmCameraClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PhotoTextures.register();
		CameraInput.register();
		ViewfinderOverlay.register();
		MenuScreens.register(ModMenus.DARKROOM, DarkroomScreen::new);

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
	}
}
