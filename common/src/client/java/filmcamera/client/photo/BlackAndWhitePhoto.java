package filmcamera.client.photo;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import filmcamera.FilmCamera;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;

/** Item model condition {@code filmcamera:black_and_white_photo}: the stack is a print from black and white film. */
public record BlackAndWhitePhoto() implements ConditionalItemModelProperty {
	public static final net.minecraft.resources.Identifier ID = FilmCamera.id("black_and_white_photo");
	public static final MapCodec<BlackAndWhitePhoto> MAP_CODEC = MapCodec.unit(new BlackAndWhitePhoto());

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext displayContext) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		return photo != null && photo.type() == FilmType.BLACK_AND_WHITE;
	}

	@Override
	public MapCodec<BlackAndWhitePhoto> type() {
		return MAP_CODEC;
	}
}
