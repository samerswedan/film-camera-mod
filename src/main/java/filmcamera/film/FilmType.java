package filmcamera.film;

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

	public static FilmType bySerializedName(String name) {
		for (FilmType type : values()) {
			if (type.serializedName.equals(name)) {
				return type;
			}
		}
		throw new IllegalArgumentException("Unknown film type: " + name);
	}
}
