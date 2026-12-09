package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.pipeline.RenderTarget;

import net.minecraft.client.renderer.GameRenderer;

import filmcamera.client.tripod.TimerTarget;

/**
 * While a self-timer's frame is drawn, anyone asking for the game's main frame buffer (the world renderer, the frame
 * graph) is given the off-screen one instead. GameRenderer's own code reads its field directly and is unaffected.
 */
@Mixin(GameRenderer.class)
abstract class TimerTargetMixin {
	@Shadow
	public abstract RenderTarget mainRenderTarget();

	@Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
	private void filmcamera$offScreen(CallbackInfoReturnable<RenderTarget> cir) {
		if (TimerTarget.isActive()) {
			cir.setReturnValue(TimerTarget.redirect(null));
		}
	}
}
