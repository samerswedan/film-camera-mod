# Photo Icon and Focal Length Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Prints show a photo on the game's own paper icon, and the camera's 1×–4× zoom becomes an 18–55 mm lens that sets the same angle of view for every player.

**Architecture:** The icon is an item model with two layers: `minecraft:item/paper` underneath and our see-through photo on top, drawn by a script. The lens lives in the pure-Java `CameraState`: a list of focal-length stops and a function from focal length, window size and raise progress to the field of view. `CameraFovMixin` returns that value, and the viewfinder prints the focal length.

**Tech Stack:** Java 25, Minecraft 26.3 (unobfuscated), Fabric + NeoForge multiloader (`common`/`fabric`/`neoforge`), JUnit 5, Fabric client gametests, Python 3 + Pillow for textures.

**Spec:** `docs/superpowers/specs/2026-12-02-photo-icon-and-focal-length-design.md`

## Global Constraints

- The jar ships none of Mojang's pixels. The paper comes from the model reference `minecraft:item/paper`, never from a copied texture.
- Focal stops are exactly 18, 20, 22, 24, 26, 28, 31, 35, 38, 42, 46, 50 and 55 mm. The lens starts at 18 mm.
- Angle of view across the viewfinder square: `2·atan(12 / f)` degrees. While raised, it replaces the game's FOV; the player's FOV slider and FOV effects have no say.
- The lens keeps its stop when the camera is lowered, and goes back to 18 mm when the player leaves the world.
- Player-facing text uses Canadian spelling ("colour"). Ids stay as they are.
- No commit attribution lines. No push or merge without the owner's word. Work on branch `focal-length`, cut from `main`.
- If dev clients may be running, build and test in a scratch copy of the tree, because the clients load classes from `build/`.
- Full check: `./gradlew build :fabric:runClientGameTest :neoforge:runClientAudit --continue`. `MultiplayerClientGameTest`'s 60-print wait is known to be flaky: rerun once before investigating.

## Review Focus

1. **FOV far from 70** (slider at 30 or 110, or sprinting): raising and lowering must glide between the game's FOV and the lens angle, never snap. Pinned by `viewFovBlendsWithRaise` in Task 2.
2. **Window taller than wide, or 0×0 while minimised:** the square still gets the lens angle, and nothing returns NaN or infinity. Pinned by `tallWindowWidensVerticalFov` and `zeroSizeWindowIsTreatedAsSquare` in Task 2.
3. **Trackpad scrolling** sends fractional and zero deltas: zero must not move the lens, and any non-zero delta moves exactly one stop. Pinned by `scrollMovesOneStopPerNotch` in Task 2.
4. **Leaving one world and joining another:** the lens is back at 18 mm. Pinned by `resetLensGoesBackTo18` in Task 2, plus the `onDisconnect` wiring in the same task.
5. **A blank print** (no photo data) still shows the colour photo on paper. Pinned by the blank-print check kept in Task 1.

---

### Task 1: Photo on vanilla paper

**Files:**
- Create: `tools/textures/photo_icon.py`
- Modify (regenerated): `common/src/main/resources/assets/filmcamera/textures/item/photo.png`, `.../textures/item/photo_bw.png`
- Modify: `common/src/main/resources/assets/filmcamera/models/item/photo.json`, `.../models/item/photo_bw.json`
- Modify: `fabric/src/gametest/java/filmcamera/test/client/PhotoIconsClientGameTest.java`
- Modify: `README.md` (the texture paragraph under "Replacing the camera model")

**Interfaces:**
- Produces: nothing later tasks use.

- [ ] **Step 1: Change the gametest to expect two layers.** Replace `sprite(...)` with `Set<Identifier> sprites(Minecraft mc, ItemStack stack)`. It collects the sprite name of every quad in every layer of the `ItemStackRenderState` (see `ItemStackRenderState` and its layer class under `.superpowers/mcsrc` for the accessors). Then check:
  - colour print → `{minecraft:item/paper, filmcamera:item/photo}`
  - B&W print → `{minecraft:item/paper, filmcamera:item/photo_bw}`
  - blank print → `{minecraft:item/paper, filmcamera:item/photo}`

  Keep the screenshot.

- [ ] **Step 2: Run it and watch it fail.**
  Run: `./gradlew :fabric:runClientGameTest`
  Expected: FAIL at "a colour print should show [minecraft:item/paper, filmcamera:item/photo]", because the set has only `filmcamera:item/photo`.

- [ ] **Step 3: Write `tools/textures/photo_icon.py`.**
  - Usage: `python photo_icon.py <assets/filmcamera/textures dir>`.
  - It writes `item/photo.png`, then `item/photo_bw.png` through `photo_bw.black_and_white` (import it from the same folder).
  - `photo.png` is 16×16, transparent except for these pixels, which are our own placed to fit vanilla's sheet:

  ```python
  # row: (first column, last column), inclusive
  AREA = {4: (9, 10), 5: (7, 11), 6: (6, 12), 7: (5, 12), 8: (4, 12), 9: (5, 10), 10: (6, 9), 11: (7, 7)}
  SUN = {(10, 4), (11, 5), (10, 5)}
  depth = 0.6 * x + 0.8 * y          # distance in from the sheet's upper-left long edge
  # sun if in SUN; sky if depth < 11.0; hill if depth < 11.6; else grass
  SKY, SKY_HI, SUN_C = (140, 192, 242), (169, 210, 247), (255, 241, 168)
  HILL, GRASS, GRASS_LIT, GRASS_SHADE = (63, 125, 42), (92, 156, 52), (120, 180, 67), (75, 138, 47)
  # sky: SKY_HI if (x + y) % 5 == 0 else SKY
  # grass: GRASS_LIT if (x + 2*y) % 5 == 0, else GRASS_SHADE if (2*x + y) % 7 == 0, else GRASS
  ```

  This is the mock-up the owner approved on 2026-12-02. Run the script.
- [ ] **Step 4: Point both models at the paper.**
  - `models/item/photo.json`: `"layer0": "minecraft:item/paper"`, `"layer1": "filmcamera:item/photo"`.
  - `models/item/photo_bw.json`: the same, with `layer1` set to `filmcamera:item/photo_bw`.
- [ ] **Step 5: Run the gametest and look at the screenshot.**
  Run: `./gradlew :fabric:runClientGameTest`
  Expected: PASS. `photo_icons_and_empty_darkroom.png` shows both prints as paper with a photo on it.
- [ ] **Step 6: Update the README texture paragraph.**
  - The print icon is the game's own paper with `photo.png` on top as a see-through layer.
  - `photo.png` is drawn by `tools/textures/photo_icon.py`, which also makes `photo_bw.png`.
  - The jar still ships none of Mojang's pixels.
- [ ] **Step 7: Commit.** `git add` the script, both PNGs, both models, the test and the README. Message: `Print icon: a photo on the game's own paper`.

### Task 2: The 18–55 mm lens

**Files:**
- Modify: `common/src/main/java/filmcamera/camera/CameraState.java`
- Modify: `common/src/main/java/filmcamera/mixin/client/CameraFovMixin.java` (find its exact path with `git ls-files | grep CameraFovMixin`)
- Modify: `MouseScrollMixin.java` (comment and method name only: "zoom" becomes "focal length")
- Modify: `common/src/client/java/filmcamera/client/camera/CameraInput.java`
- Test: `common/src/test/java/filmcamera/camera/CameraStateTest.java`

**Interfaces:**
- Produces, in `CameraState`:
  - `public static final int[] FOCAL_STOPS_MM`
  - `public int focalLengthMm()`
  - `public void scroll(double delta)`
  - `public void resetLens()`
  - `public static double angleOfViewDegrees(int focalMm)`
  - `public double viewFov(double gameFov, int width, int height, long nowMillis)`
- Removes: `MIN_ZOOM`, `MAX_ZOOM`, `ZOOM_STEP`, `zoom` and `fovMultiplier()`.

- [ ] **Step 1: Replace the three zoom tests in `CameraStateTest` with these.**

```java
@Test void startsAt18() { assertEquals(18, new CameraState().focalLengthMm()); }

@Test void scrollMovesOneStopPerNotch() {
    CameraState s = new CameraState();
    s.scroll(0);    assertEquals(18, s.focalLengthMm());
    s.scroll(0.1);  assertEquals(20, s.focalLengthMm());
    s.scroll(3);    assertEquals(22, s.focalLengthMm());
    s.scroll(-1);   assertEquals(20, s.focalLengthMm());
    for (int i = 0; i < 40; i++) s.scroll(1);
    assertEquals(55, s.focalLengthMm());
    for (int i = 0; i < 40; i++) s.scroll(-1);
    assertEquals(18, s.focalLengthMm());
}

@Test void stopsAreTheSpecList() {
    assertArrayEquals(new int[] {18, 20, 22, 24, 26, 28, 31, 35, 38, 42, 46, 50, 55}, CameraState.FOCAL_STOPS_MM);
}

@Test void angleOfView() {
    assertEquals(67.38, CameraState.angleOfViewDegrees(18), 0.01);
    assertEquals(37.85, CameraState.angleOfViewDegrees(35), 0.01);
    assertEquals(24.62, CameraState.angleOfViewDegrees(55), 0.01);
}

@Test void loweringKeepsTheLens() {
    CameraState s = new CameraState();
    s.raise(0); s.scroll(1); s.scroll(1); s.lower(0);
    assertEquals(22, s.focalLengthMm());
}

@Test void resetLensGoesBackTo18() {
    CameraState s = new CameraState();
    s.scroll(1); s.resetLens();
    assertEquals(18, s.focalLengthMm());
}

@Test void viewFovBlendsWithRaise() {
    CameraState s = new CameraState();
    assertEquals(110.0, s.viewFov(110.0, 1920, 1080, 0), 1e-9);              // in the hand: the game's FOV
    s.raise(0);
    double half = s.viewFov(110.0, 1920, 1080, CameraState.RAISE_MILLIS / 2);
    assertTrue(half < 110.0 && half > 67.38, "gliding: " + half);
    assertEquals(67.38, s.viewFov(110.0, 1920, 1080, CameraState.RAISE_MILLIS), 0.01); // at the eye: the lens
    assertEquals(67.38, s.viewFov(30.0, 1920, 1080, CameraState.RAISE_MILLIS), 0.01);  // whatever the slider says
}

@Test void tallWindowWidensVerticalFov() {
    CameraState s = new CameraState();
    s.raise(0);
    double fov = s.viewFov(70.0, 1000, 2000, CameraState.RAISE_MILLIS);
    double expected = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(67.38) / 2) * 2.0));
    assertEquals(expected, fov, 0.01);
}

@Test void zeroSizeWindowIsTreatedAsSquare() {
    CameraState s = new CameraState();
    s.raise(0);
    assertEquals(67.38, s.viewFov(70.0, 0, 0, CameraState.RAISE_MILLIS), 0.01);
}
```

- [ ] **Step 2: Run the tests and watch them fail.**
  Run: `./gradlew :common:test`
  Expected: compile failure (`focalLengthMm`, `FOCAL_STOPS_MM`, `resetLens`, `angleOfViewDegrees` and `viewFov` don't exist).
- [ ] **Step 3: Implement the lens in `CameraState`.**
  - Store the stop index, starting at 0.
  - `scroll` moves one stop by the sign of `delta`, clamped to the list.
  - `lower()` no longer touches the lens.
  - `viewFov` works like this:
    1. Take the lens angle `a`.
    2. If `height > width > 0`, widen it: `2·atan(tan(a/2)·height/width)`. Otherwise keep `a`.
    3. Return `gameFov + (lensFov − gameFov) · raiseProgress(nowMillis)`.

  Update the class comment to say "focal length" instead of "zoom level".
- [ ] **Step 4: Run the tests and watch them pass.**
  Run: `./gradlew :common:test`
  Expected: PASS, with every other `CameraStateTest` test still green.
- [ ] **Step 5: Wire it in.**
  - `CameraFovMixin`: when `CameraInput.STATE.raiseProgress(CameraInput.now()) > 0`, return `STATE.viewFov(original, window width, window height, now)`, using `Minecraft.getInstance().getWindow()`. This replaces the `raised` check, so lowering glides back too.
  - `CameraInput.register()`: add `ClientPlatform.get().onDisconnect(STATE::resetLens)`. Update its class comment: "scrolling changes the focal length".
  - `MouseScrollMixin`: rename the comment and method only.
- [ ] **Step 6: Run the client checks.**
  Run: `./gradlew :fabric:runClientGameTest :neoforge:runClientAudit --continue`
  Expected: PASS, and the NeoForge audit reports every mixin applied.
- [ ] **Step 7: Commit.** Message: `Camera: an 18-55 mm lens instead of 1x-4x zoom`.

### Task 3: Focal length in the viewfinder, and the docs

**Files:**
- Modify: `common/src/client/java/filmcamera/client/camera/ViewfinderOverlay.java`
- Modify: `fabric/src/gametest/java/filmcamera/test/client/ShootingClientGameTest.java`
- Modify: `README.md`, `docs/store-page.md`, `docs/neoforge-checklist.md`, `docs/superpowers/2026-11-27-film-camera-mod-decisions.md`

**Interfaces:**
- Consumes: `CameraState.focalLengthMm()` from Task 2.

- [ ] **Step 1: Add checks to `ShootingClientGameTest`.**
  - After the two `scroll(1)` calls (near "task11_viewfinder_zoomed"), add `check(ctx.computeOnClient(mc -> CameraInput.STATE.focalLengthMm() == 22), "two notches: 22 mm")`.
  - Where the test lowers the camera and raises it again (the second `holdKey(o -> o.keyUse)`), add `check(... focalLengthMm() == 22, "the lens keeps its setting when lowered")`.
- [ ] **Step 2: Run it.**
  Run: `./gradlew :fabric:runClientGameTest`
  Expected: PASS, since Task 2 already holds this behaviour. These checks guard the real input path; the screenshot in Step 4 is this task's visual proof.
- [ ] **Step 3: Draw the readout.** In `ViewfinderOverlay.draw`, inside the `fade >= 0.99` block, draw `STATE.focalLengthMm() + "mm"` at `x0 + inset + 4`, at the same `textY`, in the same `line` colour with a shadow. This mirrors the shots counter.
- [ ] **Step 4: Run the client gametests and look at the screenshots.**
  Run: `./gradlew :fabric:runClientGameTest`
  Expected: PASS. `task11_viewfinder.png` shows `18mm` at the top left and `task11_viewfinder_zoomed.png` shows `22mm`, both opposite the shots counter and inside the frame corners.
- [ ] **Step 5: Update the text.**
  - README "2. Shoot": "**Scroll** to change the focal length (18 to 55 mm). The focal length shows at the top left, and the shots left at the top right."
  - `docs/store-page.md`:
    - feature line: "with a viewfinder and an 18–55 mm zoom lens";
    - getting started: "scroll to change the focal length";
    - 1.0.0 changelog: "Film camera with a viewfinder and an 18–55 mm zoom lens".
  - `docs/neoforge-checklist.md`, the Zoom item: "**Focal length.** Scroll while raised: the view narrows from 18 mm to 55 mm and back in steps, the readout at the top left follows, and the hotbar slot doesn't change. Lower and raise again: the focal length is kept."
  - Decisions log: one 2026-12-02 entry covering three things:
    - the paper-layer icon, and why (no Mojang pixels; it follows resource packs);
    - the lens: its stops, the `2·atan(12/f)` angle, and why it ignores the FOV slider;
    - the lens kept on lowering and reset on leaving the world.
- [ ] **Step 6: Full check.**
  Run: `./gradlew build :fabric:runClientGameTest :neoforge:runClientAudit --continue`
  Expected: everything passes. Fabric and NeoForge server gametests, unit tests, Fabric client gametests and the NeoForge mixin audit all pass.
- [ ] **Step 7: Commit.** Message: `Viewfinder shows the focal length; docs describe the 18-55 mm lens`.
