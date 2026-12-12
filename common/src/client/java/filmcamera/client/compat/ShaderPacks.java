package filmcamera.client.compat;

import java.lang.reflect.Method;

import filmcamera.FilmCamera;

/**
 * Whether a shader pack is in use, through Iris's public API (Oculus, its NeoForge port, has the same one), looked up by
 * name so neither is needed to build or run. Shader packs compare each frame with the one before (motion blur,
 * anti-aliasing), so a hidden picture needs extra draws with one on: see ShotCapture.renderHidden.
 */
public final class ShaderPacks {
	private static final String API = "net.irisshaders.iris.api.v0.IrisApi";
	private static Object api;
	private static Method inUse;
	private static boolean looked;

	private ShaderPacks() {
	}

	public static boolean inUse() {
		if (!looked) {
			looked = true;
			try {
				Class<?> type = Class.forName(API);
				api = type.getMethod("getInstance").invoke(null);
				inUse = type.getMethod("isShaderPackInUse");
			} catch (ReflectiveOperationException | LinkageError e) {
				api = null; // no Iris or Oculus
			}
		}
		if (api == null) {
			return false;
		}
		try {
			return (Boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			FilmCamera.LOGGER.debug("Couldn't ask Iris whether a shader pack is in use", e);
			return false;
		}
	}
}
