package filmcamera.watched;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A small test world for the window picker: a floor at y = 0, a stone room round x, z in -3..3 (walls y 1..3, roof
 * y 4), the player inside with their feet at (0.5, 1, 0.5). Glass and iron bars can be put into the walls.
 */
final class RoomWorld implements Viewpoints.World {
	static final Vec3 FEET = new Vec3(0.5, 1, 0.5);

	final Set<BlockPos> solid = new HashSet<>();
	final Set<BlockPos> glass = new HashSet<>();
	ToIntFunction<BlockPos> light = p -> 15;
	Predicate<BlockPos> loaded = p -> true;

	static RoomWorld room() {
		RoomWorld world = new RoomWorld();
		for (int x = -12; x <= 12; x++) {
			for (int z = -12; z <= 12; z++) {
				world.solid.add(new BlockPos(x, 0, z));
			}
		}
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				if (Math.abs(x) == 3 || Math.abs(z) == 3) {
					for (int y = 1; y <= 3; y++) {
						world.solid.add(new BlockPos(x, y, z));
					}
				}
				world.solid.add(new BlockPos(x, 4, z));
			}
		}
		return world;
	}

	RoomWorld window(BlockPos... at) {
		for (BlockPos pos : at) {
			solid.remove(pos);
			glass.add(pos);
		}
		return this;
	}

	/** Iron bars: see-through in the game, but not glass, so to the picker just something in the way. */
	RoomWorld bars(BlockPos... at) {
		for (BlockPos pos : at) {
			glass.remove(pos);
			solid.add(pos);
		}
		return this;
	}

	RoomWorld noRoof() {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				solid.remove(new BlockPos(x, 4, z));
			}
		}
		return this;
	}

	@Override
	public boolean isAir(BlockPos pos) {
		return !solid.contains(pos) && !glass.contains(pos);
	}

	@Override
	public boolean isClear(BlockPos pos) {
		return isAir(pos);
	}

	@Override
	public boolean isGlass(BlockPos pos) {
		return glass.contains(pos);
	}

	/** Nothing solid or glass anywhere above: glass overhead is a roof, as the real level's heightmap has it. */
	@Override
	public boolean canSeeSky(BlockPos pos) {
		for (int y = pos.getY() + 1; y <= 40; y++) {
			BlockPos above = new BlockPos(pos.getX(), y, pos.getZ());
			if (solid.contains(above) || glass.contains(above)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public int light(BlockPos pos) {
		return light.applyAsInt(pos);
	}

	@Override
	public boolean isSolidFloor(BlockPos pos) {
		return solid.contains(pos);
	}

	@Override
	public boolean isLoaded(BlockPos pos) {
		return loaded.test(pos);
	}

	@Override
	public boolean clearLine(Vec3 from, Vec3 to) {
		Vec3 step = to.subtract(from);
		int steps = (int) Math.ceil(step.length() * 20);
		for (int i = 1; i < steps; i++) {
			if (!isClear(BlockPos.containing(from.add(step.scale((double) i / steps))))) {
				return false;
			}
		}
		return true;
	}

	@Override
	public int skyLight(BlockPos pos) {
		return 15;
	}

	@Override
	public boolean underLeaves(BlockPos pos) {
		return false;
	}
}
