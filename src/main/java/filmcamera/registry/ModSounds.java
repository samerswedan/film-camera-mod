package filmcamera.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import filmcamera.FilmCamera;

/**
 * Camera sounds. Which audio files play is set in {@code assets/filmcamera/sounds.json}; the README says
 * how to swap in your own recordings.
 */
public final class ModSounds {
	private ModSounds() {
	}

	public static final SoundEvent SHUTTER = register("camera.shutter");
	public static final SoundEvent ADVANCE = register("camera.advance");

	private static SoundEvent register(String name) {
		Identifier id = FilmCamera.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
