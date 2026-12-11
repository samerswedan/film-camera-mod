package filmcamera.found;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * The old photographs shipped with the mod and found in the world: the ancient photos of Minecraft before the fall, and
 * the explorer's photos who went looking for the places on them. Each is an ordinary print whose fixed id says which
 * one it is, so its picture, paper, icon and note follow from its {@link PhotoData} alone.
 */
public final class FoundPhotos {
	public enum Set { ANCIENT, EXPLORER_EARLY, EXPLORER_LAST }

	public record Photo(String name, Set set, int order, FilmType type) {
		public UUID id() {
			return FoundPhotos.id(name);
		}

		/** The language key of the line written on the back, if the photo has one. */
		public String noteKey() {
			return "filmcamera.found." + name + ".note";
		}

		public PhotoData data() {
			return new PhotoData(id(), type);
		}
	}

	private static final List<Photo> ALL;
	private static final Map<UUID, Photo> BY_ID = new HashMap<>();

	static {
		List<Photo> all = new ArrayList<>();
		for (int i = 1; i <= 6; i++) {
			all.add(new Photo("ancient_" + i, Set.ANCIENT, i, FilmType.BLACK_AND_WHITE));
		}
		for (int i = 1; i <= 8; i++) {
			all.add(new Photo("explorer_" + i, i <= 4 ? Set.EXPLORER_EARLY : Set.EXPLORER_LAST, i, FilmType.COLOR));
		}
		ALL = List.copyOf(all);
		for (Photo photo : ALL) {
			BY_ID.put(photo.id(), photo);
		}
	}

	private FoundPhotos() {
	}

	/** Every found photo, ancient first, then the explorer's in the order they were taken. */
	public static List<Photo> all() {
		return ALL;
	}

	public static List<Photo> in(Set set) {
		return ALL.stream().filter(photo -> photo.set() == set).toList();
	}

	public static Optional<Photo> byId(UUID id) {
		return Optional.ofNullable(BY_ID.get(id));
	}

	public static UUID id(String name) {
		return UUID.nameUUIDFromBytes(("filmcamera:found/" + name).getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * The line written on the back of this found photo, in the game's language; empty for a photo that has none (its
	 * key is missing from the language file) and for any photo that isn't found.
	 */
	public static Optional<Component> note(UUID id) {
		return byId(id).map(Photo::noteKey).filter(key -> Language.getInstance().has(key)).map(Component::translatable);
	}

	/** A print of the photo, already old: it carries no develop marks, so it never fades in. */
	public static ItemStack print(Photo photo) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, photo.data());
		return stack;
	}
}
