package filmcamera.net;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;


import filmcamera.FilmCamera;
import filmcamera.album.AlbumContents;
import filmcamera.registry.ModCodecs;
import filmcamera.platform.Platform;

/** All custom packets. Registered on both sides at mod init. */
public final class ModPayloads {
	private ModPayloads() {
	}

	private static final StreamCodec<ByteBuf, Optional<BlockPos>> OPTIONAL_POS = ByteBufCodecs.optional(BlockPos.STREAM_CODEC);
	/** A flash's lights: one at the camera and a few along the line of sight. */
	private static final StreamCodec<ByteBuf, List<BlockPos>> LIGHTS = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(16));

	/** Client → server: a shot upload is starting, for the camera in hand or (if {@code tripod} is set) on that tripod. */
	public record ShotBeginPayload(UUID shotId, int totalChunks, int totalBytes, Optional<BlockPos> tripod) implements CustomPacketPayload {
		public static final Type<ShotBeginPayload> TYPE = new Type<>(FilmCamera.id("shot_begin"));
		public static final StreamCodec<ByteBuf, ShotBeginPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, ShotBeginPayload::shotId,
			ByteBufCodecs.VAR_INT, ShotBeginPayload::totalChunks,
			ByteBufCodecs.VAR_INT, ShotBeginPayload::totalBytes,
			OPTIONAL_POS, ShotBeginPayload::tripod,
			ShotBeginPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: one piece of a shot's PNG. */
	public record ShotChunkPayload(UUID shotId, int index, byte[] data) implements CustomPacketPayload {
		public static final Type<ShotChunkPayload> TYPE = new Type<>(FilmCamera.id("shot_chunk"));
		public static final StreamCodec<ByteBuf, ShotChunkPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, ShotChunkPayload::shotId,
			ByteBufCodecs.VAR_INT, ShotChunkPayload::index,
			ByteBufCodecs.byteArray(Chunks.CHUNK_SIZE), ShotChunkPayload::data,
			ShotChunkPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: please send this developed photo. */
	public record PhotoRequestPayload(UUID id) implements CustomPacketPayload {
		public static final Type<PhotoRequestPayload> TYPE = new Type<>(FilmCamera.id("photo_request"));
		public static final StreamCodec<ByteBuf, PhotoRequestPayload> CODEC =
			UUIDUtil.STREAM_CODEC.map(PhotoRequestPayload::new, PhotoRequestPayload::id);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: one piece of a developed photo's PNG. */
	public record PhotoChunkPayload(UUID id, int index, int total, int totalBytes, byte[] data) implements CustomPacketPayload {
		public static final Type<PhotoChunkPayload> TYPE = new Type<>(FilmCamera.id("photo_chunk"));
		public static final StreamCodec<ByteBuf, PhotoChunkPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, PhotoChunkPayload::id,
			ByteBufCodecs.VAR_INT, PhotoChunkPayload::index,
			ByteBufCodecs.VAR_INT, PhotoChunkPayload::total,
			ByteBufCodecs.VAR_INT, PhotoChunkPayload::totalBytes,
			ByteBufCodecs.byteArray(Chunks.CHUNK_SIZE), PhotoChunkPayload::data,
			PhotoChunkPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: that photo doesn't exist or isn't developed. */
	public record PhotoMissingPayload(UUID id) implements CustomPacketPayload {
		public static final Type<PhotoMissingPayload> TYPE = new Type<>(FilmCamera.id("photo_missing"));
		public static final StreamCodec<ByteBuf, PhotoMissingPayload> CODEC =
			UUIDUtil.STREAM_CODEC.map(PhotoMissingPayload::new, PhotoMissingPayload::id);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: move the photo in this inventory slot into the held album. */
	public record AlbumAddPayload(int slot) implements CustomPacketPayload {
		public static final Type<AlbumAddPayload> TYPE = new Type<>(FilmCamera.id("album_add"));
		public static final StreamCodec<ByteBuf, AlbumAddPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(AlbumAddPayload::new, AlbumAddPayload::slot);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: take this photo out of the held album. */
	public record AlbumRemovePayload(int index) implements CustomPacketPayload {
		public static final Type<AlbumRemovePayload> TYPE = new Type<>(FilmCamera.id("album_remove"));
		public static final StreamCodec<ByteBuf, AlbumRemovePayload> CODEC =
			ByteBufCodecs.VAR_INT.map(AlbumRemovePayload::new, AlbumRemovePayload::index);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: set a caption in the held album. The server sanitizes it. */
	public record AlbumCaptionPayload(int index, String caption) implements CustomPacketPayload {
		public static final Type<AlbumCaptionPayload> TYPE = new Type<>(FilmCamera.id("album_caption"));
		public static final StreamCodec<ByteBuf, AlbumCaptionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, AlbumCaptionPayload::index,
			ByteBufCodecs.stringUtf8(AlbumContents.MAX_CAPTION * 2), AlbumCaptionPayload::caption,
			AlbumCaptionPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: show this album read-only (it is on a lectern). */
	public record AlbumViewPayload(AlbumContents contents) implements CustomPacketPayload {
		public static final Type<AlbumViewPayload> TYPE = new Type<>(FilmCamera.id("album_view"));
		public static final StreamCodec<ByteBuf, AlbumViewPayload> CODEC =
			ModCodecs.ALBUM_STREAM.map(AlbumViewPayload::new, AlbumViewPayload::contents);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: I raised (true) or lowered (false) my camera. */
	public record CameraRaisedPayload(boolean raised) implements CustomPacketPayload {
		public static final Type<CameraRaisedPayload> TYPE = new Type<>(FilmCamera.id("camera_raised"));
		public static final StreamCodec<ByteBuf, CameraRaisedPayload> CODEC =
			ByteBufCodecs.BOOL.map(CameraRaisedPayload::new, CameraRaisedPayload::raised);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Server → client: the shot just uploaded wasn't taken, so the player isn't left thinking it was. {@code storageFull}:
	 * the world can't keep more photos; otherwise the camera wasn't ready (too soon after the last shot, or too many).
	 */
	public record ShotRefusedPayload(boolean storageFull) implements CustomPacketPayload {
		public static final Type<ShotRefusedPayload> TYPE = new Type<>(FilmCamera.id("shot_refused"));
		public static final StreamCodec<ByteBuf, ShotRefusedPayload> CODEC =
			ByteBufCodecs.BOOL.map(ShotRefusedPayload::new, ShotRefusedPayload::storageFull);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: this player has their camera up (or not), for the third-person pose. */
	public record CameraPosePayload(int entityId, boolean raised) implements CustomPacketPayload {
		public static final Type<CameraPosePayload> TYPE = new Type<>(FilmCamera.id("camera_pose"));
		public static final StreamCodec<ByteBuf, CameraPosePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CameraPosePayload::entityId,
			ByteBufCodecs.BOOL, CameraPosePayload::raised,
			CameraPosePayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Client → server: the camera in this slot of my open menu (named, so a message for a menu that has just closed is
	 * dropped) has that slot highlighted (-1 none, 0 film, 1 flash).
	 */
	public record CameraHighlightPayload(int containerId, int slot, int highlight) implements CustomPacketPayload {
		public static final Type<CameraHighlightPayload> TYPE = new Type<>(FilmCamera.id("camera_highlight"));
		public static final StreamCodec<ByteBuf, CameraHighlightPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CameraHighlightPayload::containerId,
			ByteBufCodecs.VAR_INT, CameraHighlightPayload::slot,
			ByteBufCodecs.VAR_INT, CameraHighlightPayload::highlight,
			CameraHighlightPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: fire the flash of the camera in hand (or on that tripod) for the shot about to be taken. */
	public record FlashPayload(Optional<BlockPos> tripod) implements CustomPacketPayload {
		public static final Type<FlashPayload> TYPE = new Type<>(FilmCamera.id("flash"));
		public static final StreamCodec<ByteBuf, FlashPayload> CODEC = OPTIONAL_POS.map(FlashPayload::new, FlashPayload::tripod);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: the flash's lights are at {@code lights}, or none if it didn't fire. Take the shot once they show. */
	public record FlashLitPayload(List<BlockPos> lights) implements CustomPacketPayload {
		public static final Type<FlashLitPayload> TYPE = new Type<>(FilmCamera.id("flash_lit"));
		public static final StreamCodec<ByteBuf, FlashLitPayload> CODEC = LIGHTS.map(FlashLitPayload::new, FlashLitPayload::lights);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: move the flash of the camera in hand (or on that tripod) to its next mode. */
	public record FlashModePayload(Optional<BlockPos> tripod) implements CustomPacketPayload {
		public static final Type<FlashModePayload> TYPE = new Type<>(FilmCamera.id("flash_mode"));
		public static final StreamCodec<ByteBuf, FlashModePayload> CODEC = OPTIONAL_POS.map(FlashModePayload::new, FlashModePayload::tripod);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: look through the camera on this tripod, starting from its aim and lens. */
	public record TripodViewPayload(BlockPos pos, float yaw, float pitch, int focalMm) implements CustomPacketPayload {
		public static final Type<TripodViewPayload> TYPE = new Type<>(FilmCamera.id("tripod_view"));
		public static final StreamCodec<ByteBuf, TripodViewPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, TripodViewPayload::pos,
			ByteBufCodecs.FLOAT, TripodViewPayload::yaw,
			ByteBufCodecs.FLOAT, TripodViewPayload::pitch,
			ByteBufCodecs.VAR_INT, TripodViewPayload::focalMm,
			TripodViewPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: the tripod I'm looking through now aims here, with this lens. */
	public record TripodAimPayload(BlockPos pos, float yaw, float pitch, int focalMm) implements CustomPacketPayload {
		public static final Type<TripodAimPayload> TYPE = new Type<>(FilmCamera.id("tripod_aim"));
		public static final StreamCodec<ByteBuf, TripodAimPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, TripodAimPayload::pos,
			ByteBufCodecs.FLOAT, TripodAimPayload::yaw,
			ByteBufCodecs.FLOAT, TripodAimPayload::pitch,
			ByteBufCodecs.VAR_INT, TripodAimPayload::focalMm,
			TripodAimPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: start this tripod's self-timer. */
	public record TripodTimerPayload(BlockPos pos) implements CustomPacketPayload {
		public static final Type<TripodTimerPayload> TYPE = new Type<>(FilmCamera.id("tripod_timer"));
		public static final StreamCodec<ByteBuf, TripodTimerPayload> CODEC = BlockPos.STREAM_CODEC.map(TripodTimerPayload::new, TripodTimerPayload::pos);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: I stopped looking through this tripod; someone else may now. */
	public record TripodLeavePayload(BlockPos pos) implements CustomPacketPayload {
		public static final Type<TripodLeavePayload> TYPE = new Type<>(FilmCamera.id("tripod_leave"));
		public static final StreamCodec<ByteBuf, TripodLeavePayload> CODEC = BlockPos.STREAM_CODEC.map(TripodLeavePayload::new, TripodLeavePayload::pos);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: your self-timer ran out. Take one frame from this tripod (once its flash's {@code lights} show). */
	public record TripodFirePayload(BlockPos pos, float yaw, float pitch, int focalMm, List<BlockPos> lights) implements CustomPacketPayload {
		public static final Type<TripodFirePayload> TYPE = new Type<>(FilmCamera.id("tripod_fire"));
		public static final StreamCodec<ByteBuf, TripodFirePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, TripodFirePayload::pos,
			ByteBufCodecs.FLOAT, TripodFirePayload::yaw,
			ByteBufCodecs.FLOAT, TripodFirePayload::pitch,
			ByteBufCodecs.VAR_INT, TripodFirePayload::focalMm,
			LIGHTS, TripodFirePayload::lights,
			TripodFirePayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: take a watched picture from {@code pos}, unseen, and upload it against {@code requestId}. */
	/** Asks for a watched picture from {@code pos}; {@code centred}: aimed straight at the player (a window picture). */
	public record WatchedRequestPayload(UUID requestId, Vec3 pos, boolean centred) implements CustomPacketPayload {
		public static final Type<WatchedRequestPayload> TYPE = new Type<>(FilmCamera.id("watched_request"));
		public static final StreamCodec<ByteBuf, WatchedRequestPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, WatchedRequestPayload::requestId,
			Vec3.STREAM_CODEC, WatchedRequestPayload::pos,
			ByteBufCodecs.BOOL, WatchedRequestPayload::centred,
			WatchedRequestPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: not now (a screen is open or the game is paused); ask again later. */
	/** Client → server: this player has watched pictures turned off in their game; don't ask again this visit. */
	public record WatchedDeclinedPayload(UUID requestId) implements CustomPacketPayload {
		public static final Type<WatchedDeclinedPayload> TYPE = new Type<>(FilmCamera.id("watched_declined"));
		public static final StreamCodec<ByteBuf, WatchedDeclinedPayload> CODEC =
			UUIDUtil.STREAM_CODEC.map(WatchedDeclinedPayload::new, WatchedDeclinedPayload::requestId);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record WatchedBusyPayload(UUID requestId) implements CustomPacketPayload {
		public static final Type<WatchedBusyPayload> TYPE = new Type<>(FilmCamera.id("watched_busy"));
		public static final StreamCodec<ByteBuf, WatchedBusyPayload> CODEC =
			UUIDUtil.STREAM_CODEC.map(WatchedBusyPayload::new, WatchedBusyPayload::requestId);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: a watched picture's upload is starting. Its own assembler, apart from camera shots'. */
	public record WatchedBeginPayload(UUID requestId, int totalChunks, int totalBytes) implements CustomPacketPayload {
		public static final Type<WatchedBeginPayload> TYPE = new Type<>(FilmCamera.id("watched_begin"));
		public static final StreamCodec<ByteBuf, WatchedBeginPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, WatchedBeginPayload::requestId,
			ByteBufCodecs.VAR_INT, WatchedBeginPayload::totalChunks,
			ByteBufCodecs.VAR_INT, WatchedBeginPayload::totalBytes,
			WatchedBeginPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client → server: one piece of a watched picture's PNG. */
	public record WatchedChunkPayload(UUID requestId, int index, byte[] data) implements CustomPacketPayload {
		public static final Type<WatchedChunkPayload> TYPE = new Type<>(FilmCamera.id("watched_chunk"));
		public static final StreamCodec<ByteBuf, WatchedChunkPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, WatchedChunkPayload::requestId,
			ByteBufCodecs.VAR_INT, WatchedChunkPayload::index,
			ByteBufCodecs.byteArray(Chunks.CHUNK_SIZE), WatchedChunkPayload::data,
			WatchedChunkPayload::new
		);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		Platform.get().serverbound(CameraRaisedPayload.TYPE, CameraRaisedPayload.CODEC);
		Platform.get().clientbound(CameraPosePayload.TYPE, CameraPosePayload.CODEC);
		Platform.get().serverbound(AlbumAddPayload.TYPE, AlbumAddPayload.CODEC);
		Platform.get().serverbound(AlbumRemovePayload.TYPE, AlbumRemovePayload.CODEC);
		Platform.get().serverbound(AlbumCaptionPayload.TYPE, AlbumCaptionPayload.CODEC);
		Platform.get().clientbound(AlbumViewPayload.TYPE, AlbumViewPayload.CODEC);
		Platform.get().serverbound(ShotBeginPayload.TYPE, ShotBeginPayload.CODEC);
		Platform.get().clientbound(ShotRefusedPayload.TYPE, ShotRefusedPayload.CODEC);
		Platform.get().serverbound(ShotChunkPayload.TYPE, ShotChunkPayload.CODEC);
		Platform.get().serverbound(PhotoRequestPayload.TYPE, PhotoRequestPayload.CODEC);
		Platform.get().clientbound(PhotoChunkPayload.TYPE, PhotoChunkPayload.CODEC);
		Platform.get().clientbound(PhotoMissingPayload.TYPE, PhotoMissingPayload.CODEC);
		Platform.get().serverbound(FlashPayload.TYPE, FlashPayload.CODEC);
		Platform.get().clientbound(FlashLitPayload.TYPE, FlashLitPayload.CODEC);
		Platform.get().serverbound(FlashModePayload.TYPE, FlashModePayload.CODEC);
		Platform.get().serverbound(CameraHighlightPayload.TYPE, CameraHighlightPayload.CODEC);
		Platform.get().clientbound(TripodViewPayload.TYPE, TripodViewPayload.CODEC);
		Platform.get().serverbound(TripodAimPayload.TYPE, TripodAimPayload.CODEC);
		Platform.get().serverbound(TripodTimerPayload.TYPE, TripodTimerPayload.CODEC);
		Platform.get().serverbound(TripodLeavePayload.TYPE, TripodLeavePayload.CODEC);
		Platform.get().clientbound(TripodFirePayload.TYPE, TripodFirePayload.CODEC);
		Platform.get().clientbound(WatchedRequestPayload.TYPE, WatchedRequestPayload.CODEC);
		Platform.get().serverbound(WatchedBusyPayload.TYPE, WatchedBusyPayload.CODEC);
		Platform.get().serverbound(WatchedDeclinedPayload.TYPE, WatchedDeclinedPayload.CODEC);
		Platform.get().serverbound(WatchedBeginPayload.TYPE, WatchedBeginPayload.CODEC);
		Platform.get().serverbound(WatchedChunkPayload.TYPE, WatchedChunkPayload.CODEC);
	}
}
