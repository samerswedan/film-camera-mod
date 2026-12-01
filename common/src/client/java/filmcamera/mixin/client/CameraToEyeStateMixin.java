package filmcamera.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;

import filmcamera.client.camera.CameraToEye;

@Mixin(AvatarRenderState.class)
abstract class CameraToEyeStateMixin implements CameraToEye {
	@Unique
	private boolean filmcamera$cameraToEye;

	@Override
	public boolean filmcamera$cameraToEye() {
		return filmcamera$cameraToEye;
	}

	@Override
	public void filmcamera$setCameraToEye(boolean toEye) {
		filmcamera$cameraToEye = toEye;
	}
}
