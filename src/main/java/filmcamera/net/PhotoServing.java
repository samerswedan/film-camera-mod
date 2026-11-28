package filmcamera.net;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import filmcamera.net.ModPayloads.PhotoChunkPayload;
import filmcamera.net.ModPayloads.PhotoMissingPayload;
import filmcamera.net.ModPayloads.PhotoRequestPayload;
import filmcamera.photo.ServerPhotos;

/**
 * Sends developed photos to clients that ask for them, a few chunks per player per tick so a wall of
 * photos trickles in instead of flooding the connection. Undeveloped or unknown ids are always "missing".
 */
public final class PhotoServing {
	public static final int CHUNKS_PER_TICK = 4;
	/** Photos one player can have queued at once; extra requests are dropped and the client asks again later. */
	public static final int MAX_IN_FLIGHT = 64;

	private static final SendQueue<PhotoChunkPayload> QUEUE = new SendQueue<>(CHUNKS_PER_TICK);
	private static final Map<UUID, Set<UUID>> IN_FLIGHT = new HashMap<>();

	private PhotoServing() {
	}

	public static void register() {
		ServerPlayNetworking.registerGlobalReceiver(PhotoRequestPayload.TYPE, (payload, ctx) -> request(ctx.player(), payload.id()));
		ServerTickEvents.END_SERVER_TICK.register(PhotoServing::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	static void request(ServerPlayer player, UUID photo) {
		Set<UUID> inFlight = IN_FLIGHT.computeIfAbsent(player.getUUID(), p -> new HashSet<>());
		if (inFlight.contains(photo) || inFlight.size() >= MAX_IN_FLIGHT) {
			return;
		}
		Optional<byte[]> png = ServerPhotos.get(player.level().getServer()).developedPng(photo);
		if (png.isEmpty() || png.get().length > Chunks.MAX_PHOTO_BYTES) {
			ServerPlayNetworking.send(player, new PhotoMissingPayload(photo));
			return;
		}
		byte[] bytes = png.get();
		List<byte[]> parts = Chunks.split(bytes, Chunks.CHUNK_SIZE);
		for (int i = 0; i < parts.size(); i++) {
			QUEUE.enqueue(player.getUUID(), new PhotoChunkPayload(photo, i, parts.size(), bytes.length, parts.get(i)));
		}
		inFlight.add(photo);
	}

	private static void tick(MinecraftServer server) {
		for (UUID playerId : QUEUE.playersWithWork()) {
			ServerPlayer player = server.getPlayerList().getPlayer(playerId);
			if (player == null) {
				forget(playerId);
				continue;
			}
			for (PhotoChunkPayload chunk : QUEUE.drain(playerId)) {
				ServerPlayNetworking.send(player, chunk);
				if (chunk.index() == chunk.total() - 1) {
					Set<UUID> inFlight = IN_FLIGHT.get(playerId);
					if (inFlight != null) {
						inFlight.remove(chunk.id());
					}
				}
			}
		}
	}

	private static void forget(UUID player) {
		QUEUE.clear(player);
		IN_FLIGHT.remove(player);
	}
}
