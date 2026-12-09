package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import filmcamera.client.tripod.TripodView;

/**
 * Looking through a tripod: right-click starts its self-timer instead of using whatever the player faces, and nothing
 * is targeted, so no block outline is drawn into the view (or the photo).
 */
@Mixin(Minecraft.class)
abstract class TripodUseMixin {
	@Shadow
	public HitResult hitResult;

	@Shadow
	public Entity crosshairPickEntity;

	@Shadow
	public LocalPlayer player;

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void filmcamera$timer(CallbackInfo ci) {
		if (TripodView.onUseKey((Minecraft) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "pick", at = @At("TAIL"))
	private void filmcamera$noTarget(float partialTicks, CallbackInfo ci) {
		if ((TripodView.isViewing() || TripodView.isCapturing()) && player != null) {
			hitResult = BlockHitResult.miss(player.getEyePosition(), Direction.UP, player.blockPosition());
			crosshairPickEntity = null;
		}
	}
}
