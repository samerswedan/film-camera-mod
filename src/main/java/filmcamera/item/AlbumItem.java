package filmcamera.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import filmcamera.album.AlbumContents;
import filmcamera.registry.ModComponents;

/** Photo album: holds up to {@link AlbumContents#MAX} photos with captions. Opening it is client-side. */
public class AlbumItem extends Item {
	public AlbumItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
		int count = stack.getOrDefault(ModComponents.ALBUM, AlbumContents.EMPTY).entries().size();
		builder.accept(Component.translatable("filmcamera.tooltip.album_photos", count, AlbumContents.MAX).withStyle(ChatFormatting.GRAY));
	}
}
