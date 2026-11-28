package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;

import filmcamera.client.render.PhotoFrameRenderer;

/** A photo in a frame is drawn like a map: flat and filling the frame. */
@Mixin(ItemFrameRenderer.class)
abstract class ItemFrameRendererMixin {
	@Shadow
	@Final
	private BlockModelResolver blockModelResolver;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ItemFrame;Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;F)V", at = @At("TAIL"))
	private void filmcamera$photo(ItemFrame entity, ItemFrameRenderState state, float partialTicks, CallbackInfo ci) {
		PhotoFrameRenderer.apply(entity.getItem(), state, blockModelResolver);
	}
}
