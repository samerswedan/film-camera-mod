package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;

import filmcamera.client.camera.ShotCapture;

/**
 * Lets a pending shot read the frame once the world is drawn and before the HUD goes on top: the same moment vanilla
 * takes its world-icon screenshot, so the photo has no viewfinder in it and the viewfinder never has to be hidden.
 */
@Mixin(GameRenderer.class)
abstract class WorldRenderedMixin {
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;tryTakeScreenshotIfNeeded()V"))
	private void filmcamera$worldRendered(CallbackInfo ci) {
		ShotCapture.onWorldRendered(Minecraft.getInstance());
	}
}
