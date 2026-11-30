# Film Camera

A film camera mod for Minecraft **26.3** on **Fabric**. Load a roll of film, shoot, develop it in a cauldron using sulfur from the sulfur caves (add cinnabar for color film), print in a darkroom, and hang your photos in item frames or keep them in albums. It works on multiplayer servers, and everyone sees the same photos.

The mod is needed on both the server and every player's game.

## How to play

### 1. Make a camera and film

| Item | Recipe |
|---|---|
| Film Camera | String, iron ingot, stone button on top; iron ingot, glass pane, iron ingot below |
| Black & White Film (×2) | Paper + dried kelp + iron nugget (shapeless) |
| Color Film (×2) | Paper + dried kelp + iron nugget + red, green and blue dye (shapeless) |
| Darkroom Table | Paper, redstone lamp, paper on top; three planks in the middle row; one plank in each bottom corner |
| Photo Album | Book + leather (shapeless) |

Load film by picking up a roll and clicking it onto the camera in your inventory. Right-click the camera in your inventory with an empty cursor to take the roll out.

### 2. Shoot

- **Hold right-click** with the camera to raise it to your eye. Let go to lower it.
- **Scroll** to zoom (1× to 4×).
- **Left-click** to take a photo. The counter at the top right shows how many shots are left (16 per roll).

There is no preview. You find out what you got when you develop the roll.

Hold a print in your hand to look at it like a map: with both hands if your other hand is empty. The first time you look at a new print, it develops in from blank paper.

### 3. Develop

You need sulfur, and cinnabar for color film. Both come from the **sulfur caves added in 26.2**. Those caves only generate in chunks created in 26.2 or later, so on an older world you have to travel to new terrain to find them.

1. Fill a cauldron with water.
2. Right-click it with **sulfur**. It becomes a black & white developer bath.
3. For color film, also right-click the bath with **cinnabar**. It becomes a color developer bath.
4. Right-click the bath with the exposed roll. The roll comes out developed and the bath loses one level.

Black & white film needs the black & white bath, and color film needs the color bath. Breaking a bath gives back the cauldron.

### 4. Print

Right-click a **Darkroom Table**. Put the developed film in the bottom-left slot and paper in the bottom-right slot. The print comes out in the top-right slot. Use the arrows to choose a frame, then press **Print**. Each print uses one paper. Every frame can be printed as many times as you like.

### 5. Show them off

- **Right-click a photo** to look at it full-screen.
- Put a photo in an **item frame** or **glow item frame**. It fills the frame like a map, and you can turn it by clicking the frame.
- **Right-click a Photo Album** to open it. *Add photo* moves the first photo in your inventory into the album (16 photos at most). Each photo gets a caption, and *Remove* gives the photo back. A photo's custom name (from an anvil) becomes its caption when it is added.
- Put the album on a **lectern**. Anyone who right-clicks the lectern can page through it, but nobody can change it there. **Sneak + right-click** with an empty hand takes the album back. Albums also go in a **chiseled bookshelf** like any book.

### On a server

The mod has to be installed on the server and on every player's game. Photos are stored on the server in `<world>/data/filmcamera/photos/`. Players download each developed photo the first time they see it, so a wall of photos fills in over a few seconds. Undeveloped shots never leave the server. If a photo file is deleted, its prints show a blank card.

## Configuration

`config/filmcamera.json` on the server is created with defaults on first start:

| Key | Default | Meaning |
|---|---|---|
| `shotsPerRoll` | `16` | Shots on a newly loaded roll |
| `shotCooldownMillis` | `1000` | Minimum time between two shots from one player |
| `maxUploadsPerMinute` | `20` | Most shots one player can upload per minute |

The sulfur and cinnabar items are taken from the item tags `filmcamera:developer_sulfur` and `filmcamera:developer_cinnabar`, so a data pack can swap them.

## Building

Needs JDK 25 (set in `gradle.properties` as `org.gradle.java.home`).

```
./gradlew build          # compile, unit tests and game tests
./gradlew test           # unit tests only
./gradlew runGameTest    # in-game (server) tests
./gradlew runClient      # start the game with the mod
```

The built mod is in `build/libs/`.

## Replacing the camera model

The camera ships with a simple placeholder model. You can replace it without touching any code:

1. Open `src/main/resources/assets/filmcamera/models/item/camera.json` in [Blockbench](https://www.blockbench.net/) (File → Open Model; it's a **Java Block/Item** model).
2. Reshape and repaint it.
3. Export over the same two files:
   - `assets/filmcamera/models/item/camera.json`: the shape, including how it's held (Blockbench's Display tab)
   - `assets/filmcamera/textures/item/camera.png`: the texture
4. Rebuild with `./gradlew build`.

`assets/filmcamera/items/camera.json` points the item at the model. You normally don't need to change it.

Things to know when designing:
- Vanilla models are made of **boxes only**. Each box can be rotated in 22.5° steps around one axis. There are no curves and no animation (moving parts would need a library like GeckoLib).
- Textures at 16×16 or 32×32 match Minecraft's look. The placeholder uses 32×32.
- Point the **lens toward the model's north side** (−Z in Blockbench). The current display settings assume that, so the lens faces forward when held and outward in an item frame.

The other items use flat 16×16 textures in `assets/filmcamera/textures/item/` (`bw_film_roll.png`, `color_film_roll.png`, `exposed_*`, `developed_*`, `photo.png`, `album.png`). The darkroom table's textures are in `assets/filmcamera/textures/block/`. Paint over any of them the same way.

## Camera sounds

The shutter and the film advance are recordings of a real camera, three takes of each in `src/main/resources/assets/filmcamera/sounds/camera/` (`shutter1-3.ogg`, `advance1-3.ogg`). The game picks one at random each time. The takes were cleaned up before going in (hum below 300 Hz filtered out, noise reduced, trimmed tight), then given a vanilla-style tone: everything above 6.5 kHz rolled off, +5 dB of body around 700 Hz, and light saturation. The shutters are levelled to about -18 dB and the advances to about -22 dB. `sounds.json` plays them at volume 0.6, which puts the shutter about level with vanilla's click.

To replace them:

1. Record the shutter and the advance (the lever or wheel winding on) separately, as close to the microphone as you can in a quiet room. Trim each to just the sound, with a few milliseconds of silence at the start.
2. Export each as **mono OGG Vorbis**, for example from [Audacity](https://www.audacityteam.org/) (Tracks → Mix → Mix Stereo Down to Mono, then File → Export Audio → Ogg Vorbis). Stereo files play at the same volume at any distance, so other players would hear your shutter across the map.
3. Overwrite the files above, or add more and list them in `src/main/resources/assets/filmcamera/sounds.json`.
4. Rebuild with `./gradlew build`.

You hear your own shutter as you click and the advance about a third of a second later. Players near you hear both too.

## Credits

Inspired by [Exposure](https://github.com/mortuusars/Exposure) by mortuusars (MIT). If any code is borrowed from Exposure, the borrowed file or section keeps its original copyright notice.

## License

MIT, see `LICENSE`.
