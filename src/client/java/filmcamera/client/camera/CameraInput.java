package filmcamera.client.camera;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import filmcamera.camera.CameraState;
import filmcamera.item.CameraItem;

/** Right-click raises/lowers the camera; left-click while raised shoots; scrolling zooms (see the scroll mixin). */
public final class CameraInput {
	public static final CameraState STATE = new CameraState();
	private static CameraType cameraTypeBeforeRaise;

	private CameraInput() {
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player.getItemInHand(hand).getItem() instanceof CameraItem)) {
				return InteractionResult.PASS;
			}
			if (STATE.raised) {
				lower(Minecraft.getInstance());
			} else {
				raise(Minecraft.getInstance());
			}
			return InteractionResult.SUCCESS;
		});

		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
			if (!STATE.raised || !(player.getMainHandItem().getItem() instanceof CameraItem)) {
				return false;
			}
			if (clickCount > 0) {
				ShotCapture.shoot(client);
			}
			return true;
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (STATE.raised && (client.player == null || !(client.player.getMainHandItem().getItem() instanceof CameraItem))) {
				lower(client);
			}
		});
	}

	/** True while the camera is up and nothing else is on screen: the scroll wheel zooms instead of changing slot. */
	public static boolean isLookingThrough(Minecraft client) {
		return STATE.raised && client.gui.screen() == null && client.player != null;
	}

	private static void raise(Minecraft client) {
		STATE.raise();
		cameraTypeBeforeRaise = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
	}

	private static void lower(Minecraft client) {
		STATE.lower();
		if (cameraTypeBeforeRaise != null) {
			client.options.setCameraType(cameraTypeBeforeRaise);
			cameraTypeBeforeRaise = null;
		}
	}
}
