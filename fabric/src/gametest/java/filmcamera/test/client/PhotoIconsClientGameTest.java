package filmcamera.test.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.FilmCamera;
import filmcamera.block.DarkroomTableBlockEntity;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoData;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Playtest round 2: a print's icon shows its film (colour or black and white), and the darkroom's empty paper slot
 * hints at vanilla paper.
 */
public class PhotoIconsClientGameTest implements FabricClientGameTest {
	private static final Identifier PAPER = Identifier.withDefaultNamespace("item/paper");

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			sp.getServer().runCommand("gamerule send_command_feedback false");

			ctx.runOnClient(mc -> {
				check(sprites(mc, photo(FilmType.COLOR)), List.of(PAPER, FilmCamera.id("item/photo")), "a colour print");
				check(sprites(mc, photo(FilmType.BLACK_AND_WHITE)), List.of(PAPER, FilmCamera.id("item/photo_bw")), "a black and white print");
				check(sprites(mc, new ItemStack(ModItems.PHOTO)), List.of(PAPER, FilmCamera.id("item/photo")), "a blank print");
			});

			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				player.getInventory().setItem(0, photo(FilmType.COLOR));
				player.getInventory().setItem(1, photo(FilmType.BLACK_AND_WHITE));
				BlockPos pos = new BlockPos(0, -60, -3);
				server.overworld().setBlockAndUpdate(pos, ModBlocks.DARKROOM_TABLE.defaultBlockState());
				player.openMenu((DarkroomTableBlockEntity) server.overworld().getBlockEntity(pos));
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("photo_icons_and_empty_darkroom");
			ctx.setScreen(() -> null);
		}
	}

	private static ItemStack photo(FilmType type) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(UUID.randomUUID(), type));
		return stack;
	}

	/**
	 * The sprites the icon draws, in drawing order (bottom first), across all its layers. The render state keeps its layers and quads
	 * private, so they are read by reflection (26.3 is unobfuscated, so the field names are stable).
	 */
	private static List<Identifier> sprites(Minecraft mc, ItemStack stack) {
		ItemStackRenderState state = new ItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, mc.level, mc.player, 0);
		try {
			int count = (int) field(ItemStackRenderState.class, "activeLayerCount").get(state);
			Object[] layers = (Object[]) field(ItemStackRenderState.class, "layers").get(state);
			List<Identifier> names = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				ItemQuads quads = (ItemQuads) field(ItemStackRenderState.LayerRenderState.class, "quads").get(layers[i]);
				for (BakedQuad quad : quads.all()) {
					Identifier name = quad.materialInfo().sprite().contents().name();
					if (!names.contains(name)) {
						names.add(name);
					}
				}
			}
			return names;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Could not read the icon's layers", e);
		}
	}

	private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
		Field f = owner.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	private static void check(Object actual, Object expected, String what) {
		if (!expected.equals(actual)) {
			throw new AssertionError("Check failed: " + what + " should show " + expected + ", but shows " + actual);
		}
	}
}
