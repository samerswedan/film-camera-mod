package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.pipeline.RenderTarget;

import net.minecraft.client.renderer.SkyRenderer;

import filmcamera.client.tripod.TimerTarget;

/** The sky keeps the main frame buffer it was made with; during a self-timer's frame it draws into the off-screen one. */
@Mixin(SkyRenderer.class)
abstract class TimerSkyMixin {
	@Shadow
	@Final
	private RenderTarget renderTarget;

	@Redirect(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SkyRenderer;renderTarget:Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
	private RenderTarget filmcamera$offScreenSky(SkyRenderer sky) {
		return TimerTarget.redirect(renderTarget);
	}
}
