package filmcamera.print;

import java.util.Optional;

import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;

import filmcamera.film.FilmRollContents;
import filmcamera.item.FilmRollItem;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/** Turns one frame of developed film into a photo print. */
public final class PrintService {
	private PrintService() {
	}

	/** @return a photo of the frame, or {@link ItemStack#EMPTY} if the film isn't developed or the index is out of range */
	public static ItemStack print(ItemStack developedFilm, int frameIndex) {
		if (!(developedFilm.getItem() instanceof FilmRollItem roll) || roll.stage() != FilmRollItem.Stage.DEVELOPED) {
			return ItemStack.EMPTY;
		}
		FilmRollContents film = developedFilm.get(ModComponents.FILM_ROLL);
		if (film == null || frameIndex < 0 || frameIndex >= film.frames().size()) {
			return ItemStack.EMPTY;
		}
		ItemStack photo = new ItemStack(ModItems.PHOTO);
		photo.set(ModComponents.PHOTO, new PhotoData(film.frames().get(frameIndex), film.type(), Optional.empty(), film.photographer(frameIndex)));
		photo.set(ModComponents.UNDEVELOPED, Unit.INSTANCE);   // it develops in when someone first holds it
		return photo;
	}

	/** Number of frames on a developed film stack, or 0 for anything else. */
	public static int frameCount(ItemStack developedFilm) {
		if (!(developedFilm.getItem() instanceof FilmRollItem roll) || roll.stage() != FilmRollItem.Stage.DEVELOPED) {
			return 0;
		}
		FilmRollContents film = developedFilm.get(ModComponents.FILM_ROLL);
		return film == null ? 0 : film.frames().size();
	}
}
