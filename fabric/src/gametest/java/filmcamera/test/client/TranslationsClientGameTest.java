package filmcamera.test.client;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import filmcamera.album.AlbumContents;
import filmcamera.client.album.AlbumScreen;

/** Translated text fits where there is only so much room for it, and shows once the language is chosen. */
public class TranslationsClientGameTest implements FabricClientGameTest {
	/** Widest each text may be, in GUI pixels: an album page, an album button, the darkroom's title bar. */
	private static final Map<String, Integer> ROOM = Map.of(
		"filmcamera.album.empty", 114,
		"filmcamera.album.caption_hint", 114,
		"filmcamera.album.add", 94,
		"filmcamera.album.remove", 94,
		"block.filmcamera.darkroom_table", 160);

	private static List<String> tooWide(Minecraft mc) {
		List<String> tooWide = new ArrayList<>();
		mc.getResourceManager().listResources("lang", id -> id.getNamespace().equals("filmcamera")).forEach((id, resource) -> {
			try (Reader in = resource.openAsReader()) {
				Map<String, String> texts = new Gson().fromJson(in, new TypeToken<Map<String, String>>() { });
				ROOM.forEach((key, room) -> {
					int width = mc.font.width(texts.get(key));
					if (width > room) {
						tooWide.add(id.getPath() + " " + key + ": " + width + " of " + room);
					}
				});
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
		});
		return tooWide;
	}

	private static void choose(ClientGameTestContext ctx, String language) {
		var reload = ctx.computeOnClient(mc -> {
			mc.options.languageCode = language;
			mc.getLanguageManager().setSelected(language);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 1200);
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ClientTests.selected(this)) {
			return;
		}
		List<String> tooWide = ctx.computeOnClient(TranslationsClientGameTest::tooWide);
		if (!tooWide.isEmpty()) {
			throw new AssertionError("Failed: too wide: " + tooWide);
		}
		String before = ctx.computeOnClient(mc -> mc.options.languageCode);
		try {
			for (String language : List.of("de_de", "ja_jp", "ru_ru")) {
				choose(ctx, language);
				String camera = ctx.computeOnClient(mc -> Component.translatable("item.filmcamera.camera").getString());
				if (camera.equals("Camera")) {
					throw new AssertionError("Failed: still English in " + language);
				}
				ctx.setScreen(() -> AlbumScreen.reading(AlbumContents.EMPTY));
				ctx.waitTicks(5);
				ctx.takeScreenshot("translated_album_" + language);
			}
		} finally {
			choose(ctx, before);
			ctx.setScreen(TitleScreen::new);
		}
	}
}
