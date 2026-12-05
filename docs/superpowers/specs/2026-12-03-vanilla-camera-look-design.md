# A camera that looks built into the game

Short design, 2026-12-03.

## Why

The user's design philosophy for the mod: everything should look as vanilla as possible, as if Mojang had built the
feature into the game. Today's camera icon and 3D model read as a modern black-and-chrome camera with black outlines,
which vanilla items don't have.

## What vanilla does

- Items are drawn in Minecraft's own materials, 3–4 shades each, lit from the top left.
- The outline is the darkest shade of the material, not black.
- An item's materials echo its recipe: the spyglass is copper and glass because it is crafted from them.
- Flat things are drawn straight on (compass, clock, map) and tools on a diagonal; items are almost never drawn flat
  from the side.
- A 3D held model (`spyglass_in_hand`) is a few plain boxes in the icon's colours.

## How we got here

The user looked at eleven rounds of mock-ups and in-game builds:

| Round | What | User's verdict |
|---|---|---|
| 1 | Iron-and-copper modern cameras (box, SLR, rangefinder) | Picked the SLR, then "still do not like the look" |
| 2 | Detailed SLR | "Doesn't look like a camera. More like random pieces of junk" |
| 3 | Simple, bold bodies with one big lens | "Too modern. Almost like a digicam" |
| 4 | Old cameras: bellows, twin-lens reflex, box camera | Liked the box and the bellows |
| 5 | Box + bellows hybrids from the side | Liked the wooden box with brass corners, but "the side view is not really Minecraft-like" |
| 6 | That camera straight on, with a lens board, and in three-quarter view | Three-quarter view, chosen |
| 7 | After it was built: the user found it too small in hand and missing a viewfinder. Today's camera with a viewfinder, box only, bellows only | Box only, chosen; held size 1.33× |
| 8 | In game: squished, then too big, lens too large and flat, viewfinder not visible from behind, too big in third person, then "should be longer, similar to a Kodak Brownie" | Brownie proportions for the model |
| 9 | A Brownie-shaped icon, and the model with a viewfinder running the whole length of the top | Icon "too long and narrow": **back to the round-7 box icon**. Viewfinder "does not have to extend across the whole body": **shortened to the front half** |
| 10 | That build | Viewfinder moved **to the back of the top**, so it meets your eye when you hold the camera up. Icon "a bit too big": **drawn one step smaller** |
| 11 | That build | "Looks flat in the Z dimension when held in hand": **held turned 30° and tilted 10°**, straightening as it is raised |

The chosen icon (round 7, box only) is saved next to this doc as `2026-12-03-camera-icon-mockup.png`.

## Design

**The look:** an old wooden box camera. No bellows. The held model is shaped like a Kodak Brownie: narrow, tall and
longest from front to back; the icon keeps the squarer box the user preferred at icon size.
- **Body:** a wooden box with gold-coloured brass corners.
- **Front:** a small round brass lens set straight into the box, with the spyglass's teal glass and a white glint.
- **Top:** a short brass viewfinder on the camera's left (the icon's left, the model's east), with glass at both
  ends. On the model it sits at the back of the top, where your eye meets it; the icon keeps it at the top front,
  where it reads at 16 px.
- **Knob:** a brass winding knob; on the model it sticks out of the west side toward the back, on the icon it sits
  on top at the back.
- **Colours:**
  - planks-like wood: `b08a52 a07a46 886539 70522e 553a1f 3a2411`;
  - brass, which is vanilla's gold palette: `fffde0 fdf55f fad64a e9b115 b26411 752802`;
  - the spyglass's glass: `ffffff a8e6e6 68bdbd 339090 1e6566`.
- Every pixel is our own drawing; only the palettes are sampled from vanilla.

**2D icon** (`textures/item/camera.png`):
- The mock-up the user picked: three-quarter view from above and to the right, so the front, top and right side of the
  box show, with the lens in the front, the viewfinder at the top front left and the knob on top.
- One step smaller than the mock-up: a 10 × 10 front, 3 deep, leaving a margin around it like vanilla items; the
  full-size one looked too big.
- `tools/textures/camera_icon.py` is rewritten to draw it, like the mod's other texture scripts. Its old docstring
  warns that re-running it undoes hand edits; that warning goes, because the script becomes the source again.

**3D model** (`models/item/camera_shape.json` and `textures/item/camera_model.png`): the same camera in plain boxes, like
`spyglass_in_hand`.
- **Body:** a wooden box 4 wide × 5 tall × 6 long px, like a Brownie, with brass corner pixels and plank grain. (A
  7 × 4 box looked squished in the hand, 6 × 6 too big, and 5 × 5 × 4 not long enough.)
- **Lens:** a 2 × 2 brass barrel, 2 px deep so it stands out of the front (north), centred, half the front's width;
  its face glass with a white glint.
- **Viewfinder:** a 2 × 1 × 3 px brass box on the back half of the top, east side, so it meets your eye when you hold
  the camera up; glass at both ends so its eyepiece shows from behind. (A 6 px bar along the whole top was too long.)
- **Knob:** a one-pixel brass box sticking out of the west side near the back.
- **Texture:** one 16 × 16 texture in the icon's palettes. Every face uses its own pixels, with no stretching, and
  light comes from the top left.
- **Size and placement:** the model stays hand-sized, at most 8 px along any axis, with its front at the north end.
  When the boxes move, `camera_in_hand.json`'s translations shift so the model's centre stays where the hand held the
  first version, and the raise animation still lines up.
- **Held turned:** in first person the camera is held turned 30° and tilted up 10°, like vanilla's corner-on blocks,
  so its long side and top show; held nearly straight on (10°) its length foreshortened away and it looked flat.
- **Aimed at the viewfinder:** raising the camera in first person turns it to face straight ahead and brings the
  viewfinder's eyepiece to the middle of your view (worked out in `RaisePose`, checked against the model by
  `RaisePoseTest`), so you look into its glass as the viewfinder screen fades in; in third person the camera sits on the face
  with the eyepiece over the eye and the body hanging below it.
- **Held size:** first person 1.33× the first version (scale 1), nudged 1 px left and 0.75 px up so more of it stays
  on screen; third person and at the eye back to the first version's scale (1 and 1.3), because 1.33× looked too big
  there. Scaled about the model's centre.
- **Generated by a script:** a new `tools/models/camera_model.py` writes both the model JSON and its texture, so the
  boxes and their UVs stay consistent.

**Recipe:** the ingredients match what the camera looks like. It first had leather in the middle row for the
bellows; when the bellows went, the user chose planks there instead (2026-12-05).

```
P G P      P = any planks (#minecraft:planks)
P S P      G = gold ingot (brass corners and knob)
P P P      S = spyglass (the lens)
```

This replaces "lever, iron, button / iron, spyglass, iron / _, iron, _". `ItemsGameTest`'s recipe test, the README and
the store page change with it.

**Checks:** client gametest screenshots show the new camera from several angles:
- in the inventory and hotbar;
- in first person, lowered and raised;
- in third person, front and back;
- in an item frame and on the ground.

The user reviews those screenshots before merge.

**Docs:**
- The README's "Replacing the camera model" section stays, since anyone can still swap in their own Blockbench model.
- Its line about the camera shipping as placeholders goes, because this is now the real art.
- `docs/previews/camera-icon.png` and `camera-model-in-game.png` are refreshed from the new screenshots.

## Non-goals

- No new items.
- No change to the viewfinder screen. It already uses the spyglass's own scope glass.
- No change to how the camera works or sounds.

## Left to the builder

- The exact box sizes, within the current model's envelope.
- The pixel-level shading of the model texture, matching the icon.
- Small pixel fixes to the icon if it reads badly in game, as long as the shape and materials stay the same.
