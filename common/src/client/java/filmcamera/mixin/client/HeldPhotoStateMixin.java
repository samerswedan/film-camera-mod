package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.world.item.ItemStack;

import filmcamera.client.photo.PhotoTextures;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/** Fills the held "map" with the photo, so the vanilla map drawing shows it in your hands. */
@Mixin(FirstPersonHandsAndItems.class)
abstract class HeldPhotoStateMixin {
	@Inject(method = "extractMapRenderState", at = @At("HEAD"), cancellable = true)
	private void filmcamera$photo(LocalPlayer player, ItemStack itemStack, MapRenderState state, CallbackInfoReturnable<Boolean> cir) {
		PhotoData photo = itemStack.is(ModItems.PHOTO) ? itemStack.get(ModComponents.PHOTO) : null;
		if (photo != null) {
			state.texture = PhotoTextures.get(photo.id());
			state.decorations.clear();
			cir.setReturnValue(true);
		}
	}
}
