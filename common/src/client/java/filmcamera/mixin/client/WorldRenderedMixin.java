package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;

import filmcamera.client.camera.ShotCapture;
import filmcamera.client.watched.WatchedCapture;

/**
 * Lets a pending shot read the frame once the world is drawn and before the HUD goes on top: the same moment vanilla
 * takes its world-icon screenshot, so the photo has no viewfinder in it and the viewfinder never has to be hidden.
 * Also times each whole frame, for the tests that measure what a watched picture costs.
 */
@Mixin(GameRenderer.class)
abstract class WorldRenderedMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void filmcamera$frameStart(CallbackInfo ci) {
		WatchedCapture.FRAMES_FOR_TESTS.frameStart();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void filmcamera$frameEnd(CallbackInfo ci) {
		WatchedCapture.FRAMES_FOR_TESTS.frameEnd();
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;tryTakeScreenshotIfNeeded()V"))
	private void filmcamera$worldRendered(CallbackInfo ci) {
		ShotCapture.onWorldRendered(Minecraft.getInstance());
	}
}
