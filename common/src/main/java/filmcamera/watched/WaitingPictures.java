package filmcamera.watched;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;

/**
 * The watched pictures each player has yet to find: one list per player per dimension, oldest first, at most
 * {@link #CAP} in each. Dimensions are keyed by their id string ({@code minecraft:overworld}). Not thread-safe:
 * use it from the server thread.
 */
public final class WaitingPictures {
	public static final int CAP = 8;

	/** One waiting picture: its photo id, the game time it was taken, and where. */
	public record Picture(UUID id, long takenAt, String dimension, double x, double y, double z) {
		public static final Codec<Picture> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(Picture::id),
			Codec.LONG.fieldOf("taken_at").forGetter(Picture::takenAt),
			Codec.STRING.fieldOf("dimension").forGetter(Picture::dimension),
			Codec.DOUBLE.fieldOf("x").forGetter(Picture::x),
			Codec.DOUBLE.fieldOf("y").forGetter(Picture::y),
			Codec.DOUBLE.fieldOf("z").forGetter(Picture::z)
		).apply(i, Picture::new));
	}

	private record PlayerEntry(UUID player, List<Picture> pictures) {
		static final Codec<PlayerEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("player").forGetter(PlayerEntry::player),
			Picture.CODEC.listOf().fieldOf("pictures").forGetter(PlayerEntry::pictures)
		).apply(i, PlayerEntry::new));
	}

	public static final Codec<WaitingPictures> CODEC = PlayerEntry.CODEC.listOf().xmap(
		WaitingPictures::fromEntries, WaitingPictures::entries);

	private final Map<UUID, Map<String, List<Picture>>> byPlayer = new LinkedHashMap<>();

	/**
	 * Adds a picture to the player's list for its dimension, kept in the order taken.
	 *
	 * @return the ids dropped because the list went over the cap, oldest first; their files are no longer needed
	 */
	public List<UUID> add(UUID player, Picture picture) {
		List<Picture> list = byPlayer.computeIfAbsent(player, p -> new LinkedHashMap<>())
			.computeIfAbsent(picture.dimension(), d -> new ArrayList<>());
		int at = list.size();
		while (at > 0 && list.get(at - 1).takenAt() > picture.takenAt()) {
			at--;
		}
		list.add(at, picture);
		List<UUID> dropped = new ArrayList<>();
		while (list.size() > CAP) {
			dropped.add(list.remove(0).id());
		}
		return dropped;
	}

	/** Removes and returns the player's oldest picture from that dimension, if it is at least {@code minAgeTicks} old. */
	public Optional<Picture> takeOldest(UUID player, String dimension, long now, long minAgeTicks) {
		List<Picture> list = list(player, dimension);
		if (list.isEmpty() || now - list.get(0).takenAt() < minAgeTicks) {
			return Optional.empty();
		}
		Picture oldest = list.remove(0);
		prune(player, dimension);
		return Optional.of(oldest);
	}

	/** The player's oldest picture from that dimension, left in place. */
	public Optional<Picture> oldest(UUID player, String dimension) {
		List<Picture> list = list(player, dimension);
		return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
	}

	public int count(UUID player, String dimension) {
		return list(player, dimension).size();
	}

	/** Makes every one of the player's pictures {@code ticks} older (a development aid). Returns how many. */
	public int ripen(UUID player, long ticks) {
		int count = 0;
		for (List<Picture> list : byPlayer.getOrDefault(player, Map.of()).values()) {
			for (int i = 0; i < list.size(); i++) {
				Picture p = list.get(i);
				list.set(i, new Picture(p.id(), p.takenAt() - ticks, p.dimension(), p.x(), p.y(), p.z()));
				count++;
			}
		}
		return count;
	}

	/** The player's pictures, dimension by dimension, oldest first: a copy. */
	public Map<String, List<Picture>> all(UUID player) {
		Map<String, List<Picture>> out = new LinkedHashMap<>();
		byPlayer.getOrDefault(player, Map.of()).forEach((dimension, list) -> out.put(dimension, List.copyOf(list)));
		return out;
	}

	public boolean isFull(UUID player, String dimension) {
		return list(player, dimension).size() >= CAP;
	}

	private List<Picture> list(UUID player, String dimension) {
		return byPlayer.getOrDefault(player, Map.of()).getOrDefault(dimension, new ArrayList<>());
	}

	private void prune(UUID player, String dimension) {
		Map<String, List<Picture>> dims = byPlayer.get(player);
		if (dims == null) {
			return;
		}
		Iterator<Map.Entry<String, List<Picture>>> it = dims.entrySet().iterator();
		while (it.hasNext()) {
			if (it.next().getValue().isEmpty()) {
				it.remove();
			}
		}
		if (dims.isEmpty()) {
			byPlayer.remove(player);
		}
	}

	private List<PlayerEntry> entries() {
		List<PlayerEntry> out = new ArrayList<>();
		byPlayer.forEach((player, dims) -> {
			List<Picture> all = new ArrayList<>();
			dims.values().forEach(all::addAll);
			out.add(new PlayerEntry(player, all));
		});
		return out;
	}

	private static WaitingPictures fromEntries(List<PlayerEntry> entries) {
		WaitingPictures waiting = new WaitingPictures();
		for (PlayerEntry entry : entries) {
			for (Picture picture : entry.pictures()) {
				waiting.add(entry.player(), picture);
			}
		}
		return waiting;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof WaitingPictures other && byPlayer.equals(other.byPlayer);
	}

	@Override
	public int hashCode() {
		return byPlayer.hashCode();
	}
}
