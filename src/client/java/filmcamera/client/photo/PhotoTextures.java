package filmcamera.client.photo;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import filmcamera.FilmCamera;
import filmcamera.net.ModPayloads.PhotoChunkPayload;
import filmcamera.net.ModPayloads.PhotoMissingPayload;
import filmcamera.net.ModPayloads.PhotoRequestPayload;
import filmcamera.photo.cache.PhotoCache;

/** Turns downloaded photos into GPU textures. Everything here runs on the render thread. */
public final class PhotoTextures {
	public static final Identifier PLACEHOLDER = FilmCamera.id("textures/misc/photo_placeholder.png");

	private static final PhotoCache CACHE = new PhotoCache();
	private static final Map<UUID, Identifier> LOADED = new HashMap<>();
	private static final Map<UUID, Identifier> NEGATIVES = new HashMap<>();

	private PhotoTextures() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PhotoChunkPayload.TYPE,
			(p, ctx) -> CACHE.onChunk(p.id(), p.index(), p.total(), p.totalBytes(), p.data()));
		ClientPlayNetworking.registerGlobalReceiver(PhotoMissingPayload.TYPE, (p, ctx) -> CACHE.onMissing(p.id()));
		// Disconnect fires on the network thread; textures may only be freed on the render thread.
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PhotoTextures::clear));
	}

	/** The texture for a photo, or the blank-paper placeholder until it has arrived. Asks the server if needed. */
	public static Identifier get(UUID id) {
		Identifier loaded = LOADED.get(id);
		if (loaded != null) {
			return loaded;
		}
		switch (CACHE.state(id)) {
			case READY -> {
				return upload(id);
			}
			case MISSING -> {
				return PLACEHOLDER;
			}
			default -> {
				if (CACHE.shouldRequest(id) && ClientPlayNetworking.canSend(PhotoRequestPayload.TYPE)) {
					ClientPlayNetworking.send(new PhotoRequestPayload(id));
				}
				return PLACEHOLDER;
			}
		}
	}

	private static Identifier upload(UUID id) {
		Optional<byte[]> png = CACHE.png(id);
		Identifier location = PLACEHOLDER;
		if (png.isPresent()) {
			try {
				NativeImage image = NativeImage.read(png.get());
				location = FilmCamera.id("photo/" + id);
				Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(() -> "filmcamera photo " + id, image));
			} catch (IOException e) {
				FilmCamera.LOGGER.warn("Photo {} arrived but couldn't be read", id, e);
				location = PLACEHOLDER;
			}
		}
		LOADED.put(id, location);
		return location;
	}

	/**
	 * The photo as a film negative (colors inverted), for the darkroom's frame strip. Falls back to the
	 * placeholder until the photo has arrived.
	 */
	public static Identifier negative(UUID id) {
		Identifier negative = NEGATIVES.get(id);
		if (negative != null) {
			return negative;
		}
		if (get(id).equals(PLACEHOLDER)) {
			return PLACEHOLDER;
		}
		Identifier location = PLACEHOLDER;
		try {
			NativeImage image = NativeImage.read(CACHE.png(id).orElseThrow());
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					image.setPixel(x, y, image.getPixel(x, y) ^ 0x00FFFFFF);
				}
			}
			location = FilmCamera.id("photo_negative/" + id);
			Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(() -> "filmcamera negative " + id, image));
		} catch (IOException | RuntimeException e) {
			FilmCamera.LOGGER.warn("Couldn't make a negative of photo {}", id, e);
		}
		NEGATIVES.put(id, location);
		return location;
	}

	/** Where this photo's download stands. Does not start a request. */
	public static PhotoCache.State state(UUID id) {
		return CACHE.state(id);
	}

	public static void clear() {
		for (Map<UUID, Identifier> map : List.of(LOADED, NEGATIVES)) {
			for (Identifier location : map.values()) {
				if (!location.equals(PLACEHOLDER)) {
					Minecraft.getInstance().getTextureManager().release(location);
				}
			}
			map.clear();
		}
		CACHE.clear();
	}
}
