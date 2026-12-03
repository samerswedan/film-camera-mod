package filmcamera.neoforge.client;

import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;

import org.spongepowered.asm.mixin.MixinEnvironment;

import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import filmcamera.FilmCamera;

/**
 * With {@code -Dfilmcamera.mixinAudit=true}: once the game has loaded and shows its first screen (the title screen, or the accessibility onboarding screen on a fresh run directory), makes Mixin apply every remaining
 * mixin (client and common) by loading its target, then stops the game with exit code 0 if all applied, 1 if not.
 * This is how a NeoForge-patched target that breaks one of the mod's mixins shows up without playing.
 */
final class MixinAudit {
	private static boolean done;

	private MixinAudit() {
	}

	static void registerIfRequested() {
		if (!Boolean.getBoolean("filmcamera.mixinAudit")) {
			return;
		}
		// A start that fails or hangs never gets there: give up after three minutes.
		Thread watchdog = new Thread(() -> {
			try {
				Thread.sleep(180_000);
			} catch (InterruptedException e) {
				return;
			}
			FilmCamera.LOGGER.error("filmcamera mixin audit: FAILED (the game did not finish loading within three minutes)");
			Runtime.getRuntime().halt(1);
		}, "filmcamera-mixin-audit");
		watchdog.setDaemon(true);
		watchdog.start();
		NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, event -> {
			if (done || !(event.getScreen() instanceof TitleScreen || event.getScreen() instanceof AccessibilityOnboardingScreen)) {
				return;
			}
			done = true;
			int code;
			try {
				MixinEnvironment.getCurrentEnvironment().audit();
				FilmCamera.LOGGER.info("filmcamera mixin audit: OK");
				code = 0;
			} catch (Throwable failure) {
				FilmCamera.LOGGER.error("filmcamera mixin audit: FAILED", failure);
				code = 1;
			}
			System.exit(code);
		});
	}
}
