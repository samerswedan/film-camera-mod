package filmcamera.registry;

import java.util.function.Function;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import filmcamera.FilmCamera;
import filmcamera.platform.Registrar;
import filmcamera.block.DarkroomTableBlock;
import filmcamera.block.DeveloperCauldronBlock;
import filmcamera.block.TripodBlock;
import filmcamera.film.FilmType;

public final class ModBlocks {
	private ModBlocks() {
	}

	/** Printing station: developed film + paper → photo prints. */
	public static Block DARKROOM_TABLE;

	/** Water cauldron with sulfur added: develops black & white film. */
	public static Block BW_DEVELOPER_CAULDRON;

	/** Black & white bath with cinnabar added: develops color film. */
	public static Block COLOR_DEVELOPER_CAULDRON;

	/** Holds a camera steady: look through it, or set its self-timer. */
	public static Block TRIPOD;

	public static void register(Registrar registrar) {
		DARKROOM_TABLE = block(registrar, "darkroom_table", DarkroomTableBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).lightLevel(s -> 3));
		BW_DEVELOPER_CAULDRON = block(registrar, "bw_developer_cauldron",
			p -> new DeveloperCauldronBlock(FilmType.BLACK_AND_WHITE, p), BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON));
		COLOR_DEVELOPER_CAULDRON = block(registrar, "color_developer_cauldron",
			p -> new DeveloperCauldronBlock(FilmType.COLOR, p), BlockBehaviour.Properties.ofLegacyCopy(Blocks.CAULDRON));
		TRIPOD = block(registrar, "tripod", TripodBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.WOOD).noOcclusion());
	}

	private static Block block(Registrar registrar, String name, Function<BlockBehaviour.Properties, Block> factory,
		BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, FilmCamera.id(name));
		return registrar.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}
}
