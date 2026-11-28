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

*(Filled in once the placeholder model exists.)*

## Credits

Inspired by [Exposure](https://github.com/mortuusars/Exposure) by mortuusars (MIT). If any code is borrowed from Exposure, the borrowed file or section keeps its original copyright notice.

## License

MIT, see `LICENSE`.
