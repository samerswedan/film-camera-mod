package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.GameRenderer;

import filmcamera.client.camera.CameraInput;

/** The camera is at your eye while you look through it, so the held item isn't drawn. */
@Mixin(GameRenderer.class)
abstract class HideHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void filmcamera$hideWhileRaised(CallbackInfo ci) {
		if (CameraInput.STATE.raised) {
			ci.cancel();
		}
	}
}
