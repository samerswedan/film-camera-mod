# Film Camera

A film camera mod for Minecraft **26.3** on **Fabric** and **NeoForge**. Load a roll of film, shoot, develop it in a cauldron using sulfur from the sulfur caves (add cinnabar for colour film), print in a darkroom, and hang your photos in item frames or keep them in albums. It works on multiplayer servers, and everyone sees the same photos.

The mod is needed on both the server and every player's game.

## Installing

- **Fabric:** install Fabric Loader 0.20.1 or newer and Fabric API 0.167.0 or newer for 26.3, then put `filmcamera-fabric-1.0.0.jar` in `mods/`.
- **NeoForge:** install NeoForge 26.3.0.118 or newer for 26.3, then put `filmcamera-neoforge-1.0.0.jar` in `mods/`. Nothing else is needed.

A server and its players all use the same loader.

## How to play

### 1. Make a camera and film

The recipe book shows the camera once you have a spyglass, the film, darkroom table, flash and tripod once you have a camera, and the album once you have a photo.

| Item | Recipe |
|---|---|
| Camera | Planks, gold ingot, planks on top; planks, spyglass, planks in the middle; three planks at the bottom (any kind of planks) |
| Black & White Film (×2) | Paper + dried kelp + iron nugget (shapeless) |
| Colour Film (×2) | Paper + dried kelp + iron nugget + cyan, magenta and yellow dye (shapeless): the colours real colour film forms when developed |
| Darkroom Table | Paper, redstone lamp, paper on top; three planks in the middle row; one plank in each bottom corner |
| Photo Album | Book + leather (shapeless) |
| Flash | Glass pane at top centre; iron ingot, redstone lamp, iron ingot in the middle; iron ingot at bottom centre |
| Tripod | Iron ingot at top centre; three sticks in the middle row; one stick in each bottom corner |

The camera loads like a bundle. Pick up a roll and click it onto the camera in your inventory, or pick up the camera and click it onto the roll. A flash goes on the same way, and it shows on the camera. Hover over the camera to see what's inside: the film slot shows the shots left, and the flash slot shows the flashes left. An empty slot shows a grey outline of what goes there.

To take something out, right-click the camera with an empty cursor. A plain right-click takes out a fresh roll or a finished one, otherwise the flash. It never takes out a roll you've started shooting, because opening the camera exposes the film: a partly shot roll comes out exposed, and its unshot frames are lost. To take one out anyway, **scroll** over the camera to highlight its film slot (as you pick an item in a bundle), then right-click. The tooltip warns you first. Scrolling also highlights the flash slot.

### 2. Shoot

- **Hold right-click** with the camera to raise it to your eye. Let go to lower it.
- **Scroll** to change the focal length (18 to 55 mm). The focal length shows on the wooden barrel set in the bottom of the brass ring, and the shots left on the counter at the top right (16 per roll). With a flash fitted, its lamp and glowstone vial sit at the top left: the lamp glows when the flash is on, stays dark when it's off, and blinks red when it's out of charges.
- **Left-click** to take a photo.

There is no preview. You find out what you got when you develop the roll.

### Flash

A flash runs on **glowstone dust**. Dust goes into a flash, or into a camera with a flash on it, the same way film goes into the camera: click it on in your inventory, or click the camera onto the dust. Each dust is 4 flashes, and a flash holds 32. A flash takes only whole dust, so it counts as full from 29 flashes. A new flash is empty. If you shoot when the flash should fire but it has no charge, the shot goes ahead without it and the screen says *Flash is out of power*.

Press **G** (*Flash Mode* in Controls) while holding the camera to switch the flash **On** or **Off**. A newly fitted flash starts on. In the viewfinder, the lamp in the top left corner glows amber while the flash is on, stays dark while it is off and blinks red when it is on but out of charge; the gauge beside it shows how much charge is left.

When the flash fires, light floods out along the lens's line of sight for a moment, up to 32 blocks, and whatever the camera points at is lit at full strength. Everyone nearby sees it. The photo is taken once the light is up, a fraction of a second after the click. The flash needs a free block (air or water) at the camera or just in front of the lens. If there isn't one, it doesn't fire and uses no glowstone.

### Tripod

Place a **Tripod** and right-click it holding a camera to set the camera on it. Sneak and right-click with an empty hand to take the camera back. Breaking the tripod drops the camera.

- **Right-click the tripod** to look through its camera. One player looks through a tripod at a time; anyone else trying is told it's in use until that player steps away. The mouse aims it, and scrolling, left-click and the flash key work as with a camera in hand. You can't walk while you look through. **Sneak** to step away; the camera stays aimed where you left it.
- **Self-timer:** while looking through, **right-click** to start the self-timer and step away. The tripod whirs like a real clockwork self-timer for about 11 seconds, and the shutter goes as the whirr runs out, so you can be in the photo. Nobody winds the film on: you do that the next time you shoot. Right-click the tripod again to stop the timer. Stay within 48 blocks: your game takes the picture from the tripod's point of view.

Hold a print in your hand to look at it like a map: with both hands if your other hand is empty. A new print from the darkroom, reprints too, is blank paper until someone holds it. The first time anyone does, it develops in over a few seconds, and anyone nearby sees the same fade. Once a print has developed it stays developed, wherever it goes. Prints still developing stack only with each other, and a print hung in an item frame before anyone has held it stays blank.

### 3. Develop

You need sulfur, and cinnabar for colour film. Both come from the **sulfur caves added in 26.2**. Those caves only generate in chunks created in 26.2 or later, so on an older world you have to travel to new terrain to find them.

1. Fill a cauldron with water.
2. Right-click it with **sulfur**. It becomes a black & white developer bath.
3. For colour film, also right-click the bath with **cinnabar**. It becomes a colour developer bath.
4. Right-click the bath with the exposed roll. The roll comes out developed and the bath loses one level.

Black & white film needs the black & white bath, and colour film needs the colour bath. A bath can't be topped up with more sulfur or cinnabar; once it runs out, start a new one. To empty a bath, right-click it with an empty bucket: the developer is poured away and the bucket stays empty. Breaking a bath gives back the cauldron.

### 4. Print

Right-click a **Darkroom Table**. It works like the cartography table. Put the developed film in the top-left slot and paper in the slot below it. The roll runs along the bottom of the screen as one strip of negative film, ten frames at a time: scroll the mouse wheel, drag the strip or use the scroll bar under it to see the rest; the end of the roll shows where the film is cut. Click a frame: it presses into the strip like the stonecutter's chosen recipe, shows large as a negative above the strip, and its print waits in the result slot. The picture itself only shows once you hold the print, as it develops in. Take the print to print it: each one uses one paper, and shift-clicking prints until the paper runs out. Every frame can be printed as many times as you like.

### 5. Show them off

- **Right-click a photo** to look at it full-screen. The button in the bottom right corner saves it to your computer, as a 1024×1024 picture in the game's `screenshots` folder, and chat links to the file.
- Put a photo in an **item frame** or **glow item frame**. It fills the frame like a map, and you can turn it by clicking the frame.
- **Right-click a Photo Album** to open it. *Add photo* moves the first photo in your inventory into the album (16 photos at most). Each photo gets a caption, and *Remove* gives the photo back. A photo's custom name (from an anvil) becomes its caption when it is added.
- Put the album on a **lectern**. Anyone who right-clicks the lectern can page through it, but nobody can change it there. **Sneak + right-click** with an empty hand takes the album back. Albums also go in a **chiseled bookshelf** like any book.

### Found in chests

Strange Photographs sometimes turn up in the chests and barrels of mineshafts, shipwrecks, ocean ruins, buried treasure, temples, igloos, pillager outposts, woodland mansions, abandoned camps, monster dungeons, strongholds, ancient cities, Nether fortresses, bastions, ruined portals and End cities. They are yellowed, each worn its own way: stained, creased, foxed, often torn at a corner or nicked at the edges. Each has a day written on the back. Look closely.

### On a server

The mod has to be installed on the server and on every player's game. Each photo says who took it: its prints show "Taken by" and the player's name when hovered. Names are written on a server or in a world open to LAN, not in single player, where every photo is your own. Photos are stored on the server in `<world>/data/filmcamera/photos/`, up to `maxPhotoStorageMb` (1 GB by default): once the world's photos reach it, no new pictures are taken, players are told so, and the server log says why. The mod never deletes photos by itself, just as the game keeps every map it has made; admins can [clean up the ones nothing uses](#cleaning-up-photos). Players download each developed photo the first time they see it, so a wall of photos fills in over a few seconds. Undeveloped shots never leave the server. If a photo file is deleted, its prints show a blank card.

### Cleaning up photos

Commands for admins (permission level 3, or a singleplayer world with cheats on):

| Command | What it does |
|---|---|
| `/filmcamera photos` | How many photos the world keeps, developed and not, and the disk they take |
| `/filmcamera photos clean` | Looks through the whole saved world for photos nothing uses any more (no print, roll, album or Strange Photograph, in any container, frame or inventory) and sets them aside |
| `/filmcamera photos delete_unused` | Deletes the photos set aside, for good |

`clean` deletes nothing. It saves the world, reads it through in the background while everyone plays on, and does so twice before it believes a photo is unused. Unused photos move to `photos/unused/` and no longer count towards `maxPhotoStorageMb`. If a print of one turns up after all, the photo is put back the moment someone looks at it, so wait a while before `delete_unused`. Photos taken in the last hour are left alone. If part of the world can't be read, it stops, says which file, and sets nothing aside. It only looks in the world folder: if another mod keeps items somewhere else (a database, say), don't use `delete_unused`.

## Configuration

`config/filmcamera.json` on the server is created with defaults on first start:

| Key | Default | Meaning |
|---|---|---|
| `shotsPerRoll` | `16` | Shots on a newly loaded roll |
| `shotCooldownMillis` | `1000` | Minimum time between two shots from one player |
| `maxUploadsPerMinute` | `20` | Most shots one player can upload per minute |
| `maxPhotoStorageMb` | `1024` | Most disk the world's photos may use, in megabytes; `0` for no limit. Past it no new pictures are taken (players are told); photos already kept are never touched. See [Cleaning up photos](#cleaning-up-photos) |

The other settings are under [Privacy (spoilers)](#privacy-spoilers).

The sulfur and cinnabar items are taken from the item tags `filmcamera:developer_sulfur` and `filmcamera:developer_cinnabar`, so a data pack can swap them.

## Privacy (spoilers)

What the mod sends from your game to the server besides the photos you take, and how to turn it off.

<details>
<summary>Show (spoils Strange Photographs)</summary>

**How Strange Photographs are made.** Every 20 to 40 minutes of play (by default), the server asks each player's game to draw one extra frame of the world, unseen, from a spot near the player and aimed at them, and send it to the server. That picture is aged and kept, and later turns up in a chest as a Strange Photograph. So the picture shows whatever your game draws at that moment, including other players nearby. Drawing it means rendering the world a second time in one frame, which can show as a brief hitch on a slower computer. With a shader pack on it takes a few extra draws, so the hitch is longer, and soft clouds can look grainy for a moment afterwards. Nothing is taken while a menu is open or the game is paused.

- **Players** can turn it off in `config/filmcamera-client.json` on their own computer: set `allowWatchedPictures` to `false`. The game then says no, and the server doesn't ask again that visit.
- **Server owners** can turn it off for everyone with `watchedPhotos` in `config/filmcamera.json` (below).

The settings in `config/filmcamera.json` on the server:

| Key | Default | Meaning |
|---|---|---|
| `watchedPhotos` | `true` | Whether Strange Photographs are made at all: whether the server asks players' games for hidden pictures of them. Off: none are asked for or found, and any already waiting are kept for when it is turned on again |
| `watchedMinMinutes` | `20` | Least time between two of them for one player, in minutes of play |
| `watchedMaxMinutes` | `40` | Most time between two of them for one player |
| `watchedChestOneIn` | `8` | About one structure chest in this many can hold one. Read when loot tables load: takes effect after `/reload` or a restart |

`config/filmcamera-client.json` on each player's computer:

| Key | Default | Meaning |
|---|---|---|
| `allowWatchedPictures` | `true` | Whether servers may ask this game for hidden pictures of you for Strange Photographs. Off: the game says no, and the server doesn't ask again that visit |

</details>

## Languages

English, Spanish, French, Portuguese (Brazil and Portugal), German, Italian, Dutch, Polish, Russian, Ukrainian, Turkish, Japanese, Korean, and Chinese (simplified and traditional). Corrections from native speakers are welcome: each language is one file in `common/src/main/resources/assets/filmcamera/lang/`. The Spanish files (`es_*`), French files (`fr_*`) and German files (`de_*`) are nearly the same text, so a fix usually belongs in all of them. The British, Canadian, Australian and New Zealand English files (`en_gb`, `en_ca`, `en_au`, `en_nz`) are the US text with "colour" for "color"; keep them the same. A new text in `en_us.json` has to be added to every file, or the unit tests fail.

## Building

Needs a JDK 25 installed. Gradle itself can run on any Java it supports: `gradle/gradle-daemon-jvm.properties` makes it find the installed JDK 25 and run the build on it.

```
./gradlew build                         # both jars, unit tests, both loaders' server gametests
./gradlew :fabric:build                 # the Fabric jar and its server gametests, quicker
./gradlew :common:test                  # unit tests only
./gradlew :fabric:runGameTest           # in-game (server) tests on Fabric
./gradlew :neoforge:runGameTestServer   # the same tests on NeoForge
./gradlew :fabric:runClientGameTest     # client tests (Fabric only)
./gradlew :neoforge:runClientAudit      # starts a NeoForge client and checks every mixin applies
./gradlew :fabric:runClient             # play with the mod on Fabric
./gradlew :neoforge:runClient           # play with the mod on NeoForge
```

The jars are in `fabric/build/libs/` and `neoforge/build/libs/`. `./gradlew build` builds and tests both loaders, so it takes longer than `:fabric:build`. The client checks (`:fabric:runClientGameTest`, `:neoforge:runClientAudit`) open a game window and run only when asked.

Shared code is in `common/`, which is compiled against plain Minecraft with no mod loader, so a loader call there doesn't compile; it reaches the loader through `filmcamera.platform`. Each loader's entry points and its side of that interface are in `fabric/` and `neoforge/`. Before releasing the NeoForge jar, play through `docs/neoforge-checklist.md`.

### Development commands

<details>
<summary>Show (spoils Strange Photographs)</summary>

In a development run (`runClient`, the test runs; never in a released jar), game masters get commands for playing through the photographs found in chests without waiting:

```
/filmcamera watched take [player]    take a picture of the player now (needs a lit spot with a hidden view of them)
/filmcamera watched list [player]    their waiting pictures, per dimension, with day and age
/filmcamera watched ripen [player]   make their waiting pictures a day older, so chests can give them
/filmcamera watched give [player]    their oldest picture from this dimension as a print, whatever its age
```

With `watchedChestOneIn` set to `1` in the config, every listed structure chest tries for one (`/place structure` makes fresh ones).

</details>

## Replacing the camera model

The camera works like vanilla's spyglass: a **flat 2D icon** in the inventory, on the ground, in item frames and on shelves, and a **3D model** in your hand and at your eye. The shipped ones, an old wooden box camera, are drawn by `tools/textures/camera_icon.py` and `tools/models/camera_model.py`. You can replace them without touching any code:

| What | File | Like vanilla's |
|---|---|---|
| 2D icon, 16×16 | `assets/filmcamera/textures/item/camera.png` | `item/spyglass.png` |
| 3D model's shape (your Blockbench export) | `assets/filmcamera/models/item/camera_shape.json` | `item/spyglass_in_hand.json` |
| 3D model's placement in hand and at the eye | `assets/filmcamera/models/item/camera_in_hand.json` | the `display` part of `item/spyglass_in_hand.json` |
| 3D model's texture, 16×16 | `assets/filmcamera/textures/item/camera_model.png` | `item/spyglass_model.png` |

(All under `common/src/main/resources/`.) `assets/filmcamera/items/camera.json` picks the icon or the model depending on where the camera is shown. You don't need to change it, or `models/item/camera.json`, which just turns the icon into a flat item.

**In Blockbench:**
1. File → New → **Java Block/Item**. In the project settings, set the texture size to **16 × 16**.
2. Build from boxes with grid snapping on, so every size and position is a whole pixel. One unit = one pixel of the 16×16 texture, the same as vanilla items.
3. Point the **lens toward north** (−Z, the side Blockbench labels North). The mod's raise animation and third-person pose assume that.
4. Paint the texture. Give each face its own pixels with no stretching (Blockbench's auto UV does this). Light comes from the top left, with 3–4 shades per material and no smoothing.
5. Leave the **Display** tab alone. The placement lives in `camera_in_hand.json`, which takes the shape from `camera_shape.json` and adds the first-person, third-person and head positions on top, so re-exporting never resets them. "Head" is where the camera sits at the eye when someone raises it in third person. If you change the model's size or move it within its 16×16×16 space, those numbers need re-tuning.
6. File → Export → **Export Block/Item Model** over `models/item/camera_shape.json` (not `camera_in_hand.json`). Save the texture over `textures/item/camera_model.png`. Check that the model's texture reads `filmcamera:item/camera_model`.
7. Draw the 2D icon as a 16×16 PNG with a transparent background, in any pixel editor (Blockbench can paint plain images too). Save it over `textures/item/camera.png`.
8. Rebuild with `./gradlew build`.

Limits: vanilla models are **boxes only**, each rotated at most around one axis in 22.5° steps. There are no curves and no animated parts.

The other items use flat 16×16 textures in `assets/filmcamera/textures/item/` (`bw_film_roll.png`, `color_film_roll.png`, `exposed_*`, `developed_*`, `album.png`). A print's icon is the game's own paper item with a see-through picture on top (`photo.png`, or `photo_bw.png` for black and white film): its model names `minecraft:item/paper` as the bottom layer instead of copying it, so prints follow a resource pack's paper. The darkroom table is vanilla's dark oak planks with the mod's see-through overlays on top (`assets/filmcamera/textures/block/darkroom_table_*.png`). The darkroom screen is drawn at run time from pieces of vanilla's stonecutter and cartography table screens with the mod's own film on top (`textures/gui/darkroom_film.png`), and the developer baths are vanilla's water tinted yellow or orange, so the mod ships none of Mojang's pixels. Paint over any of the mod's textures the same way. The film items, the table overlays and the darkroom's film slot hint are drawn by `tools/textures/film_items.py`, `tools/textures/darkroom_table.py` and `tools/textures/darkroom_hints.py`, the darkroom's film by `tools/textures/darkroom_film.py`, and `tools/textures/photo_icon.py` draws the print picture `photo.png` and makes `photo_bw.png` from it (with `tools/textures/photo_bw.py`); rerunning a script overwrites hand edits to its files. The paper slot hint ships no texture: it is traced from the game's own paper when the darkroom screen opens.

## Camera sounds

The shutter and the film advance are recordings of a real Kodak Brownie: its shutter and its winding knob, five takes of each in `common/src/main/resources/assets/filmcamera/sounds/camera/` (`shutter1-5.ogg`, `advance1-5.ogg`). The game picks one at random each time. The takes were cleaned up before going in (hum below 300 Hz filtered out, noise reduced, trimmed tight), then given a vanilla-style tone: everything above 6.5 kHz rolled off, +5 dB of body around 700 Hz, and light saturation. `sounds.json` plays them at volume 0.6, which puts the shutter about level with vanilla's click.

To replace them:

1. Record the shutter and the advance (the lever or wheel winding on) separately, as close to the microphone as you can in a quiet room. Trim each to just the sound, with a few milliseconds of silence at the start.
2. Export each as **mono OGG Vorbis**, for example from [Audacity](https://www.audacityteam.org/) (Tracks → Mix → Mix Stereo Down to Mono, then File → Export Audio → Ogg Vorbis). Stereo files play at the same volume at any distance, so other players would hear your shutter across the map.
3. Overwrite the files above, or add more and list them in `common/src/main/resources/assets/filmcamera/sounds.json`.
4. Rebuild with `./gradlew build`.

You hear your own shutter as you click and the advance about a third of a second later. Players near you hear both too.

`tools/sounds/minecraftify.py` does that processing for a new recording (it needs Python with NumPy, and ffmpeg):

```
python tools/sounds/minecraftify.py raw_take.wav common/src/main/resources/assets/filmcamera/sounds/camera/shutter1.ogg
```

Then `tools/sounds/bitcrush.py` rounds each sample to 8 bits (10 for quiet sounds such as the flash and the winding knob, which 8 bits would chop into silence), for vanilla's lo-fi grain. The uncrushed takes are kept in `tools/sounds/clean/`; crush from those, never from a file already crushed:

```
python tools/sounds/bitcrush.py tools/sounds/clean/flash1.ogg common/src/main/resources/assets/filmcamera/sounds/camera/flash1.ogg
```

The flash (an old flashbulb's pop and fizz) couldn't be recorded, so `tools/sounds/build_sounds.py` builds it from a piece of a recording: the trigger click of an electronic flash.

`tools/sounds/timer_and_no_film.py` makes two more, from the clean takes, already crushed:

- **The self-timer** (`timer1-3.ogg`) is a recording of a real camera's mechanical self-timer, made to sit with vanilla's sounds: pitched down a fourth (still exactly 10.7 s long, because the shot comes as the whirr ends), its hiss rolled off above 5 kHz, its ratchet made punchier, and crushed to 7 bits at 22 kHz.
- **No film** (`no_film1-3.ogg`), heard when you shoot with no film in or a full roll: a dry fire, made only from the Brownie's shutter takes. It is the click of the shutter lever's catch, then a softer click as the lever springs back, with no shutter snap.

```
python tools/sounds/timer_and_no_film.py tools/sounds/clean common/src/main/resources/assets/filmcamera/sounds/camera
```

### Loading sounds

Loading and unloading the camera are recordings of the Brownie's back door: it clacks shut as a roll goes in (`load_film1-4.ogg`) and snaps open as a roll comes out (`unload_film1-4.ogg`). Each close take is trimmed to start at the clack, without the fumbling before it, so the sound lands on the click. Both were processed like the shutter, levelled to the shutter's peak, and crushed to 8 bits. The flash sounds aren't recorded yet; each plays a vanilla bundle sound as a stand-in:

| Sound event | Plays when | Sound |
|-------------|------------|----------|
| `camera.load_film` | a roll goes in | Brownie back door closing |
| `camera.unload_film` | a roll comes out | Brownie back door opening |
| `camera.attach_flash` | a flash goes on | bundle insert |
| `camera.remove_flash` | a flash comes off | bundle remove |
| `camera.charge_flash` | glowstone dust goes into a flash | bundle insert |
| `camera.refuse` | the camera won't take what was clicked onto it | bundle insert fail |

To use your own recordings, no code changes are needed:

1. Record and export them as above (mono OGG Vorbis), and put them in `common/src/main/resources/assets/filmcamera/sounds/camera/`, for example `load_film1.ogg`.
2. In `common/src/main/resources/assets/filmcamera/sounds.json`, replace the event's sounds, such as the stand-in `{"name": "minecraft:item.bundle.insert", "type": "event"}`, with your files, for example `{"name": "filmcamera:camera/load_film1", "volume": 0.6}`. List several takes to have the game pick one at random.
3. Rebuild with `./gradlew build`.

## Credits

Inspired by [Exposure](https://github.com/mortuusars/Exposure) by mortuusars (MIT). If any code is borrowed from Exposure, the borrowed file or section keeps its original copyright notice.

## License

MIT, see `LICENSE`.
