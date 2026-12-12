package filmcamera.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import org.junit.jupiter.api.Test;

class PhotoImagesTest {
	/** A tiny, valid PNG whose header claims a huge image. Decoding it naively allocates gigabytes. */
	static byte[] hugeHeaderPng(int width, int height) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes);
		out.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
		ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
		DataOutputStream h = new DataOutputStream(ihdr);
		h.writeInt(width);
		h.writeInt(height);
		h.write(new byte[] {8, 6, 0, 0, 0}); // 8-bit RGBA, no interlace
		chunk(out, "IHDR", ihdr.toByteArray());
		Deflater deflater = new Deflater();
		deflater.setInput(new byte[] {0});
		deflater.finish();
		byte[] idat = new byte[64];
		int len = deflater.deflate(idat);
		chunk(out, "IDAT", java.util.Arrays.copyOf(idat, len));
		chunk(out, "IEND", new byte[0]);
		return bytes.toByteArray();
	}

	private static void chunk(DataOutputStream out, String type, byte[] data) throws IOException {
		byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
		out.writeInt(data.length);
		out.write(typeBytes);
		out.write(data);
		CRC32 crc = new CRC32();
		crc.update(typeBytes);
		crc.update(data);
		out.writeInt((int) crc.getValue());
	}

	@Test
	void hugeDeclaredSizeIsRejectedBeforeDecoding() throws IOException {
		byte[] bomb = hugeHeaderPng(20000, 20000);
		assertTrue(bomb.length < 100, "the bomb is tiny: " + bomb.length);
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> PhotoImages.decodePng(bomb));
		assertTrue(e.getMessage().contains("20000x20000"), "rejected on the header's size, not after a failed decode: " + e.getMessage());
	}

	@Test
	void validPhotoStillDecodes() {
		int[] px = new int[PhotoImages.SIZE * PhotoImages.SIZE];
		java.util.Arrays.fill(px, 0xFF336699);
		int[] back = PhotoImages.decodePng(PhotoImages.encodePng(px));
		assertTrue(java.util.Arrays.equals(px, back));
	}

	@Test
	void enlargedPhotoIsTheSameOneInBiggerSquares() throws IOException {
		int[] px = new int[PhotoImages.SIZE * PhotoImages.SIZE];
		for (int i = 0; i < px.length; i++) {
			px[i] = 0xFF000000 | i * 37;
		}
		px[0] = 0;   // a torn corner
		java.awt.image.BufferedImage large = javax.imageio.ImageIO.read(
			new java.io.ByteArrayInputStream(PhotoImages.enlarge(PhotoImages.encodePng(px), 4)));
		assertEquals(1024, large.getWidth());
		assertEquals(1024, large.getHeight());
		for (int y = 0; y < 1024; y++) {
			for (int x = 0; x < 1024; x++) {
				assertEquals(px[y / 4 * 256 + x / 4], large.getRGB(x, y), x + "," + y);
			}
		}
	}

	@Test
	void onlyPhotosAreEnlarged() throws IOException {
		byte[] bomb = hugeHeaderPng(20000, 20000);
		assertThrows(IllegalArgumentException.class, () -> PhotoImages.enlarge(bomb, 4));
	}
}
