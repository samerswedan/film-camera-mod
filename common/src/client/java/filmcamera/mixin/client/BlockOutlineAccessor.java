package filmcamera.mixin.client;

import net.minecraft.client.renderer.GameRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Whether the world is drawn with the outline of the block the player is looking at: a hidden frame (a watched picture
 * or a self-timer's) is drawn without it and the setting put back after (see ShotCapture).
 */
@Mixin(GameRenderer.class)
public interface BlockOutlineAccessor {
	@Accessor("renderBlockOutline")
	boolean filmcamera$renderBlockOutline();

	@Invoker("shouldRenderBlockOutline")
	boolean filmcamera$shouldRenderBlockOutline();
}
