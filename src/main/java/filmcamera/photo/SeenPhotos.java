package filmcamera.photo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The photos this player has already looked at, one id per line in a file, so a print only develops in
 * the first time. Losing the file only means old prints develop in once more.
 */
public final class SeenPhotos {
	private final Path file;
	private final Set<UUID> seen = new HashSet<>();

	public SeenPhotos(Path file) {
		this.file = file;
		if (Files.isRegularFile(file)) {
			try {
				for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
					try {
						seen.add(UUID.fromString(line.strip()));
					} catch (IllegalArgumentException ignored) {
						// a damaged line: skip it
					}
				}
			} catch (IOException ignored) {
				// unreadable: start empty
			}
		}
	}

	public boolean isSeen(UUID id) {
		return seen.contains(id);
	}

	public void markSeen(UUID id) {
		if (!seen.add(id)) {
			return;
		}
		try {
			Files.createDirectories(file.toAbsolutePath().getParent());
			Files.writeString(file, id + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException ignored) {
			// not remembered on disk: it will develop in again next time, which is harmless
		}
	}
}
