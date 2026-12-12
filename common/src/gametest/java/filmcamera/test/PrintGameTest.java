package filmcamera.test;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;


import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.print.DarkroomMenu;
import filmcamera.print.PrintDeveloping;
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

	@ModGameTest
	public void printMakesPhoto(GameTestHelper helper) {
		ItemStack photo = PrintService.print(developedColor(), 1);
		helper.assertTrue(photo.is(ModItems.PHOTO), "photo item");
		helper.assertValueEqual(photo.get(ModComponents.PHOTO), new PhotoData(FRAMES.get(1), FilmType.COLOR), "photo data");
		helper.succeed();
	}

	@ModGameTest
	public void printSaysWhoTookIt(GameTestHelper helper) {
		ItemStack film = new ItemStack(ModItems.DEVELOPED_COLOR_FILM);
		film.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, FRAMES, 16, List.of("Alex", "", "Sam")));
		ItemStack byAlex = PrintService.print(film, 0);
		helper.assertValueEqual(byAlex.get(ModComponents.PHOTO).photographer(), java.util.Optional.of("Alex"), "named frame");
		helper.assertValueEqual(PrintService.print(film, 1).get(ModComponents.PHOTO).photographer(), java.util.Optional.<String>empty(),
			"frame taken in single player");
		java.util.List<String> lines = new java.util.ArrayList<>();
		byAlex.getItem().appendHoverText(byAlex, net.minecraft.world.item.Item.TooltipContext.EMPTY,
			net.minecraft.world.item.component.TooltipDisplay.DEFAULT, line -> lines.add(line.getString()),
			net.minecraft.world.item.TooltipFlag.NORMAL);
		helper.assertTrue(lines.stream().anyMatch(l -> l.contains("Alex")), "tooltip names the photographer: " + lines);
		helper.succeed();
	}

	@ModGameTest
	public void printOutOfRangeIsEmpty(GameTestHelper helper) {
		helper.assertTrue(PrintService.print(developedColor(), 3).isEmpty(), "index 3 of 3");
		helper.assertTrue(PrintService.print(developedColor(), -1).isEmpty(), "index -1");
		helper.succeed();
	}

	@ModGameTest
	public void printNeedsDevelopedFilm(GameTestHelper helper) {
		ItemStack exposed = new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL);
		exposed.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, FRAMES, 16));
		helper.assertTrue(PrintService.print(exposed, 0).isEmpty(), "exposed roll can't print");
		helper.assertTrue(PrintService.print(new ItemStack(Items.PAPER), 0).isEmpty(), "paper can't print");
		helper.succeed();
	}

	private static DarkroomMenu open(GameTestHelper helper, ServerPlayer player, ItemStack film, int paper) {
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomMenu.FILM_SLOT, film);
		table.setItem(DarkroomMenu.PAPER_SLOT, paper > 0 ? new ItemStack(Items.PAPER, paper) : ItemStack.EMPTY);
		DarkroomMenu menu = (DarkroomMenu) table.createMenu(1, player.getInventory(), player);
		menu.broadcastChanges();
		return menu;
	}

	private static int photosIn(ServerPlayer player, UUID frame) {
		int count = 0;
		for (ItemStack stack : player.getInventory()) {
			PhotoData photo = stack.get(ModComponents.PHOTO);
			if (photo != null && photo.id().equals(frame)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	@ModGameTest
	public void takingPrintConsumesPaper(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 2);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);

		helper.assertTrue(menu.clickMenuButton(player, 1), "select frame 2");
		helper.assertValueEqual(menu.selectedFrame(), 1, "selected");
		menu.broadcastChanges();
		ItemStack result = menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem();
		helper.assertTrue(result.is(ModItems.PHOTO), "print waits in the result slot");
		helper.assertValueEqual(result.get(ModComponents.PHOTO).id(), FRAMES.get(1), "of the selected frame");
		helper.assertValueEqual(table.getItem(DarkroomMenu.PAPER_SLOT).getCount(), 2, "showing it uses no paper");

		menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertValueEqual(menu.getCarried().getCount(), 1, "took one print");
		helper.assertValueEqual(table.getItem(DarkroomMenu.PAPER_SLOT).getCount(), 1, "taking it used one paper");
		menu.broadcastChanges();
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().is(ModItems.PHOTO), "next print waits");

		menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertValueEqual(menu.getCarried().getCount(), 2, "took a second print onto the first");
		helper.assertTrue(table.getItem(DarkroomMenu.PAPER_SLOT).isEmpty(), "paper used up");
		menu.broadcastChanges();
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().isEmpty(), "no paper, no print");
		helper.assertTrue(table.getItem(DarkroomMenu.FILM_SLOT).is(ModItems.DEVELOPED_COLOR_FILM), "film stays");
		helper.succeed();
	}

	@ModGameTest
	public void selectingFrameOutOfRangeIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 0);
		helper.assertFalse(menu.clickMenuButton(player, 3), "frame 4 of 3");
		helper.assertFalse(menu.clickMenuButton(player, -1), "frame -1");
		helper.assertTrue(menu.clickMenuButton(player, 2), "frame 3 of 3");
		helper.assertValueEqual(menu.selectedFrame(), 2, "selected the last frame");
		helper.succeed();
	}

	@ModGameTest
	public void shiftClickPrintsAllPaper(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 3);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		helper.assertValueEqual(photosIn(player, FRAMES.get(0)), 3, "three prints in the inventory");
		helper.assertTrue(table.getItem(DarkroomMenu.PAPER_SLOT).isEmpty(), "all the paper used");
		menu.broadcastChanges();
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().isEmpty(), "nothing left to take");
		helper.succeed();
	}

	@ModGameTest
	public void noPrintWithoutFilmOrPaper(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 0);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().isEmpty(), "film but no paper");
		table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 2));
		menu.broadcastChanges();
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().is(ModItems.PHOTO), "film and paper");
		table.setItem(DarkroomMenu.FILM_SLOT, ItemStack.EMPTY);
		menu.broadcastChanges();
		helper.assertTrue(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().isEmpty(), "paper but the film taken out");
		menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
		helper.assertTrue(menu.getCarried().isEmpty(), "nothing to take");
		helper.assertValueEqual(table.getItem(DarkroomMenu.PAPER_SLOT).getCount(), 2, "paper kept");
		helper.succeed();
	}

	@ModGameTest
	public void shorterRollResetsSelection(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 1);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		menu.clickMenuButton(player, 2);
		UUID only = UUID.randomUUID();
		ItemStack shortRoll = new ItemStack(ModItems.DEVELOPED_COLOR_FILM);
		shortRoll.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, List.of(only), 16));
		table.setItem(DarkroomMenu.FILM_SLOT, shortRoll);
		menu.broadcastChanges();
		helper.assertValueEqual(menu.selectedFrame(), 0, "back to the first frame");
		helper.assertValueEqual(menu.getSlot(DarkroomMenu.RESULT_SLOT).getItem().get(ModComponents.PHOTO).id(), only, "prints that frame");
		helper.succeed();
	}

	@ModGameTest
	public void leftoverPrintGivenBackOnOpen(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		ItemStack old = PrintService.print(developedColor(), 2);
		old.setCount(3);
		table.setItem(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT, old);
		table.createMenu(1, player.getInventory(), player);
		helper.assertValueEqual(photosIn(player, FRAMES.get(2)), 3, "old prints handed back");
		helper.assertTrue(table.getItem(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT).isEmpty(), "and gone from the table");
		helper.succeed();
	}

	@ModGameTest
	public void leftoverPrintDroppedWhenCreativeInventoryIsFull(GameTestHelper helper) {
		// Creative's Inventory.add deletes what doesn't fit, so a full creative inventory must not swallow old prints.
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		// The mock player is creative and spawns at world spawn; bring it to the test so drops land near it.
		player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(POS.above())));
		for (int slot = 0; slot < 36; slot++) {
			player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
		}
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		ItemStack old = PrintService.print(developedColor(), 2);
		old.setCount(3);
		table.setItem(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT, old);
		table.createMenu(1, player.getInventory(), player);
		int dropped = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				player.getBoundingBox().inflate(4)).stream()
			.filter(e -> e.getItem().is(ModItems.PHOTO)).mapToInt(e -> e.getItem().getCount()).sum();
		helper.assertValueEqual(dropped, 3, "old prints dropped at the player");
		helper.succeed();
	}

	@ModGameTest
	public void negativeSavedFrameIsReadAsZero(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu first = open(helper, player, developedColor(), 1);
		first.removed(player);
		BlockPos at = helper.absolutePos(POS);
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
			"data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {selected_frame:-1}");
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		DarkroomMenu menu = (DarkroomMenu) table.createMenu(2, player.getInventory(), player);
		helper.assertValueEqual(menu.selectedFrame(), 0, "selected frame after loading -1");
		helper.succeed();
	}

	@ModGameTest
	public void spectatorsLeaveOldPrintsInTheTable(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
			new com.mojang.authlib.GameProfile(UUID.randomUUID(), "test-spectator"), false);
		ServerPlayer spectator = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
			@Override
			public net.minecraft.world.level.GameType gameMode() {
				return net.minecraft.world.level.GameType.SPECTATOR;
			}
		};
		var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, spectator, cookie);
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		DarkroomTableBlockEntity table = helper.getBlockEntity(POS, DarkroomTableBlockEntity.class);
		table.setItem(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT, PrintService.print(developedColor(), 1));
		table.createMenu(1, spectator.getInventory(), spectator);
		helper.assertTrue(table.getItem(DarkroomTableBlockEntity.LEGACY_PRINT_SLOT).is(ModItems.PHOTO), "old print still in the table");
		helper.assertValueEqual(photosIn(spectator, FRAMES.get(1)), 0, "prints the spectator took");
		helper.succeed();
	}

	@ModGameTest
	public void shiftClickMovesOtherItemsBetweenInventoryAndHotbar(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getInventory().setItem(9, new ItemStack(Items.STONE, 5)); // first slot of the main inventory
		DarkroomMenu menu = open(helper, player, ItemStack.EMPTY, 0);
		int mainStart = DarkroomMenu.RESULT_SLOT + 1;
		menu.quickMoveStack(player, mainStart);
		helper.assertTrue(player.getInventory().getItem(9).isEmpty(), "the stone left the main inventory");
		int inHotbar = 0;
		for (int slot = 0; slot < 9; slot++) {
			if (player.getInventory().getItem(slot).is(Items.STONE)) {
				inHotbar += player.getInventory().getItem(slot).getCount();
			}
		}
		helper.assertValueEqual(inHotbar, 5, "stone in the hotbar");
		int hotbarStart = mainStart + 27;
		int stoneSlot = -1;
		for (int i = hotbarStart; i < hotbarStart + 9; i++) {
			if (menu.getSlot(i).getItem().is(Items.STONE)) {
				stoneSlot = i;
			}
		}
		menu.quickMoveStack(player, stoneSlot);
		int inMain = 0;
		for (int slot = 9; slot < 36; slot++) {
			if (player.getInventory().getItem(slot).is(Items.STONE)) {
				inMain += player.getInventory().getItem(slot).getCount();
			}
		}
		helper.assertValueEqual(inMain, 5, "and back to the main inventory");
		helper.succeed();
	}

	@ModGameTest
	public void printIsUndeveloped(GameTestHelper helper) {
		ItemStack print = PrintService.print(developedColor(), 1);
		helper.assertTrue(print.has(ModComponents.UNDEVELOPED), "a new print is undeveloped");
		helper.assertFalse(print.has(ModComponents.DEVELOPING), "and not developing yet");
		helper.succeed();
	}

	@ModGameTest
	public void heldPrintStartsDeveloping(GameTestHelper helper) {
		startsDevelopingIn(helper, InteractionHand.MAIN_HAND);
	}

	@ModGameTest
	public void offHandStartsItToo(GameTestHelper helper) {
		startsDevelopingIn(helper, InteractionHand.OFF_HAND);
	}

	private static void startsDevelopingIn(GameTestHelper helper, InteractionHand hand) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long before = helper.getLevel().getGameTime();
		player.setItemInHand(hand, PrintService.print(developedColor(), 1));
		helper.runAfterDelay(2, () -> {
			ItemStack held = player.getItemInHand(hand);
			helper.assertFalse(held.has(ModComponents.UNDEVELOPED), "no longer undeveloped once held");
			Long since = held.get(ModComponents.DEVELOPING);
			helper.assertTrue(since != null && since >= before && since <= helper.getLevel().getGameTime(),
				"developing since the tick it was held, got " + since);
			helper.succeed();
		});
	}

	@ModGameTest
	public void developedPrintIsPlainAndStacks(GameTestHelper helper) {
		ItemStack print = PrintService.print(developedColor(), 1);
		PrintDeveloping.apply(print, 100, true);
		helper.assertValueEqual(print.get(ModComponents.DEVELOPING), 100L, "started at tick 100");
		PrintDeveloping.apply(print, 179, true);
		helper.assertTrue(print.has(ModComponents.DEVELOPING), "still developing at tick 179");
		PrintDeveloping.apply(print, 180, true);
		helper.assertFalse(print.has(ModComponents.DEVELOPING), "plain after 80 ticks");
		ItemStack plain = PrintService.print(developedColor(), 1);
		plain.remove(ModComponents.UNDEVELOPED);
		helper.assertTrue(ItemStack.isSameItemSameComponents(print, plain), "stacks with other finished prints of the frame");
		helper.succeed();
	}

	@ModGameTest
	public void movingAPrintKeepsItsStart(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		long start = helper.getLevel().getGameTime() - 10;
		ItemStack print = PrintService.print(developedColor(), 1);
		print.remove(ModComponents.UNDEVELOPED);
		print.set(ModComponents.DEVELOPING, start);
		player.setItemInHand(InteractionHand.OFF_HAND, print);
		helper.runAfterDelay(2, () -> {
			helper.assertValueEqual(player.getItemInHand(InteractionHand.OFF_HAND).get(ModComponents.DEVELOPING), start,
				"moved to the other hand mid-fade, it keeps its start");
			helper.succeed();
		});
	}

	@ModGameTest
	public void staleDevelopingIsClearedInTheInventory(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack print = PrintService.print(developedColor(), 1);
		print.remove(ModComponents.UNDEVELOPED);
		print.set(ModComponents.DEVELOPING, helper.getLevel().getGameTime() - 1000);
		player.getInventory().setItem(20, print);
		print.inventoryTick(helper.getLevel(), player, null);
		helper.assertFalse(print.has(ModComponents.DEVELOPING), "a print whose fade ended unheld is plain in the inventory");
		helper.succeed();
	}

	@ModGameTest
	public void shiftClickedPrintsStackUndeveloped(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		DarkroomMenu menu = open(helper, player, developedColor(), 3);
		menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player);
		int stacks = 0;
		for (ItemStack stack : player.getInventory()) {
			if (stack.is(ModItems.PHOTO)) {
				stacks++;
				helper.assertValueEqual(stack.getCount(), 3, "all three prints in one stack");
				helper.assertTrue(stack.has(ModComponents.UNDEVELOPED), "still undeveloped");
			}
		}
		helper.assertValueEqual(stacks, 1, "stacks of prints");
		helper.succeed();
	}

	@ModGameTest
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

	/** Broken, the table drops itself as well as what was in it, so the paper, lamp and planks aren't lost. */
	@ModGameTest
	public void breakingDropsTheTable(GameTestHelper helper) {
		helper.setBlock(POS, ModBlocks.DARKROOM_TABLE);
		helper.getLevel().destroyBlock(helper.absolutePos(POS), true);   // broken by hand, with drops
		helper.assertItemEntityPresent(ModBlocks.DARKROOM_TABLE.asItem(), POS, 2.0);
		helper.succeed();
	}

	/** Made mostly of planks, the table is quickest to break with an axe. */
	@ModGameTest
	public void theTableIsMinedWithAnAxe(GameTestHelper helper) {
		helper.assertTrue(ModBlocks.DARKROOM_TABLE.defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE),
			"the darkroom table is in mineable/axe");
		helper.succeed();
	}
}
