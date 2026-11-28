package filmcamera.album;

import java.util.ArrayList;
import java.util.List;

/** The photos in an album, in order. Never more than {@link #MAX}. Pure Java: no Minecraft imports. */
public record AlbumContents(List<AlbumEntry> entries) {
	public static final int MAX = 16;
	public static final int MAX_CAPTION = 32;
	public static final AlbumContents EMPTY = new AlbumContents(List.of());

	public AlbumContents {
		entries = List.copyOf(entries.size() > MAX ? entries.subList(0, MAX) : entries);
	}

	public boolean isFull() {
		return entries.size() >= MAX;
	}

	public AlbumContents withAdded(AlbumEntry entry) {
		if (isFull()) {
			throw new IllegalStateException("Album is full");
		}
		List<AlbumEntry> next = new ArrayList<>(entries);
		next.add(entry);
		return new AlbumContents(next);
	}

	public AlbumContents withRemoved(int index) {
		List<AlbumEntry> next = new ArrayList<>(entries);
		next.remove(index);
		return new AlbumContents(next);
	}

	public AlbumContents withCaption(int index, String caption) {
		List<AlbumEntry> next = new ArrayList<>(entries);
		next.set(index, new AlbumEntry(entries.get(index).photo(), caption));
		return new AlbumContents(next);
	}
}
