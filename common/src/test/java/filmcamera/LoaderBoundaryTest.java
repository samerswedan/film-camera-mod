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
 * Shared code must not touch a mod loader: nothing in this project may import {@code net.fabricmc} or
 * {@code net.neoforged}. Loader code lives in the {@code fabric} and {@code neoforge} projects, and shared code talks
 * to it through {@code filmcamera.platform}. The compiler already refuses Fabric API and NeoForge here; this also
 * catches the loaders' own packages.
 */
class LoaderBoundaryTest {
	private static final List<String> SHARED_SOURCES = List.of("src/main/java", "src/client/java", "src/gametest/java");

	@Test
	void sharedSourcesImportNoLoader() {
		List<String> missing = SHARED_SOURCES.stream().filter(dir -> !Files.isDirectory(Path.of(dir))).toList();
		assertEquals(List.of(), missing, "shared source folders not found from " + Path.of("").toAbsolutePath());
		List<String> offenders = SHARED_SOURCES.stream()
			.map(Path::of)
			.flatMap(LoaderBoundaryTest::javaFiles)
			.filter(LoaderBoundaryTest::importsALoader)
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

	private static boolean importsALoader(Path file) {
		try {
			return Files.readAllLines(file).stream()
				.anyMatch(line -> line.startsWith("import net.fabricmc.") || line.startsWith("import net.neoforged."));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
