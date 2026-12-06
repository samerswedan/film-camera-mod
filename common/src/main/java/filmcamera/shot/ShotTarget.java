package filmcamera.shot;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;
import filmcamera.item.CameraItem;
import filmcamera.tripod.TripodService;

/**
 * The camera a player's shot or flash goes to: the one in their main hand, or the one on a tripod they may use.
 * {@link #changed()} must be called after the camera stack is changed, so a tripod saves and re-sends it.
 */
public record ShotTarget(ItemStack camera, Optional<TripodBlockEntity> tripod, Vec3 lens) {
	/**
	 * Finds the camera for {@code player}: the tripod at {@code tripodPos} if one is given and the player may shoot
	 * with it, else nothing; the main hand if no tripod is given.
	 */
	public static Optional<ShotTarget> resolve(ServerPlayer player, Optional<BlockPos> tripodPos) {
		if (tripodPos.isPresent()) {
			return TripodService.usableTripod(player, tripodPos.get())
				.map(tripod -> new ShotTarget(tripod.camera(), Optional.of(tripod), TripodService.lensPosition(tripod)));
		}
		ItemStack hand = player.getMainHandItem();
		if (!(hand.getItem() instanceof CameraItem)) {
			return Optional.empty();
		}
		return Optional.of(new ShotTarget(hand, Optional.empty(), player.getEyePosition()));
	}

	public void changed() {
		tripod.ifPresent(TripodBlockEntity::changed);
	}
}
