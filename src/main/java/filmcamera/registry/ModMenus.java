package filmcamera.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

import filmcamera.FilmCamera;
import filmcamera.platform.Registrar;
import filmcamera.print.DarkroomMenu;

public final class ModMenus {
	private ModMenus() {
	}

	public static MenuType<DarkroomMenu> DARKROOM;

	public static void register(Registrar registrar) {
		DARKROOM = registrar.register(BuiltInRegistries.MENU, ResourceKey.create(Registries.MENU, FilmCamera.id("darkroom")),
			new MenuType<>(DarkroomMenu::new, FeatureFlags.VANILLA_SET));
	}
}
