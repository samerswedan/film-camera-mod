package filmcamera.test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import javax.imageio.ImageIO;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import filmcamera.FilmCamera;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.watched.WaitingPictures;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedShots;
import filmcamera.watched.WatchedSpot;
import filmcamera.watched.Viewpoints;

/**
 * Watched pictures on the server: an upload is taken only against a live permit for that player, once; a good one is
 * developed aged and kept for the player in that dimension; and nothing is asked for when the feature is off or the
 * dimension's list is full.
 */
public class WatchedShotGameTest {
	/** A picker that always finds a spot, so a test that expects no request can't pass for want of one. */
	private static final Function<ServerPlayer, Optional<WatchedSpot>> ALWAYS =
		p -> Optional.of(new WatchedSpot(p.position().add(0, 1.62, -12), false));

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
			int edge = pixelAt(store.developedPng(id).orElseThrow(), 6, 128);
			helper.assertTrue(edge >>> 24 == 255 && ((edge >> 16) & 255) > 150 && ((edge >> 16) & 255) > (edge & 255) + 15,
				"aged: the print has its old paper border, " + Integer.toHexString(edge));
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

	/** A player whose game says no to watched pictures isn't asked again, however long they play. */
	@ModGameTest
	public void aPlayerWhoDeclinesIsNotAskedAgain(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WatchedShots.makeDueForTests(player, now(helper));
		var request = WatchedShots.attempt(player, now(helper), ALWAYS);
		helper.assertTrue(request.isPresent(), "control: asked once");
		WatchedShots.declined(player, request.get().requestId());
		for (int i = 0; i < 5; i++) {
			WatchedShots.makeDueForTests(player, now(helper));
			helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isEmpty(), "not asked again, attempt " + i);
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

	/** In a real level, tall plants and cobwebs block the view and can't hold the camera; open air can. */
	@ModGameTest
	public void plantsBlockTheViewInARealLevel(GameTestHelper helper) {
		var world = Viewpoints.of(helper.getLevel());
		BlockPos grass = helper.absolutePos(new BlockPos(3, 1, 3));
		helper.setBlock(new BlockPos(3, 0, 3), Blocks.DIRT); // tall grass breaks without something to grow on
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.TALL_GRASS.defaultBlockState());
		helper.setBlock(new BlockPos(3, 2, 3), Blocks.TALL_GRASS.defaultBlockState()
			.setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		helper.setBlock(new BlockPos(5, 2, 5), Blocks.COBWEB);
		Vec3 from = Vec3.atCenterOf(grass.above()).add(-2, 0, 0);
		Vec3 to = Vec3.atCenterOf(grass.above()).add(2, 0, 0);
		helper.assertTrue(helper.getLevel().getBlockState(grass.above()).is(Blocks.TALL_GRASS), "the grass stands");
		helper.assertFalse(world.clearLine(from, to), "the line through tall grass is blocked");
		helper.assertTrue(world.clearLine(from.add(0, 0, -2), to.add(0, 0, -2)), "control: open air is clear");
		helper.assertFalse(world.isClear(grass.above()), "the camera can't be in tall grass");
		helper.assertFalse(world.isClear(helper.absolutePos(new BlockPos(5, 2, 5))), "nor in a cobweb");
		helper.assertTrue(world.isClear(helper.absolutePos(new BlockPos(1, 3, 1))), "control: air is clear");
		helper.succeed();
	}

	/** The Nether and the End glow on their own, so their dark doesn't stop a picture; the Overworld's does. */
	@ModGameTest
	public void theNetherAndTheEndAreLitEnough(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		helper.assertTrue(Viewpoints.of(server.getLevel(net.minecraft.world.level.Level.NETHER)).ambientLit(), "the Nether");
		helper.assertTrue(Viewpoints.of(server.getLevel(net.minecraft.world.level.Level.END)).ambientLit(), "the End");
		helper.assertFalse(Viewpoints.of(server.overworld()).ambientLit(), "control: the Overworld");
		helper.succeed();
	}

	@ModGameTest
	public void aBlindedPlayerIsNotAskedFor(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 200));
		WatchedShots.makeDueForTests(player, now(helper));
		helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isEmpty(), "no request while blind");
		player.removeAllEffects();
		WatchedShots.makeDueForTests(player, now(helper));
		helper.assertTrue(WatchedShots.attempt(player, now(helper), ALWAYS).isPresent(), "control: asked once they can see");
		helper.succeed();
	}

	/** Leaving and coming back keeps the time still to play until the next picture, so short sessions add up. */
	@ModGameTest
	public void theTimeToTheNextPictureCarriesOverASession(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		int before = WatchedShots.ticksToNextAttemptForTests(player, now(helper));
		WatchedShots.left(player);
		int after = WatchedShots.ticksToNextAttemptForTests(player, now(helper));
		helper.assertTrue(Math.abs(after - before) <= 1, "carried over: " + before + " then " + after);
		helper.succeed();
	}

	private static int pixelAt(byte[] png, int x, int y) {
		try {
			return ImageIO.read(new ByteArrayInputStream(png)).getRGB(x, y);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
