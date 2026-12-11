package filmcamera.test.client;

import java.util.Arrays;

/**
 * Which client tests this run is for. Each test starts with {@code if (!ClientTests.selected(this)) return;}; a run
 * started with {@code -PclientTests=WatchedPrints,PhotoView} keeps only the tests whose class names start with one of
 * those, so a change can be checked without the whole suite. Without the property every test runs.
 */
final class ClientTests {
	private ClientTests() {
	}

	static boolean selected(Object test) {
		String only = System.getProperty("filmcamera.clientTests");
		if (only == null || only.isBlank()) {
			return true;
		}
		String name = test.getClass().getSimpleName();
		return Arrays.stream(only.split(",")).map(String::trim).anyMatch(prefix -> !prefix.isEmpty() && name.startsWith(prefix));
	}
}
