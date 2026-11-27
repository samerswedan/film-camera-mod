# Film Camera Mod — Design

*Date: 2026-11-27 · Status: draft for approval · Working name: "Film Camera" (mod id `filmcamera`), easy to rename later*

## 1. Intent and why

The owner plays Minecraft on **Fabric** and likes the Exposure mod. Exposure is still maintained but only runs on Minecraft 1.21.1 and 1.20.1, while current Minecraft is 26.3. They want a film camera mod they can use **today, on current Minecraft, on a multiplayer server with friends**.

They also want it to be **less fiddly than Exposure**. Exposure's steps are fine, but gathering its chemicals (three different brewing-stand potions for color film, Nether wart included) is a chore. They want to keep every step of real film (limited shots, not seeing the photo until it's developed, developing, printing) and make each step easy to supply. They liked the idea of using the new 26.2 sulfur-cave blocks as the chemicals.

The photos must **look like film photos, not screenshots**: grain, film color, soft glow on bright light, darker corners.

What success looks like: a group of friends on a Fabric 26.3 server goes on a trip, shoots a roll, develops it at a cauldron back home, prints it, and hangs the photos on a wall or keeps them in an album, and everyone sees the same photos.

## 2. Goals, non-goals, anti-goals

**Goals (v1)**
- Camera item with a viewfinder, zoom, shutter sound, and a shot counter.
- Film rolls in two types, **black-and-white** and **color**, each with a limited number of shots.
- Developing at a **vanilla cauldron** using **sulfur** (B&W) or **sulfur + cinnabar** (color).
- Printing at a new **darkroom table** block, using paper.
- Prints that display in **item frames and glow item frames**, and can be held and viewed full-screen.
- **Albums** holding up to 16 photos with captions, readable by anyone when placed on a **lectern**.
- Full multiplayer support: photos are stored by the server and every player sees the same image.
- Two film looks baked into the photos (section 5.4).

**Non-goals (v1, possible later)**
- Flash, lens filters, interchangeable lenses, multiple camera models.
- Large multi-block photo frames.
- Projectors, slideshows, Create/automation integration, JEI/EMI integration.
- A NeoForge or Forge version. Fabric only.
- Compatibility with Exposure's items or saved photos.

**Anti-goals (would make it a failure even if it works)**
- Developing that feels like a chore: needing the Nether, potions, or several machines.
- Photos that look like plain screenshots.
- Lagging a server or filling its disk because of photos.
- Players seeing a photo before it's developed, through any normal game screen.

## 3. Constraints

- **Minecraft Java 26.3**, **Fabric Loader + Fabric API** for 26.3. 26.x is no longer obfuscated, so Fabric uses the `net.fabricmc.fabric-loom` plugin and Mojang's own names. Check fabricmc.net for the exact current Loom, Loader and API versions when scaffolding; sources found while researching disagree.
- **Java 25** is required for 26.3 builds. The owner's machine currently has Java 23, so the builder must install a JDK 25 (e.g. Temurin 25) and point Gradle at it.
- Move to 26.4 once Fabric supports it. It's in pre-release as of this date. Keep version-specific code isolated so that port stays small.
- The mod must be installed on **both the server and every client**. A client without it can't join a server with it, and that's acceptable.
- **Sulfur caves only generate in chunks created on 26.2 or later.** An older server world needs to explore new terrain to find them. Worth a line in the mod's description.
- **Exposure is MIT-licensed** (github.com/mortuusars/Exposure). Borrowing code from it is allowed with credit: keep its copyright notice on any file or section copied from it, and credit it in the README.
- Location: new standalone repo at `C:\Users\soswe\film-camera-mod` (this document lives there).

## 4. Approaches considered

1. **Build a new Fabric-only mod for 26.3 from scratch, borrowing from Exposure where useful. CHOSEN.** It contains only what was designed here, it's smaller, it reaches a playable state far sooner, and the owner can understand and change it. The downside is that Exposure's extras don't exist until we add them.
2. **Port Exposure to 26.3, then change its developing process.** It would bring every Exposure feature, but it's ~470 Java files written for 1.21.1. The rendering system changed heavily between 1.21.1 and 26.3, and a camera mod leans on rendering. The port alone is a large job before any of the requested changes, it keeps the complexity the owner wanted to escape, and it would have to keep tracking an actively maintained original. Rejected.
3. **An add-on to Exposure** (recipes or a datapack changing its developing). Rejected because it would still only run on 1.21.1.

## 5. The design

### 5.1 The player's loop

1. **Craft** a camera, film rolls, and a darkroom table from early-game materials.
2. **Load** a film roll into the camera. The camera shows how many shots are left.
3. **Shoot.** Right-click raises the camera to the eye and shows the viewfinder. Scroll zooms and left-click (or the use key again, builder's call) takes the shot. Nearby players hear the shutter. The player sees **no preview** of the photo.
4. **Unload** the roll when full (or early). It becomes an **exposed film roll** of the same type.
5. **Develop** at a water-filled cauldron:
   - Add **sulfur** to make a **B&W developer bath**, or **sulfur + cinnabar** for a **color developer bath**. The cauldron visibly changes color.
   - Use the exposed roll on the matching bath. It becomes **developed film** (a negative strip). Each development uses one water level. Using a roll on the wrong bath does nothing, and the item tooltip says which bath it needs.
6. **Print** at the **darkroom table**: insert developed film and paper, flip through the frames (shown as negatives, then as positives once selected), and print. Each print uses one paper. The same frame can be printed any number of times, so friends can each have a copy.
7. **Display**: hang prints in item frames or glow item frames, or collect them in an album.

### 5.2 Items and blocks

| Thing | What it is | Notes |
|---|---|---|
| Camera | Item | Holds one film roll. Shows shots left in its tooltip and the viewfinder. Ships with a **placeholder 3D model** that the owner will replace with their own (5.7). |
| B&W film roll | Item | **16 shots.** Cheap. |
| Color film roll | Item | **16 shots.** Costs more to craft than B&W, e.g. it adds dyes. |
| Exposed film roll (B&W / color) | Item | The roll after shooting. Can't be viewed. |
| Developed film (B&W / color) | Item | Negative strip. Its tooltip lists frame count. |
| Photo (print) | Item | One frame. Can be named in an anvil. Right-click to view full-screen. |
| Album | Item | Holds up to 16 photos, two per page, each with an optional short caption. |
| Darkroom table | Block | Printing station with its own screen. |
| Developer bath (B&W / color) | Cauldron state | A water cauldron that's had sulfur (and cinnabar) added. Has three levels like water. |

**Recipes** (my calls, adjust in balancing): all from early-game Overworld materials.
- Camera: iron ingots, a glass pane, a stone button (or similar), and a piece of leather or string for the strap.
- B&W film roll: paper, dried kelp, and an iron nugget.
- Color film roll: the B&W recipe plus red, green and blue dye.
- Darkroom table: planks, a redstone lamp or lantern (the red safelight), and paper.
- Album: book plus leather or paper.

**Chemicals:** use the basic item a player gets from the sulfur caves. Research found that cinnabar mined with a pickaxe drops the cinnabar block itself, and that sulfur comes from the cave walls and from sulfur cubes. The builder should check 26.3's actual items and use the plainest sulfur item and the plainest cinnabar item available. One of each per bath is enough.

### 5.3 Capturing the photo

- At the moment of the shot, the **client** renders the current view **without the HUD, hand, or viewfinder overlay**, crops to a centered square, and scales it to **256×256**.
- The client sends this raw image to the server. The server assigns it an ID and records it as the next frame on the roll inside the camera. A server-bound custom payload is limited in size, so the image is sent in chunks (also see 5.6).
- The film look (5.4) is **applied by the server when the roll is developed**, not at capture. This keeps the look consistent for everyone, makes "nobody sees the photo before developing" true by construction, and means the stored, shared photo is the final one.
- Camera zoom changes the field of view. Shots are limited by the roll, and there's a short cooldown between shots.

### 5.4 The film looks

Both looks were picked by the owner from a side-by-side comparison. A reference implementation exists as JavaScript in the brainstorming mockup, [`2026-11-27-film-looks-mockup.html`](2026-11-27-film-looks-mockup.html) (looks `warm` and `bw` in the `looks` table). Its parameter values are the starting point.

**Color film: "warm color film"**
- Light softening (a small blur mixed in at ~35%).
- **Halation:** a reddish glow spreading around very bright areas such as the sun.
- Slightly reduced saturation (~0.92).
- Gentle S-curve contrast.
- Warm highlights (red up, blue down), slightly warm shadows.
- Lifted blacks (black ≈ 6%) and slightly soft whites.
- Mild vignette.
- Fine grain, strongest in midtones, mostly luminance with a little color noise.

**Black-and-white film**
- Convert to gray with weights favoring red and green (roughly 0.50 R, 0.44 G, 0.06 B), which darkens blue sky like a red filter.
- Stretch levels (roughly 0.30 → black, 0.80 → white), then a medium S-curve.
- Light softening, stronger vignette than color, and **coarser grain** than color, luminance only.

Each photo's grain uses its own random seed, so no two photos share a grain pattern. All processing is plain Java on the server with no GPU. The look must be **unit-testable**: the same input and seed give the same output.

### 5.5 Showing photos

- **Item frames / glow item frames:** a photo in a frame renders **filling the frame face**, like a map does, rather than as a small item. A glow item frame shows it at full brightness.
- **Held photo:** right-click opens a full-screen view of the photo.
- **Album:** an item with its own screen showing two photos per page, captions under each, and page arrows. The owner adds photos, removes them, and edits captions. Placed on a **lectern**, anyone can open it read-only and turn pages, like a book on a lectern. Vanilla lecterns only accept books, so this needs extending.
- **Darkroom table:** shows frames from the inserted developed film so the player can pick which ones to print.

### 5.6 Multiplayer and storage

- The **server is the source of truth.** Photos are stored as PNG files in the world folder (e.g. `<world>/data/filmcamera/photos/<id>.png`), with each film item recording its frames' IDs.
- **Clients fetch photos on demand.** When a client needs to draw a photo (in a frame, album, darkroom table or full-screen view) it asks the server for that ID, then caches it in memory for the session. It shows a blank paper placeholder until the image arrives.
- Uploads and downloads are **chunked** to stay within packet size limits, and rate-limited so a burst of shots or a wall of frames doesn't stall the connection.
- **Abuse limits:** the server only accepts an upload from a player who is holding a loaded camera with shots left and isn't in the shot cooldown. It rejects images that aren't exactly 256×256.
- **Disk:** a 256×256 PNG is roughly 50–150 KB, so 1,000 photos take under ~150 MB. v1 doesn't delete orphaned photos. A cleanup command is a later addition.
- Works the same in **single-player** (the integrated server stores the photos).

### 5.7 Camera model: placeholder, owner designs the real one

The owner will design the camera's look themselves. The mod ships a **placeholder** that is easy to swap out without touching code.

- **Format:** a standard vanilla Java item model, meaning a JSON model made of boxes, plus a PNG texture. This is the "Java Block/Item" format that **Blockbench** opens and exports directly, so the owner can open the placeholder, reshape or repaint it, and export over the same files.
- **Placeholder shape:** a simple, recognizable 3D camera: a body box, a round-ish lens barrel on the front, a viewfinder bump and a shutter button on top. It uses a plain texture (dark body, silver trim, black lens) on a small texture sheet. It should look fine held in first and third person, on the ground, in an item frame and in the inventory, so the display transforms are set up.
- **Fixed file locations**, documented in the README under "Replacing the camera model":
  - `assets/filmcamera/models/item/camera.json` (the model)
  - `assets/filmcamera/textures/item/camera.png` (the texture)
  - plus the 26.x item-definition file that points at the model (`assets/filmcamera/items/camera.json`). The owner normally doesn't need to touch it.
- **One model for every state.** Loaded, empty and raised-to-eye all use the same model. The game shows shots left in the tooltip and viewfinder, not on the model.
- **Limits the owner should know when designing:** vanilla models are boxes only. Boxes can be rotated in 22.5° steps on one axis each, and there's no animation and no curved surfaces. Moving parts or freer shapes would need an animation library such as GeckoLib, which is out of scope for v1. Texture size is free, but 16×16 or 32×32 matches Minecraft's look.
- Film rolls, photos, album and darkroom table get **simple placeholder textures** too. The owner can redo any of them the same way, and each one's file path is listed in the same README section.

### 5.8 Configuration (my call, small)

A server config file with shots per roll, shot cooldown, and a per-player upload rate limit. Nothing more in v1.

## 6. Decisions made by the owner

- Fabric loader, current Minecraft (26.3, moving to 26.4 when it lands).
- Keep all film steps; make developing easy to supply.
- Use the new sulfur-cave materials: sulfur for B&W, **sulfur + cinnabar** for color.
- Prints go in frames and in albums.
- Must work on a server with friends.
- Photos must look like film: **"warm color film" look** for color, and the **black-and-white look** as shown.
- Build fresh rather than port Exposure.
- **The owner designs the camera model.** The build ships a simple placeholder in a Blockbench-friendly format with documented file paths (5.7).

## 7. Calls I made (owner can overrule)

- Working name "Film Camera" / mod id `filmcamera`.
- 16 shots per roll for both film types. Color is distinguished by recipe cost.
- Developing in a vanilla cauldron, one water level per roll. Printing at a darkroom table, one paper per print, paper only (no dyes).
- Photos are square, 256×256.
- Film look applied at developing time, on the server.
- Album: 16 photos, two per page, captions, lectern support.
- Vanilla item frames rather than custom frames in v1.
- Recipe ingredients listed in 5.2.
- **Audience:** built for the owner's friend group first, not a public release. Still MIT-licensed with Exposure credited in the README, and all player-facing text goes through an `en_us` language file, so publishing on Modrinth later is cheap. A store listing, screenshots and translations are out of scope for v1.
- **26.4:** moving to 26.4 is follow-up work after v1, not part of this build. This build only keeps version-specific code in a few clearly separated places.

## 8. Left to the builder

- Exact Fabric/Loom/API versions and project scaffolding. Mixins vs Fabric API events for each hook (item-frame rendering, lectern, cauldron interaction).
- How to render the capture without HUD/hand on 26.3's renderer, and how to read pixels back.
- Packet design, chunk size and caching details.
- Placeholder textures and sounds. Keep them simple. The camera model follows 5.7, and the owner replaces it.
- Test strategy: unit tests for the film-look processing and storage, and Fabric game tests for crafting, developing and printing where practical. A manual multiplayer check with two clients against a dedicated server is the final check.
- Order of work. Suggested: capture → storage/sync → developing → printing → frames → album.
