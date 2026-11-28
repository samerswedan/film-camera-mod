package filmcamera.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;

import filmcamera.album.LecternAlbums;

/** An album on a lectern opens the album view (or comes back to a sneaking player) instead of the book menu. */
@Mixin(LecternBlock.class)
abstract class LecternBlockMixin {
	@Inject(method = "openScreen", at = @At("HEAD"), cancellable = true)
	private void filmcamera$openAlbum(Level level, BlockPos pos, Player player, CallbackInfo ci) {
		if (LecternAlbums.open(level, pos, player)) {
			ci.cancel();
		}
	}
}
