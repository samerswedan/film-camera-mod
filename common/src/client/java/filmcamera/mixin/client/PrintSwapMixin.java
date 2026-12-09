package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * A print in hand gains and loses its develop marks as it develops in. Vanilla treats a component coming or going as
 * a different item and drops the hand to swap it (only a component's value changing can be ignored), so the print
 * would dip out of view as it started developing and again as it finished. Prints that differ only in those marks
 * are the same print: they are swapped in place.
 */
@Mixin(FirstPersonHandsAndItems.class)
abstract class PrintSwapMixin {
	@Inject(method = "shouldInstantlyReplaceVisibleItem", at = @At("HEAD"), cancellable = true)
	private void filmcamera$samePrint(ItemStack visible, ItemStack expected, LocalPlayer player, CallbackInfoReturnable<Boolean> cir) {
		if (visible != expected && visible.is(ModItems.PHOTO) && expected.is(ModItems.PHOTO)
			&& ItemStack.matches(withoutMarks(visible), withoutMarks(expected))) {
			cir.setReturnValue(true);
		}
	}

	private static ItemStack withoutMarks(ItemStack print) {
		ItemStack copy = print.copy();
		copy.remove(ModComponents.UNDEVELOPED);
		copy.remove(ModComponents.DEVELOPING);
		return copy;
	}
}
