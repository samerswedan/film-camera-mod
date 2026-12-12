package filmcamera.test.client;

import java.util.List;
import java.util.UUID;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.album.LecternAlbums;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.photo.cache.PhotoCache;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Task 12 check (plan step 5): photos hang flat in item frames and glow frames, turned by the frame's
 * rotation; an album edits in hand and shows read-only from a lectern.
 */
public class FramesAndAlbumClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Failed: " + what);
		}
	}

	/** The test card with its colors rotated, so neighbouring photos are easy to tell apart. */
	private static int[] variant(int shift) {
		int[] px = PhotoViewClientGameTest.testCard();
		for (int i = 0; i < px.length; i++) {
			int rgb = px[i] & 0xFFFFFF;
			px[i] = 0xFF000000 | (rgb << shift | rgb >>> (24 - shift)) & 0xFFFFFF;
		}
		return px;
	}

	private static ItemStack photo(UUID id, FilmType type) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(id, type));
		return stack;
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		UUID sky = UUID.randomUUID();
		UUID mono = UUID.randomUUID();
		UUID pink = UUID.randomUUID();
		UUID teal = UUID.randomUUID();
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			for (String command : List.of("time set noon", "fill -4 -61 -6 4 -56 -6 minecraft:dark_oak_planks", "tp @a 0 -60 0 180 0")) {
				sp.getServer().runCommand(command);
			}
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				store.saveRaw(sky, PhotoViewClientGameTest.testCard());
				store.saveRaw(mono, PhotoViewClientGameTest.testCard());
				store.saveRaw(pink, variant(8));
				store.saveRaw(teal, variant(16));
				store.develop(sky, FilmLook.COLOR_WARM);
				store.develop(mono, FilmLook.BLACK_AND_WHITE);
				store.develop(pink, FilmLook.COLOR_WARM);
				store.develop(teal, FilmLook.COLOR_WARM);
				ServerLevel level = server.overworld();
				// Top row: plain frames, rotation 0 and 1 (90°). Bottom row: glow frames, rotation 2 and 3.
				Object[][] frames = {
					{false, -2, -58, sky, FilmType.COLOR, 0}, {false, 2, -58, mono, FilmType.BLACK_AND_WHITE, 1},
					{true, -2, -60, pink, FilmType.COLOR, 2}, {true, 2, -60, teal, FilmType.COLOR, 3},
				};
				for (Object[] f : frames) {
					BlockPos pos = new BlockPos((int) f[1], (int) f[2], -5);
					ItemFrame frame = (boolean) f[0] ? new GlowItemFrame(level, pos, Direction.SOUTH) : new ItemFrame(level, pos, Direction.SOUTH);
					frame.setItem(photo((UUID) f[3], (FilmType) f[4]), false);
					frame.setRotation((int) f[5]);
					level.addFreshEntity(frame);
				}
			});
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(60);
			ctx.takeScreenshot("task12_frames_day");

			// Out of sight, a photo gives its texture back; looking again loads it without another download.
			check(ctx.computeOnClient(mc -> PhotoTextures.isLoaded(sky)), "the framed photo has a texture");
			sp.getServer().runCommand("tp @a 0 -60 0 0 0");
			ctx.waitTicks(40);
			ctx.runOnClient(mc -> PhotoTextures.freeUnseen(500));
			check(!ctx.computeOnClient(mc -> PhotoTextures.isLoaded(sky)), "unseen, its texture is freed");
			check(ctx.computeOnClient(mc -> PhotoTextures.state(sky)) == PhotoCache.State.READY, "its download is kept");
			sp.getServer().runCommand("tp @a 0 -60 0 180 0");
			ctx.waitFor(mc -> PhotoTextures.isLoaded(sky), 40);
			ctx.waitTicks(10);
			ctx.takeScreenshot("task12_frames_loaded_again");

			sp.getServer().runCommand("time set midnight");
			ctx.waitTicks(20);
			ctx.takeScreenshot("task12_frames_night_glow");
			sp.getServer().runCommand("time set noon");

			// An album in hand with three captioned photos, and one loose photo to add.
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ItemStack album = new ItemStack(ModItems.ALBUM);
				album.set(ModComponents.ALBUM, new AlbumContents(List.of(
					new AlbumEntry(new PhotoData(sky, FilmType.COLOR), "Summer meadow"),
					new AlbumEntry(new PhotoData(mono, FilmType.BLACK_AND_WHITE), "Old farm"),
					new AlbumEntry(new PhotoData(pink, FilmType.COLOR), "§cStrange sunset"))));
				player.getInventory().setItem(0, album);
				player.getInventory().setItem(5, photo(teal, FilmType.COLOR));
				player.getInventory().setSelectedSlot(0);
			});
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitFor(mc -> mc.gui.screen() instanceof AlbumScreen, 40);
			ctx.waitTicks(10);
			ctx.takeScreenshot("task12_album_edit_page1");

			ctx.clickScreenButton("filmcamera.album.add");
			ctx.waitFor(mc -> mc.player.getMainHandItem().getOrDefault(ModComponents.ALBUM, AlbumContents.EMPTY).entries().size() == 4, 40);
			check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(5).isEmpty()), "the added photo left the inventory");
			ctx.waitTicks(10);
			ctx.takeScreenshot("task12_album_edit_page2_added");
			ctx.setScreen(() -> null);

			// The album goes on a lectern and opens read-only for whoever uses it.
			sp.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				BlockPos pos = new BlockPos(0, -60, -3);
				level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
				LecternBlockEntity lectern = (LecternBlockEntity) level.getBlockEntity(pos);
				lectern.setBook(player.getInventory().getItem(0).copy());
				LecternBlock.resetBookState(player, level, pos, level.getBlockState(pos), true);
				player.getInventory().setItem(0, ItemStack.EMPTY);
				LecternAlbums.open(level, pos, player);
			});
			ctx.waitFor(mc -> mc.gui.screen() instanceof AlbumScreen, 40);
			check(!ctx.tryClickScreenButton("filmcamera.album.add"), "the lectern view has no Add button");
			ctx.waitTicks(10);
			ctx.takeScreenshot("task12_album_lectern_readonly");
			ctx.setScreen(() -> null);
		}
	}
}
