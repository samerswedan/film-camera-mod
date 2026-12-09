package filmcamera.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * The first-person raise, checked against the real model and hand pose: the camera is held turned so its length
 * shows, and raising it turns it to face straight ahead with its viewfinder's eyepiece on your line of sight.
 * The hand pose is applied the way the game does (ItemTransform.apply and the arm's rest position).
 */
class RaisePoseTest {
	private static final double[] REST = {0.56, -0.52, -0.72};

	@Test
	void heldLevelAndTurnedSoItsLengthShows() {
		// Straight on, the camera's 6 px of length point away from you and it looks flat; tipped, it looks odd in the hand.
		for (boolean right : new boolean[] {true, false}) {
			double[] rotation = applied(right)[1];
			assertTrue(Math.abs(rotation[1]) >= 15, "turned at least 15 degrees, was " + rotation[1]);
			assertEquals(0, rotation[0], 1e-9, "held level");
			assertEquals(0, rotation[2], 1e-9, "not rolled");
		}
	}

	/** The camera with a flash is held exactly as the camera without one, so the raise fits both. */
	@Test
	void flashModelIsHeldTheSame() throws IOException {
		try (InputStream plain = RaisePoseTest.class.getResourceAsStream("/assets/filmcamera/models/item/camera_in_hand.json");
			InputStream flash = RaisePoseTest.class.getResourceAsStream("/assets/filmcamera/models/item/camera_in_hand_flash.json")) {
			assertNotNull(flash, "camera_in_hand_flash.json exists");
			JsonObject a = JsonParser.parseReader(new InputStreamReader(plain, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonObject b = JsonParser.parseReader(new InputStreamReader(flash, StandardCharsets.UTF_8)).getAsJsonObject();
			assertEquals(a.get("display"), b.get("display"), "same display transforms");
		}
	}

	@Test
	void leavesTheHeldCameraAloneUntilRaised() {
		for (boolean right : new boolean[] {true, false}) {
			RaisePose.Pose pose = RaisePose.at(0.0, right);
			assertArrayEquals(new double[] {0, 0, 0}, pose.move(), 1e-9);
			assertEquals(0, pose.yaw(), 1e-9);
			assertEquals(0, pose.pitch(), 1e-9);
		}
	}

	@Test
	void raisedItFacesStraightAhead() {
		for (boolean right : new boolean[] {true, false}) {
			double[] lens = {0, 0, -1};
			double[] seen = raised(right, lens, true);
			assertArrayEquals(lens, seen, 1e-6, (right ? "right" : "left") + " hand: the lens points straight ahead");
		}
	}

	@Test
	void raisedTheEyepieceIsOnYourLineOfSight() {
		JsonObject viewfinder = null;
		for (JsonElement e : shape().getAsJsonArray("elements")) {
			if (e.getAsJsonObject().get("name").getAsString().equals("viewfinder")) {
				viewfinder = e.getAsJsonObject();
			}
		}
		assertNotNull(viewfinder, "the model has a viewfinder");
		double[] from = vec(viewfinder, "from"), to = vec(viewfinder, "to");
		double[] eyepiece = {(from[0] + to[0]) / 2, (from[1] + to[1]) / 2, to[2]};
		for (boolean right : new boolean[] {true, false}) {
			double[] seen = raised(right, eyepiece, false);
			String hand = right ? "right" : "left";
			assertEquals(0, seen[0], 0.005, hand + " hand: eyepiece centred across");
			assertEquals(0, seen[1], 0.005, hand + " hand: eyepiece centred up and down");
			assertTrue(seen[2] < -0.05, hand + " hand: eyepiece in front of the eye, was " + seen[2]);
		}
	}

	/** Where a model point (or, if direction, a model direction) ends up in view space with the camera fully raised. */
	private static double[] raised(boolean right, double[] p, boolean direction) {
		double[][] hold = applied(right);
		double[] t = hold[0], r = hold[1];
		double[] q;
		if (direction) {
			q = rotXYZ(p, r);
		} else {
			double[] local = rotXYZ(new double[] {p[0] - 8, p[1] - 8, p[2] - 8}, r);
			q = new double[] {(right ? 1 : -1) * REST[0] + (t[0] + local[0]) / 16, REST[1] + (t[1] + local[1]) / 16, REST[2] + (t[2] + local[2]) / 16};
		}
		RaisePose.Pose pose = RaisePose.at(1.0, right);
		double[] pivot = direction ? new double[3] : pose.pivot();
		double[] d = {q[0] - pivot[0], q[1] - pivot[1], q[2] - pivot[2]};
		d = rotY(rotX(d, pose.pitch()), pose.yaw());
		if (direction) {
			return d;
		}
		return new double[] {pose.move()[0] + pivot[0] + d[0], pose.move()[1] + pivot[1] + d[1], pose.move()[2] + pivot[2] + d[2]};
	}

	/** {translation, rotation} as the game applies camera_in_hand.json's first-person display for that hand. */
	private static double[][] applied(boolean right) {
		JsonObject display = hand().getAsJsonObject("display").getAsJsonObject(right ? "firstperson_righthand" : "firstperson_lefthand");
		double[] t = vec(display, "translation"), r = vec(display, "rotation");
		if (!right) {
			t[0] = -t[0];
			r[1] = -r[1];
			r[2] = -r[2];
		}
		return new double[][] {t, r};
	}

	private static double[] rotXYZ(double[] v, double[] degrees) {
		double[] z = {v[0] * cos(degrees[2]) - v[1] * sin(degrees[2]), v[0] * sin(degrees[2]) + v[1] * cos(degrees[2]), v[2]};
		return rotX(rotY(z, degrees[1]), degrees[0]);
	}

	private static double[] rotX(double[] v, double degrees) {
		return new double[] {v[0], v[1] * cos(degrees) - v[2] * sin(degrees), v[1] * sin(degrees) + v[2] * cos(degrees)};
	}

	private static double[] rotY(double[] v, double degrees) {
		return new double[] {v[0] * cos(degrees) + v[2] * sin(degrees), v[1], -v[0] * sin(degrees) + v[2] * cos(degrees)};
	}

	private static double cos(double degrees) {
		return Math.cos(Math.toRadians(degrees));
	}

	private static double sin(double degrees) {
		return Math.sin(Math.toRadians(degrees));
	}

	private static double[] vec(JsonObject o, String key) {
		JsonArray a = o.getAsJsonArray(key);
		return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
	}

	private static JsonObject shape() {
		return json("/assets/filmcamera/models/item/camera_shape.json");
	}

	private static JsonObject hand() {
		return json("/assets/filmcamera/models/item/camera_in_hand.json");
	}

	private static JsonObject json(String path) {
		try (InputStream in = RaisePoseTest.class.getResourceAsStream(path)) {
			assertNotNull(in, path + " is on the classpath");
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new AssertionError("reading " + path, e);
		}
	}
}
