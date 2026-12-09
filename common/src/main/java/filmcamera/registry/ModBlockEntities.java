package filmcamera.registry;

import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntityType;

import filmcamera.FilmCamera;
import filmcamera.platform.Registrar;
import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.block.TripodBlockEntity;

public final class ModBlockEntities {
	private ModBlockEntities() {
	}

	public static BlockEntityType<DarkroomTableBlockEntity> DARKROOM_TABLE;

	public static BlockEntityType<TripodBlockEntity> TRIPOD;

	public static void register(Registrar registrar) {
		DARKROOM_TABLE = registrar.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			ResourceKey.create(Registries.BLOCK_ENTITY_TYPE, FilmCamera.id("darkroom_table")),
			new BlockEntityType<>(DarkroomTableBlockEntity::new, Set.of(ModBlocks.DARKROOM_TABLE)));
		TRIPOD = registrar.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			ResourceKey.create(Registries.BLOCK_ENTITY_TYPE, FilmCamera.id("tripod")),
			new BlockEntityType<>(TripodBlockEntity::new, Set.of(ModBlocks.TRIPOD)));
	}
}
