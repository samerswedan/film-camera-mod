package filmcamera.flash;

import java.util.Optional;

/** When a fitted flash fires: never, in the dark, or on every shot. Pure Java: no Minecraft imports. */
public enum FlashMode {
	OFF("off"),
	AUTO("auto"),
	ON("on");

	private final String serializedName;

	FlashMode(String serializedName) {
		this.serializedName = serializedName;
	}

	public String serializedName() {
		return serializedName;
	}

	/** The next mode the mode key moves to: off, auto, on, off, ... */
	public FlashMode next() {
		return values()[(ordinal() + 1) % values().length];
	}

	public static Optional<FlashMode> find(String name) {
		for (FlashMode mode : values()) {
			if (mode.serializedName.equals(name)) {
				return Optional.of(mode);
			}
		}
		return Optional.empty();
	}

	/** For network data: an unknown name falls back to auto rather than failing. */
	public static FlashMode bySerializedName(String name) {
		return find(name).orElse(AUTO);
	}
}
