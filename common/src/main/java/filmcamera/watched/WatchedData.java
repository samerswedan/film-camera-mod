package filmcamera.watched;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import filmcamera.FilmCamera;
import filmcamera.watched.WaitingPictures.Picture;

/** The world's {@link WaitingPictures}, saved with it as {@code filmcamera/watched.dat}. Server thread only. */
public final class WatchedData extends SavedData {
	private static final Codec<WatchedData> CODEC = RecordCodecBuilder.create(i -> i.group(
		WaitingPictures.CODEC.fieldOf("players").forGetter(d -> d.waiting)
	).apply(i, WatchedData::new));

	/**
	 * The data-fix type must not be null: 26.3's storage calls it unconditionally when the file exists. Random
	 * sequences' fixes don't touch any field this data has, and nothing is fixed within one game version.
	 */
	public static final SavedDataType<WatchedData> TYPE = new SavedDataType<>(
		FilmCamera.id("watched"), WatchedData::new, CODEC, DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	private final WaitingPictures waiting;

	public WatchedData() {
		this(new WaitingPictures());
	}

	private WatchedData(WaitingPictures waiting) {
		this.waiting = waiting;
	}

	public static WatchedData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** See {@link WaitingPictures#add}. */
	public List<UUID> add(UUID player, Picture picture) {
		setDirty();
		return waiting.add(player, picture);
	}

	/** See {@link WaitingPictures#takeOldest}. */
	public Optional<Picture> takeOldest(UUID player, String dimension, long now, long minAgeTicks) {
		Optional<Picture> taken = waiting.takeOldest(player, dimension, now, minAgeTicks);
		if (taken.isPresent()) {
			setDirty();
		}
		return taken;
	}

	public Optional<Picture> oldest(UUID player, String dimension) {
		return waiting.oldest(player, dimension);
	}

	public int count(UUID player, String dimension) {
		return waiting.count(player, dimension);
	}

	public boolean isFull(UUID player, String dimension) {
		return waiting.isFull(player, dimension);
	}
}
