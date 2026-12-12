package filmcamera.client.camera;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;


import filmcamera.camera.CameraState;
import filmcamera.film.FilmRollContents;
import filmcamera.flash.AttachedFlash;
import filmcamera.item.CameraItem;
import filmcamera.client.platform.ClientPlatform;
import filmcamera.client.platform.HudLayer;

/**
 * What you see with the camera at your eye: only the square the photo will keep, everything around it
 * black, seen through the same glass as the spyglass, in a brass ring (no frame lines or crosshair), with brass parts set into the ring: a turning focal-length barrel, a drum shot counter and the flash's lamp. It fades in as the camera comes up, the screen blinks black
 * when the shutter fires, and the hotbar and status bars are hidden while you look through it.
 */
public final class ViewfinderOverlay {
	private static final int LINE = 0xFFFFFF;
	/** HUD parts that would sit inside the viewfinder. Chat, titles and action-bar messages stay. */
	private static final List<HudLayer> HIDDEN_WHILE_LOOKING = List.of(
		HudLayer.HOTBAR, HudLayer.ARMOR_BAR, HudLayer.HEALTH_BAR,
		HudLayer.FOOD_BAR, HudLayer.AIR_BAR, HudLayer.MOUNT_HEALTH,
		HudLayer.INFO_BAR, HudLayer.EXPERIENCE_LEVEL, HudLayer.INFO_BAR_FOREGROUND,
		HudLayer.HELD_ITEM_TOOLTIP, HudLayer.MOB_EFFECTS, HudLayer.SCOREBOARD);

	private ViewfinderOverlay() {
	}

	public static void register() {
		ClientPlatform.get().wrapHudLayer(HudLayer.CROSSHAIR, crosshair -> (graphics, delta) -> {
			Minecraft client = Minecraft.getInstance();
			double fade = viewfinderFade(client);
			if (fade > 0) {
				draw(graphics, client, fade);
			} else {
				crosshair.draw(graphics, delta);
			}
			double blink = CameraInput.STATE.blinkAlpha(CameraInput.now());
			if (blink > 0) {
				graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), argb(blink, CameraInput.STATE.blinkIsFlash() ? 0xFFFFFF : 0x000000));
			}
		});
		for (HudLayer layer : HIDDEN_WHILE_LOOKING) {
			ClientPlatform.get().wrapHudLayer(layer, element -> (graphics, delta) -> {
				if (viewfinderFade(Minecraft.getInstance()) < 0.5) {
					element.draw(graphics, delta);
				}
			});
		}
	}

	/** 0 = not looking through the camera, 1 = fully at the eye. Comes in over the last part of the raise. */
	public static double viewfinderFade(Minecraft client) {
		if (!client.options.getCameraType().isFirstPerson()) {
			return 0;
		}
		double p = CameraInput.STATE.raiseProgress(CameraInput.now());
		double t = Math.clamp((p - 0.55) / 0.45, 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}

	/** Vanilla's spyglass scope: a 16 px wooden frame around 224 px of faintly tinted glass with a blue rim. */
	private static final Identifier SPYGLASS_SCOPE = Identifier.withDefaultNamespace("textures/misc/spyglass_scope.png");
	private static final int SCOPE_TEXTURE_SIZE = 256;
	private static final int SCOPE_GLASS_FROM = 16;
	private static final int SCOPE_GLASS_SIZE = 224;

	// The camera's brass, light to dark (as in tools/textures/camera_icon.py).
	private static final int BRASS_LIGHT = 0xFDF55F;
	private static final int BRASS = 0xE9B115;
	private static final int BRASS_SHADE = 0xB26411;
	private static final int BRASS_DARK = 0x752802;
	private static final int OUTLINE = 0x1A0E04;
	/** How thick the brass ring round the glass is, in GUI pixels. */
	private static final int RING = 5;
	/** The focal-length barrel's visible width and height, and the turn between two focal lengths on it. */
	private static final int DIAL_W = 112;
	private static final int DIAL_H = 14;
	private static final double DIAL_STEP = Math.toRadians(26);
	/** The shot counter's drum: its window's height, and the turn between two numbers. */
	private static final int DRUM_H = 16;
	private static final double DRUM_STEP = Math.toRadians(68);
	/** The barrel's and the drum's positions, easing toward the lens's setting and the shots left, so they turn rather than jump. */
	private static double dialShown = -1;
	private static double drumShown = -1;
	private static long lastNanos;
	private static long drumLastNanos;
	/** The lens barrel, dark stained wood; the counter drum's ivory and its ink. */
	private static final int BARREL = 0x3B2A1C;
	private static final int IVORY = 0xEFE4C8;
	private static final int INK = 0x24160A;
	private static final int RECESS = 0x0E0803;

	private static int argb(double alpha, int rgb) {
		return (int) Math.round(Math.clamp(alpha, 0.0, 1.0) * 255) << 24 | rgb;
	}

	private static void draw(GuiGraphicsExtractor graphics, Minecraft client, double fade) {
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		int side = Math.min(w, h);
		int x0 = (w - side) / 2;
		int y0 = (h - side) / 2;
		int x1 = x0 + side;
		int y1 = y0 + side;
		// Only the frame is visible, as through a real viewfinder.
		int black = argb(fade, 0x000000);
		graphics.fill(0, 0, x0, h, black);
		graphics.fill(x1, 0, w, h, black);
		graphics.fill(x0, 0, x1, y0, black);
		graphics.fill(x0, y1, x1, h, black);
		// The glass: the inside of vanilla's spyglass scope, so looking through the camera matches the spyglass.
		graphics.blit(RenderPipelines.GUI_TEXTURED, SPYGLASS_SCOPE, x0, y0, SCOPE_GLASS_FROM, SCOPE_GLASS_FROM, side, side,
			SCOPE_GLASS_SIZE, SCOPE_GLASS_SIZE, SCOPE_TEXTURE_SIZE, SCOPE_TEXTURE_SIZE, argb(fade, 0xFFFFFF));

		// A thick brass ring round the glass, in the camera's brass, lit from the top left.
		brassRing(graphics, x0, y0, x1, y1, fade);

		int line = argb(fade * 0.88, LINE);
		int inset = Math.max(6, side / 20);
		net.minecraft.world.item.ItemStack camera = CameraInput.activeCamera(client);
		FilmRollContents film = CameraItem.loadedFilm(camera).orElse(null);
		AttachedFlash flash = CameraItem.flash(camera).orElse(null);
		String flashText = null;
		if (flash != null) {
			flashText = net.minecraft.client.resources.language.I18n.get("filmcamera.flash_mode." + flash.mode().serializedName())
				+ " " + flash.charges();
		}
		// The parts set into the ring: the barrel at the bottom, the flash lamp and the counter in the top corners.
		// The ring's innermost line is RING - 1 in; the parts are built over it.
		if (side - 2 * RING >= DIAL_W + 20) {
			// The ring itself swells to hold them, so they read as part of it rather than things fixed onto it.
			int cx = (x0 + x1) / 2;
			int dialFrom = cx - DIAL_W / 2 - 4;
			int dialTo = cx + DIAL_W / 2 + 4;
			int blockRise = DRUM_H + 7;
			int counterFrom = x1 - RING + 1 - counterWidth(client.font);
			int lampTo = x0 + RING - 1 + counterWidth(client.font);
			int inLeft = x0 + RING - 1;
			raiseEdge(graphics, x0, x1, y0, y1, false, fade, x -> bump(x, dialFrom, dialTo, DIAL_H + 3, SHOULDER, SHOULDER));
			// With no flash, the top left corner is rounded off instead.
			raiseEdge(graphics, x0, x1, y0, y1, true, fade, x -> Math.max(bump(x, counterFrom, x1, blockRise, SHOULDER, 0),
				flash != null ? bump(x, x0, lampTo, blockRise, 0, SHOULDER) : fillet(x, inLeft, 1)));
			focalDial(graphics, client, x0, x1, y1, fade);
			shotCounter(graphics, client, x1 - RING + 1, y0 + RING - 1, film, fade);
			if (flash != null) {
				flashLamp(graphics, x0 + RING - 1, y0 + RING - 1, counterWidth(client.font), flash, fade);
			}
			return;
		}
		// A window too small for them: plain readouts along the top edge, inside the corners.
		if (fade < 0.99) {
			return;
		}
		String shots = film == null ? "--" : film.shotsLeft() + " / " + film.capacity();
		int textY = y0 + inset + 6;
		graphics.text(client.font, shots, x1 - inset - 5 - client.font.width(shots), textY, line, true);
		String focal = CameraInput.STATE.focalLengthMm() + "mm";
		graphics.text(client.font, focal, x0 + inset + 5, textY, line, true);
		if (flashText != null) {
			int colour = flash.charges() == 0 ? argb(fade * 0.88, 0xFF6060) : line;
			graphics.text(client.font, "\u26A1" + flashText, x0 + inset + 5 + client.font.width(focal) + 8, textY, colour, true);
		}
	}

	/** A one-pixel rectangle outline; the top and left in one colour, the bottom and right in another. */
	private static void frame(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int topLeft, int bottomRight) {
		graphics.fill(x0, y0, x1, y0 + 1, topLeft);
		graphics.fill(x0, y0 + 1, x0 + 1, y1, topLeft);
		graphics.fill(x0 + 1, y1 - 1, x1, y1, bottomRight);
		graphics.fill(x1 - 1, y0 + 1, x1, y1 - 1, bottomRight);
	}

	private static void brassRing(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, double fade) {
		frame(graphics, x0, y0, x1, y1, argb(fade, OUTLINE), argb(fade, OUTLINE));
		// Flat brass between the outline and the inner edge, as in the parts the ring swells to hold, so the two meet
		// without a seam: all the ring's modelling is at its inner edge.
		frame(graphics, x0 + 1, y0 + 1, x1 - 1, y1 - 1, argb(fade, BRASS), argb(fade, BRASS));
		frame(graphics, x0 + 2, y0 + 2, x1 - 2, y1 - 2, argb(fade, BRASS), argb(fade, BRASS));
		frame(graphics, x0 + 3, y0 + 3, x1 - 3, y1 - 3, argb(fade, BRASS_SHADE), argb(fade, BRASS_LIGHT));
		frame(graphics, x0 + 4, y0 + 4, x1 - 4, y1 - 4, argb(fade, BRASS_DARK), argb(fade, BRASS_DARK));
	}

	/** How wide a sloping shoulder of the ring is, where it rises to hold a part. */
	private static final int SHOULDER = 12;
	/** The radius of the window's rounded inner corners. */
	private static final int FILLET = 12;

	private static int counterWidth(net.minecraft.client.gui.Font font) {
		return 5 + font.width("88") + 6 + 4;
	}

	/**
	 * How far the ring rises at column x for a part spanning [from, to): the full height over the part, easing down
	 * to nothing over shoulders of the given widths on either side (0 where the part meets a corner of the ring).
	 */
	private static int bump(int x, int from, int to, int height, int shoulderLeft, int shoulderRight) {
		if (x >= from && x < to) {
			return height;
		}
		double t;
		if (x < from && x >= from - shoulderLeft) {
			t = (x - (from - shoulderLeft) + 0.5) / shoulderLeft;
		} else if (x >= to && x < to + shoulderRight) {
			t = (to + shoulderRight - x - 0.5) / shoulderRight;
		} else {
			return 0;
		}
		return (int) Math.round(height * (1 - Math.cos(Math.PI * t)) / 2);
	}

	/** How far the ring rises at column x for a rounded inner corner at column corner, the window lying toward dir. */
	private static int fillet(int x, int corner, int dir) {
		double d = (x - corner) * dir;
		if (d < 0 || d >= FILLET) {
			return 0;
		}
		return (int) Math.round(FILLET - Math.sqrt(FILLET * FILLET - (FILLET - d) * (FILLET - d)));
	}

	/**
	 * Raises the top or bottom of the ring by rise(x) at each column, drawn column by column with the ring's own
	 * layers so the swelling is all one piece with it: the outer layers stay where they are, the brass between
	 * deepens, and the inner edge (a dark line with a bevel inside it) follows the new outline round every curve.
	 * The bevel is lit where the edge faces up or left and shaded where it faces down or right, as on the ring.
	 */
	private static void raiseEdge(GuiGraphicsExtractor graphics, int x0, int x1, int y0, int y1, boolean top, double fade,
		java.util.function.IntUnaryOperator rise) {
		int base = top ? y0 + RING - 1 : y1 - RING;
		int brass = argb(fade, BRASS);
		int dark = argb(fade, BRASS_DARK);
		for (int x = x0 + RING - 1; x < x1 - RING + 1; x++) {
			int b = rise.applyAsInt(x);
			if (b == 0) {
				continue;
			}
			int left = rise.applyAsInt(x - 1);
			int right = rise.applyAsInt(x + 1);
			int low = Math.min(left, right);
			// Facing left where the ring rises toward the right, facing right where it falls away.
			int bevel = left < b && right >= b ? BRASS_LIGHT : right < b && left >= b ? BRASS_SHADE : top ? BRASS_SHADE : BRASS_LIGHT;
			if (top) {
				int edge = base + b;
				int from = Math.min(edge, base + low + 1);
				graphics.fill(x, y0 + 2, x + 1, from, brass);
				graphics.fill(x, from - 1, x + 1, from, argb(fade, bevel));
				graphics.fill(x, from, x + 1, edge + 1, dark);
			} else {
				int edge = base - b;
				int to = Math.max(edge + 1, base - low);
				graphics.fill(x, to + 1, x + 1, y1 - 1, brass);
				graphics.fill(x, to, x + 1, to + 1, argb(fade, bevel));
				graphics.fill(x, edge, x + 1, to, dark);
			}
		}
		if (top) {
			// Where a part fills a corner, the side's bevel (the column just outside its dark line) is covered too, and
			// mitred where the part's lower edge meets the side's edge, so the side doesn't run on through the part.
			mitre(graphics, x0 + RING - 2, base + rise.applyAsInt(x0 + RING - 1), y0, BRASS_SHADE, fade);
			mitre(graphics, x1 - RING + 1, base + rise.applyAsInt(x1 - RING), y0, BRASS_LIGHT, fade);
		}
	}

	// Glowstone dust, light to dark, for the flash's charge vial.
	private static final int[] DUST = {0xFFF6C0, 0xFFDB6B, 0xE8A94A, 0xA4672A};
	/** The vial's glass where it is empty: dark, tinted like the lens. */
	private static final int VIAL_GLASS = 0x16262A;

	/**
	 * The flash's charge: a little glass vial with brass caps, standing in the corner, with the lamp beside it, holding as much
	 * glowstone dust as the flash has charge. The dust glints while the flash is on and lies dull while it is off.
	 */
	private static void glowstoneVial(GuiGraphicsExtractor graphics, int x, int top, int charges, boolean on, double fade) {
		int w = 5;
		int capH = 2;
		int glassTop = top + capH;
		int glassBottom = top + DRUM_H - capH;
		int glassH = glassBottom - glassTop;
		int dark = argb(fade, OUTLINE);
		// The glass tube: outlined, its corners cut so it reads round.
		graphics.fill(x - 1, glassTop, x, glassBottom, dark);
		graphics.fill(x + w, glassTop, x + w + 1, glassBottom, dark);
		graphics.fill(x, glassTop, x + w, glassBottom, argb(fade, VIAL_GLASS));
		// The dust, grain by grain from the bottom, as high as the charge left.
		int filled = (int) Math.ceil(glassH * charges / (double) filmcamera.flash.FlashCharge.MAX);
		long twinkle = System.currentTimeMillis() / 260;
		for (int y = glassBottom - filled; y < glassBottom; y++) {
			for (int i = 0; i < w; i++) {
				int grain = Math.floorMod((x + i) * 73856093 ^ y * 19349663, 7);
				int c = grain == 0 ? DUST[0] : grain < 3 ? DUST[1] : grain < 6 ? DUST[2] : DUST[3];
				if (y == glassBottom - filled) {
					c = DUST[i == 0 ? 0 : 1];
				}
				// Now and then a grain catches the light: rarely, and only a shade brighter than the dust.
				if (on && Math.floorMod((x + i) * 31 + y * 17 + twinkle * 7, 61) == 0) {
					c = 0xFFFBE0;
				}
				graphics.fill(x + i, y, x + i + 1, y + 1, argb(fade, on ? c : shade(c, 0.55)));
			}
		}
		if (on && filled > 0) {
			// Its glow through the glass and onto the brass beside it.
			graphics.fill(x - 2, glassBottom - filled, x + w + 2, glassBottom, argb(fade * 0.12, DUST[1]));
		}
		// The glass's shine: a bright streak down its left, faint over the dust too.
		graphics.fill(x + 1, glassTop + 1, x + 2, glassBottom - 1, argb(fade * 0.35, 0xE8FFFF));
		graphics.fill(x + 1, glassTop + 1, x + 2, glassTop + 3, argb(fade * 0.6, 0xFFFFFF));
		// The brass caps, a pixel wider than the glass, lit on top and shaded underneath.
		for (int cap = 0; cap < 2; cap++) {
			int cy = cap == 0 ? top : glassBottom;
			graphics.fill(x - 1, cy, x + w + 1, cy + capH, argb(fade, BRASS));
			graphics.fill(x - 2, cy, x - 1, cy + capH, dark);
			graphics.fill(x + w + 1, cy, x + w + 2, cy + capH, dark);
			graphics.fill(x - 1, cy, x + w + 1, cy + 1, argb(fade, BRASS_LIGHT));
			graphics.fill(x - 1, cy + capH - 1, x + w + 1, cy + capH, argb(fade, BRASS_SHADE));
			graphics.fill(x - 1, cap == 0 ? cy - 1 : cy + capH, x + w + 1, cap == 0 ? cy : cy + capH + 1, dark);
		}
	}

	/** One side's bevel column over a corner part whose lower edge is at row edge; sideBevel is the side's bevel colour. */
	private static void mitre(GuiGraphicsExtractor graphics, int x, int edge, int y0, int sideBevel, double fade) {
		if (edge <= y0 + RING - 1) {
			return;
		}
		graphics.fill(x, y0 + 2, x + 1, edge - 1, argb(fade, BRASS));
		graphics.fill(x, edge - 1, x + 1, edge, argb(fade, BRASS_SHADE));
		graphics.fill(x, edge, x + 1, edge + 1, argb(fade, sideBevel));
	}

	/** A colour made darker (k < 1) or lighter (k > 1), channel by channel. */
	private static int shade(int rgb, double k) {
		int r = (int) Math.clamp(Math.round((rgb >> 16 & 0xFF) * k), 0, 255);
		int g = (int) Math.clamp(Math.round((rgb >> 8 & 0xFF) * k), 0, 255);
		int b = (int) Math.clamp(Math.round((rgb & 0xFF) * k), 0, 255);
		return r << 16 | g << 8 | b;
	}

	/** How brightly a curved surface catches the light from the top left, at angle theta round its axis. */
	private static double lightAt(double theta) {
		double facing = Math.cos(theta + 0.45);
		double lit = Math.max(0, facing);
		return 0.3 + 0.85 * lit + 0.4 * Math.pow(lit, 30);
	}

	/** Eases a shown position toward its target, so barrels and drums turn instead of jumping. */
	private static double ease(double shown, double target, double dt) {
		if (shown < 0) {
			return target;
		}
		double next = shown + (target - shown) * Math.min(1.0, dt * 14);
		return Math.abs(target - next) < 0.002 ? target : next;
	}

	/** A window cut into the ring's brass: its edge in shadow at the top and left, catching the light at the bottom and right. */
	private static void recess(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, double fade) {
		frame(graphics, x0 - 1, y0 - 1, x1 + 1, y1 + 1, argb(fade, BRASS_DARK), argb(fade, BRASS_LIGHT));
		graphics.fill(x0, y0, x1, y1, argb(fade, RECESS));
	}

	/** The shadow the lip of a recess casts on what sits inside it. */
	private static void lipShadow(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, double fade) {
		graphics.fillGradient(x0, y0, x1, y0 + 4, argb(fade * 0.7, 0x000000), argb(0, 0x000000));
		graphics.fill(x0, y0, x0 + 1, y1, argb(fade * 0.45, 0x000000));
		graphics.fill(x1 - 1, y0, x1, y1, argb(fade * 0.25, 0x000000));
	}

	/**
	 * The lens's focal-length barrel, turning in a slot in the bottom of the ring, which rises round it. It is a drum seen side on:
	 * the focal lengths are marked round it, the one under the brass index is lit, and it turns as the lens zooms,
	 * the numbers narrowing and darkening as they go round its sides.
	 */
	private static void focalDial(GuiGraphicsExtractor graphics, Minecraft client, int x0, int x1, int y1, double fade) {
		int cx = (x0 + x1) / 2;
		int[] stops = CameraState.FOCAL_STOPS_MM;
		int set = CameraInput.STATE.focalLengthMm();
		int index = 0;
		for (int i = 0; i < stops.length; i++) {
			if (stops[i] == set) {
				index = i;
			}
		}
		long nanos = System.nanoTime();
		double dt = Math.clamp((nanos - lastNanos) / 1e9, 0.0, 0.1);
		lastNanos = nanos;
		dialShown = ease(dialShown, index, dt);

		int sx0 = cx - DIAL_W / 2;
		int sx1 = sx0 + DIAL_W;
		int sy1 = y1 - RING;
		int sy0 = sy1 - DIAL_H;
		recess(graphics, sx0, sy0, sx1, sy1, fade);
		double r = DIAL_W / 2.0;
		// The barrel, column by column: brightest where it faces the light, dark round its sides.
		for (int x = sx0; x < sx1; x++) {
			double theta = Math.asin(Math.clamp((x + 0.5 - cx) / r, -1.0, 1.0));
			graphics.fill(x, sy0, x + 1, sy1, argb(fade, shade(BARREL, lightAt(theta))));
		}
		// Grip ridges round the bottom of the barrel, and the focal lengths above them.
		var font = client.font;
		var pose = graphics.pose();
		for (int i = -1; i <= stops.length; i++) {
			for (int half = 0; half < 2; half++) {
				double phi = (i + half / 2.0 + 0.25 - dialShown) * DIAL_STEP;
				if (Math.abs(phi) < Math.PI / 2 - 0.08) {
					double ridgeX = cx + r * Math.sin(phi);
					pose.pushMatrix();
					pose.translate((float) ridgeX, 0);
					pose.scale((float) Math.cos(phi), 1);
					graphics.fill(-1, sy1 - 3, 0, sy1, argb(fade, shade(BARREL, lightAt(phi) * 1.7)));
					graphics.fill(0, sy1 - 3, 1, sy1, argb(fade, shade(BARREL, lightAt(phi) * 0.45)));
					pose.popMatrix();
				}
			}
			if (i < 0 || i >= stops.length || fade < 0.99) {
				continue;
			}
			double phi = (i - dialShown) * DIAL_STEP;
			if (Math.abs(phi) >= Math.PI / 2 - 0.12) {
				continue;
			}
			double light = Math.min(1.1, lightAt(phi));
			boolean lit = i == index && Math.abs(index - dialShown) < 0.5;
			int colour = lit ? shade(BRASS_LIGHT, light) : shade(IVORY, light * 0.9);
			String label = Integer.toString(stops[i]);
			pose.pushMatrix();
			pose.translate((float) (cx + r * Math.sin(phi)), sy0 + 3);
			pose.scale((float) Math.cos(phi), 1);
			graphics.text(font, label, -font.width(label) / 2 + 1, 0, argb(1, colour), false);
			pose.popMatrix();
		}
		lipShadow(graphics, sx0, sy0, sx1, sy1, fade);
		// The index: a brass tooth on the slot's upper lip, pointing down at the setting.
		graphics.fill(cx - 2, sy0 - 1, cx + 3, sy0, argb(fade, BRASS_LIGHT));
		graphics.fill(cx - 2, sy0, cx + 3, sy0 + 1, argb(fade, BRASS));
		graphics.fill(cx - 1, sy0 + 1, cx + 2, sy0 + 2, argb(fade, BRASS_SHADE));
		graphics.fill(cx, sy0 + 2, cx + 1, sy0 + 3, argb(fade, BRASS_DARK));
	}

	/**
	 * The shot counter, in a housing in the ring's top right corner: an ivory drum with the shots
	 * left on it that rolls on to the next number as a frame is used.
	 */
	private static void shotCounter(GuiGraphicsExtractor graphics, Minecraft client, int right, int ringInner,
		FilmRollContents film, double fade) {
		var font = client.font;
		int drumW = font.width("88") + 6;
		int hx1 = right;
		int hx0 = hx1 - counterWidth(font);
		int hy0 = ringInner;
		int hy1 = hy0 + DRUM_H + 8;
		int sx0 = hx0 + 5;
		int sx1 = sx0 + drumW;
		int sy0 = hy0 + 4;
		int sy1 = sy0 + DRUM_H;
		recess(graphics, sx0, sy0, sx1, sy1, fade);
		double r = DRUM_H / 2.0;
		double cy = (sy0 + sy1) / 2.0;
		// The drum, row by row: it turns about a level axis, so it is lit across its upper face.
		for (int y = sy0; y < sy1; y++) {
			double theta = Math.asin(Math.clamp((y + 0.5 - cy) / r, -1.0, 1.0));
			graphics.fill(sx0, y, sx1, y + 1, argb(fade, shade(IVORY, lightAt(theta) * 0.92)));
		}
		long nanos = System.nanoTime();
		double dt = Math.clamp((nanos - drumLastNanos) / 1e9, 0.0, 0.1);
		drumLastNanos = nanos;
		drumShown = film == null ? -1 : ease(drumShown, film.shotsLeft(), dt);
		if (fade >= 0.99) {
			var pose = graphics.pose();
			int dcx = (sx0 + sx1) / 2;
			graphics.enableScissor(sx0, sy0, sx1, sy1);
			if (film == null) {
				graphics.text(font, "--", dcx - font.width("--") / 2 + 1, (int) cy - 4, argb(1, INK), false);
			} else {
				int near = (int) Math.round(drumShown);
				for (int k = near - 2; k <= near + 2; k++) {
					if (k < 0 || k > film.capacity()) {
						continue;
					}
					// Fewer shots left sit further round the drum's top, so as the count drops the drum rolls down.
					double phi = (drumShown - k) * DRUM_STEP;
					if (Math.abs(phi) >= Math.PI / 2 - 0.1) {
						continue;
					}
					int ink = k == 0 ? 0x8A1A10 : INK;
					String label = Integer.toString(k);
					pose.pushMatrix();
					pose.translate(dcx, (float) (cy + r * Math.sin(phi)));
					pose.scale(1, (float) Math.cos(phi));
					graphics.text(font, label, -font.width(label) / 2 + 1, -4, argb(1, shade(ink, Math.min(1.3, 2 - lightAt(phi)))), false);
					pose.popMatrix();
				}
			}
			graphics.disableScissor();
		}
		lipShadow(graphics, sx0, sy0, sx1, sy1, fade);
	}

	/** The jewel of the flash's ready lamp, 7 pixels across, over a dark 9-pixel bezel. */
	private static final String[] JEWEL = {
		"..###..",
		".#####.",
		"#######",
		"#######",
		"#######",
		".#####.",
		"..###..",
	};

	/**
	 * The flash, in the ring's top left corner, the same size as the counter opposite: a domed lamp and a vial of
	 * glowstone dust for its charge, nothing to read. The lamp glows amber while the flash is on, stays dark while it is off, and blinks red when it
	 * is on but out of charge. The vial beside it holds the charge left.
	 */
	private static void flashLamp(GuiGraphicsExtractor graphics, int left, int ringInner, int width, AttachedFlash flash, double fade) {
		boolean on = flash.wantsToFire();
		boolean empty = flash.charges() == 0;
		boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
		int lx = left + width - 13;
		int ly = ringInner + 4 + (DRUM_H - 9) / 2;
		int base;
		int light;
		int dark;
		int glint;
		if (on && !empty) {
			base = 0xFFB020;
			light = 0xFFE38A;
			dark = 0xC05A00;
			glint = 0xFFFFFF;
		} else if (on && blink) {
			base = 0xE0301C;
			light = 0xFF7A5A;
			dark = 0x8A1408;
			glint = 0xFFD0C0;
		} else {
			// Unlit glass: smoky and dark, with only a faint glint.
			base = 0x3A2A20;
			light = 0x5A4636;
			dark = 0x1E140C;
			glint = 0x9A8A78;
		}
		if (on && (!empty || blink)) {
			// The glow on the brass round it.
			graphics.fill(lx - 2, ly + 1, lx + 11, ly + 8, argb(fade * 0.22, base));
			graphics.fill(lx + 1, ly - 2, lx + 8, ly + 11, argb(fade * 0.22, base));
			graphics.fill(lx - 1, ly - 1, lx + 10, ly + 10, argb(fade * 0.2, base));
		}
		// The bezel the jewel sits in, then the jewel: lit at its top left, dark at its bottom right, with a glint.
		int bezel = argb(fade, OUTLINE);
		graphics.fill(lx + 2, ly, lx + 7, ly + 9, bezel);
		graphics.fill(lx, ly + 2, lx + 9, ly + 7, bezel);
		graphics.fill(lx + 1, ly + 1, lx + 8, ly + 8, bezel);
		for (int y = 0; y < 7; y++) {
			for (int x = 0; x < 7; x++) {
				if (JEWEL[y].charAt(x) != '#') {
					continue;
				}
				int d = x + y;
				int c = d <= 3 ? light : d >= 9 ? dark : base;
				graphics.fill(lx + 1 + x, ly + 1 + y, lx + 2 + x, ly + 2 + y, argb(fade, c));
			}
		}
		graphics.fill(lx + 3, ly + 2, lx + 4, ly + 3, argb(fade, glint));
		graphics.fill(lx + 2, ly + 3, lx + 3, ly + 4, argb(fade * 0.7, glint));

		glowstoneVial(graphics, left + 5, ringInner + 4, flash.charges(), on, fade);
	}

}
