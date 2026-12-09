package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

import filmcamera.camera.CameraState;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.tripod.TripodView;

/**
 * Looking through the camera, the lens sets the field of view, whatever the player's FOV setting; it glides in as the
 * camera comes up and back out as it goes down. Panorama screenshots keep vanilla's 90°, which their cube faces need.
 */
@Mixin(Camera.class)
abstract class CameraFovMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void filmcamera$lens(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (((Camera) (Object) this).isPanoramicMode()) {
			return;
		}
		if (TripodView.isCapturing()) {
			// A self-timer's frame: the tripod's lens, whatever the player is doing.
			Window window = Minecraft.getInstance().getWindow();
			cir.setReturnValue((float) CameraState.lensFov(TripodView.captureFocalMm(), window.getWidth(), window.getHeight()));
			return;
		}
		long now = CameraInput.now();
		if (CameraInput.STATE.raiseProgress(now) > 0) {
			Window window = Minecraft.getInstance().getWindow();
			cir.setReturnValue((float) CameraInput.STATE.viewFov(cir.getReturnValueF(), window.getWidth(), window.getHeight(), now));
		}
	}
}
