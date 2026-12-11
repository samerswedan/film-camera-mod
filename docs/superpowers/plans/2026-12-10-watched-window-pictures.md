# Watched pictures through the window — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Now and then, when the player is indoors, the watcher photographs them from outside through a window.

**Architecture:** A new pure picker, `WindowViewpoints`, walks sight lines out from the player's head through glass
and places the camera outside on one of them, using the existing `Viewpoints.World` view of the level (two new
methods: `isGlass`, `canSeeSky`). `WatchedShots` tries it first when the player is indoors, the last picture wasn't
a window picture and a 1-in-4 draw passes; the request tells the client to aim straight at the chest (no `Framing`
turn).

**Tech Stack:** Minecraft 26.3, Fabric + NeoForge from the shared `common` module, Java 25, JUnit 5, server game
tests (`@ModGameTest`, listed in `ModGameTests.CLASSES`), Fabric client game tests (`-PclientTests=`).

**Spec:** `docs/superpowers/specs/2026-12-10-watched-window-pictures-design.md`

## Global Constraints

- Indoors: the block at the player's head cannot see the sky.
- Window picture only if: indoors, the previous kept picture of this player was not a window picture, and a 1-in-4 draw passes. Otherwise exactly today's behaviour.
- "Previous was a window picture" lives in `WatchedShots`' per-player state; it need not survive a restart.
- Sight lines from the head (feet + 1.62): every 7.5° of yaw (48), pitches −10°, 0°, +10° (144 lines), walked up to 10 blocks.
- On a line: air (`isClear`) first; the first non-air must be glass; further glass allowed; then air. Outside: within 2 blocks past the glass some block on the line can see the sky.
- Camera distance past the glass: far 6–12 blocks (3 in 4 window pictures), close 1–2 blocks (1 in 4); if the chosen kind finds nothing, try the other.
- Camera spot: loaded, clear, and every block crossed to the head (feet + 1.62) and to the chest (feet + 1.0) is air or glass.
- No ground needed under the camera.
- Prefer shade: sort working spots by `light` at the camera block, ascending; pick at random among the darkest `Viewpoints.BEST` (3). No spot refused for light.
- The light rule at the player's head (`MIN_LIGHT` unless `ambientLit`) applies to window pictures too.
- Glass = glass, stained glass, tinted glass, glass panes, stained glass panes. Not iron bars, leaves, ice.
- Window requests are aimed at the chest with no `Framing` turn; outdoor requests keep the turn.
- No new config option; the picture is an ordinary Strange Photograph.
- Commits end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Gradle through the OneDrive retry wrapper: `W=.superpowers/sdd/2026-12-10-watched-window-pictures; G=.superpowers/sdd/2026-12-10-watched-photos/g.sh`, then `LOG=$W/x.log $G <tasks> --console=plain`. `RoomWorld.canSeeSky` treats glass above as roof, as the real level's heightmap does.

## Review Focus

- A window in a wall of glass (a glass room or greenhouse): lines cross glass, then air, then more glass; the spot must still be outside with only air and glass in between — test in Task 1 (`aGlassHouseStillNeedsTheSkyBeyond`).
- The player standing right against the window (head block next to the glass): lines meet glass at once; spots must still work — test in Task 1 (`standingAtTheGlassStillWorks`).
- The upload completing after the player left: the "last was a window" bookkeeping must not crash on a missing state — test in Task 3 (`aWindowPictureKeptAfterLeavingDoesNotCrash`).
- Unloaded chunks beyond the glass (far shots at the render edge): never a spot in an unloaded block — test in Task 1 (`noSpotInUnloadedBlocks`).
- Glass panes are thin: a line through a pane's block but beside its thin shape still counts as crossing glass (block-level check, not shapes) — covered by the game test in Task 2 (`aRealRoomWithAPaneWindowGivesASpot`).

---

### Task 1: The window picker

**Files:**
- Modify: `common/src/main/java/filmcamera/watched/Viewpoints.java` (World interface; light rule helper)
- Create: `common/src/main/java/filmcamera/watched/WindowViewpoints.java`
- Create: `common/src/test/java/filmcamera/watched/RoomWorld.java` (test world)
- Test: `common/src/test/java/filmcamera/watched/WindowViewpointsTest.java`

**Interfaces:**
- Produces, in `Viewpoints.World`:
  - `default boolean isGlass(BlockPos pos) { return false; }`
  - `default boolean canSeeSky(BlockPos pos) { return true; }`
- Produces, in `Viewpoints`: `static boolean litEnough(World world, Vec3 head)` (today's check, `pick` uses it).
- Produces, in `WindowViewpoints`:
  - `public enum Kind { FAR, CLOSE }`
  - `public static boolean indoors(Viewpoints.World world, Vec3 playerFeet)`
  - `public static Optional<Vec3> pick(Viewpoints.World world, Vec3 playerFeet, RandomSource random)`: light rule, then the kind draw (CLOSE 1 in 4), then the other kind if empty. Empty if not indoors.
  - `public static Optional<Vec3> spot(Viewpoints.World world, Vec3 playerFeet, Kind kind, RandomSource random)`: one kind only, no light rule, no indoors check.
  - `static boolean onlyAirAndGlass(Viewpoints.World world, Vec3 from, Vec3 to)`: every block crossed is `isClear` or `isGlass`.

`RoomWorld` (test world): solid blocks in a set, glass in a set, `isClear` = neither; `canSeeSky` = nothing solid or glass anywhere above in the column; `light` = a settable `ToIntFunction<BlockPos>` (default 15); `isLoaded` = a settable predicate (default true); `clearLine` as `ViewpointsTest`'s; `skyLight` 15; `underLeaves` false. Builders: `room()` — floor at y=0 from −12..12, stone walls round x,z ∈ [−3,3] for y 1..3, roof at y=4 over the room; player feet at (0.5, 1, 0.5). `window(BlockPos...)` turns wall blocks into glass. `bars(BlockPos...)` puts solid non-glass blocks (iron bars) in their place.

- [ ] **Step 1: Write the failing tests** in `WindowViewpointsTest`, with a south window `glass (0,2,3)` and `(1,2,3)` and `(0,1,3)`, `(1,1,3)` unless the test says otherwise. Define `distanceFromGlass(spot)` as `spot.z - 4` (the glass's outer face is z = 4).
  - `insideARoomIsIndoorsAndOutsideIsNot`: `indoors(room, FEET)` true; with the roof removed false.
  - `aRoomWithAWindowGivesAFarSpotOutsideThroughIt`: for seeds 0..19, `spot(FAR)` present; `spot.z > 4`; `6 - 0.5 <= distanceFromGlass <= 12 + 0.5`; `onlyAirAndGlass(spot, head)` and `(spot, chest)`; the segment spot→head crosses at least one glass block.
  - `closeSpotsAreOneToTwoBlocksFromTheGlass`: `spot(CLOSE)` present, `0.5 <= distanceFromGlass <= 2 + 0.5`.
  - `noWindowNoSpot`: plain room → `pick` empty for seeds 0..19.
  - `outdoorsNoWindowSpot`: room without roof, window in → `pick` empty.
  - `ironBarsAreNotAWindow`: bars where the window was → `spot(FAR)` and `spot(CLOSE)` empty.
  - `aWallBeyondTheGlassIsNotSeenThrough`: solid wall z = 7, x −12..12, y 0..8 → `spot(FAR)` empty, `spot(CLOSE)` present.
  - `hiddenBelowTheSillIsNotUsed`: window only at `(0,3,3)`, `(1,3,3)` → `pick` empty for seeds 0..19.
  - `inTheDarkNoWindowPicture`: light at the head `MIN_LIGHT - 1` → `pick` empty; at `MIN_LIGHT` present.
  - `theDarkerSideIsPreferred`: windows south (z = 3) and north (z = −3, `(0,1,−3)`, `(0,2,−3)`, `(1,1,−3)`, `(1,2,−3)`); light 15 for z > 0, 0 for z < 0 → for seeds 0..19 `spot(FAR).z < 0`.
  - `pickFallsBackToTheOtherKind`: the wall at z = 7 from above → `pick` present for every seed 0..39 (far ones fail, close ones are used).
  - `aGlassHouseStillNeedsTheSkyBeyond`: whole south wall glass (x −3..3, y 1..3, z = 3) and a glass canopy at y = 4 over x −12..12, z 4..8 → nothing past the glass sees the sky within 2 blocks, so `spot(FAR)` and `spot(CLOSE)` are both empty; with the canopy removed both are present.
  - `standingAtTheGlassStillWorks`: player feet (0.5, 1, 2.5) → `spot(FAR)` present.
  - `noSpotInUnloadedBlocks`: loaded only for z < 6 → `spot(FAR)` empty.
  - `sameSeedSameSpot`: `spot(FAR, seed 5)` equal twice.

- [ ] **Step 2: Run them to watch them fail**

Run: `LOG=$W/t1-red.log $G :common:test --tests '*WindowViewpointsTest'`
Expected: FAIL (does not compile: `WindowViewpoints` missing).

- [ ] **Step 3: Implement** the `World` defaults, `Viewpoints.litEnough` (and `pick` using it), and `WindowViewpoints`.

The line walk, per direction `d` (unit vector from yaw `k·7.5°`, pitch −10/0/+10; yaw as Minecraft's, the rest is free):

```
t = 0; state = AIR; glassExit = NaN
step along head + d·t, 0.05 at a time, to t = 10, visiting each new block once:
  AIR:   isClear → continue;  isGlass → state = GLASS;  else → line fails
  GLASS: isGlass → continue;  isClear → state = OUT, glassExit = t;  else → line fails
  OUT:   stop
line works if state == OUT and some block on head + d·s, s ∈ [glassExit, glassExit + 2], canSeeSky
```

For a working line, try 4 distances drawn in the kind's band (far 6–12, close 1–2) past `glassExit`: the camera is `head + d·(glassExit + distance)`; keep the first that is loaded, `isClear`, and has `onlyAirAndGlass` to head and chest. Collect one spot per working line, sort by `light(BlockPos.containing(spot))` ascending, and pick at random among the first `Viewpoints.BEST`. `onlyAirAndGlass` steps 0.05 along the segment and checks each block (`isLoaded` too).

- [ ] **Step 4: Run them to watch them pass**

Run: `LOG=$W/t1.log $G :common:test`
Expected: BUILD SUCCESSFUL, the new tests and `ViewpointsTest` all pass.

- [ ] **Step 5: Commit**: `Watched photos: a picker for spots outside a window`

### Task 2: Glass and sky in a real level

**Files:**
- Modify: `common/src/main/java/filmcamera/watched/Viewpoints.java` (`of(ServerLevel)`)
- Create: `common/src/gametest/java/filmcamera/test/WatchedWindowGameTest.java`
- Modify: `common/src/gametest/java/filmcamera/test/ModGameTests.java` (add the class to `CLASSES`)

**Interfaces:**
- Consumes: Task 1's `World.isGlass`, `World.canSeeSky`, `WindowViewpoints.spot`, `Kind`.
- Produces: `Viewpoints.of(level).isGlass(pos)` true for blocks in `c:glass_blocks` or `c:glass_panes` (`TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "glass_blocks"))`, same for panes); `canSeeSky(pos)` = `level.canSeeSky(pos)`.

- [ ] **Step 1: Write the failing game tests**
  - `glassCountsAndBarsDoNot`: set each block at one spot in turn; `isGlass` true for `GLASS`, `WHITE_STAINED_GLASS`, `TINTED_GLASS`, `GLASS_PANE`, `RED_STAINED_GLASS_PANE`; false for `IRON_BARS`, `OAK_LEAVES`, `ICE`, `STONE`.
  - `aRealRoomWithAGlassWindowGivesASpot`: build a stone room (interior 3×3, walls and roof, floor) inside the test area, a 2×2 `GLASS` window in one wall at the player's head and chest height; `WindowViewpoints.indoors` true at the player's feet; `spot(world, feet, CLOSE, RandomSource.create(1))` present and outside the room.
  - `aRealRoomWithAPaneWindowGivesASpot`: the same with `GLASS_PANE`.

- [ ] **Step 2: Run them to watch them fail**

Run: `LOG=$W/t2-red.log $G :fabric:runGameTest`
Expected: `glassCountsAndBarsDoNot` fails ("GLASS ... isGlass"), the room tests fail (no spot).

- [ ] **Step 3: Implement** `isGlass` and `canSeeSky` in `Viewpoints.of`.

- [ ] **Step 4: Run them to watch them pass** on both loaders

Run: `LOG=$W/t2.log $G :fabric:runGameTest :neoforge:runGameTest`
Expected: "All N required tests passed" for each.

- [ ] **Step 5: Commit**: `Watched photos: glass and sky as the window picker sees a real level`

### Task 3: Asking for window pictures

**Files:**
- Create: `common/src/main/java/filmcamera/watched/WatchedSpot.java`
- Modify: `common/src/main/java/filmcamera/watched/WatchedShots.java`
- Modify: `common/src/main/java/filmcamera/net/ModPayloads.java` (`WatchedRequestPayload`)
- Modify: `common/src/client/java/filmcamera/client/watched/WatchedCapture.java`
- Modify: `common/src/gametest/java/filmcamera/test/WatchedShotGameTest.java` (its pickers return `WatchedSpot`)
- Test: `common/src/gametest/java/filmcamera/test/WatchedWindowGameTest.java`, `fabric/src/gametest/java/filmcamera/test/client/WatchedShotClientGameTest.java`
- Modify: `README.md` ("Found in chests": one sentence on pictures taken through a window)

**Interfaces:**
- Consumes: `WindowViewpoints.indoors`, `WindowViewpoints.pick`.
- Produces:
  - `public record WatchedSpot(Vec3 pos, boolean window)`
  - `WatchedRequestPayload(UUID requestId, Vec3 pos, boolean centred)` (codec adds `ByteBufCodecs.BOOL`)
  - `WatchedShots.attempt(ServerPlayer, int now, Function<ServerPlayer, Optional<WatchedSpot>> picker)`; the request's `centred` = `spot.window()`.
  - `static final int WINDOW_ONE_IN = 4`
  - `public static Optional<WatchedSpot> pickSpotForTests(ServerPlayer)` (the real picker)
  - `public static void setWindowDrawForTests(Boolean always)`: `TRUE` the draw always passes, `FALSE` never, `null` back to 1 in 4.
  - `WatchedCapture.lastTurnForTests` (`double[]`), `WatchedCapture.lastRequestPosForTests` (`Vec3`)

Behaviour: the `Permit` carries `window`. In `complete`'s develop callback, once the picture is kept, set the player's `State.lastWasWindow = permit.window()` if their state still exists. The real picker: if `indoors`, `!lastWasWindow` and the draw passes, try `WindowViewpoints.pick`; if present, return it as a window spot; otherwise `Viewpoints.pick` as an outdoor spot. The client: `turn = request.centred() ? {0, 0} : Framing.offset(...)`.

- [ ] **Step 1: Write the failing tests**
  - Game test `indoorsWithAWindowTheRequestIsCentred`: the room from Task 2, the mock player inside, `setWindowDrawForTests(TRUE)`, `makeDueForTests`; `attempt(player, now, WatchedShots::pickSpotForTests)` present with `centred()` true.
  - `afterAWindowPictureTheNextIsNot`: as above, then `complete(player, request.requestId(), pixels)`; after the develop (`runAfterDelay(2, ...)`), `makeDueForTests` again and attempt: empty or `centred()` false.
  - `outdoorsNeverAWindowRequest`: open ground, draw forced → the request, if any, has `centred()` false.
  - `withTheDrawFailingNoWindowRequest`: the room, `setWindowDrawForTests(FALSE)` → empty or `centred()` false.
  - `aWindowPictureKeptAfterLeavingDoesNotCrash`: window request, `complete`, then `WatchedShots.left(player)` before the develop finishes; after 2 ticks the picture is in `WatchedData` and nothing threw.
  - Each test resets `setWindowDrawForTests(null)` before it succeeds.
  - Client test (in `WatchedShotClientGameTest`): build a stone room with a glass window round the player (commands `fill` / `setblock`), run `/filmcamera watched take @p` with the draw forced (a `runOnServer` call to `setWindowDrawForTests(TRUE)`); wait for the picture to be kept; check `lastTurnForTests` is `{0, 0}`; then, with the player moved out of the room, `requestLocal(lastRequestPosForTests, chest, done)` and compare the centre with a capture taken with the player in (as `WatchedCaptureClientGameTest.centreDifference`, > 12); screenshot `watched_window`.

- [ ] **Step 2: Run them to watch them fail**

Run: `LOG=$W/t3-red.log $G :fabric:runGameTest`
Expected: does not compile (`WatchedSpot`, `centred()` missing).

- [ ] **Step 3: Implement** `WatchedSpot`, the payload field, the `WatchedShots` changes and the client's `centred` handling; update `WatchedShotGameTest`'s `ALWAYS` picker to `Optional.of(new WatchedSpot(..., false))`. README sentence.

- [ ] **Step 4: Run everything**

Run: `LOG=$W/t3.log $G build :fabric:runClientGameTest`
Expected: BUILD SUCCESSFUL; both loaders "All N required tests passed"; client tests pass. Look at `watched_window.png`: the player seen through the glass.

- [ ] **Step 5: Commit**: `Watched photos: now and then a picture through the window`
