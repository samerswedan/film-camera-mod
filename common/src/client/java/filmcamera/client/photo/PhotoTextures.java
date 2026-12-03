package filmcamera.client.photo;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;


import filmcamera.FilmCamera;
import filmcamera.net.ModPayloads.PhotoChunkPayload;
import filmcamera.net.ModPayloads.PhotoMissingPayload;
import filmcamera.net.ModPayloads.PhotoRequestPayload;
import filmcamera.photo.PaperMount;
import filmcamera.photo.PrintFade;
import filmcamera.photo.SeenPhotos;
import filmcamera.photo.cache.PhotoCache;
import filmcamera.platform.Platform;
import filmcamera.client.platform.ClientPlatform;

/** Turns downloaded photos into GPU textures. Everything here runs on the render thread. */
public final class PhotoTextures {
	public static final Identifier PLACEHOLDER = FilmCamera.id("textures/misc/photo_placeholder.png");
	/** The worn print paper a held print is drawn on. */
	public static final Identifier PRINT_PAPER = FilmCamera.id("textures/misc/photo_print.png");

	private static final PhotoCache CACHE = new PhotoCache();
	private static final Map<UUID, Identifier> LOADED = new HashMap<>();
	private static final Map<UUID, Identifier> NEGATIVES = new HashMap<>();
	private static final Map<UUID, DynamicTexture> TEXTURES = new HashMap<>();
	private static final Map<UUID, Fade> FADING = new HashMap<>();
	/** Photos laid on their paper, for item frames. */
	private static final Map<UUID, Identifier> ON_PAPER = new HashMap<>();
	private static final Map<UUID, DynamicTexture> ON_PAPER_TEXTURES = new HashMap<>();
	private static int[] paperPixels;
	private static int paperSize;
	/** The colour of unexposed print paper, ARGB. */
	private static final int PAPER = 0xFFF4F0E5;
	private static final long FADE_STEP_MILLIS = 33;
	private static SeenPhotos seen;
	/** Set on the network thread when the player leaves a world; see {@link #register()}. */
	private static final AtomicBoolean CLEAR_PENDING = new AtomicBoolean();

	/** A print developing in: its finished pixels, and when it started. */
	private record Fade(int[] photo, long start, long[] lastStep) {
	}

	private PhotoTextures() {
	}

	public static void register() {
		ClientPlatform.get().receive(PhotoChunkPayload.TYPE,
			p -> CACHE.onChunk(p.id(), p.index(), p.total(), p.totalBytes(), p.data()));
		ClientPlatform.get().receive(PhotoMissingPayload.TYPE, p -> CACHE.onMissing(p.id()));
		// Disconnect fires on the network thread, and textures may only be freed on the render thread. A task queued
		// for the render thread can be lost (Minecraft.disconnect drops all pending tasks as it closes the connection),
		// so disconnect only raises a flag, and the render thread clears on its next tick or photo lookup.
		ClientPlatform.get().onDisconnect(() -> CLEAR_PENDING.set(true));
		ClientPlatform.get().onClientTickEnd(client -> clearIfLeft());
	}

	/** Clears everything if the player has left a world since the last look. Render thread only. */
	private static void clearIfLeft() {
		if (CLEAR_PENDING.getAndSet(false)) {
			clear();
		}
	}

	/**
	 * The texture for a photo, or the blank-paper placeholder until it has arrived. Asks the server if needed.
	 * The first time a print is looked at it develops in over a few seconds.
	 */
	public static Identifier get(UUID id) {
		Identifier location = resolve(id);
		DynamicTexture texture = TEXTURES.get(id);
		if (texture != null) {
			developIn(id, texture);
		}
		return location;
	}

	/**
	 * The photo laid on its print paper, with the paper showing round it as on a held print: what an item frame
	 * shows. Blank paper until the photo has arrived. Counts as looking at the print, like {@link #get}.
	 */
	public static Identifier onPaper(UUID id) {
		Identifier photo = get(id);
		if (photo.equals(PLACEHOLDER)) {
			return PRINT_PAPER;
		}
		Identifier mounted = ON_PAPER.get(id);
		if (mounted != null) {
			return mounted;
		}
		DynamicTexture texture = TEXTURES.get(id);
		NativeImage image = texture == null ? null : texture.getPixels();
		if (image == null || image.getWidth() != image.getHeight() || !loadPaper()) {
			return photo;
		}
		int size = PaperMount.size(image.getWidth());
		NativeImage mountedImage = new NativeImage(size, size, false);
		write(PaperMount.mount(pixels(image), image.getWidth(), paperPixels, paperSize), mountedImage);
		mounted = FilmCamera.id("photo_on_paper/" + id);
		DynamicTexture mountedTexture = new DynamicTexture(() -> "filmcamera photo on paper " + id, mountedImage);
		Minecraft.getInstance().getTextureManager().register(mounted, mountedTexture);
		ON_PAPER.put(id, mounted);
		ON_PAPER_TEXTURES.put(id, mountedTexture);
		return mounted;
	}

	/** Copies a developing photo onto its mounted print, so a framed print develops in too. */
	private static void refreshOnPaper(UUID id, NativeImage photo) {
		DynamicTexture mounted = ON_PAPER_TEXTURES.get(id);
		NativeImage image = mounted == null ? null : mounted.getPixels();
		if (image == null) {
			return;
		}
		int[] pixels = pixels(image);
		PaperMount.copyPhoto(pixels(photo), photo.getWidth(), pixels);
		write(pixels, image);
		mounted.upload();
	}

	private static boolean loadPaper() {
		if (paperPixels != null) {
			return true;
		}
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(PRINT_PAPER);
				NativeImage paper = NativeImage.read(in)) {
			paperSize = paper.getWidth();
			paperPixels = pixels(paper);
			return true;
		} catch (IOException e) {
			FilmCamera.LOGGER.warn("Couldn't read the print paper texture", e);
			return false;
		}
	}

	private static int[] pixels(NativeImage image) {
		int[] pixels = new int[image.getWidth() * image.getHeight()];
		for (int y = 0, i = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++, i++) {
				pixels[i] = image.getPixel(x, y);
			}
		}
		return pixels;
	}

	private static void write(int[] pixels, NativeImage image) {
		for (int y = 0, i = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++, i++) {
				image.setPixel(x, y, pixels[i]);
			}
		}
	}

	/** Like {@link #get} but doesn't count as looking at the print, so it won't start developing in. */
	public static Identifier peek(UUID id) {
		return resolve(id);
	}

	private static Identifier resolve(UUID id) {
		clearIfLeft();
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
				if (CACHE.shouldRequest(id) && ClientPlatform.get().canSend(PhotoRequestPayload.TYPE)) {
					ClientPlatform.get().sendToServer(new PhotoRequestPayload(id));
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
				DynamicTexture texture = new DynamicTexture(() -> "filmcamera photo " + id, image);
				Minecraft.getInstance().getTextureManager().register(location, texture);
				TEXTURES.put(id, texture);
			} catch (IOException e) {
				FilmCamera.LOGGER.warn("Photo {} arrived but couldn't be read", id, e);
				location = PLACEHOLDER;
			}
		}
		LOADED.put(id, location);
		return location;
	}

	private static void developIn(UUID id, DynamicTexture texture) {
		Fade fade = FADING.get(id);
		long now = System.currentTimeMillis();
		NativeImage image = texture.getPixels();
		if (fade == null) {
			if (seenPhotos().isSeen(id) || image == null) {
				return;
			}
			int[] photo = new int[image.getWidth() * image.getHeight()];
			for (int y = 0, i = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++, i++) {
					photo[i] = image.getPixel(x, y);
				}
			}
			fade = new Fade(photo, now, new long[] {0L});
			FADING.put(id, fade);
		}
		double t = PrintFade.progress(fade.start(), now);
		if (t < 1 && now - fade.lastStep()[0] < FADE_STEP_MILLIS) {
			return;
		}
		fade.lastStep()[0] = now;
		for (int y = 0, i = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++, i++) {
				image.setPixel(x, y, PrintFade.blend(fade.photo()[i], PAPER, t));
			}
		}
		texture.upload();
		refreshOnPaper(id, image);
		if (t >= 1) {
			FADING.remove(id);
			seenPhotos().markSeen(id);
		}
	}

	private static SeenPhotos seenPhotos() {
		if (seen == null) {
			seen = new SeenPhotos(Platform.get().configDir().resolve("filmcamera-seen-photos.txt"));
		}
		return seen;
	}

	/**
	 * The photo as a film negative (colors inverted), for the darkroom's frame strip. Falls back to the
	 * placeholder until the photo has arrived.
	 */
	public static Identifier negative(UUID id) {
		clearIfLeft();
		Identifier negative = NEGATIVES.get(id);
		if (negative != null) {
			return negative;
		}
		if (resolve(id).equals(PLACEHOLDER)) {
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
		clearIfLeft();
		return CACHE.state(id);
	}

	public static void clear() {
		for (Map<UUID, Identifier> map : List.of(LOADED, NEGATIVES, ON_PAPER)) {
			for (Identifier location : map.values()) {
				if (!location.equals(PLACEHOLDER)) {
					Minecraft.getInstance().getTextureManager().release(location);
				}
			}
			map.clear();
		}
		TEXTURES.clear();
		ON_PAPER_TEXTURES.clear();
		paperPixels = null;
		FADING.clear();
		CACHE.clear();
	}
}
