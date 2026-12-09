package filmcamera.block;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import filmcamera.camera.CameraState;
import filmcamera.item.CameraItem;
import filmcamera.registry.ModBlockEntities;
import filmcamera.registry.ModSounds;
import filmcamera.tripod.SelfTimer;
import filmcamera.tripod.TripodService;

/**
 * A tripod: the camera on it, where it aims (yaw, pitch and focal length) and its self-timer. The camera and aim are
 * sent to clients so the renderer can draw the camera pointing the right way.
 */
public class TripodBlockEntity extends BlockEntity {
	/** The top of the tripod's head plate (its model is 15 px tall), where the camera stands. */
	public static final double HEAD_TOP = 15.0 / 16;
	/** How high above the tripod's block the lens sits: the middle of the camera's 5 px body, standing on the head. */
	public static final double HEAD_HEIGHT = HEAD_TOP + 2.5 / 16;

	private ItemStack camera = ItemStack.EMPTY;
	private float yaw;
	private float pitch;
	private int focalMm = CameraState.FOCAL_STOPS_MM[0];
	private int timerTicks;
	private UUID timerOwner;

	public TripodBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRIPOD, pos, state);
	}

	public ItemStack camera() {
		return camera;
	}

	public boolean hasCamera() {
		return camera.getItem() instanceof CameraItem;
	}

	public float yaw() {
		return yaw;
	}

	public float pitch() {
		return pitch;
	}

	public int focalMm() {
		return focalMm;
	}

	public boolean timerRunning() {
		return timerTicks > 0;
	}

	public int timerTicks() {
		return timerTicks;
	}

	public Optional<UUID> timerOwner() {
		return Optional.ofNullable(timerOwner);
	}

	public void setCamera(ItemStack stack) {
		camera = stack;
		if (!hasCamera()) {
			cancelTimer();
		}
		changed();
	}

	/** Takes the camera off, leaving the tripod empty. */
	public ItemStack takeCamera() {
		ItemStack out = camera;
		setCamera(ItemStack.EMPTY);
		return out;
	}

	public void setAim(float newYaw, float newPitch, int newFocalMm) {
		yaw = Mth.wrapDegrees(newYaw);
		pitch = Mth.clamp(newPitch, -90.0F, 90.0F);
		focalMm = CameraState.nearestStopMm(newFocalMm);
		changed();
	}

	/** Starts the self-timer and its clockwork whirr, which runs out as the shot is taken. */
	public void startTimer(UUID owner) {
		timerTicks = SelfTimer.DURATION_TICKS;
		timerOwner = owner;
		changed();
		if (level != null && !level.isClientSide()) {
			level.playSound(null, worldPosition, ModSounds.TIMER, SoundSource.BLOCKS, 1.0F, 1.0F);
		}
	}

	/** Stops the self-timer. If it was still running, its whirr is cut off for everyone who could hear it. */
	public void cancelTimer() {
		if (timerTicks > 0 && level instanceof ServerLevel serverLevel) {
			ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(ModSounds.TIMER.location(), SoundSource.BLOCKS);
			for (ServerPlayer player : serverLevel.players()) {
				if (player.position().closerThan(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition), WHIRR_HEARD_WITHIN)) {
					player.connection.send(stop);
				}
			}
		}
		timerTicks = 0;
		timerOwner = null;
	}

	/** Past this many blocks the whirr can't be heard anyway (sounds fade out by 16 blocks; a margin for movement). */
	private static final double WHIRR_HEARD_WITHIN = 48.0;

	/** Marks the tripod for saving and sends it to the clients that can see it. */
	public void changed() {
		setChanged();
		if (level != null) {
			BlockState state = getBlockState();
			level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TripodBlockEntity tripod) {
		if (tripod.timerTicks <= 0 || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		tripod.timerTicks--;
		switch (SelfTimer.at(tripod.timerTicks)) {
			case FIRE -> {
				UUID owner = tripod.timerOwner;
				tripod.cancelTimer();
				tripod.setChanged();
				TripodService.timerDone(serverLevel, tripod, owner);
			}
			case NONE -> {
			}
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		cancelTimer();
		if (level != null && !camera.isEmpty()) {
			Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, camera);
			camera = ItemStack.EMPTY;
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		camera = input.read("camera", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		yaw = Mth.wrapDegrees(input.getFloatOr("yaw", 0.0F));
		pitch = Mth.clamp(input.getFloatOr("pitch", 0.0F), -90.0F, 90.0F);
		focalMm = CameraState.nearestStopMm(input.getIntOr("focal_mm", CameraState.FOCAL_STOPS_MM[0]));
		timerTicks = Math.clamp(input.getIntOr("timer", 0), 0, SelfTimer.DURATION_TICKS);
		timerOwner = input.read("timer_owner", UUIDUtil.CODEC).orElse(null);
		if (timerOwner == null) {
			timerTicks = 0;
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!camera.isEmpty()) {
			output.store("camera", ItemStack.CODEC, camera);
		}
		output.putFloat("yaw", yaw);
		output.putFloat("pitch", pitch);
		output.putInt("focal_mm", focalMm);
		if (timerTicks > 0 && timerOwner != null) {
			output.putInt("timer", timerTicks);
			output.store("timer_owner", UUIDUtil.CODEC, timerOwner);
		}
	}

	/** Clients get the camera and aim (to draw it), not the timer. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(problemPath(), filmcamera.FilmCamera.LOGGER)) {
			TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
			if (!camera.isEmpty()) {
				output.store("camera", ItemStack.CODEC, camera);
			}
			output.putFloat("yaw", yaw);
			output.putFloat("pitch", pitch);
			output.putInt("focal_mm", focalMm);
			return output.buildResult();
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
