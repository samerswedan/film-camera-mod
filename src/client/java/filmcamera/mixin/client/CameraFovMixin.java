package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;

import filmcamera.client.camera.CameraInput;

/** Narrows the field of view while looking through a zoomed camera. */
@Mixin(Camera.class)
abstract class CameraFovMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void filmcamera$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (CameraInput.STATE.raised) {
			cir.setReturnValue((float) (cir.getReturnValueF() * CameraInput.STATE.fovMultiplier()));
		}
	}
}
