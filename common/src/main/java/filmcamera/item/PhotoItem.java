package filmcamera.item;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.watched.WatchedPrints;
import filmcamera.photo.PhotoData;
import filmcamera.print.PrintDeveloping;
import filmcamera.registry.ModComponents;

/** A printed photo. Viewing it full-screen is added in the client layer. */
public class PhotoItem extends Item {
	public PhotoItem(Item.Properties properties) {
		super(properties);
	}

	/** A watched print, found in a chest, is a Strange Photograph. */
	@Override
	public Component getName(ItemStack stack) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		if (photo != null && photo.watched()) {
			return Component.translatable("item.filmcamera.strange_photo");
		}
		return super.getName(stack);
	}

	/** A print whose fade is over becomes an ordinary print, wherever it is in the inventory. */
	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		PrintDeveloping.apply(stack, level.getGameTime(), false);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		if (photo != null) {
			builder.accept(Component.translatable("filmcamera.film_type." + photo.type().serializedName()).withStyle(ChatFormatting.GRAY));
			photo.photographer().ifPresent(name ->
				builder.accept(Component.translatable("filmcamera.tooltip.taken_by", name).withStyle(ChatFormatting.GRAY)));
			WatchedPrints.note(photo).ifPresent(note -> builder.accept(note.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
		} else {
			builder.accept(Component.translatable("filmcamera.tooltip.blank_photo").withStyle(ChatFormatting.GRAY));
		}
	}
}
