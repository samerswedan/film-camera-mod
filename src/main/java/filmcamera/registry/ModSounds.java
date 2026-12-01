package filmcamera.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;

import filmcamera.FilmCamera;
import filmcamera.platform.Registrar;

/**
 * Camera sounds. Which audio files play is set in {@code assets/filmcamera/sounds.json}; the README says
 * how to swap in your own recordings.
 */
public final class ModSounds {
	private ModSounds() {
	}

	public static SoundEvent SHUTTER;
	public static SoundEvent ADVANCE;

	public static void register(Registrar registrar) {
		SHUTTER = sound(registrar, "camera.shutter");
		ADVANCE = sound(registrar, "camera.advance");
	}

	private static SoundEvent sound(Registrar registrar, String name) {
		Identifier id = FilmCamera.id(name);
		return registrar.register(BuiltInRegistries.SOUND_EVENT, ResourceKey.create(Registries.SOUND_EVENT, id),
			SoundEvent.createVariableRangeEvent(id));
	}
}
