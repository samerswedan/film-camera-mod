package filmcamera.photo.cleanup;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * Looks for photo ids anywhere in a stream of bytes: as the 16 bytes a save keeps an id in, or written out in hex. It
 * doesn't care what the bytes are, so it finds a print in a chest, a frame, an album in a shulker box or another mod's
 * storage alike. It goes by an id's first half, so the worst it can do is take a photo for used that isn't.
 */
public final class IdFinder {
	private static final int HEX_DIGITS = 16;

	private final Long2ObjectOpenHashMap<UUID> wanted = new Long2ObjectOpenHashMap<>();
	private final Set<UUID> found = new HashSet<>();

	/** {@code ids} must be random (version 4) ids, as every photo's is: see {@link #canFind}. */
	public IdFinder(Collection<UUID> ids) {
		for (UUID id : ids) {
			wanted.put(id.getMostSignificantBits(), id);
		}
	}

	/** Whether an id is of the kind this looks for. */
	public static boolean canFind(UUID id) {
		return isVersion4(id.getMostSignificantBits());
	}

	private static boolean isVersion4(long firstHalf) {
		return (firstHalf & 0xF000L) == 0x4000L;
	}

	/** The ids met so far. */
	public Set<UUID> found() {
		return found;
	}

	/** Reads {@code in} to its end. */
	public void read(InputStream in) throws IOException {
		byte[] buffer = new byte[64 * 1024];
		long bytes = 0; // the last 8 bytes
		long hex = 0; // the last 16 hex digits, dashes skipped
		int digits = 0;
		for (int n; (n = in.read(buffer)) != -1; ) {
			for (int i = 0; i < n; i++) {
				int b = buffer[i];
				bytes = bytes << 8 | b & 0xFF;
				if (isVersion4(bytes)) {
					check(bytes);
				}
				int digit = hexDigit(b);
				if (digit >= 0) {
					hex = hex << 4 | digit;
					if (++digits >= HEX_DIGITS && isVersion4(hex)) {
						check(hex);
					}
				} else if (b != '-') {
					digits = 0;
				}
			}
		}
	}

	private static int hexDigit(int b) {
		if (b >= '0' && b <= '9') {
			return b - '0';
		}
		int lower = b | 0x20;
		return lower >= 'a' && lower <= 'f' ? lower - 'a' + 10 : -1;
	}

	private void check(long firstHalf) {
		UUID id = wanted.get(firstHalf);
		if (id != null) {
			found.add(id);
		}
	}
}
