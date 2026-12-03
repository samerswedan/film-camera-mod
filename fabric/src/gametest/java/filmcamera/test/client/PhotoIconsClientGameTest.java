package filmcamera.test.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			sp.getServer().runCommand("gamerule send_command_feedback false");

			ctx.runOnClient(mc -> {
				check(sprite(mc, photo(FilmType.COLOR)), FilmCamera.id("item/photo"), "a colour print");
				check(sprite(mc, photo(FilmType.BLACK_AND_WHITE)), FilmCamera.id("item/photo_bw"), "a black and white print");
				check(sprite(mc, new ItemStack(ModItems.PHOTO)), FilmCamera.id("item/photo"), "a blank print");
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

	private static Identifier sprite(Minecraft mc, ItemStack stack) {
		ItemStackRenderState state = new ItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, mc.level, mc.player, 0);
		var material = state.pickParticleMaterial(RandomSource.create(0));
		return material == null ? null : material.sprite().contents().name();
	}

	private static void check(Identifier actual, Identifier expected, String what) {
		if (!expected.equals(actual)) {
			throw new AssertionError("Check failed: " + what + " should show " + expected + ", but shows " + actual);
		}
	}
}
