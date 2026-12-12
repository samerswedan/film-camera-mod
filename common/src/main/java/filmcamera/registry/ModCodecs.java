package filmcamera.registry;


import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.flash.AttachedFlash;
import filmcamera.flash.FlashCharge;
import filmcamera.flash.FlashMode;
import filmcamera.photo.PhotoData;

/** Minecraft codecs for the pure data types, kept here so the pure packages stay free of Minecraft imports. */
public final class ModCodecs {
	private ModCodecs() {
	}

	// An unknown name (a hand-edited item, say) is a parse error the game reports, not an exception.
	public static final Codec<FilmType> FILM_TYPE = Codec.STRING.comapFlatMap(
		name -> FilmType.find(name).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown film type: " + name)),
		FilmType::serializedName);
	public static final StreamCodec<ByteBuf, FilmType> FILM_TYPE_STREAM =
		ByteBufCodecs.STRING_UTF8.map(FilmType::bySerializedName, FilmType::serializedName);

	public static final Codec<FilmRollContents> FILM_ROLL = RecordCodecBuilder.create(i -> i.group(
		FILM_TYPE.fieldOf("type").forGetter(FilmRollContents::type),
		UUIDUtil.CODEC.listOf().fieldOf("frames").forGetter(FilmRollContents::frames),
		Codec.INT.fieldOf("capacity").forGetter(FilmRollContents::capacity),
		// Left out when no frame has a name (single player), so those rolls save as they always did.
		Codec.STRING.listOf().optionalFieldOf("photographers", java.util.List.of()).forGetter(r ->
			r.photographers().stream().allMatch(String::isEmpty) ? java.util.List.of() : r.photographers())
	).apply(i, FilmRollContents::new));

	/** A player's name is at most 16 characters; this leaves room without accepting junk. */
	private static final int MAX_NAME = 64;

	public static final StreamCodec<ByteBuf, FilmRollContents> FILM_ROLL_STREAM = StreamCodec.composite(
		FILM_TYPE_STREAM, FilmRollContents::type,
		UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(FilmRollContents.MAX_FRAMES)), FilmRollContents::frames,
		ByteBufCodecs.VAR_INT, FilmRollContents::capacity,
		ByteBufCodecs.stringUtf8(MAX_NAME).apply(ByteBufCodecs.list(FilmRollContents.MAX_FRAMES)), FilmRollContents::photographers,
		FilmRollContents::new
	);

	public static final Codec<PhotoData> PHOTO = RecordCodecBuilder.create(i -> i.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(PhotoData::id),
		FILM_TYPE.fieldOf("type").forGetter(PhotoData::type),
		Codec.INT.optionalFieldOf("watched_day").forGetter(PhotoData::watchedDay),
		Codec.STRING.optionalFieldOf("photographer").forGetter(PhotoData::photographer)
	).apply(i, PhotoData::new));

	public static final StreamCodec<ByteBuf, PhotoData> PHOTO_STREAM = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC, PhotoData::id,
		FILM_TYPE_STREAM, PhotoData::type,
		ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), PhotoData::watchedDay,
		ByteBufCodecs.optional(ByteBufCodecs.stringUtf8(MAX_NAME)), PhotoData::photographer,
		PhotoData::new
	);

	public static final Codec<AlbumEntry> ALBUM_ENTRY = RecordCodecBuilder.create(i -> i.group(
		PHOTO.fieldOf("photo").forGetter(AlbumEntry::photo),
		Codec.STRING.optionalFieldOf("caption", "").forGetter(AlbumEntry::caption)
	).apply(i, AlbumEntry::new));

	public static final Codec<AlbumContents> ALBUM =
		ALBUM_ENTRY.listOf().xmap(AlbumContents::new, AlbumContents::entries);

	/** Captions are at most 32 characters once sanitized; 64 leaves room without accepting junk. */
	public static final StreamCodec<ByteBuf, AlbumEntry> ALBUM_ENTRY_STREAM = StreamCodec.composite(
		PHOTO_STREAM, AlbumEntry::photo,
		ByteBufCodecs.stringUtf8(AlbumContents.MAX_CAPTION * 2), AlbumEntry::caption,
		AlbumEntry::new
	);

	public static final StreamCodec<ByteBuf, AlbumContents> ALBUM_STREAM =
		ALBUM_ENTRY_STREAM.apply(ByteBufCodecs.list(AlbumContents.MAX)).map(AlbumContents::new, AlbumContents::entries);

	public static final Codec<FlashMode> FLASH_MODE = Codec.STRING.comapFlatMap(
		name -> FlashMode.find(name).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown flash mode: " + name)),
		FlashMode::serializedName);
	public static final StreamCodec<ByteBuf, FlashMode> FLASH_MODE_STREAM =
		ByteBufCodecs.STRING_UTF8.map(FlashMode::bySerializedName, FlashMode::serializedName);

	/** A charge outside 0 to 32 (a command, say) is pulled into range rather than rejected, so the item still loads. */
	public static final Codec<Integer> FLASH_CHARGE = Codec.INT.xmap(FlashCharge::clamp, c -> c);
	public static final StreamCodec<ByteBuf, Integer> FLASH_CHARGE_STREAM = ByteBufCodecs.VAR_INT.map(FlashCharge::clamp, c -> c);

	public static final Codec<AttachedFlash> ATTACHED_FLASH = RecordCodecBuilder.create(i -> i.group(
		FLASH_CHARGE.fieldOf("charges").forGetter(AttachedFlash::charges),
		FLASH_MODE.optionalFieldOf("mode", FlashMode.ON).forGetter(AttachedFlash::mode)
	).apply(i, AttachedFlash::new));

	public static final StreamCodec<ByteBuf, AttachedFlash> ATTACHED_FLASH_STREAM = StreamCodec.composite(
		FLASH_CHARGE_STREAM, AttachedFlash::charges,
		FLASH_MODE_STREAM, AttachedFlash::mode,
		AttachedFlash::new
	);
}
