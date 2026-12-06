package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.GameRenderer;

import filmcamera.client.camera.CameraInput;
import filmcamera.client.tripod.TripodView;

/**
 * Once the camera is at your eye the held item isn't drawn: you are looking through it. While it is still
 * on its way up or down, the hand is drawn (moved by RaiseHandMixin). Looking through a tripod, or taking a
 * self-timer's frame from one, no hand is drawn at all.
 */
@Mixin(GameRenderer.class)
abstract class HideHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void filmcamera$hideWhileRaised(CallbackInfo ci) {
		if (CameraInput.STATE.raiseProgress(CameraInput.now()) >= 1.0 || TripodView.isViewing() || TripodView.isCapturing()) {
			ci.cancel();
		}
	}
}
