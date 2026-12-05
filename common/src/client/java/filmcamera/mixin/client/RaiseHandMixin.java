package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import filmcamera.camera.RaisePose;
import filmcamera.client.camera.CameraInput;
import filmcamera.item.CameraItem;

/** Raising the camera: the held camera lifts to the middle of your view, turning to face ahead, then comes in to your eye. */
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
		// Lift the camera to your eye, turning it from how it's held to face straight ahead, with its viewfinder's
		// eyepiece on your line of sight. RaisePose has the numbers.
		RaisePose.Pose pose = RaisePose.at(progress, playerState.avatarRenderState.mainArm == HumanoidArm.RIGHT);
		double[] move = pose.move(), pivot = pose.pivot();
		poseStack.translate((float) (move[0] + pivot[0]), (float) (move[1] + pivot[1]), (float) (move[2] + pivot[2]));
		poseStack.rotateDegrees(Axis.YP, (float) pose.yaw());
		poseStack.rotateDegrees(Axis.XP, (float) pose.pitch());
		poseStack.translate((float) -pivot[0], (float) -pivot[1], (float) -pivot[2]);
	}
}
