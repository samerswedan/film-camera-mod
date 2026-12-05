# Vanilla Camera Look Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the camera's icon, held 3D model and recipe with an old wooden box camera that looks built into Minecraft.

**Architecture:**
- Two Python scripts generate the art: `tools/textures/camera_icon.py` for the icon, and a new `tools/models/camera_model.py` for the model JSON and its texture. The generated files are committed.
- A JUnit test pins what the art must obey: palette only, inside the model envelope, the lens on the old axis, and one set of pixels per face.
- The recipe changes in data, and its server gametest changes with it.
- The client gametests already take screenshots of the camera from every needed angle, so they are the visual check.

**Tech Stack:** Python 3 + Pillow (art scripts); Java 25, JUnit 5, Gson; Fabric/NeoForge gametests; Minecraft 26.3.

**Spec:** `docs/superpowers/specs/2026-12-03-vanilla-camera-look-design.md` (the chosen icon is
`docs/superpowers/specs/2026-12-03-camera-icon-mockup.png`).

## Global Constraints

- **Palettes** (the only colours allowed in `camera.png` and `camera_model.png`, all fully opaque; everything else is fully transparent):
  - wood `b08a52 a07a46 886539 70522e 553a1f 3a2411`;
  - brass `fffde0 fdf55f fad64a e9b115 b26411 752802`;
  - bellows `5a4a42 463a34 352c28 282120 1a1514`;
  - glass `ffffff a8e6e6 68bdbd 339090 1e6566`.
- **No Mojang pixels:** the jar ships none of Mojang's pixels. Palettes sampled from vanilla are fine; every pixel is drawn by our scripts.
- **Model envelope:** every element sits within x 5–12, y 0–5, z 4–10. The front is at north (lowest z). The lens is on the old axis: the frontmost element spans x 8.5 and y 1.5.
- **Model texture:** the model's textures are `"0"` and `"particle"`, both `filmcamera:item/camera_model`. The texture is 16 × 16. No two faces share pixels, and light comes from the top left.
- **Unchanged:**
  - `camera_in_hand.json`'s `display` stays, unless the screenshots show it is off.
  - `items/camera.json` stays: the 2D icon in gui, ground, fixed and on_shelf; the 3D model elsewhere.
- **Recipe:** `P G P / L S L / P P P`, where P is `#minecraft:planks`, G is `minecraft:gold_ingot`, L is `minecraft:leather` and S is `minecraft:spyglass`. Category `equipment`.
- **Spelling and commits:** player-facing text uses Canadian spelling ("colour"). Commit messages carry no attribution lines.
- **Where to build:** while dev clients might be open, build and test in the scratch copy (sync with `git ls-files -co --exclude-standard -z | xargs -0 cp --parents -t $D`), not in the repo's own `build/`.

## Review Focus

1. **Mixed planks:** one camera crafted from two kinds of planks (oak and spruce) must still work, as vanilla's own planks recipes do. Pinned in Task 3.
2. **Leather in the wrong row:** a near-miss grid (leather swapped with planks) must not make a camera. Pinned in Task 3.
3. **Stray pixels:** a half-transparent or off-palette pixel in either texture shows as a fringe in game. Pinned in Task 1 and Task 2 by the palette test, which also requires alpha of exactly 0 or 255.
4. **Faces stretching:** a face whose UV rectangle is a different size from the face shows smeared pixels. Pinned in Task 2: each face's UV size must equal its face size.
5. **Raised at the eye in third person:** the new bellows stick out further at the front, so the "head" placement may poke into the face. Checked by eye on `v11_third_person_raised` and `v11_camera_held_closeup` in Task 4; re-tune `head` only if it does.

---

### Task 1: The icon

**Files:**
- Create: `common/src/test/java/filmcamera/art/CameraArtTest.java`
- Modify (rewrite): `tools/textures/camera_icon.py`
- Modify (generated): `common/src/main/resources/assets/filmcamera/textures/item/camera.png`

**Interfaces:**
- Produces:
  - `CameraArtTest.PALETTE`, a `Set<Integer>` of the 22 colours as `0xFFRRGGBB`;
  - `static BufferedImage CameraArtTest.texture(String name)`, which reads `/assets/filmcamera/textures/item/<name>.png` from the test classpath;
  - `static void CameraArtTest.assertPaletteOnly(BufferedImage img, String what)`.
  - Task 2 adds its tests to the same class.

- [ ] **Step 1: Write the failing test**

```java
@Test
void iconIsSixteenSquareInThePaletteOnly() {
    BufferedImage icon = texture("camera");
    assertEquals(16, icon.getWidth());
    assertEquals(16, icon.getHeight());
    assertPaletteOnly(icon, "camera.png");   // every pixel: alpha 0, or alpha 255 with an RGB in PALETTE
}

@Test
void iconShowsAllFourMaterials() {
    // wood, brass, bellows and glass each appear at least once
}
```

- [ ] **Step 2: Run it to see it fail**

Run: `./gradlew :common:test --tests filmcamera.art.CameraArtTest`
Expected: FAIL. Today's icon has a black outline, `101010`, which is not in the palette.

- [ ] **Step 3: Rewrite `tools/textures/camera_icon.py`**
  - Usage: `python camera_icon.py <assets/filmcamera/textures dir>`, which writes `item/camera.png`.
  - Draw the chosen mock-up's three-quarter view:
    - the front face at x 3–12, y 5–15, with a box depth of 3 px going up and to the right;
    - brass corners;
    - bellows frames at (4,6,11,14), (4,7,10,14) and (4,8,9,14);
    - a lens centred at (6.5, 11.0) with radius 2.6;
    - a knob at (10, 0).
  - The scratchpad script `cam_front.py`'s `three_quarter()` drew exactly this. Reproduce it so the output is pixel-identical to `docs/superpowers/specs/2026-12-03-camera-icon-mockup.png`.
  - The docstring says what it draws and that rerunning it overwrites hand edits. Drop the old "first draft" warning.

- [ ] **Step 4: Generate and compare**

Run: `cd tools/textures && python camera_icon.py ../../common/src/main/resources/assets/filmcamera/textures` and then a one-line Pillow comparison with the mock-up.
Expected: identical (0 differing pixels).

- [ ] **Step 5: Run the test**

Run: `./gradlew :common:test --tests filmcamera.art.CameraArtTest`
Expected: PASS.

- [ ] **Step 6: Commit** `tools/textures/camera_icon.py`, `camera.png` and `CameraArtTest.java`: "Camera icon: a wooden box camera in three-quarter view".

### Task 2: The held 3D model

**Files:**
- Create: `tools/models/camera_model.py`
- Modify (generated):
  - `common/src/main/resources/assets/filmcamera/models/item/camera_shape.json`
  - `common/src/main/resources/assets/filmcamera/textures/item/camera_model.png`
- Test: `common/src/test/java/filmcamera/art/CameraArtTest.java`

**Interfaces:**
- Consumes: `CameraArtTest.texture`, `assertPaletteOnly` and `PALETTE` from Task 1.
- Produces: `camera_shape.json`. It has no `display` block; placement stays in `camera_in_hand.json`, which names `filmcamera:item/camera_shape` as its parent.

- [ ] **Step 1: Write the failing tests.** Read `/assets/filmcamera/models/item/camera_shape.json` from the classpath with Gson.

```java
@Test void modelTextureIsInThePaletteOnly()      // texture("camera_model"): 16x16, assertPaletteOnly
@Test void modelUsesItsOwnTexture()              // textures."0" and textures."particle" == "filmcamera:item/camera_model"
@Test void modelStaysInsideTheOldEnvelope()      // every element: 5<=from.x, to.x<=12; 0<=from.y, to.y<=5; 4<=from.z, to.z<=10
@Test void lensIsOnTheOldAxis()                  // the element with the lowest from.z: from.x<=8.5<=to.x and from.y<=1.5<=to.y
@Test void everyFaceHasItsOwnPixels()            // each face: uv inside 0..16; |uv width|,|uv height| == the face's size
                                                 // in the element (north/south: dx,dy; east/west: dz,dy; up/down: dx,dz);
                                                 // no two faces' uv rectangles overlap
@Test void modelHasTheBodyBellowsLensAndKnob()   // at least 5 elements; the knob is an element with from.y >= 4
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :common:test --tests filmcamera.art.CameraArtTest`
Expected: FAIL. At least `modelTextureIsInThePaletteOnly` fails, because today's texture is black and chrome, and `everyFaceHasItsOwnPixels` fails, because the Blockbench model reuses pixels.

- [ ] **Step 3: Write `tools/models/camera_model.py`**
  - Usage: `python camera_model.py <assets/filmcamera dir>`, which writes `models/item/camera_shape.json` and `textures/item/camera_model.png`.
  - One table lists the boxes: name, from, to, and the palette for each face.
  - The script packs each visible face into its own rectangle of the 16 × 16 texture and paints it lit from the top left: lighter on top, darker at the bottom and on the east and west sides.
  - Faces that touch another box (for example a bellows' south face against the body) are left out.
  - Starting boxes; the exact sizes are the builder's, within the constraints:

| Part | from | to | Materials |
|---|---|---|---|
| body | [5,0,7] | [12,4,9] | wood, with brass corner pixels |
| bellows, back | [6,0,6] | [11,4,7] | bellows palette, the top row lighter |
| bellows, front | [7,0,5] | [10,3,6] | bellows palette |
| lens | [7.5,0.5,4] | [9.5,2.5,5] | brass sides, glass north face with a white glint at its top left |
| knob | [10,4,7.5] | [11,5,8.5] | brass |

  - If a half-unit `from` or `to` would make a face's size and its UV size disagree, make the box whole units instead, as long as it stays on the axis. If that happens, record a ledger ruling.

- [ ] **Step 4: Generate**

Run: `cd tools/models && python camera_model.py ../../common/src/main/resources/assets/filmcamera`
Expected: both files written. Then run `./gradlew :common:test --tests filmcamera.art.CameraArtTest`.
Expected: PASS.

- [ ] **Step 5: Commit** `tools/models/camera_model.py`, `camera_shape.json` and `camera_model.png`: "Camera model: the wooden box camera in plain boxes".

### Task 3: The recipe

**Files:**
- Modify:
  - `common/src/main/resources/data/filmcamera/recipe/camera.json`
  - `common/src/gametest/java/filmcamera/test/ItemsGameTest.java:158-169` (`cameraCraftedFromLeverSpyglassAndIron`)
  - `README.md:20`
  - `docs/store-page.md:57`

- [ ] **Step 1: Replace the gametest** with three tests that share a `craft(List<ItemStack> grid)` helper. The helper returns `Optional<ItemStack>`: the assembled result, or empty.

```java
@ModGameTest void cameraCraftedFromPlanksGoldLeatherAndSpyglass(helper)
    // OAK_PLANKS, GOLD_INGOT, OAK_PLANKS / LEATHER, SPYGLASS, LEATHER / OAK_PLANKS x3  -> is(ModItems.CAMERA)
@ModGameTest void cameraTakesMixedPlanks(helper)
    // the same grid with SPRUCE_PLANKS in the top-left and bottom-right slots -> is(ModItems.CAMERA)
@ModGameTest void cameraNeedsTheBellowsInTheMiddleRow(helper)
    // LEATHER, GOLD_INGOT, LEATHER / OAK_PLANKS, SPYGLASS, OAK_PLANKS / OAK_PLANKS x3 -> empty
@ModGameTest void oldIronRecipeNoLongerMakesACamera(helper)
    // LEVER, IRON_INGOT, STONE_BUTTON / IRON_INGOT, SPYGLASS, IRON_INGOT / _, IRON_INGOT, _ -> empty
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :fabric:runGameTest`
Expected: FAIL. The first two find no recipe, and the last one still makes a camera.

- [ ] **Step 3: Rewrite `recipe/camera.json`** with the Global Constraints recipe, keys `P G L S`. Keep `"category": "equipment"` and the result `filmcamera:camera`.

- [ ] **Step 4: Run both loaders' server gametests**

Run: `./gradlew :fabric:runGameTest :neoforge:runGameTestServer --continue`
Expected: all pass. Fabric goes from 49 to 52 tests and NeoForge from 50 to 53.

- [ ] **Step 5: Update the recipe line in the README and the store page**
  - README.md line 20: "Planks, gold ingot, planks on top; leather, spyglass, leather in the middle; three planks at the bottom (any kind of planks)".
  - store-page.md line 57: the same wording, matching that table's style.

- [ ] **Step 6: Commit**: "Camera recipe: planks, gold, leather and a spyglass, matching its new look".

### Task 4: Check it in game, and update the docs

**Files:**
- Modify:
  - `README.md:98` (drop "Both ship as placeholders, and"; keep the sentence's point that you can replace them without touching code)
  - `fabric/src/gametest/java/filmcamera/test/client/ItemsLookClientGameTest.java:12` (the Javadoc says "placeholder art"; make it "the item art")
  - `docs/previews/camera-icon.png` and `docs/previews/camera-model-in-game.png`
- Maybe modify: `common/src/main/resources/assets/filmcamera/models/item/camera_in_hand.json`, only if a screenshot shows it is off

- [ ] **Step 1: Run the full check in the scratch copy**

Run: `./gradlew build :fabric:runClientGameTest :neoforge:runClientAudit --continue`
Expected:
- the build passes, including `CameraArtTest`;
- every client gametest passes;
- the NeoForge audit prints OK.

- [ ] **Step 2: Look at the screenshots** in `fabric/build/run/clientGameTest/screenshots/`:
  - `task6_wall_and_firstperson` (item frames, ground, hotbar);
  - `task6_thirdperson` and `task6_inventory`;
  - `v11_camera_lowered`, `v11_camera_raise_*`, `v11_camera_lowered_third_person_front` and `_back`;
  - `v11_third_person_raised` and `v11_camera_held_closeup`.

  Expected:
  - the icon matches the mock-up;
  - the held model reads as the same wooden camera, lens forward;
  - nothing clips into the hand or the face.

  If something is off, change only the matching `display` entry in `camera_in_hand.json`, record a ledger ruling, and rerun the client gametests.

- [ ] **Step 3: Refresh the previews**
  - `docs/previews/camera-icon.png`: the new icon, scaled ×16 with nearest-neighbour.
  - `docs/previews/camera-model-in-game.png`: a copy of `v11_camera_held_closeup.png`.

- [ ] **Step 4: Make the README and Javadoc edits listed above, then commit**: "Docs: the wooden camera is the real art now".

- [ ] **Step 5: Show the user** the screenshots named in Step 2 and the previews. The user reviews them before any merge (spec: "The user reviews those screenshots before merge").
