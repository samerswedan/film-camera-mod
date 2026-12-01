package filmcamera.client.camera;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import filmcamera.camera.CameraState;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.CameraRaisedPayload;
import filmcamera.registry.ModSounds;

/**
 * Holding right-click raises the camera and letting go lowers it; left-click shoots once it is at the eye;
 * scrolling zooms (see the scroll mixin). Also plays the film advance a moment after each shot.
 */
public final class CameraInput {
	public static final CameraState STATE = new CameraState();
	private static CameraType cameraTypeBeforeRaise;

	private CameraInput() {
	}

	public static long now() {
		return System.currentTimeMillis();
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player.getItemInHand(hand).getItem() instanceof CameraItem)) {
				return InteractionResult.PASS;
			}
			// Held, not toggled: this repeats while right-click is held, and the tick below lowers on release.
			if (!STATE.raised) {
				raise(Minecraft.getInstance());
			}
			// CONSUME, not SUCCESS: SUCCESS plays the arm swing, which made raising look like swinging the camera up.
			return InteractionResult.CONSUME;
		});

		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
			if (!STATE.raised || !(player.getMainHandItem().getItem() instanceof CameraItem)) {
				return false;
			}
			// Still on its way up: swallow the click, but only shoot once the camera is at the eye.
			if (clickCount > 0 && STATE.isFullyRaised(now())) {
				ShotCapture.shoot(client);
			}
			return true;
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (STATE.raised && (client.player == null || !(client.player.getMainHandItem().getItem() instanceof CameraItem)
				|| !client.options.keyUse.isDown())) {
				lower(client);
			}
			if (STATE.takeAdvanceDue(now())) {
				playLocal(client, ModSounds.ADVANCE);
			}
		});
	}

	/** True while the camera is up and nothing else is on screen: the scroll wheel zooms instead of changing slot. */
	public static boolean isLookingThrough(Minecraft client) {
		return STATE.raised && client.gui.screen() == null && client.player != null;
	}

	private static void raise(Minecraft client) {
		STATE.raise(now());
		cameraTypeBeforeRaise = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
		sendPose(true);
	}

	private static void lower(Minecraft client) {
		STATE.lower(now());
		if (cameraTypeBeforeRaise != null) {
			client.options.setCameraType(cameraTypeBeforeRaise);
			cameraTypeBeforeRaise = null;
		}
		sendPose(false);
	}

	private static void sendPose(boolean raised) {
		if (ClientPlayNetworking.canSend(CameraRaisedPayload.TYPE)) {
			ClientPlayNetworking.send(new CameraRaisedPayload(raised));
		}
	}

	/** A camera sound at the player, heard only here (the server plays it for everyone else). */
	static void playLocal(Minecraft client, net.minecraft.sounds.SoundEvent sound) {
		if (client.level != null && client.player != null) {
			client.level.playLocalSound(client.player.getX(), client.player.getEyeY(), client.player.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F, false);
		}
	}
}
