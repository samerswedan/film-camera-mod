package filmcamera.test;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.item.CameraItem;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;
import filmcamera.shot.ServerShotHandler;

public class ShotGameTest {
	static int[] pixels() {
		int[] px = new int[256 * 256];
		Arrays.fill(px, 0xFF6688AA);
		return px;
	}

	@GameTest
	public void shotAddsFrameAndRawFile(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 16));
		player.setItemInHand(InteractionHand.MAIN_HAND, camera);
		UUID id = UUID.randomUUID();

		boolean recorded = ServerShotHandler.complete(player, id, pixels());

		helper.assertTrue(recorded, "shot should be recorded");
		FilmRollContents film = CameraItem.loadedFilm(player.getMainHandItem()).orElseThrow();
		helper.assertValueEqual(film.frames(), java.util.List.of(id), "frames");
		helper.assertTrue(ServerPhotos.get(helper.getLevel().getServer()).hasRaw(id), "raw file saved");
		helper.succeed();
	}

	@GameTest
	public void shotDiscardedWhenCameraSwapped(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		UUID id = UUID.randomUUID();

		boolean recorded = ServerShotHandler.complete(player, id, pixels());

		helper.assertFalse(recorded, "no camera, no shot");
		helper.assertFalse(ServerPhotos.get(helper.getLevel().getServer()).hasRaw(id), "nothing saved");
		helper.succeed();
	}

	@GameTest
	public void shotDiscardedWhenRollFull(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack camera = new ItemStack(ModItems.CAMERA);
		camera.set(ModComponents.LOADED_FILM, FilmRollContents.empty(FilmType.COLOR, 1).withFrame(UUID.randomUUID()));
		player.setItemInHand(InteractionHand.MAIN_HAND, camera);
		UUID id = UUID.randomUUID();

		helper.assertFalse(ServerShotHandler.complete(player, id, pixels()), "full roll");
		helper.assertFalse(ServerPhotos.get(helper.getLevel().getServer()).hasRaw(id), "nothing saved");
		helper.succeed();
	}
}
