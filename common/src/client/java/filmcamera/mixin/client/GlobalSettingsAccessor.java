package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;

/**
 * The shaders' global settings, which include the camera's position: a self-timer's frame is drawn from the tripod, so
 * they are set for it before and put back after (see ShotCapture).
 */
@Mixin(GameRenderer.class)
public interface GlobalSettingsAccessor {
	@Accessor("globalSettingsUniform")
	GlobalSettingsUniform filmcamera$globalSettings();
}
