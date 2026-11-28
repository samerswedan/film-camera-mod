package filmcamera.photo;

import java.util.UUID;

import filmcamera.film.FilmType;

/** Which photo a print shows. Pure Java: codecs live in {@code filmcamera.registry.ModCodecs}. */
public record PhotoData(UUID id, FilmType type) {
}
