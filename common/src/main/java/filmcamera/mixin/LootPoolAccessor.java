package filmcamera.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;

/** Lets a loader without a pool-editing API (NeoForge) add an entry to a loaded pool. */
@Mixin(LootPool.class)
public interface LootPoolAccessor {
	@Accessor("entries")
	List<LootPoolEntryContainer> filmcamera$entries();

	@Mutable
	@Accessor("entries")
	void filmcamera$setEntries(List<LootPoolEntryContainer> entries);
}
