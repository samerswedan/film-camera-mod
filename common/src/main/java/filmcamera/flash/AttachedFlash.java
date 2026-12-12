package filmcamera.flash;

/** A flash fitted to a camera: its charge and mode. Pure Java: no Minecraft imports. */
public record AttachedFlash(int charges, FlashMode mode) {
	public AttachedFlash {
		charges = FlashCharge.clamp(charges);
		mode = mode == null ? FlashMode.ON : mode;
	}

	/** A flash just clicked onto a camera starts on. */
	public static AttachedFlash fitted(int charges) {
		return new AttachedFlash(charges, FlashMode.ON);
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

	/** Whether this flash fires for a shot: when it is on and has a charge left. */
	public boolean fires() {
		return charges > 0 && wantsToFire();
	}

	/** Whether the flash is switched on, charged or not. */
	public boolean wantsToFire() {
		return mode == FlashMode.ON;
	}
}
