package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;

import filmcamera.client.camera.RemoteCameraPoses;
import filmcamera.item.CameraItem;

/** Seen from outside, a player looking through their camera holds it up to their eye (the spyglass pose). */
@Mixin(AvatarRenderer.class)
abstract class ArmPoseMixin {
	@Inject(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
		at = @At("HEAD"), cancellable = true)
	private static void filmcamera$cameraUp(Avatar avatar, ItemStack itemInHand, InteractionHand hand, CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
		if (hand == InteractionHand.MAIN_HAND && itemInHand.getItem() instanceof CameraItem && RemoteCameraPoses.isRaised(avatar)) {
			cir.setReturnValue(HumanoidModel.ArmPose.SPYGLASS);
		}
	}
}
