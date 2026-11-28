package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;

import filmcamera.client.camera.ShotCapture;

/** Lets a pending shot read the finished frame once it has rendered without the HUD. */
@Mixin(Minecraft.class)
abstract class FrameEndMixin {
	@Inject(method = "runTick", at = @At("TAIL"))
	private void filmcamera$frameEnd(boolean advanceGameTime, CallbackInfo ci) {
		ShotCapture.onFrameEnd((Minecraft) (Object) this);
	}
}
