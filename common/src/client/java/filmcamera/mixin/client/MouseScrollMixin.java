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
			CameraInput.STATE.scroll(yoffset);
			ci.cancel();
		}
	}
}
