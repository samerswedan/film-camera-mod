# Darkroom Vanilla Look Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A cartography-style darkroom screen (take the print to print it), plus vanilla-looking darkroom table and film item textures.

**Architecture:** `DarkroomMenu` gets a vanilla `ResultContainer` output that is recalculated from film, paper and the selected frame. Taking from it uses one paper. Frame selection is `clickMenuButton(frameIndex)`, as in the loom. `DarkroomScreen` is rebuilt on a generated background texture, using vanilla's stonecutter cell and scroller sprites. Textures come from Python scripts in `tools/textures/`, like `album_gui.py`.

**Tech Stack:** Fabric 26.3 (Loom 1.19, Java 25), Fabric gametests and client gametests, Python with Pillow for textures.

**Spec:** `docs/superpowers/specs/2026-11-30-darkroom-vanilla-design.md`

## Global Constraints
- The panel is 176 wide, styled like vanilla: grey `#C6C6C6`, white and dark bevels, sunken slots.
- There is no Print button and there are no `<`/`>` buttons. Taking the result uses exactly one paper. Shift-click prints as many as the paper allows.
- A print left in the table's old output slot is not lost. It is given to the player, or dropped at them, when the menu opens.
- Items are 16×16, drawn on a diagonal with a dark outline, 4–5 shades per material and light from the top left.
- Commands: `export JAVA_HOME=C:/Users/soswe/.jdks/jdk-25.0.5.1+2`, then `./gradlew build runGameTest runClientGameTest --console=plain`.

## Review Focus
- **The film is taken out while a print waits in the result slot.** The result must empty, and the player must not be able to take a print with no film.
- **The paper runs out mid shift-click.** The loop stops, nothing is printed for free, and no paper goes negative.
- **The selected frame is past the end after a shorter roll is swapped in.** The selection resets to frame 0, and the result shows frame 0.
- **The inventory is full when a leftover old print is handed back.** It drops at the player's feet instead of vanishing.
- **A roll has more frames than the sheet shows** (default 16 frames, 12 cells). Scrolling reaches the last frame, and clicking it selects the right index.

---

### Task 1: Take-to-print menu

**Files:**
- Modify: `src/main/java/filmcamera/print/DarkroomMenu.java`, `src/main/java/filmcamera/block/DarkroomTableBlockEntity.java`
- Test: `src/gametest/java/filmcamera/test/PrintGameTest.java`

**Interfaces:**
- Produces:
  - `DarkroomMenu.FILM_SLOT = 0`, `PAPER_SLOT = 1` (table and menu indexes), `RESULT_SLOT = 2` (menu slot index only)
  - `DarkroomTableBlockEntity.LEGACY_PRINT_SLOT = 2` (table index of the old output)
  - `DarkroomMenu.clickMenuButton(player, frameIndex)`: true when `0 <= frameIndex < frames`
  - `DarkroomMenu.selectedFrame()`, `DarkroomMenu.film()`, `DarkroomMenu.paper()`
  - `BUTTON_PREVIOUS`, `BUTTON_NEXT`, `BUTTON_PRINT` and `OUTPUT_SLOT` are removed.

- [ ] **Step 1: Rewrite the menu tests in `PrintGameTest`.** Keep `printMakesPhoto`, `printOutOfRangeIsEmpty`, `printNeedsDevelopedFilm` and `breakingDropsContents`. Replace the rest with:
  - `takingPrintConsumesPaper`: paper 2. After `clickMenuButton(player, 1)`, `selectedFrame() == 1`. `menu.broadcastChanges()` puts a photo of `FRAMES.get(1)` in `getSlot(RESULT_SLOT)`. `menu.clicked(RESULT_SLOT, 0, ContainerInput.PICKUP, player)` gives the carried stack 1 photo and leaves paper at 1. After `broadcastChanges`, the result is still that photo. Take it again (carried 2, paper empty), `broadcastChanges`, and the result is empty. The film stays in place.
  - `selectingFrameOutOfRangeIsRefused`: `clickMenuButton(player, 3)` returns false on a 3-frame roll. `clickMenuButton(player, 2)` returns true with `selectedFrame() == 2`.
  - `shiftClickPrintsAllPaper`: paper 3, `quickMoveStack`, driven through `clicked(RESULT_SLOT, 0, ContainerInput.QUICK_MOVE, player)`. The player's inventory holds 3 photos and the paper slot is empty.
  - `noPrintWithoutFilmOrPaper`: with film and no paper, the result is empty after `broadcastChanges`. Add paper, then call `table.setItem(FILM_SLOT, EMPTY)` and `broadcastChanges`: the result is empty again.
  - `shorterRollResetsSelection`: select 2, swap in a 1-frame roll, and `selectedFrame() == 0`. The result is a photo of that roll's frame 0.
  - `leftoverPrintGivenBackOnOpen`: `table.setItem(LEGACY_PRINT_SLOT, photo)`, then `createMenu`. The player's inventory contains the photo and the table's slot 2 is empty.
- [ ] **Step 2:** Run `./gradlew runGameTest`. Expected: compile errors, then the new tests fail.
- [ ] **Step 3: Implement.**
  - Add `ResultContainer result` with a result `Slot` at menu index 2. Its `mayPlace` is false. Its `onTake` shrinks the paper by 1, then calls `setChanged` on the table and refreshes the result.
  - Add `private void refreshResult()`: `PrintService.print(film, selectedFrame)` when paper is present, otherwise empty. Call it from `broadcastChanges()` before `super`, and from `clickMenuButton`.
  - `quickMoveStack` on `RESULT_SLOT` moves the result into the player's inventory, calls `onTake`, and returns the original copy, so vanilla's quick-move loop repeats while paper lasts.
  - The constructor, when the table holds a `LEGACY_PRINT_SLOT` item and the player is a `ServerPlayer`: `player.getInventory().placeItemBackInInventory(stack)`, then clear the slot.
  - `canPlaceItem(LEGACY_PRINT_SLOT)` stays false. Hoppers may still pull old prints out of it.
- [ ] **Step 4:** Run `./gradlew runGameTest`. Expected: all pass.
- [ ] **Step 5:** Commit with "Darkroom prints by taking the result, like the cartography table".

### Task 2: Darkroom screen

**Files:**
- Create: `tools/textures/darkroom_gui.py`, `src/main/resources/assets/filmcamera/textures/gui/container/darkroom.png`, `.../textures/gui/sprites/container/slot/film.png`, `.../textures/gui/sprites/container/slot/paper.png`
- Modify: `src/client/java/filmcamera/client/print/DarkroomScreen.java`, `DarkroomMenu.java` (slot positions and no-item icons), `lang/en_us.json` (remove `filmcamera.darkroom.print` and `filmcamera.darkroom.insert_film`)
- Test: `src/gametest/java/filmcamera/test/client/DarkroomLookClientGameTest.java`, `ShootingClientGameTest.java`, `PlaytestFixesClientGameTest.java`

**Interfaces:**
- Consumes: Task 1's menu API.

**Layout** (panel 176×190, tune by screenshot):
- Film slot at (16, 22) and paper slot at (16, 58).
- The contact sheet is a grid of 3 columns × 4 rows of 16×18 cells at (44, 17), drawn with `minecraft:container/stonecutter/recipe`, `recipe_selected` and `recipe_highlighted`. Each cell shows the frame's negative (`PhotoTextures.negative`) at 14×14, tinted orange for colour film.
- The scroller track is at (94, 17), 72 tall, using `minecraft:container/stonecutter/scroller` and `scroller_disabled`. The mouse wheel scrolls one row.
- The preview is the selected frame drawn with `PrintPaper.draw` at about 44 px, centred at x 140 near the top. A down arrow is baked into the background below it, and the result slot sits at about (131, 78).
- The player inventory starts at (8, 108) with its label at y 97.

- [ ] **Step 1: Update the client tests.** Replace the `BUTTON_NEXT`/`BUTTON_PRINT` calls:
  - `DarkroomLookClientGameTest`: `clickMenuButton(player, 2)` selects frame 3 of 4, then the test takes one print with `menu.clicked(RESULT_SLOT, 0, ContainerInput.PICKUP, player)`.
  - `ShootingClientGameTest`: the test takes the print with `clicked(RESULT_SLOT, 0, QUICK_MOVE, …)` and finds the photo in the player's inventory instead of in `OUTPUT_SLOT`.
  - Screenshots: keep `task10_darkroom`, `task11_*_darkroom` and `v11_darkroom_no_film`, and add `darkroom_scrolled` with a 16-frame roll scrolled to the bottom.
- [ ] **Step 2: Build the screen.**
  - Generate `darkroom.png` with `darkroom_gui.py` (256×256 canvas, 176×190 used), plus the two 16×16 slot-hint sprites (film canister outline and paper outline in vanilla's grey hint style).
  - The film and paper `Slot`s return `filmcamera:container/slot/film` and `filmcamera:container/slot/paper` from `getNoItemIcon()`.
  - Clicking a cell calls `menu.clickMenuButton` on the client and `handleInventoryButtonClick` with the frame index, as `LoomScreen` does.
- [ ] **Step 3:** Run `./gradlew build runGameTest runClientGameTest`. Expected: all pass. Read the screenshots and compare them with the cartography table and loom. Tune until it reads as vanilla.
- [ ] **Step 4:** Commit with "Vanilla-style darkroom screen with a contact sheet of negatives".

### Task 3: Table and film textures

**Files:**
- Create: `tools/textures/darkroom_table.py`, `tools/textures/film_items.py`
- Modify: `models/block/darkroom_table.json` (parent `minecraft:block/cube` with `particle`, `north`/`south`/`east`/`west`/`up`/`down`, like `cartography_table.json`), the textures `block/darkroom_table_top.png`, `darkroom_table_side.png` and a new `darkroom_table_front.png` (the bottom uses `minecraft:block/dark_oak_planks`, and the old `darkroom_table_bottom.png` is deleted), and the six film item PNGs.
- Test: the existing `v11_item_icons` screenshot, plus a hotbar row of the six film items and a placed table, added to `PlaytestFixesClientGameTest` as `v11_film_items` and `v11_darkroom_table_block`.

- [ ] **Step 1:** Add the two screenshot steps. Run, and look at the current look as the baseline.
- [ ] **Step 2: Draw the textures with the scripts, per the spec.**
  - Table: dark-oak-toned planks frame. The top has two or three developing trays and a red safelight lamp. The front has a drawer.
  - Rolls: a tilted canister, yellow for colour and black for black and white. Fresh rolls have the leader out and exposed rolls have it wound in.
  - Developed film: a diagonal negative strip with sprocket holes, orange-brown for colour and grey for black and white.
- [ ] **Step 3:** Run the tests. Compare the screenshots, side by side, with vanilla textures at the same scale, and tune.
- [ ] **Step 4:** Commit with "Vanilla-style darkroom table and film items".

### Task 4: Docs and hand-off
- [ ] Update the README's darkroom section for take-to-print. Add a line to `docs/superpowers/2026-11-27-film-camera-mod-decisions.md`. Copy the before and after previews to `docs/previews/`.
- [ ] Run the full `./gradlew build runGameTest runClientGameTest` one last time. Commit, then restart the dev client.
