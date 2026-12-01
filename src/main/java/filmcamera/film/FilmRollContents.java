package filmcamera.film;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What is on a roll of film: its type, the photo ids shot so far (in order), and how many shots it holds.
 * Immutable. Pure Java: no Minecraft imports.
 */
public record FilmRollContents(FilmType type, List<UUID> frames, int capacity) {
	/** The most frames a roll can hold: the frame list is sent to clients with this limit. */
	public static final int MAX_FRAMES = 256;

	public FilmRollContents {
		frames = List.copyOf(frames);
		if (capacity < 1) {
			throw new IllegalArgumentException("capacity must be at least 1");
		}
	}

	public static FilmRollContents empty(FilmType type, int capacity) {
		return new FilmRollContents(type, List.of(), capacity);
	}

	public int shotsLeft() {
		return Math.max(0, capacity - frames.size());
	}

	public boolean isFull() {
		return frames.size() >= capacity;
	}

	public boolean isEmpty() {
		return frames.isEmpty();
	}

	public FilmRollContents withFrame(UUID id) {
		if (isFull()) {
			throw new IllegalStateException("Roll is full");
		}
		List<UUID> next = new ArrayList<>(frames);
		next.add(id);
		return new FilmRollContents(type, next, capacity);
	}
}
