package filmcamera.client.camera;

/** Added to a player's render state: whether to draw their camera at their eye rather than in their hand. */
public interface CameraToEye {
	boolean filmcamera$cameraToEye();

	void filmcamera$setCameraToEye(boolean toEye);
}
