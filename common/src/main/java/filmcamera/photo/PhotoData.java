package filmcamera.photo;

import java.util.Optional;
import java.util.UUID;

import filmcamera.film.FilmType;

/**
 * Which photo a print shows. A watched print also carries the day it was taken, written on the back.
 * Pure Java: codecs live in {@code filmcamera.registry.ModCodecs}.
 */
public record PhotoData(UUID id, FilmType type, Optional<Integer> watchedDay) {
	public PhotoData(UUID id, FilmType type) {
		this(id, type, Optional.empty());
	}

	public boolean watched() {
		return watchedDay.isPresent();
	}
}
