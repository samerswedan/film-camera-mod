package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;

import filmcamera.client.camera.CameraMouseActions;
import filmcamera.client.hint.OutlineHints;

/**
 * Every inventory screen gets the camera's scroll-to-pick next to vanilla's bundle one. Vanilla adds its own in
 * {@code init}, after clearing the list, so ours goes in at the end of it. Slot outlines are remade here too, so a
 * resource pack change shows the next time an inventory opens.
 */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMouseActionsMixin {
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Unique
	private CameraMouseActions filmcamera$cameraActions;

	@Shadow
	protected abstract void addItemSlotMouseAction(ItemSlotMouseAction itemSlotMouseAction);

	@Inject(method = "init", at = @At("TAIL"))
	private void filmcamera$cameraMouseActions(CallbackInfo ci) {
		filmcamera$cameraActions = new CameraMouseActions(menu, (Object) this instanceof CreativeModeInventoryScreen);
		addItemSlotMouseAction(filmcamera$cameraActions);
		OutlineHints.refresh();
	}

	@Inject(method = "onClose", at = @At("HEAD"))
	private void filmcamera$clearHighlights(CallbackInfo ci) {
		if (filmcamera$cameraActions != null) {
			filmcamera$cameraActions.clearAll();
		}
	}
}
