package filmcamera.flash;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.FlashLitPayload;
import filmcamera.net.ModPayloads.FlashModePayload;
import filmcamera.net.ModPayloads.FlashPayload;
import filmcamera.platform.Platform;
import filmcamera.registry.ModComponents;
import filmcamera.shot.ShotTarget;
import filmcamera.tripod.TripodService;

/**
 * Fires flashes: puts a full-strength light block (vanilla's invisible {@code minecraft:light}) at the camera for
 * {@link #LIGHT_TICKS} ticks, so the world is lit properly, with the light falling off as torch light does, while the
 * shooter's game takes the photo. Everyone nearby sees the flash. Also cycles a camera's flash mode.
 */
public final class ServerFlash {
	/** How long a flash's light stays: long enough for the shooter's game to redraw the lit chunk and take the frame. */
	public static final int LIGHT_TICKS = 6;

	private record ActiveLight(ResourceKey<Level> dimension, BlockPos pos, BlockState placed, BlockState previous, int removeAt, UUID owner) {
	}

	private static final List<ActiveLight> ACTIVE = new ArrayList<>();

	private ServerFlash() {
	}

	public static void register() {
		Platform.get().receive(FlashPayload.TYPE, (payload, player) -> {
			Optional<BlockPos> light = fireForShot(player, payload.tripod());
			if (Platform.get().canSend(player, FlashLitPayload.TYPE)) {
				Platform.get().send(player, new FlashLitPayload(light));
			}
		});
		Platform.get().receive(FlashModePayload.TYPE, ServerFlash::cycleMode);
		Platform.get().onServerTickEnd(ServerFlash::tick);
		Platform.get().onServerStopping(server -> removeAll(server, Integer.MAX_VALUE));
	}

	/**
	 * Fires the flash of the camera a player is about to shoot with, if it has a flash with charge and film with room.
	 * The client has already decided the flash should fire (its mode and the light); this checks it can.
	 *
	 * @return where the light went, or empty if the flash didn't fire
	 */
	public static Optional<BlockPos> fireForShot(ServerPlayer player, Optional<BlockPos> tripodPos) {
		Optional<ShotTarget> target = ShotTarget.resolve(player, tripodPos);
		if (target.isEmpty() || hasActiveLight(player.getUUID())) {
			return Optional.empty();
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(target.get().camera());
		if (film.isEmpty() || film.get().isFull()) {
			return Optional.empty();
		}
		Vec3 look = tripodPos.isPresent() ? lookOf(target.get().tripod().get()) : player.getLookAngle();
		return fire((ServerLevel) player.level(), target.get(), look, player.getUUID(), false);
	}

	/** Fires a tripod's flash for its self-timer shot, deciding auto from the light at the lens. */
	public static Optional<BlockPos> fireForTimer(ServerLevel level, TripodBlockEntity tripod, ServerPlayer owner) {
		ShotTarget target = new ShotTarget(tripod.camera(), Optional.of(tripod), TripodService.lensPosition(tripod));
		return fire(level, target, lookOf(tripod), owner.getUUID(), true);
	}

	private static Optional<BlockPos> fire(ServerLevel level, ShotTarget target, Vec3 look, UUID owner, boolean decideAuto) {
		Optional<AttachedFlash> flash = CameraItem.flash(target.camera());
		if (flash.isEmpty() || flash.get().charges() <= 0) {
			return Optional.empty();
		}
		BlockPos lensBlock = BlockPos.containing(target.lens());
		if (decideAuto && !flash.get().firesAt(level.getMaxLocalRawBrightness(lensBlock))) {
			return Optional.empty();
		}
		if (!decideAuto && flash.get().mode() == FlashMode.OFF) {
			return Optional.empty();
		}
		for (BlockPos spot : List.of(lensBlock, BlockPos.containing(target.lens().add(look)))) {
			Optional<BlockState> light = lightFor(level.getBlockState(spot));
			if (light.isPresent()) {
				BlockState previous = level.getBlockState(spot);
				level.setBlock(spot, light.get(), Block.UPDATE_ALL);
				ACTIVE.add(new ActiveLight(level.dimension(), spot.immutable(), light.get(), previous, level.getServer().getTickCount() + LIGHT_TICKS, owner));
				target.camera().set(ModComponents.FLASH, flash.get().used());
				target.changed();
				return Optional.of(spot.immutable());
			}
		}
		return Optional.empty();
	}

	/** A full-strength light for an air block, or a waterlogged one for still water; nothing anywhere else. */
	static Optional<BlockState> lightFor(BlockState state) {
		BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LightBlock.MAX_LEVEL);
		if (state.isAir()) {
			return Optional.of(light);
		}
		if (state.is(Blocks.WATER) && state.getFluidState().isSourceOfType(Fluids.WATER)) {
			return Optional.of(light.setValue(LightBlock.WATERLOGGED, true));
		}
		return Optional.empty();
	}

	private static Vec3 lookOf(TripodBlockEntity tripod) {
		return Vec3.directionFromRotation(tripod.pitch(), tripod.yaw());
	}

	private static boolean hasActiveLight(UUID owner) {
		for (ActiveLight light : ACTIVE) {
			if (light.owner().equals(owner)) {
				return true;
			}
		}
		return false;
	}

	/** Whether a flash's light is in place at {@code pos}, for tests. */
	public static boolean isActiveLight(ServerLevel level, BlockPos pos) {
		for (ActiveLight light : ACTIVE) {
			if (light.dimension().equals(level.dimension()) && light.pos().equals(pos)) {
				return true;
			}
		}
		return false;
	}

	private static void tick(MinecraftServer server) {
		if (!ACTIVE.isEmpty()) {
			removeAll(server, server.getTickCount());
		}
	}

	/** Puts back what was there before each light due by {@code tick}, if the light is still the one we placed. */
	private static void removeAll(MinecraftServer server, int tick) {
		ACTIVE.removeIf(light -> {
			if (light.removeAt() > tick) {
				return false;
			}
			ServerLevel level = server.getLevel(light.dimension());
			if (level != null && level.isLoaded(light.pos()) && level.getBlockState(light.pos()) == light.placed()) {
				level.setBlock(light.pos(), light.previous(), Block.UPDATE_ALL);
			}
			return true;
		});
	}

	private static void cycleMode(FlashModePayload payload, ServerPlayer player) {
		ShotTarget.resolve(player, payload.tripod()).ifPresent(target -> CameraItem.flash(target.camera()).ifPresent(flash -> {
			FlashMode mode = flash.mode().next();
			target.camera().set(ModComponents.FLASH, flash.withMode(mode));
			target.changed();
			player.sendOverlayMessage(Component.translatable("filmcamera.flash.mode_set", Component.translatable("filmcamera.flash_mode." + mode.serializedName())));
		}));
	}
}
