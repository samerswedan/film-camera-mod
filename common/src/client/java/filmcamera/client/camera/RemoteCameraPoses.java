package filmcamera.client.camera;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;


import filmcamera.net.ModPayloads.CameraPosePayload;
import filmcamera.client.platform.ClientPlatform;

/** Which players (by entity id) have a camera up to their eye, as told by the server, for the third-person pose. */
public final class RemoteCameraPoses {
	private static final Set<Integer> RAISED = ConcurrentHashMap.newKeySet();

	private RemoteCameraPoses() {
	}

	public static void register() {
		ClientPlatform.get().receive(CameraPosePayload.TYPE, payload -> {
			if (payload.raised()) {
				RAISED.add(payload.entityId());
			} else {
				RAISED.remove(payload.entityId());
			}
		});
		ClientPlatform.get().onDisconnect(() -> RAISED.clear());
	}

	public static boolean isRaised(Entity entity) {
		if (entity == Minecraft.getInstance().player) {
			return CameraInput.STATE.raised;
		}
		return RAISED.contains(entity.getId());
	}
}
