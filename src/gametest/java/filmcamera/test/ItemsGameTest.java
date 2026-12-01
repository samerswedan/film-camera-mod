package filmcamera.test;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import filmcamera.FilmCamera;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class ItemsGameTest {
	@GameTest
	public void loadFilmSetsLoadedFilm(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack rolls = new ItemStack(ModItems.BW_FILM_ROLL, 3);
		ItemStack leftover = CameraItem.loadFilm(camera, rolls);
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElse(null), FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 16), "loaded film");
		helper.assertValueEqual(leftover.getCount(), 2, "rolls left");
		helper.succeed();
	}

	@GameTest
	public void loadFilmRefusedWhenLoaded(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.BW_FILM_ROLL));
		ItemStack color = new ItemStack(ModItems.COLOR_FILM_ROLL, 2);
		ItemStack leftover = CameraItem.loadFilm(camera, color);
		helper.assertValueEqual(leftover.getCount(), 2, "second roll untouched");
		helper.assertValueEqual(CameraItem.loadedFilm(camera).orElseThrow().type(), FilmType.BLACK_AND_WHITE, "still B&W");
		helper.succeed();
	}

	@GameTest
	public void loadFilmIgnoresNonFilm(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		ItemStack paper = new ItemStack(ModItems.PHOTO);
		CameraItem.loadFilm(camera, paper);
		helper.assertTrue(CameraItem.loadedFilm(camera).isEmpty(), "camera stays empty");
		helper.succeed();
	}

	@GameTest
	public void unloadUnshotGivesFreshRoll(GameTestHelper helper) {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		CameraItem.loadFilm(camera, new ItemStack(ModItems.BW_FILM_ROLL));
		ItemStack out = CameraItem.unloadFilm(camera);
		helper.assertTrue(out.is(ModItems.BW_FILM_ROLL), "fresh roll back");
		helper.assertTrue(CameraItem.loadedFilm(camera).isEmpty(), "camera empty");
		helper.succeed();
	}

	@GameTest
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

	@GameTest
	public void unloadEmptyCameraGivesNothing(GameTestHelper helper) {
		helper.assertTrue(CameraItem.unloadFilm(new ItemStack(ModItems.CAMERA)).isEmpty(), "nothing to unload");
		helper.succeed();
	}

	@GameTest
	public void recipesExist(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (String name : List.of("camera", "bw_film_roll", "color_film_roll", "darkroom_table", "album")) {
			var key = ResourceKey.create(Registries.RECIPE, FilmCamera.id(name));
			helper.assertTrue(recipes.byKey(key).isPresent(), "missing recipe " + name);
		}
		helper.succeed();
	}

	@GameTest
	public void unknownFilmTypeIsAnErrorNotACrash(GameTestHelper helper) {
		var parsed = filmcamera.registry.ModCodecs.FILM_TYPE.parse(com.mojang.serialization.JsonOps.INSTANCE,
			new com.google.gson.JsonPrimitive("sepia"));
		helper.assertTrue(parsed.isError(), "an unknown film type is a parse error");
		var known = filmcamera.registry.ModCodecs.FILM_TYPE.parse(com.mojang.serialization.JsonOps.INSTANCE,
			new com.google.gson.JsonPrimitive("color"));
		helper.assertTrue(known.result().orElse(null) == FilmType.COLOR, "a known one still parses");
		helper.succeed();
	}

	@GameTest
	public void cameraCraftedFromLeverSpyglassAndIron(GameTestHelper helper) {
		var iron = new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
		var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(
			new ItemStack(net.minecraft.world.item.Items.LEVER), iron.copy(), new ItemStack(net.minecraft.world.item.Items.STONE_BUTTON),
			iron.copy(), new ItemStack(net.minecraft.world.item.Items.SPYGLASS), iron.copy(),
			ItemStack.EMPTY, iron.copy(), ItemStack.EMPTY));
		var match = helper.getLevel().getServer().getRecipeManager()
			.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, helper.getLevel());
		helper.assertTrue(match.isPresent(), "lever, iron, button / iron, spyglass, iron / _, iron, _ is a recipe");
		helper.assertTrue(match.get().value().assemble(grid).is(ModItems.CAMERA), "and it makes a camera");
		helper.succeed();
	}
}
