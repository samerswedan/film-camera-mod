# Watched Photos Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every so often the player's own game secretly photographs them from a hidden spot nearby. Days later, one of those pictures may turn up, aged and on worn paper, in a structure chest they open in the same dimension, with the day it was taken written on the back.

**Architecture:**
- The server decides when and where. It picks a hidden viewpoint with ray casts, sends the client a request, and records a permit.
- The client renders one frame from that viewpoint into the self-timer's off-screen target. The camera is detached, so the player's body is drawn. It then uploads the frame through the existing chunked upload.
- The server checks the permit, saves the frame, and develops it at once with an aged look. It then keeps the picture in a per-world list of waiting pictures, one list per player per dimension.
- A pool added to vanilla structure chest tables has a new loot function. When a player first opens the chest, the function turns the stack into a print of that player's oldest waiting picture from the chest's dimension, if it is at least one in-game day old. Otherwise the stack becomes empty.
- A watched print is an ordinary `ModItems.PHOTO` whose `PhotoData` carries the day it was taken. Everything about its look (worn paper, icon, the line on the back) follows from that.

**Tech Stack:**
- Java 25, Minecraft 26.3, Fabric and NeoForge 26.3.0.118 from the shared `common` module
- Mixin
- Loot: `LootItemConditionalFunction` registered in `BuiltInRegistries.LOOT_FUNCTION_TYPE`
- Saved data: `SavedData` with a `SavedDataType`, from `MinecraftServer.getDataStorage()`
- Tests: JUnit 5, Fabric server game tests and client game tests

**Spec:** `docs/superpowers/specs/2026-12-10-watched-photos-design.md`

**Base:** this branch, which holds the found photographs work. Its loot hook, worn paper, icon and note display are reused. Its 14 shipped pictures, their notes and loot, and the scene-shooting test are removed (Task 2).

## Global Constraints

- Minecraft 26.3, Fabric and NeoForge from `common`. The loot hook, payloads, saved data and loot function must work on both loaders.
- Photos are 256 x 256 (`PhotoImages.SIZE`).
- **The server picks every photo id.** A client never names one; its upload id only matches chunks to an upload, as for camera shots.
- **A watched picture is never seen being taken:**
  - it is never drawn to the screen (`ShotCapture.tripodFramesShownForTests` style counter stays 0);
  - no sound, no particle, no HUD message;
  - no hand or block outline in the picture.
- **A player only ever finds pictures of themselves, taken in the dimension of the chest.**
- A chest opened with no player (hopper, minecart, `/loot`) gives no watched print.
- A watched print carries neither develop mark (`UNDEVELOPED`, `DEVELOPING`). It never fades in.
- Saves from before this feature load unchanged. A `PhotoData` without the new field is an ordinary photo.
- Config (`FilmCameraConfig`, server side):
  - `watchedPhotos = true`
  - `watchedMinMinutes = 20`
  - `watchedMaxMinutes = 40`
  - `watchedChestOneIn = 8`
  - With `watchedPhotos` off, nothing is requested and no chest gives one. Waiting pictures are kept.
- Anti-goals:
  - anything on screen, any sound, or a hitch when a picture is taken;
  - jump scares or fright outside the pictures;
  - crowding out vanilla loot;
  - finding someone else's picture;
  - pictures of a wall or of nothing.
- The owner reviews the spike's result (Task 1) before the rest is built, and plays it before it is merged.

## Ruling (plan vs spec)

The spec gives the print two new item components, `filmcamera:worn` and `filmcamera:taken_day`, and has album entries keep them. Instead, `PhotoData` gains an optional field, `watchedDay`. `PhotoData` is already what albums, item frames, the photo screen and the held-print renderer carry, so the worn look and the day go everywhere a print goes with no extra plumbing. The player-facing behaviour is the one the spec describes.

## Review Focus

- **A watched picture must never reach the screen.**
  - Not even for one frame, in first or third person, with any GUI open or closed.
  - Task 1 pins this with a counter checked by a client test.
- **The capture must not cause a hitch the player can notice.**
  - Task 1 measures the frame time of capture frames against ordinary ones.
  - The owner sees the numbers before Task 3 starts.
- **An upload is accepted only against a live permit for that player, used once.**
  - A modified client can't upload a picture nobody asked for, upload twice, or upload for someone else.
  - Task 6 pins this with game tests.
- **The chest's dimension and opener decide the picture.**
  - A Nether chest never gives an Overworld picture.
  - Player B never gets player A's picture.
  - A hopper never gets one.
  - A picture under a day old is never given.
  - Task 7 pins these with game tests.
- **A watched print keeps its look and day everywhere:**
  - in hand and in an item frame;
  - on the photo screen and in the album;
  - after going into an album and out again;
  - when spawned by `/give` with only `PhotoData`.
  - Task 2 pins this with a client test.
- **Old photos are unaffected.** An ordinary print looks exactly as before, and old saves' `PhotoData` decode. Task 2 pins the codec.

---

## File Structure

**Created, server side (`common/src/main/java/filmcamera/watched/`):**
- `WatchedShots.java`: the timer per player, the request and permit, receiving uploads, and handing finished pictures to the store.
- `Viewpoints.java`: picks the hidden spot. Pure geometry behind a small `World` interface, so it can be unit tested.
- `WaitingPictures.java`: the per-player, per-dimension lists, with the cap, oldest-first selection and the one-day minimum. Pure Java.
- `WatchedData.java`: the `SavedData` holding the `WaitingPictures` (`filmcamera_watched`).
- `WatchedLoot.java`: the chest tables, the pool and the `WatchedPhotoFunction` loot function.
- `WatchedPrints.java`: makes a print stack, and the note line `Day N`.

**Created elsewhere:**
- `common/src/main/java/filmcamera/film/Ageing.java`: the aged look applied after the film look. Pure Java, seeded by id.
- `common/src/main/java/filmcamera/film/Tear.java`: the torn corner, in print units, shared by the ageing and the worn paper (a Java port of `found_wear.torn`).
- `common/src/client/java/filmcamera/client/watched/WatchedCapture.java`: answers requests by rendering the hidden frame.

**Modified:**
- `PhotoData`, `ModCodecs`
- Payloads: `ModPayloads`
- Capture: `ShotCapture` (upload made reusable), `TripodView` (capture pose from any point)
- Worn look and note: `PhotoTextures`, `PrintPaper`, `HeldPhotoRendererMixin`, `PhotoScreen`, `AlbumScreen`, `PhotoItem`
- `FoundPrints`, renamed to `WornPrints`; `FoundPhoto`, renamed to `WornPhoto` (the item model condition)
- `FilmCamera` (registration), `FilmCameraConfig`
- `en_us.json`, `README.md`

**Removed:**
- `found/FoundPhotos.java`, `found/FoundLoot.java`
- `textures/photo/found/*.png` and `tools/textures/found_shots/`
- the ageing half of `tools/textures/found_photos.py`
- `FoundScenesClientGameTest`
- the found tests, replaced by the watched ones

---

### Task 1: Spike: a hidden frame from any point, and what it costs

This answers the riskiest question before anything else is built: can a frame be rendered from a spot near the player without them seeing it or feeling it?

**Files:**
- Modify:
  - `TripodView.java`: `beginCapture` takes a `Vec3` position, yaw, pitch and focal length. The tripod overload calls it with `lensPosition(pos)`.
  - `ShotCapture.java`: split `takeTimerShot` into a general `renderHidden(Minecraft, Vec3 pos, float yaw, float pitch, int focalMm, Consumer<NativeImage>)` and the timer's use of it. Count capture frames that reach the screen in `hiddenFramesShownForTests`, renamed from `tripodFramesShownForTests` (update the two tests that read it).
- Create:
  - `common/src/client/java/filmcamera/client/watched/WatchedCapture.java`, with only:
    - `static void requestLocal(Vec3 pos, Consumer<NativeImage> done)` for tests;
    - the per-frame hook called from `ShotCapture.onWorldRendered`.
  - `fabric/src/gametest/java/filmcamera/test/client/WatchedCaptureClientGameTest.java`
- Add the test to `fabric/src/gametest/resources/fabric.mod.json`.

**Interfaces:**
- Produces:
  - `TripodView.beginCapture(Vec3 pos, float yaw, float pitch, int focalMm)`
  - `ShotCapture.renderHidden(...)`
  - `WatchedCapture.aim(Vec3 from, Vec3 target) -> float[]{yaw, pitch}`. The aim is at the player's chest: their position plus 1.0 block.

- [ ] **Step 1: Write the failing test**

`WatchedCaptureClientGameTest`:
- Make a flat creative world at noon. Stand the player on open ground.
- Call `WatchedCapture.requestLocal` with a spot 12 blocks behind and 2 to the side, at standing height.
- Write the image to `screenshots/watched_spike.png`.
- Assert that:
  - an image arrived within 20 ticks;
  - `ShotCapture.hiddenFramesShownForTests == 0`;
  - pixels near the centre differ from the sky and the ground colour (the body is drawn).
- Then measure. Record 200 ordinary frame times (`Minecraft.getFrameTimeNs` or a `System.nanoTime` delta in the frame hook), then 20 frames that each take a hidden shot, and log the median and 95th percentile of each.
- Repeat with the HUD hidden, in third person, and with the inventory screen open.

- [ ] **Step 2: Run it and check that it fails**

Run: `./gradlew :fabric:runClientGameTest -PclientTests=WatchedCapture --console=plain`
Expected: compilation fails (`WatchedCapture` doesn't exist).

- [ ] **Step 3: Implement**

- Generalise `beginCapture` and split `renderHidden` out of `takeTimerShot`, without changing the timer's behaviour.
- `WatchedCapture` queues one request and runs it from `onWorldRendered` on the next frame, after the player's own view is drawn, as the timer shot does.

- [ ] **Step 4: Run it, and the tripod tests, and check that they pass**

Run: `./gradlew :fabric:runClientGameTest -PclientTests=WatchedCapture,FlashAndTripod,TripodMultiplayer --console=plain`
Expected: all pass. Look at `watched_spike.png`: the player's body is in frame.

- [ ] **Step 5: Report to the owner and wait**

Send the owner:
- the picture;
- the frame-time numbers for each of the four conditions;
- a recommendation.

The numbers are from software rendering in the test machine, so they overstate the cost on a real GPU. Give the ratio of capture frames to ordinary frames as well as the absolute times. If a capture frame costs more than about twice an ordinary one, propose a remedy before going on: a smaller off-screen target, or a lower render distance for that frame only. Do not start Task 3 until the owner says go.

- [ ] **Step 6: Commit**

`git commit -m "Watched photos: a hidden frame from any point near the player (spike)"`

---

### Task 2: Watched prints: the day on `PhotoData`, the worn look and the line on the back; the found photos taken out

**Files:**
- Modify:
  - `PhotoData.java`: `record PhotoData(UUID id, FilmType type, Optional<Integer> watchedDay)`, plus a two-argument constructor for ordinary photos.
  - `ModCodecs.java`:
    - `PHOTO`: `Codec.INT.optionalFieldOf("watched_day")`;
    - `PHOTO_STREAM`: `ByteBufCodecs.optional(ByteBufCodecs.VAR_INT)`.
  - `FoundPrints` → `WornPrints`:
    - `static boolean isWorn(PhotoData photo)` (the day is present);
    - `paper(PhotoData)`.
    - The asset-picture half is removed: every picture now comes from the server.
  - `FoundPhoto` → `WornPhoto`: id `filmcamera:worn_photo`. Update `items/photo.json` and the registration in `FilmCameraClient`.
  - Every paper choice takes the `PhotoData` instead of the id. To find them all, grep `FoundPrints.` and `PrintPaper.draw(` and `onPaper(`:
    - `PrintPaper.draw`
    - `PhotoTextures.onPaper` and `developingOnPaper`, with the mounted texture cached by id (a watched id is always worn)
    - `HeldPhotoRendererMixin`
    - the item frame renderer
    - `PhotoScreen` (its factories pass the `PhotoData`)
    - `AlbumScreen`
  - The line on the back goes in `PhotoItem` (tooltip), `PhotoScreen` and `AlbumScreen` (hover). It uses `WatchedPrints.note(PhotoData)`, the language key `filmcamera.watched.note` = `"Day %s"`.
  - `en_us.json`: remove the `filmcamera.found.*.note` lines; add `filmcamera.watched.note`.
- Create: `common/src/main/java/filmcamera/watched/WatchedPrints.java`:
  - `static ItemStack print(UUID id, int day)`
  - `static Optional<Component> note(PhotoData photo)`
  - `static int day(long gameTime)`, which returns `gameTime / 24000 + 1`
- Remove:
  - `FoundPhotos`, `FoundLoot` and their registration
  - the 14 pictures, `found_shots/`, and the ageing in `found_photos.py`
  - `FoundScenesClientGameTest` and its Gradle property (in `fabric/build.gradle`)
  - the found tests
  - the README's found photographs section
- Keep: `photo_print_found.png` (renamed `photo_print_worn.png`), `photo_found` icon (renamed `photo_worn`), `found_wear.py`, `photo_print_found.py`, `photo_found_icon.py` (renamed to match).
- Test:
  - `common/src/test/java/filmcamera/photo/PhotoDataCodecTest.java`
  - `common/src/test/java/filmcamera/watched/WatchedPrintsTest.java`
  - `fabric/src/gametest/java/filmcamera/test/client/WatchedPrintsClientGameTest.java`, replacing `FoundPrintsClientGameTest`

- [ ] **Step 1: Write the failing tests**

- `PhotoDataCodecTest`:
  - an old `{id, type}` decodes with an empty day;
  - a day survives a codec round trip and a stream round trip;
  - an ordinary photo encodes without the field.
- `WatchedPrintsTest`:
  - `day(0) == 1`, `day(23999) == 1`, `day(24000) == 2`.
- `WatchedPrintsClientGameTest`:
  - Save a developed test photo into the server's store and give the player `WatchedPrints.print(id, 14)`.
  - Hold it, open the photo screen, put it in a frame, add it to an album, open the album and hover, then take it out of the album.
  - Take screenshots `watched_held`, `watched_screen`, `watched_frame` and `watched_album`.
  - Assert that:
    - `WornPrints.paper(photo)` is the worn paper everywhere;
    - the item model condition is true;
    - the tooltip contains `Day 14`;
    - the stack taken back out of the album equals the one put in;
    - an ordinary print of a different photo still has the clean paper and no day line.

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :common:test --tests 'filmcamera.photo.PhotoDataCodecTest' --tests 'filmcamera.watched.*' --console=plain`
Expected: compilation fails.

- [ ] **Step 3: Implement**

Make the changes listed under Files. Keep the torn corner see-through in hand and in a frame, as `PaperMount` already does.

- [ ] **Step 4: Run the tests and check that they pass**

Run: `./gradlew :common:test :fabric:runClientGameTest -PclientTests=WatchedPrints,PhotoView,FramesAndAlbum --console=plain`
Expected: all pass. Look at the four screenshots.

- [ ] **Step 5: Commit**

`git commit -m "Watched photos: prints that carry the day they were taken, on worn paper with the line on the back; the found photographs taken out"`

---

### Task 3: The aged look

**Files:**
- Create:
  - `common/src/main/java/filmcamera/film/Tear.java`: `static boolean torn(double xUnits, double yUnits)`, the same polygon as `found_wear.py`. A unit test checks a few points against the paper PNG's alpha.
  - `common/src/main/java/filmcamera/film/Ageing.java`: `static int[] age(int[] argb, int size, long seed)`. A Java port of the explorer's ageing in `found_photos.py`, at the strength of `explorer_1` to `explorer_3`. The player must stay easy to make out. It does:
    - yellowing, lifted blacks and drained colour;
    - one or two stain rings, a crease, worn edges and foxing;
    - grain;
    - alpha 0 where `Tear.torn` says.
- Modify: `PhotoStore.develop(UUID id, FilmLook look, boolean aged)`. The existing two-argument form passes `false`. When `aged` is true, `Ageing.age` runs after `FilmProcessor.develop`, with the same seed.
- Modify: `PhotoDeveloper.develop` gains the same flag, passed through.
- Test: `common/src/test/java/filmcamera/film/AgeingTest.java`, `TearTest.java`

- [ ] **Step 1: Write the failing tests**

`AgeingTest`:
- the same input and seed give the same output;
- size and length are unchanged;
- torn pixels have alpha 0 and every other pixel alpha 255;
- the mean luminance of a mid-grey input stays within 15 % (the picture stays readable);
- a black input comes out lifted (no pixel below 20 in any channel).

- [ ] **Step 2: Run, implement, run again**

Run: `./gradlew :common:test --tests 'filmcamera.film.*' --console=plain`. It fails, then passes once implemented.

Also write `build/aged_preview.png` from `FilmProcessor.main`'s sample path (or a small main of its own), and look at it next to an old aged explorer picture from git history:

```bash
git show efa8147:common/src/main/resources/assets/filmcamera/textures/photo/found/explorer_2.png > /tmp/explorer_2.png
```

- [ ] **Step 3: Commit**

`git commit -m "Watched photos: the aged look, applied when a watched picture is developed"`

---

### Task 4: Waiting pictures

**Files:**
- Create:
  - `common/src/main/java/filmcamera/watched/WaitingPictures.java`, pure Java. Dimensions are keyed by their id string.
    - `record Picture(UUID id, long takenAt, String dimension, double x, double y, double z)`
    - `List<UUID> add(UUID player, Picture picture)`: returns the ids dropped over the cap, oldest first.
    - `Optional<Picture> takeOldest(UUID player, String dimension, long now, long minAgeTicks)`: removes it.
    - `boolean isFull(UUID player, String dimension)`
    - `static final int CAP = 8`
    - a `Codec<WaitingPictures>`
  - `common/src/main/java/filmcamera/watched/WatchedData.java`: a `SavedData` wrapping it.
    - `static final SavedDataType<WatchedData> TYPE`, with id `filmcamera:watched`.
    - `static WatchedData get(MinecraftServer)`, from `server.getDataStorage()`.
    - Changes call `setDirty()`.
- Test: `common/src/test/java/filmcamera/watched/WaitingPicturesTest.java`

- [ ] **Step 1: Write the failing tests**

- Nine adds in one dimension keep the newest 8 and return the first id.
- Adds in two dimensions don't crowd each other.
- `takeOldest` returns the oldest that is at least `minAgeTicks` old, and only from that dimension.
- `takeOldest` gives empty for a picture under a day old.
- A picture taken is gone. A second call gives the next.
- Another player's pictures are never returned.
- A codec round trip keeps everything.

- [ ] **Step 2: Run, implement, run again**

Run: `./gradlew :common:test --tests 'filmcamera.watched.WaitingPicturesTest' --console=plain`

- [ ] **Step 3: Commit**

`git commit -m "Watched photos: each player's waiting pictures, per dimension, kept with the world"`

---

### Task 5: Where the camera stands

**Files:**
- Create: `common/src/main/java/filmcamera/watched/Viewpoints.java`
  - `interface World`:
    - `boolean isAir(BlockPos)`
    - `boolean isSolidFloor(BlockPos)`
    - `boolean isLoaded(BlockPos)`
    - `boolean clearLine(Vec3 from, Vec3 to)`
    - `int skyLight(BlockPos)`
    - `boolean underLeaves(BlockPos)`
  - `static Optional<Vec3> pick(World world, Vec3 playerFeet, float playerYaw, RandomSource random)`
  - `static World of(ServerLevel level)`: uses `level.clip` with `ClipContext.Block.COLLIDER` and `Fluid.NONE` for the line.
- Rules (from the spec):
  - about 30 candidates, 8 to 24 blocks away;
  - outside a 100° cone round the look direction;
  - standing height above a solid floor;
  - air at the eye and the block below it;
  - chunk loaded;
  - a clear line from the eye (feet + 1.62) to the player's head and to their chest.
  - Score higher for shade (low sky light), leaves overhead, and up to 3 blocks above the player. Pick at random among the best 3.
- Test: `common/src/test/java/filmcamera/watched/ViewpointsTest.java`, with a small array-backed `World`.

- [ ] **Step 1: Write the failing tests**

- On open flat ground a spot is found. It is behind or beside the player (angle to look direction > 50°), 8 to 24 blocks away, and its eye is in air over a solid floor.
- Enclosed in a 3 x 3 stone room, nothing is found.
- With a wall between the player and every spot behind them, no spot behind the wall is chosen.
- An unloaded area is never chosen.
- The same seed gives the same spot.

- [ ] **Step 2: Run, implement, run again**

Run: `./gradlew :common:test --tests 'filmcamera.watched.ViewpointsTest' --console=plain`

- [ ] **Step 3: Commit**

`git commit -m "Watched photos: a hidden spot behind the player with a clear view of them"`

---

### Task 6: Taking a picture, end to end

**Files:**
- Modify: `ModPayloads.java`. Add:
  - `WatchedRequestPayload(UUID requestId, Vec3 pos)`, server to client;
  - `WatchedBusyPayload(UUID requestId)`, client to server;
  - `WatchedBeginPayload(UUID requestId, int totalChunks, int totalBytes)`, client to server. The chunks reuse `ShotChunkPayload`'s shape in a `WatchedChunkPayload`, so camera uploads and watched uploads never share an assembler.
- Modify: `ShotCapture.upload` is split. The crop and scale to 256 (`toPhotoPixels(NativeImage)`) and the chunked send (`sendChunks(begin, chunk)`) can then be reused.
- Modify: `FilmCameraConfig`: the four `watched*` fields, clamped (min ≥ 1, max ≥ min, one-in ≥ 1).
- Create: `common/src/main/java/filmcamera/watched/WatchedShots.java`
  - **Per-player state in memory:** next attempt tick, join tick, and at most one permit `{requestId, dimension, pos, untilTick}`. It is cleared on leave.
  - **Each server tick, per player:**
    - Skip if `!config.watchedPhotos`.
    - Skip if spectator, dead, sleeping, riding, gliding, under 5 minutes since joining, or a permit is out.
    - Skip if `WatchedData` is full for this dimension.
    - Otherwise, when the next attempt tick has come, run `Viewpoints.pick`:
      - if a spot is found, record a permit (`untilTick = now + 100`) and send the request;
      - if not, retry in 60 s.
    - After a request, the next attempt is `now + random(min, max) minutes`.
  - **Busy:** drop the permit and retry in 60 s.
  - **Upload:** a separate `ShotService` with `new UploadGuard(0, 6)`. `begin` succeeds only with a live permit matching the request id. On completion:
    - check the permit again;
    - use it up;
    - pick `UUID.randomUUID()` and call `saveRaw`;
    - develop on `ServerPhotos.developer(server)` with `FilmLook.forType(COLOR)` and `aged = true`;
    - on `DEVELOPED`, add to `WatchedData` with the game time, the permit's dimension and pos, and delete any ids it drops from the store.
  - Clean up on leave and on server stop.
- Modify: `WatchedCapture`. On a request:
  - if a screen is open (other than chat) or the game is paused, send busy;
  - else render from `pos`, aimed at the player's chest, with a 50 mm lens. That is the camera's normal field of view: check `CameraState`.
  - Upload through the shared helpers.
- Register in `FilmCamera` and `FilmCameraClient`.
- Test:
  - `common/src/gametest/java/filmcamera/test/WatchedShotGameTest.java` (server, both loaders). It drives `WatchedShots` directly with fake uploads, as `ShotGameTest` does.
  - `fabric/src/gametest/java/filmcamera/test/client/WatchedShotClientGameTest.java`

- [ ] **Step 1: Write the failing tests**

`WatchedShotGameTest` (each a `@ModGameTest`):
- An upload with no permit is refused, and nothing is stored.
- An upload for a permit that has expired is refused.
- An upload with another player's request id is refused.
- A second upload on a used permit is refused.
- A good upload is developed (`isDeveloped`), aged, and listed for that player in that dimension with the right game time.
- With `watchedPhotos = false`, no request is ever sent over 10 simulated attempts.
- With the dimension's list full, no request is sent.

`WatchedShotClientGameTest`:
- Shorten the timer through a test hook on `WatchedShots`.
- Play in a flat world for the shortened interval.
- Assert that:
  - a picture is listed in `WatchedData` for the player;
  - its developed PNG exists and isn't uniform;
  - `hiddenFramesShownForTests == 0`.
- Open the inventory at the moment of the request and assert that it was answered busy and retried.

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :fabric:runGameTest --console=plain`, then `./gradlew :fabric:runClientGameTest -PclientTests=WatchedShot --console=plain`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run them and check that they pass**

Run the same commands again, then `./gradlew :neoforge:runGameTest --console=plain`.
Expected: all pass. Look at the developed picture from the client test.

- [ ] **Step 5: Commit**

`git commit -m "Watched photos: the server asks, the player's game takes the picture unseen, and it is kept aged"`

---

### Task 7: Found in chests

**Files:**
- Create: `common/src/main/java/filmcamera/watched/WatchedLoot.java`
  - **`WatchedPhotoFunction extends LootItemConditionalFunction`:**
    - `MapCodec` with `commonFields` only;
    - registered as `filmcamera:watched_photo` in `BuiltInRegistries.LOOT_FUNCTION_TYPE` through the mod's `Registrar`.
    - `run(stack, context)` gives `ItemStack.EMPTY` unless all of these hold: the config is on, `context.getOptionalParameter(LootContextParams.THIS_ENTITY)` is a `ServerPlayer`, and `WaitingPictures.takeOldest(player, context.getLevel().dimension(), now, 24000)` gives a picture. Then it returns `WatchedPrints.print(id, WatchedPrints.day(picture.takenAt()))` and marks the data dirty.
  - **Pool:** one roll, `LootItem.lootTableItem(ModItems.PHOTO).apply(watchedPhoto())` weight 1, and `EmptyLootItem` weight `watchedChestOneIn - 1`.
    - The chance is read when tables load. A change takes effect on `/reload` or restart. Say so in the config's comment.
  - **Tables:** added through `Platform.onLootTableLoad` → `addPool`.
    - Overworld:
      - `chests/abandoned_mineshaft`
      - `chests/shipwreck_supply`, `chests/shipwreck_map`, `chests/shipwreck_treasure`
      - `chests/desert_pyramid`, `chests/jungle_temple`
      - `chests/pillager_outpost`, `chests/igloo_chest`
      - `chests/stronghold_corridor`, `chests/stronghold_library`
      - `chests/woodland_mansion`, `chests/ancient_city`, `chests/buried_treasure`
    - Nether:
      - `chests/nether_bridge`
      - `chests/bastion_treasure`, `chests/bastion_other`, `chests/bastion_bridge`, `chests/bastion_hoglin_stable`
    - End: `chests/end_city_treasure`.
    - Both: `chests/ruined_portal`.
    - Check each id against 26.3's `BuiltInLootTables` and drop any that don't exist, noting it in the commit.
- Check in the 26.3 sources (`./gradlew genSources`) that a chest opened by a player passes the player as `THIS_ENTITY` when its loot is unpacked (`RandomizableContainer.unpackLootTable`), and that an empty stack from a function is dropped rather than put in a slot. Write both facts into `docs/notes/26.3-facts.md`.
- Test: `common/src/gametest/java/filmcamera/test/WatchedLootGameTest.java`

- [ ] **Step 1: Write the failing tests**

Each test sets up waiting pictures directly in `WatchedData` and opens a chest by unpacking its loot table for a mock player, as vanilla does when a player opens it:
- An Overworld chest with `watchedChestOneIn = 1`, opened by player A with a two-day-old Overworld picture, holds exactly that print. It has the right day, and the picture leaves A's list.
- The same with a Nether picture only: no print.
- A Nether fortress chest in the Nether, with a Nether picture: the print.
- Player B opens it: no print. A's list is unchanged.
- A picture under a day old: no print.
- Unpacked with no player (hopper style): no print, and the list is unchanged.
- Config off: no print.
- With the default chance, 2,000 unpacks with endless pictures give a rate within 0.09 to 0.16.

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :fabric:runGameTest --console=plain`
Expected: compilation fails.

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run on both loaders and check that they pass**

Run: `./gradlew :fabric:runGameTest :neoforge:runGameTest --console=plain`

- [ ] **Step 5: Commit**

`git commit -m "Watched photos: found in structure chests in the dimension they were taken in, by the player they show"`

---

### Task 8: README, play check and the full suite

**Files:**
- Modify:
  - `README.md`: a short "Watched" section, written for players, that doesn't give the mystery away. Add the config fields to the config section.
  - `docs/superpowers/specs/2026-12-10-watched-photos-design.md`: note the plan's ruling on `PhotoData`.

- [ ] **Step 1: Play check**

`./gradlew :fabric:runClient` with the timer shortened through the config (`watchedMinMinutes = watchedMaxMinutes = 1` and `watchedChestOneIn = 1`).
- Walk about in the Overworld for a few minutes, then go to the Nether and back.
- Fast-forward a day with `/time add 24000`.
- Open fresh structure chests in each dimension: `/place structure` for a ruined portal, a fortress and a shipwreck.
- Check that:
  - nothing showed while pictures were taken;
  - each print is from its chest's dimension, aged, on worn paper, with the day;
  - an album keeps it.
- Send the owner screenshots.

- [ ] **Step 2: Run the full suite**

Run: `./gradlew build :fabric:runGameTest :neoforge:runGameTest :fabric:runClientGameTest --console=plain`
Expected: all pass.

- [ ] **Step 3: Commit, then hand over for the owner's review**

`git commit -m "Watched photos: README and play check"`
