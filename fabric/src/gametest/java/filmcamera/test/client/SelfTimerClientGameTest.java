package filmcamera.test.client;

import java.util.List;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.block.TripodBlockEntity;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.camera.FlashShot;
import filmcamera.client.tripod.TripodView;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashMode;
import filmcamera.item.CameraItem;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.tripod.TripodService;

/**
 * The click that starts a self-timer does nothing else (it neither uses the held item nor stops the timer again), works
 * with "toggle use" on, and a self-timer's photo is taken even if its owner shoots in hand just before it or as it is taken, and so is theirs.
 */
public class SelfTimerClientGameTest implements FabricClientGameTest {
	private static final BlockPos TRIPOD = new BlockPos(20, -60, 0);

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			var server = sp.getServer();
			for (String command : List.of("gamerule send_command_feedback false", "difficulty peaceful", "time set 6000", "weather clear",
				"gamemode survival @a", "tp @a 20.5 -60 2.0 180 40")) {
				server.runCommand(command);
			}
			server.runOnServer(s -> {
				s.overworld().setBlockAndUpdate(TRIPOD, ModBlocks.TRIPOD.defaultBlockState());
				tripod(s).setCamera(camera());
			});
			sp.getConnection().waitForChunksRender();

			// --- A quick click and a held one, aimed level (nothing in reach) and down (the tripod itself is) ---
			for (int ticks : new int[] {1, 3, 8}) {
				for (float pitch : new float[] {0, 40}) {
					String how = "use held " + ticks + " ticks, aimed at pitch " + pitch + ": ";
					server.runOnServer(s -> {
						tripod(s).cancelTimer();
						tripod(s).setAim(180, pitch, 35);
						hand(s, new ItemStack(Items.SNOWBALL, 16));
						TripodService.startViewing(player(s), tripod(s));
					});
					ctx.waitFor(mc -> TripodView.isViewing(), 100);
					ctx.waitTicks(10);
					ctx.getInput().holdKeyFor(o -> o.keyUse, ticks);
					ctx.waitTicks(8);
					check(!ctx.computeOnClient(mc -> TripodView.isViewing()), how + "stepped away");
					check(server.computeOnServer(s -> tripod(s).timerRunning()), how + "the timer runs");
					int left = server.computeOnServer(s -> player(s).getMainHandItem().getCount());
					check(left == 16, how + "no snowball thrown, " + left + " left");
				}
			}
			// The next click is an ordinary one again.
			server.runCommand("tp @a 20.5 -60 -6 180 -20");
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(5);
			check(server.computeOnServer(s -> player(s).getMainHandItem().getCount()) == 15, "the next click throws a snowball");

			// --- With "toggle use" on: one click looks through, the next starts the timer, and the key isn't left on ---
			server.runOnServer(s -> {
				tripod(s).cancelTimer();
				tripod(s).setAim(180, 0, 35);
				hand(s, ItemStack.EMPTY);
			});
			server.runCommand("tp @a 20.5 -60 2.0 180 40");
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> mc.options.toggleUse().set(true));
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(10);
			check(ctx.computeOnClient(mc -> TripodView.isViewing()), "toggle use: looking through");
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitTicks(10);
			check(server.computeOnServer(s -> tripod(s).timerRunning()), "toggle use: the second click starts the timer");
			check(!ctx.computeOnClient(mc -> mc.options.keyUse.isDown()), "toggle use: the key isn't left on");
			ctx.runOnClient(mc -> {
				mc.options.toggleUse().set(false);
				KeyMapping.releaseAll();
			});

			// --- A shot in hand just before the timer runs out: both photos are taken ---
			for (int before : new int[] {12, 1, 0}) {
				server.runCommand("tp @a 20.5 -60 -6 0 -30");
				server.runOnServer(s -> {
					tripod(s).cancelTimer();
					tripod(s).setCamera(camera());
					hand(s, camera());
				});
				ctx.waitTicks(25);
				ctx.getInput().holdKey(o -> o.keyUse);
				ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
				server.runOnServer(s -> tripod(s).startTimer(player(s).getUUID()));
				while (server.computeOnServer(s -> tripod(s).timerTicks()) > before) {
					ctx.waitTicks(1);
				}
				ctx.getInput().pressKey(o -> o.keyAttack);
				ctx.waitTicks(80);
				ctx.getInput().releaseKey(o -> o.keyUse);
				ctx.waitTicks(5);
				int inHand = server.computeOnServer(s -> frames(player(s).getMainHandItem()));
				int onTripod = server.computeOnServer(s -> frames(tripod(s).camera()));
				check(inHand == 1 && onTripod == 1, "a shot " + before + " ticks before the timer: " + inHand + " in hand, " + onTripod + " on the tripod");
			}

			// --- A shot in hand while the timer's waits for its flash to light the scene: both photos are taken ---
			server.runOnServer(s -> {
				ItemStack lit = camera();
				lit.set(ModComponents.FLASH, new AttachedFlash(4, FlashMode.ON));
				tripod(s).setCamera(lit);
				hand(s, camera());
			});
			ctx.waitTicks(25);
			ctx.getInput().holdKey(o -> o.keyUse);
			ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
			server.runOnServer(s -> tripod(s).startTimer(player(s).getUUID()));
			ctx.waitFor(mc -> FlashShot.isBusy(), 400);
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(80);
			ctx.getInput().releaseKey(o -> o.keyUse);
			ctx.waitTicks(5);
			int inHand = server.computeOnServer(s -> frames(player(s).getMainHandItem()));
			int onTripod = server.computeOnServer(s -> frames(tripod(s).camera()));
			check(inHand == 1 && onTripod == 1, "a shot as the timer's flash goes off: " + inHand + " in hand, " + onTripod + " on the tripod");
		}
	}

	private static ItemStack camera() {
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		return camera;
	}

	private static int frames(ItemStack camera) {
		return CameraItem.loadedFilm(camera).orElseThrow().frames().size();
	}

	private static TripodBlockEntity tripod(MinecraftServer server) {
		return (TripodBlockEntity) server.overworld().getBlockEntity(TRIPOD);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void hand(MinecraftServer server, ItemStack stack) {
		ServerPlayer player = player(server);
		player.getInventory().setSelectedSlot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}
}
