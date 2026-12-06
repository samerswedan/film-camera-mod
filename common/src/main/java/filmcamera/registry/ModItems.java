package filmcamera.registry;

import java.util.List;
import java.util.function.Function;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;

import filmcamera.FilmCamera;
import filmcamera.film.FilmType;
import filmcamera.item.AlbumItem;
import filmcamera.item.CameraItem;
import filmcamera.item.FilmRollItem;
import filmcamera.item.FlashItem;
import filmcamera.item.FilmRollItem.Stage;
import filmcamera.item.PhotoItem;
import filmcamera.platform.Registrar;

public final class ModItems {
	private ModItems() {
	}

	public static Item CAMERA;
	/** For now, to compare in game: the camera with a Kodak Brownie's shutter and winding knob. */
	public static Item BROWNIE_CAMERA;
	public static Item BW_FILM_ROLL;
	public static Item COLOR_FILM_ROLL;
	public static Item EXPOSED_BW_FILM_ROLL;
	public static Item EXPOSED_COLOR_FILM_ROLL;
	public static Item DEVELOPED_BW_FILM;
	public static Item DEVELOPED_COLOR_FILM;
	public static Item PHOTO;
	public static Item ALBUM;
	public static Item DARKROOM_TABLE;
	public static Item FLASH;
	public static Item TRIPOD;

	public static void register(Registrar registrar) {
		CAMERA = item(registrar, "camera", CameraItem::new, new Item.Properties().stacksTo(1));
		BROWNIE_CAMERA = item(registrar, "brownie_camera", p -> new CameraItem(p, () -> ModSounds.SHUTTER_BROWNIE, () -> ModSounds.ADVANCE_BROWNIE),
			new Item.Properties().stacksTo(1));
		BW_FILM_ROLL = roll(registrar, "bw_film_roll", FilmType.BLACK_AND_WHITE, Stage.FRESH, 16);
		COLOR_FILM_ROLL = roll(registrar, "color_film_roll", FilmType.COLOR, Stage.FRESH, 16);
		EXPOSED_BW_FILM_ROLL = roll(registrar, "exposed_bw_film_roll", FilmType.BLACK_AND_WHITE, Stage.EXPOSED, 1);
		EXPOSED_COLOR_FILM_ROLL = roll(registrar, "exposed_color_film_roll", FilmType.COLOR, Stage.EXPOSED, 1);
		DEVELOPED_BW_FILM = roll(registrar, "developed_bw_film", FilmType.BLACK_AND_WHITE, Stage.DEVELOPED, 1);
		DEVELOPED_COLOR_FILM = roll(registrar, "developed_color_film", FilmType.COLOR, Stage.DEVELOPED, 1);
		PHOTO = item(registrar, "photo", PhotoItem::new, new Item.Properties().stacksTo(16));
		ALBUM = item(registrar, "album", AlbumItem::new, new Item.Properties().stacksTo(1));
		DARKROOM_TABLE = item(registrar, "darkroom_table",
			p -> new BlockItem(ModBlocks.DARKROOM_TABLE, p), new Item.Properties().useBlockDescriptionPrefix());
		FLASH = item(registrar, "flash", FlashItem::new, new Item.Properties().stacksTo(1).component(ModComponents.FLASH_CHARGE, 0));
		TRIPOD = item(registrar, "tripod",
			p -> new BlockItem(ModBlocks.TRIPOD, p), new Item.Properties().useBlockDescriptionPrefix());
	}

	/** The items in the Tools & Utilities creative tab, in order. */
	public static List<ItemLike> toolsTab() {
		return List.of(CAMERA, BROWNIE_CAMERA, FLASH, TRIPOD, BW_FILM_ROLL, COLOR_FILM_ROLL, ALBUM, DARKROOM_TABLE);
	}

	public static Item freshRoll(FilmType type) {
		return type == FilmType.COLOR ? COLOR_FILM_ROLL : BW_FILM_ROLL;
	}

	public static Item exposedRoll(FilmType type) {
		return type == FilmType.COLOR ? EXPOSED_COLOR_FILM_ROLL : EXPOSED_BW_FILM_ROLL;
	}

	public static Item developedFilm(FilmType type) {
		return type == FilmType.COLOR ? DEVELOPED_COLOR_FILM : DEVELOPED_BW_FILM;
	}

	private static Item roll(Registrar registrar, String name, FilmType type, Stage stage, int stackSize) {
		return item(registrar, name, p -> new FilmRollItem(type, stage, p), new Item.Properties().stacksTo(stackSize));
	}

	private static Item item(Registrar registrar, String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FilmCamera.id(name));
		Item item = factory.apply(properties.setId(key));
		if (item instanceof BlockItem blockItem) {
			blockItem.registerBlocks(Item.BY_BLOCK, item);
		}
		return registrar.register(BuiltInRegistries.ITEM, key, item);
	}
}
