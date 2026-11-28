package filmcamera.net;

import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import filmcamera.FilmCamera;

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

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(ShotBeginPayload.TYPE, ShotBeginPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShotChunkPayload.TYPE, ShotChunkPayload.CODEC);
	}
}
