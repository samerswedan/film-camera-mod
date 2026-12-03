# Photo icon on vanilla paper, and focal length instead of zoom

Short design, 2026-12-02. Two small changes the user asked for after comparing the mod with Exposure.

## Why

- **Icon:** the print icon should look like Minecraft paper with a photo on it, so it sits naturally next to vanilla items.
- **Focal length:** a camera's zoom is a lens's focal length, not "2×". Showing millimetres makes the camera feel like a camera, the way Exposure does.

Non-goals: interchangeable lenses, shutter speed, flash, tripod and timer. Those are later projects. A telephoto lens may come later as an attachment, designed together with the flash.

## 1. Photo icon

**Approaches**

| | What | Verdict |
|---|---|---|
| A | The item model uses the game's own paper texture as its bottom layer, with our see-through photo layer on top | **Chosen** |
| B | Copy vanilla's paper pixels into our texture and paint the photo on | Ruled out: the jar would ship Mojang's pixels |
| C | Our own hand-drawn tilted sheet | Tried; the user preferred real vanilla paper |

**Design**

- `models/item/photo.json`: `layer0` is `minecraft:item/paper` and `layer1` is `filmcamera:item/photo`.
- `models/item/photo_bw.json`: the same, with `layer1` set to `filmcamera:item/photo_bw`.
- The `items/photo.json` condition on `filmcamera:black_and_white_photo` stays as it is.
- `textures/item/photo.png` becomes the photo layer only, with transparent pixels everywhere else:
  - it covers the flat middle of the paper sheet, leaving the paper's edge and rim showing as a border;
  - it shows sky with a small sun in the top-right corner, a line of dark hills, then grass;
  - the horizon runs parallel to the sheet's long upper-left edge.
- `textures/item/photo_bw.png` is made from `photo.png` by the existing `tools/textures/photo_bw.py`.
- A new script, `tools/textures/photo_icon.py`, draws `photo.png` from a table of the pixels the picture covers. These pixels are our own, placed to fit vanilla's sheet. This is the mock-up the user approved on 2026-12-02.
- Consequence: a resource pack that changes the paper item changes prints too. If the pack changes the paper's shape a lot, the photo may sit slightly off the sheet. That is accepted.
- `PhotoIconsClientGameTest` checks the photo layer, since layer 0 is now the paper for both prints.
- The README's texture notes are updated: the print icon is the game's paper plus `photo.png`, and the jar still ships none of Mojang's pixels.

## 2. Focal length 18–55 mm

**Approaches**

| | What | Verdict |
|---|---|---|
| A | One built-in 18–55 mm zoom lens, like a kit lens | **Chosen** by the user |
| B | Lens items you swap on the camera | Later, as part of the attachment system with the flash |
| C | Keep 1×–4× magnification and only relabel it | Ruled out: the angle would still depend on the player's FOV setting, so "35 mm" would mean different things to different players |

**Design**

- The camera has a focal length from **18 mm to 55 mm**. Nothing changes for the item or the server; this is client view only.
- **Angle of view:**
  - The viewfinder square covers the angle a 35 mm-film lens covers across the short side of its frame: `2·atan(12 / f)`.
  - That is about 67° at 18 mm, close to the game's default FOV of 70, and about 25° at 55 mm.
  - While the camera is raised, this replaces the game's field of view outright instead of scaling it. A given focal length then looks the same for every player, whatever their FOV slider, sprinting or speed effects.
  - If the window is taller than it is wide, the square spans the width, and the vertical FOV is widened so that the square still gets that angle.
- **Scroll stops (my call):**
  - each scroll notch moves one stop: 18, 20, 22, 24, 26, 28, 31, 35, 38, 42, 46, 50, 55;
  - scrolling up lengthens the lens (zooms in), the same direction as now;
  - this gives roughly even steps in how big things look.
- **Starting point and memory (my call):**
  - the lens starts at 18 mm;
  - it keeps its setting when you lower the camera, like a real lens;
  - it goes back to 18 mm when you leave the world.
  - Today, zoom resets every time the camera is lowered.
- **Viewfinder:**
  - shows the focal length, for example `35mm`, in the top-left corner inside the frame corners, matching the shots counter in the top-right;
  - same colour, shadow and fade as the counter.
- **Code:**
  - `CameraState`'s zoom fields become a focal length: the stop list, `scroll(delta)` moving one stop, and a pure function for the angle;
  - `CameraFovMixin` returns that angle while the camera is raised;
  - `MouseScrollMixin` is unchanged apart from names.
  - Unit tests cover the stops, the clamping at both ends, the angle at 18, 35 and 55 mm, and the setting being kept when the camera is lowered.
- **Text updates:**
  - the README's "Scroll to zoom (1× to 4×)";
  - the store page's feature line, getting-started line and 1.0.0 changelog (1.0.0 isn't released yet, so it can still change);
  - the zoom step in `docs/neoforge-checklist.md`.
  - All of them now describe an 18–55 mm lens.

## Left to the builder

- The exact text position and font scale of the focal-length readout, as long as it reads like the shots counter.
- Whether the change between stops is instant or eased over a few frames. Instant is fine.
