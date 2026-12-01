package filmcamera.net;

import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import filmcamera.FilmCamera;
import filmcamera.album.AlbumContents;
import filmcamera.registry.ModCodecs;

/** All custom packets. Registered on both sides at mod init. */
public final class ModPayloads {
	private ModPayloads() {
	}

	/** Client → server: a shot upload is starting. */
	public record ShotBeginPayload(UUID shotId, int totalChunks, int totalBytes) implements CustomPacketPayload {
		public static final Type<ShotBeginPayload> TYPE = new Type<>(FilmCamera.id("shot_begin"));
		public static final StreamCodec<ByteBuf, ShotBeginPayload> CODEC = StreamCodec.composite(
			UUIDUtil.STREAM_CODEC, ShotBeginPayload::shotId,
			ByteBufCodecs.VAR_INT, ShotBeginPayload::totalChunks,
			ByteBufCodecs.VAR_INT, ShotBeginPayload::totalBytes,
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

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(CameraRaisedPayload.TYPE, CameraRaisedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CameraPosePayload.TYPE, CameraPosePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AlbumAddPayload.TYPE, AlbumAddPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AlbumRemovePayload.TYPE, AlbumRemovePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AlbumCaptionPayload.TYPE, AlbumCaptionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AlbumViewPayload.TYPE, AlbumViewPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShotBeginPayload.TYPE, ShotBeginPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShotChunkPayload.TYPE, ShotChunkPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PhotoRequestPayload.TYPE, PhotoRequestPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PhotoChunkPayload.TYPE, PhotoChunkPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PhotoMissingPayload.TYPE, PhotoMissingPayload.CODEC);
	}
}
