package filmcamera.watched;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import filmcamera.FilmCamera;
import filmcamera.platform.Platform;
import filmcamera.platform.Registrar;
import filmcamera.registry.ModItems;

/**
 * Puts watched prints in structure chests: each listed chest table gets a pool of its own that, one time in
 * {@code watchedChestOneIn}, tries for a print. The print is the oldest waiting picture of the player who opened the
 * chest, taken in the chest's dimension at least a day ago; with none, or no player, the try gives nothing.
 */
public final class WatchedLoot {
	/** The chest tables that can hold a watched print: Overworld, Nether and End structures, barrels included
	 * (abandoned camps keep theirs in barrels). Villages and trial chambers are left out. */
	public static final List<ResourceKey<LootTable>> CHESTS = List.of(
		vanilla("chests/abandoned_mineshaft"),
		vanilla("chests/shipwreck_supply"), vanilla("chests/shipwreck_map"), vanilla("chests/shipwreck_treasure"),
		vanilla("chests/desert_pyramid"), vanilla("chests/jungle_temple"),
		vanilla("chests/pillager_outpost"), vanilla("chests/igloo_chest"),
		vanilla("chests/stronghold_corridor"), vanilla("chests/stronghold_library"),
		vanilla("chests/woodland_mansion"), vanilla("chests/ancient_city"), vanilla("chests/buried_treasure"),
		vanilla("chests/nether_bridge"),
		vanilla("chests/bastion_treasure"), vanilla("chests/bastion_other"), vanilla("chests/bastion_bridge"),
		vanilla("chests/bastion_hoglin_stable"),
		vanilla("chests/end_city_treasure"),
		vanilla("chests/ruined_portal"),
		vanilla("chests/abandoned_camp_common_chest"), vanilla("chests/abandoned_camp_secret_chest"),
		vanilla("chests/underwater_ruin_small"), vanilla("chests/underwater_ruin_big"),
		vanilla("chests/stronghold_crossing"), vanilla("chests/ancient_city_ice_box"),
		vanilla("chests/simple_dungeon"));

	private WatchedLoot() {
	}

	public static void registerFunction(Registrar registrar) {
		registrar.register(BuiltInRegistries.LOOT_FUNCTION_TYPE,
			ResourceKey.create(Registries.LOOT_FUNCTION_TYPE, FilmCamera.id("watched_photo")), WatchedPhotoFunction.CODEC);
	}

	public static void register() {
		Platform.get().onLootTableLoad((key, editor) -> {
			if (CHESTS.contains(key)) {
				editor.addPool(pool(FilmCamera.config().watchedChestOneIn));
			}
		});
	}

	/** One roll: a try for a watched print weighs 1, nothing weighs the rest. */
	public static LootPool pool(int oneIn) {
		return poolBuilder(oneIn).build();
	}

	/** {@link #pool}, unbuilt, as a table builder takes it. */
	public static LootPool.Builder poolBuilder(int oneIn) {
		LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
			.add(LootItem.lootTableItem(ModItems.PHOTO).apply(watchedPhoto()));
		if (oneIn > 1) {
			pool.add(EmptyLootItem.emptyItem().setWeight(oneIn - 1));
		}
		return pool;
	}

	public static LootItemConditionalFunction.Builder<?> watchedPhoto() {
		return WatchedPhotoFunction.builder();
	}

	/** Turns the stack into the opener's oldest ready picture from this dimension, or into nothing. */
	public static final class WatchedPhotoFunction extends LootItemConditionalFunction {
		public static final MapCodec<WatchedPhotoFunction> CODEC = RecordCodecBuilder.mapCodec(
			i -> commonFields(i).apply(i, WatchedPhotoFunction::new));

		WatchedPhotoFunction(Optional<Holder<LootItemCondition>> condition) {
			super(condition);
		}

		static LootItemConditionalFunction.Builder<?> builder() {
			return simpleBuilder(WatchedPhotoFunction::new);
		}

		@Override
		public MapCodec<WatchedPhotoFunction> codec() {
			return CODEC;
		}

		@Override
		protected ItemStack run(ItemStack stack, LootContext context) {
			if (!FilmCamera.config().watchedPhotos) {
				return ItemStack.EMPTY;
			}
			Entity opener = context.getOptional(LootContextParams.THIS_ENTITY);
			if (!(opener instanceof ServerPlayer player)) {
				return ItemStack.EMPTY;
			}
			ServerLevel level = context.getLevel();
			return WatchedData.get(level.getServer())
				.takeOldest(player.getUUID(), WatchedShots.dimension(level.dimension()), level.getGameTime(), WatchedPrints.TICKS_PER_DAY)
				.map(picture -> WatchedPrints.print(picture.id(), WatchedPrints.day(picture.takenAt())))
				.orElse(ItemStack.EMPTY);
		}
	}

	private static ResourceKey<LootTable> vanilla(String path) {
		return ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(path));
	}
}
