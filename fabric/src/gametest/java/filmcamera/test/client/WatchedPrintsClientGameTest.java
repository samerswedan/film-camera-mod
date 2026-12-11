package filmcamera.test.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.client.photo.PrintLook;
import filmcamera.client.photo.WornPhoto;
import filmcamera.client.photo.WornPrints;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.watched.WatchedPrints;

/**
 * A watched print, one that carries the day it was taken, looks old everywhere a print is drawn: on worn paper torn at
 * one corner, with its own icon, and "Day N" written on the back (in the tooltip, under the picture on the photo
 * screen, and over it in an album). Its picture is downloaded like any other. An ordinary print of a photo stays clean.
 */
public class WatchedPrintsClientGameTest implements FabricClientGameTest {
	private static final int DAY = 14;

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Failed: " + what);
		}
	}

	private static ItemStack print(PhotoData photo) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, photo);
		return stack;
	}

	/** A plain scene: sky over grass with a dark figure in the middle, so the worn paper shows round something. */
	private static int[] scene() {
		int[] px = new int[256 * 256];
		for (int y = 0; y < 256; y++) {
			for (int x = 0; x < 256; x++) {
				int argb = y < 140 ? 0xFF8FB8E8 : 0xFF5E9A3A;
				if (Math.abs(x - 128) < 10 && y > 90 && y < 170) {
					argb = 0xFF2A2A30;
				}
				px[y * 256 + x] = argb;
			}
		}
		return px;
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		UUID id = UUID.randomUUID();
		UUID ordinaryId = UUID.randomUUID();
		PhotoData watched = new PhotoData(id, FilmType.COLOR, Optional.of(DAY));
		PhotoData ordinary = new PhotoData(ordinaryId, FilmType.COLOR);
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				store.saveRaw(id, scene());
				store.develop(id, FilmLook.COLOR_WARM, true);
				store.saveRaw(ordinaryId, scene());
				store.develop(ordinaryId, FilmLook.COLOR_WARM);
			});
			for (String command : List.of("time set noon", "fill -4 -61 -6 4 -56 -6 minecraft:dark_oak_planks", "tp @a 0 -60 0 180 0")) {
				sp.getServer().runCommand(command);
			}

			ctx.runOnClient(mc -> {
				check(WornPrints.isWorn(watched), "a print with a day is worn");
				String name = WatchedPrints.print(id, DAY).getHoverName().getString();
				check(name.equals("Strange Photograph"), "a watched print is a Strange Photograph: " + name);
				check(print(ordinary).getHoverName().getString().equals("Photograph"), "an ordinary print is a Photograph");
				check(!WornPrints.isWorn(ordinary), "a print without one is not");
				// A watched print's picture is the whole sheet: framed and held, it is drawn as it is, with no paper.
				check(PhotoTextures.onPaper(id, true).equals(PhotoTextures.get(id)), "framed, a watched print is its picture");
				check(!PhotoTextures.onPaper(ordinaryId, false).equals(PhotoTextures.get(ordinaryId)), "an ordinary one is mounted");
				check(PrintLook.heldSheet(WatchedPrints.print(id, DAY)).equals(PhotoTextures.get(id)), "held, the sheet is its picture");
				check(PrintLook.heldPicture(WatchedPrints.print(id, DAY)).equals(PrintLook.CLEAR), "with nothing drawn over it");
				check(PrintLook.heldSheet(print(ordinary)).equals(PhotoTextures.onPaper(ordinaryId, false)),
					"an ordinary print is held as its whole sheet, photo laid into the paper");
				check(PrintLook.heldPicture(print(ordinary)).equals(PrintLook.CLEAR), "with nothing pasted over it");
				WornPhoto condition = new WornPhoto();
				check(condition.get(WatchedPrints.print(id, DAY), null, null, 0, ItemDisplayContext.GUI), "worn icon for a watched print");
				check(!condition.get(print(ordinary), null, null, 0, ItemDisplayContext.GUI), "own icon for an ordinary print");

				String note = WatchedPrints.note(watched).orElseThrow().getString();
				check(note.equals("Day " + DAY), "the note reads the day: " + note);
				check(WatchedPrints.note(ordinary).isEmpty(), "an ordinary print has no note");
				Item.TooltipContext context = Item.TooltipContext.of(mc.level);
				check(WatchedPrints.print(id, DAY).getTooltipLines(context, mc.player, TooltipFlag.NORMAL).stream()
					.anyMatch(line -> line.getString().equals(note)), "the note is in the tooltip");
				check(print(ordinary).getTooltipLines(context, mc.player, TooltipFlag.NORMAL).stream()
					.noneMatch(line -> line.getString().equals(note)), "an ordinary print has no note in its tooltip");
			});

			// In hand, then on the photo screen with the note under it.
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, WatchedPrints.print(id, DAY));
				player.getInventory().setSelectedSlot(0);
			});
			sp.getServer().runCommand("tp @a 0 -60 0 180 45");
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(40);
			ctx.takeScreenshot("watched_held");
			ctx.setScreen(() -> new PhotoScreen(watched));
			ctx.waitTicks(10);
			ctx.takeScreenshot("watched_screen");
			ctx.setScreen(() -> new PhotoScreen(ordinary));
			ctx.waitTicks(10);
			ctx.takeScreenshot("watched_ordinary_screen");
			ctx.setScreen(() -> null);

			// In item frames: the watched print beside an ordinary print of the same photo.
			sp.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				ItemFrame worn = new ItemFrame(level, new BlockPos(-1, -59, -5), Direction.SOUTH);
				worn.setItem(WatchedPrints.print(id, DAY), false);
				level.addFreshEntity(worn);
				ItemFrame clean = new ItemFrame(level, new BlockPos(1, -59, -5), Direction.SOUTH);
				clean.setItem(print(ordinary), false);
				level.addFreshEntity(clean);
				server.getPlayerList().getPlayers().getFirst().getInventory().setItem(0, ItemStack.EMPTY);
			});
			sp.getServer().runCommand("tp @a 0 -60 0 180 0");
			ctx.waitTicks(40);
			ctx.takeScreenshot("watched_frame");

			// Taken back out of a frame, the print is still watched.
			sp.getServer().runOnServer(server -> {
				ItemFrame worn = server.overworld().getEntitiesOfClass(ItemFrame.class,
					new net.minecraft.world.phys.AABB(new BlockPos(-1, -59, -5))).getFirst();
				check(WornPrints.isWorn(worn.getItem().get(ModComponents.PHOTO)), "the framed print keeps its day");
			});

			// In an album: it keeps its day on the way in and out, and the note shows over it.
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ItemStack album = new ItemStack(ModItems.ALBUM);
				album.set(ModComponents.ALBUM, new AlbumContents(List.of(new AlbumEntry(watched, ""), new AlbumEntry(ordinary, ""))));
				player.getInventory().setItem(0, album);
				player.getInventory().setItem(1, ItemStack.EMPTY);
			});
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitFor(mc -> mc.gui.screen() instanceof AlbumScreen, 40);
			ctx.waitTicks(10);
			ctx.takeScreenshot("watched_album");
			double[] cursor = ctx.computeOnClient(mc -> {
				double scale = mc.getWindow().getGuiScale();
				int guiWidth = mc.getWindow().getGuiScaledWidth();
				return new double[] {((guiWidth - 300) / 2 + 78) * scale, (2 + 22 + 48) * scale};
			});
			ctx.getInput().setCursorPos(cursor[0], cursor[1]);
			ctx.waitTicks(5);
			ctx.takeScreenshot("watched_note_album");
			ctx.setScreen(() -> null);
			check(ctx.computeOnClient(mc -> mc.player.getMainHandItem().get(ModComponents.ALBUM).entries().getFirst().photo())
				.equals(watched), "the album keeps the day");
			check(ctx.computeOnClient(mc -> mc.player.getMainHandItem().get(ModComponents.ALBUM).entries().getFirst().caption().isEmpty()),
				"the note is not put into the caption");
		}
	}
}
