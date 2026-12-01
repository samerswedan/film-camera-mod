package filmcamera.film;

import java.util.Optional;

/** The two kinds of film. Pure Java: no Minecraft imports. */
public enum FilmType {
	BLACK_AND_WHITE("bw"),
	COLOR("color");

	private final String serializedName;

	FilmType(String serializedName) {
		this.serializedName = serializedName;
	}

	public String serializedName() {
		return serializedName;
	}

	/** The film type saved under {@code name}, or empty for a name no type has. */
	public static Optional<FilmType> find(String name) {
		for (FilmType type : values()) {
			if (type.serializedName.equals(name)) {
				return Optional.of(type);
			}
		}
		return Optional.empty();
	}

	public static FilmType bySerializedName(String name) {
		return find(name).orElseThrow(() -> new IllegalArgumentException("Unknown film type: " + name));
	}
}
