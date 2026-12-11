package filmcamera.found;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import filmcamera.film.FilmType;
import filmcamera.found.FoundPhotos.Photo;
import filmcamera.found.FoundPhotos.Set;

class FoundPhotosTest {
	@Test
	void idIsNameBasedUuidOfTheFoundPath() {
		assertEquals(UUID.nameUUIDFromBytes("filmcamera:found/ancient_1".getBytes(StandardCharsets.UTF_8)), FoundPhotos.id("ancient_1"));
	}

	@Test
	void listHasSixAncientAndEightExplorerInOrder() {
		assertEquals(6, FoundPhotos.in(Set.ANCIENT).size());
		assertEquals(4, FoundPhotos.in(Set.EXPLORER_EARLY).size());
		assertEquals(4, FoundPhotos.in(Set.EXPLORER_LAST).size());
		assertEquals(14, FoundPhotos.all().size());
		for (int i = 0; i < 6; i++) {
			assertEquals("ancient_" + (i + 1), FoundPhotos.in(Set.ANCIENT).get(i).name());
		}
		List<Photo> explorer = new java.util.ArrayList<>(FoundPhotos.in(Set.EXPLORER_EARLY));
		explorer.addAll(FoundPhotos.in(Set.EXPLORER_LAST));
		for (int i = 0; i < 8; i++) {
			assertEquals("explorer_" + (i + 1), explorer.get(i).name());
		}
		for (Set set : Set.values()) {
			List<Photo> photos = FoundPhotos.in(set);
			for (int i = 1; i < photos.size(); i++) {
				assertTrue(photos.get(i).order() > photos.get(i - 1).order());
			}
		}
	}

	@Test
	void filmTypeFollowsTheSet() {
		for (Photo photo : FoundPhotos.all()) {
			assertEquals(photo.set() == Set.ANCIENT ? FilmType.BLACK_AND_WHITE : FilmType.COLOR, photo.type(), photo.name());
		}
	}

	@Test
	void byIdFindsEveryPhotoAndNothingElse() {
		for (Photo photo : FoundPhotos.all()) {
			assertEquals(Optional.of(photo), FoundPhotos.byId(photo.id()));
			assertEquals(photo.id(), photo.data().id());
			assertEquals(photo.type(), photo.data().type());
		}
		assertEquals(Optional.empty(), FoundPhotos.byId(UUID.randomUUID()));
	}

	@Test
	void idsAreUnique() {
		assertEquals(FoundPhotos.all().size(), new HashSet<>(FoundPhotos.all().stream().map(Photo::id).toList()).size());
	}

	@Test
	void noteKey() {
		assertEquals("filmcamera.found.explorer_3.note", FoundPhotos.byId(FoundPhotos.id("explorer_3")).orElseThrow().noteKey());
	}
}
