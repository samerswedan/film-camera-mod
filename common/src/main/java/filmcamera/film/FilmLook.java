package filmcamera.film;

/**
 * Parameters for one film look. The values come from the owner-approved mockup
 * (docs/superpowers/specs/2026-11-27-film-looks-mockup.html, looks "warm" and "bw").
 *
 * @param monoWeights RGB weights for black-and-white conversion, or null for color film
 * @param levels      black point, white point and optional midtone gamma, applied after mono conversion,
 *                    or null. The B&W black point is 0.1, not the mockup's 0.3: in-game scenes sit mostly at
 *                    0.3-0.4 luminance (grass, wool, stone), which 0.3 crushed to black. The 0.75 gamma
 *                    brightens midtones after playtesting found prints too dark; blacks stay deep.
 */
public record FilmLook(
	double soften,
	double halation,
	double saturation,
	double contrast,
	double[] shadowTint,
	double[] highlightTint,
	double lift,
	double fade,
	double vignette,
	double grain,
	double[] monoWeights,
	double[] levels
) {
	public static final FilmLook COLOR_WARM = new FilmLook(
		0.35, 0.9, 0.92, 0.2,
		new double[] {0.03, 0.03, 0.0},
		new double[] {1.12, 1.03, 0.82},
		0.06, 0.97, 0.35, 0.03,
		null, null
	);

	public static final FilmLook BLACK_AND_WHITE = new FilmLook(
		0.3, 0.0, 1.0, 0.5,
		new double[] {0, 0, 0},
		new double[] {1, 1, 1},
		0.03, 0.98, 0.35, 0.04,
		new double[] {0.5, 0.44, 0.06},
		new double[] {0.1, 0.8, 0.75}
	);

	public static FilmLook forType(FilmType type) {
		return switch (type) {
			case COLOR -> COLOR_WARM;
			case BLACK_AND_WHITE -> BLACK_AND_WHITE;
		};
	}

	public boolean isMono() {
		return monoWeights != null;
	}
}
