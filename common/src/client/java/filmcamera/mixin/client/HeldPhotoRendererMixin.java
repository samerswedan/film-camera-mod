package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.item.ItemStack;

import filmcamera.client.photo.PrintLook;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * A photo in hand is held like a map: two-handed and tilting with your view when the other hand is free,
 * one-handed otherwise, on a white print border instead of map paper; a worn print, whose picture is its whole sheet,
 * on that picture.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HeldPhotoRendererMixin {

	private static boolean filmcamera$isPhoto(ItemStack stack) {
		return stack.is(ModItems.PHOTO) && stack.has(ModComponents.PHOTO);
	}

	// Vanilla asks itemStack.has(MAP_ID); NeoForge patches that to itemStack.getItem() instanceof MapItem. One of the
	// two is there on each loader, and the injector needs at least one.
	@ModifyExpressionValue(method = "submitArmWithItem", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;has(Lnet/minecraft/core/component/DataComponentType;)Z"),
		@At(value = "CONSTANT", args = "classValue=net/minecraft/world/item/MapItem")})
	private boolean filmcamera$holdPhotoLikeAMap(boolean isMap, @Local(argsOnly = true) ItemStack itemStack) {
		return isMap || filmcamera$isPhoto(itemStack);
	}

	@ModifyExpressionValue(method = "renderMap",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;MAP_BACKGROUND_CHECKERBOARD:Lnet/minecraft/client/renderer/rendertype/RenderType;"))
	private RenderType filmcamera$printBorder(RenderType background, @Local(argsOnly = true) ItemStack itemStack) {
		if (!filmcamera$isPhoto(itemStack)) {
			return background;
		}
		return RenderTypes.text(PrintLook.heldSheet(itemStack));
	}
}
