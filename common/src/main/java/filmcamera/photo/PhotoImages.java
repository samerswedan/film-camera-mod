package filmcamera.photo;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** PNG encode/decode for 256x256 photos. Pure Java: no Minecraft imports. */
public final class PhotoImages {
	public static final int SIZE = 256;

	private PhotoImages() {
	}

	private static final byte[] PNG_START = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

	/**
	 * Whether the bytes start as a 256x256 PNG does. A quick look at the header, for turning away anything else at once:
	 * whether the rest can be read shows only when it is decoded.
	 */
	public static boolean looksLikePhoto(byte[] png) {
		if (png.length < PNG_START.length + 8 || !Arrays.equals(png, 0, PNG_START.length, PNG_START, 0, PNG_START.length)) {
			return false;
		}
		ByteBuffer size = ByteBuffer.wrap(png, PNG_START.length, 8);
		return size.getInt() == SIZE && size.getInt() == SIZE;
	}

	/**
	 * Decodes a PNG into opaque ARGB pixels. Throws IllegalArgumentException unless it is a valid 256x256 image.
	 * The size is read from the header before any pixels are decoded, so a tiny file that claims to be
	 * enormous is refused without allocating for it.
	 */
	public static int[] decodePng(byte[] png) {
		int[] px = read(png);
		for (int i = 0; i < px.length; i++) {
			px[i] |= 0xFF000000;
		}
		return px;
	}

	/**
	 * The photo as a PNG {@code times} as wide and high, every pixel a square of them, so it looks outside the game as it
	 * does in it instead of tiny or smeared. See-through pixels stay see-through. Refuses what {@link #decodePng} does.
	 */
	public static byte[] enlarge(byte[] png, int times) {
		int[] px = read(png);
		int size = SIZE * times;
		int[] large = new int[size * size];
		for (int y = 0, i = 0; y < size; y++) {
			for (int x = 0; x < size; x++, i++) {
				large[i] = px[y / times * SIZE + x / times];
			}
		}
		return encode(large, size);
	}

	/** The PNG's ARGB pixels as they are, see-through ones too. */
	private static int[] read(byte[] png) {
		BufferedImage img;
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
			Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
			if (in == null || !readers.hasNext()) {
				throw new IllegalArgumentException("Not a readable image");
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(in, true, true);
				int width = reader.getWidth(0);
				int height = reader.getHeight(0);
				if (width != SIZE || height != SIZE) {
					throw new IllegalArgumentException("Expected " + SIZE + "x" + SIZE + ", got " + width + "x" + height);
				}
				img = reader.read(0);
			} finally {
				reader.dispose();
			}
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (IOException | RuntimeException e) {
			throw new IllegalArgumentException("Not a readable image", e);
		}
		if (img == null || img.getWidth() != SIZE || img.getHeight() != SIZE) {
			throw new IllegalArgumentException("Not a readable image");
		}
		return img.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
	}

	/**
	 * Encodes the pixels as a PNG. An opaque picture is written without alpha, as every photo always was; one with
	 * see-through pixels (a watched picture's tear) keeps them.
	 */
	public static byte[] encodePng(int[] argb) {
		if (argb.length != SIZE * SIZE) {
			throw new IllegalArgumentException("Expected " + (SIZE * SIZE) + " pixels, got " + argb.length);
		}
		return encode(argb, SIZE);
	}

	private static byte[] encode(int[] argb, int size) {
		boolean opaque = true;
		for (int p : argb) {
			if ((p >>> 24) != 255) {
				opaque = false;
				break;
			}
		}
		BufferedImage img = new BufferedImage(size, size, opaque ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
		img.setRGB(0, 0, size, size, argb, 0, size);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			ImageIO.write(img, "png", out);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return out.toByteArray();
	}
}
