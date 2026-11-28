package filmcamera.registry;

import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import filmcamera.FilmCamera;
import filmcamera.film.FilmType;
import filmcamera.item.AlbumItem;
import filmcamera.item.CameraItem;
import filmcamera.item.FilmRollItem;
import filmcamera.item.FilmRollItem.Stage;
import filmcamera.item.PhotoItem;

public final class ModItems {
	private ModItems() {
	}

	public static final Item CAMERA = register("camera", CameraItem::new, new Item.Properties().stacksTo(1));
	public static final Item BW_FILM_ROLL = roll("bw_film_roll", FilmType.BLACK_AND_WHITE, Stage.FRESH, 16);
	public static final Item COLOR_FILM_ROLL = roll("color_film_roll", FilmType.COLOR, Stage.FRESH, 16);
	public static final Item EXPOSED_BW_FILM_ROLL = roll("exposed_bw_film_roll", FilmType.BLACK_AND_WHITE, Stage.EXPOSED, 1);
	public static final Item EXPOSED_COLOR_FILM_ROLL = roll("exposed_color_film_roll", FilmType.COLOR, Stage.EXPOSED, 1);
	public static final Item DEVELOPED_BW_FILM = roll("developed_bw_film", FilmType.BLACK_AND_WHITE, Stage.DEVELOPED, 1);
	public static final Item DEVELOPED_COLOR_FILM = roll("developed_color_film", FilmType.COLOR, Stage.DEVELOPED, 1);
	public static final Item PHOTO = register("photo", PhotoItem::new, new Item.Properties().stacksTo(16));
	public static final Item ALBUM = register("album", AlbumItem::new, new Item.Properties().stacksTo(1));
	public static final Item DARKROOM_TABLE = register("darkroom_table",
		p -> new BlockItem(ModBlocks.DARKROOM_TABLE, p), new Item.Properties().useBlockDescriptionPrefix());

	public static Item freshRoll(FilmType type) {
		return type == FilmType.COLOR ? COLOR_FILM_ROLL : BW_FILM_ROLL;
	}

	public static Item exposedRoll(FilmType type) {
		return type == FilmType.COLOR ? EXPOSED_COLOR_FILM_ROLL : EXPOSED_BW_FILM_ROLL;
	}

	public static Item developedFilm(FilmType type) {
		return type == FilmType.COLOR ? DEVELOPED_COLOR_FILM : DEVELOPED_BW_FILM;
	}

	private static Item roll(String name, FilmType type, Stage stage, int stackSize) {
		return register(name, p -> new FilmRollItem(type, stage, p), new Item.Properties().stacksTo(stackSize));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FilmCamera.id(name));
		Item item = factory.apply(properties.setId(key));
		if (item instanceof BlockItem blockItem) {
			blockItem.registerBlocks(Item.BY_BLOCK, item);
		}
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
			entries.accept(CAMERA);
			entries.accept(BW_FILM_ROLL);
			entries.accept(COLOR_FILM_ROLL);
			entries.accept(ALBUM);
			entries.accept(DARKROOM_TABLE);
		});
	}
}
