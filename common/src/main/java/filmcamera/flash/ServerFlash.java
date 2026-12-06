package filmcamera.flash;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import filmcamera.block.TripodBlockEntity;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.FlashLitPayload;
import filmcamera.net.ModPayloads.FlashModePayload;
import filmcamera.net.ModPayloads.FlashPayload;
import filmcamera.platform.Platform;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModSounds;
import filmcamera.shot.ShotTarget;
import filmcamera.tripod.TripodService;

/**
 * Fires flashes: puts full-strength light blocks (vanilla's invisible {@code minecraft:light}) at the camera and along
 * the lens's line of sight for {@link #LIGHT_TICKS} ticks, so the scene in front of the camera is properly lit, as far
 * as {@link #RANGE} blocks, while the shooter's game takes the photo. Light falls off as torch light does around each
 * one, so what the lens points at is lit brightest. Everyone nearby sees the flash. Also cycles a camera's flash mode.
 */
public final class ServerFlash {
	/** How long a flash's light stays: long enough for the shooter's game to redraw the lit chunk and take the frame. */
	public static final int LIGHT_TICKS = 8;
	/** How far the flash reaches along the lens's line of sight. */
	public static final double RANGE = 32.0;
	/** Lights along the line of sight are this far apart: light 15 falls to 12 halfway between, so the beam stays bright. */
	private static final double STEP = 6.0;

	private record ActiveLight(ResourceKey<Level> dimension, BlockPos pos, BlockState placed, BlockState previous, int removeAt, UUID owner) {
	}

	private static final List<ActiveLight> ACTIVE = new ArrayList<>();

	private ServerFlash() {
	}

	public static void register() {
		Platform.get().receive(FlashPayload.TYPE, (payload, player) -> {
			List<BlockPos> light = fireForShot(player, payload.tripod());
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
	 * @return where the lights went, the one at the camera first, or none if the flash didn't fire
	 */
	public static List<BlockPos> fireForShot(ServerPlayer player, Optional<BlockPos> tripodPos) {
		Optional<ShotTarget> target = ShotTarget.resolve(player, tripodPos);
		if (target.isEmpty() || hasActiveLight(player.getUUID())) {
			return List.of();
		}
		Optional<FilmRollContents> film = CameraItem.loadedFilm(target.get().camera());
		if (film.isEmpty() || film.get().isFull()) {
			return List.of();
		}
		Vec3 look = tripodPos.isPresent() ? lookOf(target.get().tripod().get()) : player.getLookAngle();
		return fire((ServerLevel) player.level(), target.get(), look, player.getUUID(), false);
	}

	/** Fires a tripod's flash for its self-timer shot, deciding auto from the light at the lens. */
	public static List<BlockPos> fireForTimer(ServerLevel level, TripodBlockEntity tripod, ServerPlayer owner) {
		ShotTarget target = new ShotTarget(tripod.camera(), Optional.of(tripod), TripodService.lensPosition(tripod));
		return fire(level, target, lookOf(tripod), owner.getUUID(), true);
	}

	private static List<BlockPos> fire(ServerLevel level, ShotTarget target, Vec3 look, UUID owner, boolean decideAuto) {
		Optional<AttachedFlash> flash = CameraItem.flash(target.camera());
		if (flash.isEmpty() || flash.get().charges() <= 0) {
			return List.of();
		}
		BlockPos lensBlock = BlockPos.containing(target.lens());
		if (decideAuto && !flash.get().firesAt(level.getMaxLocalRawBrightness(lensBlock))) {
			return List.of();
		}
		if (!decideAuto && flash.get().mode() == FlashMode.OFF) {
			return List.of();
		}
		List<BlockPos> spots = spots(level, target.lens(), look);
		if (spots.isEmpty()) {
			return List.of();
		}
		int removeAt = level.getServer().getTickCount() + LIGHT_TICKS;
		for (BlockPos spot : spots) {
			BlockState previous = level.getBlockState(spot);
			BlockState light = lightFor(previous).orElseThrow();
			level.setBlock(spot, light, Block.UPDATE_ALL);
			ACTIVE.add(new ActiveLight(level.dimension(), spot, light, previous, removeAt, owner));
		}
		target.camera().set(ModComponents.FLASH, flash.get().used());
		target.changed();
		Vec3 lens = target.lens();
		level.playSound(null, lens.x, lens.y, lens.z, ModSounds.FLASH, SoundSource.PLAYERS, 1.0F, 1.0F);
		return spots;
	}

	/**
	 * Where a flash's lights go: one at the camera (or just in front of the lens if the camera's block is taken), then
	 * along the line of sight every {@link #STEP} blocks, and one just in front of whatever the lens points at, up to
	 * {@link #RANGE} blocks. Only free blocks (air or still water) get a light. With no free block at the camera, there
	 * is no flash at all.
	 */
	static List<BlockPos> spots(ServerLevel level, Vec3 lens, Vec3 look) {
		Set<BlockPos> spots = new LinkedHashSet<>();
		for (BlockPos first : List.of(BlockPos.containing(lens), BlockPos.containing(lens.add(look)))) {
			if (lightFor(level.getBlockState(first)).isPresent()) {
				spots.add(first.immutable());
				break;
			}
		}
		if (spots.isEmpty()) {
			return List.of();
		}
		BlockHitResult hit = level.clip(new ClipContext(lens, lens.add(look.scale(RANGE)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
			CollisionContext.empty()));
		double reach = hit.getType() == HitResult.Type.MISS ? RANGE : hit.getLocation().distanceTo(lens);
		for (double d = STEP; d < reach - 1.0; d += STEP) {
			addIfFree(level, spots, BlockPos.containing(lens.add(look.scale(d))));
		}
		if (hit.getType() != HitResult.Type.MISS) {
			// The block in front of the face the lens points at: the subject gets the full light.
			addIfFree(level, spots, hit.getBlockPos().relative(hit.getDirection()));
		}
		return List.copyOf(spots);
	}

	private static void addIfFree(ServerLevel level, Set<BlockPos> spots, BlockPos pos) {
		if (level.isLoaded(pos) && lightFor(level.getBlockState(pos)).isPresent()) {
			spots.add(pos.immutable());
		}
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
