package filmcamera.client.camera;

import java.util.Optional;

import org.joml.Vector2i;

import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import filmcamera.camera.CameraSlot;
import filmcamera.camera.CameraSlots;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.CameraHighlightPayload;
import filmcamera.registry.ModComponents;

/**
 * Scrolling over a camera in an inventory highlights its film or flash slot, as scrolling over a bundle picks an item;
 * the server is told, so a right-click takes out the highlighted slot. Moving off the camera clears the highlight.
 */
public final class CameraMouseActions implements ItemSlotMouseAction {
	private final ScrollWheelHandler scrollWheelHandler = new ScrollWheelHandler();

	@Override
	public boolean matches(Slot slot) {
		return slot.getItem().getItem() instanceof CameraItem;
	}

	@Override
	public boolean onMouseScrolled(double scrollX, double scrollY, int slotIndex, ItemStack camera) {
		boolean hasFilm = CameraItem.loadedFilm(camera).isPresent();
		boolean hasFlash = CameraItem.flash(camera).isPresent();
		if (!hasFilm && !hasFlash) {
			return false;
		}
		Vector2i wheelXY = scrollWheelHandler.onMouseScroll(scrollX, scrollY);
		int wheel = wheelXY.y == 0 ? -wheelXY.x : wheelXY.y;
		if (wheel != 0) {
			// As with a bundle, scrolling down moves forward: film, then flash, then off.
			Optional<CameraSlot> next = CameraSlots.nextHighlight(CameraItem.highlight(camera), -wheel, hasFilm, hasFlash);
			highlight(camera, slotIndex, next);
		}
		return true;
	}

	@Override
	public void onStopHovering(Slot hoveredSlot) {
		clear(hoveredSlot);
	}

	@Override
	public void onSlotClicked(Slot slot, ContainerInput containerInput) {
		if (containerInput == ContainerInput.QUICK_MOVE || containerInput == ContainerInput.SWAP) {
			clear(slot);
		}
	}

	private static void clear(Slot slot) {
		ItemStack stack = slot.getItem();
		if (stack.getItem() instanceof CameraItem && stack.has(ModComponents.CAMERA_HIGHLIGHT)) {
			highlight(stack, slot.index, Optional.empty());
		}
	}

	private static void highlight(ItemStack camera, int slotIndex, Optional<CameraSlot> slot) {
		CameraItem.setHighlight(camera, slot);
		if (ClientPlatform.get().canSend(CameraHighlightPayload.TYPE)) {
			ClientPlatform.get().sendToServer(new CameraHighlightPayload(slotIndex, slot.map(CameraSlot::id).orElse(-1)));
		}
	}
}
