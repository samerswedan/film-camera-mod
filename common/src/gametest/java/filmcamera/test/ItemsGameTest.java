package filmcamera.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import com.google.common.hash.HashCode;

import net.minecraft.nbt.NbtOps;
import net.minecraft.network.HashedPatchMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.HashOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;


import filmcamera.FilmCamera;
import filmcamera.camera.CameraSlot;
import filmcamera.flash.FlashMode;
import filmcamera.item.CameraHighlights;
import filmcamera.item.CameraTooltip;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.item.FilmRollItem;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class ItemsGameTest {
	/** Every recipe of the mod's is learned by playing, so it shows in the recipe book before it has been crafted. */
	@ModGameTest
	public void everyRecipeCanBeLearned(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var learned = new java.util.HashSet<ResourceKey<net.minecraft.world.item.crafting.Recipe<?>>>();
		server.getAdvancements().getAllAdvancements().forEach(a -> learned.addAll(a.value().rewards().recipes()));
		int recipes = 0;
		for (var recipe : server.getRecipeManager().getRecipes()) {
			if (recipe.id().identifier().getNamespace().equals(FilmCamera.MOD_ID)) {
				recipes++;
				helper.assertTrue(learned.contains(recipe.id()), "nothing teaches " + recipe.id().identifier());
			}
		}
		helper.assertTrue(recipes >= 7, "the mod's recipes are loaded: " + recipes);

		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		player.getInventory().setItem(3, camera);
		net.minecraft.advancements.triggers.CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), camera);
		helper.assertTrue(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, FilmCamera.id("bw_film_roll"))),
			"a camera teaches how to make film");
		helper.succeed();
	}

	/** Tooltips say what state an item is in, never how to use it: the translation keys of each line. */
	@ModGameTest
	public void tooltipsShowStateNotInstructions(GameTestHelper helper) {
		helper.assertValueEqual(tooltipKeys(new ItemStack(ModItems.CAMERA)), List.of(), "empty camera");
		for (var exposed : List.of(ModItems.EXPOSED_BW_FILM_ROLL, ModItems.EXPOSED_COLOR_FILM_ROLL)) {
			ItemStack roll = new ItemStack(exposed);
			FilmType type = ((FilmRollItem) exposed).type();
			roll.set(ModComponents.FILM_ROLL, new FilmRollContents(type, List.of(UUID.randomUUID()), 16));
			helper.assertValueEqual(tooltipKeys(roll), List.of("filmcamera.film_type." + type.serializedName(), "filmcamera.tooltip.frames"),
				"exposed " + type.serializedName() + " film");
		}
		helper.succeed();
	}

	@ModGameTest
	public void cameraTooltipLines(GameTestHelper helper) {
		helper.assertValueEqual(tooltipKeys(FlashGameTest.cameraWithFlash(12, FlashMode.AUTO)),
			List.of("filmcamera.tooltip.flash_mode", "filmcamera.tooltip.uses_glowstone"), "flash with room");
		helper.assertValueEqual(tooltipKeys(FlashGameTest.cameraWithFlash(30, FlashMode.AUTO)),
			List.of("filmcamera.tooltip.flash_mode"), "full flash");
		ItemStack started = FlashGameTest.cameraWithStartedRoll(2);
		helper.assertValueEqual(tooltipKeys(started), List.of(), "started roll, nothing highlighted");
		CameraItem.setHighlight(started, Optional.of(CameraSlot.FILM));
		helper.assertValueEqual(tooltipKeys(started), List.of("filmcamera.tooltip.opening_exposes"), "started roll highlighted");
		helper.succeed();
	}

	@ModGameTest
	public void cameraTooltipImageCarriesContents(GameTestHelper helper) {
		ItemStack camera = FlashGameTest.cameraWithFlash(12, FlashMode.ON);
		helper.assertValueEqual(camera.getItem().getTooltipImage(camera).orElse(null),
			new CameraTooltip(CameraItem.loadedFilm(camera), CameraItem.flash(camera), Optional.empty()), "contents");
		helper.succeed();
	}

	@ModGameTest
	public void looseFlashTooltip(GameTestHelper helper) {
		helper.assertValueEqual(tooltipKeys(FlashGameTest.flash(0)),
			List.of("filmcamera.tooltip.flash_charge", "filmcamera.tooltip.uses_glowstone"), "empty flash");
		helper.assertValueEqual(tooltipKeys(FlashGameTest.flash(32)), List.of("filmcamera.tooltip.flash_charge"), "full flash");
		helper.succeed();
	}

	@SuppressWarnings("deprecation")
	private static List<String> tooltipKeys(ItemStack stack) {
		List<String> keys = new ArrayList<>();
		stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT,
			line -> keys.add(((TranslatableContents) line.getContents()).getKey()), TooltipFlag.NORMAL);
		return keys;
	}

	@ModGameTest
	public void loadFilmSetsLoadedFilm(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack rolls = new ItemStack(ModItems.BW_FILM_ROLL, 3);
		ItemStack leftover = CameraItem.loadFilm(camera, rolls);
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElse(null), FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 16), "loaded film");
		helper.assertValueEqual(leftover.getCount(), 2, "rolls left");
		helper.succeed();
	}

	@ModGameTest
	public void loadFilmRefusedWhenLoaded(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.BW_FILM_ROLL));
		ItemStack color = new ItemStack(ModItems.COLOR_FILM_ROLL, 2);
		ItemStack leftover = CameraItem.loadFilm(camera, color);
		helper.assertValueEqual(leftover.getCount(), 2, "second roll untouched");
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElseThrow().type(), FilmType.BLACK_AND_WHITE, "still B&W");
		helper.succeed();
	}

	@ModGameTest
	public void loadFilmIgnoresNonFilm(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack paper = new ItemStack(ModItems.PHOTO);
		CameraItem.loadFilm(camera, paper);
		helper.assertTrue(CameraItem.loadedFilm(camera).isEmpty(), "camera stays empty");
		helper.succeed();
	}

	@ModGameTest
	public void unloadUnshotGivesFreshRoll(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.BW_FILM_ROLL));
		ItemStack out = CameraItem.unloadFilm(camera);
		helper.assertTrue(out.is(ModItems.BW_FILM_ROLL), "fresh roll back");
		helper.assertTrue(CameraItem.loadedFilm(camera).isEmpty(), "camera empty");
		helper.succeed();
	}

	@ModGameTest
	public void unloadShotGivesExposedRoll(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		var film = FilmRollContents.empty(FilmType.COLOR, 16)
			.withFrame(UUID.randomUUID()).withFrame(UUID.randomUUID()).withFrame(UUID.randomUUID());
		camera.set(ModComponents.LOADED_FILM, film);
		ItemStack out = CameraItem.unloadFilm(camera);
		helper.assertTrue(out.is(ModItems.EXPOSED_COLOR_FILM_ROLL), "exposed color roll");
		helper.assertValueEqual(out.get(ModComponents.FILM_ROLL), film, "frames carried over");
		helper.assertTrue(CameraItem.loadedFilm(camera).isEmpty(), "camera empty");
		helper.succeed();
	}

	@ModGameTest
	public void unloadEmptyCameraGivesNothing(GameTestHelper helper) {
		helper.assertTrue(CameraItem.unloadFilm(new ItemStack(ModItems.CAMERA)).isEmpty(), "nothing to unload");
		helper.succeed();
	}

	@ModGameTest
	public void highlightPayloadSetsTheHighlight(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.COLOR_FILM_ROLL));
		player.getInventory().setItem(0, camera);
		ItemStack stack = player.containerMenu.getSlot(HOTBAR_0).getItem();
		CameraHighlights.apply(player, player.containerMenu.containerId, HOTBAR_0, CameraSlot.FILM.id());
		helper.assertValueEqual(CameraItem.highlight(stack).orElse(null), CameraSlot.FILM, "film highlighted");
		CameraHighlights.apply(player, player.containerMenu.containerId, HOTBAR_0, -1);
		helper.assertTrue(CameraItem.highlight(stack).isEmpty(), "highlight cleared");
		helper.succeed();
	}

	@ModGameTest
	public void badHighlightPayloadsAreIgnored(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.COLOR_FILM_ROLL));
		player.getInventory().setItem(0, camera);
		player.getInventory().setItem(1, new ItemStack(Items.DIRT));
		ItemStack stack = player.containerMenu.getSlot(HOTBAR_0).getItem();
		CameraHighlights.apply(player, player.containerMenu.containerId, -5, 0);
		CameraHighlights.apply(player, player.containerMenu.containerId, 9999, 0);
		CameraHighlights.apply(player, player.containerMenu.containerId, HOTBAR_0, 7);
		CameraHighlights.apply(player, player.containerMenu.containerId, HOTBAR_0 + 1, 0);
		helper.assertTrue(stack.get(ModComponents.CAMERA_HIGHLIGHT) == null, "camera untouched");
		helper.assertTrue(player.containerMenu.getSlot(HOTBAR_0 + 1).getItem().get(ModComponents.CAMERA_HIGHLIGHT) == null, "dirt untouched");
		helper.succeed();
	}

	/** A highlight sent for a menu that has since closed is ignored, not applied to the open menu's slot of that number. */
	@ModGameTest
	public void highlightForAnotherMenuIsIgnored(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.COLOR_FILM_ROLL));
		player.getInventory().setItem(0, camera);
		CameraHighlights.apply(player, player.containerMenu.containerId + 7, HOTBAR_0, CameraSlot.FILM.id());
		helper.assertTrue(CameraItem.highlight(player.containerMenu.getSlot(HOTBAR_0).getItem()).isEmpty(), "ignored");
		helper.succeed();
	}

	/**
	 * The client hashes every stack a click changes with each component's codec, and the server compares the hash with
	 * its own copy. A highlighted camera must hash (a component without a codec crashes the client) and match.
	 */
	@ModGameTest
	public void highlightedCameraHashes(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(HashOps.CRC32C_INSTANCE);
		HashedPatchMap.HashGenerator hasher = component -> ((HashCode) component.encodeValue(ops).getOrThrow()).asInt();
		ItemStack highlighted = FlashGameTest.cameraWithFlash(12, FlashMode.AUTO);
		CameraItem.setHighlight(highlighted, Optional.of(CameraSlot.FLASH));
		HashedPatchMap hash = HashedPatchMap.create(highlighted.getComponentsPatch(), hasher);
		helper.assertTrue(hash.matches(highlighted.copy().getComponentsPatch(), hasher), "server copy matches");
		helper.succeed();
	}

	/** A highlight is never saved: a camera loaded from disk has none. */
	@ModGameTest
	public void highlightIsNotSaved(GameTestHelper helper) {
		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		ItemStack camera = FlashGameTest.cameraWithFlash(12, FlashMode.AUTO);
		CameraItem.setHighlight(camera, Optional.of(CameraSlot.FILM));
		ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, camera).getOrThrow()).getOrThrow();
		helper.assertTrue(CameraItem.highlight(loaded).isEmpty(), "no highlight after loading");
		helper.assertTrue(CameraItem.flash(loaded).isPresent(), "flash kept");
		helper.succeed();
	}

	/** The first hotbar slot in the player's own inventory menu. */
	private static final int HOTBAR_0 = 36;

	@ModGameTest
	public void recipesExist(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (String name : List.of("camera", "bw_film_roll", "color_film_roll", "darkroom_table", "album")) {
			var key = ResourceKey.create(Registries.RECIPE, FilmCamera.id(name));
			helper.assertTrue(recipes.byKey(key).isPresent(), "missing recipe " + name);
		}
		helper.succeed();
	}

	@ModGameTest
	public void darkroomTableItemPlacesTheTable(GameTestHelper helper) {
		helper.assertTrue(net.minecraft.world.item.Item.byBlock(filmcamera.registry.ModBlocks.DARKROOM_TABLE) == ModItems.DARKROOM_TABLE,
			"the table block's item is the mod's table item");
		helper.assertTrue(((net.minecraft.world.item.BlockItem) ModItems.DARKROOM_TABLE).getBlock() == filmcamera.registry.ModBlocks.DARKROOM_TABLE,
			"and that item places the table");
		helper.succeed();
	}

	@ModGameTest
	public void everyItemHasARegistryEntry(GameTestHelper helper) {
		var items = List.of(ModItems.CAMERA, ModItems.BW_FILM_ROLL, ModItems.COLOR_FILM_ROLL, ModItems.EXPOSED_BW_FILM_ROLL,
			ModItems.EXPOSED_COLOR_FILM_ROLL, ModItems.DEVELOPED_BW_FILM, ModItems.DEVELOPED_COLOR_FILM, ModItems.PHOTO,
			ModItems.ALBUM, ModItems.DARKROOM_TABLE);
		for (var item : items) {
			helper.assertTrue(item != null, "an item is not registered");
			var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
			helper.assertValueEqual(key.getNamespace(), FilmCamera.MOD_ID, "namespace of " + key);
		}
		var level = helper.getLevel();
		net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
		var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(ResourceKey.create(Registries.CREATIVE_MODE_TAB, net.minecraft.resources.Identifier.withDefaultNamespace("tools_and_utilities")));
		for (var item : List.of(ModItems.CAMERA, ModItems.BW_FILM_ROLL, ModItems.COLOR_FILM_ROLL, ModItems.ALBUM, ModItems.DARKROOM_TABLE)) {
			long count = tab.getDisplayItems().stream().filter(stack -> stack.is(item)).count();
			helper.assertValueEqual(count, 1L, "copies of " + item + " in Tools & Utilities");
		}
		helper.succeed();
	}

	@ModGameTest
	public void unknownFilmTypeIsAnErrorNotACrash(GameTestHelper helper) {
		var parsed = filmcamera.registry.ModCodecs.FILM_TYPE.parse(com.mojang.serialization.JsonOps.INSTANCE,
			new com.google.gson.JsonPrimitive("sepia"));
		helper.assertTrue(parsed.isError(), "an unknown film type is a parse error");
		var known = filmcamera.registry.ModCodecs.FILM_TYPE.parse(com.mojang.serialization.JsonOps.INSTANCE,
			new com.google.gson.JsonPrimitive("color"));
		helper.assertTrue(known.result().orElse(null) == FilmType.COLOR, "a known one still parses");
		helper.succeed();
	}

	/** What a 3 x 3 crafting grid makes, or empty if it matches no recipe. A null item is an empty slot. */
	private static java.util.Optional<ItemStack> craft(GameTestHelper helper, Item... grid) {
		List<ItemStack> stacks = new ArrayList<>();
		for (Item item : grid) {
			stacks.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
		}
		var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, stacks);
		return helper.getLevel().getServer().getRecipeManager()
			.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel())
			.map(match -> match.value().assemble(input));
	}

	private static final Item OAK = net.minecraft.world.item.Items.OAK_PLANKS;
	private static final Item SPRUCE = net.minecraft.world.item.Items.SPRUCE_PLANKS;
	private static final Item GOLD = net.minecraft.world.item.Items.GOLD_INGOT;
	private static final Item LEATHER = net.minecraft.world.item.Items.LEATHER;
	private static final Item SPYGLASS = net.minecraft.world.item.Items.SPYGLASS;

	@ModGameTest
	public void cameraCraftedFromPlanksGoldAndSpyglass(GameTestHelper helper) {
		var made = craft(helper,
			OAK, GOLD, OAK,
			OAK, SPYGLASS, OAK,
			OAK, OAK, OAK);
		helper.assertTrue(made.isPresent() && made.get().is(ModItems.CAMERA),
			"planks, gold, planks / planks, spyglass, planks / planks x3 makes a camera");
		helper.succeed();
	}

	@ModGameTest
	public void cameraTakesMixedPlanks(GameTestHelper helper) {
		var made = craft(helper,
			SPRUCE, GOLD, OAK,
			OAK, SPYGLASS, SPRUCE,
			OAK, OAK, SPRUCE);
		helper.assertTrue(made.isPresent() && made.get().is(ModItems.CAMERA), "any planks work, even mixed");
		helper.succeed();
	}

	@ModGameTest
	public void cameraNeedsTheGoldOnTop(GameTestHelper helper) {
		var made = craft(helper,
			OAK, OAK, OAK,
			OAK, SPYGLASS, OAK,
			OAK, GOLD, OAK);
		helper.assertTrue(made.isEmpty(), "gold underneath instead of on top makes nothing");
		helper.succeed();
	}

	@ModGameTest
	public void leatherRecipeNoLongerMakesACamera(GameTestHelper helper) {
		// The leather stood for bellows, which the camera no longer has.
		var made = craft(helper,
			OAK, GOLD, OAK,
			LEATHER, SPYGLASS, LEATHER,
			OAK, OAK, OAK);
		helper.assertTrue(made.isEmpty(), "the old leather recipe makes nothing");
		helper.succeed();
	}

	@ModGameTest
	public void oldIronRecipeNoLongerMakesACamera(GameTestHelper helper) {
		Item iron = net.minecraft.world.item.Items.IRON_INGOT;
		var made = craft(helper,
			net.minecraft.world.item.Items.LEVER, iron, net.minecraft.world.item.Items.STONE_BUTTON,
			iron, SPYGLASS, iron,
			null, iron, null);
		helper.assertTrue(made.isEmpty(), "lever, iron, button / iron, spyglass, iron / _, iron, _ is no longer a recipe");
		helper.succeed();
	}

	private static final Item PAPER = net.minecraft.world.item.Items.PAPER;
	private static final Item KELP = net.minecraft.world.item.Items.DRIED_KELP;
	private static final Item NUGGET = net.minecraft.world.item.Items.IRON_NUGGET;

	private static Item dye(net.minecraft.world.item.DyeColor color) {
		return net.minecraft.world.item.Items.DYE.pick(color);
	}

	/** Colour film carries the cyan, magenta and yellow its layers turn into when developed, as real colour film does. */
	@ModGameTest
	public void colourFilmTakesCyanMagentaAndYellow(GameTestHelper helper) {
		var made = craft(helper,
			PAPER, KELP, NUGGET,
			dye(net.minecraft.world.item.DyeColor.CYAN), dye(net.minecraft.world.item.DyeColor.MAGENTA),
			dye(net.minecraft.world.item.DyeColor.YELLOW),
			null, null, null);
		helper.assertTrue(made.isPresent() && made.get().is(ModItems.COLOR_FILM_ROLL) && made.get().getCount() == 2,
			"paper, dried kelp, iron nugget, cyan, magenta and yellow dye make two colour film");
		helper.succeed();
	}

	@ModGameTest
	public void redGreenAndBlueNoLongerMakeColourFilm(GameTestHelper helper) {
		var made = craft(helper,
			PAPER, KELP, NUGGET,
			dye(net.minecraft.world.item.DyeColor.RED), dye(net.minecraft.world.item.DyeColor.GREEN),
			dye(net.minecraft.world.item.DyeColor.BLUE),
			null, null, null);
		helper.assertTrue(made.isEmpty(), "the old red, green and blue recipe makes nothing");
		helper.succeed();
	}
}
