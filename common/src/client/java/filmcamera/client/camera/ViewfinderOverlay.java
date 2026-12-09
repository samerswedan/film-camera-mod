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
 * black, seen through the same glass as the spyglass, with frame corners, the focal length and shots left. It fades in as the camera comes up, the screen blinks black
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

		net.minecraft.world.item.ItemStack camera = CameraInput.activeCamera(client);
		FilmRollContents film = CameraItem.loadedFilm(camera).orElse(null);
		String shots = film == null ? "--" : film.shotsLeft() + " / " + film.capacity();
		// Along the top edge, inside the corners.
		int textY = y0 + inset + 5;
		graphics.text(client.font, shots, x1 - inset - 4 - client.font.width(shots), textY, line, true);
		// The lens's focal length, opposite the shots counter.
		String focal = CameraInput.STATE.focalLengthMm() + "mm";
		graphics.text(client.font, focal, x0 + inset + 4, textY, line, true);
		// The flash, if one is fitted: its mode and charge, after the focal length.
		AttachedFlash flash = CameraItem.flash(camera).orElse(null);
		if (flash != null) {
			String mode = net.minecraft.client.resources.language.I18n.get("filmcamera.flash_mode." + flash.mode().serializedName());
			String text = "\u26A1" + mode + " " + flash.charges();
			int colour = flash.charges() == 0 ? argb(fade * 0.88, 0xFF6060) : line;
			graphics.text(client.font, text, x0 + inset + 4 + client.font.width(focal) + 8, textY, colour, true);
		}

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
