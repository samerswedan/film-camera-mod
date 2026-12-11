package filmcamera.found;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import filmcamera.platform.Platform;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Puts found photos into vanilla loot. Chests get a pool of their own that gives a found print about one time in
 * {@link #CHEST_ONE_IN}; a brushed block gives one item, so archaeology gets one more entry in its pool, as likely as
 * one of its sherds.
 */
public final class FoundLoot {
	public static final int CHEST_ONE_IN = 10;

	private static final Map<ResourceKey<LootTable>, List<FoundPhotos.Set>> CHESTS = Map.of(
		vanilla("chests/ancient_city"), List.of(FoundPhotos.Set.ANCIENT, FoundPhotos.Set.EXPLORER_LAST),
		vanilla("chests/abandoned_mineshaft"), List.of(FoundPhotos.Set.EXPLORER_EARLY),
		vanilla("chests/shipwreck_supply"), List.of(FoundPhotos.Set.EXPLORER_EARLY),
		vanilla("chests/ruined_portal"), List.of(FoundPhotos.Set.EXPLORER_EARLY));
	private static final List<ResourceKey<LootTable>> ARCHAEOLOGY = List.of(
		vanilla("archaeology/trail_ruins_rare"), vanilla("archaeology/desert_pyramid"));

	private FoundLoot() {
	}

	public static void register() {
		Platform.get().onLootTableLoad(FoundLoot::edit);
	}

	public static void edit(ResourceKey<LootTable> key, Platform.LootTableEditor editor) {
		List<FoundPhotos.Set> sets = CHESTS.get(key);
		if (sets != null) {
			List<FoundPhotos.Photo> photos = new ArrayList<>();
			sets.forEach(set -> photos.addAll(FoundPhotos.in(set)));
			editor.addPool(chestPool(photos));
		} else if (ARCHAEOLOGY.contains(key)) {
			editor.addToEveryPool(archaeologyEntry(FoundPhotos.in(FoundPhotos.Set.ANCIENT)));
		}
	}

	/** One roll: each photo weighs 1, and nothing weighs the rest, so one roll in {@link #CHEST_ONE_IN} gives a print. */
	public static LootPool chestPool(List<FoundPhotos.Photo> photos) {
		LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
		photos.forEach(photo -> pool.add(print(photo)));
		pool.add(EmptyLootItem.emptyItem().setWeight((CHEST_ONE_IN - 1) * photos.size()));
		return pool.build();
	}

	/** A single weight-1 entry that, when chosen, gives one of the photos at random. */
	public static LootPoolEntryContainer.Builder<?> archaeologyEntry(List<FoundPhotos.Photo> photos) {
		LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
		photos.forEach(photo -> pool.add(print(photo)));
		return NestedLootTable.inlineLootTable(LootTable.lootTable().withPool(pool).build()).setWeight(1);
	}

	private static LootPoolEntryContainer.Builder<?> print(FoundPhotos.Photo photo) {
		return LootItem.lootTableItem(ModItems.PHOTO).apply(SetComponentsFunction.setComponent(ModComponents.PHOTO, photo.data()));
	}

	private static ResourceKey<LootTable> vanilla(String path) {
		return ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(path));
	}
}
