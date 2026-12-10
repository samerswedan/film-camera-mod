package filmcamera.client.photo;

import net.minecraft.resources.Identifier;

import org.jspecify.annotations.Nullable;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoData;

/** Which paper a print sits on: a watched print, found in a chest long after it was taken, is on worn paper. */
public final class WornPrints {
	public static final Identifier PAPER = FilmCamera.id("textures/misc/photo_print_worn.png");

	private WornPrints() {
	}

	public static boolean isWorn(@Nullable PhotoData photo) {
		return photo != null && photo.watched();
	}

	/** The paper a print of this photo sits on. */
	public static Identifier paper(@Nullable PhotoData photo) {
		return isWorn(photo) ? PAPER : PhotoTextures.PRINT_PAPER;
	}
}
