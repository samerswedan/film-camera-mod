package filmcamera.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;

import filmcamera.develop.DeveloperInteractions;
import filmcamera.film.FilmType;

/** A cauldron holding developer: levels 1–3 like water. Rain doesn't top it up. */
public class DeveloperCauldronBlock extends LayeredCauldronBlock {
	private final FilmType bathType;

	public DeveloperCauldronBlock(FilmType bathType, BlockBehaviour.Properties properties) {
		super(Biome.Precipitation.NONE, new CauldronInteraction.Dispatcher(), properties);
		this.bathType = bathType;
	}

	/** Which film this bath develops. */
	public FilmType bathType() {
		return bathType;
	}

	/** Picking a bath gives a cauldron: there is no item for a bath. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return new ItemStack(Items.CAULDRON);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		InteractionResult result = DeveloperInteractions.useOnBath(this, stack, state, level, pos, player, hand);
		return result != null ? result : super.useItemOn(stack, state, level, pos, player, hand, hit);
	}
}
