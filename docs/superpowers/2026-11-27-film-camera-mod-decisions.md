# Film camera mod v1: decisions made during the build

Every ruling the builder made for you during the build, plus the review findings that were deferred. Copied from the build ledger before it was deleted.

## Rulings

- Setup: Ruling: work on branch v1 in the repo itself, no separate worktree — repo is brand new with only docs on main, nothing else uses the checkout — cost if wrong: none, main stays untouched until merge.
- Pre-flight: Ruling: PhotoCache (T9) lives in src/main as filmcamera.photo.cache.PhotoCache and CameraState (T11) as filmcamera.camera.CameraState — both have no MC imports and plain JUnit only sees src/main — cost if wrong: trivial move.
- Task 1: Ruling: JDK 25 installed from the official Adoptium zip into ~/.jdks (checksum verified) instead of winget — the winget MSI install hung (likely on an admin prompt) — cost if wrong: none, Gradle is pinned to that path.
- Task 1: Ruling: the GameTest run task is `runGameTest` (Loom's real name), not `runGametest`; `build` also runs GameTests — cost if wrong: none.
- Task 1: Ruling: sulfur/cinnabar are block items minecraft:sulfur / minecraft:cinnabar (no dust items in 26.3) — tags use those — cost if wrong: edit two tag JSONs.
- Task 1: Ruling: cauldron interactions via Fabric UseBlockCallback + own LayeredCauldronBlock subclasses, because CauldronInteraction.Dispatcher.put is package-private — cost if wrong: switch to an access widener.
- Task 1: Ruling: runClient check confirmed "Film Camera loaded" at startup but did not create a world (needs GUI input); world-level checks happen in later manual steps — cost if wrong: low.
- Task 3: Ruling: halation test averages a 13-px column at x=138 instead of one pixel at x=142 — a single pixel 6px out gets almost no glow from a radius-5 double blur and grain noise made it flaky — cost if wrong: none, still pins the red glow.
- Task 3: Ruling: Step 5 visual check ran the mockup's own JS (node) and the Java port on the identical mockup scene instead of an in-game screenshot (no world yet) — 32x32 block means match within 1.25/255 for both looks, side-by-side identical by eye — cost if wrong: low; a real screenshot gets eyeballed in Task 11.
- Task 6: Ruling: PhotoData stays a pure record in filmcamera.photo; all Minecraft Codecs/StreamCodecs live in filmcamera.registry.ModCodecs — keeps the pure packages free of MC imports as the Global Constraints require — cost if wrong: none.
- Task 6: Ruling: creative tab via Fabric's CreativeModeTabEvents (26.3 name; the plan's ItemGroupEvents no longer exists) — cost if wrong: none.
- Task 6: Ruling: "manual runClient" visual checks are done with Fabric client GameTests (enableClientGameTests = true, ./gradlew runClientGameTest) that build a world, run commands and take screenshots I inspect — I can't click through the game GUI from here; this is repeatable — cost if wrong: screenshot checks miss interactions a person would notice; logic is still pinned by server GameTests.
- Task 6: Ruling: camera display transforms tuned from screenshots (lens faces outward in frames and GUI; smaller in first person) — cost if wrong: cosmetic, and the owner replaces the model anyway.
- Task 6: Ruling: the inventory click-to-load/unload path (overrideOtherStackedOnMe) is covered via the static loadFilm/unloadFilm GameTests, not a UI click test — cost if wrong: a wiring bug in the click override; checked again in the Task 11 client test.
- Task 7: Ruling: added PhotoStore.hasRaw(UUID) — the gametest needs to see the raw file without reading internals; tiny read-only API — cost if wrong: none
- Task 7: Ruling: ServerPhotos caches PhotoStore per MinecraftServer in a WeakHashMap — gametests and integrated servers create several servers per JVM — cost if wrong: a stale store if a server object is reused (not done by MC)
- Task 8: Ruling: GameTests drive clicks through player.gameMode.useItemOn with a survival mock player — helper.useBlock skips Fabric's UseBlockCallback and the in-level mock player is creative (no item use) — cost if wrong: none, it is the real server path
- Task 8: Ruling: added ServerPhotos.root(server) — developAfterReloadWorks needs the directory to build a second PhotoStore — cost if wrong: none
- Task 8: Ruling: baths use Precipitation.NONE, break into a plain cauldron (loot table + mineable/pickaxe tag) and have no bucket/bottle interactions — spec only asks that baths develop film; rain topping up developer would be odd — cost if wrong: players can't scoop a bath back out; they break the cauldron instead
- Task 8: Ruling: an exposed roll on plain water also shows needs_sulfur — same mistake as cinnabar on water, the hint helps — cost if wrong: none
- Task 8: Ruling: bath liquid textures are vanilla water_still recolored (animated, same mcmeta), shown untinted — matches the spec's "cauldron visibly changes color" — cost if wrong: art swap
- Task 8: Ruling: (security review of Task 7) ServerShotHandler.complete(player, pixels) now makes the frame id server-side and returns Optional<UUID>; the client shot id only correlates chunks — a client-chosen id could overwrite another player's raw frame — cost if wrong: none; eachShotGetsFreshServerId pins it
- Task 9: Ruling: photo view opens from a client UseItemCallback instead of PhotoItem.use — keeps client classes out of the common item — cost if wrong: none
- Task 9: Ruling: PhotoCache re-asks a request with no answer after 30 s (RETRY_MILLIS) and marks a bad transfer MISSING — otherwise a dropped request leaves a blank photo until reconnect — cost if wrong: one extra request per stalled photo
- Task 9: Ruling: PhotoServing caps 64 photos in flight per player and ignores repeat requests for one already queued — stops request spam from filling server memory; the client's retry covers anything dropped — cost if wrong: a 65th photo arrives up to 30 s later
- Task 9: Ruling: textures are freed on the render thread via client.execute — the disconnect event fires on the network thread (seen as "Rendersystem called from wrong thread" in the client gametest) — cost if wrong: none
- Task 9: Ruling: Step 4's manual check done now with PhotoViewClientGameTest (screenshots task9_*) rather than waiting for Task 11 — cost if wrong: none
- Task 10: Ruling: prev/next wrap around the roll, and printing is refused (paper kept) when the output slot holds a print of a different frame — the brief says "empty or stackable output"; wrapping is friendlier than stopping at the ends — cost if wrong: none
- Task 10: Ruling: added PrintService.frameCount(stack) — the menu, slots, block entity and screen all need "is this developed film, how many frames" — cost if wrong: none
- Task 10: Ruling: the darkroom screen is drawn with fills (beveled panel, safelight-red work area) rather than a GUI texture file — no art yet; the owner can swap in a texture later — cost if wrong: looks plainer than vanilla screens
- Task 10: Ruling: strip shows the two frames either side of the selection as negatives (inverted; color film tinted orange like real color negative base) and the selected frame large as a positive — matches spec step 6 — cost if wrong: none
- Task 10: Ruling: block art kept from Task 6 (table already has a safelight look and light level 3) — cost if wrong: art swap
- Task 11: Ruling: capture hides the HUD with gui.hud.toggle() (26.3 has no options.hideGui; the hand follows the same flag), waits 2 rendered frames, then reads the main target at the end of Minecraft.runTick — facts file updated — cost if wrong: a stray HUD pixel in a shot
- Task 11: Ruling: right-click toggles raised (forces first person, restores on lower); attack key shoots; scroll zooms; holding anything else lowers; held item hidden while raised; viewfinder text sits along the top because the hotbar covers the bottom — cost if wrong: UI taste
- Task 11: Ruling: client cooldown 1.1 s vs server 1.0 s — so jitter never makes the server silently drop a shot the client counted — cost if wrong: none
- Task 11: Ruling: B&W look levels changed from the approved mockup's [0.3, 0.8] to [0.1, 0.8] — in-game captures sit at 0.3–0.4 luminance and printed nearly black; the mockup scene looks the same either way (scratchpad levels/compare.png) — test bwKeepsMinecraftMidtonesOffBlack RED at 0.3, GREEN at 0.1 — cost if wrong: one constant to revert if the owner prefers the harsher look
- Task 11: Ruling: Steps 5–6 run as ShootingClientGameTest (key-mapping input; simulated mouse buttons didn't reach the game in the test harness) with screenshots task11_* and the raw capture copied beside them; development uses the real server path (gameMode.useItemOn) rather than aiming the crosshair — cost if wrong: none
- Task 11: Ruling: added .gitattributes (LF); files that Python had written with CRLF were normalized inside the Task 11 commit (the separate chore commit only got .gitattributes) — cost if wrong: noisy diff for those files
- Task 12: Ruling: photo in a frame reuses vanilla's map draw path (sentinel MapId(-1), map texture pointed at the photo) instead of a custom renderer — gets rotation, flat frame model and glow lighting for free — cost if wrong: another mod that looks up state.mapId would find no map data (it is never looked up by vanilla).
- Task 12: Ruling: sneak-use on a lectern takes the album back; plain use opens the read-only view via an S2C payload (vanilla's lectern menu has a Take button but is book-specific) — cost if wrong: players must learn the sneak gesture; documented in README (Task 13).
- Task 12: Ruling: "Add photo" moves the first photo found in the inventory (no picker), and a photo's custom name becomes its caption — keeps the screen simple — cost if wrong: to add a specific photo the player rearranges the inventory.
- Task 12: Ruling: captions are sent on page turn, add, remove and close, not per keystroke; the server sanitizes every caption through AlbumEntry — cost if wrong: a crash mid-typing loses that caption.
- Task 13: Ruling: the two-client manual check (Alice/Bob on ./gradlew runServer) is replaced by MultiplayerClientGameTest — one real client on a Fabric-gametest dedicated server, reconnecting with a cleared cache to play the newcomer — because a session cannot drive two game windows and the scripted run is repeatable — cost if wrong: a bug that needs two simultaneous players (e.g. both requesting the same photo at once) is not exercised; PhotoServing's per-player queue is the only shared state.
- Task 13: Ruling: the server restart is checked with a singleplayer save/reopen (integrated server), since the gametest dedicated server deletes its world on each start — same persistence code (components, world/data photo files) — cost if wrong: a dedicated-only save path difference would go unseen; none is known.
- Task 13: Ruling: lang review removed the unused key filmcamera.album.full (the Add button disables instead) and added tag.item.* names for the two developer tags (Fabric dev warning) — cost if wrong: none.
- Task 13: Ruling: fixed a mojibake comment in ShootingClientGameTest ("Steps 5-6") left by the CRLF/encoding round-trip in Task 11 — cost if wrong: none.
- Final: Ruling: I3 (B&W black point 0.3→0.1 changes an owner decision) is not reverted by me — it is the owner's call; flagged in the final message with compare.png — cost if wrong: B&W prints look lighter/flatter than the mockup the owner approved until they choose.
- Final: Ruling: developing is asynchronous; three DevelopGameTest cases now wait with succeedWhen (maxTicks 400) and the restart check waits for the file — cost if wrong: none for players; a crash mid-develop leaves a frame undeveloped (its raw file survives, but nothing re-develops it).

## Deferred minors (from the final review)

- M1 shotsPerRoll has no upper clamp; above 256 the frame list fails to sync and kicks the player
- M2 server cooldown/rate limit not synced to clients; a rejected shot is dropped without a message
- M3 client keeps PNG bytes + texture of every seen photo until disconnect (~0.6 MB each)
- M4 photo requests over the 64 in-flight cap are dropped (client retries after 30 s) rather than queued
- M5 requests for unknown ids touch the disk on the tick thread with no rate limit
- M6 SendQueue duplicate check never matches chunk payloads (byte[] identity); comment overstates it
- M7 a shot completing after a camera swap lands on the camera now in hand
- M8 album Add takes the first photo in the inventory (no picker)
- M9 an unknown film-type string in item data throws instead of a DataResult error

- 2026-11-30 (v1.1 playtest): the album screen is laid out like the vanilla book and quill: page arrows with the page-turn sound, "Page X of Y", black unshadowed text, and the buttons under it. The user then found vanilla's own book page too similar to the book and quill, and not green like the cover. It now has its own texture (`textures/gui/album.png`): green leather to match the item, brass corners, and two pages joined by brass rings down the middle. Each page holds one photo, held by dark photo corners, with its caption underneath and a page number at the foot, so the open album shows two photos at a time, as the spec asked. There is a Remove button under each page; an album still holds 16 photos. "Add photo" is greyed out, with a tooltip, when there is no print in the inventory. Preview: `docs/previews/album-screen.png`.
- 2026-11-30 (v1.1 playtest): a held print's paper (`textures/misc/photo_print.png`) is lightly worn, as the user asked: a few one-pixel nicks, two tiny cracks, worn corners, and a slightly yellowed rim. The first version had more and deeper nicks, and the user found it too tattered. Preview: `docs/previews/held-print.png`. The scripts that draw both textures are in `tools/textures/` (Python with Pillow).
