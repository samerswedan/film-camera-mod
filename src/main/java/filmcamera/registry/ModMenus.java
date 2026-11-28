package filmcamera.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

import filmcamera.FilmCamera;
import filmcamera.print.DarkroomMenu;

public final class ModMenus {
	private ModMenus() {
	}

	public static final MenuType<DarkroomMenu> DARKROOM = Registry.register(
		BuiltInRegistries.MENU, FilmCamera.id("darkroom"), new MenuType<>(DarkroomMenu::new, FeatureFlags.VANILLA_SET));

	public static void init() {
	}
}
