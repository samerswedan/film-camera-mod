package filmcamera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SmokeTest {
	@Test
	void modIdIsFilmcamera() {
		assertEquals("filmcamera", FilmCamera.MOD_ID);
	}
}
