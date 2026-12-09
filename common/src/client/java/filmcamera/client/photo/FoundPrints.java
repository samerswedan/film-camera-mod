package filmcamera.client.photo;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import filmcamera.FilmCamera;
import filmcamera.found.FoundPhotos;

/**
 * How a found photo looks on this game: its picture comes from the mod's own files (a resource pack can replace it),
 * never from the server, and it sits on worn paper. A found photo whose picture is missing shows only that paper.
 */
public final class FoundPrints {
	public static final Identifier PAPER = FilmCamera.id("textures/misc/photo_print_found.png");
	/** A see-through picture, so the worn paper under it shows: what a found photo without its file looks like. */
	public static final Identifier BLANK = FilmCamera.id("textures/misc/photo_blank.png");

	private static final Map<UUID, Identifier> PICTURES = new HashMap<>();

	private FoundPrints() {
	}

	public static boolean isFound(UUID id) {
		return FoundPhotos.byId(id).isPresent();
	}

	/** The paper a print of this photo sits on. */
	public static Identifier paper(UUID id) {
		return isFound(id) ? PAPER : PhotoTextures.PRINT_PAPER;
	}

	/** Where a found photo's picture lives in the mod's assets. */
	public static Identifier pictureLocation(FoundPhotos.Photo photo) {
		return FilmCamera.id("textures/photo/found/" + photo.name() + ".png");
	}

	/** For a found photo, its picture, or {@link #BLANK} when the file is missing; empty for any other photo. */
	public static Optional<Identifier> picture(UUID id) {
		return FoundPhotos.byId(id).map(photo -> PICTURES.computeIfAbsent(id, unused -> {
			Identifier location = pictureLocation(photo);
			return Minecraft.getInstance().getResourceManager().getResource(location).isPresent() ? location : BLANK;
		}));
	}

	/** Forgets which pictures exist, so a changed resource pack is seen. */
	public static void clear() {
		PICTURES.clear();
	}
}
