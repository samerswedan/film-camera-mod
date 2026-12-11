package filmcamera.item;

import java.util.Optional;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import filmcamera.camera.CameraSlot;
import filmcamera.net.ModPayloads.CameraHighlightPayload;
import filmcamera.platform.Platform;

/**
 * The server side of scrolling over a camera: the client says which camera slot is highlighted, as vanilla does for a
 * bundle's selected item. Anything that doesn't name a camera in the player's open menu is ignored.
 */
public final class CameraHighlights {
	private CameraHighlights() {
	}

	public static void register() {
		Platform.get().receive(CameraHighlightPayload.TYPE, (p, sender) -> apply(sender, p.containerId(), p.slot(), p.highlight()));
	}

	/** Sets the highlight on the camera in {@code slot} of the menu {@code containerId}, if that menu is still the open one. */
	public static void apply(ServerPlayer player, int containerId, int slot, int highlight) {
		AbstractContainerMenu menu = player.containerMenu;
		if (menu.containerId != containerId || slot < 0 || slot >= menu.slots.size() || highlight < -1 || highlight > 1) {
			return;
		}
		ItemStack stack = menu.getSlot(slot).getItem();
		if (stack.getItem() instanceof CameraItem) {
			Optional<CameraSlot> chosen = CameraSlot.byId(highlight);
			CameraItem.setHighlight(stack, chosen);
		}
	}
}
