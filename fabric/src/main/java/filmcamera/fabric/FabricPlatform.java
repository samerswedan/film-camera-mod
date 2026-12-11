package filmcamera.fabric;

import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.ItemLike;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.CommandSourceStack;

import filmcamera.platform.Platform;

/** The shared code's view of Fabric: each method is the Fabric API call the mod made directly before the port. */
public final class FabricPlatform implements Platform {
	@Override
	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	@Override
	public boolean isDevelopment() {
		return FabricLoader.getInstance().isDevelopmentEnvironment();
	}

	@Override
	public void onRegisterCommands(Consumer<CommandDispatcher<CommandSourceStack>> listener) {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> listener.accept(dispatcher));
	}

	@Override
	public <T extends CustomPacketPayload> void serverbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		PayloadTypeRegistry.serverboundPlay().register(type, codec);
	}

	@Override
	public <T extends CustomPacketPayload> void clientbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
		PayloadTypeRegistry.clientboundPlay().register(type, codec);
	}

	@Override
	public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, BiConsumer<T, ServerPlayer> handler) {
		ServerPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> handler.accept(payload, ctx.player()));
	}

	@Override
	public void send(ServerPlayer player, CustomPacketPayload payload) {
		ServerPlayNetworking.send(player, payload);
	}

	@Override
	public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
		return ServerPlayNetworking.canSend(player, type);
	}

	@Override
	public void sendToTracking(Entity entity, CustomPacketPayload payload) {
		PlayerLookup.tracking(entity).forEach(viewer -> ServerPlayNetworking.send(viewer, payload));
	}

	@Override
	public void onServerTickEnd(Consumer<MinecraftServer> listener) {
		ServerTickEvents.END_SERVER_TICK.register(listener::accept);
	}

	@Override
	public void onServerStopping(Consumer<MinecraftServer> listener) {
		ServerLifecycleEvents.SERVER_STOPPING.register(listener::accept);
	}

	@Override
	public void onPlayerLeft(Consumer<ServerPlayer> listener) {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> listener.accept(handler.getPlayer()));
	}

	@Override
	public void onStartTracking(BiConsumer<Entity, ServerPlayer> listener) {
		EntityTrackingEvents.START_TRACKING.register(listener::accept);
	}

	@Override
	public void onLootTableLoad(BiConsumer<ResourceKey<LootTable>, LootTableEditor> listener) {
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			listener.accept(key, new LootTableEditor() {
				@Override
				public void addPool(LootPool pool) {
					table.pool(pool);
				}

				@Override
				public void addToEveryPool(LootPoolEntryContainer.Builder<?> entry) {
					table.modifyPools(pool -> pool.add(entry));
				}
			});
		});
	}

	@Override
	public void onUseBlock(UseBlock listener) {
		UseBlockCallback.EVENT.register(listener::use);
	}

	@Override
	public <T extends AbstractContainerMenu> MenuType<T> menuType(MenuFactory<T> factory) {
		return new MenuType<>(factory::create, FeatureFlags.VANILLA_SET);
	}

	@Override
	public void addToToolsTab(Supplier<List<ItemLike>> items) {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> items.get().forEach(entries::accept));
	}
}
