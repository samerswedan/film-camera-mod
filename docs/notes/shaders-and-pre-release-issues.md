# Shader packs, and other issues hit before release

Written 2026-12-11, after testing on branch `pre-release-fixes` with Iris 1.12.3 + Sodium 0.9.4 (26.3) and the Complementary shader pack.

## Open: hidden pictures come out wrong with a shader pack

**What happens.** Watched pictures (Strange Photographs) and self-timer photos are both drawn off screen, in a second render of the world inside the normal frame (`ShotCapture.renderHidden`, into `TimerTarget`). With Complementary on, the sky in these pictures has dark, smeared cloud blotches. The rest of the picture is mostly fine.

**Why.** Shader packs build clouds, anti-aliasing and some reflections over many frames, blending each frame with the one before (temporal accumulation and reprojection). Their history buffers belong to the on-screen view. A hidden picture is drawn once, from somewhere else, so it blends with the player's own view from a different place and gets an unsettled first pass.

**Tried and dropped:** drawing the hidden picture 8 times in a row (`renderLevel` in a loop) when a shader pack is on.
- The clouds still looked wrong.
- The player's own body disappeared from the picture: the extracted render state is used up by the first `renderLevel`, so later passes draw no entities.
- Reverted, never committed.

**What's in place now.**
- Watched pictures: none are taken while a shader pack is on (`WatchedCapture.onRequest`, via `ShaderPacks.inUse()`, which uses Iris's API by reflection; Oculus has the same API). The server gets "busy" and asks again later. In a development game the check is skipped (`Platform.isDevelopment()`) so pictures with shaders can be tried.
- Self-timer photos: still taken with shaders, and still come out with the bad sky. The store page says self-timer photos "may not come out right" with shaders.

**Options not yet tried:**
- **Self-timer only:** when a shader pack is on, show the tripod's view on screen for about half a second and capture the main target at the end. The shader's history then settles from the right place, and the player is drawn as usual. The cost is a visible cut to the camera's view when the shot fires.
  - The self-timer was once taken from a single visible frame. Commit `69ba1b5` moved it off screen to avoid that flicker.
  - Watched pictures can't do this, because showing them would give away the hidden photographer.
- **Turning shaders off for one frame:** Iris's only supported switch reloads the whole pack, which takes seconds. Swapping its pipeline per frame would mean using Iris internals, which would likely break on Iris updates.
- **Asking Iris for an API** to draw one frame without the shader pipeline. This is the only clean fix for watched pictures.

## Fixed: the raised camera covered the viewfinder with shaders

- **Cause:** `HideHandMixin` cancelled `GameRenderer.renderItemInHand`, but Iris draws the hands in its own pass (`HandRenderer`). That pass calls `FirstPersonHandsAndItemsRenderer.submitHandsWithItems` directly and never goes through `renderItemInHand`.
- **Fix:** the mixin now cancels `submitHandsWithItems`, which both vanilla and Iris call (commit `4d02fd2`).
- **Lesson:** to change how something is drawn, hook as close as possible to where it is submitted, not the vanilla method that calls it, so render-pipeline mods go through the hook too.

## Fixed: no slowdown while the camera is raised

- **Cause:** raising the camera happens on the client only and never starts using the item, so vanilla's item-use slowdown (`LocalPlayer.modifyInput`, `isSlowDueToUsingItem`) never applied.
- **Fix:** `SlowWhileRaisedMixin` scales movement by `CameraState.RAISED_WALK_SPEED` and blocks sprinting.
- **Speed:** the spyglass's own 0.2 felt far too slow in play, so the speed is 0.5 (commit `b73cb91`).
- **Test:** `PlaytestFixesClientGameTest` walks with sprint held and the camera raised, and checks the distance covered.

## Other things that cost time

- **NeoForge `logoFile`:** in 26.3, `logoFile` in `neoforge.mods.toml` is deprecated, and using it made the client hang while loading (the mixin audit timed out). Keep `iconFile`.
- **NeoForge tasks in parallel:** `:neoforge:runClientAudit` fails or times out when another NeoForge task runs at the same time, because they share `neoforge/run/logs`. Run them one at a time.
- **Gradle in OneDrive:** an old copy of the repo under OneDrive Desktop fails with "not a regular file", because Files On-Demand leaves placeholders. Work in `C:\Users\soswe\film-camera-mod`.
- **Game test drops:** `GameTestHelper.destroyBlock` breaks a block without drops. To test a loot table, use `helper.getLevel().destroyBlock(helper.absolutePos(pos), true)`.
- **Testing with Iris:** the client game tests run without Iris, so anything shader-related has to be checked by hand. Put the Iris and Sodium jars in `fabric/run/mods` and use `./gradlew :fabric:runClient`.
