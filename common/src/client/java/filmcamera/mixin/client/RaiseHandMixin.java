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
		// The item rests at (0.56, -0.52, -0.72): lift it so its viewfinder's eyepiece, at the top right of the camera's
		// back, comes to the middle of your view, then bring it in to the eye. The offsets were tuned from screenshots so
		// the eyepiece is centred as it reaches the eye (perspective pushes it outward as it comes in, so they are a
		// little less than its 1.5 px right and 2.5 px up from the model's centre). The model isn't mirrored in the left
		// hand, so the eyepiece stays right of centre either way.
		float eyepieceRight = 0.25F / 16.0F, eyepieceUp = 2.1F / 16.0F;
		poseStack.translate((-0.66F * invert - eyepieceRight) * (float) path[RaisePath.ACROSS],
			(0.33F - eyepieceUp) * (float) path[RaisePath.UP], 0.45F * (float) path[RaisePath.IN]);
	}
}
