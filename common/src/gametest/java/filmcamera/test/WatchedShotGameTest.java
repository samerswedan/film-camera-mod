package filmcamera.test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import javax.imageio.ImageIO;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.watched.WaitingPictures;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedShots;

/**
 * Watched pictures on the server: an upload is taken only against a live permit for that player, once; a good one is
 * developed aged and kept for the player in that dimension; and nothing is asked for when the feature is off or the
 * dimension's list is full.
 */
public class WatchedShotGameTest {
	/** A picker that always finds a spot, so a test that expects no request can't pass for want of one. */
	private static final Function<ServerPlayer, Optional<Vec3>> ALWAYS = p -> Optional.of(p.position().add(0, 1.62, -12));

	private static int now(GameTestHelper helper) {
		return helper.getLevel().getServer().getTickCount();
	}

	private static String dimension(ServerPlayer player) {
		return player.level().dimension().identifier().toString();
	}

	@ModGameTest
	public void anUploadWithNoPermitIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		UUID request = UUID.randomUUID();
		helper.assertFalse(WatchedShots.begin(player, request, 1, 100), "begin refused");
		helper.assertTrue(WatchedShots.complete(player, request, ShotGameTest.pixels()).isEmpty(), "complete refused");
		helper.assertFalse(WatchedData.get(helper.getLevel().getServer()).isFull(player.getUUID(), dimension(player)), "nothing kept");
		helper.succeed();
	}

	@ModGameTest
	public void anUploadOnAnExpiredPermitIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		UUID request = UUID.randomUUID();
		WatchedShots.permitForTests(player, request, player.position(), now(helper) - 1);
		helper.assertFalse(WatchedShots.begin(player, request, 1, 100), "begin refused");
		helper.assertTrue(WatchedShots.complete(player, request, ShotGameTest.pixels()).isEmpty(), "complete refused");
		helper.succeed();
	}

	@ModGameTest
	public void anUploadWithAnotherPlayersRequestIsRefused(GameTestHelper helper) {
		ServerPlayer a = helper.makeMockServerPlayerInLevel();
		ServerPlayer b = helper.makeMockServerPlayerInLevel();
		UUID request = UUID.randomUUID();
		WatchedShots.permitForTests(a, request, a.position(), now(helper) + 100);
		helper.assertFalse(WatchedShots.begin(b, request, 1, 100), "B can't begin on A's request");
		helper.assertTrue(WatchedShots.complete(b, request, ShotGameTest.pixels()).isEmpty(), "B can't complete A's request");
		helper.assertTrue(WatchedShots.begin(a, request, 1, 100), "A still can");
		helper.succeed();
	}

	@ModGameTest
	public void aSecondUploadOnAUsedPermitIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		UUID request = UUID.randomUUID();
		WatchedShots.permitForTests(player, request, player.position(), now(helper) + 100);
		helper.assertTrue(WatchedShots.complete(player, request, ShotGameTest.pixels()).isPresent(), "first taken");
		helper.assertFalse(WatchedShots.begin(player, request, 1, 100), "second begin refused");
		helper.assertTrue(WatchedShots.complete(player, request, ShotGameTest.pixels()).isEmpty(), "second refused");
		helper.succeed();
	}

	@ModGameTest
	public void aGoodUploadIsDevelopedAgedAndKept(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var server = helper.getLevel().getServer();
		UUID request = UUID.randomUUID();
		WatchedShots.permitForTests(player, request, player.position(), now(helper) + 100);
		long takenAt = helper.getLevel().getGameTime();
		UUID id = WatchedShots.complete(player, request, ShotGameTest.pixels()).orElseThrow();
		ServerPhotos.developer(server).awaitIdle();
		helper.runAfterDelay(2, () -> {
			PhotoStore store = ServerPhotos.get(server);
			helper.assertTrue(store.isDeveloped(id), "developed");
			helper.assertValueEqual(alphaAt(store.developedPng(id).orElseThrow(), 255, 255), 0, "aged: the torn corner is see-through");
			WaitingPictures.Picture picture = WatchedData.get(server)
				.takeOldest(player.getUUID(), dimension(player), Long.MAX_VALUE, 0).orElseThrow();
			helper.assertValueEqual(picture.id(), id, "kept for this player in this dimension");
			helper.assertTrue(Math.abs(picture.takenAt() - takenAt) <= 1, "taken at " + picture.takenAt() + ", expected " + takenAt);
			helper.succeed();
		});
	}

	@ModGameTest
	public void withTheFeatureOffNothingIsAskedFor(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		boolean was = FilmCamera.config().watchedPhotos;
		try {
			FilmCamera.config().watchedPhotos = false;
			for (int i = 0; i < 10; i++) {
				WatchedShots.makeDueForTests(player, now(helper));
				helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isEmpty(), "no request, attempt " + i);
			}
			FilmCamera.config().watchedPhotos = true;
			WatchedShots.makeDueForTests(player, now(helper));
			helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isPresent(), "control: a request when on");
		} finally {
			FilmCamera.config().watchedPhotos = was;
		}
		helper.succeed();
	}

	@ModGameTest
	public void withTheDimensionsListFullNothingIsAskedFor(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		for (int i = 0; i < WaitingPictures.CAP; i++) {
			data.add(player.getUUID(), new WaitingPictures.Picture(UUID.randomUUID(), i, dimension(player), 0, 0, 0));
		}
		WatchedShots.makeDueForTests(player, now(helper));
		helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isEmpty(), "no request when full");
		for (int i = 0; i < WaitingPictures.CAP; i++) {
			data.takeOldest(player.getUUID(), dimension(player), Long.MAX_VALUE, 0);
		}
		WatchedShots.makeDueForTests(player, now(helper));
		helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isPresent(), "control: a request once there's room");
		helper.succeed();
	}

	private static int alphaAt(byte[] png, int x, int y) {
		try {
			return ImageIO.read(new ByteArrayInputStream(png)).getRGB(x, y) >>> 24;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
