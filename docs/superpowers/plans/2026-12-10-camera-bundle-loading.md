# Camera Loading, Bundle-Style: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The camera shows what it holds as bundle-style tooltip slots, takes things in and out with the bundle's clicks and scroll-to-pick, never gives up a partly shot roll to a plain right-click, and has its own placeholder sounds.

**Architecture:** The rules for what comes out and how the highlight cycles live in a pure-Java class (`camera/CameraSlots`), so they can be unit tested. `CameraItem` applies them in the two bundle hooks (`overrideOtherStackedOnMe` and `overrideStackedOnOther`) and returns a `CameraTooltip` image. A client tooltip component draws the slots. A client `ItemSlotMouseAction`, added by a mixin, moves the highlight and sends it to the server in a new payload. The highlight is stored on the stack as a component that is synced but not saved.

**Tech Stack:** Java 25, Minecraft 26.3, Fabric API (`ClientTooltipComponentCallback`) and NeoForge 26.3.0.118 (`RegisterClientTooltipComponentFactoriesEvent`), shared `common` module, Mixin, JUnit 5, Fabric/NeoForge server game tests, Fabric client game tests.

**Spec:** `docs/superpowers/specs/2026-12-10-camera-bundle-loading-design.md`

## Global Constraints

- No fill bar on the camera tooltip. The slot order is **film**, then **flash**.
- The camera claims a click only when the other item is camera-related: a `FilmRollItem` at any stage, a `FlashItem`, or `Items.GLOWSTONE_DUST`. Any other item gets vanilla's pick-up and swap, in both directions.
- "Full" flash means it can't take one whole dust: `FlashCharge.dustToUse(charges, 1) == 0`, which is 29 charges or more.
- Charging keeps today's rule: 4 charges per dust, 32 max, only whole dust that fits.
- A plain right-click (nothing highlighted) never takes out a partly shot roll.
- Exact en_us copy: "Uses Glowstone Dust", "Opening exposes the film", "Flash is out of power".
- Tooltips describe state; they never instruct (the existing `ItemsGameTest.tooltipsShowStateNotInstructions` principle).
- The sound events and their stand-ins (vanilla bundle events referenced with `"type": "event"` in `sounds.json`): `camera.load_film` → `item.bundle.insert`, `camera.unload_film` → `item.bundle.remove_one`, `camera.attach_flash` → `item.bundle.insert`, `camera.remove_flash` → `item.bundle.remove_one`, `camera.charge_flash` → `item.bundle.insert`, `camera.refuse` → `item.bundle.insert_fail`.
- Swapping in the recordings must need no code change.
- Shared code goes in `common`. Loader code goes only in `fabric/` and `neoforge/` platform classes.

## Review Focus

- **A stale highlight:** the highlighted slot was emptied some other way (the roll was shot to the end, or the stack was changed by a command). `CameraItem.highlight` must report only a filled slot. Task 2 pins this with `highlightOnEmptySlotIsIgnored`.
- **A forged or out-of-range highlight payload:** a bad slot index, a slot that doesn't hold a camera, or a highlight value outside -1..1. The server ignores it and doesn't crash. Task 3 pins this with `badHighlightPayloadsAreIgnored`.
- **A camera in a slot that can't be modified:** `slot.allowModification(player)` is false. Nothing goes in or out. Task 2 pins this with `lockedSlotChangesNothing`.
- **A carried camera clicked onto an unrelated item:** it still swaps as vanilla does. Task 2 pins this with `unrelatedItemsStillSwap`.
- **The creative inventory:** clicks and scrolling there go through a different screen. Task 6 checks it by hand in the client test and records any gap in the README.

---

### Task 1: Pure rules for taking out, highlighting and flash fullness

**Files:**
- Create: `common/src/main/java/filmcamera/camera/CameraSlot.java`
- Create: `common/src/main/java/filmcamera/camera/CameraSlots.java`
- Modify: `common/src/main/java/filmcamera/flash/FlashCharge.java`
- Modify: `common/src/main/java/filmcamera/flash/AttachedFlash.java`
- Test: `common/src/test/java/filmcamera/camera/CameraSlotsTest.java`, `common/src/test/java/filmcamera/flash/FlashTest.java`

**Interfaces:**
- Produces:
  - `enum CameraSlot { FILM, FLASH; int id(); static Optional<CameraSlot> byId(int id) }`. `id()` returns 0 or 1. `byId` returns empty for anything else, including -1.
  - `enum CameraSlots.Roll { NONE, FRESH, STARTED, FINISHED }`
  - `static CameraSlots.Roll CameraSlots.roll(Optional<FilmRollContents> film)`: NONE if absent, FRESH if `isEmpty()`, FINISHED if `shotsLeft() == 0`, otherwise STARTED.
  - `static Optional<CameraSlot> CameraSlots.toTake(Optional<CameraSlot> highlight, Roll roll, boolean hasFlash)`
  - `static Optional<CameraSlot> CameraSlots.nextHighlight(Optional<CameraSlot> current, int wheel, boolean hasFilm, boolean hasFlash)`
  - `static boolean FlashCharge.canTakeDust(int charges)`
  - `boolean AttachedFlash.wantsToFireAt(int brightness)`: the mode rule alone, ignoring charge. `firesAt` becomes `charges > 0 && wantsToFireAt(brightness)`.
- All pure Java, with no Minecraft imports (follow the existing "Pure Java" class comments).

- [ ] **Step 1: Write the failing tests**

```java
// CameraSlotsTest
@Test void plainRightClickTakesFreshOrFinishedRollFirst() {
	assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.empty(), Roll.FRESH, true));
	assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.empty(), Roll.FINISHED, true));
}
@Test void plainRightClickNeverTakesAStartedRoll() {
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.toTake(Optional.empty(), Roll.STARTED, true));
	assertEquals(Optional.empty(), CameraSlots.toTake(Optional.empty(), Roll.STARTED, false));
	assertEquals(Optional.empty(), CameraSlots.toTake(Optional.empty(), Roll.NONE, false));
}
@Test void highlightedSlotComesOutEvenIfStarted() {
	assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.of(CameraSlot.FILM), Roll.STARTED, true));
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.toTake(Optional.of(CameraSlot.FLASH), Roll.FRESH, true));
}
@Test void highlightOnEmptySlotFallsBackToPlainRule() {
	assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.toTake(Optional.of(CameraSlot.FLASH), Roll.FRESH, false));
	assertEquals(Optional.empty(), CameraSlots.toTake(Optional.of(CameraSlot.FILM), Roll.NONE, false));
}
@Test void rollStates() {
	assertEquals(Roll.NONE, CameraSlots.roll(Optional.empty()));
	assertEquals(Roll.FRESH, CameraSlots.roll(Optional.of(FilmRollContents.empty(FilmType.COLOR, 16))));
	// STARTED: one frame of 16; FINISHED: 16 frames of 16
}
@Test void scrollCyclesThroughFilledSlotsAndOff() {
	assertEquals(Optional.of(CameraSlot.FILM), CameraSlots.nextHighlight(Optional.empty(), 1, true, true));
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.of(CameraSlot.FILM), 1, true, true));
	assertEquals(Optional.empty(), CameraSlots.nextHighlight(Optional.of(CameraSlot.FLASH), 1, true, true));
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.empty(), -1, true, true));
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlots.nextHighlight(Optional.empty(), 1, false, true), "skips empty film");
	assertEquals(Optional.empty(), CameraSlots.nextHighlight(Optional.empty(), 1, false, false));
}
@Test void slotIds() {
	assertEquals(Optional.of(CameraSlot.FLASH), CameraSlot.byId(1));
	assertEquals(Optional.empty(), CameraSlot.byId(-1));
	assertEquals(Optional.empty(), CameraSlot.byId(7));
}

// FlashTest additions
@Test void fullMeansNoRoomForOneDust() {
	assertTrue(FlashCharge.canTakeDust(28));
	assertFalse(FlashCharge.canTakeDust(29));
	assertFalse(FlashCharge.canTakeDust(32));
}
@Test void wantsToFireIgnoresCharge() {
	assertTrue(new AttachedFlash(0, FlashMode.ON).wantsToFireAt(15));
	assertFalse(new AttachedFlash(0, FlashMode.ON).firesAt(15));
	assertTrue(new AttachedFlash(0, FlashMode.AUTO).wantsToFireAt(3));
	assertFalse(new AttachedFlash(0, FlashMode.AUTO).wantsToFireAt(12));
	assertFalse(new AttachedFlash(5, FlashMode.OFF).wantsToFireAt(0));
}
```

- [ ] **Step 2: Run them and check they fail**

Run: `./gradlew :common:test`
Expected: compile failure (`CameraSlots`, `CameraSlot`, `canTakeDust` and `wantsToFireAt` don't exist yet).

- [ ] **Step 3: Implement the interfaces above**

`nextHighlight` cycles over the list `[none, FILM if hasFilm, FLASH if hasFlash]` and wraps around. A positive `wheel` moves forward one step and a negative one moves back. If neither slot is filled, it returns empty.

- [ ] **Step 4: Run the tests and check they pass**

Run: `./gradlew :common:test`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add common/src/main/java/filmcamera/camera common/src/main/java/filmcamera/flash common/src/test/java/filmcamera
git commit -m "Camera slots: pure rules for taking out, highlighting and a full flash"
```

---

### Task 2: Bundle-style clicks, the highlight component and the camera sounds

**Files:**
- Modify: `common/src/main/java/filmcamera/item/CameraItem.java`, `common/src/main/java/filmcamera/item/FlashItem.java`
- Modify: `common/src/main/java/filmcamera/registry/ModComponents.java`, `common/src/main/java/filmcamera/registry/ModSounds.java`
- Modify: `common/src/main/resources/assets/filmcamera/sounds.json`, `common/src/main/resources/assets/filmcamera/lang/en_us.json`
- Test: `common/src/gametest/java/filmcamera/test/FlashGameTest.java`, `common/src/gametest/java/filmcamera/test/ItemsGameTest.java`

**Interfaces:**
- Consumes: `CameraSlot`, `CameraSlots.roll/toTake`, `FlashCharge.canTakeDust` (Task 1).
- Produces:
  - `ModComponents.CAMERA_HIGHLIGHT: DataComponentType<CameraSlot>`. It is `networkSynchronized` and **not** `persistent`, so the highlight is never saved.
  - `ModSounds.LOAD_FILM, UNLOAD_FILM, ATTACH_FLASH, REMOVE_FLASH, CHARGE_FLASH, REFUSE` (events `camera.load_film` and so on, per Global Constraints).
  - `static Optional<CameraSlot> CameraItem.highlight(ItemStack camera)`: the component, but only if that slot is filled.
  - `static void CameraItem.setHighlight(ItemStack camera, Optional<CameraSlot> slot)`: removes the component when empty.
  - `static boolean CameraItem.isCameraRelated(ItemStack other)`
  - `enum CameraItem.Insert { FILM, FLASH, DUST, REFUSED }` and `static Insert CameraItem.insert(ItemStack camera, ItemStack other)`. It shrinks `other` by what it takes and uses the existing `loadFilm`, `fitFlash` and `chargeFlash`.
  - `static ItemStack CameraItem.takeOut(ItemStack camera)`: applies `CameraSlots.toTake` to `highlight(camera)`, uses `unloadFilm` or `removeFlash`, clears the highlight, and returns `ItemStack.EMPTY` if nothing is taken.
  - `CameraItem.overrideOtherStackedOnMe`: if `isCameraRelated(other)` and PRIMARY, insert or refuse, then return true. If SECONDARY with an empty cursor, `takeOut` or refuse, then return true (like the bundle, it always claims this click, even on an empty camera). If PRIMARY with an empty cursor, clear the highlight and return false. Otherwise return false. If `!slot.allowModification(player)`, change nothing and play the refuse sound for the clicks it claims.
  - `CameraItem.overrideStackedOnOther` (a carried camera clicked onto a slot): PRIMARY onto a camera-related slot item uses `insert` and returns true. A refused item still returns true with the refuse sound. Everything else returns false.
  - The sounds play with `player.playSound(event, 0.8F, 0.8F + random * 0.4F)`, as `BundleItem` does. FILM uses LOAD_FILM, FLASH uses ATTACH_FLASH, DUST uses CHARGE_FLASH, REFUSED uses REFUSE. Taking film out uses UNLOAD_FILM and taking the flash off uses REMOVE_FLASH. The loose `FlashItem` charge plays CHARGE_FLASH.
- Subtitles (en_us): `filmcamera.subtitle.load_film` "Camera loaded", `unload_film` "Camera unloaded", `attach_flash` "Flash attached", `remove_flash` "Flash detached", `charge_flash` "Flash charged", `refuse` "Camera won't take it".

- [ ] **Step 1: Write the failing game tests**

Rewrite `FlashGameTest.filmComesOutBeforeTheFlash`. Its old "film first, always" assumption is now wrong. Add a `clickWith(ItemStack carriedCamera, ItemStack inSlot, ClickAction, ServerPlayer)` helper that calls `overrideStackedOnOther` with a `SimpleContainer` slot holding `inSlot`, and returns `{handled, slot item after}`.

```java
@ModGameTest public void plainRightClickLeavesAStartedRoll(GameTestHelper helper) {
	// camera with flash(4, ON) and a roll with 1 frame of 16
	// first right-click → flash comes out; roll still loaded
	// second right-click → cursor stays empty; roll still loaded with 1 frame
}
@ModGameTest public void plainRightClickTakesAFreshRollBeforeTheFlash(GameTestHelper helper) {
	// cameraWithFlash(4, ON) (fresh roll) → first right-click gives COLOR_FILM_ROLL, flash still on
}
@ModGameTest public void highlightedStartedRollComesOutExposed(GameTestHelper helper) {
	// roll with 3 frames; setHighlight(FILM); right-click → EXPOSED_COLOR_FILM_ROLL with the 3 frames; highlight cleared
}
@ModGameTest public void highlightOnEmptySlotIsIgnored(GameTestHelper helper) {
	// camera with started roll, no flash; set CAMERA_HIGHLIGHT = FLASH directly → highlight(camera) is empty; right-click → nothing comes out
}
@ModGameTest public void refusedCameraItemsDontSwap(GameTestHelper helper) {
	// loaded camera + carried exposed roll, PRIMARY → handled; exposed roll still on cursor; camera unchanged
	// camera with flash at 29 + carried 5 dust → handled, 5 dust left, charge 29
	// camera without flash + carried 3 dust → handled, 3 dust left
}
@ModGameTest public void unrelatedItemsStillSwap(GameTestHelper helper) {
	// overrideOtherStackedOnMe(camera, stick, PRIMARY) returns false
	// clickWith(camera, stick in slot, PRIMARY) returns handled == false
}
@ModGameTest public void carriedCameraTakesFromSlots(GameTestHelper helper) {
	// clickWith(empty camera, 3 BW_FILM_ROLL in slot) → handled, slot has 2, camera loaded B&W
	// clickWith(that camera, flash(8) in slot) → handled, slot empty, flash 8 fitted
	// clickWith(that camera, 64 dust in slot) → handled, slot has 58, charge 32
}
@ModGameTest public void lockedSlotChangesNothing(GameTestHelper helper) {
	// a Slot subclass with allowModification → false; PRIMARY with a fresh roll and SECONDARY with an empty cursor both change nothing
}
```

Keep `fittingAndRemovingKeepsTheCharge`, `secondFlashIsRefused` and `glowstoneChargesALooseFlashOrAFittedOne` passing unchanged.

- [ ] **Step 2: Run them and check they fail**

Run: `./gradlew :fabric:runGameTest`
Expected: compile failure (`setHighlight` and `CAMERA_HIGHLIGHT` don't exist yet).

- [ ] **Step 3: Register the component and the sounds, and add the `sounds.json` entries**

Each new `sounds.json` entry has a subtitle and a single sound of the form `{"name": "minecraft:item.bundle.insert", "type": "event"}`.

- [ ] **Step 4: Implement the `CameraItem` and `FlashItem` interfaces above**

- [ ] **Step 5: Run the tests and check they pass**

Run: `./gradlew :fabric:runGameTest` and then `./gradlew :neoforge:runGameTestServer`
Expected: all tests pass on both loaders.

- [ ] **Step 6: Commit**

```bash
git add common/src
git commit -m "Camera: bundle-style clicks both ways, safe right-click, its own placeholder sounds"
```

---

### Task 3: The highlight payload

**Files:**
- Modify: `common/src/main/java/filmcamera/net/ModPayloads.java`, `common/src/main/java/filmcamera/FilmCamera.java`
- Create: `common/src/main/java/filmcamera/item/CameraHighlights.java`
- Test: `common/src/gametest/java/filmcamera/test/ItemsGameTest.java`

**Interfaces:**
- Consumes: `CameraItem.setHighlight`, `CameraSlot.byId` (Tasks 1 and 2).
- Produces:
  - `record ModPayloads.CameraHighlightPayload(int slot, int highlight)`, client to server, id `camera_highlight`, two `VAR_INT`s. It is declared with `Platform.get().serverbound` in `ModPayloads.register()`.
  - `static void CameraHighlights.register()`, called from `FilmCamera` next to `ServerFlash.register()`. It receives the payload and calls `apply`.
  - `static void CameraHighlights.apply(ServerPlayer player, int slot, int highlight)`: if `slot` is a valid index in `player.containerMenu.slots`, that slot holds a `CameraItem`, and `highlight` is -1, 0 or 1, it sets the highlight (with -1 meaning none). Otherwise it does nothing.

- [ ] **Step 1: Write the failing game tests**

```java
@ModGameTest public void highlightPayloadSetsTheHighlight(GameTestHelper helper) {
	// mock player; put a camera holding a fresh roll in inventoryMenu slot 36 (hotbar 0)
	// CameraHighlights.apply(player, 36, 0) → CameraItem.highlight(stack) == FILM
	// apply(player, 36, -1) → empty
}
@ModGameTest public void badHighlightPayloadsAreIgnored(GameTestHelper helper) {
	// apply(player, -5, 0), apply(player, 9999, 0), apply(player, 36, 7), apply(player, slot holding dirt, 0): no exception, nothing set
}
```

- [ ] **Step 2: Run them and check they fail**

Run: `./gradlew :fabric:runGameTest`
Expected: compile failure.

- [ ] **Step 3: Implement the payload, `CameraHighlights`, and the registration**

- [ ] **Step 4: Run the tests and check they pass**

Run: `./gradlew :fabric:runGameTest`
Expected: all tests pass.

- [ ] **Step 5: Commit**

```bash
git add common/src
git commit -m "Camera: the client tells the server which slot is highlighted"
```

---

### Task 4: Tooltip data and text lines

**Files:**
- Create: `common/src/main/java/filmcamera/item/CameraTooltip.java`
- Modify: `common/src/main/java/filmcamera/item/CameraItem.java`, `common/src/main/java/filmcamera/item/FlashItem.java`, `common/src/main/resources/assets/filmcamera/lang/en_us.json`
- Test: `common/src/gametest/java/filmcamera/test/ItemsGameTest.java`

**Interfaces:**
- Consumes: `CameraItem.highlight`, `CameraSlots.roll`, `FlashCharge.canTakeDust`.
- Produces:
  - `record CameraTooltip(Optional<FilmRollContents> film, Optional<AttachedFlash> flash, Optional<CameraSlot> highlight) implements net.minecraft.world.inventory.tooltip.TooltipComponent`
  - `CameraItem.getTooltipImage(ItemStack)` always returns `Optional.of(new CameraTooltip(...))`.
  - `CameraItem.appendHoverText` emits, in this order and only these lines:
    1. `filmcamera.tooltip.flash_mode` "Flash: %s" (gray), if a flash is fitted
    2. `filmcamera.tooltip.uses_glowstone` "Uses Glowstone Dust" (gray), if a flash is fitted and `canTakeDust`
    3. `filmcamera.tooltip.opening_exposes` "Opening exposes the film" (red), if the highlight is FILM and the roll is STARTED
  - `FlashItem.appendHoverText` keeps the `flash_charge` line and adds `uses_glowstone` when `canTakeDust`.
- Remove the lang keys `filmcamera.tooltip.no_film`, `filmcamera.tooltip.shots_left` and `filmcamera.tooltip.camera_flash`. Nothing else uses them; `filmcamera.camera.no_film` is a different key and stays.

- [ ] **Step 1: Update `tooltipsShowStateNotInstructions` and add the new tests**

```java
// empty camera → List.of()
@ModGameTest public void cameraTooltipLines(GameTestHelper helper) {
	// cameraWithFlash(12, AUTO) → [flash_mode, uses_glowstone]
	// cameraWithFlash(30, AUTO) → [flash_mode]
	// started roll + setHighlight(FILM) → [opening_exposes]
	// started roll, no highlight → []
}
@ModGameTest public void cameraTooltipImageCarriesContents(GameTestHelper helper) {
	// getTooltipImage(cameraWithFlash(12, ON)) is a CameraTooltip with that film, that flash, and no highlight
}
@ModGameTest public void looseFlashTooltip(GameTestHelper helper) {
	// flash(0) → [flash_charge, uses_glowstone]; flash(32) → [flash_charge]
}
```

- [ ] **Step 2: Run them and check they fail**

Run: `./gradlew :fabric:runGameTest`
Expected: `cameraTooltipLines` fails, because the old lines are still there.

- [ ] **Step 3: Implement the interfaces above and update the lang file**

Until Task 5 registers a client component for `CameraTooltip`, vanilla's `ClientTooltipComponent.create` throws on it. So Tasks 4 and 5 go in together: don't run the client between them.

- [ ] **Step 4: Run the tests and check they pass**

Run: `./gradlew :fabric:runGameTest`
Expected: all tests pass.

- [ ] **Step 5: Commit**

```bash
git add common/src
git commit -m "Camera tooltip: contents as an image, Mojang-style lines"
```

---

### Task 5: Drawing the tooltip slots and registering them per loader

**Files:**
- Create: `common/src/client/java/filmcamera/client/camera/ClientCameraTooltip.java`
- Create: `common/src/client/java/filmcamera/client/hint/OutlineHints.java`
- Modify: `common/src/client/java/filmcamera/client/print/PaperSlotHint.java` (so it uses `OutlineHints`), `common/src/client/java/filmcamera/client/print/DarkroomScreen.java`
- Modify: `common/src/client/java/filmcamera/client/platform/ClientPlatform.java`, `common/src/client/java/filmcamera/client/FilmCameraClient.java`
- Modify: `fabric/src/client/java/filmcamera/fabric/client/FabricClientPlatform.java`, `neoforge/src/main/java/filmcamera/neoforge/client/NeoForgeClientPlatform.java`
- Test: `fabric/src/gametest/java/filmcamera/test/client/ItemsLookClientGameTest.java`

**Interfaces:**
- Consumes: `CameraTooltip` (Task 4).
- Produces:
  - `<T extends TooltipComponent> void ClientPlatform.tooltipComponent(Class<T> type, Function<T, ClientTooltipComponent> factory)`. On Fabric it is `ClientTooltipComponentCallback.EVENT.register(data -> type.isInstance(data) ? factory.apply(type.cast(data)) : null)`. On NeoForge it registers through `RegisterClientTooltipComponentFactoriesEvent.register(type, factory)`, collected and replayed when the event fires, the same way the platform's other registration events are.
  - `FilmCameraClient` registers `CameraTooltip.class` with `ClientCameraTooltip::new`.
  - `static void OutlineHints.draw(GuiGraphicsExtractor graphics, Identifier itemTexture, int x, int y)` draws a 16×16 outline made with `SlotHint.outline` from that texture's first frame. The outline is cached per texture and remade after a resource reload. `PaperSlotHint` delegates to it.
  - `ClientCameraTooltip`: two 24×24 slots side by side, using vanilla's `container/bundle/slot_background`, plus `slot_highlight_back` and `slot_highlight_front` for the highlighted slot. There's no progress bar, `showTooltipWithItemInHand()` is true, the width is 2 × 24 and the height is 24 plus a 4px margin.
    - The film slot shows `ModItems.freshRoll(type)` with the count `shotsLeft()`. When empty, it shows the outline of `filmcamera:textures/item/color_film_roll.png`.
    - The flash slot shows `ModItems.FLASH` with the count `charges()`, and "0" still shows. When empty, it shows the outline of `filmcamera:textures/item/flash.png`. When the flash has 0 charges, the outline of `minecraft:textures/item/glowstone_dust.png` is drawn behind the flash.
    - Counts are drawn with `graphics.itemDecorations(font, stack, x, y, String.valueOf(n))`.

- [ ] **Step 1: Write the failing client test**

In `ItemsLookClientGameTest`, add `cameraTooltipShowsSlots`. Open the inventory with these in the hotbar:
- a camera holding a B&W roll with 5 frames and a flash at 0 charges
- an empty camera
- a camera holding a fresh roll with that slot highlighted (`setHighlight`, server side)

Hover over each one and `ctx.takeScreenshot("camera_tooltip_full")`, `"camera_tooltip_empty"` and `"camera_tooltip_highlight"`. The test fails if the tooltip throws.

- [ ] **Step 2: Run it and check it fails**

Run: `./gradlew :fabric:runClientGameTest`
Expected: a crash with "Unknown TooltipComponent" from `ClientTooltipComponent.create`.

- [ ] **Step 3: Implement `OutlineHints`, `ClientCameraTooltip`, the platform method and both loaders' registrations**

- [ ] **Step 4: Run the test and check the screenshots**

Run: `./gradlew :fabric:runClientGameTest`, then `./gradlew :neoforge:runClientAudit`
Expected: the tests pass. The screenshots show 11 on the film slot and 0 on the flash slot with the glowstone outline behind it, grey roll and flash outlines in the empty camera, and the bundle highlight on the film slot. The darkroom paper hint still draws, as the existing darkroom screenshot test shows.

- [ ] **Step 5: Commit**

```bash
git add common/src fabric/src neoforge/src
git commit -m "Camera tooltip: bundle-style slots with counts and slot outlines"
```

---

### Task 6: Scroll to pick a slot

**Files:**
- Create: `common/src/client/java/filmcamera/client/camera/CameraMouseActions.java`
- Create: `common/src/client/java/filmcamera/mixin/client/ContainerScreenMouseActionsMixin.java`
- Modify: `common/src/client/resources/filmcamera.client.mixins.json`
- Test: `fabric/src/gametest/java/filmcamera/test/client/ItemsLookClientGameTest.java`

**Interfaces:**
- Consumes: `CameraSlots.nextHighlight`, `CameraItem.highlight/setHighlight`, `CameraHighlightPayload` (Tasks 1–3).
- Produces:
  - `CameraMouseActions implements ItemSlotMouseAction`, modelled on vanilla's `BundleMouseActions`:
    - `matches`: the slot holds a `CameraItem`.
    - `onMouseScrolled`: uses a `ScrollWheelHandler`, turns the wheel into a step, applies `nextHighlight`, and sets it locally with `setHighlight`. It sends `CameraHighlightPayload(slotIndex, id or -1)` if `ClientPlatform.get().canSend(...)`. It returns true (consuming the scroll) only if a slot is filled.
    - `onStopHovering`: clears the highlight and sends -1.
    - `onSlotClicked`: for QUICK_MOVE or SWAP, clears it the same way.
  - `ContainerScreenMouseActionsMixin`: `@Inject` at the TAIL of `AbstractContainerScreen`'s constructor, calling the shadowed `addItemSlotMouseAction(new CameraMouseActions(...))`.

- [ ] **Step 1: Write the failing client test**

Add `scrollHighlightsCameraSlots`. In the inventory, hover over a camera holding a fresh roll and a flash, and scroll down once. Assert on the server that `CameraItem.highlight(stack) == FILM`. Scroll once more and assert FLASH. Move the mouse off and assert empty. Take a screenshot `"camera_tooltip_scrolled"`. Then open the creative inventory's survival tab, repeat the first scroll, and log whether the highlight arrives (don't fail the test on it).

- [ ] **Step 2: Run it and check it fails**

Run: `./gradlew :fabric:runClientGameTest`
Expected: the highlight stays empty.

- [ ] **Step 3: Implement `CameraMouseActions` and the mixin, and add the mixin to the config**

- [ ] **Step 4: Run the tests and check they pass**

Run: `./gradlew :fabric:runClientGameTest`, then `./gradlew :neoforge:runClientAudit`
Expected: the tests pass and the audit reports every mixin applied, including the new one.

- [ ] **Step 5: Commit**

```bash
git add common/src fabric/src
git commit -m "Camera: scroll over it in the inventory to pick a slot, as with a bundle"
```

---

### Task 7: "Flash is out of power"

**Files:**
- Modify: `common/src/client/java/filmcamera/client/camera/ShotCapture.java:83-84`, `common/src/main/resources/assets/filmcamera/lang/en_us.json`
- Test: `fabric/src/gametest/java/filmcamera/test/client/FlashAndTripodClientGameTest.java`

**Interfaces:**
- Consumes: `AttachedFlash.wantsToFireAt` (Task 1).
- Produces: in the handheld shot path only, when the flash is present and `wantsToFireAt(brightness)` is true but `charges() == 0`, it calls `client.gui.hud.setOverlayMessage(Component.translatable("filmcamera.flash.out_of_power"), false)`. This is the same call the "no film" message already uses at line 71. The shot still goes ahead without flash. The self-timer path doesn't change.
- Lang: `"filmcamera.flash.out_of_power": "Flash is out of power"`.

- [ ] **Step 1: Write the failing client test**

Add `deadFlashSaysOutOfPower`. Shoot with `cameraWithFlash(0, ON)` in hand. Assert that the overlay message's translation key is `filmcamera.flash.out_of_power` and that a frame was still added to the roll.

- [ ] **Step 2: Run it and check it fails**

Run: `./gradlew :fabric:runClientGameTest`
Expected: there's no overlay message.

- [ ] **Step 3: Implement it**

- [ ] **Step 4: Run the test and check it passes**

Run: `./gradlew :fabric:runClientGameTest`
Expected: the test passes.

- [ ] **Step 5: Commit**

```bash
git add common/src fabric/src
git commit -m "Flash: say so when it's out of power"
```

---

### Task 8: README and full check

**Files:**
- Modify: `README.md`

- [ ] **Step 1: Rewrite the camera and flash sections of `README.md`**

- Film, the flash and glowstone dust go in by clicking them onto the camera, or by clicking the camera onto them.
- Hovering over the camera shows its slots. Scrolling over it picks a slot, and right-clicking takes out the picked slot.
- A plain right-click takes out only a fresh or finished roll, or else the flash. Opening the camera on a partly shot roll exposes it.
- Any creative-inventory gap found in Task 6 goes here.
- Add a "Recording your own sounds" note: put the `.ogg` files in `common/src/main/resources/assets/filmcamera/sounds/camera/`, and replace each `camera.load_film` … `camera.refuse` entry's `{"name": "minecraft:item.bundle.…", "type": "event"}` with `{"name": "filmcamera:camera/<file>"}`. No code changes are needed.

- [ ] **Step 2: Run the full build**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL (unit tests and both loaders' server game tests).

- [ ] **Step 3: Commit**

```bash
git add README.md
git commit -m "README: bundle-style camera loading and how to drop in recorded sounds"
```
