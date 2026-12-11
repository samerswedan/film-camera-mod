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

	/** A Kodak Brownie's shutter, recorded by the owner. */
	public static SoundEvent SHUTTER;
	/** The same Brownie's winding knob. */
	public static SoundEvent ADVANCE;
	/** A tripod's self-timer counting down, once a second and faster at the end. */
	public static SoundEvent TIMER;
	/** A flash going off, heard at the camera. */
	public static SoundEvent FLASH;
	/** A dry fire: the shutter lever pressed with no film in, or a full roll. Heard only by the player. */
	public static SoundEvent NO_FILM;

	// Loading and unloading. Bundle sounds stand in (see sounds.json) until the owner records the Brownie's own.
	/** A roll going into the camera. */
	public static SoundEvent LOAD_FILM;
	/** A roll coming out of the camera. */
	public static SoundEvent UNLOAD_FILM;
	/** A flash fitted to the camera. */
	public static SoundEvent ATTACH_FLASH;
	/** A flash taken off the camera. */
	public static SoundEvent REMOVE_FLASH;
	/** Glowstone dust going into a flash. */
	public static SoundEvent CHARGE_FLASH;
	/** The camera won't take what was clicked onto it. */
	public static SoundEvent REFUSE;

	public static void register(Registrar registrar) {
		SHUTTER = sound(registrar, "camera.shutter");
		ADVANCE = sound(registrar, "camera.advance");
		TIMER = sound(registrar, "camera.timer");
		FLASH = sound(registrar, "camera.flash");
		NO_FILM = sound(registrar, "camera.no_film");
		LOAD_FILM = sound(registrar, "camera.load_film");
		UNLOAD_FILM = sound(registrar, "camera.unload_film");
		ATTACH_FLASH = sound(registrar, "camera.attach_flash");
		REMOVE_FLASH = sound(registrar, "camera.remove_flash");
		CHARGE_FLASH = sound(registrar, "camera.charge_flash");
		REFUSE = sound(registrar, "camera.refuse");
	}

	private static SoundEvent sound(Registrar registrar, String name) {
		Identifier id = FilmCamera.id(name);
		return registrar.register(BuiltInRegistries.SOUND_EVENT, ResourceKey.create(Registries.SOUND_EVENT, id),
			SoundEvent.createVariableRangeEvent(id));
	}
}
