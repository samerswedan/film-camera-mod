package filmcamera.client.photo;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import filmcamera.photo.PhotoData;
import filmcamera.photo.PrintDevelopment;
import filmcamera.registry.ModComponents;

/**
 * How a print looks right now, from the marks on its stack: blank paper while it is undeveloped (never held), part way
 * up while it is developing in (measured in game time, so every game shows the same moment), and the whole photo once
 * it has developed.
 */
public final class PrintLook {
	private PrintLook() {
	}

	/** The print's picture, as drawn in your hand and on the photo screen. */
	public static Identifier photo(ItemStack print) {
		PhotoData photo = print.get(ModComponents.PHOTO);
		if (photo == null || print.has(ModComponents.UNDEVELOPED)) {
			return PhotoTextures.PLACEHOLDER;
		}
		Long since = print.get(ModComponents.DEVELOPING);
		if (since == null) {
			return PhotoTextures.get(photo.id());
		}
		return PhotoTextures.developing(photo.id(), since, PrintDevelopment.progress(false, since, gameTime()));
	}

	/** See-through: what a worn print in hand shows over its "map background", which is its whole picture. */
	public static final Identifier CLEAR = filmcamera.FilmCamera.id("textures/misc/clear.png");

	/** What a print in hand shows on the held map: its picture, or nothing over a worn print's whole sheet. */
	public static Identifier heldPicture(ItemStack print) {
		return isWornAndDeveloped(print) ? CLEAR : photo(print);
	}

	/** What a print in hand is drawn on, edge to edge: its clean paper, or a worn print's own picture. */
	public static Identifier heldSheet(ItemStack print) {
		return isWornAndDeveloped(print) ? photo(print) : PhotoTextures.PRINT_PAPER;
	}

	private static boolean isWornAndDeveloped(ItemStack print) {
		return WornPrints.isWorn(print.get(ModComponents.PHOTO)) && !print.has(ModComponents.UNDEVELOPED)
			&& !print.has(ModComponents.DEVELOPING);
	}

	/** The print on its paper, as an item frame shows it. */
	public static Identifier onPaper(ItemStack print) {
		PhotoData photo = print.get(ModComponents.PHOTO);
		if (photo == null || print.has(ModComponents.UNDEVELOPED)) {
			return PhotoTextures.PRINT_PAPER;
		}
		Long since = print.get(ModComponents.DEVELOPING);
		if (since == null) {
			return PhotoTextures.onPaper(photo.id(), WornPrints.isWorn(photo));
		}
		return PhotoTextures.developingOnPaper(photo.id(), since, PrintDevelopment.progress(false, since, gameTime()));
	}

	/** The client world's game time, smoothed between ticks; far ahead (so developed) when there is no world. */
	private static double gameTime() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return Double.MAX_VALUE;
		}
		return minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}
}
