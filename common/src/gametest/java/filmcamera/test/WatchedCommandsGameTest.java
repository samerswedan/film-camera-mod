package filmcamera.test;

import java.util.UUID;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import filmcamera.photo.PhotoData;
import filmcamera.registry.ModComponents;
import filmcamera.watched.WaitingPictures.Picture;
import filmcamera.watched.WatchedData;
import filmcamera.watched.WatchedPrints;

/** The development commands for watched pictures, run as the player through the real dispatcher. */
public class WatchedCommandsGameTest {
	private static final String OVERWORLD = "minecraft:overworld";
	private static final long DAY = WatchedPrints.TICKS_PER_DAY;

	private static int run(GameTestHelper helper, ServerPlayer player, String command) {
		CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack()
			.withEntity(player).withLevel(helper.getLevel()).withPosition(player.position());
		try {
			return helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
		} catch (CommandSyntaxException e) {
			return 0;
		}
	}

	private static Picture picture(GameTestHelper helper, long ageTicks) {
		return new Picture(UUID.randomUUID(), helper.getLevel().getGameTime() - ageTicks, OVERWORLD, 0, 64, 0);
	}

	@ModGameTest
	public void ripenMakesTheirPicturesADayOlder(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		Picture young = picture(helper, 100);
		data.add(player.getUUID(), young);
		helper.assertValueEqual(run(helper, player, "filmcamera watched ripen"), 1, "one picture ripened");
		helper.assertValueEqual(data.oldest(player.getUUID(), OVERWORLD).orElseThrow().takenAt(), young.takenAt() - DAY, "a day older");
		helper.succeed();
	}

	@ModGameTest
	public void giveHandsOverTheOldestAsAPrint(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		Picture picture = picture(helper, 100); // under a day old: give doesn't wait
		data.add(player.getUUID(), picture);
		helper.assertValueEqual(run(helper, player, "filmcamera watched give"), 1, "given");
		PhotoData photo = null;
		for (ItemStack stack : player.getInventory()) {
			PhotoData p = stack.get(ModComponents.PHOTO);
			if (p != null && p.watched()) {
				photo = p;
			}
		}
		helper.assertTrue(photo != null, "a watched print in the inventory");
		helper.assertValueEqual(photo.id(), picture.id(), "that picture");
		helper.assertValueEqual(data.count(player.getUUID(), OVERWORLD), 0, "taken off the list");
		helper.assertValueEqual(run(helper, player, "filmcamera watched give"), 0, "nothing left to give");
		helper.succeed();
	}

	@ModGameTest
	public void listCountsTheirPictures(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WatchedData data = WatchedData.get(helper.getLevel().getServer());
		data.add(player.getUUID(), picture(helper, 100));
		data.add(player.getUUID(), new Picture(UUID.randomUUID(), 0, "minecraft:the_nether", 0, 64, 0));
		helper.assertValueEqual(run(helper, player, "filmcamera watched list"), 2, "two waiting");
		helper.succeed();
	}

	/** A mock player's game can't take pictures: take says so and asks for nothing. */
	@ModGameTest
	public void takeFailsForAGameThatCantTakeOne(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertValueEqual(run(helper, player, "filmcamera watched take"), 0, "refused");
		helper.succeed();
	}
}
