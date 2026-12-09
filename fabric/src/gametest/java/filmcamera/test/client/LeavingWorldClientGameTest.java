package filmcamera.test.client;

import java.util.UUID;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import filmcamera.client.photo.PhotoTextures;
import filmcamera.photo.cache.PhotoCache;

/**
 * Leaving a world forgets its photos: what was downloaded or found missing there is not carried into the next world,
 * and its textures are freed.
 */
public class LeavingWorldClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		UUID id = UUID.randomUUID();
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			ctx.runOnClient(mc -> PhotoTextures.get(id));
			ctx.waitFor(mc -> PhotoTextures.state(id) == PhotoCache.State.MISSING, 100);
		}

		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			ctx.waitTicks(5);
			PhotoCache.State state = ctx.computeOnClient(mc -> PhotoTextures.state(id));
			if (state != PhotoCache.State.NONE) {
				throw new AssertionError("Check failed: a new world forgets the last world's photos, but the photo is " + state);
			}
		}
	}
}
