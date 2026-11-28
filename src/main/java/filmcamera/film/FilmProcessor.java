package filmcamera.film;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.SplittableRandom;

import javax.imageio.ImageIO;

/**
 * Turns a clean capture into a film photo. A straight port of develop() in the approved mockup
 * (docs/superpowers/specs/2026-11-27-film-looks-mockup.html), without the date stamp and light leak.
 * Pure Java: no Minecraft imports. Deterministic for equal input, look and seed.
 */
public final class FilmProcessor {
	private FilmProcessor() {
	}

	public static int[] develop(int[] argb, int size, FilmLook look, long seed) {
		if (size <= 0 || argb.length != size * size) {
			throw new IllegalArgumentException("Expected " + size + "x" + size + " pixels, got " + argb.length);
		}
		final int n = size * size;
		float[] r = new float[n], g = new float[n], b = new float[n];
		for (int i = 0; i < n; i++) {
			int p = argb[i];
			r[i] = ((p >> 16) & 255) / 255f;
			g[i] = ((p >> 8) & 255) / 255f;
			b[i] = (p & 255) / 255f;
		}

		if (look.soften() > 0) {
			float k = (float) look.soften();
			float[] br = boxBlur(r, size, 1), bg = boxBlur(g, size, 1), bb = boxBlur(b, size, 1);
			for (int i = 0; i < n; i++) {
				r[i] += (br[i] - r[i]) * k;
				g[i] += (bg[i] - g[i]) * k;
				b[i] += (bb[i] - b[i]) * k;
			}
		}

		if (look.halation() > 0) {
			float[] mask = new float[n];
			for (int i = 0; i < n; i++) {
				float l = 0.3f * r[i] + 0.6f * g[i] + 0.1f * b[i];
				mask[i] = Math.max(0f, l - 0.86f) * 7f;
			}
			float[] glow = boxBlur(boxBlur(mask, size, 5), size, 5);
			float h = (float) look.halation();
			for (int i = 0; i < n; i++) {
				r[i] += glow[i] * h;
				g[i] += glow[i] * h * 0.35f;
				b[i] += glow[i] * h * 0.1f;
			}
		}

		SplittableRandom rng = new SplittableRandom(seed);
		double[] mono = look.monoWeights();
		double[] levels = look.levels();
		double[] st = look.shadowTint();
		double[] ht = look.highlightTint();
		double half = size / 2.0;
		double chroma = look.isMono() ? 0 : look.grain() * 0.35;
		int[] out = new int[n];

		for (int i = 0; i < n; i++) {
			double r0 = r[i], g0 = g[i], b0 = b[i];
			if (mono != null) {
				double l = mono[0] * r0 + mono[1] * g0 + mono[2] * b0;
				if (levels != null) {
					l = clamp01((l - levels[0]) / (levels[1] - levels[0]));
					if (levels.length > 2) {
						l = Math.pow(l, levels[2]);
					}
				}
				r0 = g0 = b0 = l;
			}
			double l = 0.299 * r0 + 0.587 * g0 + 0.114 * b0;
			r0 = l + (r0 - l) * look.saturation();
			g0 = l + (g0 - l) * look.saturation();
			b0 = l + (b0 - l) * look.saturation();
			r0 = curve(r0, look.contrast());
			g0 = curve(g0, look.contrast());
			b0 = curve(b0, look.contrast());

			l = 0.299 * r0 + 0.587 * g0 + 0.114 * b0;
			double ws = (1 - l) * (1 - l), wh = l * l;
			r0 = (r0 + st[0] * ws) * (1 + (ht[0] - 1) * wh);
			g0 = (g0 + st[1] * ws) * (1 + (ht[1] - 1) * wh);
			b0 = (b0 + st[2] * ws) * (1 + (ht[2] - 1) * wh);

			double span = look.fade() - look.lift();
			r0 = look.lift() + r0 * span;
			g0 = look.lift() + g0 * span;
			b0 = look.lift() + b0 * span;

			int x = i % size, y = i / size;
			double dx = (x - half) / half, dy = (y - half) / half;
			double dd = dx * dx + dy * dy;
			double vig = 1 - look.vignette() * Math.pow(dd / 2, 1.2) * 1.6;
			r0 *= vig;
			g0 *= vig;
			b0 *= vig;

			l = clamp01(0.299 * r0 + 0.587 * g0 + 0.114 * b0);
			double amp = look.grain() * (0.55 + 1.8 * l * (1 - l));
			double noise = gauss(rng) * amp;
			r0 += noise;
			g0 += noise;
			b0 += noise;
			if (chroma > 0) {
				r0 += gauss(rng) * chroma;
				g0 += gauss(rng) * chroma;
				b0 += gauss(rng) * chroma;
			}

			out[i] = 0xFF000000 | (to255(r0) << 16) | (to255(g0) << 8) | to255(b0);
		}
		return out;
	}

	private static double curve(double v, double contrast) {
		v = clamp01(v);
		double smooth = v * v * (3 - 2 * v);
		return v + (smooth - v) * contrast;
	}

	private static double gauss(SplittableRandom rng) {
		return Math.sqrt(-2 * Math.log(rng.nextDouble() + 1e-9)) * Math.cos(2 * Math.PI * rng.nextDouble());
	}

	private static double clamp01(double v) {
		return v < 0 ? 0 : (v > 1 ? 1 : v);
	}

	private static int to255(double v) {
		return (int) Math.round(clamp01(v) * 255);
	}

	/** Separable box blur with edge-clamped averaging, like the mockup's boxBlur. */
	private static float[] boxBlur(float[] src, int size, int radius) {
		float[] tmp = new float[src.length];
		float[] out = new float[src.length];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float sum = 0;
				int count = 0;
				for (int k = -radius; k <= radius; k++) {
					int xx = x + k;
					if (xx >= 0 && xx < size) {
						sum += src[y * size + xx];
						count++;
					}
				}
				tmp[y * size + x] = sum / count;
			}
		}
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float sum = 0;
				int count = 0;
				for (int k = -radius; k <= radius; k++) {
					int yy = y + k;
					if (yy >= 0 && yy < size) {
						sum += tmp[yy * size + x];
						count++;
					}
				}
				out[y * size + x] = sum / count;
			}
		}
		return out;
	}

	/**
	 * Dev tool: {@code FilmProcessor <image.png>} writes {@code <image>-color.png} and {@code <image>-bw.png}.
	 * Non-square or larger images are center-cropped and scaled to 256x256 first.
	 */
	public static void main(String[] args) throws IOException {
		if (args.length != 1) {
			System.err.println("usage: FilmProcessor <image.png>");
			return;
		}
		File file = new File(args[0]);
		BufferedImage src = ImageIO.read(file);
		int side = Math.min(src.getWidth(), src.getHeight());
		BufferedImage square = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = square.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		int sx = (src.getWidth() - side) / 2, sy = (src.getHeight() - side) / 2;
		g.drawImage(src, 0, 0, 256, 256, sx, sy, sx + side, sy + side, null);
		g.dispose();
		int[] px = square.getRGB(0, 0, 256, 256, null, 0, 256);
		String base = file.getPath().replaceFirst("\\.png$", "");
		write(develop(px, 256, FilmLook.COLOR_WARM, 7), new File(base + "-color.png"));
		write(develop(px, 256, FilmLook.BLACK_AND_WHITE, 7), new File(base + "-bw.png"));
	}

	private static void write(int[] px, File file) throws IOException {
		BufferedImage img = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
		img.setRGB(0, 0, 256, 256, px, 0, 256);
		ImageIO.write(img, "png", file);
	}
}
