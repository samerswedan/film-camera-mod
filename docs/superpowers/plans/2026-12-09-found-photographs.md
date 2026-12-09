# Found Photographs Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Old prints, ancient and the explorer's, found in vanilla loot. Each one shows a pre-made, aged picture on worn paper, with its own icon and an optional handwritten note.

**Architecture:** A found photo is an ordinary `ModItems.PHOTO` print. Its fixed `PhotoData` id is one of a shipped list in `common` (`FoundPhotos`). The server adds found prints to vanilla loot through a new platform hook. The client recognises found ids and loads their pictures from mod assets instead of asking the server. Every draw path picks the worn paper by id. The pictures are shot in game by an opt-in client game test, then aged by a `tools/` script.

**Tech Stack:** Java 25, Minecraft 26.3, Fabric (loot API v3 `LootTableEvents.MODIFY`) and NeoForge 26.3.0.118 (`LootTableLoadEvent`), shared `common` module, Mixin, JUnit 5, Fabric game tests and client game tests, Python 3 with Pillow for textures.

**Spec:** `docs/superpowers/specs/2026-12-09-found-photographs-design.md`

## Global Constraints

- Minecraft 26.3, Fabric and NeoForge from the shared `common` module. The loot hook must work on both loaders.
- Photos are 256 x 256 (`PhotoImages.SIZE`).
- A found photo is `ModItems.PHOTO` with `ModComponents.PHOTO = PhotoData(id, type)`. Everything about it (picture, paper, icon, note) follows from `PhotoData` alone.
- Fixed id: `UUID.nameUUIDFromBytes("filmcamera:found/<name>".getBytes(StandardCharsets.UTF_8))`.
- Ancient photos are `FilmType.BLACK_AND_WHITE`. The explorer's photos are `FilmType.COLOR`.
- Found prints carry neither develop mark (`ModComponents.UNDEVELOPED`, `ModComponents.DEVELOPING`).
- Pictures live at `assets/filmcamera/textures/photo/found/<name>.png`, worn paper at `textures/misc/photo_print_found.png`. The paper has the same size and margin as `photo_print.png` (64 x 64; the paper shows 7/128 of the photo's width past each edge). Notes are lang keys `filmcamera.found.<name>.note`. Resource packs can replace all of them.
- A missing picture file shows blank worn paper. A missing note key shows no note.
- Brushed suspicious blocks give one item, so archaeology gets one entry inside vanilla's pool, never an extra pool. Chests get an extra pool.
- Loot placement:
  - ancient photos: `archaeology/trail_ruins_rare`, `archaeology/desert_pyramid` and `chests/ancient_city`;
  - explorer's early photos: `chests/abandoned_mineshaft`, `chests/shipwreck_supply` and `chests/ruined_portal`;
  - explorer's last photos: `chests/ancient_city`.
- Anti-goals:
  - jump scares or any fright outside the pictures;
  - found prints that look like the player's own;
  - any change to the player's own prints;
  - crowding out vanilla loot;
  - pictures that look drawn.
- The owner reviews every picture and note before they ship. Nothing is pushed or merged without the owner asking.

## Review Focus

- **A found print taken out of an album or an item frame, or a stack spawned by `/give` with only `PhotoData`, must still look found.** The worn paper, icon, picture and note must not depend on any extra component. Task 3 pins this with a client test that sets only `PHOTO`.
- **A found picture file that is missing (deleted by a resource pack, or not shot yet) must show blank worn paper, never Minecraft's purple missing texture, in hand, in a frame, on the photo screen and in the album.** Task 3 pins this with a client test using the list's id for a name with no PNG.
- **A data pack that replaces a vanilla table we hook must be left alone on Fabric.** Only built-in sources are edited (`source.isBuiltin()`). NeoForge's event can't tell the source apart, so a replaced table gets photos too (a ruling, not a defect). Task 2 pins the Fabric side by reading the handler's check.
- **A found print must never start developing in:** not in an inventory, not held, not in either hand, not after `PrintDeveloping.apply`. Task 2's game test calls `apply` on a found print, held and not held, and asserts that no mark appears.
- **The torn corner must be see-through in hand and in a frame, not filled with clean paper or black.** The photo PNG must carry alpha 0 at the tear, and `PaperMount.copyPhoto` must keep it. Task 3 pins this with a unit test on `PaperMount.mount` with a transparent photo pixel.

---

## File Structure

- `common/src/main/java/filmcamera/found/FoundPhotos.java`: the list (name, set, order, film type), ids, lookup by id, the note key and a print stack.
- `common/src/main/java/filmcamera/found/FoundLoot.java`: builds the chest pool and the archaeology entry, and maps vanilla tables to the photos allowed there.
- `common/src/main/java/filmcamera/mixin/LootPoolAccessor.java`: lets NeoForge add an entry to an existing pool.
- `common/src/main/java/filmcamera/platform/Platform.java`: adds `onBuiltinLootTable` and `LootTableEditor`.
- `fabric/.../FabricPlatform.java` and `neoforge/.../NeoForgePlatform.java`: implement the hook.
- `common/src/client/java/filmcamera/client/photo/FoundPrints.java`: client view of a found id (asset picture, which paper, note).
- Modified client paths: `PhotoTextures` (picture and on-paper), `PrintPaper` (paper by id), `HeldPhotoRendererMixin` (paper by stack), `PhotoScreen` (note line), `AlbumScreen` (note hover), `PhotoItem` (tooltip note).
- `common/src/client/java/filmcamera/client/photo/FoundPhoto.java`: item model condition `filmcamera:found_photo`.
- Tools:
  - `tools/textures/found_wear.py`: the shared tear shape;
  - `tools/textures/photo_print_found.py`: the worn paper;
  - `tools/textures/photo_found_icon.py`: the icon;
  - `tools/textures/found_photos.py`: the ageing;
  - `tools/textures/found_shots/<name>.png`: raw shots, kept so the ageing can be run again.
- `fabric/src/gametest/java/filmcamera/test/client/FoundScenesClientGameTest.java`: opt-in scene shooting.

---

### Task 1: The found-photo list

**Files:**
- Create: `common/src/main/java/filmcamera/found/FoundPhotos.java`
- Test: `common/src/test/java/filmcamera/found/FoundPhotosTest.java`

**Interfaces:**
- Produces:
  - `enum FoundPhotos.Set { ANCIENT, EXPLORER_EARLY, EXPLORER_LAST }`
  - `record FoundPhotos.Photo(String name, Set set, int order, FilmType type)` with:
    - `UUID id()`
    - `String noteKey()`, which returns `"filmcamera.found." + name + ".note"`
    - `PhotoData data()`
  - `static List<Photo> all()` (in order)
  - `static List<Photo> in(Set set)`
  - `static Optional<Photo> byId(UUID id)`
  - `static UUID id(String name)`
  - `static ItemStack print(Photo photo)`: `ModItems.PHOTO` with `PHOTO` set and no develop marks. It lives in `FoundPhotos` but `ModItems` is touched only inside this method, so the unit test never loads registries.

- [ ] **Step 1: Write the failing tests**

```java
@Test void idIsNameBasedUuidOfTheFoundPath() {
	assertEquals(UUID.nameUUIDFromBytes("filmcamera:found/ancient_1".getBytes(StandardCharsets.UTF_8)), FoundPhotos.id("ancient_1"));
}
@Test void listHasSixAncientAndEightExplorerInOrder() {
	assertEquals(6, FoundPhotos.in(Set.ANCIENT).size());
	assertEquals(4, FoundPhotos.in(Set.EXPLORER_EARLY).size());
	assertEquals(4, FoundPhotos.in(Set.EXPLORER_LAST).size());
	// names ancient_1..ancient_6, explorer_1..explorer_8; orders strictly increasing within each set
}
@Test void filmTypeFollowsTheSet() { /* ANCIENT → BLACK_AND_WHITE; both explorer sets → COLOR */ }
@Test void byIdFindsEveryPhotoAndNothingElse() {
	for (Photo p : FoundPhotos.all()) assertEquals(Optional.of(p), FoundPhotos.byId(p.id()));
	assertEquals(Optional.empty(), FoundPhotos.byId(UUID.randomUUID()));
}
@Test void idsAreUnique() { /* all() ids collected to a Set have size all().size() */ }
@Test void noteKey() { assertEquals("filmcamera.found.explorer_3.note", FoundPhotos.byId(FoundPhotos.id("explorer_3")).orElseThrow().noteKey()); }
```

- [ ] **Step 2: Run it and check that it fails**

Run: `./gradlew :common:test --tests filmcamera.found.FoundPhotosTest`
Expected: compilation FAIL, `FoundPhotos` not found.

- [ ] **Step 3: Implement `FoundPhotos`**

- explorer_1 to explorer_4 are `EXPLORER_EARLY`; explorer_5 to explorer_8 are `EXPLORER_LAST`.
- `byId` uses a map built once from `all()`.

- [ ] **Step 4: Run it and check that it passes**

Run: `./gradlew :common:test --tests filmcamera.found.FoundPhotosTest`
Expected: PASS.

- [ ] **Step 5: Commit**

`git commit -m "Found photos: the list of shipped old prints and their fixed ids"`

---

### Task 2: Found prints in vanilla loot

**Files:**
- Create: `common/src/main/java/filmcamera/found/FoundLoot.java`, `common/src/main/java/filmcamera/mixin/LootPoolAccessor.java`
- Modify:
  - `common/src/main/resources/filmcamera.mixins.json` (add `LootPoolAccessor`)
  - `Platform.java`
  - `fabric/src/main/java/filmcamera/fabric/FabricPlatform.java`
  - `neoforge/src/main/java/filmcamera/neoforge/NeoForgePlatform.java`
  - the common mod init (where `PrintDeveloping.register()` is called), to call `FoundLoot.register()`
- Test: `common/src/gametest/java/filmcamera/test/FoundGameTest.java` (`@ModGameTest` methods)

**Interfaces:**
- Consumes: `FoundPhotos.in(Set)` and `FoundPhotos.print(Photo)` from Task 1.
- Produces:
  - `Platform.onBuiltinLootTable(BiConsumer<ResourceKey<LootTable>, LootTableEditor> listener)`
  - `interface Platform.LootTableEditor`, with:
    - `void addPool(LootPool pool)`
    - `void addToEveryPool(LootPoolEntryContainer.Builder<?> entry)`
  - `FoundLoot`:
    - `static final int CHEST_ONE_IN = 10`
    - `static LootPool chestPool(List<FoundPhotos.Photo> photos)`
    - `static LootPoolEntryContainer.Builder<?> archaeologyEntry(List<FoundPhotos.Photo> photos)`
    - `static void edit(ResourceKey<LootTable> key, Platform.LootTableEditor editor)`
    - `static void register()`

**Ruling (plan vs spec):** the spec puts found loot in `data/filmcamera/loot_table/found/` JSON tables. In 26.3, nested table entries hold `Holder<LootTable>`, and our own tables aren't registered yet when vanilla's are modified. So the entries are built in Java (`LootItem` of `ModItems.PHOTO` + `SetComponentsFunction.setComponent(ModComponents.PHOTO, photo.data())`, through `Holder.direct` where 26.3's builders want a holder). The cost is that data packs can't retune found loot. The spec's resource-pack requirement covers images and notes, which stay overridable.

- **Chest pool:** one roll. Each photo has weight 1, plus `EmptyLootItem.emptyItem()` with weight `(CHEST_ONE_IN - 1) * photos.size()`, so a found print appears in 1 chest in 10.
- **Archaeology entry:** one entry of weight 1 (like one of vanilla's weight-1 sherds). It is `NestedLootTable.inlineLootTable` of a table with one pool of the photos, each weight 1.
- **`edit` mapping:**

  | Table | Change |
  |---|---|
  | `archaeology/trail_ruins_rare`, `archaeology/desert_pyramid` | `addToEveryPool(archaeologyEntry(ANCIENT))` |
  | `chests/ancient_city` | `addPool(chestPool(ANCIENT + EXPLORER_LAST))` |
  | `chests/abandoned_mineshaft`, `chests/shipwreck_supply`, `chests/ruined_portal` | `addPool(chestPool(EXPLORER_EARLY))` |
  | any other table | untouched |

- **Fabric:** `LootTableEvents.MODIFY` acts only when `source.isBuiltin()`.
  - `addPool`: `builder.pool(pool)`.
  - `addToEveryPool`: `builder.modifyPools(p -> p.add(entry))`.
- **NeoForge:** `LootTableLoadEvent` on the game bus.
  - `addPool`: `table.addPool(pool)`.
  - `addToEveryPool`: rebuild each pool's entry list with the entry appended, through `LootPoolAccessor` (`@Accessor("entries")` getter, plus `@Mutable @Accessor("entries")` setter taking a new `List`).
  - The pools are reached with NeoForge's `getPool(name)`, after reading the pool names from the table; if the patched `LootTable` offers no way to list them, add `@Accessor("pools")` on a `LootTableAccessor` in the same mixin file set.
  - Ruling: NeoForge's event can't tell built-in tables from data-pack replacements, so both get photos.

- [ ] **Step 1: Write the failing game tests**

Roll the real reloaded tables from the server: `level.getServer().reloadableRegistries().getLootTable(key)`, with `LootParams` for the table's param set and a seeded `RandomSource`.

```java
@ModGameTest void ancientCityChestsSometimesHoldAFoundPrint(GameTestHelper h) {
	// 2000 rolls of chests/ancient_city: rolls that hold a found print are between 6% and 15%;
	// every found print's id is in ANCIENT or EXPLORER_LAST
}
@ModGameTest void earlyExplorerChestsHoldOnlyEarlyPhotos(GameTestHelper h) {
	// 2000 rolls each of abandoned_mineshaft, shipwreck_supply, ruined_portal: rate 6%..15%, ids only EXPLORER_EARLY
}
@ModGameTest void brushingGivesOneItemAndSometimesAnAncientPhoto(GameTestHelper h) {
	// 2000 rolls of archaeology/desert_pyramid: each roll yields exactly 1 stack;
	// found-print rate between 7% and 16% (1 in 9 entries); ids only ANCIENT.
	// 2000 rolls of archaeology/trail_ruins_rare: exactly 1 stack each, found rate > 0 and < 12%, ids only ANCIENT
}
@ModGameTest void otherTablesAreUntouched(GameTestHelper h) { /* 500 rolls of chests/simple_dungeon: no found print */ }
@ModGameTest void aFoundPrintNeverDevelopsIn(GameTestHelper h) {
	// FoundPhotos.print(any): has PHOTO, has neither UNDEVELOPED nor DEVELOPING;
	// PrintDeveloping.apply(stack, 1000, true) and apply(stack, 1000, false): still neither mark
}
```

Each test does its rolls in one tick and calls `h.succeed()`; game tests time out after 20 ticks. A "found print" is a stack whose `PHOTO` id passes `FoundPhotos.byId(...).isPresent()`.

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :fabric:runGameTest --console=plain`
Expected: the four loot tests FAIL (no found prints rolled). `aFoundPrintNeverDevelopsIn` passes already, because `print` sets no marks; that is expected.

- [ ] **Step 3: Add the hook to `Platform`**

Add the hook and the `LootTableEditor` interface to `Platform`. Implement it in `FabricPlatform` and `NeoForgePlatform` as above, and add `LootPoolAccessor` to `filmcamera.mixins.json`.

- [ ] **Step 4: Implement `FoundLoot` and call `FoundLoot.register()`**

`register()` is `Platform.get().onBuiltinLootTable(FoundLoot::edit)`. Call it from mod init.

- [ ] **Step 5: Run them on both loaders and check that they pass**

Run: `./gradlew :fabric:runGameTest :neoforge:runGameTest --console=plain`
Expected: "All N required tests passed" on both. If the NeoForge project has no game test run, `./gradlew :neoforge:build` must succeed and the ledger notes that NeoForge loot is verified only by compilation plus Task 6's manual check.

- [ ] **Step 6: Commit**

`git commit -m "Found photos: found in ancient city, mineshaft, shipwreck and ruined portal chests, and rarely brushed up at trail ruins and desert pyramids"`

---

### Task 3: Found prints look old: their pictures, worn paper and icon

**Files:**
- Create:
  - `tools/textures/found_wear.py`
  - `tools/textures/photo_print_found.py` → `common/src/main/resources/assets/filmcamera/textures/misc/photo_print_found.png`
  - `tools/textures/photo_found_icon.py` → `.../textures/item/photo_found.png`
  - `tools/textures/found_photos.py` (its `--placeholder` mode only)
  - `.../models/item/photo_found.json`
  - `common/src/client/java/filmcamera/client/photo/FoundPrints.java`
  - `common/src/client/java/filmcamera/client/photo/FoundPhoto.java`
- Modify:
  - `PhotoTextures.java` (`resolve`, `onPaper`)
  - `PrintPaper.java`
  - `PrintLook.java` (only if needed for the paper choice)
  - `HeldPhotoRendererMixin.java`
  - `PhotoFrameRenderer.java` (only if it hard-codes the paper)
  - `assets/filmcamera/items/photo.json`
  - `FilmCameraClient.java` (register the condition)
- Test:
  - `common/src/test/java/filmcamera/photo/PaperMountTest.java` (add a case)
  - `fabric/src/gametest/java/filmcamera/test/client/FoundPrintsClientGameTest.java`

**Interfaces:**
- Consumes: `FoundPhotos.byId`, `FoundPhotos.Photo` and `FoundPhotos.print` from Task 1.
- Produces:
  - `FoundPrints.PAPER = FilmCamera.id("textures/misc/photo_print_found.png")`
  - `static boolean isFound(UUID id)`
  - `static Identifier paper(UUID id)`: `PAPER` for found ids, else `PhotoTextures.PRINT_PAPER`
  - `static Optional<Identifier> picture(UUID id)`:
    - empty when the id isn't found;
    - else the asset `FilmCamera.id("textures/photo/found/<name>.png")` if the resource manager has it;
    - else `PhotoTextures.PLACEHOLDER`;
    - the existence check is cached per id and cleared with `PhotoTextures.clear()`
  - `record FoundPhoto() implements ConditionalItemModelProperty` with `ID = FilmCamera.id("found_photo")`, true when the stack's `PHOTO` id is found.

**The tear:**
- `found_wear.py` defines one torn-corner polygon in print units (0..142, the held map's 128 + 2 x 7). The builder picks the corner and shape; it takes roughly a 22-unit bite.
- It also defines `torn(x_units, y_units) -> bool`.
- The paper script makes those texels alpha 0.
- Task 5's ageing script makes the matching photo pixels alpha 0, converting photo pixel (px, py) to units as `7 + px * 128 / 256`.
- The rest of the paper follows `photo_print.py` (64 x 64, the same 7/128 margin), aged further: darker yellowing, foxing stains, a few more nicks, the tear's edge a fibrous lighter line.

**Icon:** one dog-eared, yellowed print, 16 x 16, in the style of `photo_icon.py` (the builder's call, per the spec: ancient and explorer's share it). `photo.json` becomes a condition `filmcamera:found_photo`: when true, `item/photo_found`; when false, the existing black-and-white condition unchanged.

- **Picture:** `PhotoTextures.resolve(id)` returns `FoundPrints.picture(id)` first when it is present, so no request ever goes to the server for found ids.
- **On paper:** `onPaper(id)` for a found id reads the asset PNG through the resource manager into a `NativeImage` and mounts it with `PaperMount.mount` on the found paper's pixels. Load the found paper the way `loadPaper` loads the clean one, in a separate cache. A missing asset gives `FoundPrints.PAPER` itself.
- **`PrintPaper.draw`:** the `UUID` overload passes `FoundPrints.paper(id)`. The `Identifier` overload gains a paper parameter: `draw(graphics, Identifier photo, Identifier paper, x, y, size)`. `PhotoScreen` and every other caller pass the paper for their print's id.
- **Held print:** the mixin keeps `FILMCAMERA_PRINT` and adds `FILMCAMERA_FOUND_PRINT = RenderTypes.text(FoundPrints.PAPER)`, chosen when the held stack's `PHOTO` id is found.

- [ ] **Step 1: Write the failing tests**

Unit test, in `PaperMountTest`:

```java
@Test void transparentPhotoPixelsStayTransparentWhenMounted() {
	// photo 4x4 all 0xFF112233 except pixel (0,0) = 0x00000000; paper 4x4 all 0xFFEEEEEE;
	// mount(...)[margin(4) * size(4) + margin(4)] == 0x00000000
}
```

Client test, `FoundPrintsClientGameTest`:
- give the player `FoundPhotos.print(ancient_1)` and a found print whose PNG is absent;
- hold each, view each on the photo screen, put one in an item frame and one in an album;
- take screenshots `found_held`, `found_held_missing`, `found_screen`, `found_frame` and `found_album`;
- assert on the client:
  - `FoundPrints.paper(id)` equals `FoundPrints.PAPER`;
  - `PhotoTextures.get(missingId)` equals `PhotoTextures.PLACEHOLDER`;
  - `PhotoTextures.state(id)` is still not requested (no `PhotoRequestPayload` was sent for found ids);
  - the item model condition is true for the found stack and false for a player's print.

Until Task 5 ships pictures, add one placeholder test PNG, `textures/photo/found/ancient_1.png`: a flat sepia 256 x 256 with the tear's alpha. This task creates `tools/textures/found_photos.py` with only its `--placeholder` mode; Task 5 adds the ageing and replaces the image.

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :common:test --tests filmcamera.photo.PaperMountTest :fabric:runClientGameTest --console=plain`
Expected:
- The new mount test passes already, because `copyPhoto` copies alpha. That is fine: it pins the behaviour.
- `FoundPrintsClientGameTest` fails to compile (no `FoundPrints`).

- [ ] **Step 3: Write and run the scripts**

Write `found_wear.py`, `photo_print_found.py` and `photo_found_icon.py`, run them to produce the PNGs, and add the `photo_found` model.

- [ ] **Step 4: Implement the client classes**

Implement `FoundPrints` and `FoundPhoto`, change the draw paths, update `photo.json`, and register the condition.

- [ ] **Step 5: Run the tests and check that they pass**

Run: `./gradlew :common:test :fabric:runClientGameTest --console=plain`
Expected: all pass. Look at the five screenshots in `fabric/build/run/clientGameTest/screenshots`. The worn paper and tear show in each; the tear is see-through in hand and in the frame; the missing print shows blank worn paper, not purple.

- [ ] **Step 6: Commit**

`git commit -m "Found photos: shown from the mod's own pictures on worn, torn paper, with their own icon"`

---

### Task 4: Notes on the back

**Files:**
- Modify:
  - `PhotoItem.java` (`appendHoverText`)
  - `PhotoScreen.java`
  - `AlbumScreen.java`
  - `common/src/main/resources/assets/filmcamera/lang/en_us.json` (placeholder notes for explorer_1 and explorer_5, replaced in Task 5)
- Test: extend `FoundPrintsClientGameTest`

**Interfaces:**
- Consumes: `FoundPhotos.byId`, `Photo.noteKey()`, `FoundPrints.isFound`.
- Produces: `static Optional<Component> FoundPhotos.note(UUID id)`: `Component.translatable(noteKey)` when `Language.getInstance().has(noteKey)`, else empty. It lives in common so the item tooltip can use it.

- **Tooltip:** after the film-type line, the note in `ChatFormatting.GRAY, ChatFormatting.ITALIC`.
- **Photo screen:** the private constructor becomes `PhotoScreen(Supplier<Identifier> photo, Supplier<@Nullable UUID> id)`. Every factory passes the id of the print it shows. Under the picture, centred, one line in grey italic (`0xFFA0A0A0`), at `picture bottom + margin + 6`, clipped with `font.plainSubstrByWidth` to the picture's width.
- **Album:** when the mouse is inside a page's photo rectangle and `FoundPhotos.note(entry.photo().id())` is present, call `graphics.setTooltipForNextFrame(font, note, mouseX, mouseY)`. Do not put the note into the caption.

- [ ] **Step 1: Write the failing tests**

Add these to `FoundPrintsClientGameTest`:
- `FoundPhotos.note(id("explorer_1"))` is present and its string matches the lang line.
- `FoundPhotos.note(id("ancient_1"))` is empty (no key).
- The tooltip lines of `FoundPhotos.print(explorer_1)` (via `stack.getTooltipLines`) contain the note, and those of a player's print do not.
- Screenshots `found_note_screen` and `found_note_album` (mouse moved over the album photo).

- [ ] **Step 2: Run them and check that they fail**

Run: `./gradlew :fabric:runClientGameTest --console=plain`
Expected: FAIL to compile (`FoundPhotos.note` missing).

- [ ] **Step 3: Implement the notes**

Implement `note`, the tooltip, the photo screen line and the album hover, and add the two placeholder lang lines.

- [ ] **Step 4: Run them and check that they pass**

Run: `./gradlew build :fabric:runGameTest :fabric:runClientGameTest --console=plain`
Expected: all pass. In the screenshots, the note sits under the picture, and the album shows it as a tooltip with the caption untouched.

- [ ] **Step 5: Commit**

`git commit -m "Found photos: the explorer's notes on the back, in the tooltip, under the picture and on hover in the album"`

---

### Task 5: Shoot and age the scenes

**Files:**
- Create:
  - `fabric/src/gametest/java/filmcamera/test/client/FoundScenesClientGameTest.java`
  - the ageing in `tools/textures/found_photos.py`
  - `tools/textures/found_shots/<name>.png` (14 raw shots)
  - `assets/filmcamera/textures/photo/found/<name>.png` (14 aged)
- Modify: `en_us.json` (seven explorer notes; explorer_8 has none)

**Interfaces:**
- Consumes: `FoundPhotos.all()`, `found_wear.torn` (Task 3), and the mod's camera flow as `ShootingClientGameTest` drives it.

**The shooting test:**
- It returns at once unless the system property `filmcamera.shootFoundScenes` is `true`. Pass it via the Loom run config's JVM args, read from a Gradle property `-PshootFoundScenes`, so `runClientGameTest` normally skips it.
- For each scene:
  - build it with server commands: `/place structure` or `/place template` for vanilla structures, then `/fill`, `/setblock` and `/summon` with `NoAI:1b` for figures;
  - set the time and weather;
  - teleport the player to the scene's pose;
  - shoot with the camera exactly as `ShootingClientGameTest` does;
  - develop the shot with the server's `PhotoStore.develop(id, look)` for the scene's film type;
  - copy `developedPng(id)` to `tools/textures/found_shots/<name>.png`.
- Each scene is one small method; the scene list is data at the top of the file.

**`found_photos.py <shots_dir> <out_dir> [--placeholder]`:** deterministic, seeded by name.
- **Ancient:**
  - deep brown sepia toning;
  - a vignette fading nearly to paper at the edges;
  - a fine crack network like a glass plate;
  - soft loss of contrast.
- **Explorer:**
  - yellowing;
  - one or two water-stain rings;
  - a crease across the middle (a light line with a darker shadow edge);
  - edge wear;
  - explorer_5 to explorer_8 progressively worse: more stains, a missing flake that shows paper colour, heavier fading.
- **Every photo:** alpha 0 where `found_wear.torn` is true.
- **`--placeholder`:** writes the flat sepia test image used in Task 3.

**Starting scenes** (the builder's call; the owner reviews and can change any):

| Name | Scene | Note (explorer only) |
|---|---|---|
| ancient_1 | An ancient city whole, deepslate halls lit by soul lanterns, no sculk | |
| ancient_2 | The city's great frame (the "portal" structure) with a crowd of villagers in front | |
| ancient_3 | Trail ruins as a living town: clean terracotta, lit windows, paths | |
| ancient_4 | A desert pyramid freshly built, villagers at its base | |
| ancient_5 | A whole nether portal lit in a garden, the kind that are ruins now | |
| ancient_6 | Builders at work on a deepslate tower, scaffolding | |
| explorer_1 | Mineshaft entrance with a rail cart and a lantern | "Found the first plate wedged under a rail cart. A city I've never seen." |
| explorer_2 | A shipwreck on a beach at dusk | "The captain kept two plates in his chest. Same city, different street." |
| explorer_3 | A ruined portal, its obsidian half fallen | "This is the one from the plate. Nobody has lit it in a long time." |
| explorer_4 | A trail-ruins dig site at camp, brushes and lanterns | "Dug the third plate up myself. They built here before the sand came." |
| explorer_5 | A deep cave; at the edge of the light a dark, tall figure (a NoAI enderman or a dark armor stand) | "Third night below. The lanterns we left keep going out." |
| explorer_6 | Sculk spreading across the floor towards the camera | "It wasn't here yesterday. I'm sure it wasn't." |
| explorer_7 | The ancient city in ruins; the same figure, far off between pillars | "The city from the plates. It's all still here. So is something else." |
| explorer_8 | Blurred and tilted; a dark shape close; half the frame dark | |

explorer_8's blur and tilt come from the shot pose and a stronger ageing pass, never a drawn overlay.

- [ ] **Step 1: Write the shooting test and check it skips by default**

Write the test, then run `./gradlew :fabric:runClientGameTest --console=plain`.
Expected: all pass, and no new files appear in `tools/textures/found_shots`.

- [ ] **Step 2: Shoot the scenes**

Run: `./gradlew :fabric:runClientGameTest -PshootFoundScenes --console=plain`
Expected: 14 PNGs, 256 x 256, in `tools/textures/found_shots`. Look at each and reshoot any that miss the scene.

- [ ] **Step 3: Write `found_photos.py` and age the shots**

Write it, then run `python tools/textures/found_photos.py tools/textures/found_shots common/src/main/resources/assets/filmcamera/textures/photo/found`.
Expected: 14 aged PNGs with the tear's alpha. Look at each.

- [ ] **Step 4: Add the notes and run the full build**

Add the seven explorer notes to `en_us.json` (explorer_8 has none), replacing Task 4's placeholders. Run the full build: `./gradlew build :fabric:runGameTest :fabric:runClientGameTest --console=plain`.
Expected: all pass.

- [ ] **Step 5: Commit, then hand over for review**

`git commit -m "Found photos: the ancient and the explorer's pictures, shot in game and aged, with the explorer's notes"`. Then send the owner the 14 pictures and the notes for review, before the branch is finished.

---

### Task 6: README and a play check

**Files:**
- Modify: `README.md`

- [ ] **Step 1: Add a short "Found photographs" section to the README**

Say where they turn up, that they are old and come on worn paper, and that resource packs can replace the pictures and notes. Don't spoil the story.

- [ ] **Step 2: Play check**

Run `./gradlew :fabric:runClient` and `/loot give @s loot minecraft:chests/ancient_city` a few dozen times. Expected: an occasional found print, with its icon, note, worn paper in hand and see-through tear.

- [ ] **Step 3: Commit**

`git commit -m "README: found photographs"`
