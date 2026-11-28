package filmcamera.test;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.print.DarkroomMenu;
import filmcamera.print.PrintService;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class PrintGameTest {
	private static final BlockPos POS = new BlockPos(1, 1, 1);
	private static final List<UUID> FRAMES = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

	private static ItemStack developedColor() {
		ItemStack film = new ItemStack(ModItems.DEVELOPED_COLOR_FILM);
		film.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, FRAMES, 16));
		return film;
	}

	@GameTest
	public void printMakesPhoto(GameTestHelper helper) {
		ItemStack photo = PrintService.print(developedColor(), 1);
		helper.assertTrue(photo.is(ModItems.PHOTO), "photo item");
		helper.assertValueEqual(photo.get(ModComponents.PHOTO), new PhotoData(FRAMES.get(1), FilmType.COLOR), "photo data");
		helper.succeed();
	}

	@GameTest
	public void printOutOfRangeIsEmpty(GameTestHelper helper) {
		helper.assertTrue(PrintService.print(developedColor(), 3).isEmpty(), "index 3 of 3");
		helper.assertTrue(PrintService.print(developedColor(), -1).isEmpty(), "index -1");
		helper.succeed();
	}

	@GameTest
	public void printNeedsDevelopedFilm(GameTestHelper helper) {
		ItemStack exposed = new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL);
		exposed.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, FRAMES, 16));
		helper.assertTrue(PrintService.print(exposed, 0).isEmpty(), "exposed roll can't print");
		helper.assertTrue(PrintService.print(new ItemStack(Items.PAPER), 0).isEmpty(), "paper can't print");
		helper.succeed();
	}

	@GameTest
	public void menuPrintConsumesPaper(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomMenu.FILM_SLOT, developedColor());
		table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 2));
		DarkroomMenu menu = (DarkroomMenu) table.createMenu(1, player.getInventory(), player);

		helper.assertTrue(menu.clickMenuButton(player, DarkroomMenu.BUTTON_NEXT), "next frame");
		helper.assertValueEqual(menu.selectedFrame(), 1, "selected after next");
		helper.assertTrue(menu.clickMenuButton(player, DarkroomMenu.BUTTON_PRINT), "first print");
		helper.assertTrue(menu.clickMenuButton(player, DarkroomMenu.BUTTON_PRINT), "second print");
		helper.assertFalse(menu.clickMenuButton(player, DarkroomMenu.BUTTON_PRINT), "no paper left");

		ItemStack out = table.getItem(DarkroomMenu.OUTPUT_SLOT);
		helper.assertTrue(out.is(ModItems.PHOTO), "photo in output");
		helper.assertValueEqual(out.getCount(), 2, "two copies stacked");
		helper.assertValueEqual(out.get(ModComponents.PHOTO).id(), FRAMES.get(1), "printed the selected frame");
		helper.assertTrue(table.getItem(DarkroomMenu.PAPER_SLOT).isEmpty(), "paper used up");
		helper.assertTrue(table.getItem(DarkroomMenu.FILM_SLOT).is(ModItems.DEVELOPED_COLOR_FILM), "film stays");
		helper.succeed();
	}

	@GameTest
	public void frameSelectionWrapsWithinRoll(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomMenu.FILM_SLOT, developedColor());
		DarkroomMenu menu = (DarkroomMenu) table.createMenu(1, player.getInventory(), player);

		menu.clickMenuButton(player, DarkroomMenu.BUTTON_PREVIOUS);
		helper.assertValueEqual(menu.selectedFrame(), 2, "previous from first wraps to last");
		menu.clickMenuButton(player, DarkroomMenu.BUTTON_NEXT);
		helper.assertValueEqual(menu.selectedFrame(), 0, "next from last wraps to first");
		helper.succeed();
	}

	@GameTest
	public void printRefusedWhenOutputHoldsOtherPhoto(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomMenu.FILM_SLOT, developedColor());
		table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 2));
		DarkroomMenu menu = (DarkroomMenu) table.createMenu(1, player.getInventory(), player);

		menu.clickMenuButton(player, DarkroomMenu.BUTTON_PRINT);
		menu.clickMenuButton(player, DarkroomMenu.BUTTON_NEXT);
		helper.assertFalse(menu.clickMenuButton(player, DarkroomMenu.BUTTON_PRINT), "different frame can't stack");
		helper.assertValueEqual(table.getItem(DarkroomMenu.PAPER_SLOT).getCount(), 1, "paper kept");
		helper.succeed();
	}

	@GameTest
	public void breakingDropsContents(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomMenu.FILM_SLOT, developedColor());
		table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 5));

		helper.destroyBlock(POS);

		helper.assertItemEntityPresent(ModItems.DEVELOPED_COLOR_FILM, POS, 2.0);
		helper.assertItemEntityPresent(Items.PAPER, POS, 2.0);
		helper.succeed();
	}
}
