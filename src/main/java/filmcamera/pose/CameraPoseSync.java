package filmcamera.pose;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;


import filmcamera.item.CameraItem;
import filmcamera.net.ModPayloads.CameraPosePayload;
import filmcamera.net.ModPayloads.CameraRaisedPayload;
import filmcamera.platform.Platform;

/**
 * Lets other players see who has a camera up to their eye. A client says when it raises or lowers its
 * camera; the server keeps that only while the player really holds a camera and tells everyone tracking them.
 */
public final class CameraPoseSync {
	private static final Set<UUID> RAISED = new HashSet<>();

	private CameraPoseSync() {
	}

	public static void register() {
		Platform.get().receive(CameraRaisedPayload.TYPE, (payload, sender) -> set(sender, payload.raised()));
		Platform.get().onStartTracking((entity, viewer) -> {
			if (entity instanceof ServerPlayer player && RAISED.contains(player.getUUID())) {
				Platform.get().send(viewer, new CameraPosePayload(player.getId(), true));
			}
		});
		Platform.get().onServerTickEnd(CameraPoseSync::tick);
		Platform.get().onPlayerLeft(left -> RAISED.remove(left.getUUID()));
	}

	public static boolean isRaised(ServerPlayer player) {
		return RAISED.contains(player.getUUID());
	}

	static void set(ServerPlayer player, boolean raised) {
		boolean allowed = raised && player.getMainHandItem().getItem() instanceof CameraItem;
		boolean changed = allowed ? RAISED.add(player.getUUID()) : RAISED.remove(player.getUUID());
		if (changed) {
			for (ServerPlayer viewer : Platform.get().tracking(player)) {
				Platform.get().send(viewer, new CameraPosePayload(player.getId(), allowed));
			}
		}
	}

	/** Drops the pose of anyone who put the camera away without saying so. */
	private static void tick(MinecraftServer server) {
		if (RAISED.isEmpty()) {
			return;
		}
		for (UUID id : List.copyOf(RAISED)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) {
				RAISED.remove(id);
			} else if (!(player.getMainHandItem().getItem() instanceof CameraItem)) {
				set(player, false);
			}
		}
	}
}
