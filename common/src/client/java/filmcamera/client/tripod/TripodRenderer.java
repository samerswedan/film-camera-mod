package filmcamera.client.tripod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

import filmcamera.block.TripodBlockEntity;

/**
 * Draws the camera on a tripod's head, its 3D model pointing where the tripod aims. Not drawn for the tripod you are
 * looking through: your eye is inside it.
 */
public final class TripodRenderer implements BlockEntityRenderer<TripodBlockEntity, TripodRenderer.State> {
	/** The camera model's body is 5 px tall, so its middle sits this far above the head. */
	private static final float BODY_HALF_HEIGHT = 2.5F / 16;
	/** The model's body middle, measured from the model's centre (its 16 px box starts at -0.5). */
	private static final float MODEL_BODY_MIDDLE = 2.5F / 16 - 0.5F;

	public static final class State extends BlockEntityRenderState {
		public final ItemStackRenderState camera = new ItemStackRenderState();
		public float yaw;
		public float pitch;
	}

	private final ItemModelResolver itemModelResolver;

	public TripodRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TripodBlockEntity tripod, State state, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(tripod, state, partialTicks, cameraPosition, breakProgress);
		state.yaw = tripod.yaw();
		state.pitch = tripod.pitch();
		TripodView.Pose pose = TripodView.pose();
		boolean lookingThroughThis = pose != null && pose.pos().equals(TripodView.lensPosition(tripod.getBlockPos()));
		if (lookingThroughThis || !tripod.hasCamera()) {
			state.camera.clear();
			return;
		}
		// No display context's transform: the bare 3D model (the item definition's fallback), placed by hand below.
		itemModelResolver.updateForTopItem(state.camera, tripod.camera(), ItemDisplayContext.NONE, tripod.getLevel(), null,
			(int) tripod.getBlockPos().asLong());
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.camera.isEmpty()) {
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0.5F, (float) TripodBlockEntity.HEAD_HEIGHT - 0.06F + BODY_HALF_HEIGHT, 0.5F);
		// The model's lens faces north (-Z); turn it to the tripod's yaw (0 = south), then tip it to its pitch.
		poseStack.rotateDegrees(Axis.YP, 180.0F - state.yaw);
		poseStack.rotateDegrees(Axis.XP, -state.pitch);
		poseStack.translate(0.0F, -MODEL_BODY_MIDDLE, 0.0F);
		state.camera.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poseStack.popPose();
	}
}
