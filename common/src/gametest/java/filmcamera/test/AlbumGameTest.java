package filmcamera.test;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;


import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.album.AlbumService;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class AlbumGameTest {
	private static final BlockPos POS = new BlockPos(1, 1, 1);

	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static void useOnLectern(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockPos abs = helper.absolutePos(POS);
		player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
	}

	private static ItemStack photo(UUID id) {
		ItemStack photo = new ItemStack(ModItems.PHOTO);
		photo.set(ModComponents.PHOTO, new PhotoData(id, FilmType.COLOR));
		return photo;
	}

	private static ItemStack albumWith(UUID... ids) {
		AlbumContents contents = AlbumContents.EMPTY;
		for (UUID id : ids) {
			contents = contents.withAdded(new AlbumEntry(new PhotoData(id, FilmType.COLOR), ""));
		}
		ItemStack album = new ItemStack(ModItems.ALBUM);
		album.set(ModComponents.ALBUM, contents);
		return album;
	}

	@ModGameTest
	public void albumPlacesOnLectern(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.setBlock(POS, Blocks.LECTERN);

		useOnLectern(helper, player, albumWith(UUID.randomUUID()));

		helper.assertBlockProperty(POS, LecternBlock.HAS_BOOK, true);
		LecternBlockEntity lectern = helper.getBlockEntity(POS, LecternBlockEntity.class);
		helper.assertTrue(lectern.getBook().is(ModItems.ALBUM), "lectern holds the album");
		helper.assertTrue(player.getMainHandItem().isEmpty(), "album left the hand");
		helper.succeed();
	}

	@ModGameTest
	public void albumGoesInChiseledBookshelf(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.setBlock(POS, Blocks.CHISELED_BOOKSHELF);
		BlockPos abs = helper.absolutePos(POS);
		Direction front = helper.getBlockState(POS).getValue(ChiseledBookShelfBlock.FACING);
		ItemStack album = albumWith(UUID.randomUUID());
		player.setItemInHand(InteractionHand.MAIN_HAND, album);

		// Click the top-left slot on the front face.
		Vec3 hit = Vec3.atCenterOf(abs).relative(front, 0.5).add(0, 0.25, 0);
		player.gameMode.useItemOn(player, helper.getLevel(), album, InteractionHand.MAIN_HAND, new BlockHitResult(hit, front, abs, false));

		ChiseledBookShelfBlockEntity shelf = helper.getBlockEntity(POS, ChiseledBookShelfBlockEntity.class);
		boolean shelved = false;
		for (int slot = 0; slot < shelf.getContainerSize(); slot++) {
			shelved |= shelf.getItem(slot).is(ModItems.ALBUM);
		}
		helper.assertTrue(shelved, "the bookshelf holds the album");
		helper.assertTrue(player.getMainHandItem().isEmpty(), "album left the hand");
		helper.succeed();
	}

	@ModGameTest
	public void bookStillWorksOnLectern(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.setBlock(POS, Blocks.LECTERN);

		useOnLectern(helper, player, new ItemStack(Items.WRITABLE_BOOK));

		helper.assertBlockProperty(POS, LecternBlock.HAS_BOOK, true);
		helper.assertTrue(helper.getBlockEntity(POS, LecternBlockEntity.class).getBook().is(Items.WRITABLE_BOOK), "book placed");
		helper.succeed();
	}

	@ModGameTest
	public void sneakTakesAlbumBack(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.setBlock(POS, Blocks.LECTERN);
		UUID id = UUID.randomUUID();
		useOnLectern(helper, player, albumWith(id));

		player.setShiftKeyDown(true);
		useOnLectern(helper, player, ItemStack.EMPTY);

		helper.assertBlockProperty(POS, LecternBlock.HAS_BOOK, false);
		ItemStack back = player.getMainHandItem().is(ModItems.ALBUM) ? player.getMainHandItem()
			: player.getInventory().getItem(player.getInventory().findSlotMatchingItem(new ItemStack(ModItems.ALBUM)));
		helper.assertTrue(back.is(ModItems.ALBUM), "album returned to the player");
		helper.assertValueEqual(back.get(ModComponents.ALBUM).entries().get(0).photo().id(), id, "contents kept");
		helper.succeed();
	}

	/** As with a book: a player who can't build may read a lectern's album but not take it. */
	@ModGameTest
	public void adventurePlayerCantTakeTheAlbum(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.setBlock(POS, Blocks.LECTERN);
		useOnLectern(helper, player, albumWith(UUID.randomUUID()));

		player.setGameMode(GameType.ADVENTURE);
		player.setShiftKeyDown(true);
		useOnLectern(helper, player, ItemStack.EMPTY);

		helper.assertBlockProperty(POS, LecternBlock.HAS_BOOK, true);
		helper.assertFalse(player.getInventory().contains(stack -> stack.is(ModItems.ALBUM)), "the album stays on the lectern");
		helper.succeed();
	}

	@ModGameTest
	public void addPayloadMovesPhotoIntoAlbum(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		UUID id = UUID.randomUUID();
		player.setItemInHand(InteractionHand.MAIN_HAND, albumWith());
		player.getInventory().setItem(5, photo(id));

		helper.assertTrue(AlbumService.add(player, 5), "added");

		AlbumContents contents = player.getMainHandItem().get(ModComponents.ALBUM);
		helper.assertValueEqual(contents.entries().size(), 1, "entries");
		helper.assertValueEqual(contents.entries().get(0).photo().id(), id, "photo id");
		helper.assertTrue(player.getInventory().getItem(5).isEmpty(), "slot 5 emptied");
		helper.succeed();
	}

	@ModGameTest
	public void addRefusedWithoutAlbumOrPhoto(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.getInventory().setItem(5, photo(UUID.randomUUID()));
		helper.assertFalse(AlbumService.add(player, 5), "no album in hand");
		helper.assertTrue(player.getInventory().getItem(5).is(ModItems.PHOTO), "photo kept");

		player.setItemInHand(InteractionHand.MAIN_HAND, albumWith());
		player.getInventory().setItem(6, new ItemStack(Items.DIRT));
		helper.assertFalse(AlbumService.add(player, 6), "dirt isn't a photo");
		helper.assertFalse(AlbumService.add(player, 999), "slot out of range");
		helper.assertFalse(AlbumService.add(player, -1), "negative slot");
		helper.succeed();
	}

	@ModGameTest
	public void removeReturnsPhoto(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		UUID keep = UUID.randomUUID();
		UUID out = UUID.randomUUID();
		player.setItemInHand(InteractionHand.MAIN_HAND, albumWith(out, keep));

		helper.assertTrue(AlbumService.remove(player, 0), "removed");
		helper.assertFalse(AlbumService.remove(player, 5), "index out of range");

		AlbumContents contents = player.getMainHandItem().get(ModComponents.ALBUM);
		helper.assertValueEqual(contents.entries().size(), 1, "one left");
		helper.assertValueEqual(contents.entries().get(0).photo().id(), keep, "the other one stays");
		int slot = player.getInventory().findSlotMatchingItem(photo(out));
		helper.assertTrue(slot >= 0, "photo back in the inventory");
		helper.succeed();
	}

	@ModGameTest
	public void captionIsSanitizedOnServer(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, albumWith(UUID.randomUUID()));

		helper.assertTrue(AlbumService.caption(player, 0, "§chello\u0007 trip"), "caption set");

		helper.assertValueEqual(player.getMainHandItem().get(ModComponents.ALBUM).entries().get(0).caption(), "hello trip", "caption");
		helper.succeed();
	}
}
