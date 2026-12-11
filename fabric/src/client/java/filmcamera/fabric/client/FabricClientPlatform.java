package filmcamera.fabric.client;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.platform.HudLayer;

/** The client code's view of Fabric: each method is the Fabric API call the mod made directly before the port. */
public final class FabricClientPlatform implements ClientPlatform {
	private static final Map<HudLayer, Identifier> HUD_LAYERS = Map.ofEntries(
		Map.entry(HudLayer.CROSSHAIR, VanillaHudElements.CROSSHAIR),
		Map.entry(HudLayer.HOTBAR, VanillaHudElements.HOTBAR),
		Map.entry(HudLayer.ARMOR_BAR, VanillaHudElements.ARMOR_BAR),
		Map.entry(HudLayer.HEALTH_BAR, VanillaHudElements.HEALTH_BAR),
		Map.entry(HudLayer.FOOD_BAR, VanillaHudElements.FOOD_BAR),
		Map.entry(HudLayer.AIR_BAR, VanillaHudElements.AIR_BAR),
		Map.entry(HudLayer.MOUNT_HEALTH, VanillaHudElements.MOUNT_HEALTH),
		Map.entry(HudLayer.INFO_BAR, VanillaHudElements.INFO_BAR),
		Map.entry(HudLayer.EXPERIENCE_LEVEL, VanillaHudElements.EXPERIENCE_LEVEL),
		Map.entry(HudLayer.INFO_BAR_FOREGROUND, VanillaHudElements.INFO_BAR_FOREGROUND),
		Map.entry(HudLayer.HELD_ITEM_TOOLTIP, VanillaHudElements.HELD_ITEM_TOOLTIP),
		Map.entry(HudLayer.MOB_EFFECTS, VanillaHudElements.MOB_EFFECTS),
		Map.entry(HudLayer.SCOREBOARD, VanillaHudElements.SCOREBOARD));

	@Override
	public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
		ClientPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> handler.accept(payload));
	}

	@Override
	public boolean canSend(CustomPacketPayload.Type<?> type) {
		return ClientPlayNetworking.canSend(type);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		ClientPlayNetworking.send(payload);
	}

	@Override
	public void onClientTickEnd(Consumer<Minecraft> listener) {
		ClientTickEvents.END_CLIENT_TICK.register(listener::accept);
	}

	@Override
	public void onDisconnect(Runnable listener) {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> listener.run());
	}

	@Override
	public void onUseItem(UseItem listener) {
		UseItemCallback.EVENT.register(listener::use);
	}

	@Override
	public void onAttackKey(AttackKey listener) {
		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> listener.swallow(client, clickCount));
	}

	@Override
	public void wrapHudLayer(HudLayer layer, UnaryOperator<HudDraw> wrapper) {
		HudElementRegistry.replaceElement(HUD_LAYERS.get(layer), element -> {
			HudDraw wrapped = wrapper.apply(element::extractRenderState);
			return wrapped::draw;
		});
	}

	@Override
	public void tint(Supplier<Block> block, int argb) {
		BlockColorRegistry.register(List.of(BlockTintSources.constant(argb)), block.get());
	}

	@Override
	public void itemModelCondition(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec) {
		// Fabric API's access widener opens vanilla's registry of conditions to mods.
		ConditionalItemModelProperties.ID_MAPPER.put(id, codec);
	}

	@Override
	public <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void menuScreen(Supplier<MenuType<M>> type,
		ScreenFactory<M, S> factory) {
		MenuScreens.register(type.get(), factory::create);
	}

	@Override
	public KeyMapping keyMapping(KeyMapping mapping) {
		return KeyMappingHelper.registerKeyMapping(mapping);
	}

	@Override
	public <E extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(Supplier<BlockEntityType<E>> type,
		BlockEntityRendererProvider<E, S> provider) {
		BlockEntityRendererRegistry.register(type.get(), provider);
	}

	@Override
	public <T extends TooltipComponent> void tooltipComponent(Class<T> type, Function<T, ClientTooltipComponent> factory) {
		ClientTooltipComponentCallback.EVENT.register(data -> type.isInstance(data) ? factory.apply(type.cast(data)) : null);
	}
}
