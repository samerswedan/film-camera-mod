package filmcamera.item;

import java.util.Optional;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

import filmcamera.camera.CameraSlot;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;

/** What a camera's tooltip draws as slots, bundle-style: the loaded roll, the flash and the highlighted slot. */
public record CameraTooltip(Optional<FilmRollContents> film, Optional<AttachedFlash> flash, Optional<CameraSlot> highlight)
	implements TooltipComponent {
}
