package filmcamera.test.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.locale.Language;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.album.AlbumContents;
import filmcamera.album.AlbumEntry;
import filmcamera.client.album.AlbumScreen;
import filmcamera.client.photo.FoundPhoto;
import filmcamera.client.photo.FoundPrints;
import filmcamera.client.photo.PhotoScreen;
import filmcamera.client.photo.PhotoTextures;
import filmcamera.film.FilmType;
import filmcamera.found.FoundPhotos;
import filmcamera.photo.PhotoData;
import filmcamera.photo.cache.PhotoCache;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

/**
 * Found prints look old everywhere a print is drawn: their own picture from the mod's files (never asked of the
 * server), on worn paper torn at one corner, with their own icon. A found photo whose picture is missing is blank
 * worn paper. Stacks here carry only {@code PhotoData}, as one taken out of an album or a frame does.
 */
public class FoundPrintsClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError("Failed: " + what);
		}
	}

	private static ItemStack print(UUID id, FilmType type) {
		ItemStack stack = new ItemStack(ModItems.PHOTO);
		stack.set(ModComponents.PHOTO, new PhotoData(id, type));
		return stack;
	}

	/** A found photo with no picture shipped yet, if there is one. */
	private static Optional<FoundPhotos.Photo> missingPicture() {
		return FoundPhotos.all().stream()
			.filter(p -> Minecraft.getInstance().getResourceManager().getResource(FoundPrints.pictureLocation(p)).isEmpty())
			.findFirst();
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		FoundPhotos.Photo ancient = FoundPhotos.byId(FoundPhotos.id("ancient_1")).orElseThrow();
		FoundPhotos.Photo explorer = FoundPhotos.byId(FoundPhotos.id("explorer_1")).orElseThrow();
		UUID own = UUID.randomUUID();
		try (TestSingleplayerContext sp = ctx.worldBuilder()
			.adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE))
			.create()) {
			for (String command : List.of("time set noon", "fill -4 -61 -6 4 -56 -6 minecraft:dark_oak_planks", "tp @a 0 -60 0 180 0")) {
				sp.getServer().runCommand(command);
			}
			Optional<FoundPhotos.Photo> missing = ctx.computeOnClient(mc -> missingPicture());

			ctx.runOnClient(mc -> {
				check(FoundPrints.isFound(ancient.id()), "ancient_1 is found");
				check(!FoundPrints.isFound(own), "a player's photo is not found");
				check(FoundPrints.paper(ancient.id()).equals(FoundPrints.PAPER), "worn paper for a found print");
				check(FoundPrints.paper(own).equals(PhotoTextures.PRINT_PAPER), "clean paper for a player's print");
				check(PhotoTextures.get(ancient.id()).equals(FoundPrints.pictureLocation(ancient)), "the picture comes from the mod's files");
				FoundPhoto condition = new FoundPhoto();
				check(condition.get(print(ancient.id(), ancient.type()), null, null, 0, ItemDisplayContext.GUI), "found icon for a found print");
				check(!condition.get(print(own, FilmType.COLOR), null, null, 0, ItemDisplayContext.GUI), "own icon for a player's print");
			});
			missing.ifPresent(photo -> ctx.runOnClient(mc ->
				check(PhotoTextures.get(photo.id()).equals(FoundPrints.BLANK), photo.name() + " without a picture is blank worn paper")));

			// In hand, then on the photo screen.
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, FoundPhotos.print(ancient));
				player.getInventory().setItem(1, missing.map(FoundPhotos::print).orElse(ItemStack.EMPTY));
				player.getInventory().setSelectedSlot(0);
			});
			sp.getServer().runCommand("tp @a 0 -60 0 180 45");
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(30);
			ctx.takeScreenshot("found_held");
			if (missing.isPresent()) {
				ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
				ctx.waitTicks(20);
				ctx.takeScreenshot("found_held_missing");
			}
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
			ctx.setScreen(() -> new PhotoScreen(ancient.id()));
			ctx.waitTicks(10);
			ctx.takeScreenshot("found_screen");
			ctx.setScreen(() -> null);

			// The explorer's notes: in the tooltip, and under the picture on the photo screen.
			ctx.runOnClient(mc -> {
				check(FoundPhotos.note(explorer.id()).map(c -> c.getString())
					.equals(Optional.of(Language.getInstance().getOrDefault(explorer.noteKey()))), "explorer_1 has its note");
				check(FoundPhotos.note(ancient.id()).isEmpty(), "an ancient photo has no note");
				check(FoundPhotos.note(own).isEmpty(), "a player's photo has no note");
				String note = FoundPhotos.note(explorer.id()).orElseThrow().getString();
				Item.TooltipContext context = Item.TooltipContext.of(mc.level);
				check(FoundPhotos.print(explorer).getTooltipLines(context, mc.player, TooltipFlag.NORMAL).stream()
					.anyMatch(line -> line.getString().equals(note)), "the note is in the tooltip");
				check(print(own, FilmType.COLOR).getTooltipLines(context, mc.player, TooltipFlag.NORMAL).stream()
					.noneMatch(line -> line.getString().equals(note)), "a player's print has no note");
			});
			ctx.setScreen(() -> new PhotoScreen(explorer.id()));
			ctx.waitTicks(10);
			ctx.takeScreenshot("found_note_screen");
			ctx.setScreen(() -> null);

			// In an item frame, beside a player's print.
			sp.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				ItemFrame frame = new ItemFrame(level, new BlockPos(0, -59, -5), Direction.SOUTH);
				frame.setItem(print(ancient.id(), ancient.type()), false);
				level.addFreshEntity(frame);
				if (missing.isPresent()) {
					ItemFrame other = new ItemFrame(level, new BlockPos(2, -59, -5), Direction.SOUTH);
					other.setItem(FoundPhotos.print(missing.get()), false);
					level.addFreshEntity(other);
				}
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				player.getInventory().setItem(0, ItemStack.EMPTY);
			});
			sp.getServer().runCommand("tp @a 0 -60 0 180 0");
			ctx.waitTicks(40);
			ctx.takeScreenshot("found_frame");

			// In an album.
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				ItemStack album = new ItemStack(ModItems.ALBUM);
				album.set(ModComponents.ALBUM, new AlbumContents(List.of(new AlbumEntry(explorer.data(), ""),
					new AlbumEntry(ancient.data(), ""))));
				player.getInventory().setItem(0, album);
			});
			ctx.waitTicks(5);
			ctx.getInput().pressKey(o -> o.keyUse);
			ctx.waitFor(mc -> mc.gui.screen() instanceof AlbumScreen, 40);
			ctx.waitTicks(10);
			ctx.takeScreenshot("found_album");
			// Over the left page's photo: the note shows as a tooltip, and the caption stays empty.
			double[] cursor = ctx.computeOnClient(mc -> {
				double scale = mc.getWindow().getGuiScale();
				int guiWidth = mc.getWindow().getGuiScaledWidth();
				return new double[] {((guiWidth - 300) / 2 + 78) * scale, (2 + 22 + 48) * scale};
			});
			ctx.getInput().setCursorPos(cursor[0], cursor[1]);
			ctx.waitTicks(5);
			ctx.takeScreenshot("found_note_album");
			check(ctx.computeOnClient(mc -> mc.player.getMainHandItem().get(ModComponents.ALBUM).entries().getFirst().caption().isEmpty()),
				"the note is not put into the caption");
			ctx.setScreen(() -> null);

			ctx.runOnClient(mc -> {
				check(PhotoTextures.state(ancient.id()) == PhotoCache.State.NONE, "a found photo is never asked of the server");
				missing.ifPresent(photo -> check(PhotoTextures.state(photo.id()) == PhotoCache.State.NONE, "nor one without a picture"));
			});
		}
	}
}
