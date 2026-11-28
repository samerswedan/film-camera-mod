package filmcamera.client.camera;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import filmcamera.camera.CameraState;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;

/**
 * What you see with the camera at your eye: only the square the photo will keep, everything around it
 * black, frame corners, shots left and zoom. It fades in as the camera comes up, the screen blinks black
 * when the shutter fires, and the hotbar and status bars are hidden while you look through it.
 */
public final class ViewfinderOverlay {
	private static final int LINE = 0xFFFFFF;
	/** HUD parts that would sit inside the viewfinder. Chat, titles and action-bar messages stay. */
	private static final List<Identifier> HIDDEN_WHILE_LOOKING = List.of(
		VanillaHudElements.HOTBAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR,
		VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH,
		VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.INFO_BAR_FOREGROUND,
		VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.MOB_EFFECTS, VanillaHudElements.SCOREBOARD);

	private ViewfinderOverlay() {
	}

	public static void register() {
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, crosshair -> (graphics, delta) -> {
			Minecraft client = Minecraft.getInstance();
			double fade = viewfinderFade(client);
			if (fade > 0) {
				draw(graphics, client, fade);
			} else {
				crosshair.extractRenderState(graphics, delta);
			}
			double blink = CameraInput.STATE.blinkAlpha(CameraInput.now());
			if (blink > 0) {
				graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), argb(blink, 0x000000));
			}
		});
		for (Identifier id : HIDDEN_WHILE_LOOKING) {
			HudElementRegistry.replaceElement(id, element -> (graphics, delta) -> {
				if (viewfinderFade(Minecraft.getInstance()) < 0.5) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
	}

	/** 0 = not looking through the camera, 1 = fully at the eye. Comes in over the last part of the raise. */
	public static double viewfinderFade(Minecraft client) {
		if (!client.options.getCameraType().isFirstPerson() || ShotCapture.isCapturing()) {
			return 0;
		}
		double p = CameraInput.STATE.raiseProgress(CameraInput.now());
		double t = Math.clamp((p - 0.55) / 0.45, 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}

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
		// A soft darkening just inside the edge, like the eyepiece.
		int edge = Math.max(4, side / 40);
		for (int i = 0; i < edge; i++) {
			int c = argb(fade * 0.5 * (1.0 - (double) i / edge), 0x000000);
			graphics.fill(x0 + i, y0 + i, x1 - i, y0 + i + 1, c);
			graphics.fill(x0 + i, y1 - i - 1, x1 - i, y1 - i, c);
			graphics.fill(x0 + i, y0 + i + 1, x0 + i + 1, y1 - i - 1, c);
			graphics.fill(x1 - i - 1, y0 + i + 1, x1 - i, y1 - i - 1, c);
		}

		int line = argb(fade * 0.88, LINE);
		int inset = Math.max(6, side / 20);
		int arm = Math.max(8, side / 10);
		corner(graphics, x0 + inset, y0 + inset, arm, 1, 1, line);
		corner(graphics, x1 - inset, y0 + inset, arm, -1, 1, line);
		corner(graphics, x0 + inset, y1 - inset, arm, 1, -1, line);
		corner(graphics, x1 - inset, y1 - inset, arm, -1, -1, line);
		int cx = w / 2;
		int cy = h / 2;
		graphics.fill(cx - 3, cy, cx + 4, cy + 1, line);
		graphics.fill(cx, cy - 3, cx + 1, cy + 4, line);
		if (fade < 0.99) {
			return;
		}

		FilmRollContents film = client.player == null ? null : CameraItem.loadedFilm(client.player.getMainHandItem()).orElse(null);
		String shots = film == null ? "--" : film.shotsLeft() + " / " + film.capacity();
		// Along the top edge, inside the corners.
		int textY = y0 + inset + 5;
		graphics.text(client.font, shots, x1 - inset - 4 - client.font.width(shots), textY, line, true);

		CameraState state = CameraInput.STATE;
		int barX = x0 + inset + 4;
		int barW = Math.max(30, side / 6);
		graphics.fill(barX, textY + 3, barX + barW, textY + 4, 0x80FFFFFF);
		double t = (state.zoom - CameraState.MIN_ZOOM) / (CameraState.MAX_ZOOM - CameraState.MIN_ZOOM);
		int knob = barX + (int) Math.round(t * (barW - 3));
		graphics.fill(knob, textY, knob + 3, textY + 7, line);
		String zoom = String.format("%.2fx", state.zoom);
		graphics.text(client.font, zoom, barX + barW + 4, textY, line, true);
	}

	private static void corner(GuiGraphicsExtractor graphics, int x, int y, int arm, int dx, int dy, int color) {
		int hx0 = Math.min(x, x + dx * arm);
		int hx1 = Math.max(x, x + dx * arm);
		int vy0 = Math.min(y, y + dy * arm);
		int vy1 = Math.max(y, y + dy * arm);
		graphics.fill(hx0, Math.min(y, y + dy), hx1, Math.max(y, y + dy), color);
		graphics.fill(Math.min(x, x + dx), vy0, Math.max(x, x + dx), vy1, color);
	}
}
