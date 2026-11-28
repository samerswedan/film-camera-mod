package filmcamera.photo;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

/** PNG encode/decode for 256x256 photos. Pure Java: no Minecraft imports. */
public final class PhotoImages {
	public static final int SIZE = 256;

	private PhotoImages() {
	}

	/** Decodes a PNG into opaque ARGB pixels. Throws IllegalArgumentException unless it is a valid 256x256 image. */
	public static int[] decodePng(byte[] png) {
		BufferedImage img;
		try {
			img = ImageIO.read(new ByteArrayInputStream(png));
		} catch (IOException | RuntimeException e) {
			throw new IllegalArgumentException("Not a readable image", e);
		}
		if (img == null) {
			throw new IllegalArgumentException("Not a readable image");
		}
		if (img.getWidth() != SIZE || img.getHeight() != SIZE) {
			throw new IllegalArgumentException("Expected " + SIZE + "x" + SIZE + ", got " + img.getWidth() + "x" + img.getHeight());
		}
		int[] px = img.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
		for (int i = 0; i < px.length; i++) {
			px[i] |= 0xFF000000;
		}
		return px;
	}

	public static byte[] encodePng(int[] argb) {
		if (argb.length != SIZE * SIZE) {
			throw new IllegalArgumentException("Expected " + (SIZE * SIZE) + " pixels, got " + argb.length);
		}
		BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
		img.setRGB(0, 0, SIZE, SIZE, argb, 0, SIZE);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try {
			ImageIO.write(img, "png", out);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return out.toByteArray();
	}
}
