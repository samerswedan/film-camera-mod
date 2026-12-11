package filmcamera.client.platform;

import java.util.ServiceLoader;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import com.mojang.serialization.MapCodec;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Everything the client code needs from the mod loader. One implementation per loader, found with {@link ServiceLoader}. */
public interface ClientPlatform {
	static ClientPlatform get() {
		return Holder.INSTANCE;
	}

	/** Handles a clientbound payload, on the client thread. */
	<T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler);

	/** Whether the server we're connected to accepts this payload. */
	boolean canSend(CustomPacketPayload.Type<?> type);

	void sendToServer(CustomPacketPayload payload);

	void onClientTickEnd(Consumer<Minecraft> listener);

	/** Left a world or a server. */
	void onDisconnect(Runnable listener);

	/** Using an item, on either side. Anything but {@code PASS} stops vanilla's handling and is the result. */
	void onUseItem(UseItem listener);

	/** Called before the attack key acts; returning true swallows it (no attack, no mining, no swing). */
	void onAttackKey(AttackKey listener);

	/** Replaces a vanilla HUD layer with {@code wrapper} applied to the layer's own drawing. */
	void wrapHudLayer(HudLayer layer, UnaryOperator<HudDraw> wrapper);

	/** Tints the block's tint index 0 with a constant ARGB colour. The block is read once it is registered. */
	void tint(Supplier<Block> block, int argb);

	/** Adds a condition, under {@code id}, that item model definitions can test with {@code minecraft:condition}. */
	void itemModelCondition(Identifier id, MapCodec<? extends ConditionalItemModelProperty> codec);

	/** Adds a key mapping to the controls screen. Returns it, to be read with {@code consumeClick}. */
	KeyMapping keyMapping(KeyMapping mapping);

	/** Draws block entities of {@code type}, read once it is registered, with {@code provider}'s renderer. */
	<E extends BlockEntity, S extends BlockEntityRenderState> void blockEntityRenderer(Supplier<BlockEntityType<E>> type,
		BlockEntityRendererProvider<E, S> provider);

	/** Opens {@code factory}'s screen for menus of {@code type}, read once it is registered. */
	<M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void menuScreen(Supplier<MenuType<M>> type,
		ScreenFactory<M, S> factory);

	/** Draws tooltip images of {@code type}, as returned by {@code Item.getTooltipImage}, with {@code factory}'s component. */
	<T extends TooltipComponent> void tooltipComponent(Class<T> type, Function<T, ClientTooltipComponent> factory);

	@FunctionalInterface
	interface ScreenFactory<M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> {
		S create(M menu, Inventory inventory, Component title);
	}

	@FunctionalInterface
	interface UseItem {
		InteractionResult use(Player player, Level level, InteractionHand hand);
	}

	@FunctionalInterface
	interface AttackKey {
		/** {@code clicks} is how many times the key was pressed since the last call (0 while held). */
		boolean swallow(Minecraft client, int clicks);
	}

	@FunctionalInterface
	interface HudDraw {
		void draw(GuiGraphicsExtractor graphics, DeltaTracker delta);
	}

	final class Holder {
		private static final ClientPlatform INSTANCE = ServiceLoader.load(ClientPlatform.class, ClientPlatform.class.getClassLoader())
			.findFirst().orElseThrow(() -> new IllegalStateException("No filmcamera ClientPlatform for this mod loader"));

		private Holder() {
		}
	}
}
