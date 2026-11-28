package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import filmcamera.camera.RaisePath;
import filmcamera.client.camera.CameraInput;
import filmcamera.item.CameraItem;

/** Raising the camera: the held camera lifts straight up to the middle of your view, then comes in to your eye. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class RaiseHandMixin {
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER, ordinal = 0))
	private void filmcamera$raise(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot,
		InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack,
		SubmitNodeCollector submitNodeCollector, int lightCoords, CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND || !(itemStack.getItem() instanceof CameraItem) || playerState.avatarRenderState == null) {
			return;
		}
		double progress = CameraInput.STATE.raiseProgress(CameraInput.now());
		if (progress <= 0) {
			return;
		}
		double[] path = RaisePath.at(progress);
		float invert = playerState.avatarRenderState.mainArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
		// The item rests at (0.56, -0.52, -0.72): lift it so its viewfinder is in the middle, then bring it in to the eye.
		poseStack.translate(-0.66F * invert * (float) path[RaisePath.ACROSS], 0.33F * (float) path[RaisePath.UP], 0.45F * (float) path[RaisePath.IN]);
	}
}
