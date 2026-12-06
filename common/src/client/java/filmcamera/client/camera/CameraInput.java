package filmcamera.client.camera;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;


import filmcamera.camera.CameraState;
import filmcamera.client.tripod.TripodView;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.CameraRaisedPayload;
import filmcamera.net.ModPayloads.FlashModePayload;
import filmcamera.registry.ModSounds;
import filmcamera.client.platform.ClientPlatform;

/**
 * Holding right-click raises the camera and letting go lowers it; left-click shoots once it is at the eye;
 * scrolling changes the focal length (see the scroll mixin); the flash mode key cycles the flash. Also plays the film
 * advance a moment after each shot. The same controls work while looking through a tripod (see {@link TripodView}).
 */
public final class CameraInput {
	public static final CameraState STATE = new CameraState();
	private static CameraType cameraTypeBeforeRaise;
	/** Cycles the flash between off, auto and on. G is free in vanilla. */
	public static final KeyMapping FLASH_MODE_KEY = new KeyMapping("key.filmcamera.flash_mode", InputConstants.KEY_G, KeyMapping.Category.GAMEPLAY);

	private CameraInput() {
	}

	public static long now() {
		return System.currentTimeMillis();
	}

	/** The camera the controls act on: the one on the tripod being looked through, else the one in the main hand. */
	public static ItemStack activeCamera(Minecraft client) {
		if (TripodView.isViewing()) {
			return TripodView.camera(client);
		}
		if (client.player == null || !(client.player.getMainHandItem().getItem() instanceof CameraItem)) {
			return ItemStack.EMPTY;
		}
		return client.player.getMainHandItem();
	}

	public static void register() {
		ClientPlatform.get().keyMapping(FLASH_MODE_KEY);
		ShotCapture.register();
		TripodView.register();
		ClientPlatform.get().onUseItem((player, level, hand) -> {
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

		ClientPlatform.get().onAttackKey((client, clickCount) -> {
			if (!STATE.raised || client.player == null || !(activeCamera(client).getItem() instanceof CameraItem)) {
				return false;
			}
			// Still on its way up: swallow the click, but only shoot once the camera is at the eye.
			if (clickCount > 0 && STATE.isFullyRaised(now())) {
				ShotCapture.shoot(client);
			}
			return true;
		});

		ClientPlatform.get().onClientTickEnd(client -> {
			while (FLASH_MODE_KEY.consumeClick()) {
				cycleFlash(client);
			}
			if (STATE.raised && !TripodView.isViewing() && (client.player == null || !(client.player.getMainHandItem().getItem() instanceof CameraItem)
				|| !client.options.keyUse.isDown())) {
				lower(client);
			}
			if (STATE.takeAdvanceDue(now())) {
				playLocal(client, ModSounds.ADVANCE);
			}
		});

		// A new world starts with the lens at its widest again. Disconnect can fire on the network thread; the reset
		// runs right there (the lens fields are volatile), because a task queued for the render thread can be thrown
		// away: Minecraft.disconnect drops all pending tasks as it closes the connection.
		ClientPlatform.get().onDisconnect(STATE::resetLens);
	}

	/** True while the camera is up and nothing else is on screen: the scroll wheel turns the lens instead of changing slot. */
	public static boolean isLookingThrough(Minecraft client) {
		return STATE.raised && client.gui.screen() == null && client.player != null;
	}

	private static void cycleFlash(Minecraft client) {
		ItemStack camera = activeCamera(client);
		if (client.player == null || !(camera.getItem() instanceof CameraItem)) {
			return;
		}
		if (CameraItem.flash(camera).isEmpty()) {
			client.gui.hud.setOverlayMessage(Component.translatable("filmcamera.flash.none"), false);
			return;
		}
		if (ClientPlatform.get().canSend(FlashModePayload.TYPE)) {
			ClientPlatform.get().sendToServer(new FlashModePayload(TripodView.viewingPos()));
		}
	}

	/** Looking through a tripod: the camera state comes up as if raised, without the held-camera pose. */
	public static void raiseForTripod(Minecraft client) {
		if (STATE.raised) {
			lower(client);
		}
		STATE.raise(now());
		cameraTypeBeforeRaise = client.options.getCameraType();
		client.options.setCameraType(CameraType.FIRST_PERSON);
	}

	public static void lowerFromTripod(Minecraft client) {
		STATE.lower(now());
		if (cameraTypeBeforeRaise != null) {
			client.options.setCameraType(cameraTypeBeforeRaise);
			cameraTypeBeforeRaise = null;
		}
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
		if (ClientPlatform.get().canSend(CameraRaisedPayload.TYPE)) {
			ClientPlatform.get().sendToServer(new CameraRaisedPayload(raised));
		}
	}

	/** A camera sound at the player, heard only here (the server plays it for everyone else). */
	public static void playLocal(Minecraft client, net.minecraft.sounds.SoundEvent sound) {
		if (client.level != null && client.player != null) {
			client.level.playLocalSound(client.player.getX(), client.player.getEyeY(), client.player.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F, false);
		}
	}
}
