package filmcamera.art;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * The camera's art follows the vanilla look agreed in docs/superpowers/specs/2026-12-03-vanilla-camera-look-design.md:
 * an old wooden box camera in only the wood, brass and glass palettes, every pixel either fully opaque or fully clear.
 */
class CameraArtTest {
	static final List<Integer> WOOD = rgb(0xb08a52, 0xa07a46, 0x886539, 0x70522e, 0x553a1f, 0x3a2411);
	static final List<Integer> BRASS = rgb(0xfffde0, 0xfdf55f, 0xfad64a, 0xe9b115, 0xb26411, 0x752802);
	static final List<Integer> GLASS = rgb(0xffffff, 0xa8e6e6, 0x68bdbd, 0x339090, 0x1e6566);
	static final Set<Integer> PALETTE = new HashSet<>();

	static {
		PALETTE.addAll(WOOD);
		PALETTE.addAll(BRASS);
		PALETTE.addAll(GLASS);
	}

	private static List<Integer> rgb(int... colours) {
		return java.util.Arrays.stream(colours).map(c -> 0xFF000000 | c).boxed().toList();
	}

	static BufferedImage texture(String name) {
		String path = "/assets/filmcamera/textures/item/" + name + ".png";
		try (InputStream in = CameraArtTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is on the classpath");
			return ImageIO.read(in);
		} catch (IOException e) {
			throw new AssertionError("reading " + path, e);
		}
	}

	static void assertPaletteOnly(BufferedImage img, String what) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				int argb = img.getRGB(x, y);
				int alpha = argb >>> 24;
				if (alpha == 0) {
					continue;
				}
				if (alpha != 255) {
					fail(what + " pixel (" + x + "," + y + ") is half see-through: alpha " + alpha);
				}
				if (!PALETTE.contains(argb)) {
					fail(what + " pixel (" + x + "," + y + ") is " + String.format("%06x", argb & 0xFFFFFF)
						+ ", which is not in the camera's palettes");
				}
			}
		}
	}

	private static boolean uses(BufferedImage img, List<Integer> palette) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if (palette.contains(img.getRGB(x, y))) {
					return true;
				}
			}
		}
		return false;
	}

	private static JsonObject model() {
		String path = "/assets/filmcamera/models/item/camera_shape.json";
		try (InputStream in = CameraArtTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is on the classpath");
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("reading " + path, e);
		}
	}

	private static List<JsonObject> elements() {
		List<JsonObject> out = new ArrayList<>();
		for (JsonElement e : model().getAsJsonArray("elements")) {
			out.add(e.getAsJsonObject());
		}
		return out;
	}

	private static double[] vec(JsonObject element, String key) {
		JsonArray a = element.getAsJsonArray(key);
		return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
	}

	@Test
	void modelTextureIsInThePaletteOnly() {
		BufferedImage texture = texture("camera_model");
		assertEquals(16, texture.getWidth());
		assertEquals(16, texture.getHeight());
		assertPaletteOnly(texture, "camera_model.png");
	}

	@Test
	void modelUsesItsOwnTexture() {
		JsonObject textures = model().getAsJsonObject("textures");
		assertEquals("filmcamera:item/camera_model", textures.get("0").getAsString());
		assertEquals("filmcamera:item/camera_model", textures.get("particle").getAsString());
	}

	@Test
	void modelStaysSmall() {
		// About the size it was tuned at: camera_in_hand.json's placement assumes a hand-sized box, at most 8 px a side.
		for (int axis = 0; axis < 3; axis++) {
			final int a = axis;
			double lo = elements().stream().mapToDouble(e -> vec(e, "from")[a]).min().orElseThrow();
			double hi = elements().stream().mapToDouble(e -> vec(e, "to")[a]).max().orElseThrow();
			assertTrue(lo >= 0 && hi <= 16 && hi - lo <= 8, "the model is at most 8 px along " + "xyz".charAt(axis));
		}
	}

	private static JsonObject body() {
		return elements().stream().max(Comparator.comparingDouble(e -> {
			double[] f = vec(e, "from"), t = vec(e, "to");
			return (t[0] - f[0]) * (t[1] - f[1]) * (t[2] - f[2]);
		})).orElseThrow();
	}

	@Test
	void bodyStandsUprightLikeTheIcon() {
		// A box wider than it is tall looks squished in the hand.
		double[] f = vec(body(), "from"), t = vec(body(), "to");
		assertTrue(t[1] - f[1] > t[0] - f[0], "the box is taller than it is wide, like a Kodak Brownie");
	}

	@Test
	void bodyIsLongLikeABrownie() {
		// A Brownie is longest front to back: it is held like a little box you look down into.
		double[] f = vec(body(), "from"), t = vec(body(), "to");
		double width = t[0] - f[0], height = t[1] - f[1], depth = t[2] - f[2];
		assertTrue(depth > height && depth > width, "the box is longer front to back than it is tall or wide");
	}

	@Test
	void lensSitsInTheMiddleOfTheFront() {
		JsonObject lens = elements().stream().min(Comparator.comparingDouble(e -> vec(e, "from")[2])).orElseThrow();
		double[] lf = vec(lens, "from"), lt = vec(lens, "to");
		double[] bf = vec(body(), "from"), bt = vec(body(), "to");
		assertEquals((bf[0] + bt[0]) / 2, (lf[0] + lt[0]) / 2, 1e-9, "the lens is centred across the front");
		assertEquals((bf[1] + bt[1]) / 2, (lf[1] + lt[1]) / 2, 1e-9, "the lens is centred up and down the front");
		assertEquals(bf[2], lt[2], 1e-9, "the lens sits against the front (north) of the box");
	}

	private static JsonObject lens() {
		return elements().stream().min(Comparator.comparingDouble(e -> vec(e, "from")[2])).orElseThrow();
	}

	@Test
	void lensStandsOutFromTheFront() {
		double[] f = vec(lens(), "from"), t = vec(lens(), "to");
		assertTrue(t[2] - f[2] >= 2, "the lens barrel sticks out at least 2 px, so it doesn't look flat");
	}

	@Test
	void lensIsSmallerThanTheFront() {
		// The icon's lens covers about 60% of its front; any bigger looks oversized in the hand.
		double[] lf = vec(lens(), "from"), lt = vec(lens(), "to");
		double[] bf = vec(body(), "from"), bt = vec(body(), "to");
		assertTrue(lt[0] - lf[0] <= 0.6 * (bt[0] - bf[0]), "the lens is at most 60% of the front's width");
	}

	/** The colours a face shows, read from its UV rectangle in the model texture. */
	private static List<Integer> facePixels(JsonObject element, String face) {
		JsonObject faces = element.getAsJsonObject("faces");
		assertTrue(faces.has(face), element.get("name") + " has a " + face + " face");
		JsonArray uv = faces.getAsJsonObject(face).getAsJsonArray("uv");
		BufferedImage texture = texture("camera_model");
		int u0 = (int) Math.min(uv.get(0).getAsDouble(), uv.get(2).getAsDouble());
		int u1 = (int) Math.max(uv.get(0).getAsDouble(), uv.get(2).getAsDouble());
		int v0 = (int) Math.min(uv.get(1).getAsDouble(), uv.get(3).getAsDouble());
		int v1 = (int) Math.max(uv.get(1).getAsDouble(), uv.get(3).getAsDouble());
		List<Integer> out = new ArrayList<>();
		for (int v = v0; v < v1; v++) {
			for (int u = u0; u < u1; u++) {
				out.add(texture.getRGB(u, v));
			}
		}
		return out;
	}

	@Test
	void viewfinderShowsGlassFrontAndBack() {
		// The viewfinder sits at the back of the top, where your eye meets it while you hold the camera up: its
		// eyepiece shows from behind, its window from the front.
		double bodyTop = vec(body(), "to")[1];
		double[] bf = vec(body(), "from"), bt = vec(body(), "to");
		JsonObject viewfinder = elements().stream()
			.filter(e -> vec(e, "from")[1] >= bodyTop && vec(e, "to")[2] >= bt[2])
			.findFirst().orElseThrow(() -> new AssertionError("a viewfinder sits on top at the back, by your eye"));
		double length = vec(viewfinder, "to")[2] - vec(viewfinder, "from")[2];
		assertTrue(length <= (bt[2] - bf[2]) / 2, "the viewfinder covers at most the back half of the top, not the whole body");
		assertTrue(facePixels(viewfinder, "north").stream().anyMatch(GLASS::contains), "glass at the front");
		assertTrue(facePixels(viewfinder, "south").stream().anyMatch(GLASS::contains), "glass at the back");
	}

	@Test
	void everyFaceHasItsOwnPixels() {
		List<double[]> rects = new ArrayList<>();
		List<String> names = new ArrayList<>();
		for (JsonObject e : elements()) {
			double[] from = vec(e, "from");
			double[] to = vec(e, "to");
			double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
			for (Map.Entry<String, JsonElement> face : e.getAsJsonObject("faces").entrySet()) {
				JsonArray uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
				double u0 = uv.get(0).getAsDouble(), v0 = uv.get(1).getAsDouble();
				double u1 = uv.get(2).getAsDouble(), v1 = uv.get(3).getAsDouble();
				String name = e.get("from") + " " + face.getKey();
				for (double c : new double[] {u0, v0, u1, v1}) {
					assertTrue(c >= 0 && c <= 16, name + " uv is inside the texture");
				}
				double w, h;
				switch (face.getKey()) {
					case "north", "south" -> { w = dx; h = dy; }
					case "east", "west" -> { w = dz; h = dy; }
					default -> { w = dx; h = dz; }
				}
				assertEquals(w, Math.abs(u1 - u0), 1e-9, name + " uv width matches the face, so nothing stretches");
				assertEquals(h, Math.abs(v1 - v0), 1e-9, name + " uv height matches the face, so nothing stretches");
				double[] r = {Math.min(u0, u1), Math.min(v0, v1), Math.max(u0, u1), Math.max(v0, v1)};
				for (int k = 0; k < rects.size(); k++) {
					double[] o = rects.get(k);
					boolean overlap = r[0] < o[2] && o[0] < r[2] && r[1] < o[3] && o[1] < r[3];
					assertFalse(overlap, name + " shares pixels with " + names.get(k));
				}
				rects.add(r);
				names.add(name);
			}
		}
	}

	@Test
	void modelHasTheBodyLensViewfinderAndKnob() {
		List<JsonObject> elements = elements();
		assertTrue(elements.size() >= 4, "body, lens, viewfinder and knob: at least 4 elements");
		double[] bf = vec(body(), "from");
		assertTrue(elements.stream().anyMatch(e -> vec(e, "to")[0] <= bf[0]),
			"a winding knob sticks out of the side (west), as on a Brownie");
	}

	@Test
	void iconLeavesRoomAroundTheCamera() {
		// Full-width, full-height art looked too big next to vanilla items; the camera keeps a margin.
		BufferedImage icon = texture("camera");
		int minX = 16, maxX = -1, minY = 16, maxY = -1;
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				if ((icon.getRGB(x, y) >>> 24) != 0) {
					minX = Math.min(minX, x); maxX = Math.max(maxX, x);
					minY = Math.min(minY, y); maxY = Math.max(maxY, y);
				}
			}
		}
		assertTrue(maxX - minX + 1 <= 13, "the icon is at most 13 px wide, was " + (maxX - minX + 1));
		assertTrue(maxY - minY + 1 <= 15, "the icon is at most 15 px tall, was " + (maxY - minY + 1));
	}

	@Test
	void iconIsSixteenSquareInThePaletteOnly() {
		BufferedImage icon = texture("camera");
		assertEquals(16, icon.getWidth());
		assertEquals(16, icon.getHeight());
		assertPaletteOnly(icon, "camera.png");
	}

	@Test
	void iconShowsAllThreeMaterials() {
		BufferedImage icon = texture("camera");
		assertTrue(uses(icon, WOOD), "the icon has wood");
		assertTrue(uses(icon, BRASS), "the icon has brass");
		assertTrue(uses(icon, GLASS), "the icon has glass");
	}
}
