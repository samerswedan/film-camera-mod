package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import filmcamera.client.camera.CameraToEye;
import filmcamera.client.camera.RemoteCameraPoses;
import filmcamera.item.CameraItem;

/**
 * A player looking through their camera, seen from outside: the camera is drawn at their eye like a
 * spyglass, so the lens points where they look (on the hand it would turn with the raised arm and face them).
 */
@Mixin(AvatarRenderer.class)
abstract class CameraToEyeExtractMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL"))
	private void filmcamera$cameraToEye(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		ItemStack held = entity.getMainHandItem();
		boolean toEye = !state.isUsingItem && held.getItem() instanceof CameraItem && RemoteCameraPoses.isRaised(entity);
		((CameraToEye) state).filmcamera$setCameraToEye(toEye);
		if (toEye) {
			Minecraft.getInstance().getItemModelResolver().updateForLiving(state.heldOnHead, held, ItemDisplayContext.HEAD, entity);
		}
	}
}
