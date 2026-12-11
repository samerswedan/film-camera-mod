package filmcamera.flash;

/** A flash fitted to a camera: its charge and mode. Pure Java: no Minecraft imports. */
public record AttachedFlash(int charges, FlashMode mode) {
	public AttachedFlash {
		charges = FlashCharge.clamp(charges);
		mode = mode == null ? FlashMode.AUTO : mode;
	}

	/** A flash just clicked onto a camera starts on auto. */
	public static AttachedFlash fitted(int charges) {
		return new AttachedFlash(charges, FlashMode.AUTO);
	}

	public AttachedFlash withCharges(int newCharges) {
		return new AttachedFlash(newCharges, mode);
	}

	public AttachedFlash withMode(FlashMode newMode) {
		return new AttachedFlash(charges, newMode);
	}

	/** One flash used. */
	public AttachedFlash used() {
		return withCharges(charges - 1);
	}

	/**
	 * Whether this flash fires for a shot where the light at the camera is {@code brightness} (0 to 15): always when on,
	 * in the dark when auto, never when off or empty.
	 */
	public boolean firesAt(int brightness) {
		return charges > 0 && wantsToFireAt(brightness);
	}

	/** Whether the mode calls for the flash at that light, charged or not: always when on, in the dark when auto. */
	public boolean wantsToFireAt(int brightness) {
		return switch (mode) {
			case OFF -> false;
			case ON -> true;
			case AUTO -> brightness < AUTO_BELOW;
		};
	}

	/** Auto fires below this light level: where mobs may spawn, so in caves and at night. */
	public static final int AUTO_BELOW = 8;
}
