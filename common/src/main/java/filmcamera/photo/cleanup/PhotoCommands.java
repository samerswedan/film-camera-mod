package filmcamera.photo.cleanup;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;

/**
 * The photo storage commands, for admins:
 * <ul>
 *   <li>{@code /filmcamera photos}: how many photos the world keeps and the disk they take;</li>
 *   <li>{@code /filmcamera photos clean}: set aside the ones nothing in the world uses ({@link PhotoCleanup});</li>
 *   <li>{@code /filmcamera photos delete_unused}: delete those for good.</li>
 * </ul>
 */
public final class PhotoCommands {
	private static final String KEY = "commands.filmcamera.photos.";
	/** How often a running cleanup says how far it is, in percent. */
	private static final int PROGRESS_STEP = 25;

	private PhotoCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("filmcamera")
			.requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
			.then(Commands.literal("photos")
				.requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
				.executes(PhotoCommands::show)
				.then(Commands.literal("clean").executes(PhotoCommands::clean))
				.then(Commands.literal("delete_unused").executes(PhotoCommands::deleteUnused))));
	}

	private static int show(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		PhotoStore store = ServerPhotos.get(source.getServer());
		PhotoStore.Usage developed = store.developed();
		PhotoStore.Usage undeveloped = store.undeveloped();
		PhotoStore.Usage unused = store.unused();
		int limit = FilmCamera.config().maxPhotoStorageMb;
		String used = megabytes(store.usedBytes());
		source.sendSuccess(() -> limit > 0 ? Component.translatable(KEY + "used", used, limit)
			: Component.translatable(KEY + "used_no_limit", used), false);
		say(source, "developed", developed);
		say(source, "undeveloped", undeveloped);
		if (unused.count() > 0) {
			say(source, "unused", unused);
		}
		return developed.count() + undeveloped.count();
	}

	private static void say(CommandSourceStack source, String key, PhotoStore.Usage usage) {
		source.sendSuccess(() -> Component.translatable(KEY + key, usage.count(), megabytes(usage.bytes())), false);
	}

	private static String megabytes(long bytes) {
		return String.format(Locale.ROOT, "%.1f", bytes / (1024.0 * 1024.0));
	}

	private static int clean(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		MinecraftServer server = source.getServer();
		int[] said = {0};
		CompletableFuture<PhotoCleanup.Result> cleanup = PhotoCleanup.start(server, PhotoCleanup.MIN_AGE, percent -> {
			int step = percent / PROGRESS_STEP * PROGRESS_STEP;
			if (step > said[0] && step < 100) {
				said[0] = step;
				server.execute(() -> source.sendSuccess(() -> Component.translatable(KEY + "clean.progress", step), false));
			}
		});
		if (cleanup == null) {
			source.sendFailure(Component.translatable(KEY + "clean.running"));
			return 0;
		}
		source.sendSuccess(() -> Component.translatable(KEY + "clean.started"), true);
		cleanup.whenComplete((result, error) -> {
			if (!(error instanceof WorldScan.Cancelled)) {
				server.execute(() -> finished(source, result, error));
			}
		});
		return 1;
	}

	private static void finished(CommandSourceStack source, PhotoCleanup.Result result, Throwable error) {
		if (error != null) {
			FilmCamera.LOGGER.error("The photo cleanup stopped; no photos were set aside", error);
			source.sendFailure(Component.translatable(KEY + "clean.failed", String.valueOf(error.getMessage())));
		} else if (result.setAside() == 0) {
			source.sendSuccess(() -> Component.translatable(KEY + "clean.none", result.checked()), true);
		} else {
			source.sendSuccess(() -> Component.translatable(KEY + "clean.done", result.setAside(), result.checked()), true);
		}
	}

	private static int deleteUnused(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		int deleted = ServerPhotos.get(source.getServer()).deleteUnused();
		source.sendSuccess(() -> Component.translatable(KEY + "deleted", deleted), true);
		return deleted;
	}
}
