package filmcamera.test;

import java.util.List;
import java.util.Set;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import filmcamera.found.FoundPhotos;
import filmcamera.photo.PhotoData;
import filmcamera.print.PrintDeveloping;
import filmcamera.registry.ModComponents;

public class FoundGameTest {
	private static final int ROLLS = 2000;

	/** What a number of rolls of a table gave: how many rolls held a found print, and which sets those came from. */
	private record Rolls(int withFound, Set<FoundPhotos.Set> sets, boolean alwaysOneStack) {
		double rate() {
			return withFound / (double) ROLLS;
		}
	}

	private static Rolls roll(GameTestHelper helper, String table, boolean archaeology, int rolls) {
		LootTable loot = helper.getLevel().getServer().reloadableRegistries()
			.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(table)));
		LootParams.Builder builder = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO);
		LootParams params;
		if (archaeology) {
			ServerPlayer player = helper.makeMockServerPlayerInLevel();
			params = builder.withParameter(LootContextParams.THIS_ENTITY, player)
				.withParameter(LootContextParams.TOOL, new ItemStack(Items.BRUSH))
				.create(LootContextParamSets.ARCHAEOLOGY);
		} else {
			params = builder.create(LootContextParamSets.CHEST);
		}
		int withFound = 0;
		boolean alwaysOne = true;
		Set<FoundPhotos.Set> sets = new java.util.HashSet<>();
		for (long seed = 0; seed < rolls; seed++) {
			List<ItemStack> items = loot.getRandomItems(params, seed);
			alwaysOne &= items.size() == 1;
			boolean found = false;
			for (ItemStack stack : items) {
				PhotoData photo = stack.get(ModComponents.PHOTO);
				if (photo != null && FoundPhotos.byId(photo.id()).isPresent()) {
					found = true;
					sets.add(FoundPhotos.byId(photo.id()).orElseThrow().set());
				}
			}
			if (found) {
				withFound++;
			}
		}
		return new Rolls(withFound, sets, alwaysOne);
	}

	private static void assertRate(GameTestHelper helper, Rolls rolls, double low, double high, String table) {
		helper.assertTrue(rolls.rate() >= low && rolls.rate() <= high, table + ": found-print rate " + rolls.rate() + " outside " + low + ".." + high);
	}

	@ModGameTest
	public void ancientCityChestsSometimesHoldAFoundPrint(GameTestHelper helper) {
		Rolls rolls = roll(helper, "chests/ancient_city", false, ROLLS);
		assertRate(helper, rolls, 0.06, 0.15, "ancient_city");
		helper.assertTrue(Set.of(FoundPhotos.Set.ANCIENT, FoundPhotos.Set.EXPLORER_LAST).containsAll(rolls.sets()), "ancient city sets " + rolls.sets());
		helper.succeed();
	}

	@ModGameTest
	public void earlyExplorerChestsHoldOnlyEarlyPhotos(GameTestHelper helper) {
		for (String table : List.of("chests/abandoned_mineshaft", "chests/shipwreck_supply", "chests/ruined_portal")) {
			Rolls rolls = roll(helper, table, false, ROLLS);
			assertRate(helper, rolls, 0.06, 0.15, table);
			helper.assertTrue(Set.of(FoundPhotos.Set.EXPLORER_EARLY).containsAll(rolls.sets()), table + " sets " + rolls.sets());
		}
		helper.succeed();
	}

	@ModGameTest
	public void brushingGivesOneItemAndSometimesAnAncientPhoto(GameTestHelper helper) {
		Rolls pyramid = roll(helper, "archaeology/desert_pyramid", true, ROLLS);
		helper.assertTrue(pyramid.alwaysOneStack(), "desert pyramid: one item per brush");
		assertRate(helper, pyramid, 0.07, 0.16, "desert_pyramid");
		helper.assertTrue(Set.of(FoundPhotos.Set.ANCIENT).containsAll(pyramid.sets()), "desert pyramid sets " + pyramid.sets());
		Rolls ruins = roll(helper, "archaeology/trail_ruins_rare", true, ROLLS);
		helper.assertTrue(ruins.alwaysOneStack(), "trail ruins: one item per brush");
		assertRate(helper, ruins, 0.005, 0.12, "trail_ruins_rare");
		helper.assertTrue(Set.of(FoundPhotos.Set.ANCIENT).containsAll(ruins.sets()), "trail ruins sets " + ruins.sets());
		helper.succeed();
	}

	@ModGameTest
	public void otherTablesAreUntouched(GameTestHelper helper) {
		helper.assertValueEqual(roll(helper, "chests/simple_dungeon", false, 500).withFound(), 0, "dungeon found prints");
		helper.succeed();
	}

	@ModGameTest
	public void aFoundPrintNeverDevelopsIn(GameTestHelper helper) {
		for (boolean held : new boolean[] {true, false}) {
			ItemStack print = FoundPhotos.print(FoundPhotos.all().getFirst());
			helper.assertTrue(print.has(ModComponents.PHOTO), "has its photo");
			PrintDeveloping.apply(print, 1000, held);
			helper.assertFalse(print.has(ModComponents.UNDEVELOPED), "no undeveloped mark, held " + held);
			helper.assertFalse(print.has(ModComponents.DEVELOPING), "no developing mark, held " + held);
		}
		helper.succeed();
	}
}
