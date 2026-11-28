package filmcamera.registry;

import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import filmcamera.FilmCamera;
import filmcamera.block.DarkroomTableBlock;
import filmcamera.block.DeveloperCauldronBlock;
import filmcamera.film.FilmType;

public final class ModBlocks {
	private ModBlocks() {
	}

	/** Printing station: developed film + paper → photo prints. */
	public static final Block DARKROOM_TABLE = register("darkroom_table", DarkroomTableBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).lightLevel(s -> 3));

	/** Water cauldron with sulfur added: develops black & white film. */
	public static final Block BW_DEVELOPER_CAULDRON = register("bw_developer_cauldron",
		p -> new DeveloperCauldronBlock(FilmType.BLACK_AND_WHITE, p), BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON));

	/** Black & white bath with cinnabar added: develops color film. */
	public static final Block COLOR_DEVELOPER_CAULDRON = register("color_developer_cauldron",
		p -> new DeveloperCauldronBlock(FilmType.COLOR, p), BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON));

	static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, FilmCamera.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
	}
}
