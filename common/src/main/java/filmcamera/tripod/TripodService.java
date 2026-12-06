package filmcamera.tripod;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.ServerFlash;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.TripodAimPayload;
import filmcamera.net.ModPayloads.TripodFirePayload;
import filmcamera.net.ModPayloads.TripodTimerPayload;
import filmcamera.net.ModPayloads.TripodViewPayload;
import filmcamera.platform.Platform;

/**
 * The server side of tripods: who may look through or shoot with one, aim updates, and the self-timer's shot.
 * A player may use a tripod while standing within {@link #VIEW_RANGE} blocks of it, or once, for a few seconds, after
 * their self-timer on it ran out.
 */
public final class TripodService {
	/** How close a player looking through a tripod must stand to it. */
	public static final double VIEW_RANGE = 6.0;
	/** How close the player who set a self-timer must be when it runs out, for their game to take the shot. */
	public static final double TIMER_RANGE = 48.0;
	/** How long a self-timer's permission to shoot lasts: plenty for the light to show and the upload to start. */
	private static final int PERMIT_TICKS = 100;

	private record Permit(ResourceKey<Level> dimension, BlockPos pos, int untilTick) {
	}

	private static final Map<UUID, Permit> PERMITS = new HashMap<>();

	private TripodService() {
	}

	public static void register() {
		Platform.get().receive(TripodAimPayload.TYPE, (payload, player) -> nearbyTripod(player, payload.pos())
			.ifPresent(tripod -> tripod.setAim(payload.yaw(), payload.pitch(), payload.focalMm())));
		Platform.get().receive(TripodTimerPayload.TYPE, (payload, player) -> nearbyTripod(player, payload.pos()).ifPresent(tripod -> {
			if (!tripod.timerRunning()) {
				tripod.startTimer(player.getUUID());
				player.sendOverlayMessage(Component.translatable("filmcamera.tripod.timer_started"));
			}
		}));
		Platform.get().onPlayerLeft(left -> PERMITS.remove(left.getUUID()));
	}

	/** Lets {@code player} look through the tripod's camera, starting from its aim and lens. */
	public static void startViewing(ServerPlayer player, TripodBlockEntity tripod) {
		if (!Platform.get().canSend(player, TripodViewPayload.TYPE)) {
			return;
		}
		Platform.get().send(player, new TripodViewPayload(tripod.getBlockPos(), tripod.yaw(), tripod.pitch(), tripod.focalMm()));
	}

	/** Where the tripod's lens is: the top of its head, above the block. */
	public static Vec3 lensPosition(TripodBlockEntity tripod) {
		return Vec3.atBottomCenterOf(tripod.getBlockPos()).add(0, TripodBlockEntity.HEAD_HEIGHT, 0);
	}

	/** The tripod at {@code pos} with a camera, if the player stands close enough to look through it. */
	public static Optional<TripodBlockEntity> nearbyTripod(ServerPlayer player, BlockPos pos) {
		if (!player.level().isLoaded(pos) || !(player.level().getBlockEntity(pos) instanceof TripodBlockEntity tripod) || !tripod.hasCamera()) {
			return Optional.empty();
		}
		return player.position().closerThan(Vec3.atCenterOf(pos), VIEW_RANGE) ? Optional.of(tripod) : Optional.empty();
	}

	/** The tripod at {@code pos}, if the player may shoot with it: standing close, or with a self-timer's permission for it. */
	public static Optional<TripodBlockEntity> usableTripod(ServerPlayer player, BlockPos pos) {
		Optional<TripodBlockEntity> near = nearbyTripod(player, pos);
		if (near.isPresent()) {
			return near;
		}
		Permit permit = PERMITS.get(player.getUUID());
		if (permit == null || !permit.pos().equals(pos) || !permit.dimension().equals(player.level().dimension())
			|| player.level().getServer().getTickCount() > permit.untilTick()) {
			return Optional.empty();
		}
		if (player.level().getBlockEntity(pos) instanceof TripodBlockEntity tripod && tripod.hasCamera()) {
			return Optional.of(tripod);
		}
		return Optional.empty();
	}

	/** Whether {@code player} holds a self-timer's permission for the tripod at {@code pos}: their next shot there is the timer's. */
	public static boolean hasPermit(ServerPlayer player, BlockPos pos) {
		Permit permit = PERMITS.get(player.getUUID());
		return permit != null && permit.pos().equals(pos) && permit.dimension().equals(player.level().dimension())
			&& player.level().getServer().getTickCount() <= permit.untilTick();
	}

	/** A timer shot was recorded: its permission is used up. */
	public static void permitUsed(ServerPlayer player, BlockPos pos) {
		Permit permit = PERMITS.get(player.getUUID());
		if (permit != null && permit.pos().equals(pos)) {
			PERMITS.remove(player.getUUID());
		}
	}

	/**
	 * The self-timer ran out: if the camera has room and the player who set it is close by, fire the flash (deciding
	 * auto here) and ask their game to take the frame from the tripod.
	 */
	public static void timerDone(ServerLevel level, TripodBlockEntity tripod, UUID ownerId) {
		MinecraftServer server = level.getServer();
		ServerPlayer owner = ownerId == null ? null : server.getPlayerList().getPlayer(ownerId);
		if (owner == null) {
			return;
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(tripod.camera());
		if (film.isEmpty() || film.get().isFull()) {
			owner.sendOverlayMessage(Component.translatable(film.isEmpty() ? "filmcamera.camera.no_film" : "filmcamera.camera.roll_full"));
			return;
		}
		Vec3 lens = lensPosition(tripod);
		if (owner.level() != level || !owner.position().closerThan(lens, TIMER_RANGE)) {
			owner.sendOverlayMessage(Component.translatable("filmcamera.tripod.too_far"));
			return;
		}
		BlockPos pos = tripod.getBlockPos();
		PERMITS.put(owner.getUUID(), new Permit(level.dimension(), pos, server.getTickCount() + PERMIT_TICKS));
		java.util.List<BlockPos> light = ServerFlash.fireForTimer(level, tripod, owner);
		// The shutter goes as the timer runs out, heard by everyone near the tripod: the sign the photo is being taken.
		level.playSound(null, lens.x, lens.y, lens.z, CameraItem.shutterSound(tripod.camera()), SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!Platform.get().canSend(owner, TripodFirePayload.TYPE)) {
			return;
		}
		Platform.get().send(owner, new TripodFirePayload(pos, tripod.yaw(), tripod.pitch(), tripod.focalMm(), light));
	}
}
