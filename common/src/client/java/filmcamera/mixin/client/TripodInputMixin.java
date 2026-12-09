package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;

import filmcamera.client.tripod.TripodView;

/** Looking through a tripod, the movement keys do nothing: you're bent over the camera. Sneaking leaves (TripodView). */
@Mixin(KeyboardInput.class)
abstract class TripodInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void filmcamera$standStill(CallbackInfo ci) {
		if (TripodView.isViewing()) {
			keyPresses = Input.EMPTY;
			moveVector = Vec2.ZERO;
		}
	}
}
