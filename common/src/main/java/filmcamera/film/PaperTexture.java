package filmcamera.film;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

/**
 * The player's print paper ({@code textures/misc/photo_print.png}), read on the server too: a Strange Photograph is
 * this same sheet, aged ({@link Ageing}), so it can never look newer than a print of your own.
 */
public final class PaperTexture {
	private static final String PATH = "/assets/filmcamera/textures/misc/photo_print.png";
	private static int[] texels;

	private PaperTexture() {
	}

	/** The paper as {@link Ageing#TEXELS} x {@link Ageing#TEXELS} ARGB texels; clear where it is nicked. */
	public static synchronized int[] texels() {
		if (texels == null) {
			texels = load();
		}
		return texels.clone();
	}

	/** Whether the paper is nicked away at texel ({@code tx}, {@code ty}). */
	static synchronized boolean nicked(int tx, int ty) {
		if (texels == null) {
			texels = load();
		}
		return (texels[ty * Ageing.TEXELS + tx] >>> 24) == 0;
	}

	private static int[] load() {
		try (InputStream in = PaperTexture.class.getResourceAsStream(PATH)) {
			if (in == null) {
				throw new IllegalStateException("Missing print paper " + PATH);
			}
			BufferedImage image = ImageIO.read(in);
			int n = Ageing.TEXELS;
			if (image == null || image.getWidth() != n || image.getHeight() != n) {
				throw new IllegalStateException("Print paper " + PATH + " is not a " + n + "x" + n + " PNG");
			}
			return image.getRGB(0, 0, n, n, null, 0, n);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
