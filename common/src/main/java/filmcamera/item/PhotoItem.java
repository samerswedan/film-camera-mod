package filmcamera.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;

/** A printed photo. Viewing it full-screen is added in the client layer. */
public class PhotoItem extends Item {
	public PhotoItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		if (photo != null) {
			builder.accept(Component.translatable("filmcamera.film_type." + photo.type().serializedName()).withStyle(ChatFormatting.GRAY));
		} else {
			builder.accept(Component.translatable("filmcamera.tooltip.blank_photo").withStyle(ChatFormatting.GRAY));
		}
	}
}
