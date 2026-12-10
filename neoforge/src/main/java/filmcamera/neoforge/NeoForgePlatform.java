package filmcamera.neoforge;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;

import filmcamera.mixin.LootPoolAccessor;
import filmcamera.mixin.LootTableAccessor;
import filmcamera.platform.ModContent;
import filmcamera.platform.Platform;
import filmcamera.platform.Registrar;

/**
 * The shared code's view of NeoForge. Registration and payloads are declared up front and handed to NeoForge when its
 * mod-bus events fire; game events go on {@link NeoForge#EVENT_BUS}.
 */
public final class NeoForgePlatform implements Platform {
	private static final ResourceKey<CreativeModeTab> TOOLS_AND_UTILITIES =
		ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities"));

	/** Payload declarations, applied when {@link RegisterPayloadHandlersEvent} fires. */
	private static final List<Consumer<PayloadRegistrar>> PAYLOADS = new ArrayList<>();
	private static final Map<CustomPacketPayload.Type<?>, BiConsumer<CustomPacketPayload, ServerPlayer>> SERVER_RECEIVERS = new ConcurrentHashMap<>();
	/** Set by the client platform. Kept here, as plain consumers, so a server never loads a client class. */
	private static final Map<CustomPacketPayload.Type<?>, Consumer<CustomPacketPayload>> CLIENT_RECEIVERS = new ConcurrentHashMap<>();

	private static IEventBus modBus;

	/** Hooks the mod's registration and payloads to NeoForge. Called first thing by the {@code @Mod} constructor. */
	static void bind(IEventBus bus) {
		modBus = bus;
		bus.addListener(RegisterEvent.class, NeoForgePlatform::register);
		bus.addListener(RegisterPayloadHandlersEvent.class, event -> {
			PayloadRegistrar registrar = event.registrar("1");
			PAYLOADS.forEach(declaration -> declaration.accept(registrar));
		});
	}

	private static void register(RegisterEvent event) {
		for (var entry : ModContent.ORDER) {
			if (entry.getKey().equals(event.getRegistryKey())) {
				entry.getValue().accept(registrar(event));
			}
		}
	}

	private static Registrar registrar(RegisterEvent event) {
		return new Registrar() {
			@Override
			public <T, V extends T> V register(Registry<T> registry, ResourceKey<T> key, V value) {
				event.register(registry.key(), key.identifier(), () -> value);
				return value;
			}
		};
	}

	/** The client platform's way to receive a clientbound payload. */
	public static <T extends CustomPacketPayload> void setClientReceiver(CustomPacketPayload.Type<T> type, Consumer<T> receiver) {
		@SuppressWarnings("unchecked")
		Consumer<CustomPacketPayload> untyped = payload -> receiver.accept((T) payload);
		CLIENT_RECEIVERS.put(type, untyped);
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public boolean isDevelopment() {
		return !net.neoforged.fml.loading.FMLEnvironment.isProduction();
	}

	@Override
	public void onRegisterCommands(Consumer<com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>> listener) {
		NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.RegisterCommandsEvent.class,
			event -> listener.accept(event.getDispatcher()));
	}

	@Override
	public <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		PAYLOADS.add(registrar -> registrar.playToServer(type, codec, (payload, context) -> {
			var receiver = SERVER_RECEIVERS.get(type);
			if (receiver != null && context.player() instanceof ServerPlayer player) {
				receiver.accept(payload, player);
			}
		}));
	}

	@Override
	public <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		PAYLOADS.add(registrar -> registrar.playToClient(type, codec, (payload, context) -> {
			var receiver = CLIENT_RECEIVERS.get(type);
			if (receiver != null) {
				receiver.accept(payload);
			}
		}));
	}

	@Override
	public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, BiConsumer<T, ServerPlayer> handler) {
		@SuppressWarnings("unchecked")
		BiConsumer<CustomPacketPayload, ServerPlayer> untyped = (payload, player) -> handler.accept((T) payload, player);
		SERVER_RECEIVERS.put(type, untyped);
	}

	@Override
	public void send(ServerPlayer player, CustomPacketPayload payload) {
		PacketDistributor.sendToPlayer(player, payload);
	}

	@Override
	public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
		return player.connection != null && player.connection.hasChannel(type);
	}

	@Override
	public void sendToTracking(Entity entity, CustomPacketPayload payload) {
		PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
	}

	@Override
	public void onServerTickEnd(Consumer<MinecraftServer> listener) {
		NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> listener.accept(event.getServer()));
	}

	@Override
	public void onLootTableLoad(BiConsumer<ResourceKey<LootTable>, LootTableEditor> listener) {
		NeoForge.EVENT_BUS.addListener(LootTableLoadEvent.class, event -> {
			LootTable table = event.getTable();
			listener.accept(event.getKey(), new LootTableEditor() {
				@Override
				public void addPool(LootPool pool) {
					table.addPool(pool);
				}

				@Override
				public void addToEveryPool(LootPoolEntryContainer.Builder<?> entry) {
					LootPoolEntryContainer built = entry.build();
					for (LootPool pool : ((LootTableAccessor) table).filmcamera$pools()) {
						LootPoolAccessor access = (LootPoolAccessor) pool;
						List<LootPoolEntryContainer> entries = new ArrayList<>(access.filmcamera$entries());
						entries.add(built);
						access.filmcamera$setEntries(List.copyOf(entries));
					}
				}
			});
		});
	}

	@Override
	public void onServerStopping(Consumer<MinecraftServer> listener) {
		NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> listener.accept(event.getServer()));
	}

	@Override
	public void onPlayerLeft(Consumer<ServerPlayer> listener) {
		NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				listener.accept(player);
			}
		});
	}

	@Override
	public void onStartTracking(BiConsumer<Entity, ServerPlayer> listener) {
		NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, event -> {
			if (event.getEntity() instanceof ServerPlayer viewer) {
				listener.accept(event.getTarget(), viewer);
			}
		});
	}

	@Override
	public void onUseBlock(UseBlock listener) {
		NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
			var result = listener.use(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
			if (result != net.minecraft.world.InteractionResult.PASS) {
				event.setCanceled(true);
				event.setCancellationResult(result);
			}
		});
	}

	@Override
	public void addToToolsTab(Supplier<List<ItemLike>> items) {
		modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
			if (event.getTabKey().equals(TOOLS_AND_UTILITIES)) {
				items.get().forEach(item -> event.accept(new ItemStack(item), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
			}
		});
	}

	@Override
	public <T extends AbstractContainerMenu> MenuType<T> menuType(MenuFactory<T> factory) {
		return new MenuType<>(factory::create, FeatureFlags.VANILLA_SET);
	}
}
