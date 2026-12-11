package filmcamera.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.flash.FlashCharge;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModSounds;

/**
 * A flash unit. It goes onto a camera like an item into a bundle, and glowstone dust goes into it the same way (each
 * dust is {@link FlashCharge#PER_DUST} flashes).
 */
public class FlashItem extends Item {
	public FlashItem(Item.Properties properties) {
		super(properties);
	}

	public static int charges(ItemStack flash) {
		return FlashCharge.clamp(flash.getOrDefault(ModComponents.FLASH_CHARGE, 0));
	}

	/**
	 * Charges a flash from {@code dust}, using only the dust that fits.
	 *
	 * @return the new charge, or -1 if nothing was used
	 */
	public static int charge(int charges, ItemStack dust) {
		if (!dust.is(Items.GLOWSTONE_DUST)) {
			return -1;
		}
		int use = FlashCharge.dustToUse(charges, dust.getCount());
		if (use == 0) {
			return -1;
		}
		dust.shrink(use);
		return FlashCharge.afterDust(charges, use);
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
		if (action != ClickAction.PRIMARY) {
			return false;
		}
		int charged = charge(charges(self), other);
		if (charged < 0) {
			return false;
		}
		self.set(ModComponents.FLASH_CHARGE, charged);
		CameraItem.play(player, ModSounds.CHARGE_FLASH);
		carried.set(other);
		return true;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		builder.accept(Component.translatable("filmcamera.tooltip.flash_charge", charges(stack), FlashCharge.MAX).withStyle(ChatFormatting.GRAY));
		if (FlashCharge.canTakeDust(charges(stack))) {
			builder.accept(Component.translatable("filmcamera.tooltip.uses_glowstone").withStyle(ChatFormatting.GRAY));
		}
	}
}
