package filmcamera.neoforge.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.platform.HudLayer;
import filmcamera.neoforge.NeoForgePlatform;

/**
 * The client code's view of NeoForge. Screens, tints, item model conditions and HUD layers are collected at start-up and handed over when
 * NeoForge's mod-bus events for them fire, after registration; game events go on {@link NeoForge#EVENT_BUS}.
 */
public final class NeoForgeClientPlatform implements ClientPlatform {
	private static final Map<HudLayer, Identifier> HUD_LAYERS = Map.ofEntries(
		Map.entry(HudLayer.CROSSHAIR, VanillaGuiLayers.CROSSHAIR),
		Map.entry(HudLayer.HOTBAR, VanillaGuiLayers.HOTBAR),
		Map.entry(HudLayer.ARMOR_BAR, VanillaGuiLayers.ARMOR_LEVEL),
		Map.entry(HudLayer.HEALTH_BAR, VanillaGuiLayers.PLAYER_HEALTH),
		Map.entry(HudLayer.FOOD_BAR, VanillaGuiLayers.FOOD_LEVEL),
		Map.entry(HudLayer.AIR_BAR, VanillaGuiLayers.AIR_LEVEL),
		Map.entry(HudLayer.MOUNT_HEALTH, VanillaGuiLayers.VEHICLE_HEALTH),
		Map.entry(HudLayer.INFO_BAR, VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND),
		Map.entry(HudLayer.EXPERIENCE_LEVEL, VanillaGuiLayers.EXPERIENCE_LEVEL),
		Map.entry(HudLayer.INFO_BAR_FOREGROUND, VanillaGuiLayers.CONTEXTUAL_INFO_BAR),
		Map.entry(HudLayer.HELD_ITEM_TOOLTIP, VanillaGuiLayers.SELECTED_ITEM_NAME),
		Map.entry(HudLayer.MOB_EFFECTS, VanillaGuiLayers.EFFECTS),
		Map.entry(HudLayer.SCOREBOARD, VanillaGuiLayers.SCOREBOARD_SIDEBAR));

	private static final List<Consumer<RegisterGuiLayersEvent>> HUD_WRAPS = new ArrayList<>();
	private static final List<Consumer<RegisterColorHandlersEvent.BlockTintSources>> TINTS = new ArrayList<>();
	private static final List<Consumer<RegisterMenuScreensEvent>> SCREENS = new ArrayList<>();
	private static final List<Consumer<RegisterConditionalItemModelPropertyEvent>> MODEL_CONDITIONS = new ArrayList<>();
	private static final List<KeyMapping> KEY_MAPPINGS = new ArrayList<>();
	private static final List<Consumer<RegisterClientTooltipComponentFactoriesEvent>> TOOLTIPS = new ArrayList<>();
	private static final List<Consumer<EntityRenderersEvent.RegisterRenderers>> RENDERERS = new ArrayList<>();

	/** The attack key's state, for {@link #onAttackKey}. */
	private static boolean attackDownLastTick;
	private static boolean attackSeenThisTick;

	static void bind(IEventBus modBus) {
		modBus.addListener(RegisterGuiLayersEvent.class, event -> HUD_WRAPS.forEach(wrap -> wrap.accept(event)));
		modBus.addListener(RegisterColorHandlersEvent.BlockTintSources.class, event -> TINTS.forEach(tint -> tint.accept(event)));
		modBus.addListener(RegisterMenuScreensEvent.class, event -> SCREENS.forEach(screen -> screen.accept(event)));
		modBus.addListener(RegisterKeyMappingsEvent.class, event -> KEY_MAPPINGS.forEach(event::register));
		modBus.addListener(RegisterClientTooltipComponentFactoriesEvent.class, event -> TOOLTIPS.forEach(tooltip -> tooltip.accept(event)));
		modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> RENDERERS.forEach(renderer -> renderer.accept(event)));
		modBus.addListener(RegisterConditionalItemModelPropertyEvent.class,
			event -> MODEL_CONDITIONS.forEach(condition -> condition.accept(event)));
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
			attackDownLastTick = Minecraft.getInstance().options.keyAttack.isDown();
			attackSeenThisTick = false;
		});
	}

	@Override
	public <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
		NeoForgePlatform.setClientReceiver(type, handler);
	}

	/** Answers from the channels the server agreed to when we joined. */
	@Override
	public boolean canSend(CustomPacketPayload.Type<?> type) {
		var connection = Minecraft.getInstance().getConnection();
		return connection != null && connection.hasChannel(type);
	}

	@Override
	public void sendToServer(CustomPacketPayload payload) {
		ClientPacketDistributor.sendToServer(payload);
	}

	@Override
	public void onClientTickEnd(Consumer<Minecraft> listener) {
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> listener.accept(Minecraft.getInstance()));
	}

	@Override
	public void onDisconnect(Runnable listener) {
		NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> listener.run());
	}

	@Override
	public void onUseItem(UseItem listener) {
		NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class, event -> {
			InteractionResult result = listener.use(event.getEntity(), event.getLevel(), event.getHand());
			if (result != InteractionResult.PASS) {
				event.setCanceled(true);
				event.setCancellationResult(result);
			}
		});
	}

	/**
	 * NeoForge asks once per attack click (startAttack) and again each tick the key is held on a block
	 * (continueAttack), without saying which. The first ask in a tick, with the key not down at the end of the last
	 * tick, is a fresh press: one click. Anything after that is the key being held: zero clicks.
	 */
	@Override
	public void onAttackKey(AttackKey listener) {
		NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, event -> {
			if (!event.isAttack()) {
				return;
			}
			int clicks = !attackDownLastTick && !attackSeenThisTick ? 1 : 0;
			attackSeenThisTick = true;
			if (listener.swallow(Minecraft.getInstance(), clicks)) {
				event.setCanceled(true);
				event.setSwingHand(false);
			}
		});
	}

	@Override
	public void wrapHudLayer(HudLayer layer, UnaryOperator<HudDraw> wrapper) {
		HUD_WRAPS.add(event -> event.wrapLayer(HUD_LAYERS.get(layer), original -> {
			HudDraw wrapped = wrapper.apply(original::render);
			return wrapped::draw;
		}));
	}

	@Override
	public void tint(Supplier<Block> block, int argb) {
		TINTS.add(event -> event.register(List.of(net.minecraft.client.color.block.BlockTintSources.constant(argb)), block.get()));
	}

	@Override
	public void itemModelCondition(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec) {
		MODEL_CONDITIONS.add(event -> event.register(id, codec));
	}

	@Override
	public <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void menuScreen(Supplier<MenuType<M>> type,
		ScreenFactory<M, S> factory) {
		SCREENS.add(event -> event.register(type.get(), factory::create));
	}

	@Override
	public KeyMapping keyMapping(KeyMapping mapping) {
		KEY_MAPPINGS.add(mapping);
		return mapping;
	}

	@Override
	public <E extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(Supplier<BlockEntityType<E>> type,
		BlockEntityRendererProvider<E, S> provider) {
		RENDERERS.add(event -> event.registerBlockEntityRenderer(type.get(), provider));
	}

	@Override
	public <T extends TooltipComponent> void tooltipComponent(Class<T> type, Function<T, ClientTooltipComponent> factory) {
		TOOLTIPS.add(event -> event.register(type, factory));
	}
}
