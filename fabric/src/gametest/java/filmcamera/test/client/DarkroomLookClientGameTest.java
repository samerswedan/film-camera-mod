package filmcamera.test.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.client.print.DarkroomScreen;
import filmcamera.film.FilmLook;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.print.DarkroomMenu;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/** Task 10 check: the darkroom screen with a developed color roll, paper, and a frame selected. */
public class DarkroomLookClientGameTest implements FabricClientGameTest {
	/** Test card with the sun moved along the sky, so each frame looks different. */
	static int[] card(int frame) {
		int[] px = PhotoViewClientGameTest.testCard();
		for (int y = 0; y < 150; y++) {
			for (int x = 0; x < 256; x++) {
				int sunX = 40 + frame * 40;
				if (Math.hypot(x - sunX, y - 60) < 22) {
					px[y * 256 + x] = 0xFFFFE080;
				}
			}
		}
		return px;
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			sp.getServer().runCommand("gamerule send_command_feedback false");
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				List<UUID> frames = new ArrayList<>();
				for (int i = 0; i < 5; i++) {
					UUID id = UUID.randomUUID();
					store.saveRaw(id, card(i));
					store.develop(id, FilmLook.COLOR_WARM);
					frames.add(id);
				}
				ItemStack film = new ItemStack(ModItems.DEVELOPED_COLOR_FILM);
				film.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, frames, 16));
				BlockPos pos = new BlockPos(0, -60, -3);
				var level = server.overworld();
				level.setBlockAndUpdate(pos, ModBlocks.DARKROOM_TABLE.defaultBlockState());
				DarkroomTableBlockEntity table = (DarkroomTableBlockEntity) level.getBlockEntity(pos);
				table.setItem(DarkroomMenu.FILM_SLOT, film);
				table.setItem(DarkroomMenu.PAPER_SLOT, new ItemStack(Items.PAPER, 8));
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				player.openMenu(table);
				if (player.containerMenu instanceof DarkroomMenu menu) {
					// Frame 3 of 5, then one print taken and put in the first inventory slot.
					menu.clickMenuButton(player, 2);
					menu.broadcastChanges();
					menu.clicked(DarkroomMenu.RESULT_SLOT, 0, ContainerInput.PICKUP, player);
					menu.clicked(3, 0, ContainerInput.PICKUP, player);
				}
			});
			ctx.waitTicks(60);
			ctx.takeScreenshot("task10_darkroom");

			// A full 16-frame roll fills more than the sheet's 12 cells: scrolled to the bottom, the last frame shows.
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				List<UUID> frames = new ArrayList<>();
				for (int i = 0; i < 16; i++) {
					UUID id = UUID.randomUUID();
					store.saveRaw(id, card(i % 5));
					store.develop(id, i % 2 == 0 ? FilmLook.COLOR_WARM : FilmLook.BLACK_AND_WHITE);
					frames.add(id);
				}
				ItemStack film = new ItemStack(ModItems.DEVELOPED_COLOR_FILM);
				film.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.COLOR, frames, 16));
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				if (player.containerMenu instanceof DarkroomMenu menu) {
					((DarkroomTableBlockEntity) server.overworld().getBlockEntity(new BlockPos(0, -60, -3))).setItem(DarkroomMenu.FILM_SLOT, film);
					menu.broadcastChanges();
					menu.clickMenuButton(player, 15);
				}
			});
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).scrollTo(1));
			int first = ctx.computeOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).firstShownFrame());
			if (first != 4) {
				throw new AssertionError("Check failed: a 16-frame roll scrolled to the bottom shows frames 5-16, but starts at " + (first + 1));
			}
			ctx.waitTicks(20);
			ctx.takeScreenshot("darkroom_scrolled");

			// A black & white roll: its strips are the grey base of black & white film, not the orange of colour film.
			sp.getServer().runOnServer(server -> {
				PhotoStore store = ServerPhotos.get(server);
				List<UUID> frames = new ArrayList<>();
				for (int i = 0; i < 7; i++) {
					UUID id = UUID.randomUUID();
					store.saveRaw(id, card(i % 5));
					store.develop(id, FilmLook.BLACK_AND_WHITE);
					frames.add(id);
				}
				ItemStack film = new ItemStack(ModItems.DEVELOPED_BW_FILM);
				film.set(ModComponents.FILM_ROLL, new FilmRollContents(FilmType.BLACK_AND_WHITE, frames, 16));
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				if (player.containerMenu instanceof DarkroomMenu menu) {
					((DarkroomTableBlockEntity) server.overworld().getBlockEntity(new BlockPos(0, -60, -3))).setItem(DarkroomMenu.FILM_SLOT, film);
					menu.broadcastChanges();
					menu.clickMenuButton(player, 5);
				}
			});
			ctx.waitTicks(40);
			ctx.takeScreenshot("darkroom_bw");
			ctx.setScreen(() -> null);
		}
	}
}
