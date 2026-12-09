package filmcamera.test.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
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

	/** A left-click and release at {x, y}, handed to the screen the way the game hands it a player's click. */
	private static void click(DarkroomScreen screen, int[] at) {
		MouseButtonEvent event = new MouseButtonEvent(at[0] + 0.5, at[1] + 0.5, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
		screen.mouseClicked(event, false);
		screen.mouseReleased(event);
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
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

			// A full 16-frame roll is longer than the strip's 10 frames: scrolled to the end, the last frame shows.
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
			if (first != 7) {
				throw new AssertionError("Check failed: a 16-frame roll scrolled to the end shows frames 8-16 and the tail, but starts at " + (first + 1));
			}

			// Real clicks, through the screen's own mouse handlers as a player's clicks arrive: the scroll bar scrolls, and
			// clicking a frame picks it, on the client and on the server.
			ctx.runOnClient(mc -> click((DarkroomScreen) mc.gui.screen(), ((DarkroomScreen) mc.gui.screen()).trackPoint(0)));
			check(ctx.computeOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).firstShownFrame()) == 0, "clicking the start of the scroll bar shows frame 1");
			ctx.runOnClient(mc -> click((DarkroomScreen) mc.gui.screen(), ((DarkroomScreen) mc.gui.screen()).frameCentre(3)));
			ctx.waitTicks(10);
			check(ctx.computeOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).getMenu().selectedFrame()) == 3, "clicking frame 4 picks it");
			check(sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).containerMenu instanceof DarkroomMenu m
				? m.selectedFrame() : -1) == 3, "the server knows frame 4 was picked");
			ctx.runOnClient(mc -> click((DarkroomScreen) mc.gui.screen(), ((DarkroomScreen) mc.gui.screen()).trackPoint(1)));
			check(ctx.computeOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).firstShownFrame()) == 7, "clicking the end of the scroll bar shows frames 8-16");
			ctx.runOnClient(mc -> click((DarkroomScreen) mc.gui.screen(), ((DarkroomScreen) mc.gui.screen()).frameCentre(14)));
			ctx.waitTicks(10);
			check(ctx.computeOnClient(mc -> ((DarkroomScreen) mc.gui.screen()).getMenu().selectedFrame()) == 14, "clicking frame 15 picks it");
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
