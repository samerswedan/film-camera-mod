package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

import filmcamera.client.tripod.TripodView;

/**
 * Looking through a tripod, or taking a self-timer's frame, the view comes from the tripod's head instead of the
 * player's eyes. For the self-timer's frame it also counts as detached, so the player's own body is drawn: they mean to
 * be in the photo. Looking through, it doesn't: the player is behind the camera, not in front of it.
 */
@Mixin(Camera.class)
abstract class TripodCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void filmcamera$fromTripod(float partialTicks, CallbackInfo ci) {
		TripodView.Pose pose = TripodView.pose();
		if (pose == null) {
			return;
		}
		setPosition(pose.pos());
		if (pose.yaw() != null) {
			// A self-timer's frame: the tripod's aim, and the player drawn, since they mean to be in the photo.
			setRotation(pose.yaw(), pose.pitch());
			detached = true;
		}
		// Looking through: the player is behind the camera, so their body isn't drawn (the camera isn't detached).
	}
}
