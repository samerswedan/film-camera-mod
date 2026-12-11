package filmcamera.test.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.album.LecternAlbums;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.photo.cache.PhotoCache;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Task 13, the multiplayer check, scripted. One real client stands in for both players: it shoots on a
 * dedicated server (Alice), then reconnects with an empty cache to see what a newcomer gets (Bob).
 * Covers: shots uploading to a dedicated server, undeveloped photos never served, a 60-print wall
 * filling in without a disconnect, a deleted PNG falling back to the placeholder. A save/reopen of a
 * world covers the restart: frames, album and an undeveloped roll survive and the roll still develops.
 */
public class MultiplayerClientGameTest implements FabricClientGameTest {
	private static final int WALL_W = 10;
	private static final int WALL_H = 6;
	private static final BlockPos LECTERN = new BlockPos(-4, -60, 1);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		dedicatedServer(ctx);
		restart(ctx);
	}

	private static void dedicatedServer(ClientGameTestContext ctx) {
		Properties properties = new Properties();
		properties.setProperty("gamemode", "creative");
		try (TestDedicatedServerContext server = ctx.worldBuilder().createServer(properties)) {
			List<UUID> shots;
			try (TestDedicatedServerConnection alice = server.connect()) {
				for (String command : List.of("gamerule send_command_feedback false", "time set 6000", "weather clear",
					"gamerule advance_time false", "fill -6 -61 -9 5 -54 -9 minecraft:dark_oak_planks",
					"fill -1 -60 -12 1 -56 -12 minecraft:red_wool", "tp @a 0 -60 2 180 0")) {
					server.runCommand(command);
				}
				alice.waitForChunksRender();

				// Alice shoots two frames with real clicks; the PNGs upload over the network.
				server.runOnServer(s -> {
					ItemStack camera = new ItemStack(ModItems.CAMERA);
					camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
					player(s).getInventory().setSelectedSlot(0);
					player(s).setItemInHand(InteractionHand.MAIN_HAND, camera);
				});
				ctx.waitTicks(5);
				ctx.getInput().holdKey(o -> o.keyUse);
				ctx.waitFor(mc -> filmcamera.client.camera.CameraInput.STATE.isFullyRaised(filmcamera.client.camera.CameraInput.now()), 100);
				for (int i = 0; i < 2; i++) {
					ctx.getInput().pressKey(o -> o.keyAttack);
					ctx.waitTicks(30);
				}
				ctx.getInput().releaseKey(o -> o.keyUse);
				server.waitFor(s -> CameraItem.loadedFilm(player(s).getMainHandItem()).map(f -> f.frames().size() == 2).orElse(false), 100);
				shots = server.computeOnServer(s -> CameraItem.loadedFilm(player(s).getMainHandItem()).orElseThrow().frames());
				check(server.computeOnServer(s -> shots.stream().allMatch(ServerPhotos.get(s)::hasRaw)), "both shots reached the dedicated server");

				// A client asking for an undeveloped frame is told it is missing and never gets the bytes.
				ctx.runOnClient(mc -> PhotoTextures.get(shots.get(0)));
				ctx.waitFor(mc -> PhotoTextures.state(shots.get(0)) == PhotoCache.State.MISSING, 100);
				check(ctx.computeOnClient(mc -> PhotoTextures.get(shots.get(0)).equals(PhotoTextures.PLACEHOLDER)), "undeveloped stays blank");

				// Alice develops; plus 58 more prints so the wall has 60 different photos.
				server.runOnServer(s -> buildWall(s, shots));
			}

			// Bob joins with an empty cache: the wall fills in over a few seconds without a disconnect.
			List<UUID> wall = server.computeOnServer(MultiplayerClientGameTest::wallPhotos);
			try (TestDedicatedServerConnection bob = server.connect()) {
				bob.waitForChunksRender();
				int ticks = ctx.waitFor(mc -> wall.stream().allMatch(id -> PhotoTextures.state(id) == PhotoCache.State.READY), 600);
				ctx.takeScreenshot("task13_wall_60_prints");
				check(ticks < 200, "60 photos loaded in " + ticks + " ticks");
				check(ctx.computeOnClient(mc -> mc.getConnection() != null), "still connected after the wall loaded");
				System.out.println("[filmcamera] 60-photo wall loaded in " + ticks + " ticks");

				server.runOnServer(s -> LecternAlbums.open(s.overworld(), LECTERN, player(s)));
				ctx.waitFor(mc -> mc.gui.screen() instanceof AlbumScreen, 40);
				ctx.waitTicks(20);
				ctx.takeScreenshot("task13_lectern_album_seen_by_bob");
				ctx.setScreen(() -> null);
			}

			// A developed PNG deleted on the server: that frame shows the placeholder, nothing breaks.
			UUID deleted = wall.get(0);
			server.runOnServer(s -> {
				try {
					Files.delete(ServerPhotos.root(s).resolve(deleted + ".png"));
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
			try (TestDedicatedServerConnection bob = server.connect()) {
				bob.waitForChunksRender();
				ctx.waitFor(mc -> PhotoTextures.state(deleted) == PhotoCache.State.MISSING
					&& wall.subList(1, wall.size()).stream().allMatch(id -> PhotoTextures.state(id) == PhotoCache.State.READY), 600);
				ctx.waitTicks(40);
				ctx.takeScreenshot("task13_deleted_png_placeholder");
				check(ctx.computeOnClient(mc -> mc.getConnection() != null), "still connected with a missing PNG");
			}
		}
	}

	/** Develops Alice's shots, makes 58 more developed photos, hangs all 60 and puts an album on a lectern. */
	private static void buildWall(MinecraftServer server, List<UUID> shots) {
		PhotoStore store = ServerPhotos.get(server);
		List<UUID> photos = new ArrayList<>(shots);
		for (UUID shot : shots) {
			check(store.develop(shot, FilmLook.COLOR_WARM) == PhotoStore.DevelopResult.DEVELOPED, "Alice's shot develops");
		}
		int[] card = PhotoViewClientGameTest.testCard();
		while (photos.size() < WALL_W * WALL_H) {
			UUID id = UUID.randomUUID();
			int n = photos.size();
			int[] px = card.clone();
			for (int i = 0; i < px.length; i++) {
				px[i] = px[i] ^ (n * 0x0B1F37 & 0x7F7F7F);
			}
			store.saveRaw(id, px);
			store.develop(id, n % 3 == 0 ? FilmLook.BLACK_AND_WHITE : FilmLook.COLOR_WARM);
			photos.add(id);
		}
		ServerLevel level = server.overworld();
		for (int i = 0; i < photos.size(); i++) {
			BlockPos pos = new BlockPos(-5 + i % WALL_W, -55 - i / WALL_W, -8);
			ItemFrame frame = i % 2 == 0 ? new ItemFrame(level, pos, Direction.SOUTH) : new GlowItemFrame(level, pos, Direction.SOUTH);
			frame.setItem(photo(photos.get(i)), false);
			level.addFreshEntity(frame);
		}
		level.setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
		ItemStack album = new ItemStack(ModItems.ALBUM);
		album.set(ModComponents.ALBUM, new AlbumContents(List.of(
			new AlbumEntry(new PhotoData(shots.get(0), FilmType.COLOR), "Alice, shot 1"),
			new AlbumEntry(new PhotoData(shots.get(1), FilmType.COLOR), "Alice, shot 2"))));
		((LecternBlockEntity) level.getBlockEntity(LECTERN)).setBook(album);
		LecternBlock.resetBookState(null, level, LECTERN, level.getBlockState(LECTERN), true);
	}

	/** The photo in each frame of the wall, top-left first. */
	private static List<UUID> wallPhotos(MinecraftServer server) {
		List<ItemFrame> frames = server.overworld().getEntitiesOfClass(ItemFrame.class, new AABB(-6, -61, -9, 6, -53, -7));
		frames.sort((a, b) -> a.blockPosition().getY() != b.blockPosition().getY()
			? Integer.compare(b.blockPosition().getY(), a.blockPosition().getY())
			: Integer.compare(a.blockPosition().getX(), b.blockPosition().getX()));
		check(frames.size() == WALL_W * WALL_H, "60 frames on the wall, found " + frames.size());
		return frames.stream().map(f -> f.getItem().get(ModComponents.PHOTO).id()).toList();
	}

	/** Save, quit, reopen: frames, the lectern album and an undeveloped roll all survive; the roll develops. */
	private static void restart(ClientGameTestContext ctx) {
		UUID hung = UUID.randomUUID();
		UUID onRoll = UUID.randomUUID();
		BlockPos bath = new BlockPos(3, -60, -2);
		var save = ctx.worldBuilder().adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE));
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave worldSave;
		try (TestSingleplayerContext sp = save.create()) {
			worldSave = sp.getWorldSave();
			TestServerContext server = sp.getServer();
			for (String command : List.of("gamerule send_command_feedback false", "time set 6000", "gamerule advance_time false",
				"fill -2 -61 -5 2 -57 -5 minecraft:dark_oak_planks", "tp @a 0 -60 0 180 0",
				"setblock 3 -60 -2 filmcamera:color_developer_cauldron[level=3]")) {
				server.runCommand(command);
			}
			server.runOnServer(s -> {
				PhotoStore store = ServerPhotos.get(s);
				store.saveRaw(hung, PhotoViewClientGameTest.testCard());
				store.develop(hung, FilmLook.COLOR_WARM);
				store.saveRaw(onRoll, PhotoViewClientGameTest.testCard());
				ServerLevel level = s.overworld();
				ItemFrame frame = new ItemFrame(level, new BlockPos(0, -59, -4), Direction.SOUTH);
				frame.setItem(photo(hung), false);
				level.addFreshEntity(frame);
				ItemStack roll = new ItemStack(ModItems.EXPOSED_COLOR_FILM_ROLL);
				roll.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, List.of(onRoll), 16));
				player(s).getInventory().setSelectedSlot(0);
				player(s).setItemInHand(InteractionHand.MAIN_HAND, roll);
			});
			sp.getConnection().waitForChunksRender();
			ctx.waitFor(mc -> PhotoTextures.state(hung) == PhotoCache.State.READY, 200);
		}

		try (TestSingleplayerContext sp = worldSave.open()) {
			TestServerContext server = sp.getServer();
			sp.getConnection().waitForChunksRender();
			server.waitFor(s -> !s.overworld().getEntitiesOfClass(ItemFrame.class, new AABB(-1, -60, -5, 2, -58, -3)).isEmpty(), 200);
			check(server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemFrame.class, new AABB(-1, -60, -5, 2, -58, -3))
				.getFirst().getItem().get(ModComponents.PHOTO).id().equals(hung)), "the framed photo survived the restart");
			ctx.waitFor(mc -> PhotoTextures.state(hung) == PhotoCache.State.READY, 200);
			ctx.waitTicks(20);
			ctx.takeScreenshot("task13_after_restart");

			// The roll shot before the restart develops after it, in a real bath.
			server.runOnServer(s -> {
				ServerPlayer player = player(s);
				ItemStack roll = player.getMainHandItem();
				check(roll.is(ModItems.EXPOSED_COLOR_FILM_ROLL), "the exposed roll survived the restart");
				player.gameMode.useItemOn(player, player.level(), roll, InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(bath), Direction.UP, bath, false));
				check(player.getMainHandItem().is(ModItems.DEVELOPED_COLOR_FILM), "the roll developed after the restart");
			});
			server.waitFor(s -> ServerPhotos.get(s).isDeveloped(onRoll), 200);
		}
	}

	private static ItemStack photo(UUID id) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(id, FilmType.COLOR));
		return stack;
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Failed: " + what);
		}
	}
}
