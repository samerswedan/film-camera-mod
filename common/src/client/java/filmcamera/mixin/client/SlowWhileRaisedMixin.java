package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.phys.Vec2;

import filmcamera.client.camera.CameraInput;

/**
 * With the camera up you walk as you do looking through a spyglass: at the pace of an item in use, and without
 * sprinting. The camera is raised on the client alone (it never starts using the item), so vanilla's own slowdown
 * doesn't see it; this applies the same one. Movement is the client's to decide, so the server agrees.
 */
@Mixin(LocalPlayer.class)
abstract class SlowWhileRaisedMixin {
	private boolean filmcamera$slowedByCamera() {
		LocalPlayer self = (LocalPlayer) (Object) this;
		return CameraInput.STATE.raised && !self.isUsingItem() && !self.isPassenger();
	}

	@ModifyReturnValue(method = "modifyInput", at = @At("RETURN"))
	private Vec2 filmcamera$walkWithTheCameraUp(Vec2 input) {
		return filmcamera$slowedByCamera() ? input.scale(UseEffects.DEFAULT.speedMultiplier()) : input;
	}

	@ModifyReturnValue(method = "isSlowDueToUsingItem", at = @At("RETURN"))
	private boolean filmcamera$noSprintWithTheCameraUp(boolean slow) {
		return slow || filmcamera$slowedByCamera();
	}
}
