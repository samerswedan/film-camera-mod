package filmcamera.watched;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Prints of the player taken in secret and found later in a chest. Each is an ordinary colour print that also carries the
 * day it was taken; that day is what marks it as watched, gives it the worn paper and writes "Day N" on the back.
 */
public final class WatchedPrints {
	public static final long TICKS_PER_DAY = 24_000L;

	private WatchedPrints() {
	}

	/** The in-game day a picture taken at {@code gameTime} belongs to, counting the first day as day 1. */
	public static int day(long gameTime) {
		return (int) (gameTime / TICKS_PER_DAY + 1);
	}

	/** A finished watched print: already developed, so it shows its picture straight away. */
	public static ItemStack print(UUID id, int day) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(id, FilmType.COLOR, Optional.of(day)));
		return stack;
	}

	/** The line written on the back of a watched print, if this is one. */
	public static Optional<Component> note(PhotoData photo) {
		return photo.watchedDay().map(day -> Component.translatable("filmcamera.watched.note", day));
	}
}
