package filmcamera.registry;

import java.util.function.UnaryOperator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Unit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

import filmcamera.FilmCamera;
import filmcamera.platform.Registrar;
import filmcamera.album.AlbumContents;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.photo.PhotoData;

public final class ModComponents {
	private ModComponents() {
	}

	/** The roll inside a camera. Absent when the camera is empty. */
	public static DataComponentType<FilmRollContents> LOADED_FILM;

	/** The frames on an exposed or developed roll. */
	public static DataComponentType<FilmRollContents> FILM_ROLL;

	/** Which photo a print shows. */
	public static DataComponentType<PhotoData> PHOTO;

	/** The photos in an album. */
	public static DataComponentType<AlbumContents> ALBUM;

	/** The flash fitted to a camera. Absent when there is none. */
	public static DataComponentType<AttachedFlash> FLASH;

	/**
	 * The camera slot highlighted by scrolling over it in an inventory, as a {@link CameraSlot#id()}; absent when none.
	 * Sent in full over the network, but its codec writes nothing and reads back -1 (none), as vanilla leaves a bundle's
	 * selected item out of its codec: never saved, and clicks can hash it (the client hashes every component it can't
	 * leave out, and crashes on one with no codec).
	 */
	public static DataComponentType<Integer> CAMERA_HIGHLIGHT;

	/** A loose flash unit's charge. */
	public static DataComponentType<Integer> FLASH_CHARGE;

	// Both marks come and go on a print in hand; PrintSwapMixin keeps that from dropping the hand.

	/** A print fresh from the darkroom that nobody has held yet: blank paper until it is. */
	public static DataComponentType<Unit> UNDEVELOPED;

	/** A print developing in: the game tick it was first held. Removed once it has developed. */
	public static DataComponentType<Long> DEVELOPING;

	public static void register(Registrar registrar) {
		LOADED_FILM = component(registrar, "loaded_film", b -> b.persistent(ModCodecs.FILM_ROLL).networkSynchronized(ModCodecs.FILM_ROLL_STREAM));
		FILM_ROLL = component(registrar, "film_roll", b -> b.persistent(ModCodecs.FILM_ROLL).networkSynchronized(ModCodecs.FILM_ROLL_STREAM));
		PHOTO = component(registrar, "photo", b -> b.persistent(ModCodecs.PHOTO).networkSynchronized(ModCodecs.PHOTO_STREAM));
		ALBUM = component(registrar, "album", b -> b.persistent(ModCodecs.ALBUM).networkSynchronized(ModCodecs.ALBUM_STREAM));
		FLASH = component(registrar, "flash", b -> b.persistent(ModCodecs.ATTACHED_FLASH).networkSynchronized(ModCodecs.ATTACHED_FLASH_STREAM));
		FLASH_CHARGE = component(registrar, "flash_charge", b -> b.persistent(ModCodecs.FLASH_CHARGE).networkSynchronized(ModCodecs.FLASH_CHARGE_STREAM));
		CAMERA_HIGHLIGHT = component(registrar, "camera_highlight", b -> b.persistent(MapCodec.unitCodec(-1)).networkSynchronized(ByteBufCodecs.VAR_INT));
		UNDEVELOPED = component(registrar, "undeveloped", b -> b.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));
		DEVELOPING = component(registrar, "developing", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
	}

	private static <T> DataComponentType<T> component(Registrar registrar, String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
		return registrar.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ResourceKey.create(Registries.DATA_COMPONENT_TYPE, FilmCamera.id(name)),
			builder.apply(DataComponentType.builder()).build());
	}
}
