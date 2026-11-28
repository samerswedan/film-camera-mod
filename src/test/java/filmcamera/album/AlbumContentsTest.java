package filmcamera.album;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;

class AlbumContentsTest {
	private static AlbumEntry entry() {
		return new AlbumEntry(new PhotoData(UUID.randomUUID(), FilmType.COLOR), "");
	}

	@Test
	void addUpToSixteen() {
		AlbumContents a = AlbumContents.EMPTY;
		for (int i = 0; i < AlbumContents.MAX; i++) {
			a = a.withAdded(entry());
		}
		AlbumContents full = a;
		assertEquals(16, full.entries().size());
		assertThrows(IllegalStateException.class, () -> full.withAdded(entry()));
	}

	@Test
	void captionIsTrimmedAndSanitized() {
		AlbumContents a = AlbumContents.EMPTY.withAdded(entry()).withCaption(0, "a\u0007b" + "x".repeat(50));
		String caption = a.entries().get(0).caption();
		assertEquals(32, caption.length());
		assertFalse(caption.contains("\u0007"));
		assertEquals("ab", caption.substring(0, 2));
	}

	@Test
	void sectionSignIsStripped() {
		AlbumContents a = AlbumContents.EMPTY.withAdded(entry()).withCaption(0, "§cred");
		assertEquals("red", a.entries().get(0).caption(), "the code and its letter are dropped");
	}

	@Test
	void removeShifts() {
		AlbumEntry first = entry();
		AlbumEntry second = entry();
		AlbumEntry third = entry();
		AlbumContents a = AlbumContents.EMPTY.withAdded(first).withAdded(second).withAdded(third).withRemoved(1);
		assertEquals(List.of(first, third), a.entries());
	}

	@Test
	void badIndexesThrow() {
		AlbumContents a = AlbumContents.EMPTY.withAdded(entry());
		assertThrows(IndexOutOfBoundsException.class, () -> a.withRemoved(1));
		assertThrows(IndexOutOfBoundsException.class, () -> a.withCaption(-1, "x"));
	}

	@Test
	void oversizedDataIsCutToSixteen() {
		List<AlbumEntry> many = new ArrayList<>();
		for (int i = 0; i < 40; i++) {
			many.add(entry());
		}
		assertEquals(16, new AlbumContents(many).entries().size());
	}
}
