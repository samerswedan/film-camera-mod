package filmcamera.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** Adds one entry to a built-in registry, at whatever moment the loader allows it. */
@FunctionalInterface
public interface Registrar {
	<T, V extends T> V register(Registry<T> registry, ResourceKey<T> key, V value);
}
