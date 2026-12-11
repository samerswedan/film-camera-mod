package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;

import filmcamera.client.camera.CameraInput;
import filmcamera.client.tripod.TripodView;

/**
 * Once the camera is at your eye the held item isn't drawn: you are looking through it. While it is still
 * on its way up or down, the hand is drawn (moved by RaiseHandMixin). Looking through a tripod, or taking a
 * self-timer's frame from one, no hand is drawn at all. Hooked where the hands are submitted rather than in
 * GameRenderer, because shader packs (Iris) draw the hands in a pass of their own that calls this directly.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HideHandMixin {
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void filmcamera$hideWhileRaised(CallbackInfo ci) {
		if (CameraInput.STATE.raiseProgress(CameraInput.now()) >= 1.0 || TripodView.isViewing() || TripodView.isCapturing()) {
			ci.cancel();
		}
	}
}
