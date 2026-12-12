package filmcamera.album;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;


import filmcamera.item.AlbumItem;
import filmcamera.net.ModPayloads.AlbumViewPayload;
import filmcamera.registry.ModComponents;
import filmcamera.platform.Platform;

/**
 * Albums on lecterns. Placing one works like a book because the album is in the {@code lectern_books}
 * tag; opening it is handled here (called from a mixin on the lectern's private openScreen).
 */
public final class LecternAlbums {
	private LecternAlbums() {
	}

	/** @return true if the lectern held an album and this handled the interaction */
	public static boolean open(Level level, BlockPos pos, Player player) {
		if (!(level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) || !(lectern.getBook().getItem() instanceof AlbumItem)) {
			return false;
		}
		// Like a book's "Take Book": not for players who can't build (adventure mode), who read it instead.
		if (player.isSecondaryUseActive() && player.mayBuild()) {
			ItemStack album = lectern.getBook().copy();
			lectern.setBook(ItemStack.EMPTY);
			LecternBlock.resetBookState(player, level, pos, level.getBlockState(pos), false);
			player.getInventory().placeItemBackInInventory(album, Prediction.SERVER_ONLY);
			return true;
		}
		if (player instanceof ServerPlayer serverPlayer && Platform.get().canSend(serverPlayer, AlbumViewPayload.TYPE)) {
			AlbumContents contents = lectern.getBook().getOrDefault(ModComponents.ALBUM, AlbumContents.EMPTY);
			Platform.get().send(serverPlayer, new AlbumViewPayload(contents));
		}
		return true;
	}
}
