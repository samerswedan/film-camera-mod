package filmcamera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

/** Every translation has all of the English text, with the same values to fill in. */
class TranslationsTest {
	private static final Pattern VALUE = Pattern.compile("%(?:\\d+\\$)?(.?)");

	private static Map<String, String> read(Path file) throws IOException {
		return new TreeMap<>(new Gson().fromJson(Files.readString(file), new TypeToken<Map<String, String>>() { }));
	}

	/** The kinds of value a text takes: an {@code s} for each {@code %s} or {@code %1$s}, a {@code %} for each {@code %%}. */
	private static List<String> values(String text) {
		List<String> values = new ArrayList<>();
		for (Matcher m = VALUE.matcher(text); m.find(); ) {
			values.add(m.group(1));
		}
		Collections.sort(values);
		return values;
	}

	@Test
	void everyTranslationIsComplete() throws IOException, URISyntaxException {
		Path english = Path.of(TranslationsTest.class.getResource("/assets/filmcamera/lang/en_us.json").toURI());
		Map<String, String> source = read(english);
		List<Path> files;
		try (Stream<Path> list = Files.list(english.getParent())) {
			files = list.toList();
		}
		assertTrue(files.size() > 1, "the translations are there");
		for (Path file : files) {
			Map<String, String> translated = read(file);
			assertEquals(source.keySet(), translated.keySet(), file.getFileName() + " has the same texts");
			translated.forEach((key, text) -> {
				assertTrue(!text.isBlank(), file.getFileName() + " " + key);
				assertEquals(values(source.get(key)), values(text), file.getFileName() + " " + key);
			});
		}
	}
}
