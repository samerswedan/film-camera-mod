# Prints Develop In When First Held: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every print the darkroom makes develops in from blank paper the first time a player holds it, the same for everyone watching, and never again once it has.

**Architecture:** The print stack carries its state as two data components set by the server: `undeveloped` (fresh from the darkroom) and `developing` (the game tick it started). Pure Java in `filmcamera.photo.PrintDevelopment` decides the state changes and the fade's progress from game time. Clients draw a developing print into its own texture, keyed by photo and start tick, so the photo's shared texture (other copies, framed prints) stays whole.

**Tech Stack:** Minecraft 26.3, Fabric + NeoForge (common module), Java 25, JUnit 5, Fabric game tests and client game tests.

**Spec:** `docs/superpowers/specs/2026-12-08-print-develop-in-design.md`

## Global Constraints

- Build and test: `export JAVA_HOME=C:/Users/soswe/.jdks/jdk-25.0.5.1+2` then `./gradlew build :fabric:runGameTest :fabric:runClientGameTest --console=plain`. Run from the repo root, never from inside `fabric/build/run/...` (the run dir is deleted first).
- The fade is unchanged: `PrintFade.blend`, shadows first, highlights last, over 4 s = **80 ticks**.
- Prints without either component are developed (old saves, prints taken out of an album).
- `SeenPhotos`, its test and `filmcamera-seen-photos.txt` are removed.
- Code style: tabs, Javadoc in plain sentences as in the surrounding files; pure classes under `filmcamera.photo` import no Minecraft classes.

## Review Focus

1. **A print moved mid-fade** (to the other hand, a hotbar slot, a chest and back): the fade carries on from the same start tick; it does not restart or jump. → test in Task 2.
2. **A print whose fade ended while nobody held it** (left in a chest or item frame mid-fade, picked up later): it is plain once it is back in a player's inventory, and stacks with finished prints. → test in Task 2.
3. **Shift-clicking several prints out of the darkroom:** they stack together as one undeveloped stack, and holding it develops the whole stack. → test in Task 2.
4. **The photo arrives mid-fade** (download still running when the print is first held): blank paper until it arrives, then the fade at its current progress, not from the start. → Task 3 step.
5. **A fresh print of a shot that is also framed on a wall:** only the held print fades; the framed copy stays whole. → client screenshot in Task 3.

---

### Task 1: Develop state and fade progress, in pure Java

**Files:**
- Create: `common/src/main/java/filmcamera/photo/PrintDevelopment.java`
- Modify: `common/src/main/java/filmcamera/photo/PrintFade.java` (remove `FADE_MILLIS` and `progress`)
- Test: `common/src/test/java/filmcamera/photo/PrintDevelopmentTest.java` (new), `common/src/test/java/filmcamera/photo/PrintFadeTest.java` (drop `progressRunsOverTheFadeTime`)

**Interfaces:**
- Produces:
  - `PrintDevelopment.DEVELOP_TICKS` (`int`, 80)
  - `enum PrintDevelopment.Step { NONE, START, FINISH }`
  - `static Step step(boolean undeveloped, @Nullable Long developingSince, boolean held, long gameTime)`
  - `static double progress(boolean undeveloped, @Nullable Long developingSince, double gameTime)`: 0 for undeveloped, 1 when `developingSince` is null, else `clamp((gameTime - since) / 80, 0, 1)`.

- [ ] **Step 1: Write the failing tests** in `PrintDevelopmentTest`:

```java
@Test void anUndevelopedPrintStartsWhenHeld() {
	assertEquals(Step.START, PrintDevelopment.step(true, null, true, 500));
	assertEquals(Step.NONE, PrintDevelopment.step(true, null, false, 500));
}
@Test void aDevelopingPrintFinishesAfterEightyTicks() {
	assertEquals(Step.NONE, PrintDevelopment.step(false, 100L, true, 179));
	assertEquals(Step.FINISH, PrintDevelopment.step(false, 100L, true, 180));
	assertEquals(Step.FINISH, PrintDevelopment.step(false, 100L, false, 10_000)); // held or not
}
@Test void aPlainPrintNeverChanges() {
	assertEquals(Step.NONE, PrintDevelopment.step(false, null, true, 500));
}
@Test void progressFollowsGameTime() {
	assertEquals(0.0, PrintDevelopment.progress(true, null, 1000), 1e-9);
	assertEquals(0.0, PrintDevelopment.progress(false, 1000L, 1000), 1e-9);
	assertEquals(0.5, PrintDevelopment.progress(false, 1000L, 1040), 1e-9);
	assertEquals(1.0, PrintDevelopment.progress(false, 1000L, 99_999), 1e-9);
	assertEquals(1.0, PrintDevelopment.progress(false, null, 1000), 1e-9);
}
```

- [ ] **Step 2: Run** `./gradlew :common:test --tests filmcamera.photo.PrintDevelopmentTest` (use the module's test task name if it differs). Expected: FAIL, `PrintDevelopment` not found.
- [ ] **Step 3: Implement `PrintDevelopment`** as specified in Interfaces. If a print were somehow both undeveloped and developing, `undeveloped` wins. Remove `FADE_MILLIS` and `progress` from `PrintFade` and the test that used them; fix its class Javadoc to say the fade's timing lives in `PrintDevelopment`.
- [ ] **Step 4: Run** the common unit tests. Expected: PASS (client game tests referencing `FADE_MILLIS` are fixed in Task 3; they don't compile in this module).
- [ ] **Step 5: Commit** `git commit -m "Prints: develop state and fade progress from game time"`

### Task 2: The print's components, set by the darkroom and the server

**Files:**
- Modify: `common/src/main/java/filmcamera/registry/ModComponents.java`, `common/src/main/java/filmcamera/registry/ModCodecs.java` (only if codecs live there by convention)
- Modify: `common/src/main/java/filmcamera/print/PrintService.java` (`print` adds `UNDEVELOPED`)
- Create: `common/src/main/java/filmcamera/print/PrintDeveloping.java` (server side)
- Modify: `common/src/main/java/filmcamera/item/PhotoItem.java` (`inventoryTick`)
- Modify: `common/src/main/java/filmcamera/FilmCamera.java` (call `PrintDeveloping.register()` beside the other services)
- Test: `common/src/gametest/java/filmcamera/test/PrintGameTest.java`

**Interfaces:**
- Consumes: `PrintDevelopment.step`, `PrintDevelopment.Step` (Task 1).
- Produces:
  - `ModComponents.UNDEVELOPED`: `DataComponentType<Unit>` (`net.minecraft.util.Unit`), persistent and network-synced, id `filmcamera:undeveloped`.
  - `ModComponents.DEVELOPING`: `DataComponentType<Long>`, persistent and network-synced, id `filmcamera:developing`, the game tick the fade started.
  - `PrintDeveloping.register()`; `static void apply(ItemStack stack, long gameTime, boolean held)` applies `PrintDevelopment.step` to one stack: START removes `UNDEVELOPED` and sets `DEVELOPING = gameTime`; FINISH removes `DEVELOPING`.

- [ ] **Step 1: Write the failing game tests** in `PrintGameTest` (use the existing `open(...)` helper and `helper.makeMockServerPlayerInLevel()` or whatever the file's other tests use for a player):
  - `printIsUndeveloped`: `PrintService.print(developedColor(), 1).has(ModComponents.UNDEVELOPED)` is true, and it has no `DEVELOPING`.
  - `heldPrintDevelopsThenIsPlain`: put a print in the player's main hand; after one server tick it has `DEVELOPING == level.getGameTime()` at that tick and no `UNDEVELOPED`; after 80 more ticks it has neither; `ItemStack.isSameItemSameComponents` with a freshly made plain print of the same frame (`print` with `UNDEVELOPED` removed) is true.
  - `offHandStartsItToo`: same start, with the print in the off hand.
  - `movingAPrintKeepsItsStart` (Review Focus 1): start it in the main hand, move the stack to the off hand mid-fade; its `DEVELOPING` value is unchanged a tick later.
  - `staleDevelopingIsClearedInTheInventory` (Review Focus 2): a print with `DEVELOPING = gameTime - 1000` in a non-hand inventory slot has no `DEVELOPING` after a tick.
  - `shiftClickedPrintsStackUndeveloped` (Review Focus 3): with 3 paper, shift-click the result slot (`menu.quickMoveStack(player, DarkroomMenu.RESULT_SLOT)` as the file's existing shift-click test does); the player has one stack of 3 prints, all `UNDEVELOPED`.
- [ ] **Step 2: Run** `./gradlew :fabric:runGameTest --console=plain`. Expected: the new tests FAIL (component missing / never set).
- [ ] **Step 3: Implement.**
  - Register the two components with `Unit.CODEC` / `StreamCodec.unit(Unit.INSTANCE)` and `Codec.LONG` / `ByteBufCodecs.VAR_LONG`.
  - `PrintService.print` sets `UNDEVELOPED`. Keep `printMakesPhoto` passing.
  - `PrintDeveloping.register()` uses `Platform.get().onServerTickEnd`: for each player, for `getMainHandItem()` and `getOffhandItem()` that are `ModItems.PHOTO`, `apply(stack, player.level().getGameTime(), true)`.
  - `PhotoItem.inventoryTick(ItemStack, ServerLevel, Entity, EquipmentSlot)` calls `PrintDeveloping.apply(stack, level.getGameTime(), false)`, so a print anywhere in an inventory finishes (vanilla only passes `MAINHAND` for the selected slot and does not tick the off hand here; starting is the tick hook's job).
- [ ] **Step 4: Run** `./gradlew build :fabric:runGameTest --console=plain`. Expected: PASS, including the existing print, album and darkroom tests (fix any that compared a print with `ItemStack.matches` against one made without `UNDEVELOPED`).
- [ ] **Step 5: Commit** `git commit -m "Prints: the darkroom makes undeveloped prints; holding one starts it developing"`

### Task 3: Draw the fade from the print's state

**Files:**
- Create: `common/src/client/java/filmcamera/client/photo/PrintLook.java`
- Modify: `common/src/client/java/filmcamera/client/photo/PhotoTextures.java` (drop `SeenPhotos`, `Fade`, `FADING`, `developIn`, `refreshOnPaper`'s fade use; add developing textures)
- Modify: `common/src/client/java/filmcamera/mixin/client/HeldPhotoStateMixin.java`, `common/src/client/java/filmcamera/client/render/PhotoFrameRenderer.java`, `common/src/client/java/filmcamera/client/photo/PhotoScreen.java`, `common/src/client/java/filmcamera/client/photo/PrintPaper.java`, `common/src/client/java/filmcamera/client/FilmCameraClient.java` (the photo use handler)
- Delete: `common/src/main/java/filmcamera/photo/SeenPhotos.java`, `common/src/test/java/filmcamera/photo/SeenPhotosTest.java`
- Test: `fabric/src/gametest/java/filmcamera/test/client/PlaytestFixesClientGameTest.java`, `fabric/src/gametest/java/filmcamera/test/client/PhotoViewClientGameTest.java`

**Interfaces:**
- Consumes: `ModComponents.UNDEVELOPED`, `ModComponents.DEVELOPING` (Task 2); `PrintDevelopment.progress`, `DEVELOP_TICKS` (Task 1).
- Produces:
  - `PrintLook.photo(ItemStack print): Identifier`: the photo as it looks now. Undeveloped → `PhotoTextures.PLACEHOLDER` (blank paper); developing with progress < 1 → `PhotoTextures.developing(id, since, progress)`; otherwise `PhotoTextures.get(id)`.
  - `PrintLook.onPaper(ItemStack print): Identifier`: the same for item frames. Undeveloped → `PhotoTextures.PRINT_PAPER`; developing → `PhotoTextures.developingOnPaper(id, since, progress)`; otherwise `PhotoTextures.onPaper(id)`.
  - Game time for both: the client level's `getGameTime()` plus the partial tick from `Minecraft.getInstance().getDeltaTracker()`.
  - `PhotoTextures.get(UUID)` and `onPaper(UUID)` no longer fade anything. `peek` stays.
  - `PhotoTextures.developing(UUID id, long since, double progress)` / `developingOnPaper(...)`: a texture per `(id, since)` holding `PrintFade.blend(photo, PAPER, progress)` (on paper: mounted with `PaperMount` as `onPaper` does), re-blended when progress has moved since the last upload (at most every 33 ms, as now). Returns `PLACEHOLDER` / `PRINT_PAPER` until the photo has arrived; once it arrives, it blends at the current progress (Review Focus 4). Released when asked for with progress ≥ 1 and in `clear()`.
  - `PrintPaper.draw(GuiGraphicsExtractor, Identifier photo, int x, int y, int size)`; the `UUID` overload stays for the album and calls `PhotoTextures.get`.
  - `new PhotoScreen(Supplier<ItemStack> print)`, reading the stack each frame through `PrintLook.photo`, closing itself if it is no longer a photo; `new PhotoScreen(UUID)` stays for a plain photo (used by tests).

- [ ] **Step 1: Update the client game tests first.**
  - `PlaytestFixesClientGameTest` "A print, held like a map": set `ModComponents.UNDEVELOPED` on the print before handing it over; replace the `sleep(PrintFade.FADE_MILLIS ...)` waits with `ctx.waitTicks(...)`: screenshot `v11_held_print_developing` just after it is held, `v11_held_print_halfway` 40 ticks in, `v11_held_print_two_hands` after 85.
  - Add, in the same test, Review Focus 5: before handing over the fresh print, hang a plain print of the same photo in an item frame in view; at the halfway screenshot (`print_develops_alone`) the framed one is whole.
  - `PhotoViewClientGameTest.waitOutDevelopingIn`: plain prints no longer fade, so remove it and its calls.
- [ ] **Step 2: Run** `./gradlew :fabric:runClientGameTest --console=plain`. Expected: compile errors or the new screenshot showing the framed print fading too.
- [ ] **Step 3: Implement** `PrintLook` and the `PhotoTextures` changes; point `HeldPhotoStateMixin` at `PrintLook.photo(itemStack)`, `PhotoFrameRenderer` at `PrintLook.onPaper(stack)`, the photo use handler at `new PhotoScreen(() -> player.getItemInHand(hand))`; delete `SeenPhotos` and its test.
- [ ] **Step 4: Run** the full build. Expected: PASS. Look at `v11_held_print_developing` (blank paper), `v11_held_print_halfway` (shadows up, highlights not), `v11_held_print_two_hands` (whole) and `print_develops_alone` (framed copy whole) in `fabric/build/run/clientGameTest/screenshots`.
- [ ] **Step 5: Commit** `git commit -m "Prints: the fade is drawn from the print's own state, in its own texture"`

### Task 4: README

**Files:**
- Modify: `README.md` (the darkroom paragraph's "The picture itself only shows once you hold the print, as it develops in." and any mention of the seen-photos file)

- [ ] **Step 1:** Say that every new print, reprints too, develops in over a few seconds the first time someone holds it, that anyone nearby sees the same fade, that a print that has developed stays developed, that a print hung before it was ever held is blank paper, and that prints still developing stack only with each other.
- [ ] **Step 2: Run** `grep -n "seen-photos\|develops in" README.md docs/store-page.md` and fix any stale line.
- [ ] **Step 3: Commit** `git commit -m "README: prints develop in when first held"`
