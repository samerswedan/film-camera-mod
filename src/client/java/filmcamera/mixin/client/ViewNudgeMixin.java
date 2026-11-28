package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import filmcamera.client.camera.CameraInput;

/** Winding the film on with your eye at the viewfinder tips the view slightly, then it settles back. */
@Mixin(GameRenderer.class)
abstract class ViewNudgeMixin {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void filmcamera$advanceNudge(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		if (!CameraInput.STATE.raised) {
			return;
		}
		float degrees = (float) CameraInput.STATE.advanceNudgeDegrees(CameraInput.now());
		if (degrees != 0) {
			poseStack.rotateDegrees(Axis.ZP, degrees);
			poseStack.rotateDegrees(Axis.XP, degrees * 0.5F);
		}
	}
}
