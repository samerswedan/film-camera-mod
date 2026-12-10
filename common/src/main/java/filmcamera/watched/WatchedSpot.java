package filmcamera.watched;

import net.minecraft.world.phys.Vec3;

/** Where a watched picture is taken from, and whether that is outside a window looking in. */
public record WatchedSpot(Vec3 pos, boolean window) {
}
