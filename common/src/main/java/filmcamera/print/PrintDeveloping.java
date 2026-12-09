package filmcamera.print;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import filmcamera.photo.PrintDevelopment;
import filmcamera.platform.Platform;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * The server side of prints developing in. Every tick, a print a player holds in either hand starts developing if it
 * is fresh from the darkroom; a print whose fade is over becomes an ordinary print again (here for prints in hand, and
 * in {@link filmcamera.item.PhotoItem#inventoryTick} for prints anywhere in an inventory). The marks are on the stack,
 * so every game shows the same fade, and once a print has developed nobody sees it fade again.
 */
public final class PrintDeveloping {
	private PrintDeveloping() {
	}

	public static void register() {
		Platform.get().onServerTickEnd(PrintDeveloping::tick);
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			long now = player.level().getGameTime();
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);
				if (stack.is(ModItems.PHOTO)) {
					apply(stack, now, true);
				}
			}
		}
	}

	/** Moves one print on: starts it developing if it is held and fresh, or makes it plain once its fade is over. */
	public static void apply(ItemStack stack, long gameTime, boolean held) {
		switch (PrintDevelopment.step(stack.has(ModComponents.UNDEVELOPED), stack.get(ModComponents.DEVELOPING), held, gameTime)) {
			case START -> {
				stack.remove(ModComponents.UNDEVELOPED);
				stack.set(ModComponents.DEVELOPING, gameTime);
			}
			case FINISH -> stack.remove(ModComponents.DEVELOPING);
			case NONE -> {
			}
		}
	}
}
