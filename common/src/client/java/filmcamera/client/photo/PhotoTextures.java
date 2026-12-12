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
import filmcamera.photo.cache.PhotoCache;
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
	/** Prints developing in, each with its own picture so other copies of the photo stay whole. */
	private static final Map<DevelopKey, Developing> DEVELOPING = new HashMap<>();
	/** Photos laid on their paper, for item frames. */
	private static final Map<UUID, Identifier> ON_PAPER = new HashMap<>();
	private static final Map<UUID, DynamicTexture> ON_PAPER_TEXTURES = new HashMap<>();
	/** Print papers read back from their textures, for laying photos on: the ordinary one and the worn one. */
	private static final Map<Identifier, Paper> PAPERS = new HashMap<>();
	/** The colour of unexposed print paper, ARGB. */
	private static final int PAPER = 0xFFF4F0E5;
	/** How often a developing print's picture is re-blended, at most. */
	private static final long FADE_STEP_MILLIS = 33;
	/** A developing picture nobody has drawn for this long is freed (its print was put away mid-fade). */
	private static final long UNUSED_MILLIS = 5000;
	/**
	 * A photo nobody has drawn for this long gives its textures back (up to a megabyte or so each). Its download is kept,
	 * so the next look only has to load it again.
	 */
	private static final long UNSEEN_MILLIS = 120_000;
	/** How much the downloads may take; past it the longest unused are let go, and asked for again when wanted. */
	private static final long MAX_DOWNLOADS_BYTES = 64L * 1024 * 1024;
	/** Photos loaded into textures per tick, so turning to a big wall of them doesn't stop the game for a moment. */
	private static final int LOADS_PER_TICK = 8;
	private static final long SWEEP_MILLIS = 1000;
	/** When each photo with a texture was last drawn. */
	private static final Map<UUID, Long> LAST_DRAWN = new HashMap<>();
	private static int loadsThisTick;
	private static long lastSweep;
	/** Set on the network thread when the player leaves a world; see {@link #register()}. */
	private static final AtomicBoolean CLEAR_PENDING = new AtomicBoolean();

	private record Paper(int[] pixels, int width) {
	}

	/** One developing print: its photo, and the game tick it was first held. */
	private record DevelopKey(UUID id, long since) {
	}

	/**
	 * A developing print's own picture, plain and laid on its paper (made when an item frame first asks), with the
	 * finished photo's pixels to blend from.
	 */
	private static final class Developing {
		final int[] photo;
		final int width;
		final Identifier location;
		final DynamicTexture texture;
		Identifier onPaper;
		DynamicTexture onPaperTexture;
		double shown = -1;
		long lastStep;
		long lastUsed;

		Developing(int[] photo, int width, Identifier location, DynamicTexture texture) {
			this.photo = photo;
			this.width = width;
			this.location = location;
			this.texture = texture;
		}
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
		ClientPlatform.get().onClientTickEnd(client -> {
			clearIfLeft();
			freeUnusedDeveloping();
			loadsThisTick = 0;
			long now = System.currentTimeMillis();
			if (now - lastSweep >= SWEEP_MILLIS) {
				lastSweep = now;
				freeUnseen(UNSEEN_MILLIS);
			}
		});
	}

	/** Clears everything if the player has left a world since the last look. Render thread only. */
	private static void clearIfLeft() {
		if (CLEAR_PENDING.getAndSet(false)) {
			clear();
		}
	}

	/**
	 * The texture for a photo, whole, or the blank-paper placeholder until it has arrived. Asks the server if needed.
	 * A print still developing in is drawn with {@link #developing} instead (see {@code PrintLook}).
	 */
	public static Identifier get(UUID id) {
		return resolve(id);
	}

	/**
	 * The photo laid on its print paper, with the paper showing round it as on a held print: what an item frame
	 * shows. A watched print is laid on worn paper. Blank paper until the photo has arrived.
	 */
	public static Identifier onPaper(UUID id) {
		return onPaper(id, false);
	}

	/**
	 * {@link #onPaper(UUID)}, or for a worn print ({@code worn}) its picture itself, which is the whole sheet already
	 * ({@link WornPrints}).
	 */
	public static Identifier onPaper(UUID id, boolean worn) {
		Identifier photo = get(id);
		if (worn) {
			return photo;
		}
		if (photo.equals(PLACEHOLDER)) {
			return PRINT_PAPER;
		}
		Identifier mounted = ON_PAPER.get(id);
		if (mounted != null) {
			return mounted;
		}
		DynamicTexture texture = TEXTURES.get(id);
		NativeImage image = texture == null ? null : texture.getPixels();
		Paper paper = paper(PRINT_PAPER);
		if (image == null || image.getWidth() != image.getHeight() || paper == null) {
			return photo;
		}
		return mount(id, pixels(image), image.getWidth(), paper.pixels(), paper.width());
	}

	private static Identifier mount(UUID id, int[] photoPixels, int photoSize, int[] paper, int paperWidth) {
		int size = PaperMount.size(photoSize);
		NativeImage mountedImage = new NativeImage(size, size, false);
		write(PaperMount.mount(photoPixels, photoSize, paper, paperWidth), mountedImage);
		Identifier mounted = FilmCamera.id("photo_on_paper/" + id);
		DynamicTexture mountedTexture = new DynamicTexture(() -> "filmcamera photo on paper " + id, mountedImage);
		Minecraft.getInstance().getTextureManager().register(mounted, mountedTexture);
		ON_PAPER.put(id, mounted);
		ON_PAPER_TEXTURES.put(id, mountedTexture);
		return mounted;
	}

	/**
	 * A print part way through developing in ({@code progress} from 0, blank paper, to 1, the whole photo): its own
	 * picture, so other copies of the photo stay whole. Blank paper until the photo has arrived; once it has, the
	 * fade shows at its current progress. At 1 the picture is freed and the photo's own texture is returned.
	 */
	public static Identifier developing(UUID id, long since, double progress) {
		DevelopKey key = new DevelopKey(id, since);
		if (progress >= 1) {
			release(key);
			return get(id);
		}
		Developing developing = developingPicture(key);
		if (developing == null) {
			return PLACEHOLDER;
		}
		blend(developing, progress);
		return developing.location;
	}

	/** {@link #developing}, laid on its print paper as {@link #onPaper} lays a finished photo: for item frames. */
	public static Identifier developingOnPaper(UUID id, long since, double progress) {
		DevelopKey key = new DevelopKey(id, since);
		if (progress >= 1) {
			release(key);
			return onPaper(id);
		}
		Developing developing = developingPicture(key);
		if (developing == null) {
			return PRINT_PAPER;
		}
		if (developing.onPaper == null) {
			Paper paper = paper(PRINT_PAPER);
			if (developing.photo.length != developing.width * developing.width || paper == null) {
				return developing(id, since, progress);
			}
			int size = PaperMount.size(developing.width);
			NativeImage image = new NativeImage(size, size, false);
			write(PaperMount.mount(developing.photo, developing.width, paper.pixels(), paper.width()), image);
			developing.onPaper = FilmCamera.id("photo_developing_on_paper/" + id + "/" + since);
			developing.onPaperTexture = new DynamicTexture(() -> "filmcamera developing print on paper " + id, image);
			Minecraft.getInstance().getTextureManager().register(developing.onPaper, developing.onPaperTexture);
			developing.shown = -1;   // blend onto the new paper too
		}
		blend(developing, progress);
		return developing.onPaper;
	}

	/** The developing print's picture, made from the finished photo the first time; null until the photo has arrived. */
	private static Developing developingPicture(DevelopKey key) {
		Developing developing = DEVELOPING.get(key);
		if (developing == null) {
			if (resolve(key.id()).equals(PLACEHOLDER)) {
				return null;
			}
			DynamicTexture finished = TEXTURES.get(key.id());
			NativeImage source = finished == null ? null : finished.getPixels();
			if (source == null) {
				return null;
			}
			NativeImage image = new NativeImage(source.getWidth(), source.getHeight(), false);
			image.copyFrom(source);
			Identifier location = FilmCamera.id("photo_developing/" + key.id() + "/" + key.since());
			DynamicTexture texture = new DynamicTexture(() -> "filmcamera developing print " + key.id(), image);
			Minecraft.getInstance().getTextureManager().register(location, texture);
			developing = new Developing(pixels(source), source.getWidth(), location, texture);
			DEVELOPING.put(key, developing);
		}
		developing.lastUsed = System.currentTimeMillis();
		return developing;
	}

	/** Re-blends the developing picture (and its paper copy, if any) when the fade has moved, at most every 33 ms. */
	private static void blend(Developing developing, double progress) {
		long now = System.currentTimeMillis();
		if (progress == developing.shown || developing.shown >= 0 && now - developing.lastStep < FADE_STEP_MILLIS) {
			return;
		}
		developing.shown = progress;
		developing.lastStep = now;
		int[] blended = new int[developing.photo.length];
		for (int i = 0; i < blended.length; i++) {
			blended[i] = PrintFade.blend(developing.photo[i], PAPER, progress);
		}
		NativeImage image = developing.texture.getPixels();
		if (image != null) {
			write(blended, image);
			developing.texture.upload();
		}
		NativeImage mounted = developing.onPaperTexture == null ? null : developing.onPaperTexture.getPixels();
		Paper paper = paper(PRINT_PAPER);
		if (mounted != null && paper != null) {
			int[] pixels = pixels(mounted);
			PaperMount.layPhoto(blended, developing.width, paper.pixels(), paper.width(), pixels);
			write(pixels, mounted);
			developing.onPaperTexture.upload();
		}
	}

	private static void release(DevelopKey key) {
		Developing developing = DEVELOPING.remove(key);
		if (developing != null) {
			release(developing);
		}
	}

	private static void release(Developing developing) {
		Minecraft.getInstance().getTextureManager().release(developing.location);
		if (developing.onPaper != null) {
			Minecraft.getInstance().getTextureManager().release(developing.onPaper);
		}
	}

	/** Frees the pictures of prints nobody has drawn for a while: put away mid-fade, they need not be kept. */
	private static void freeUnusedDeveloping() {
		long now = System.currentTimeMillis();
		DEVELOPING.values().removeIf(developing -> {
			if (now - developing.lastUsed < UNUSED_MILLIS) {
				return false;
			}
			release(developing);
			return true;
		});
	}

	/** Frees the textures of photos not drawn for {@code unseenMillis}, then any downloads past the limit. Render thread only. */
	public static void freeUnseen(long unseenMillis) {
		long now = System.currentTimeMillis();
		LAST_DRAWN.entrySet().removeIf(drawn -> {
			if (now - drawn.getValue() < unseenMillis) {
				return false;
			}
			UUID id = drawn.getKey();
			for (Map<UUID, Identifier> map : List.of(LOADED, NEGATIVES, ON_PAPER)) {
				Identifier location = map.remove(id);
				if (location != null && !location.equals(PLACEHOLDER)) {
					Minecraft.getInstance().getTextureManager().release(location);
				}
			}
			TEXTURES.remove(id);
			ON_PAPER_TEXTURES.remove(id);
			return true;
		});
		CACHE.trim(MAX_DOWNLOADS_BYTES, LOADED::containsKey);
	}

	/** Whether the photo has a texture at the moment. Does not load it. */
	public static boolean isLoaded(UUID id) {
		return LOADED.containsKey(id);
	}

	/** The pixels of a print paper texture, read once; null if it can't be read. */
	private static Paper paper(Identifier texture) {
		Paper known = PAPERS.get(texture);
		if (known != null) {
			return known;
		}
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(texture);
				NativeImage image = NativeImage.read(in)) {
			Paper paper = new Paper(pixels(image), image.getWidth());
			PAPERS.put(texture, paper);
			return paper;
		} catch (IOException e) {
			FilmCamera.LOGGER.warn("Couldn't read the print paper texture {}", texture, e);
			return null;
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
			LAST_DRAWN.put(id, System.currentTimeMillis());
			return loaded;
		}
		switch (CACHE.state(id)) {
			case READY -> {
				if (loadsThisTick >= LOADS_PER_TICK) {
					return PLACEHOLDER;
				}
				loadsThisTick++;
				LAST_DRAWN.put(id, System.currentTimeMillis());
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

	/**
	 * The photo as a film negative (colors inverted), for the darkroom's frame strip. Falls back to the
	 * placeholder until the photo has arrived.
	 */
	public static Identifier negative(UUID id) {
		clearIfLeft();
		Identifier negative = NEGATIVES.get(id);
		if (negative != null) {
			LAST_DRAWN.put(id, System.currentTimeMillis());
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

	/** The photo's PNG as the server sent it, once it has arrived and shows. Does not start a request. */
	public static Optional<byte[]> png(UUID id) {
		clearIfLeft();
		return TEXTURES.containsKey(id) ? CACHE.png(id) : Optional.empty();
	}

	/** Whether {@link #png} has the photo. */
	public static boolean hasArrived(UUID id) {
		clearIfLeft();
		return TEXTURES.containsKey(id);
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
		LAST_DRAWN.clear();
		TEXTURES.clear();
		ON_PAPER_TEXTURES.clear();
		PAPERS.clear();
		for (Developing developing : DEVELOPING.values()) {
			release(developing);
		}
		DEVELOPING.clear();
		CACHE.clear();
	}
}
