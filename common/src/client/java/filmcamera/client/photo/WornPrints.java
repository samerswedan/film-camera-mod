package filmcamera.client.photo;

import org.jspecify.annotations.Nullable;

import filmcamera.photo.PhotoData;

/**
 * A watched print, found in a chest long after it was taken, is worn, and its picture is the whole sheet: the server
 * drew its old paper border, stains, creases and torn corners into it ({@code Ageing}). So it is drawn edge to edge,
 * where an ordinary print's picture is laid on clean paper.
 */
public final class WornPrints {
	private WornPrints() {
	}

	public static boolean isWorn(@Nullable PhotoData photo) {
		return photo != null && photo.watched();
	}
}
