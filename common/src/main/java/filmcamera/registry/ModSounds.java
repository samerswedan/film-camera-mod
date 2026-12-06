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
	/** A Kodak Brownie's shutter, for the comparison camera (ModItems.BROWNIE_CAMERA). */
	public static SoundEvent SHUTTER_BROWNIE;
	public static SoundEvent ADVANCE;
	/** A Kodak Brownie's winding knob, for the comparison camera. */
	public static SoundEvent ADVANCE_BROWNIE;
	/** A tripod's self-timer counting down, once a second and faster at the end. */
	public static SoundEvent TIMER;
	/** A flash going off, heard at the camera. */
	public static SoundEvent FLASH;

	public static void register(Registrar registrar) {
		SHUTTER = sound(registrar, "camera.shutter");
		SHUTTER_BROWNIE = sound(registrar, "camera.shutter_brownie");
		ADVANCE = sound(registrar, "camera.advance");
		ADVANCE_BROWNIE = sound(registrar, "camera.advance_brownie");
		TIMER = sound(registrar, "camera.timer");
		FLASH = sound(registrar, "camera.flash");
	}

	private static SoundEvent sound(Registrar registrar, String name) {
		Identifier id = FilmCamera.id(name);
		return registrar.register(BuiltInRegistries.SOUND_EVENT, ResourceKey.create(Registries.SOUND_EVENT, id),
			SoundEvent.createVariableRangeEvent(id));
	}
}
