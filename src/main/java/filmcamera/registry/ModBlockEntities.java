package filmcamera.registry;

import java.util.Set;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import filmcamera.FilmCamera;
import filmcamera.block.DarkroomTableBlockEntity;

public final class ModBlockEntities {
	private ModBlockEntities() {
	}

	public static final BlockEntityType<DarkroomTableBlockEntity> DARKROOM_TABLE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, FilmCamera.id("darkroom_table"),
		new BlockEntityType<>(DarkroomTableBlockEntity::new, Set.of(ModBlocks.DARKROOM_TABLE)));

	public static void init() {
	}
}
