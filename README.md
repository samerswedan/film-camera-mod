# Film Camera

A film camera mod for Minecraft **26.3** on **Fabric**. Load a roll of film, shoot, develop it in a cauldron using sulfur from the sulfur caves (add cinnabar for color film), print in a darkroom, and hang your photos in item frames or keep them in albums. It works on multiplayer servers, and everyone sees the same photos.

The mod is needed on both the server and every player's game.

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

## Credits

Inspired by [Exposure](https://github.com/mortuusars/Exposure) by mortuusars (MIT). If any code is borrowed from Exposure, the borrowed file or section keeps its original copyright notice.

## License

MIT, see `LICENSE`.
