package filmcamera.film;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What is on a roll of film: its type, the photo ids shot so far (in order), and how many shots it holds. Beside each
 * frame is the name of the player who took it, written only in multiplayer, or {@code ""} when no name was written.
 * Immutable. Pure Java: no Minecraft imports.
 */
public record FilmRollContents(FilmType type, List<UUID> frames, int capacity, List<String> photographers) {
	/** The most frames a roll can hold: the frame list is sent to clients with this limit. */
	public static final int MAX_FRAMES = 256;

	/**
	 * Saved data and commands can ask for anything, so the roll keeps itself in range: 1 to {@link #MAX_FRAMES} shots,
	 * and no more frames than that. More would kick whoever holds the roll, since clients are sent at most that many.
	 */
	public FilmRollContents {
		frames = List.copyOf(frames.size() > MAX_FRAMES ? frames.subList(0, MAX_FRAMES) : frames);
		capacity = Math.clamp(capacity, 1, MAX_FRAMES);
		// One name per frame, whatever saved data says: missing ones (rolls from before names were kept) are "".
		List<String> names = new ArrayList<>(photographers.subList(0, Math.min(photographers.size(), frames.size())));
		while (names.size() < frames.size()) {
			names.add("");
		}
		photographers = List.copyOf(names);
	}

	public FilmRollContents(FilmType type, List<UUID> frames, int capacity) {
		this(type, frames, capacity, List.of());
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
		return withFrame(id, "");
	}

	/** Adds a frame taken by {@code photographer}, or by nobody named if it is {@code ""}. */
	public FilmRollContents withFrame(UUID id, String photographer) {
		if (isFull()) {
			throw new IllegalStateException("Roll is full");
		}
		List<UUID> next = new ArrayList<>(frames);
		next.add(id);
		List<String> names = new ArrayList<>(photographers);
		names.add(photographer);
		return new FilmRollContents(type, next, capacity, names);
	}

	/** Who took frame {@code index}, if a name was written. */
	public Optional<String> photographer(int index) {
		return index >= 0 && index < photographers.size() && !photographers.get(index).isEmpty()
			? Optional.of(photographers.get(index)) : Optional.empty();
	}
}
