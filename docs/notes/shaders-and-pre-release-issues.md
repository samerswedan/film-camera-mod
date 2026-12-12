# Shader packs, and other issues hit before release

Written 2026-12-11, after testing on branch `pre-release-fixes` with Iris 1.12.3 + Sodium 0.9.4 (26.3) and the Complementary shader pack.

## Fixed: shader packs' clouds drawn over the trees in hidden pictures

**What happened.** Watched pictures (Strange Photographs) and self-timer photos are drawn in a second render of the world inside the normal frame (`ShotCapture.renderHidden`). With Complementary's own clouds on, the clouds were painted on top of trees, hills and buildings. With vanilla clouds it hardly showed.

**Cause.** The second render went into a frame buffer of our own, handed out in place of the game's main one. Iris chooses the depth texture its passes read at the start of a world render, before it notices the buffer has changed (`IrisRenderingPipeline.beginLevelRendering`: `packSamplers.beginFrame` comes before `resizeIfNeeded`). So the world's depth was written to our buffer while the cloud pass read the game's, which was empty: everything looked like open sky. Iris only notices a change by a count of how often the buffer was resized, so it came out right when both counts happened to match, and wrong once the window had been maximised before the first picture.

An earlier version of these notes blamed the pack's blending over many frames. That was wrong: it only causes the grain below.

**Fix.** The hidden picture is drawn in the game's own buffer. The player's frame is copied first and put back before anything reaches the screen (`ShownFrame`). No Iris code is used, and two mixins went away.

**Test.** `./gradlew :fabric:runClientGameTest -PclientTests=ShaderPack -PshaderPack=<pack in fabric/run/shaderpacks>` (`ShaderPackClientGameTest`) loads Iris and Sodium from `fabric/run/mods` and compares a hidden picture with the same view shown on screen. It resizes the window first, which is what brings the bug out. `-PgraphicsBackend=vulkan` (or `opengl`) picks the renderer, for this and every other client test; the whole suite also passes on Vulkan without shaders.

**Motion blur.** AstraLex has it on by default and smeared the whole picture: a pack blurs along the way from the last view drawn to this one, and the camera had just jumped from the player's eyes. So with a pack on (`ShaderPacks.inUse()`), `renderHidden` draws the picture's view twice and keeps the second, then draws the player's view once more, unseen, so their next frame isn't blurred. Each draw takes a new snapshot (`prepareView`): without that, the first draw uses the entities up and the player is missing. Four draws of the picture instead of two looked no better.

**What's left.**
- The blending over frames does leave light grain in soft clouds (Complementary's "Unbound" style) in the picture.
- The player's own soft clouds are also grainy just after a hidden picture, since the pack's history then holds the other view. It's faint, but could hint at the hidden photographer.
- Watched pictures used to be refused while a shader pack was on. Now that they come out right they're taken as usual, and that check is gone.
- AstraLex's textures are a little softer in the picture than on screen.
- The extra draws make a longer hitch with shaders on; how long hasn't been measured.
- Tried with Iris 1.12.3 on Fabric, on both OpenGL and Vulkan, each pack at its default settings: Complementary Reimagined and Unbound r5.10.1, BSL 10.1.9, Bliss 2.1.2, MakeUp Ultra Fast 9.6b, Mellow 3.5.1, Solas 3.9, Photon 1.4, AstraLex 93. The two renderers score about the same. Not tried: NeoForge, other graphics cards (these runs were on an NVIDIA RTX 3060 Ti), packs' other settings, night or rain.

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

- **Resizing in a client test on Vulkan:** `getInput().resizeWindow` crashes the game with `VK_ERROR_DEVICE_LOST`, even in a project with nothing but Fabric API (0.167.0+26.3). The test API changes the window's size without the event a real resize sends, `Minecraft.framebufferSizeChanged()`. Call that straight after it. It isn't a crash players get from this mod.
- **NeoForge `logoFile`:** in 26.3, `logoFile` in `neoforge.mods.toml` is deprecated, and using it made the client hang while loading (the mixin audit timed out). Keep `iconFile`.
- **NeoForge tasks in parallel:** `:neoforge:runClientAudit` fails or times out when another NeoForge task runs at the same time, because they share `neoforge/run/logs`. Run them one at a time.
- **Gradle in OneDrive:** an old copy of the repo under OneDrive Desktop fails with "not a regular file", because Files On-Demand leaves placeholders. Work in `C:\Users\soswe\film-camera-mod`.
- **Game test drops:** `GameTestHelper.destroyBlock` breaks a block without drops. To test a loot table, use `helper.getLevel().destroyBlock(helper.absolutePos(pos), true)`.
- **Testing with Iris:** the client game tests run without Iris unless `-PshaderPack` is given (above). To check by hand: put the Iris and Sodium jars in `fabric/run/mods` and use `./gradlew :fabric:runClient`.
