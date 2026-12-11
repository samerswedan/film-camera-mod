package filmcamera.test.client;

import java.lang.reflect.Method;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.camera.CameraState;
import filmcamera.client.camera.CameraInput;
import filmcamera.registry.ModItems;

/**
 * The lens in a real client: a panorama screenshot taken while looking through the camera keeps vanilla's 90°, and a
 * new world starts with the lens back at 18 mm.
 */
public class LensClientGameTest implements FabricClientGameTest {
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
				var player = server.getPlayerList().getPlayers().get(0);
				player.getInventory().setSelectedSlot(0);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAMERA));
			});
			ctx.waitTicks(5);
			ctx.getInput().holdKey(o -> o.keyUse);
			ctx.waitFor(mc -> CameraInput.STATE.isFullyRaised(CameraInput.now()), 100);
			ctx.getInput().scroll(1);
			ctx.waitTicks(2);
			check(ctx.computeOnClient(mc -> CameraInput.STATE.focalLengthMm() == 20), "one notch: 20 mm");

			double lens = ctx.computeOnClient(mc -> fov(mc, false));
			check(Math.abs(lens - CameraState.angleOfViewDegrees(20)) < 0.01, "looking through the lens: its angle, got " + lens);
			double panorama = ctx.computeOnClient(mc -> fov(mc, true));
			check(panorama == 90.0, "a panorama keeps vanilla's 90 degrees, got " + panorama);

			ctx.getInput().releaseKey(o -> o.keyUse);
			ctx.waitTicks(10);
		}

		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			ctx.waitTicks(5);
			check(ctx.computeOnClient(mc -> CameraInput.STATE.focalLengthMm() == 18), "a new world starts the lens at 18 mm");
		}
	}

	/** The main camera's field of view this frame, with panoramic mode on or off (calculateFov is private). */
	private static double fov(Minecraft mc, boolean panoramic) {
		Camera camera = mc.gameRenderer.mainCamera();
		if (panoramic) {
			camera.enablePanoramicMode();
		}
		try {
			Method calculateFov = Camera.class.getDeclaredMethod("calculateFov", float.class);
			calculateFov.setAccessible(true);
			return (float) calculateFov.invoke(camera, 1.0F);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Could not call Camera.calculateFov", e);
		} finally {
			camera.disablePanoramicMode();
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Check failed: " + what);
		}
	}
}
