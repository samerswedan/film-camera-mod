package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;

import filmcamera.client.camera.CameraInput;

/** While looking through the camera, the scroll wheel changes the focal length instead of the hotbar slot. */
@Mixin(MouseHandler.class)
abstract class MouseScrollMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void filmcamera$focalLength(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (handle == minecraft.getWindow().handle() && yoffset != 0 && CameraInput.isLookingThrough(minecraft)) {
			// Scaled as vanilla scales it before moving the hotbar, so the lens turns like the hotbar does.
			boolean discrete = minecraft.options.discreteMouseScroll().get();
			double sensitivity = minecraft.options.mouseWheelSensitivity().get();
			CameraInput.STATE.scroll((discrete ? Math.signum(yoffset) : yoffset) * sensitivity);
			ci.cancel();
		}
	}
}
