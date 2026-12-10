package filmcamera.watched;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Picks where a watched picture is taken from: a spot behind or beside the player, where someone could stand
 * unseen, with a clear view of them. The geometry runs against a small {@link World}, so it can be tested without
 * a level.
 */
public final class Viewpoints {
	static final int CANDIDATES = 30;
	static final double MIN_DISTANCE = 8;
	static final double MAX_DISTANCE = 24;
	/** Half the cone round the look direction that is left out: the player would see anyone standing there. */
	static final double HALF_CONE_DEGREES = 50;
	static final double EYE_HEIGHT = 1.62;
	static final double CHEST_HEIGHT = 1.0;
	/** How far above and below the player's feet a spot's floor is looked for. */
	static final int UP = 3, DOWN = 4;
	static final int BEST = 3;
	/** The least light at the player's head for a picture: in the dark it would show nothing. Not asked where the
	 * dimension glows on its own. */
	public static final int MIN_LIGHT = 7;

	/** What the picker needs to know about the world. */
	public interface World {
		/** Nothing a body would bump into, and no fluid: where a watcher's feet can be (grass and flowers count). */
		boolean isAir(BlockPos pos);

		/** Nothing at all, not even a plant or a cobweb: where the camera can be. */
		boolean isClear(BlockPos pos);

		/** The light there, sky (as darkened by the time of day) or block, whichever is brighter. */
		int light(BlockPos pos);

		/** Glass, stained or tinted, as a block or a pane: what a window is made of. */
		default boolean isGlass(BlockPos pos) {
			return false;
		}

		/** Open to the sky, nothing above it. */
		default boolean canSeeSky(BlockPos pos) {
			return true;
		}

		/** The dimension glows on its own (the Nether, the End), so its dark still shows something. */
		default boolean ambientLit() {
			return false;
		}

		/** A block someone could stand on. */
		boolean isSolidFloor(BlockPos pos);

		boolean isLoaded(BlockPos pos);

		/** Nothing in the way between the two points, plants included. */
		boolean clearLine(Vec3 from, Vec3 to);

		int skyLight(BlockPos pos);

		/** Leaves somewhere a few blocks above. */
		boolean underLeaves(BlockPos pos);
	}

	/** The loaders' shared tags for glass: plain, stained and tinted glass, and their panes. */
	private static final TagKey<Block> GLASS_BLOCKS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "glass_blocks"));
	private static final TagKey<Block> GLASS_PANES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "glass_panes"));

	private record Candidate(Vec3 eye, double score) {
	}

	private Viewpoints() {
	}

	/**
	 * @param playerYaw the player's yaw in degrees, as Minecraft has it (0 looks south, +z)
	 * @return the camera's position (the eye of someone standing at the spot), or empty if no spot will do
	 */
	public static Optional<Vec3> pick(World world, Vec3 playerFeet, float playerYaw, RandomSource random) {
		double yaw = Math.toRadians(playerYaw);
		double lookAngle = Math.atan2(Math.cos(yaw), -Math.sin(yaw)); // atan2(z, x) of the look direction
		Vec3 head = playerFeet.add(0, EYE_HEIGHT, 0);
		Vec3 chest = playerFeet.add(0, CHEST_HEIGHT, 0);
		int feetY = BlockPos.containing(playerFeet).getY();
		if (!litEnough(world, head)) {
			return Optional.empty();
		}

		List<Candidate> valid = new ArrayList<>();
		for (int i = 0; i < CANDIDATES; i++) {
			double away = Math.toRadians(HALF_CONE_DEGREES + random.nextDouble() * (360 - 2 * HALF_CONE_DEGREES));
			double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
			double x = playerFeet.x + Math.cos(lookAngle + away) * distance;
			double z = playerFeet.z + Math.sin(lookAngle + away) * distance;
			standingAt(world, x, z, feetY).ifPresent(feet -> {
				Vec3 eye = new Vec3(x, feet.getY() + EYE_HEIGHT, z);
				if (world.clearLine(eye, head) && world.clearLine(eye, chest)) {
					valid.add(new Candidate(eye, score(world, feet, feetY)));
				}
			});
		}
		if (valid.isEmpty()) {
			return Optional.empty();
		}
		valid.sort(Comparator.comparingDouble(Candidate::score).reversed());
		return Optional.of(valid.get(random.nextInt(Math.min(BEST, valid.size()))).eye());
	}

	/** Enough light at the player's head for a picture: always where the dimension glows on its own. */
	static boolean litEnough(World world, Vec3 head) {
		return world.ambientLit() || world.light(BlockPos.containing(head)) >= MIN_LIGHT;
	}

	/** The highest place in the column near the player's height where someone could stand, as their feet block. */
	private static Optional<BlockPos> standingAt(World world, double x, double z, int playerFeetY) {
		for (int y = playerFeetY + UP; y >= playerFeetY - DOWN; y--) {
			BlockPos feet = BlockPos.containing(x, y, z);
			if (!world.isLoaded(feet)) {
				return Optional.empty();
			}
			if (world.isAir(feet) && world.isClear(feet.above()) && world.isSolidFloor(feet.below())) {
				return Optional.of(feet);
			}
		}
		return Optional.empty();
	}

	/** Higher for shade, for leaves overhead, and for standing a little above the player. */
	private static double score(World world, BlockPos feet, int playerFeetY) {
		BlockPos eye = feet.above();
		double shade = (15 - world.skyLight(eye)) / 15.0;
		double leaves = world.underLeaves(eye) ? 1 : 0;
		double height = Math.max(0, Math.min(UP, feet.getY() - playerFeetY)) / (double) UP;
		return shade + leaves + height;
	}

	/** The picker's view of a real level: block outlines (plants too) for the line of sight, fluids ignored. */
	public static World of(ServerLevel level) {
		return new World() {
			@Override
			public boolean isAir(BlockPos pos) {
				BlockState state = level.getBlockState(pos);
				return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
			}

			@Override
			public boolean isClear(BlockPos pos) {
				BlockState state = level.getBlockState(pos);
				return state.getShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
			}

			@Override
			public int light(BlockPos pos) {
				return level.getMaxLocalRawBrightness(pos);
			}

			@Override
			public boolean isGlass(BlockPos pos) {
				BlockState state = level.getBlockState(pos);
				return state.is(GLASS_BLOCKS) || state.is(GLASS_PANES);
			}

			/**
			 * Nothing above that blocks movement (leaves aside): the heightmap, which follows block changes at once and
			 * counts glass as a roof, where the level's own canSeeSky is full sky light, which glass lets through.
			 */
			@Override
			public boolean canSeeSky(BlockPos pos) {
				return pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
			}

			@Override
			public boolean ambientLit() {
				return level.dimensionType().ambientLight() > 0;
			}

			@Override
			public boolean isSolidFloor(BlockPos pos) {
				return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
			}

			@Override
			public boolean isLoaded(BlockPos pos) {
				return level.isLoaded(pos) && level.hasChunkAt(pos);
			}

			@Override
			public boolean clearLine(Vec3 from, Vec3 to) {
				return level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
					CollisionContext.empty())).getType() == HitResult.Type.MISS;
			}

			@Override
			public int skyLight(BlockPos pos) {
				return level.getBrightness(LightLayer.SKY, pos);
			}

			@Override
			public boolean underLeaves(BlockPos pos) {
				for (int up = 1; up <= 6; up++) {
					if (level.getBlockState(pos.above(up)).is(BlockTags.LEAVES)) {
						return true;
					}
				}
				return false;
			}
		};
	}
}
