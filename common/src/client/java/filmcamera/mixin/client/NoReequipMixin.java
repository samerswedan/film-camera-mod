package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.InteractionHand;

import filmcamera.item.CameraItem;

/**
 * Right-click on the camera counts as a use, and vanilla answers a use by dropping the held item and bringing it back
 * up (the re-equip bob). That bob ran during the raise, so the camera showed below the face while the viewfinder was
 * already coming in. The camera has its own raise animation, so it skips the bob.
 */
@Mixin(FirstPersonHandsAndItems.class)
abstract class NoReequipMixin {
	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void filmcamera$noBobForCamera(InteractionHand hand, CallbackInfo ci) {
		var player = Minecraft.getInstance().player;
		if (player != null && player.getItemInHand(hand).getItem() instanceof CameraItem) {
			ci.cancel();
		}
	}
}
