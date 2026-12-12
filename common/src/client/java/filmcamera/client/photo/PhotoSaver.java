package filmcamera.client.photo;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoImages;

/**
 * Saves photos as picture files on the player's computer, in the game's screenshots folder, and says so in chat with a
 * link to the file, as the game does for a screenshot.
 */
public final class PhotoSaver {
	/** A photo is 256 pixels across, which is tiny outside the game, so it is saved this many times larger. */
	private static final int ENLARGE = 4;

	private PhotoSaver() {
	}

	/** Saves the photo in the background, then tells the player and {@code done} (on the render thread) whether it worked. */
	public static void save(byte[] png, Consumer<Boolean> done) {
		Minecraft minecraft = Minecraft.getInstance();
		Path folder = minecraft.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
		Util.ioPool().execute(() -> {
			Component message;
			boolean saved = false;
			try {
				Path file = write(folder, "photo_" + Util.getFilenameFormattedDateTime(), PhotoImages.enlarge(png, ENLARGE));
				message = Component.translatable("filmcamera.photo.saved", Component.literal(file.getFileName().toString())
					.withStyle(style -> style.applyFormat(ChatFormatting.UNDERLINE)
						.withClickEvent(new ClickEvent.OpenFile(file.toAbsolutePath()))));
				saved = true;
			} catch (IOException | RuntimeException e) {
				FilmCamera.LOGGER.warn("Couldn't save a photo to {}", folder, e);
				message = Component.translatable("filmcamera.photo.save_failed", String.valueOf(e.getMessage()));
			}
			Component told = message;
			boolean worked = saved;
			minecraft.execute(() -> {
				minecraft.showDebugChat(told);
				done.accept(worked);
			});
		});
	}

	/** Writes a new file called {@code name}, or {@code name_2} and so on if there is one already. Never overwrites. */
	private static Path write(Path folder, String name, byte[] png) throws IOException {
		Files.createDirectories(folder);
		for (int count = 1; ; count++) {
			Path file = folder.resolve(name + (count == 1 ? "" : "_" + count) + ".png");
			try {
				Files.write(file, png, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
				return file;
			} catch (FileAlreadyExistsException e) {
				// Taken: try the next number.
			}
		}
	}
}
