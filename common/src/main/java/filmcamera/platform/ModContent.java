package filmcamera.platform;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

import filmcamera.registry.ModBlockEntities;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.registry.ModMenus;
import filmcamera.registry.ModSounds;

/**
 * Everything the mod adds to the built-in registries, registry by registry, in the order they must go in. A loader
 * that registers everything at once runs them in this order; one that opens registries one at a time runs each
 * entry's consumer when its registry opens.
 */
public final class ModContent {
	private ModContent() {
	}

	public static final List<Map.Entry<ResourceKey<? extends Registry<?>>, Consumer<Registrar>>> ORDER = List.of(
		Map.entry(Registries.SOUND_EVENT, ModSounds::register),
		Map.entry(Registries.DATA_COMPONENT_TYPE, ModComponents::register),
		Map.entry(Registries.BLOCK, ModBlocks::register),
		Map.entry(Registries.BLOCK_ENTITY_TYPE, ModBlockEntities::register),
		Map.entry(Registries.MENU, ModMenus::register),
		Map.entry(Registries.ITEM, ModItems::register),
		Map.entry(Registries.LOOT_FUNCTION_TYPE, filmcamera.watched.WatchedLoot::registerFunction));

	/** Registers everything now, in order. */
	public static void registerAll(Registrar registrar) {
		for (var entry : ORDER) {
			entry.getValue().accept(registrar);
		}
	}
}
