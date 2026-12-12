package filmcamera.client.tripod;

import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.client.camera.CameraInput;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.net.ModPayloads.TripodAimPayload;
import filmcamera.net.ModPayloads.TripodLeavePayload;
import filmcamera.net.ModPayloads.TripodTimerPayload;
import filmcamera.net.ModPayloads.TripodViewPayload;

/**
 * Looking through a camera on a tripod: the view comes from the tripod's head (see TripodCameraMixin), the mouse aims
 * it, movement keys do nothing, and the camera's controls work as with one in hand. Sneak to leave; right-click to
 * start the self-timer. Also holds the one-frame pose a self-timer shot is taken from.
 */
public final class TripodView {
	/** Leave the view if pushed this far from the tripod. */
	private static final double LEAVE_RANGE = 4.0;
	private static final int AIM_SEND_TICKS = 4;

	/** Where the view comes from this frame: the position, and a rotation to use instead of the player's (or null). */
	public record Pose(Vec3 pos, Float yaw, Float pitch) {
	}

	private static BlockPos viewing;
	private static boolean useHeldSinceEnter;
	/** The click that started the timer is still held: it does nothing more until it is let go. */
	private static boolean useSpent;
	private static int aimTicks;
	private static float sentYaw;
	private static float sentPitch;
	private static int sentFocal;

	/** Set for the single frame a self-timer shot is taken from. */
	private static Pose capture;
	private static int captureFocalMm;

	private TripodView() {
	}

	public static void register() {
		ClientPlatform.get().receive(TripodViewPayload.TYPE, TripodView::enter);
		ClientPlatform.get().onClientTickEnd(TripodView::tick);
		ClientPlatform.get().onDisconnect(TripodView::reset);
	}

	public static boolean isViewing() {
		return viewing != null;
	}

	/** The tripod the player is looking through, for a shot or the flash. */
	public static Optional<BlockPos> viewingPos() {
		return Optional.ofNullable(viewing);
	}

	/** The camera on the tripod being looked through, or empty. */
	public static ItemStack camera(Minecraft client) {
		if (viewing == null || client.level == null || !(client.level.getBlockEntity(viewing) instanceof TripodBlockEntity tripod)) {
			return ItemStack.EMPTY;
		}
		return tripod.camera();
	}

	public static Vec3 lensPosition(BlockPos pos) {
		return Vec3.atBottomCenterOf(pos).add(0, TripodBlockEntity.HEAD_HEIGHT, 0);
	}

	/** Where the view comes from this frame, or null to leave the camera alone. */
	public static Pose pose() {
		if (capture != null) {
			return capture;
		}
		if (viewing != null) {
			return new Pose(lensPosition(viewing), null, null);
		}
		return null;
	}

	/** True while the next frame is a self-timer shot's: the lens's field of view, no hand, no outline. */
	public static boolean isCapturing() {
		return capture != null;
	}

	public static int captureFocalMm() {
		return captureFocalMm;
	}

	/** The next frames are drawn from this tripod pose, until {@link #endCapture()}. */
	public static void beginCapture(BlockPos pos, float yaw, float pitch, int focalMm) {
		beginCapture(lensPosition(pos), yaw, pitch, focalMm);
	}

	/**
	 * The next frames are drawn from this point, looking this way through a lens of this focal length, with the
	 * player's own body drawn, until {@link #endCapture()}: a self-timer's frame, or a watched picture's.
	 */
	public static void beginCapture(Vec3 pos, float yaw, float pitch, int focalMm) {
		capture = new Pose(pos, yaw, pitch);
		captureFocalMm = focalMm;
	}

	public static void endCapture() {
		capture = null;
	}

	private static void enter(TripodViewPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || viewing != null) {
			return;
		}
		viewing = payload.pos();
		client.player.setYRot(payload.yaw());
		client.player.setXRot(payload.pitch());
		client.player.yRotO = payload.yaw();
		client.player.xRotO = payload.pitch();
		CameraInput.STATE.setFocalLengthMm(payload.focalMm());
		sentYaw = payload.yaw();
		sentPitch = payload.pitch();
		sentFocal = CameraInput.STATE.focalLengthMm();
		aimTicks = 0;
		useHeldSinceEnter = true;
		turnOffToggledUse(client);
		CameraInput.raiseForTripod(client);
	}

	/** Stops looking through, telling the server where the camera was left aimed. */
	public static void leave(Minecraft client) {
		if (viewing == null) {
			return;
		}
		sendAim(client, true);
		if (ClientPlatform.get().canSend(TripodLeavePayload.TYPE)) {
			ClientPlatform.get().sendToServer(new TripodLeavePayload(viewing));
		}
		viewing = null;
		CameraInput.lowerFromTripod(client);
	}

	/**
	 * Right-click while looking through: starts the self-timer and steps away from the camera. Returns true if the click
	 * was ours, so vanilla doesn't use the item or block. That lasts until the button is let go: held a moment longer, it
	 * would otherwise use the item in hand, or the tripod again, which stops the timer.
	 */
	public static boolean onUseKey(Minecraft client) {
		if (viewing == null) {
			return useSpent;
		}
		if (!useHeldSinceEnter && ClientPlatform.get().canSend(TripodTimerPayload.TYPE)) {
			// The timer first: the server only takes it from the player looking through, which leaving ends.
			ClientPlatform.get().sendToServer(new TripodTimerPayload(viewing));
			leave(client);
			useSpent = true;
			turnOffToggledUse(client);
		}
		return true;
	}

	/** With "toggle use" on, a click leaves the use key on until the next one; here each click is a click of its own. */
	private static void turnOffToggledUse(Minecraft client) {
		if (client.options.toggleUse().get() && client.options.keyUse.isDown()) {
			client.options.keyUse.setDown(true); // toggles it off
		}
	}

	private static void tick(Minecraft client) {
		if (!client.options.keyUse.isDown()) {
			useSpent = false;
		}
		if (viewing == null) {
			return;
		}
		if (!client.options.keyUse.isDown()) {
			useHeldSinceEnter = false;
		}
		if (client.player == null || client.level == null || !client.player.isAlive() || client.options.keyShift.isDown()
			|| !(client.level.getBlockEntity(viewing) instanceof TripodBlockEntity tripod) || !tripod.hasCamera()
			|| !client.player.position().closerThan(Vec3.atCenterOf(viewing), LEAVE_RANGE)) {
			leave(client);
			return;
		}
		if (++aimTicks >= AIM_SEND_TICKS) {
			aimTicks = 0;
			sendAim(client, false);
		}
	}

	private static void sendAim(Minecraft client, boolean always) {
		if (client.player == null || viewing == null || !ClientPlatform.get().canSend(TripodAimPayload.TYPE)) {
			return;
		}
		float yaw = client.player.getYRot();
		float pitch = client.player.getXRot();
		int focal = CameraInput.STATE.focalLengthMm();
		if (!always && yaw == sentYaw && pitch == sentPitch && focal == sentFocal) {
			return;
		}
		sentYaw = yaw;
		sentPitch = pitch;
		sentFocal = focal;
		ClientPlatform.get().sendToServer(new TripodAimPayload(viewing, yaw, pitch, focal));
	}

	/** Leaving the world: no view, no frame to take. Can run on the network thread; only plain fields are touched. */
	private static void reset() {
		viewing = null;
		capture = null;
		useSpent = false;
	}
}
