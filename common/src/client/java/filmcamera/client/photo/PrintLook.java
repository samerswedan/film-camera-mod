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

	/** See-through: what a print in hand shows over its "map background", which is the whole sheet. */
	public static final Identifier CLEAR = filmcamera.FilmCamera.id("textures/misc/clear.png");

	/** What a print in hand shows on the held map: nothing, for its "map background" is the whole sheet already. */
	public static Identifier heldPicture(ItemStack print) {
		return CLEAR;
	}

	/** What a print in hand is drawn on, edge to edge: the whole sheet, as {@link #onPaper(ItemStack)}. */
	public static Identifier heldSheet(ItemStack print) {
		return onPaper(print);
	}

	/**
	 * The whole print, photo laid into its paper ({@link filmcamera.photo.PaperMount}), or a worn print's own picture,
	 * which is its whole sheet: as it looks in hand, in a frame and on the photo screen.
	 */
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

	/** Whether the print has come up all the way, rather than being blank or still developing in. */
	public static boolean isDeveloped(ItemStack print) {
		return PrintDevelopment.progress(print.has(ModComponents.UNDEVELOPED), print.get(ModComponents.DEVELOPING), gameTime()) >= 1;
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
