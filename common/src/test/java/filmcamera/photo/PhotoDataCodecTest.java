package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import filmcamera.film.FilmType;
import filmcamera.registry.ModCodecs;

/** A watched print carries the day it was taken on its PhotoData; a photo from before that loads as an ordinary one. */
class PhotoDataCodecTest {
	private static final UUID ID = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");

	@Test
	void anOldPhotoDecodesWithNoDay() {
		JsonObject old = new JsonObject();
		old.add("id", net.minecraft.core.UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, ID).getOrThrow());
		old.addProperty("type", "color");
		PhotoData photo = ModCodecs.PHOTO.parse(JsonOps.INSTANCE, old).getOrThrow();
		assertEquals(new PhotoData(ID, FilmType.COLOR), photo);
		assertEquals(Optional.empty(), photo.watchedDay());
	}

	@Test
	void anOrdinaryPhotoIsWrittenWithoutTheField() {
		JsonElement json = ModCodecs.PHOTO.encodeStart(JsonOps.INSTANCE, new PhotoData(ID, FilmType.BLACK_AND_WHITE)).getOrThrow();
		assertFalse(json.getAsJsonObject().has("watched_day"), json.toString());
	}

	@Test
	void theDaySurvivesSavingAndLoading() {
		PhotoData photo = new PhotoData(ID, FilmType.COLOR, Optional.of(14));
		JsonElement json = ModCodecs.PHOTO.encodeStart(JsonOps.INSTANCE, photo).getOrThrow();
		assertEquals(photo, ModCodecs.PHOTO.parse(JsonOps.INSTANCE, json).getOrThrow());
	}

	@Test
	void thePhotographerSurvivesSavingAndTheNetwork() {
		PhotoData photo = new PhotoData(ID, FilmType.COLOR, Optional.empty(), Optional.of("Alex"));
		JsonElement json = ModCodecs.PHOTO.encodeStart(JsonOps.INSTANCE, photo).getOrThrow();
		assertEquals(photo, ModCodecs.PHOTO.parse(JsonOps.INSTANCE, json).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		ModCodecs.PHOTO_STREAM.encode(buf, photo);
		assertEquals(photo, ModCodecs.PHOTO_STREAM.decode(buf));
		JsonElement plain = ModCodecs.PHOTO.encodeStart(JsonOps.INSTANCE, new PhotoData(ID, FilmType.COLOR)).getOrThrow();
		assertFalse(plain.getAsJsonObject().has("photographer"), plain.toString());
	}

	@Test
	void aRollSavesItsNamesOnlyWhenItHasSome() {
		var roll = filmcamera.film.FilmRollContents.empty(FilmType.COLOR, 4).withFrame(ID, "Alex").withFrame(UUID.randomUUID());
		JsonElement json = ModCodecs.FILM_ROLL.encodeStart(JsonOps.INSTANCE, roll).getOrThrow();
		assertEquals(roll, ModCodecs.FILM_ROLL.parse(JsonOps.INSTANCE, json).getOrThrow());
		ByteBuf buf = Unpooled.buffer();
		ModCodecs.FILM_ROLL_STREAM.encode(buf, roll);
		assertEquals(roll, ModCodecs.FILM_ROLL_STREAM.decode(buf));
		var unnamed = filmcamera.film.FilmRollContents.empty(FilmType.COLOR, 4).withFrame(ID);
		JsonElement plain = ModCodecs.FILM_ROLL.encodeStart(JsonOps.INSTANCE, unnamed).getOrThrow();
		assertFalse(plain.getAsJsonObject().has("photographers"), plain.toString());
	}

	@Test
	void theDaySurvivesTheNetwork() {
		for (PhotoData photo : new PhotoData[] {new PhotoData(ID, FilmType.COLOR, Optional.of(14)), new PhotoData(ID, FilmType.COLOR)}) {
			ByteBuf buf = Unpooled.buffer();
			ModCodecs.PHOTO_STREAM.encode(buf, photo);
			assertEquals(photo, ModCodecs.PHOTO_STREAM.decode(buf));
		}
	}
}
