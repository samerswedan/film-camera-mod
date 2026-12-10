package filmcamera.platform;

import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;

/**
 * Everything the shared code needs from the mod loader, on both sides. Each loader has one implementation, found with
 * {@link ServiceLoader}. Payloads are declared and listeners added once, during mod initialisation.
 */
public interface Platform {
	static Platform get() {
		return Holder.INSTANCE;
	}

	/** The loader's config directory. */
	Path configDir();

	/** True in a development run (runClient, the test runs), false in a released game. */
	boolean isDevelopment();

	/** Adds commands each time the server builds its command tree. */
	void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> listener);

	/** Declares a payload the client sends to the server. */
	<T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec);

	/** Declares a payload the server sends to the client. The client sets its handler through the client platform. */
	<T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec);

	/** Handles a serverbound payload, on the server thread. */
	<T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, BiConsumer<T, ServerPlayer> handler);

	void send(ServerPlayer player, CustomPacketPayload payload);

	/** Whether {@code player}'s game accepts this payload (it agreed the channel when it joined). */
	boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type);

	/** Sends {@code payload} to every player whose client is tracking (can see) {@code entity}, not the entity itself. */
	void sendToTracking(Entity entity, CustomPacketPayload payload);

	void onServerTickEnd(Consumer<MinecraftServer> listener);

	void onServerStopping(Consumer<MinecraftServer> listener);

	void onPlayerLeft(Consumer<ServerPlayer> listener);

	/** {@code viewer} has started tracking {@code entity}. */
	void onStartTracking(BiConsumer<Entity, ServerPlayer> listener);

	/** A player using a block, on either side. Anything but {@code PASS} stops vanilla's handling and is the result. */
	void onUseBlock(UseBlock listener);

	/** Adds the items to the end of the Tools & Utilities creative tab; read when the tab is built, after registration. */
	void addToToolsTab(Supplier<List<ItemLike>> items);

	/** A menu type without extra opening data. Vanilla's constructor is private; each loader opens it its own way. */
	<T extends AbstractContainerMenu> MenuType<T> menuType(MenuFactory<T> factory);

	/**
	 * A loot table has loaded, before it is used: the listener may add to it. Every table is passed, whichever pack it
	 * came from (the game's own feature packs replace some vanilla tables, and look like any data pack).
	 */
	void onLootTableLoad(BiConsumer<ResourceKey<LootTable>, LootTableEditor> listener);

	/** Additions to a loading loot table. */
	interface LootTableEditor {
		/** Adds a pool, rolled after the table's own. */
		void addPool(LootPool pool);

		/** Adds an entry to each of the table's own pools, to be chosen among their entries by weight. */
		void addToEveryPool(LootPoolEntryContainer.Builder<?> entry);
	}

	@FunctionalInterface
	interface MenuFactory<T extends AbstractContainerMenu> {
		T create(int containerId, Inventory inventory);
	}

	@FunctionalInterface
	interface UseBlock {
		InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit);
	}

	final class Holder {
		private static final Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader())
			.findFirst().orElseThrow(() -> new IllegalStateException("No filmcamera Platform for this mod loader"));

		private Holder() {
		}
	}
}
