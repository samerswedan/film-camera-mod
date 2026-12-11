package filmcamera.flash;

/**
 * A flash's charge: glowstone dust gives {@link #PER_DUST} flashes each, up to {@link #MAX}. Pure Java: no Minecraft
 * imports.
 */
public final class FlashCharge {
	public static final int MAX = 32;
	public static final int PER_DUST = 4;

	private FlashCharge() {
	}

	/** A charge read from saved data or the network, kept in range. */
	public static int clamp(int charges) {
		return Math.clamp(charges, 0, MAX);
	}

	/** How many of {@code dustAvailable} dust a flash holding {@code charges} takes: only what fits whole. */
	public static int dustToUse(int charges, int dustAvailable) {
		int room = MAX - clamp(charges);
		return Math.max(0, Math.min(dustAvailable, room / PER_DUST));
	}

	/** Whether a flash holding {@code charges} has room for one whole dust: if not, it counts as full. */
	public static boolean canTakeDust(int charges) {
		return dustToUse(charges, 1) > 0;
	}

	/** The charge after adding {@code dust} glowstone dust. */
	public static int afterDust(int charges, int dust) {
		return clamp(clamp(charges) + dust * PER_DUST);
	}
}
