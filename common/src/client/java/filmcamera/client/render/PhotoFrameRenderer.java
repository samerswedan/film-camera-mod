package filmcamera.client.render;

import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;

import filmcamera.client.photo.PhotoTextures;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;

/**
 * Draws a photo in an item frame the way vanilla draws a map: flat, filling the frame, turned by the
 * frame's rotation, lit up in a glow frame. The photo is shown on its print paper, which fills the frame. It reuses the map path by pointing the map state's texture at
 * the photo, so no rendering code of our own is needed.
 */
public final class PhotoFrameRenderer {
	/** Marks the state as "has a map" for the renderer. Never looked up: real map ids are never negative. */
	private static final MapId PHOTO_MAP_ID = new MapId(-1);

	private PhotoFrameRenderer() {
	}

	public static void apply(ItemStack stack, ItemFrameRenderState state, BlockModelResolver blockModelResolver) {
		PhotoData photo = stack.get(ModComponents.PHOTO);
		if (photo == null) {
			return;
		}
		state.mapId = PHOTO_MAP_ID;
		state.mapRenderState.texture = PhotoTextures.onPaper(photo.id());
		state.mapRenderState.decorations.clear();
		if (!state.isInvisible) {
			blockModelResolver.updateForItemFrame(state.frameModel, state.isGlowFrame, true);
		}
	}
}
