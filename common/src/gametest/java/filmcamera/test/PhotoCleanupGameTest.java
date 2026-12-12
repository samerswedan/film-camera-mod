package filmcamera.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.photo.cleanup.PhotoCleanup;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.watched.WaitingPictures.Picture;
import filmcamera.watched.WatchedData;

/**
 * The photo storage commands on a real saved world. Other tests run in the same world at the same time: only photos over an
 * hour old are touched, so the ones here are dated back and theirs are safe.
 */
public class PhotoCleanupGameTest {
	private static UUID oldPhoto(MinecraftServer server, boolean developed) {
		PhotoStore store = ServerPhotos.get(server);
		UUID id = UUID.randomUUID();
		int[] pixels = new int[256 * 256];
		Arrays.fill(pixels, 0xFF8899AA);
		store.saveRaw(id, pixels);
		if (developed) {
			store.develop(id, FilmLook.COLOR_WARM);
		}
		Path root = ServerPhotos.root(server);
		Path file = (developed ? root : root.resolve("raw")).resolve(id + ".png");
		try {
			Files.setLastModifiedTime(file, FileTime.from(Instant.now().minusSeconds(7200)));
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		return id;
	}

	private static ItemStack print(UUID id) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(id, FilmType.COLOR));
		return stack;
	}

	@ModGameTest
	public void cleanupSetsAsideOnlyWhatNothingUses(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		PhotoStore store = ServerPhotos.get(server);
		UUID unused = oldPhoto(server, true);
		UUID unusedRaw = oldPhoto(server, false);
		UUID inChest = oldPhoto(server, true);
		UUID inAlbumInShulker = oldPhoto(server, true);
		UUID onRoll = oldPhoto(server, false);
		UUID inFrame = oldPhoto(server, true);
		UUID waiting = oldPhoto(server, true);

		helper.setBlock(new BlockPos(1, 1, 1), Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(1, 1, 1), ChestBlockEntity.class);
		chest.setItem(0, print(inChest));
		ItemStack album = new ItemStack(ModItems.ALBUM);
		album.set(ModComponents.ALBUM, new AlbumContents(List.of(new AlbumEntry(new PhotoData(inAlbumInShulker, FilmType.COLOR), ""))));
		ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
		shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(album)));
		chest.setItem(1, shulker);
		ItemStack roll = new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL);
		roll.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, List.of(onRoll), 16));
		chest.setItem(2, roll);
		helper.setBlock(new BlockPos(3, 2, 2), Blocks.STONE);
		ItemFrame frame = new ItemFrame(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 1)), Direction.NORTH);
		frame.setItem(print(inFrame), false);
		helper.getLevel().addFreshEntity(frame);
		WatchedData.get(server).add(UUID.randomUUID(), new Picture(waiting, 0, "minecraft:overworld", 0, 64, 0));

		CompletableFuture<PhotoCleanup.Result> cleanup = PhotoCleanup.start(server, PhotoCleanup.MIN_AGE, percent -> { });
		helper.assertTrue(cleanup != null, "started");
		helper.assertTrue(PhotoCleanup.start(server, PhotoCleanup.MIN_AGE, percent -> { }) == null, "only one at a time");
		// It needs the server thread to save the world: this runs the server's tasks while waiting.
		server.managedBlock(cleanup::isDone);
		helper.assertTrue(cleanup.join().setAside() >= 2, "set aside: " + cleanup.join());

		helper.assertFalse(store.isDeveloped(unused), "nothing uses it: set aside");
		helper.assertFalse(store.hasRaw(unusedRaw), "nor the undeveloped one");
		helper.assertTrue(store.isDeveloped(inChest), "a print in a chest");
		helper.assertTrue(store.isDeveloped(inAlbumInShulker), "in an album in a shulker box");
		helper.assertTrue(store.hasRaw(onRoll), "on an exposed roll");
		helper.assertTrue(store.isDeveloped(inFrame), "in an item frame");
		helper.assertTrue(store.isDeveloped(waiting), "a watched picture not found yet");
		helper.assertTrue(store.developedPng(unused).isPresent(), "looked at after all, it is put back");
		helper.assertTrue(store.isDeveloped(unused), "back for good");
		helper.succeed();
	}

	@ModGameTest
	public void photosCommandTellsWhatIsKept(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		oldPhoto(server, false); // undeveloped: a cleanup in the other test may set it aside, which is still told
		List<String> said = new ArrayList<>();
		CommandSource listener = new CommandSource() {
			@Override
			public void sendSystemMessage(Component message) {
				said.add(message.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		try {
			server.getCommands().getDispatcher().execute("filmcamera photos", server.createCommandSourceStack().withSource(listener));
		} catch (CommandSyntaxException e) {
			throw helper.assertionException("the command failed: " + e.getMessage());
		}
		helper.assertTrue(said.size() >= 3 && said.getFirst().startsWith("Photos use "), "told in words: " + said);
		helper.succeed();
	}
}
