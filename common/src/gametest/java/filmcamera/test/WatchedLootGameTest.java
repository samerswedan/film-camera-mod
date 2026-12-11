package filmcamera.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.watched.WaitingPictures.Picture;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedLoot;
import filmcamera.watched.WatchedPrints;

/**
 * Watched prints in chests: only for the player who opens it, only pictures of them taken in the chest's dimension,
 * only once they are a day old; never for a chest opened with no player; about one chest in eight.
 */
public class WatchedLootGameTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final String NETHER = "minecraft:the_nether";
	private static final long DAY = WatchedPrints.TICKS_PER_DAY;

	/** A table holding only the watched pool, at one in one, so every opening tries for a print. */
	private static LootTable alwaysTable() {
		return LootTable.lootTable().withPool(WatchedLoot.poolBuilder(1)).build();
	}

	private static Picture picture(GameTestHelper helper, String dimension, long ageTicks) {
		return new Picture(UUID.randomUUID(), helper.getLevel().getGameTime() - ageTicks, dimension, 0, 64, 0);
	}

	/** Fills a chest in the test structure from {@code table}, as vanilla does when {@code opener} opens it (null: a hopper). */
	private static List<ItemStack> openChest(GameTestHelper helper, LootTable table, ServerPlayer opener, long seed) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
		LootParams.Builder params = new LootParams.Builder(helper.getLevel())
			.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(pos)));
		if (opener != null) {
			params.withLuck(opener.getLuck()).withParameter(LootContextParams.THIS_ENTITY, opener);
		}
		table.fill(chest, params.create(LootContextParamSets.CHEST), seed);
		return contents(chest);
	}

	private static List<ItemStack> contents(ChestBlockEntity chest) {
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < chest.getContainerSize(); i++) {
			if (!chest.getItem(i).isEmpty()) {
				items.add(chest.getItem(i));
			}
		}
		return items;
	}

	/** Rolls a table as a chest in {@code level} would, for {@code opener}. */
	private static List<ItemStack> roll(ServerLevel level, LootTable table, ServerPlayer opener, long seed) {
		LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
			.withParameter(LootContextParams.THIS_ENTITY, opener).create(LootContextParamSets.CHEST);
		List<ItemStack> items = new ArrayList<>(table.getRandomItems(params, seed));
		items.removeIf(ItemStack::isEmpty);
		return items;
	}

	private static Optional<PhotoData> watchedPrint(List<ItemStack> items) {
		return items.stream().map(stack -> stack.get(ModComponents.PHOTO)).filter(p -> p != null && p.watched()).findFirst();
	}

	@ModGameTest
	public void anOverworldChestGivesTheOpenersOverworldPicture(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		Picture picture = picture(helper, OVERWORLD, 2 * DAY);
		data.add(a.getUUID(), picture);
		List<ItemStack> items = openChest(helper, alwaysTable(), a, 1);
		helper.assertValueEqual(items.size(), 1, "one stack");
		PhotoData photo = watchedPrint(items).orElseThrow();
		helper.assertValueEqual(photo.id(), picture.id(), "that picture");
		helper.assertValueEqual(photo.watchedDay(), Optional.of(WatchedPrints.day(picture.takenAt())), "its day");
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 0, "taken off A's list");
		helper.succeed();
	}

	@ModGameTest
	public void anOverworldChestNeverGivesANetherPicture(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(a.getUUID(), picture(helper, NETHER, 2 * DAY));
		helper.assertValueEqual(openChest(helper, alwaysTable(), a, 1).size(), 0, "nothing in the chest");
		helper.assertValueEqual(data.count(a.getUUID(), NETHER), 1, "the Nether picture still waits");
		helper.succeed();
	}

	@ModGameTest
	public void aNetherChestGivesANetherPicture(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		var server = helper.getLevel().getServer();
		WatchedData data = WatchedData.get(server);
		Picture overworld = picture(helper, OVERWORLD, 3 * DAY);
		Picture nether = picture(helper, NETHER, 2 * DAY);
		data.add(a.getUUID(), overworld);
		data.add(a.getUUID(), nether);
		List<ItemStack> items = roll(server.getLevel(Level.NETHER), alwaysTable(), a, 1);
		helper.assertValueEqual(watchedPrint(items).orElseThrow().id(), nether.id(), "the Nether picture");
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 1, "the Overworld one still waits");
		helper.succeed();
	}

	@ModGameTest
	public void anotherPlayerNeverGetsYourPicture(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		ServerPlayer b = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(a.getUUID(), picture(helper, OVERWORLD, 2 * DAY));
		helper.assertValueEqual(openChest(helper, alwaysTable(), b, 1).size(), 0, "nothing for B");
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 1, "A's list unchanged");
		helper.succeed();
	}

	@ModGameTest
	public void aPictureUnderADayOldIsNotGiven(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(a.getUUID(), picture(helper, OVERWORLD, DAY - 100));
		helper.assertValueEqual(openChest(helper, alwaysTable(), a, 1).size(), 0, "nothing yet");
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 1, "it still waits");
		helper.succeed();
	}

	@ModGameTest
	public void aChestOpenedWithNoPlayerGivesNothing(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(a.getUUID(), picture(helper, OVERWORLD, 2 * DAY));
		helper.assertValueEqual(openChest(helper, alwaysTable(), null, 1).size(), 0, "nothing for a hopper");
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 1, "the list unchanged");
		helper.succeed();
	}

	@ModGameTest
	public void withTheFeatureOffNoChestGivesOne(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(a.getUUID(), picture(helper, OVERWORLD, 2 * DAY));
		boolean was = FilmCamera.config().watchedPhotos;
		try {
			FilmCamera.config().watchedPhotos = false;
			helper.assertValueEqual(openChest(helper, alwaysTable(), a, 1).size(), 0, "nothing while off");
		} finally {
			FilmCamera.config().watchedPhotos = was;
		}
		helper.assertValueEqual(data.count(a.getUUID(), OVERWORLD), 1, "kept for later");
		helper.succeed();
	}

	/** A real chest of a vanilla table, opened by a player through vanilla's own unpacking, can hold their print. */
	@ModGameTest
	public void aRealChestOpenedByThePlayerCanHoldTheirPrint(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		Picture picture = picture(helper, OVERWORLD, 2 * DAY);
		data.add(a.getUUID(), picture);
		BlockPos pos = new BlockPos(2, 1, 2);
		for (long seed = 0; seed < 400; seed++) {
			helper.setBlock(pos, Blocks.AIR);
			helper.setBlock(pos, Blocks.CHEST);
			ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
			chest.setLootTable(vanilla("chests/abandoned_mineshaft"), seed);
			chest.unpackLootTable(a);
			Optional<PhotoData> print = watchedPrint(contents(chest));
			if (print.isPresent()) {
				helper.assertValueEqual(print.get().id(), picture.id(), "the opener's picture");
				helper.succeed();
				return;
			}
		}
		helper.fail("no print in 400 mineshaft chests");
	}

	/** Abandoned camps keep their loot in barrels: a camp barrel opened by the player can hold their print too. */
	@ModGameTest
	public void anAbandonedCampBarrelCanHoldTheirPrint(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		Picture picture = picture(helper, OVERWORLD, 2 * DAY);
		data.add(a.getUUID(), picture);
		BlockPos pos = new BlockPos(3, 1, 3);
		for (long seed = 0; seed < 400; seed++) {
			helper.setBlock(pos, Blocks.AIR);
			helper.setBlock(pos, Blocks.BARREL);
			var barrel = helper.getBlockEntity(pos, net.minecraft.world.level.block.entity.BarrelBlockEntity.class);
			barrel.setLootTable(vanilla("chests/abandoned_camp_common_chest"), seed);
			barrel.unpackLootTable(a);
			List<ItemStack> items = new ArrayList<>();
			for (int i = 0; i < barrel.getContainerSize(); i++) {
				if (!barrel.getItem(i).isEmpty()) {
					items.add(barrel.getItem(i));
				}
			}
			Optional<PhotoData> print = watchedPrint(items);
			if (print.isPresent()) {
				helper.assertValueEqual(print.get().id(), picture.id(), "the opener's picture");
				helper.succeed();
				return;
			}
		}
		helper.fail("no print in 400 abandoned camp barrels");
	}

	/** A watched print is named a Strange Photograph; an ordinary print stays a Photograph. */
	@ModGameTest
	public void aWatchedPrintIsAStrangePhotograph(GameTestHelper helper) {
		ItemStack watched = filmcamera.watched.WatchedPrints.print(java.util.UUID.randomUUID(), 3);
		ItemStack ordinary = new ItemStack(filmcamera.registry.ModItems.PHOTO);
		ordinary.set(ModComponents.PHOTO, new PhotoData(java.util.UUID.randomUUID(), filmcamera.film.FilmType.COLOR));
		helper.assertValueEqual(key(watched), "item.filmcamera.strange_photo", "a watched print's name");
		helper.assertValueEqual(key(ordinary), "item.filmcamera.photo", "an ordinary print's name");
		helper.succeed();
	}

	private static String key(ItemStack stack) {
		return stack.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "?";
	}

	@ModGameTest
	public void theNewStructuresAreListed(GameTestHelper helper) {
		for (String table : List.of("chests/abandoned_camp_common_chest", "chests/abandoned_camp_secret_chest",
			"chests/underwater_ruin_small", "chests/underwater_ruin_big", "chests/stronghold_crossing",
			"chests/ancient_city_ice_box", "chests/simple_dungeon")) {
			helper.assertTrue(WatchedLoot.CHESTS.contains(vanilla(table)), table + " listed");
		}
		for (String table : List.of("chests/village/village_plains_house", "chests/spawn_bonus_chest",
			"chests/trial_chambers/supply", "chests/jungle_temple_dispenser")) {
			helper.assertFalse(WatchedLoot.CHESTS.contains(vanilla(table)), table + " left out");
		}
		helper.succeed();
	}

	@ModGameTest
	public void everyListedTableExists(GameTestHelper helper) {
		var registries = helper.getLevel().getServer().reloadableRegistries();
		for (ResourceKey<LootTable> key : WatchedLoot.CHESTS) {
			helper.assertFalse(registries.getLootTable(key) == LootTable.EMPTY, key + " exists");
		}
		helper.succeed();
	}

	@ModGameTest
	public void aboutOneChestInEightHoldsAPrint(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		WatchedData data = WatchedData.get(level.getServer());
		LootTable mineshaft = level.getServer().reloadableRegistries().getLootTable(vanilla("chests/abandoned_mineshaft"));
		int rolls = 2000, prints = 0;
		for (long seed = 0; seed < rolls; seed++) {
			if (data.count(a.getUUID(), OVERWORLD) == 0) {
				data.add(a.getUUID(), picture(helper, OVERWORLD, 2 * DAY));
			}
			if (watchedPrint(roll(level, mineshaft, a, seed)).isPresent()) {
				prints++;
			}
		}
		double rate = prints / (double) rolls;
		helper.assertTrue(rate >= 0.09 && rate <= 0.16, "rate " + rate);
		helper.succeed();
	}

	private static ResourceKey<LootTable> vanilla(String path) {
		return ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(path));
	}
}
