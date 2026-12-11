package filmcamera.camera;

import java.util.Optional;

/** The camera's two slots, in the order its tooltip shows them. Pure Java: no Minecraft imports. */
public enum CameraSlot {
	FILM,
	FLASH;

	/** 0 for film, 1 for the flash: how a highlight travels over the network. */
	public int id() {
		return ordinal();
	}

	/** The slot with that id, or empty for anything else (-1 means no slot). */
	public static Optional<CameraSlot> byId(int id) {
		return id >= 0 && id < values().length ? Optional.of(values()[id]) : Optional.empty();
	}
}
