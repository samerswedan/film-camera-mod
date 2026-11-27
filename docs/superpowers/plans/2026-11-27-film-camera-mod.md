# Film Camera Mod Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Fabric mod for Minecraft 26.3 that adds a film camera. Players load film, shoot, develop at a sulfur/cinnabar cauldron, print at a darkroom table, and show the prints in item frames and albums. It works on multiplayer servers.

**Architecture:** Pure-Java cores hold the logic and are unit-tested without Minecraft: the film data model, the film-look image processor, the photo file store, packet chunking and rate limiting. A thin Minecraft layer covers items, components, cauldrons, the darkroom menu and networking, tested with Fabric GameTests. A client layer handles capture, the viewfinder, the texture cache, screens and item-frame rendering, checked by hand in `runClient`. The server owns all photos and develops them with the film look. Clients upload raw shots and download developed photos on demand.

**Tech Stack:** Java 25, Gradle + Fabric Loom (`net.fabricmc.fabric-loom`, non-obfuscated 26.x), Fabric Loader + Fabric API for 26.3, JUnit 5, Fabric GameTest API, `javax.imageio` for PNG on the server, Gson for config.

**Spec:** `docs/superpowers/specs/2026-11-27-film-camera-mod-design.md`. The film-look reference code is `docs/superpowers/specs/2026-11-27-film-looks-mockup.html` (the `develop()` function and the `looks.warm` / `looks.bw` entries).

## Global Constraints

- Minecraft Java **26.3**, Fabric only. No NeoForge/Forge.
- **Java 25** toolchain. The machine has Java 23, so Task 1 installs Temurin 25.
- Mod id `filmcamera`, display name "Film Camera", Java root package `filmcamera` (client code in `filmcamera.client`).
- The mod is required on server **and** every client.
- Photos are exactly **256×256**.
- Every roll holds **16 shots** by default (config `shotsPerRoll`).
- Developing uses **one water level** per roll. Printing uses **one paper** per print, paper only.
- All player-facing text goes through `assets/filmcamera/lang/en_us.json`. No hard-coded English in code.
- MIT license. Exposure (MIT, github.com/mortuusars/Exposure) is credited in the README, and any file or section copied from it keeps its copyright notice.
- Version-specific Minecraft code stays in the MC/client layers. Pure cores (`filmcamera.film`, `filmcamera.photo`, `filmcamera.net` logic classes) import nothing from `net.minecraft`.
- Server files: `<world>/data/filmcamera/photos/raw/<uuid>.png` (undeveloped) and `<world>/data/filmcamera/photos/<uuid>.png` (developed).
- No photo is ever sent to a client unless it has been developed.

## Review Focus

1. **A shot whose upload never finishes** (player disconnects, switches item, or packets stop mid-upload). The roll must not lose a shot, and the half-received data must be dropped after a timeout. Pinned in Task 5 (`assemblerTimesOut`) and Task 7 (`incompleteUploadConsumesNoShot`).
2. **Server restart between shooting and developing.** Raw photos and roll contents must survive, and developing after restart works. Pinned in Task 4 (`storeSurvivesReopen`) and Task 8 (`developAfterReloadWorks`).
3. **Missing or corrupt photo file on disk** (someone deleted files). Clients show a blank paper placeholder, and nothing crashes or retries forever. Pinned in Task 4 (`corruptRawIsReportedNotThrown`) and Task 9 (`missingPhotoMarksPlaceholder`).
4. **A wall of 50+ framed photos loading at once.** Requests are deduplicated and sending is paced, so the player isn't disconnected. Pinned in Task 5 (`sendQueuePacesChunks`) and Task 9 (`cacheRequestsEachIdOnce`).
5. **A hostile or broken client upload** (wrong size image, too many chunks, oversized data, no camera or full roll). It must be rejected with no frame added and no large allocation. Pinned in Task 5 (`assemblerRejectsOversize`) and Task 7 (`rejectsWrongSizeImage`, `rejectsWhenRollFull`).

---

### Task 1: Toolchain, scaffold and 26.3 facts

**Files:**
- Create: `settings.gradle`, `build.gradle`, `gradle.properties`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `.gitignore`, `LICENSE` (MIT)
- Create: `src/main/java/filmcamera/FilmCamera.java`, `src/client/java/filmcamera/client/FilmCameraClient.java`
- Create: `src/main/resources/fabric.mod.json`, `src/main/resources/assets/filmcamera/lang/en_us.json`, `src/main/resources/filmcamera.mixins.json`, `src/client/resources/filmcamera.client.mixins.json`
- Create: `src/test/java/filmcamera/SmokeTest.java`, `src/gametest/java/filmcamera/test/SmokeGameTest.java`
- Create: `README.md`, `docs/notes/26.3-facts.md`

**Interfaces:**
- Produces: `filmcamera.FilmCamera.MOD_ID = "filmcamera"`, `static Identifier id(String path)` (use the 26.3 Mojang name for resource ids; it was `ResourceLocation` before 1.21.11). Commands: `./gradlew build`, `./gradlew test`, `./gradlew runGametest`, `./gradlew runClient`, `./gradlew runServer`.

- [ ] **Step 1: Install JDK 25.** Run `winget install EclipseAdoptium.Temurin.25.JDK`, then `"C:/Program Files/Eclipse Adoptium/jdk-25*/bin/java" -version`. Expected: `openjdk version "25`.
- [ ] **Step 2: Scaffold from the current Fabric template for 26.3.** Get the exact Loom, Loader and Fabric API versions from fabricmc.net/develop. Use split client/main source sets, pin Gradle's JVM to the JDK 25 path in `gradle.properties` (`org.gradle.java.home`), add JUnit 5 (`useJUnitPlatform()`), and enable Fabric's GameTest source set (`fabricApi { configureTests { ... } }` or the 26.3 equivalent) so `./gradlew runGametest` exists. `FilmCamera.onInitialize` logs `Film Camera loaded`.
- [ ] **Step 3: Write `SmokeTest.modIdIsFilmcamera`** (`assertEquals("filmcamera", FilmCamera.MOD_ID)`) and `SmokeGameTest` (one empty test that succeeds).
- [ ] **Step 4: Run `./gradlew build test runGametest`.** Expected: BUILD SUCCESSFUL, 1 unit test passed, GameTest reports all tests passed.
- [ ] **Step 5: Run `./gradlew runClient`, create a creative world, and quit.** Expected: the log contains `Film Camera loaded` and no errors.
- [ ] **Step 6: Record 26.3 facts in `docs/notes/26.3-facts.md`.** From the decompiled 26.3 sources (Loom `genSources`), write down: the exact item ids a player gets from sulfur caves (plain sulfur item or block, and plain cinnabar drop), the `Identifier` class name, the cauldron interaction API (`CauldronInteraction` maps), the item-definition file format (`assets/<ns>/items/*.json`), how `ItemFrameRenderer` renders maps, how `LecternBlock` decides what it accepts, and the client hook for rendering the world without the HUD into a readable framebuffer. Later tasks look names up here.
- [ ] **Step 7: README skeleton** with what the mod is, build commands, an Exposure credit line, and an empty "Replacing the camera model" heading.
- [ ] **Step 8: Commit** `chore: scaffold Fabric 26.3 mod with tests and gametests`.

---

### Task 2: Film roll data model (pure)

**Files:**
- Create: `src/main/java/filmcamera/film/FilmType.java`, `src/main/java/filmcamera/film/FilmRollContents.java`
- Test: `src/test/java/filmcamera/film/FilmRollContentsTest.java`

**Interfaces:**
- Produces: `enum FilmType { BLACK_AND_WHITE("bw"), COLOR("color"); String serializedName(); static FilmType bySerializedName(String) }`.
- Produces: `record FilmRollContents(FilmType type, List<UUID> frames, int capacity)` (immutable copy of `frames`): `static FilmRollContents empty(FilmType type, int capacity)`, `int shotsLeft()`, `boolean isFull()`, `boolean isEmpty()`, `FilmRollContents withFrame(UUID id)` (throws `IllegalStateException` when full).

- [ ] **Step 1: Write failing tests**
```java
@Test void emptyRollHasAllShots() { var r = FilmRollContents.empty(FilmType.COLOR, 16); assertEquals(16, r.shotsLeft()); assertTrue(r.isEmpty()); assertFalse(r.isFull()); }
@Test void withFrameAppendsAndIsImmutable() { var r = FilmRollContents.empty(FilmType.BLACK_AND_WHITE, 2); var id = UUID.randomUUID(); var r2 = r.withFrame(id); assertEquals(List.of(id), r2.frames()); assertEquals(0, r.frames().size()); assertEquals(1, r2.shotsLeft()); }
@Test void fullRollRejectsFrame() { var r = FilmRollContents.empty(FilmType.COLOR, 1).withFrame(UUID.randomUUID()); assertTrue(r.isFull()); assertThrows(IllegalStateException.class, () -> r.withFrame(UUID.randomUUID())); }
@Test void serializedNamesRoundTrip() { for (var t : FilmType.values()) assertEquals(t, FilmType.bySerializedName(t.serializedName())); }
```
- [ ] **Step 2: Run `./gradlew test --tests '*FilmRollContentsTest*'`.** Expected: FAIL (classes missing).
- [ ] **Step 3: Implement `FilmType` and `FilmRollContents`.**
- [ ] **Step 4: Run the same command.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: film roll data model`.

---

### Task 3: Film look processor (pure)

**Files:**
- Create: `src/main/java/filmcamera/film/FilmLook.java`, `src/main/java/filmcamera/film/FilmProcessor.java`
- Test: `src/test/java/filmcamera/film/FilmProcessorTest.java`

**Interfaces:**
- Produces: `record FilmLook(double soften, double halation, double saturation, double contrast, double[] shadowTint, double[] highlightTint, double lift, double fade, double vignette, double grain, double[] monoWeights /* null for color */, double[] levels /* null if unused */)` with constants `FilmLook.COLOR_WARM` and `FilmLook.BLACK_AND_WHITE`, and `static FilmLook forType(FilmType)`.
- Produces: `static int[] FilmProcessor.develop(int[] argb, int size, FilmLook look, long seed)` returns a new opaque ARGB array of `size*size`. It is deterministic for equal inputs and seed.

Parameter values (from the owner-approved mockup):

| | soften | halation | sat | contrast | shadowTint | highlightTint | lift | fade | vignette | grain | mono | levels |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| COLOR_WARM | 0.35 | 0.9 | 0.92 | 0.2 | 0.03,0.03,0 | 1.12,1.03,0.82 | 0.06 | 0.97 | 0.35 | 0.03 | — | — |
| BLACK_AND_WHITE | 0.3 | 0 | 1 | 0.5 | 0,0,0 | 1,1,1 | 0.03 | 0.98 | 0.45 | 0.04 | 0.5,0.44,0.06 | 0.3,0.8 |

The algorithm is a straight port of the mockup's `develop()`: box-blur mix → halation (bright mask >0.86, double box blur radius 5, added R:1, G:0.35, B:0.1) → mono+levels → saturation → smoothstep contrast → shadow/highlight tints → lift/fade → vignette → grain (Gaussian, midtone-weighted, plus chroma noise ×0.35 for color). Use `java.util.SplittableRandom(seed)` for the noise. Date stamp and light leak are not ported.

- [ ] **Step 1: Write failing tests** (helper `solid(int argb)` makes a 256×256 array, and `avg(int[] px, int channelShift)` gives a mean):
```java
@Test void sameSeedSameOutput() { int[] in = scene(); assertArrayEquals(FilmProcessor.develop(in,256,FilmLook.COLOR_WARM,7), FilmProcessor.develop(in,256,FilmLook.COLOR_WARM,7)); }
@Test void differentSeedDifferentGrain() { int[] in = solid(0xFF808080); assertFalse(Arrays.equals(FilmProcessor.develop(in,256,FilmLook.COLOR_WARM,1), FilmProcessor.develop(in,256,FilmLook.COLOR_WARM,2))); }
@Test void outputIsOpaqueAndSized() { int[] out = FilmProcessor.develop(scene(),256,FilmLook.BLACK_AND_WHITE,3); assertEquals(256*256, out.length); for (int p : out) assertEquals(0xFF, p >>> 24); }
@Test void blackAndWhiteIsGray() { int[] out = FilmProcessor.develop(scene(),256,FilmLook.BLACK_AND_WHITE,3); for (int p : out) { int r=(p>>16)&255,g=(p>>8)&255,b=p&255; assertEquals(r,g); assertEquals(g,b); } }
@Test void colorWarmsMidGray() { int[] out = FilmProcessor.develop(solid(0xFF999999),256,FilmLook.COLOR_WARM,3); assertTrue(avg(out,16) - avg(out,0) > 8); }
@Test void blacksAreLifted() { int[] out = FilmProcessor.develop(solid(0xFF000000),256,FilmLook.COLOR_WARM,3); assertTrue(avgCenter(out) > 8); }
@Test void cornersDarkerThanCenter() { int[] out = FilmProcessor.develop(solid(0xFFB0B0B0),256,FilmLook.BLACK_AND_WHITE,3); assertTrue(avgCorner(out) < avgCenter(out) - 10); }
@Test void halationReddensAroundBrightSpot() { int[] in = solid(0xFF404040); fillSquare(in, 120,120,16, 0xFFFFFFFF); int[] out = FilmProcessor.develop(in,256,FilmLook.COLOR_WARM,3); int ring = out[(128)*256 + 142]; assertTrue(((ring>>16)&255) - (ring&255) > 15); }
@Test void rejectsWrongLength() { assertThrows(IllegalArgumentException.class, () -> FilmProcessor.develop(new int[10],256,FilmLook.COLOR_WARM,1)); }
```
`scene()` is any deterministic colorful test image (e.g. a gradient).
- [ ] **Step 2: Run `./gradlew test --tests '*FilmProcessorTest*'`.** Expected: FAIL.
- [ ] **Step 3: Implement `FilmLook` and `FilmProcessor.develop`** as described above.
- [ ] **Step 4: Run the tests.** Expected: PASS. If a threshold assertion fails, compare against the mockup's output on the same input before tuning parameters. The look must match what the owner approved.
- [ ] **Step 5: Add a dev-only main** `FilmProcessor.main(String[] args)` that reads a PNG, writes `<name>-color.png` and `<name>-bw.png`. Run it on a 256×256 screenshot from Task 1's world and eyeball the output against the mockup.
- [ ] **Step 6: Commit** `feat: film look processor matching approved looks`.

---

### Task 4: Photo store (pure, server side)

**Files:**
- Create: `src/main/java/filmcamera/photo/PhotoStore.java`, `src/main/java/filmcamera/photo/PhotoImages.java`
- Test: `src/test/java/filmcamera/photo/PhotoStoreTest.java`

**Interfaces:**
- Consumes: `FilmLook`, `FilmProcessor.develop` (Task 3).
- Produces: `final class PhotoImages { static final int SIZE = 256; static int[] decodePng(byte[] png) /* throws IllegalArgumentException if not a 256×256 PNG */; static byte[] encodePng(int[] argb); }`
- Produces: `final class PhotoStore { PhotoStore(Path root); void saveRaw(UUID id, int[] argb); enum DevelopResult { DEVELOPED, ALREADY_DEVELOPED, MISSING, CORRUPT } DevelopResult develop(UUID id, FilmLook look); boolean isDeveloped(UUID id); Optional<byte[]> developedPng(UUID id); }` The seed is `id.getMostSignificantBits() ^ id.getLeastSignificantBits()`. Writes go to a temp file and are then moved into place. `develop` deletes the raw file after a successful write.

- [ ] **Step 1: Write failing tests** (JUnit `@TempDir Path dir`):
```java
@Test void rawIsNotServed() { var s = new PhotoStore(dir); var id = UUID.randomUUID(); s.saveRaw(id, gray()); assertFalse(s.isDeveloped(id)); assertTrue(s.developedPng(id).isEmpty()); }
@Test void developProducesPngAndRemovesRaw() { var s = new PhotoStore(dir); var id = UUID.randomUUID(); s.saveRaw(id, gray()); assertEquals(DevelopResult.DEVELOPED, s.develop(id, FilmLook.COLOR_WARM)); assertEquals(256*256, PhotoImages.decodePng(s.developedPng(id).orElseThrow()).length); assertFalse(Files.exists(dir.resolve("raw").resolve(id+".png"))); }
@Test void developTwiceIsHarmless() { ...; s.develop(id, FilmLook.COLOR_WARM); assertEquals(DevelopResult.ALREADY_DEVELOPED, s.develop(id, FilmLook.COLOR_WARM)); }
@Test void missingRawReportsMissing() { assertEquals(DevelopResult.MISSING, new PhotoStore(dir).develop(UUID.randomUUID(), FilmLook.COLOR_WARM)); }
@Test void corruptRawIsReportedNotThrown() { var id = UUID.randomUUID(); Files.createDirectories(dir.resolve("raw")); Files.write(dir.resolve("raw").resolve(id+".png"), new byte[]{1,2,3}); assertEquals(DevelopResult.CORRUPT, new PhotoStore(dir).develop(id, FilmLook.COLOR_WARM)); }
@Test void storeSurvivesReopen() { var id = UUID.randomUUID(); new PhotoStore(dir).saveRaw(id, gray()); assertEquals(DevelopResult.DEVELOPED, new PhotoStore(dir).develop(id, FilmLook.BLACK_AND_WHITE)); assertTrue(new PhotoStore(dir).isDeveloped(id)); }
@Test void decodeRejectsWrongSize() { assertThrows(IllegalArgumentException.class, () -> PhotoImages.decodePng(pngOfSize(100,100))); }
```
- [ ] **Step 2: Run `./gradlew test --tests '*PhotoStoreTest*'`.** Expected: FAIL.
- [ ] **Step 3: Implement with `javax.imageio.ImageIO`.**
- [ ] **Step 4: Run the tests.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: server photo store with raw/developed split`.

---

### Task 5: Chunking, upload guard and send pacing (pure)

**Files:**
- Create: `src/main/java/filmcamera/net/Chunks.java`, `ChunkAssembler.java`, `UploadGuard.java`, `SendQueue.java` (all in `src/main/java/filmcamera/net/`)
- Test: `src/test/java/filmcamera/net/ChunksTest.java`, `UploadGuardTest.java`, `SendQueueTest.java`

**Interfaces:**
- Produces: `Chunks.CHUNK_SIZE = 30_000` (under the 32 KiB server-bound limit), `Chunks.MAX_PHOTO_BYTES = 512 * 1024`, `static List<byte[]> Chunks.split(byte[] data, int chunkSize)`.
- Produces: `ChunkAssembler(int totalChunks, int totalBytes, long startedAtMillis)` (throws `IllegalArgumentException` if `totalBytes > MAX_PHOTO_BYTES` or `totalChunks != ceil(totalBytes/CHUNK_SIZE)`). Also `boolean accept(int index, byte[] part)` (true when complete; throws on bad index, duplicate, or overflow), `byte[] result()`, and `boolean isExpired(long nowMillis)` (after 15 s).
- Produces: `UploadGuard(long cooldownMillis, int maxPerMinute)` with `boolean tryBegin(UUID player, long nowMillis)`.
- Produces: `SendQueue<T>(int chunksPerTick)` with `void enqueue(UUID player, T item)` (ignores an item already queued for that player), `List<T> drain(UUID player)` (at most `chunksPerTick` items), `void clear(UUID player)`.

- [ ] **Step 1: Write failing tests**
```java
@Test void splitAndReassembleRoundTrip() { byte[] d = randomBytes(70_001); var parts = Chunks.split(d, Chunks.CHUNK_SIZE); assertEquals(3, parts.size()); var a = new ChunkAssembler(3, d.length, 0); for (int i=0;i<3;i++) assertEquals(i==2, a.accept(i, parts.get(i))); assertArrayEquals(d, a.result()); }
@Test void assemblerRejectsOversize() { assertThrows(IllegalArgumentException.class, () -> new ChunkAssembler(100, Chunks.MAX_PHOTO_BYTES + 1, 0)); }
@Test void assemblerRejectsDuplicateAndOutOfRange() { var a = new ChunkAssembler(2, 40_000, 0); a.accept(0, new byte[30_000]); assertThrows(IllegalArgumentException.class, () -> a.accept(0, new byte[30_000])); assertThrows(IllegalArgumentException.class, () -> a.accept(5, new byte[1])); }
@Test void assemblerRejectsOverflowingPart() { var a = new ChunkAssembler(2, 40_000, 0); assertThrows(IllegalArgumentException.class, () -> a.accept(1, new byte[20_000])); }
@Test void assemblerTimesOut() { var a = new ChunkAssembler(1, 10, 0); assertFalse(a.isExpired(14_999)); assertTrue(a.isExpired(15_001)); }
@Test void guardEnforcesCooldown() { var g = new UploadGuard(1000, 20); var p = UUID.randomUUID(); assertTrue(g.tryBegin(p, 0)); assertFalse(g.tryBegin(p, 500)); assertTrue(g.tryBegin(p, 1000)); }
@Test void guardEnforcesPerMinuteCap() { var g = new UploadGuard(0, 3); var p = UUID.randomUUID(); for (int i=0;i<3;i++) assertTrue(g.tryBegin(p, i)); assertFalse(g.tryBegin(p, 10)); assertTrue(g.tryBegin(p, 60_011)); }
@Test void sendQueuePacesChunks() { var q = new SendQueue<String>(4); var p = UUID.randomUUID(); for (int i=0;i<10;i++) q.enqueue(p, "c"+i); assertEquals(4, q.drain(p).size()); assertEquals(4, q.drain(p).size()); assertEquals(2, q.drain(p).size()); }
@Test void sendQueueDedupes() { var q = new SendQueue<String>(10); var p = UUID.randomUUID(); q.enqueue(p, "a"); q.enqueue(p, "a"); assertEquals(1, q.drain(p).size()); }
```
- [ ] **Step 2: Run `./gradlew test --tests 'filmcamera.net.*'`.** Expected: FAIL.
- [ ] **Step 3: Implement the four classes.**
- [ ] **Step 4: Run the tests.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: packet chunking, upload guard, send pacing`.

---

### Task 6: Items, components, recipes, config, placeholder art, and loading film

**Files:**
- Create: `src/main/java/filmcamera/registry/ModItems.java`, `ModComponents.java`, `ModBlocks.java` (darkroom table registered here, behaviour comes in Task 10)
- Create: `src/main/java/filmcamera/item/CameraItem.java`, `FilmRollItem.java`, `PhotoItem.java`, `AlbumItem.java` (album stub; behaviour in Task 12)
- Create: `src/main/java/filmcamera/photo/PhotoData.java` (`record PhotoData(UUID id, FilmType type)` + Codec/StreamCodec)
- Create: `src/main/java/filmcamera/config/FilmCameraConfig.java`
- Create: `src/main/resources/data/filmcamera/recipe/*.json`, `data/filmcamera/tags/item/developer_sulfur.json`, `developer_cinnabar.json`
- Create: `src/main/resources/assets/filmcamera/items/*.json`, `models/item/*.json`, `textures/item/*.png`, `models/item/camera.json` (3D placeholder), `textures/item/camera.png`
- Modify: `README.md` ("Replacing the camera model" section), `en_us.json`
- Test: `src/gametest/java/filmcamera/test/ItemsGameTest.java`, `src/test/java/filmcamera/config/FilmCameraConfigTest.java`

**Interfaces:**
- Consumes: `FilmType`, `FilmRollContents` (Task 2).
- Produces: items `camera`, `bw_film_roll`, `color_film_roll` (stack 16), `exposed_bw_film_roll`, `exposed_color_film_roll`, `developed_bw_film`, `developed_color_film`, `photo`, `album` (stack 1), and block item `darkroom_table`.
- Produces: data components `ModComponents.LOADED_FILM: FilmRollContents` (on camera), `ModComponents.FILM_ROLL: FilmRollContents` (on exposed and developed items), `ModComponents.PHOTO: PhotoData`, `ModComponents.ALBUM: AlbumContents` (registered in Task 12). Each has a persistent Codec and a network StreamCodec.
- Produces: `static ItemStack CameraItem.loadFilm(ItemStack camera, ItemStack freshRoll)` (returns leftover), `static ItemStack CameraItem.unloadFilm(ItemStack camera)` (returns the exposed roll, or a fresh roll if no frames were shot, or `EMPTY`), and `static Optional<FilmRollContents> CameraItem.loadedFilm(ItemStack camera)`.
- Produces: `FilmCameraConfig { int shotsPerRoll = 16; long shotCooldownMillis = 1000; int maxUploadsPerMinute = 20; static FilmCameraConfig load(Path file) }` (writes defaults if the file is missing, and falls back to defaults on bad JSON). Global access: `FilmCamera.config()`.
- Produces: item tags `filmcamera:developer_sulfur`, `filmcamera:developer_cinnabar`, filled with the ids recorded in `docs/notes/26.3-facts.md`.

Loading and unloading work like bundles. Click a fresh roll onto a camera in the inventory to load it (only when the camera is empty). Right-click the camera in an inventory slot to unload it into the cursor. Tooltips show the film type and `shots left / capacity`.

Recipes (shaped/shapeless JSON, ingredients from the spec):
- camera: iron ingots + glass pane + stone button + string.
- bw_film_roll ×2: paper + dried kelp + iron nugget.
- color_film_roll ×2: the B&W ingredients + red, green and blue dye.
- darkroom_table: planks + redstone lamp + paper.
- album: book + leather.

Placeholder camera model (spec 5.7): a vanilla JSON item model made of boxes (body, lens barrel, viewfinder bump, shutter button) with a 32×32 texture (dark body, silver trim, black lens) and display transforms for `firstperson_righthand`, `thirdperson_righthand`, `gui`, `ground` and `fixed`. It must open in Blockbench as "Java Block/Item". Other items get flat 16×16 placeholder textures.

- [ ] **Step 1: Write failing tests**
```java
// FilmCameraConfigTest
@Test void missingFileWritesDefaults(@TempDir Path d) { var c = FilmCameraConfig.load(d.resolve("filmcamera.json")); assertEquals(16, c.shotsPerRoll); assertTrue(Files.exists(d.resolve("filmcamera.json"))); }
@Test void badJsonFallsBack(@TempDir Path d) throws Exception { Files.writeString(d.resolve("filmcamera.json"), "{not json"); assertEquals(16, FilmCameraConfig.load(d.resolve("filmcamera.json")).shotsPerRoll); }
// ItemsGameTest
loadFilmSetsLoadedFilm: camera + bw_film_roll → loadedFilm = empty(BLACK_AND_WHITE, 16), roll stack shrinks by 1.
loadFilmRefusedWhenLoaded: second load returns the roll unchanged.
unloadUnshotGivesFreshRoll: unload with 0 frames → bw_film_roll.
unloadShotGivesExposedRoll: camera whose LOADED_FILM has 3 frames → exposed_bw_film_roll with FILM_ROLL of 3 frames; camera now empty.
recipesExist: the recipe manager contains filmcamera:camera, bw_film_roll, color_film_roll, darkroom_table, album.
```
- [ ] **Step 2: Run `./gradlew test runGametest`.** Expected: FAIL.
- [ ] **Step 3: Implement registries, components, items, config, recipes, tags, lang entries and assets.**
- [ ] **Step 4: Run `./gradlew test runGametest`.** Expected: PASS.
- [ ] **Step 5: Run `./gradlew runClient`.** Craft each item in survival, load and unload film by clicking, and look at the camera held, in third person (F5), dropped, in an item frame and in the inventory. Expected: every item has a texture, the camera reads as a camera from all views, and tooltips show `16 / 16` after loading.
- [ ] **Step 6: Open `models/item/camera.json` in Blockbench** (or validate that it is plain vanilla model JSON with `elements`/`faces`/`display`). Finish the README "Replacing the camera model" section with the three paths from spec 5.7 and the box-only limits.
- [ ] **Step 7: Commit** `feat: items, components, recipes, config and placeholder art`.

---

### Task 7: Shooting: server side

**Files:**
- Create: `src/main/java/filmcamera/net/ModPayloads.java` (payload records + registration), `src/main/java/filmcamera/shot/ShotService.java`, `src/main/java/filmcamera/shot/ServerShotHandler.java`, `src/main/java/filmcamera/photo/ServerPhotos.java`
- Test: `src/test/java/filmcamera/shot/ShotServiceTest.java`, `src/gametest/java/filmcamera/test/ShotGameTest.java`

**Interfaces:**
- Consumes: `ChunkAssembler`, `UploadGuard`, `Chunks` (Task 5), `PhotoStore`, `PhotoImages` (Task 4), `CameraItem.loadedFilm`, `ModComponents.LOADED_FILM` (Task 6).
- Produces payloads (C2S): `ShotBeginPayload(UUID shotId, int totalChunks, int totalBytes)` and `ShotChunkPayload(UUID shotId, int index, byte[] data)`.
- Produces: `ServerPhotos.get(MinecraftServer) -> PhotoStore` (rooted at `<world>/data/filmcamera/photos`).
- Produces: `final class ShotService` (pure, no MC imports): `ShotService(UploadGuard guard)`. `boolean begin(UUID player, UUID shotId, int totalChunks, int totalBytes, long now, int shotsLeft)` returns false if `shotsLeft == 0`, the guard refuses, or the sizes are invalid. `Optional<int[]> chunk(UUID player, UUID shotId, int index, byte[] data)` returns decoded pixels when complete, discards the upload on any error or wrong size, and never throws. `void tick(long now)` drops expired uploads. `void disconnect(UUID player)`.
- `ServerShotHandler` builds its `UploadGuard` from `FilmCamera.config().shotCooldownMillis` and `maxUploadsPerMinute`, and wires payloads to `ShotService`. On completion it re-reads the player's main-hand camera. If it still has a loaded, non-full roll, it calls `PhotoStore.saveRaw(shotId, pixels)` and sets `LOADED_FILM = film.withFrame(shotId)`. Otherwise it discards the shot. Every upload uses a fresh UUID (`shotId`), which becomes the photo id.

- [ ] **Step 1: Write failing tests**
```java
// ShotServiceTest (pngBytes(w,h) helper)
@Test void completeUploadReturnsPixels() { var s = new ShotService(new UploadGuard(0, 100)); var p=UUID.randomUUID(); var id=UUID.randomUUID(); byte[] png = pngBytes(256,256); var parts = Chunks.split(png, Chunks.CHUNK_SIZE); assertTrue(s.begin(p,id,parts.size(),png.length,0,5)); Optional<int[]> r = Optional.empty(); for (int i=0;i<parts.size();i++) r = s.chunk(p,id,i,parts.get(i)); assertEquals(256*256, r.orElseThrow().length); }
@Test void rejectsWhenRollFull() { assertFalse(new ShotService(new UploadGuard(0,100)).begin(UUID.randomUUID(), UUID.randomUUID(), 1, 10, 0, 0)); }
@Test void rejectsWrongSizeImage() { ...upload pngBytes(100,100)...; assertTrue(result.isEmpty()); }
@Test void incompleteUploadConsumesNoShot() { begin, send chunk 0 of 2, tick(now+16_000), then chunk(…,1,…) → Optional.empty() }
@Test void unknownShotIdIgnored() { assertTrue(s.chunk(p, UUID.randomUUID(), 0, new byte[5]).isEmpty()); }
// ShotGameTest
shotAddsFrameAndRawFile: mock player holding a loaded camera; drive ServerShotHandler.complete(player, shotId, pixels) → LOADED_FILM has 1 frame, raw file exists.
shotDiscardedWhenCameraSwapped: player's main hand is not a camera at completion → no frame, no raw file.
```
- [ ] **Step 2: Run `./gradlew test runGametest`.** Expected: FAIL.
- [ ] **Step 3: Implement the payloads, `ShotService`, `ServerShotHandler` (register a disconnect hook calling `disconnect`, and a server tick calling `tick`) and `ServerPhotos`.**
- [ ] **Step 4: Run `./gradlew test runGametest`.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: server-side shot upload and frame recording`.

---

### Task 8: Developing at the cauldron

**Files:**
- Create: `src/main/java/filmcamera/block/DeveloperCauldronBlock.java`, `src/main/java/filmcamera/develop/DeveloperInteractions.java`
- Modify: `ModBlocks.java`, `en_us.json`; add blockstates, models and textures for `bw_developer_cauldron` and `color_developer_cauldron` (cauldron with a tinted liquid: dull yellow for B&W, reddish-orange for color)
- Test: `src/gametest/java/filmcamera/test/DevelopGameTest.java`

**Interfaces:**
- Consumes: tags `developer_sulfur` / `developer_cinnabar`, `FILM_ROLL`, exposed and developed items (Task 6), `ServerPhotos`, `PhotoStore.develop`, `FilmLook.forType` (Tasks 3, 4, 7).
- Produces: blocks `filmcamera:bw_developer_cauldron`, `filmcamera:color_developer_cauldron` (layered, levels 1–3, same as a water cauldron).
- Interaction rules (registered into the 26.3 cauldron interaction maps recorded in the facts file):
  - water cauldron (level n) + `developer_sulfur` → `bw_developer_cauldron` (level n), consumes 1 item.
  - `bw_developer_cauldron` (n) + `developer_cinnabar` → `color_developer_cauldron` (n), consumes 1 item.
  - exposed roll on the matching bath → replaced by the developed item with the same `FILM_ROLL`, level −1 (level 0 → plain cauldron), every frame passed to `PhotoStore.develop` with the roll type's look, plus a splash sound.
  - exposed roll on the wrong bath, or cinnabar on plain water → no change, action-bar message `filmcamera.develop.wrong_bath` / `filmcamera.develop.needs_sulfur`.
- Exposed roll tooltips name the bath they need.

- [ ] **Step 1: Write failing GameTests**
```
sulfurMakesBwBath: water cauldron lvl 3 + sulfur → bw_developer_cauldron lvl 3, sulfur count −1.
cinnabarMakesColorBath: bw bath lvl 2 + cinnabar → color bath lvl 2.
cinnabarOnWaterDoesNothing: water stays water, item not consumed.
developBwRoll: saveRaw 2 frames; exposed_bw_film_roll with those frames on bw bath lvl 1 → developed_bw_film with same frames; cauldron becomes plain cauldron; both ids isDeveloped.
wrongBathRefuses: exposed_color_film_roll on bw bath → item unchanged, level unchanged.
developAfterReloadWorks: saveRaw, then create a new PhotoStore on the same dir (simulates restart), develop via bath → isDeveloped.
missingFrameStillDevelopsRoll: one frame id has no raw file → roll still becomes developed; that frame's develop result is MISSING (logged, no crash).
```
- [ ] **Step 2: Run `./gradlew runGametest`.** Expected: FAIL.
- [ ] **Step 3: Implement the blocks and interactions.**
- [ ] **Step 4: Run `./gradlew runGametest`.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: sulfur and cinnabar developer baths`.

---

### Task 9: Photo download, client cache and full-screen view

**Files:**
- Create: `src/main/java/filmcamera/net/PhotoServing.java` (server: request handling plus per-tick paced sending via `SendQueue`)
- Create: `src/client/java/filmcamera/client/photo/PhotoCache.java` (pure request/state logic), `PhotoTextures.java` (wraps the cache into registered dynamic textures), `PhotoScreen.java`
- Modify: `ModPayloads.java`, `PhotoItem.java` (use → opens `PhotoScreen` on the client)
- Test: `src/test/java/filmcamera/client/photo/PhotoCacheTest.java` (add `src/client` to the test classpath if needed, or put `PhotoCache` in `src/main` under `filmcamera.photo.cache`, since it has no MC imports)

**Interfaces:**
- Payloads: C2S `PhotoRequestPayload(UUID id)`. S2C `PhotoChunkPayload(UUID id, int index, int total, int totalBytes, byte[] data)` and `PhotoMissingPayload(UUID id)`.
- Server: on request, if `isDeveloped` it splits the PNG and enqueues the chunks into a `SendQueue` (4 chunks per player per tick). Otherwise it sends `PhotoMissingPayload`. Undeveloped ids are always "missing".
- Produces: `final class PhotoCache { enum State { NONE, REQUESTED, READY, MISSING } State state(UUID id); boolean shouldRequest(UUID id) /* true only on first ask: moves NONE→REQUESTED */; void onChunk(UUID id, int index, int total, int totalBytes, byte[] data) /* uses ChunkAssembler; READY when complete */; Optional<byte[]> png(UUID id); void onMissing(UUID id); void clear(); }`
- Produces: `PhotoTextures.get(UUID id) -> Identifier`, which returns the photo texture when READY and otherwise a placeholder paper texture (`filmcamera:textures/misc/photo_placeholder.png`), requesting the photo if needed. It is cleared on disconnect.

- [ ] **Step 1: Write failing tests**
```java
@Test void cacheRequestsEachIdOnce() { var c = new PhotoCache(); var id = UUID.randomUUID(); assertTrue(c.shouldRequest(id)); for (int i=0;i<50;i++) assertFalse(c.shouldRequest(id)); }
@Test void chunksBecomeReady() { … two chunks … assertEquals(State.READY, c.state(id)); assertArrayEquals(png, c.png(id).orElseThrow()); }
@Test void missingPhotoMarksPlaceholder() { c.shouldRequest(id); c.onMissing(id); assertEquals(State.MISSING, c.state(id)); assertFalse(c.shouldRequest(id)); }
@Test void clearResets() { …; c.clear(); assertEquals(State.NONE, c.state(id)); }
```
- [ ] **Step 2: Run `./gradlew test`.** Expected: FAIL.
- [ ] **Step 3: Implement `PhotoServing`, `PhotoCache`, `PhotoTextures` and `PhotoScreen`** (centered photo, scaled to fit, dark backdrop, Esc closes).
- [ ] **Step 4: Run `./gradlew test`.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: photo download, client cache and photo view`.

(Shots can't be taken from the client until Task 11. Manual checks of this task happen in Task 11, Step 6.)

---

### Task 10: Darkroom table and printing

**Files:**
- Create: `src/main/java/filmcamera/block/DarkroomTableBlock.java`, `DarkroomTableBlockEntity.java`, `src/main/java/filmcamera/print/PrintService.java`, `src/main/java/filmcamera/print/DarkroomMenu.java`
- Create: `src/client/java/filmcamera/client/print/DarkroomScreen.java`
- Modify: `ModBlocks.java`, `en_us.json`, `ModPayloads.java` (if the menu needs button payloads beyond `clickMenuButton`); add block assets (table with a red safelight)
- Test: `src/gametest/java/filmcamera/test/PrintGameTest.java`

**Interfaces:**
- Consumes: developed items, `FILM_ROLL`, `PhotoData`, `ModComponents.PHOTO` (Task 6), `PhotoTextures` (Task 9).
- Produces: `static ItemStack PrintService.print(ItemStack developedFilm, int frameIndex)` returns a `photo` stack with `PhotoData(frames[frameIndex], type)`, or `EMPTY` if the index is out of range or the film isn't developed.
- Menu: slots for film (developed items only), paper (paper only) and output. `selectedFrame` is synced as a data slot. Menu buttons: 0 = previous frame, 1 = next frame, 2 = print (needs paper ≥1 and empty or stackable output, consumes 1 paper). The block entity keeps film and paper when the menu closes. Breaking the block drops its contents.
- Screen: a large positive preview of the selected frame (via `PhotoTextures`) and a strip of neighbor frames shown as negatives (inverted colors), with prev/next/print buttons and a frame counter `3 / 16`.

- [ ] **Step 1: Write failing GameTests**
```
printMakesPhoto: developed_color_film with 3 frames, print index 1 → photo with PhotoData(frames[1], COLOR).
printOutOfRangeIsEmpty: index 3 → EMPTY.
printNeedsDevelopedFilm: exposed roll → EMPTY.
menuPrintConsumesPaper: place table, put film + 2 paper, click button 2 twice → 2 photos (stacked or extracted), paper 0; third click does nothing.
breakingDropsContents: film and paper drop as items.
```
- [ ] **Step 2: Run `./gradlew runGametest`.** Expected: FAIL.
- [ ] **Step 3: Implement the block, block entity, menu, `PrintService` and screen.**
- [ ] **Step 4: Run `./gradlew runGametest`.** Expected: PASS.
- [ ] **Step 5: Commit** `feat: darkroom table printing`.

---

### Task 11: Camera use and capture (client)

**Files:**
- Create: `src/client/java/filmcamera/client/camera/CameraState.java` (raised, zoom), `ViewfinderOverlay.java`, `CameraInput.java`, `ShotCapture.java`
- Modify: `CameraItem.java` (use → raise/lower, shutter sound played server-side on a completed shot), client mixins as needed for FOV and hiding the HUD/hand during capture
- Test: `src/test/java/filmcamera/client/camera/CameraStateTest.java` (pure zoom math; same classpath note as Task 9)

**Interfaces:**
- Consumes: `ShotBeginPayload`, `ShotChunkPayload`, `Chunks.split` (Tasks 5, 7), `PhotoImages.encodePng` (Task 4), `CameraItem.loadedFilm` (Task 6).
- Produces: `final class CameraState { boolean raised; double zoom /* 1.0–4.0 */; void scroll(double delta) /* 0.25 per notch, clamped */; double fovMultiplier() /* 1/zoom */; }`
- Behaviour: right-click with a camera toggles raised. While raised, a viewfinder overlay replaces the crosshair (frame corners, `shotsLeft/capacity`, zoom bar) and the scroll wheel zooms instead of changing slot. Left-click while raised shoots. With no film or a full roll, nothing is captured and the action bar shows `filmcamera.camera.no_film` / `filmcamera.camera.roll_full`, with a dry click sound. A 1 s client cooldown mirrors the server's.
- Capture: render one frame of the world with the HUD, hand and overlay hidden into an offscreen target (hook named in the facts file), read the pixels, center-crop to a square, scale to 256×256 with smooth filtering, `encodePng`, then send begin plus chunks with a fresh `UUID`. The server plays the shutter sound to nearby players when the shot completes.

- [ ] **Step 1: Write failing tests**
```java
@Test void zoomClampsAndSteps() { var s = new CameraState(); s.scroll(1); assertEquals(1.25, s.zoom); for (int i=0;i<40;i++) s.scroll(1); assertEquals(4.0, s.zoom); for (int i=0;i<40;i++) s.scroll(-1); assertEquals(1.0, s.zoom); }
@Test void fovShrinksWithZoom() { var s = new CameraState(); s.zoom = 2.0; assertEquals(0.5, s.fovMultiplier(), 1e-9); }
```
- [ ] **Step 2: Run `./gradlew test`.** Expected: FAIL.
- [ ] **Step 3: Implement `CameraState`, input handling, the overlay and capture.**
- [ ] **Step 4: Run `./gradlew test`.** Expected: PASS.
- [ ] **Step 5: In `runClient` (single-player):** load B&W film and shoot 3 frames, checking the counter goes 16→13. With no film, check the message shows and no file is written. Find the 3 files in `saves/<world>/data/filmcamera/photos/raw/`, open one, and confirm it's a 256×256 view **without** HUD, hand or viewfinder.
- [ ] **Step 6: Continue in the same world:** unload, develop in a sulfur bath, and print at the darkroom table. Confirm the preview shows the B&W look, and that right-clicking the print opens `PhotoScreen` with the look. Repeat with color film and a sulfur+cinnabar bath, and confirm the warm color look. Take screenshots for the record.
- [ ] **Step 7: Commit** `feat: camera viewfinder, zoom and shot capture`.

---

### Task 12: Item frames and albums

**Files:**
- Create: `src/client/java/filmcamera/client/render/PhotoFrameRenderer.java` + a client mixin into the 26.3 item-frame renderer (the map path recorded in the facts file)
- Create: `src/main/java/filmcamera/album/AlbumContents.java` (`record AlbumEntry(PhotoData photo, String caption)`, `record AlbumContents(List<AlbumEntry> entries)`, `MAX = 16`, `MAX_CAPTION = 32`), `src/main/java/filmcamera/album/AlbumMenu.java` or payload-based editing, `src/main/java/filmcamera/album/LecternAlbums.java` + mixin into the lectern's accept/use logic
- Create: `src/client/java/filmcamera/client/album/AlbumScreen.java`
- Modify: `AlbumItem.java`, `ModComponents.java` (`ALBUM`), `ModPayloads.java`, `en_us.json`
- Test: `src/test/java/filmcamera/album/AlbumContentsTest.java`, `src/gametest/java/filmcamera/test/AlbumGameTest.java`

**Interfaces:**
- Consumes: `PhotoData`, `PHOTO` (Task 6), `PhotoTextures` (Task 9).
- Produces: `AlbumContents.withAdded(AlbumEntry)` (throws when 16 entries), `withRemoved(int index)`, `withCaption(int index, String caption)` (trims to 32 chars and strips control characters), and `static AlbumContents EMPTY`.
- Album editing payloads (C2S): `AlbumAddPayload(int slot /* photo slot in player inventory */)`, `AlbumRemovePayload(int index)` (photo goes back to inventory or is dropped), `AlbumCaptionPayload(int index, String caption)`. The server checks the player holds the album.
- Frames: a `photo` in an item frame or glow item frame renders as a flat image covering the frame face like a filled map, following the frame's rotation. Glow frames render at full brightness. The placeholder shows until the photo is loaded.
- Lectern: using an album on an empty lectern places it (same as a book). Using a lectern with an album opens `AlbumScreen` read-only for anyone, with contents sent from the server. Sneak-use takes the album back, like a book.
- AlbumScreen: two photos per page with a caption under each and arrows. In edit mode (held album) it adds "add photo from inventory", "remove" and caption text fields.

- [ ] **Step 1: Write failing tests**
```java
@Test void addUpToSixteen() { var a = AlbumContents.EMPTY; for (int i=0;i<16;i++) a = a.withAdded(entry()); var full = a; assertThrows(IllegalStateException.class, () -> full.withAdded(entry())); }
@Test void captionIsTrimmedAndSanitized() { var a = AlbumContents.EMPTY.withAdded(entry()).withCaption(0, "a\u0007b" + "x".repeat(50)); assertEquals(32, a.entries().get(0).caption().length()); assertFalse(a.entries().get(0).caption().contains("\u0007")); }
@Test void removeShifts() { … add A,B,C; remove 1 → [A,C] }
// AlbumGameTest
albumPlacesOnLectern: lectern + album use → lectern holds album.
bookStillWorksOnLectern: written book still placeable (vanilla behaviour intact).
addPayloadMovesPhotoIntoAlbum: player with album in hand + photo in slot 5 → album has 1 entry, slot 5 empty.
```
- [ ] **Step 2: Run `./gradlew test runGametest`.** Expected: FAIL.
- [ ] **Step 3: Implement the frame rendering, `AlbumContents`, the album payloads and screen, and the lectern support.**
- [ ] **Step 4: Run `./gradlew test runGametest`.** Expected: PASS.
- [ ] **Step 5: In `runClient`:** hang prints in an item frame and a glow frame and rotate them. Fill an album with 3 photos and captions, put it on a lectern, and read it. Expected: the photos fill the frames, glow frames are bright, captions show, and the lectern view is read-only.
- [ ] **Step 6: Commit** `feat: photos in item frames and albums on lecterns`.

---

### Task 13: Multiplayer check, polish and README

**Files:**
- Modify: `README.md` (how to play: recipes, sulfur caves note about pre-26.2 chunks, developing, printing, config keys, camera model section, Exposure credit), `en_us.json` (review every key is used and present)

- [ ] **Step 1: Start a dedicated server** with `./gradlew runServer` (set `online-mode=false` in `run/server.properties`, accept the EULA in `run/eula.txt` only after telling the owner). Then launch two clients with `./gradlew runClient --args="--username Alice"` and `--username Bob` (second copy from a separate run dir if Loom needs one).
- [ ] **Step 2: Alice shoots, develops and prints.** Bob, who joins afterwards, sees Alice's print in a frame and in an album on a lectern. Expected: both see the same image. Bob never receives an undeveloped photo (check the server log for `PhotoMissing` on any probe).
- [ ] **Step 3: Restart the server.** Expected: frames and album still show the photos after reconnect, and a roll shot before the restart develops after it.
- [ ] **Step 4: Hang a wall of 50+ prints** (printing copies is fine) and reconnect Bob. Expected: no disconnect, and photos fill in over a few seconds.
- [ ] **Step 5: Delete one developed PNG** from the server folder and reconnect. Expected: that frame shows the placeholder, no error spam, no crash.
- [ ] **Step 6: Run `./gradlew build test runGametest`.** Expected: all green. The built jar is in `build/libs/filmcamera-<version>.jar`.
- [ ] **Step 7: Finish the README and commit** `docs: README and multiplayer verification`.
