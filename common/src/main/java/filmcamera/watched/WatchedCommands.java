package filmcamera.watched;

import java.util.List;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import filmcamera.watched.WaitingPictures.Picture;

/**
 * Development commands for watched pictures, so a play test needn't wait for the timer or a day to pass. Registered only
 * in a development run, never in a released game, and only for game masters:
 * <ul>
 *   <li>{@code /filmcamera watched take [player]}: take a picture of the player now;</li>
 *   <li>{@code /filmcamera watched list [player]}: their waiting pictures, dimension by dimension;</li>
 *   <li>{@code /filmcamera watched ripen [player]}: make their waiting pictures a day older, so chests give them;</li>
 *   <li>{@code /filmcamera watched give [player]}: their oldest picture from this dimension as a print, whatever its age.</li>
 * </ul>
 */
public final class WatchedCommands {
	private interface Action {
		int run(CommandContext<CommandSourceStack> context, ServerPlayer player);
	}

	private WatchedCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("filmcamera")
			.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
			.then(Commands.literal("watched")
				.then(forPlayer("take", WatchedCommands::take))
				.then(forPlayer("list", WatchedCommands::list))
				.then(forPlayer("ripen", WatchedCommands::ripen))
				.then(forPlayer("give", WatchedCommands::give))));
	}

	/** {@code name}, acting on the player running it, or on {@code [player]}. */
	private static LiteralArgumentBuilder<CommandSourceStack> forPlayer(String name, Action action) {
		return Commands.literal(name)
			.executes(context -> action.run(context, context.getSource().getPlayerOrException()))
			.then(Commands.argument("player", EntityArgument.player())
				.executes(context -> action.run(context, EntityArgument.getPlayer(context, "player"))));
	}

	private static int take(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		CommandSourceStack source = context.getSource();
		String name = player.getName().getString();
		WatchedShots.Now result = WatchedShots.requestNow(player);
		String message = switch (result) {
			case SENT -> "Asked " + name + "'s game for a picture; it is kept once developed (a moment)";
			case OFF -> "Watched pictures are off (watchedPhotos in config/filmcamera.json)";
			case CANT_RECEIVE -> name + "'s game can't take pictures (no mod, or not a real player)";
			case NOT_NOW -> name + " can't be pictured now (spectating, dead, asleep, riding, gliding, blind or in darkness)";
			case FULL -> name + " already has " + WaitingPictures.CAP + " pictures waiting in this dimension";
			case NO_SPOT -> "No hidden spot with a view of " + name + ", or too dark at their head; move somewhere open and lit";
		};
		if (result == WatchedShots.Now.SENT) {
			source.sendSuccess(() -> Component.literal(message), false);
			return 1;
		}
		source.sendFailure(Component.literal(message));
		return 0;
	}

	private static int list(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		CommandSourceStack source = context.getSource();
		long now = player.level().getGameTime();
		Map<String, List<Picture>> all = WatchedData.get(source.getServer()).all(player.getUUID());
		int total = all.values().stream().mapToInt(List::size).sum();
		source.sendSuccess(() -> Component.literal(player.getName().getString() + ": " + total + " waiting"), false);
		all.forEach((dimension, pictures) -> {
			StringBuilder line = new StringBuilder("  " + dimension + ":");
			for (Picture p : pictures) {
				double days = (now - p.takenAt()) / (double) WatchedPrints.TICKS_PER_DAY;
				line.append(String.format(" [day %d, %.2f days old%s]", WatchedPrints.day(p.takenAt()), days,
					days >= 1 ? ", ready" : ""));
			}
			source.sendSuccess(() -> Component.literal(line.toString()), false);
		});
		return total;
	}

	private static int ripen(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		int count = WatchedData.get(context.getSource().getServer()).ripen(player.getUUID(), WatchedPrints.TICKS_PER_DAY);
		context.getSource().sendSuccess(() -> Component.literal(
			"Made " + count + " of " + player.getName().getString() + "'s waiting pictures a day older"), false);
		return count;
	}

	private static int give(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		CommandSourceStack source = context.getSource();
		String dimension = WatchedShots.dimension(player.level().dimension());
		WatchedData data = WatchedData.get(source.getServer());
		// Whatever its age: taken against its own time, so it is always old enough.
		var picture = data.oldest(player.getUUID(), dimension)
			.flatMap(oldest -> data.takeOldest(player.getUUID(), dimension, oldest.takenAt(), 0));
		if (picture.isEmpty()) {
			source.sendFailure(Component.literal(player.getName().getString() + " has no pictures waiting in " + dimension));
			return 0;
		}
		ItemStack print = WatchedPrints.print(picture.get().id(), WatchedPrints.day(picture.get().takenAt()));
		if (!player.getInventory().add(print)) {
			player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), print));
		}
		source.sendSuccess(() -> Component.literal("Gave " + player.getName().getString() + " their day "
			+ WatchedPrints.day(picture.get().takenAt()) + " picture"), false);
		return 1;
	}
}
