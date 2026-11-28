package filmcamera.client.camera;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import filmcamera.camera.CameraState;
import filmcamera.film.FilmRollContents;
import filmcamera.item.CameraItem;

/**
 * Replaces the crosshair while the camera is raised: darkens everything outside the square the photo
 * will keep, marks the frame corners, and shows shots left and the zoom level.
 */
public final class ViewfinderOverlay {
	private static final int MASK = 0x99000000;
	private static final int LINE = 0xE0FFFFFF;

	private ViewfinderOverlay() {
	}

	public static void register() {
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, crosshair -> (graphics, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (CameraInput.STATE.raised && client.options.getCameraType().isFirstPerson() && !ShotCapture.isCapturing()) {
				draw(graphics, client);
			} else {
				crosshair.extractRenderState(graphics, delta);
			}
		});
	}

	private static void draw(GuiGraphicsExtractor graphics, Minecraft client) {
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		int side = Math.min(w, h);
		int x0 = (w - side) / 2;
		int y0 = (h - side) / 2;
		int x1 = x0 + side;
		int y1 = y0 + side;
		// What the photo won't include.
		graphics.fill(0, 0, x0, h, MASK);
		graphics.fill(x1, 0, w, h, MASK);
		graphics.fill(x0, 0, x1, y0, MASK);
		graphics.fill(x0, y1, x1, h, MASK);

		int inset = Math.max(6, side / 20);
		int arm = Math.max(8, side / 10);
		corner(graphics, x0 + inset, y0 + inset, arm, 1, 1);
		corner(graphics, x1 - inset, y0 + inset, arm, -1, 1);
		corner(graphics, x0 + inset, y1 - inset, arm, 1, -1);
		corner(graphics, x1 - inset, y1 - inset, arm, -1, -1);
		int cx = w / 2;
		int cy = h / 2;
		graphics.fill(cx - 3, cy, cx + 4, cy + 1, LINE);
		graphics.fill(cx, cy - 3, cx + 1, cy + 4, LINE);

		FilmRollContents film = client.player == null ? null : CameraItem.loadedFilm(client.player.getMainHandItem()).orElse(null);
		String shots = film == null ? "--" : film.shotsLeft() + " / " + film.capacity();
		// Along the top edge, inside the corners: the hotbar covers the bottom of the frame.
		int textY = y0 + inset + 5;
		graphics.text(client.font, shots, x1 - inset - 4 - client.font.width(shots), textY, LINE, true);

		CameraState state = CameraInput.STATE;
		int barX = x0 + inset + 4;
		int barW = Math.max(30, side / 6);
		graphics.fill(barX, textY + 3, barX + barW, textY + 4, 0x80FFFFFF);
		double t = (state.zoom - CameraState.MIN_ZOOM) / (CameraState.MAX_ZOOM - CameraState.MIN_ZOOM);
		int knob = barX + (int) Math.round(t * (barW - 3));
		graphics.fill(knob, textY, knob + 3, textY + 7, LINE);
		String zoom = String.format("%.2fx", state.zoom);
		graphics.text(client.font, zoom, barX + barW + 4, textY, LINE, true);
	}

	private static void corner(GuiGraphicsExtractor graphics, int x, int y, int arm, int dx, int dy) {
		int hx0 = Math.min(x, x + dx * arm);
		int hx1 = Math.max(x, x + dx * arm);
		int vy0 = Math.min(y, y + dy * arm);
		int vy1 = Math.max(y, y + dy * arm);
		graphics.fill(hx0, Math.min(y, y + dy), hx1, Math.max(y, y + dy), LINE);
		graphics.fill(Math.min(x, x + dx), vy0, Math.max(x, x + dx), vy1, LINE);
	}
}
