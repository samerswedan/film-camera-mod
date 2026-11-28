package filmcamera.registry;


import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;

/** Minecraft codecs for the pure data types, kept here so the pure packages stay free of Minecraft imports. */
public final class ModCodecs {
	private ModCodecs() {
	}

	public static final Codec<FilmType> FILM_TYPE = Codec.STRING.xmap(FilmType::bySerializedName, FilmType::serializedName);
	public static final StreamCodec<ByteBuf, FilmType> FILM_TYPE_STREAM =
		ByteBufCodecs.STRING_UTF8.map(FilmType::bySerializedName, FilmType::serializedName);

	public static final Codec<FilmRollContents> FILM_ROLL = RecordCodecBuilder.create(i -> i.group(
		FILM_TYPE.fieldOf("type").forGetter(FilmRollContents::type),
		UUIDUtil.CODEC.listOf().fieldOf("frames").forGetter(FilmRollContents::frames),
		Codec.INT.fieldOf("capacity").forGetter(FilmRollContents::capacity)
	).apply(i, FilmRollContents::new));

	public static final StreamCodec<ByteBuf, FilmRollContents> FILM_ROLL_STREAM = StreamCodec.composite(
		FILM_TYPE_STREAM, FilmRollContents::type,
		UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(256)), FilmRollContents::frames,
		ByteBufCodecs.VAR_INT, FilmRollContents::capacity,
		FilmRollContents::new
	);

	public static final Codec<PhotoData> PHOTO = RecordCodecBuilder.create(i -> i.group(
		UUIDUtil.CODEC.fieldOf("id").forGetter(PhotoData::id),
		FILM_TYPE.fieldOf("type").forGetter(PhotoData::type)
	).apply(i, PhotoData::new));

	public static final StreamCodec<ByteBuf, PhotoData> PHOTO_STREAM = StreamCodec.composite(
		UUIDUtil.STREAM_CODEC, PhotoData::id,
		FILM_TYPE_STREAM, PhotoData::type,
		PhotoData::new
	);

}
