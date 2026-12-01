package filmcamera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Shared code must not touch a mod loader: only files under a {@code fabric} or {@code neoforge} package directory may
 * import {@code net.fabricmc} or {@code net.neoforged}. Everything else talks to the loader through
 * {@code filmcamera.platform}. The client gametests ({@code filmcamera.test.client}) use Fabric's client gametest API,
 * which NeoForge has no counterpart for, so they are Fabric-only too.
 */
class LoaderBoundaryTest {
	private static final List<String> SHARED_SOURCES = List.of("src/main/java", "src/client/java", "src/gametest/java");

	@Test
	void importsOnlyInLoaderPackages() {
		List<String> offenders = SHARED_SOURCES.stream()
			.map(Path::of)
			.filter(Files::isDirectory)
			.flatMap(LoaderBoundaryTest::javaFiles)
			.filter(file -> !inLoaderPackage(file) && importsALoader(file))
			.map(Path::toString)
			.sorted()
			.toList();
		assertEquals(List.of(), offenders, "shared files that import a mod loader");
	}

	private static Stream<Path> javaFiles(Path root) {
		try {
			return Files.walk(root).filter(p -> p.toString().endsWith(".java")).toList().stream();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static boolean inLoaderPackage(Path file) {
		String path = file.toString().replace('\\', '/');
		return path.contains("/fabric/") || path.contains("/neoforge/") || path.contains("/filmcamera/test/client/");
	}

	private static boolean importsALoader(Path file) {
		try {
			return Files.readAllLines(file).stream()
				.anyMatch(line -> line.startsWith("import net.fabricmc.") || line.startsWith("import net.neoforged."));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
