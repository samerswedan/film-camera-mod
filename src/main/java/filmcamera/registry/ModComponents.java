package filmcamera.registry;

import java.util.function.UnaryOperator;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

import filmcamera.FilmCamera;
import filmcamera.album.AlbumContents;
import filmcamera.film.FilmRollContents;
import filmcamera.photo.PhotoData;

public final class ModComponents {
	private ModComponents() {
	}

	/** The roll inside a camera. Absent when the camera is empty. */
	public static final DataComponentType<FilmRollContents> LOADED_FILM =
		register("loaded_film", b -> b.persistent(ModCodecs.FILM_ROLL).networkSynchronized(ModCodecs.FILM_ROLL_STREAM));

	/** The frames on an exposed or developed roll. */
	public static final DataComponentType<FilmRollContents> FILM_ROLL =
		register("film_roll", b -> b.persistent(ModCodecs.FILM_ROLL).networkSynchronized(ModCodecs.FILM_ROLL_STREAM));

	/** Which photo a print shows. */
	public static final DataComponentType<PhotoData> PHOTO =
		register("photo", b -> b.persistent(ModCodecs.PHOTO).networkSynchronized(ModCodecs.PHOTO_STREAM));

	/** The photos in an album. */
	public static final DataComponentType<AlbumContents> ALBUM =
		register("album", b -> b.persistent(ModCodecs.ALBUM).networkSynchronized(ModCodecs.ALBUM_STREAM));

	private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, FilmCamera.id(name), builder.apply(DataComponentType.builder()).build());
	}

	public static void init() {
	}
}
