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
import filmcamera.registry.ModComponents;

/** Item model condition {@code filmcamera:worn_photo}: the stack is a watched print, on worn paper. */
public record WornPhoto() implements ConditionalItemModelProperty {
	public static final Identifier ID = FilmCamera.id("worn_photo");
	public static final MapCodec<WornPhoto> MAP_CODEC = MapCodec.unit(new WornPhoto());

	@Override
	public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext displayContext) {
		return WornPrints.isWorn(stack.get(ModComponents.PHOTO));
	}

	@Override
	public MapCodec<WornPhoto> type() {
		return MAP_CODEC;
	}
}
