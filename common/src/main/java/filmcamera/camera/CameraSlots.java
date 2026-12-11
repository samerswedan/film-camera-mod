package filmcamera.camera;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import filmcamera.film.FilmRollContents;

/**
 * What comes out of a camera, and how scrolling moves its highlight, bundle-style. A right-click with nothing highlighted
 * never opens the camera on a partly shot roll: only a highlighted film slot does. Pure Java: no Minecraft imports.
 */
public final class CameraSlots {
	/** Where the loaded roll is: none, unshot, partly shot, or shot to the end. */
	public enum Roll { NONE, FRESH, STARTED, FINISHED }

	private CameraSlots() {
	}

	public static Roll roll(Optional<FilmRollContents> film) {
		if (film.isEmpty()) {
			return Roll.NONE;
		}
		if (film.get().isEmpty()) {
			return Roll.FRESH;
		}
		return film.get().shotsLeft() == 0 ? Roll.FINISHED : Roll.STARTED;
	}

	/**
	 * The slot a right-click with an empty cursor empties. A highlighted filled slot comes out whatever it holds. With no
	 * (filled) highlight, only safe things come out: a fresh or finished roll first, otherwise the flash.
	 */
	public static Optional<CameraSlot> toTake(Optional<CameraSlot> highlight, Roll roll, boolean hasFlash) {
		if (highlight.isPresent() && filled(highlight.get(), roll != Roll.NONE, hasFlash)) {
			return highlight;
		}
		if (roll == Roll.FRESH || roll == Roll.FINISHED) {
			return Optional.of(CameraSlot.FILM);
		}
		return hasFlash ? Optional.of(CameraSlot.FLASH) : Optional.empty();
	}

	/** The highlight after one scroll step: through the filled slots and then off, wrapping round. */
	public static Optional<CameraSlot> nextHighlight(Optional<CameraSlot> current, int wheel, boolean hasFilm, boolean hasFlash) {
		List<Optional<CameraSlot>> cycle = new ArrayList<>();
		cycle.add(Optional.empty());
		if (hasFilm) {
			cycle.add(Optional.of(CameraSlot.FILM));
		}
		if (hasFlash) {
			cycle.add(Optional.of(CameraSlot.FLASH));
		}
		if (cycle.size() == 1 || wheel == 0) {
			return cycle.size() == 1 ? Optional.empty() : current;
		}
		int at = Math.max(0, cycle.indexOf(current));
		return cycle.get(Math.floorMod(at + Integer.signum(wheel), cycle.size()));
	}

	private static boolean filled(CameraSlot slot, boolean hasFilm, boolean hasFlash) {
		return slot == CameraSlot.FILM ? hasFilm : hasFlash;
	}
}
