package filmcamera.flash;

import java.util.Optional;

/** Whether a fitted flash fires: never, or on every shot. Pure Java: no Minecraft imports. */
public enum FlashMode {
	OFF("off"),
	ON("on");

	private final String serializedName;

	FlashMode(String serializedName) {
		this.serializedName = serializedName;
	}

	public String serializedName() {
		return serializedName;
	}

	/** The mode the mode key switches to: off to on, on to off. */
	public FlashMode next() {
		return values()[(ordinal() + 1) % values().length];
	}

	/** The mode with this name. "auto", a mode flashes once had, is read as on, so saved cameras keep their flash. */
	public static Optional<FlashMode> find(String name) {
		if ("auto".equals(name)) {
			return Optional.of(ON);
		}
		for (FlashMode mode : values()) {
			if (mode.serializedName.equals(name)) {
				return Optional.of(mode);
			}
		}
		return Optional.empty();
	}

	/** For network data: an unknown name falls back to on rather than failing. */
	public static FlashMode bySerializedName(String name) {
		return find(name).orElse(ON);
	}
}
