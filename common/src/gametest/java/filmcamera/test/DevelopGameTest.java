package filmcamera.test;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;


import filmcamera.film.FilmRollContents;
import filmcamera.film.FilmType;
import filmcamera.photo.PhotoStore;
import filmcamera.photo.ServerPhotos;
import filmcamera.registry.ModBlocks;
import filmcamera.registry.ModComponents;
import filmcamera.registry.ModItems;

public class DevelopGameTest {
	private static final BlockPos POS = new BlockPos(1, 1, 1);

	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static void cauldron(GameTestHelper helper, Block block, int level) {
		helper.setBlock(POS, block.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, level));
	}

	/** Uses the held item on the cauldron through the full server path, so Fabric's UseBlockCallback fires. */
	private static void use(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockPos abs = helper.absolutePos(POS);
		player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
	}

	/**
	 * Developing runs on a background thread. Wait for it in real time: the gametest server ticks
	 * unthrottled, so a tick-count timeout says nothing about how long the work has had.
	 */
	private static void awaitDeveloping(GameTestHelper helper) {
		ServerPhotos.developer(helper.getLevel().getServer()).awaitIdle();
	}

	private static ItemStack exposedRoll(FilmType type, List<UUID> frames) {
		ItemStack stack = new ItemStack(type == FilmType.COLOR ? ModItems.EXPOSED_COLOR_FILM_ROLL : ModItems.EXPOSED_BW_FILM_ROLL);
		stack.set(ModComponents.FILM_ROLL, new FilmRollContents(type, frames, 16));
		return stack;
	}

	private static int[] pixels() {
		int[] px = new int[256 * 256];
		java.util.Arrays.fill(px, 0xFF8899AA);
		return px;
	}

	@ModGameTest
	public void sulfurMakesBwBath(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		cauldron(helper, Blocks.WATER_CAULDRON, 3);

		use(helper, player, new ItemStack(Items.SULFUR, 4));

		helper.assertBlockProperty(POS, LayeredCauldronBlock.LEVEL, 3);
		helper.assertBlockPresent(ModBlocks.BW_DEVELOPER_CAULDRON, POS);
		helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "sulfur left");
		helper.succeed();
	}

	@ModGameTest
	public void cinnabarMakesColorBath(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		cauldron(helper, ModBlocks.BW_DEVELOPER_CAULDRON, 2);

		use(helper, player, new ItemStack(Items.CINNABAR, 2));

		helper.assertBlockPresent(ModBlocks.COLOR_DEVELOPER_CAULDRON, POS);
		helper.assertBlockProperty(POS, LayeredCauldronBlock.LEVEL, 2);
		helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "cinnabar left");
		helper.succeed();
	}

	/** An empty bucket tips a bath out, however full, and stays an empty bucket. */
	@ModGameTest
	public void bucketEmptiesTheBath(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		for (Block bath : List.of(ModBlocks.BW_DEVELOPER_CAULDRON, ModBlocks.COLOR_DEVELOPER_CAULDRON)) {
			for (int level = 1; level <= 3; level++) {
				cauldron(helper, bath, level);
				ItemStack picked = helper.getBlockState(POS).getCloneItemStack(helper.getLevel(), helper.absolutePos(POS), false);
				helper.assertTrue(picked.is(Items.CAULDRON), "picking a bath gives a cauldron, got " + picked);
				use(helper, player, new ItemStack(Items.BUCKET));
				helper.assertBlockPresent(Blocks.CAULDRON, POS);
				helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket stays empty");
			}
		}
		helper.succeed();
	}

	@ModGameTest
	public void cinnabarOnWaterDoesNothing(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		cauldron(helper, Blocks.WATER_CAULDRON, 3);

		use(helper, player, new ItemStack(Items.CINNABAR, 2));

		helper.assertBlockPresent(Blocks.WATER_CAULDRON, POS);
		helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "cinnabar left");
		helper.succeed();
	}

	@ModGameTest
	public void developBwRoll(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		PhotoStore store = ServerPhotos.get(helper.getLevel().getServer());
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		store.saveRaw(a, pixels());
		store.saveRaw(b, pixels());
		cauldron(helper, ModBlocks.BW_DEVELOPER_CAULDRON, 1);

		use(helper, player, exposedRoll(FilmType.BLACK_AND_WHITE, List.of(a, b)));

		ItemStack held = player.getMainHandItem();
		helper.assertTrue(held.is(ModItems.DEVELOPED_BW_FILM), "developed film in hand, got " + held);
		helper.assertValueEqual(held.get(ModComponents.FILM_ROLL).frames(), List.of(a, b), "frames");
		helper.assertBlockPresent(Blocks.CAULDRON, POS);
		awaitDeveloping(helper);
		helper.assertTrue(store.isDeveloped(a) && store.isDeveloped(b), "both frames developed");
		helper.succeed();
	}

	@ModGameTest
	public void wrongBathRefuses(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		cauldron(helper, ModBlocks.BW_DEVELOPER_CAULDRON, 2);
		UUID a = UUID.randomUUID();

		use(helper, player, exposedRoll(FilmType.COLOR, List.of(a)));

		helper.assertTrue(player.getMainHandItem().is(ModItems.EXPOSED_COLOR_FILM_ROLL), "roll unchanged");
		helper.assertBlockPresent(ModBlocks.BW_DEVELOPER_CAULDRON, POS);
		helper.assertBlockProperty(POS, LayeredCauldronBlock.LEVEL, 2);
		helper.succeed();
	}

	@ModGameTest
	public void developAfterReloadWorks(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		java.nio.file.Path root = ServerPhotos.root(helper.getLevel().getServer());
		UUID a = UUID.randomUUID();
		new PhotoStore(root).saveRaw(a, pixels());
		cauldron(helper, ModBlocks.COLOR_DEVELOPER_CAULDRON, 3);

		use(helper, player, exposedRoll(FilmType.COLOR, List.of(a)));

		helper.assertTrue(player.getMainHandItem().is(ModItems.DEVELOPED_COLOR_FILM), "developed");
		helper.assertBlockProperty(POS, LayeredCauldronBlock.LEVEL, 2);
		awaitDeveloping(helper);
		helper.assertTrue(new PhotoStore(root).isDeveloped(a), "developed file visible to a fresh store");
		helper.succeed();
	}

	@ModGameTest
	public void missingFrameStillDevelopsRoll(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		PhotoStore store = ServerPhotos.get(helper.getLevel().getServer());
		UUID present = UUID.randomUUID();
		UUID missing = UUID.randomUUID();
		store.saveRaw(present, pixels());
		cauldron(helper, ModBlocks.BW_DEVELOPER_CAULDRON, 2);

		use(helper, player, exposedRoll(FilmType.BLACK_AND_WHITE, List.of(present, missing)));

		helper.assertTrue(player.getMainHandItem().is(ModItems.DEVELOPED_BW_FILM), "roll still developed");
		awaitDeveloping(helper);
		helper.assertTrue(store.isDeveloped(present), "present frame developed");
		helper.assertFalse(store.isDeveloped(missing), "missing frame stays missing");
		helper.succeed();
	}

	/** Review finding I1: developing a full roll ran on the server thread and stalled it for ~0.5 s. */
	@ModGameTest
	public void developingFullRollDoesNotStallTheTick(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		PhotoStore store = ServerPhotos.get(helper.getLevel().getServer());
		List<UUID> frames = new java.util.ArrayList<>();
		java.util.Random random = new java.util.Random(7);
		for (int i = 0; i < 16; i++) {
			int[] px = new int[256 * 256];
			for (int j = 0; j < px.length; j++) {
				px[j] = 0xFF000000 | random.nextInt(0xFFFFFF);
			}
			UUID id = UUID.randomUUID();
			store.saveRaw(id, px);
			frames.add(id);
		}
		cauldron(helper, ModBlocks.COLOR_DEVELOPER_CAULDRON, 3);

		long start = System.nanoTime();
		use(helper, player, exposedRoll(FilmType.COLOR, frames));
		long millis = (System.nanoTime() - start) / 1_000_000;

		helper.assertTrue(player.getMainHandItem().is(ModItems.DEVELOPED_COLOR_FILM), "developed film handed over at once");
		helper.assertTrue(millis < 100, "using the bath took " + millis + " ms on the server thread");
		awaitDeveloping(helper);
		helper.assertTrue(frames.stream().allMatch(store::isDeveloped), "all 16 frames developed");
		helper.succeed();
	}
}
