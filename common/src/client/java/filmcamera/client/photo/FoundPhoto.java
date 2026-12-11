package filmcamera.client.photo;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;

/** Item model condition {@code filmcamera:found_photo}: the stack is a print of one of the found photos. */
public record FoundPhoto() implements ConditionalItemModelProperty {
	public static final Identifier ID = FilmCamera.id("found_photo");
	public static final MapCodec<FoundPhoto> MAP_CODEC = MapCodec.unit(new FoundPhoto());

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext displayContext) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		return photo != null && FoundPrints.isFound(photo.id());
	}

	@Override
	public MapCodec<FoundPhoto> type() {
		return MAP_CODEC;
	}
}
