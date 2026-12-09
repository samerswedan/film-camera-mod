package filmcamera.photo;

import org.jspecify.annotations.Nullable;

/**
 * Where a print stands in developing in, from the two marks it can carry: undeveloped (fresh from the darkroom, never
 * held) and developing (the game tick it was first held). A print with neither has developed. The fade runs over
 * {@link #DEVELOP_TICKS} of game time, so every game watching the print sees the same moment of it.
 * Pure Java: no Minecraft imports.
 */
public final class PrintDevelopment {
	/** 4 s: how long a print takes to come up out of blank paper. */
	public static final int DEVELOP_TICKS = 80;

	/** What a tick does to a print's marks. */
	public enum Step {
		NONE,
		/** Held for the first time: it starts developing now. */
		START,
		/** Its fade is over: it becomes an ordinary print. */
		FINISH
	}

	private PrintDevelopment() {
	}

	/** What happens to a print this tick, given its marks, whether a player holds it, and the game time. */
	public static Step step(boolean undeveloped, @Nullable Long developingSince, boolean held, long gameTime) {
		if (undeveloped) {
			return held ? Step.START : Step.NONE;
		}
		// A start ahead of the world's clock (carried in from another world) counts as over, not as days of blank.
		if (developingSince != null && (gameTime - developingSince >= DEVELOP_TICKS || gameTime < developingSince)) {
			return Step.FINISH;
		}
		return Step.NONE;
	}

	/** How far the print has come up: 0 is blank paper, 1 the whole photo. */
	public static double progress(boolean undeveloped, @Nullable Long developingSince, double gameTime) {
		if (undeveloped) {
			return 0.0;
		}
		if (developingSince == null || gameTime < developingSince) {
			return 1.0;
		}
		return Math.clamp((gameTime - developingSince) / DEVELOP_TICKS, 0.0, 1.0);
	}
}
