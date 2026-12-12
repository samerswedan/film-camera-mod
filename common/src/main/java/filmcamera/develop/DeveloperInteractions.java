package filmcamera.develop;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;


import filmcamera.FilmCamera;
import filmcamera.block.DeveloperCauldronBlock;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.FilmRollItem;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.platform.Platform;

/** Mixing developer baths in cauldrons and developing exposed film in them. */
public final class DeveloperInteractions {
	public static final TagKey<Item> SULFUR = TagKey.create(Registries.ITEM, FilmCamera.id("developer_sulfur"));
	public static final TagKey<Item> CINNABAR = TagKey.create(Registries.ITEM, FilmCamera.id("developer_cinnabar"));

	private DeveloperInteractions() {
	}

	public static void register() {
		Platform.get().onServerStopping(ServerPhotos::stop);
		Platform.get().onUseBlock((player, level, hand, hit) -> {
			if (player.isSpectator()) {
				return InteractionResult.PASS;
			}
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (!state.is(Blocks.WATER_CAULDRON)) {
				return InteractionResult.PASS;
			}
			ItemStack stack = player.getItemInHand(hand);
			if (stack.is(SULFUR)) {
				convert(level, hit.getBlockPos(), state, ModBlocks.BW_DEVELOPER_CAULDRON, stack, player);
				return InteractionResult.SUCCESS;
			}
			if (stack.is(CINNABAR) || stack.getItem() instanceof FilmRollItem roll && roll.stage() == FilmRollItem.Stage.EXPOSED) {
				tell(player, level, "filmcamera.develop.needs_sulfur");
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}

	/**
	 * Handles an item used on a developer bath. Returns null when the item means nothing to the bath,
	 * so the caller falls back to default cauldron behaviour.
	 */
	public static @Nullable InteractionResult useOnBath(DeveloperCauldronBlock bath, ItemStack stack, BlockState state, Level level,
			BlockPos pos, Player player, InteractionHand hand) {
		if (stack.is(CINNABAR)) {
			if (bath.bathType() == FilmType.BLACK_AND_WHITE) {
				convert(level, pos, state, ModBlocks.COLOR_DEVELOPER_CAULDRON, stack, player);
			} else {
				tell(player, level, "filmcamera.develop.already_color");
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(SULFUR)) {
			// Sulfur makes the bath; more does nothing. Say so rather than eat the click silently.
			tell(player, level, "filmcamera.develop.already_developer");
			return InteractionResult.SUCCESS;
		}
		if (stack.is(Items.BUCKET)) {
			pourAway(level, pos, player);
			return InteractionResult.SUCCESS;
		}
		if (!(stack.getItem() instanceof FilmRollItem roll) || roll.stage() != FilmRollItem.Stage.EXPOSED) {
			return null;
		}
		if (roll.type() != bath.bathType()) {
			tell(player, level, "filmcamera.develop.wrong_bath");
			return InteractionResult.SUCCESS;
		}
		if (level instanceof ServerLevel serverLevel) {
			develop(serverLevel, roll.type(), stack, player, hand);
			LayeredCauldronBlock.lowerFillLevel(state, level, pos);
			level.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6F, 1.2F);
		}
		return InteractionResult.SUCCESS;
	}

	private static void develop(ServerLevel level, FilmType type, ItemStack exposed, Player player, InteractionHand hand) {
		FilmRollContents film = exposed.get(ModComponents.FILM_ROLL);
		ItemStack developed = new ItemStack(ModItems.developedFilm(type));
		if (film != null) {
			PhotoStore store = ServerPhotos.get(level.getServer());
			// The image processing runs on a background thread; the developed roll is handed over now and
			// its photos become available to clients as each frame finishes.
			ServerPhotos.developer(level.getServer()).develop(store, film.frames(), FilmLook.forType(type), (frame, result) -> {
				if (result == PhotoStore.DevelopResult.MISSING || result == PhotoStore.DevelopResult.CORRUPT) {
					FilmCamera.LOGGER.warn("Frame {} could not be developed: {}", frame, result);
				}
			});
			developed.set(ModComponents.FILM_ROLL, film);
		}
		exposed.shrink(1);
		if (exposed.isEmpty()) {
			player.setItemInHand(hand, developed);
		} else {
			player.getInventory().placeItemBackInInventory(developed, Prediction.SERVER_ONLY);
		}
	}

	private static void convert(Level level, BlockPos pos, BlockState from, Block to, ItemStack stack, Player player) {
		if (level.isClientSide()) {
			return;
		}
		BlockState next = to.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, from.getValue(LayeredCauldronBlock.LEVEL));
		level.setBlockAndUpdate(pos, next);
		level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(next));
		level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 1.4F);
		stack.consume(1, player);
	}

	/** An empty bucket tips the bath out, however full it is, and stays empty: developer can't be carried. */
	private static void pourAway(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return;
		}
		level.setBlockAndUpdate(pos, Blocks.CAULDRON.defaultBlockState());
		level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
		level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
		player.awardStat(Stats.USE_CAULDRON);
	}

	private static void tell(Player player, Level level, String key) {
		if (!level.isClientSide()) {
			player.sendOverlayMessage(Component.translatable(key));
		}
	}
}
