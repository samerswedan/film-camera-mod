package filmcamera.album;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import filmcamera.item.AlbumItem;
import filmcamera.net.ModPayloads.AlbumAddPayload;
import filmcamera.net.ModPayloads.AlbumCaptionPayload;
import filmcamera.net.ModPayloads.AlbumRemovePayload;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Server side of album editing. Every request is checked against what the player really holds, so a
 * modified client can only do what the album screen allows.
 */
public final class AlbumService {
	private AlbumService() {
	}

	public static void register() {
		ServerPlayNetworking.registerGlobalReceiver(AlbumAddPayload.TYPE, (p, ctx) -> add(ctx.player(), p.slot()));
		ServerPlayNetworking.registerGlobalReceiver(AlbumRemovePayload.TYPE, (p, ctx) -> remove(ctx.player(), p.index()));
		ServerPlayNetworking.registerGlobalReceiver(AlbumCaptionPayload.TYPE, (p, ctx) -> caption(ctx.player(), p.index(), p.caption()));
	}

	/** The album in the main hand, else the off hand, else {@link ItemStack#EMPTY}. */
	public static ItemStack heldAlbum(ServerPlayer player) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.getItem() instanceof AlbumItem) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static AlbumContents contents(ItemStack album) {
		return album.getOrDefault(ModComponents.ALBUM, AlbumContents.EMPTY);
	}

	/** Moves one photo from an inventory slot into the held album. */
	public static boolean add(ServerPlayer player, int slot) {
		ItemStack album = heldAlbum(player);
		if (album.isEmpty() || slot < 0 || slot >= player.getInventory().getContainerSize()) {
			return false;
		}
		ItemStack photo = player.getInventory().getItem(slot);
		PhotoData data = photo.get(ModComponents.PHOTO);
		AlbumContents contents = contents(album);
		if (!photo.is(ModItems.PHOTO) || data == null || contents.isFull()) {
			return false;
		}
		String caption = photo.getCustomName() == null ? "" : photo.getCustomName().getString();
		album.set(ModComponents.ALBUM, contents.withAdded(new AlbumEntry(data, caption)));
		photo.shrink(1);
		return true;
	}

	/** Takes a photo out of the held album and gives it back to the player. */
	public static boolean remove(ServerPlayer player, int index) {
		ItemStack album = heldAlbum(player);
		AlbumContents contents = contents(album);
		if (album.isEmpty() || index < 0 || index >= contents.entries().size()) {
			return false;
		}
		ItemStack photo = new ItemStack(ModItems.PHOTO);
		photo.set(ModComponents.PHOTO, contents.entries().get(index).photo());
		album.set(ModComponents.ALBUM, contents.withRemoved(index));
		player.getInventory().placeItemBackInInventory(photo, Prediction.SERVER_ONLY);
		return true;
	}

	public static boolean caption(ServerPlayer player, int index, String caption) {
		ItemStack album = heldAlbum(player);
		AlbumContents contents = contents(album);
		if (album.isEmpty() || index < 0 || index >= contents.entries().size()) {
			return false;
		}
		album.set(ModComponents.ALBUM, contents.withCaption(index, caption));
		return true;
	}
}
