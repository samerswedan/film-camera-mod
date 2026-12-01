# Film Camera on NeoForge: design

## Why

The mod is about to be published. NeoForge is the second-biggest loader on Minecraft 26.x and runs most of the big
modpacks, so a NeoForge build reaches a lot more players. The owner picked a native NeoForge build over waiting for
Sinytra Connector, which doesn't support 26.3 and would ask NeoForge players to install three extra beta mods.

## Goals

- One project builds two jars from one source tree: `filmcamera-fabric-<version>.jar` and
  `filmcamera-neoforge-<version>.jar`, for Minecraft 26.3.
- The NeoForge jar is the whole mod: everything the Fabric jar does, with the same items, blocks, recipes, sounds,
  textures, config file and network behaviour. A player shouldn't be able to tell which loader they're on.
- The NeoForge jar needs nothing but NeoForge. Nobody installs Architectury, Connector or any other library.
- The Fabric jar behaves exactly as 1.0.0 does today.
- As much code as possible is shared. Only the code that talks to a loader exists twice.

## Non-goals

- A Fabric client joining a NeoForge server, or the reverse. Each server runs one loader; players match it.
- Old Forge, Quilt-specific features, or any Minecraft version other than 26.3.
- New features. This is a port.
- Contact links (the owner chose to leave them out).

## Anti-goals

- Fabric getting worse to make room for NeoForge: a behaviour change, a lost test, or a slower Fabric build.
  (Design call: "slower" means the Fabric path, `./gradlew :fabric:build` and the Fabric jar. The root `./gradlew build`
  builds and tests both loaders, so it takes longer by NeoForge's share, and the README says so.)
- A NeoForge jar that loads but quietly lacks something: a missing creative-tab entry, the viewfinder HUD, the bath
  tints, a mixin that didn't apply.
- Shipping anything from Mojang in either jar (the 1.0.0 rule stays).

## Approach (chosen by the owner)

Considered:

- **A. Multiloader project, no extra library (chosen).** Shared `common` code plus thin `fabric` and `neoforge`
  projects, each built with its loader's own Gradle plugin. Most work, but players install only the mod.
- **B. Architectury API.** Less duplicated code, but every player on both loaders must install Architectury API too.
  Rejected: an extra required download hurts a published mod.
- **C. Wait for Sinytra Connector.** No work, but no 26.3 support yet, and NeoForge players would need Connector,
  Forgified Fabric API and Launchpad, all beta. Rejected: most players wouldn't bother.

## What exists today

- A single Fabric Loom project with split `main` and `client` source sets, plus `gametest` (Fabric's server and client
  gametest APIs) and `test` (JUnit, pure Java).
- 105 Java files. 16 of them touch Fabric APIs: networking (payload registration, sending, receiving, connection and
  entity-tracking events), server and client tick events, block-use and item-use callbacks, the pre-attack callback,
  the creative-tab event, the HUD element registry, `BlockColorRegistry`, and `FabricLoader` for the config directory.
  The two entrypoints are `FilmCamera` and `FilmCameraClient`.
- Registration is static: each `Mod*` registry class calls `Registry.register` on vanilla's built-in registries from
  static initialisers, triggered by `init()` calls in `FilmCamera.onInitialize`.
- 15 mixins (1 common, 14 client), all `defaultRequire: 1`, so a mixin that fails to apply crashes the game.
- Tests: JUnit unit tests; the server gametests in 6 classes; 8 client gametest classes (screenshots, multiplayer on a
  dedicated server, save and reload).

## Design

### Layout

A Gradle multi-project build, following the widely used "MultiLoader" layout:

- `common/`: everything that is plain Minecraft or pure Java: items, blocks, menus, codecs, film processing,
  rendering, screens, mixins, assets and data (textures, models, recipes, tags, lang, sounds). It compiles against
  vanilla Minecraft only, with no Fabric or NeoForge classes.
- `fabric/`: Fabric Loom. The Fabric entrypoints, the Fabric implementation of the loader interface below,
  `fabric.mod.json`, and the Fabric-only client gametests.
- `neoforge/`: NeoForge ModDevGradle. The `@Mod` entrypoint, event subscribers, the NeoForge implementation of the
  loader interface, `META-INF/neoforge.mods.toml`.

Each loader project packages `common`'s classes and resources into its own jar. The version lives in one place.

### The loader boundary

Common code reaches the loader only through a small interface (a "platform" service), one implementation per loader,
found at startup with Java's `ServiceLoader`. It covers what the 16 files use today:

- **Network:** register each payload type with its stream codec and direction; send to one player, to everyone
  tracking an entity, and to the server; run a handler on the right thread when a payload arrives.
- **Server events:** server tick end, player joined and left, server stopping, a player starting to track an entity,
  a player using a block (with the result able to cancel vanilla's handling).
- **Client events:** client tick end, joined and left a server, using an item, the attack key about to fire (able to
  cancel it), a HUD layer drawn above the hotbar, block colour handlers for the two baths.
- **Misc:** the config directory; adding the mod's items to the Tools & Utilities creative tab.

Where a Fabric callback and a NeoForge event differ in meaning (return values, cancellation, which side fires, the
order with vanilla), the common code states the meaning it needs and each implementation provides exactly that. The
builder maps each one; the Fabric behaviour today is the reference.

### Registration

NeoForge does not allow writing to the built-in registries whenever a class happens to load; registration has to
happen inside its register event. The shared registry classes therefore stop registering in static initialisers and
instead describe their entries; each loader registers them at its proper time (Fabric during `onInitialize`, NeoForge
in its register event, registry by registry). The public constants other code reads (`ModItems.CAMERA` and so on)
keep their names and types, so the rest of the code doesn't change.

### Mixins

All 15 mixins move to `common` and are listed for both loaders. NeoForge patches some of the same vanilla methods
(rendering, FOV, input), so every mixin must be checked to apply on NeoForge. Where NeoForge's patch breaks an
injection point, the fix is either a target that works on both, or that one behaviour moves behind the loader
interface and uses a NeoForge event. `defaultRequire: 1` stays, so a broken mixin fails loudly at startup.

### Config and saved data

Same file names, same format, in each loader's config directory (`config/filmcamera.json`,
`config/filmcamera-seen-photos.txt`). Photos are stored the same way, so a world's photos behave the same on both.

### Testing

- **Unit tests** move to `common` and run once.
- **Server gametests** run on both loaders. The test bodies move to shared code and stop depending on Fabric's
  `@GameTest` annotation; each loader registers the same test functions its own way. A NeoForge gametest run must pass
  every one of them, the same set Fabric runs.
- **Client gametests** stay Fabric-only: NeoForge has no equivalent. They must still all pass.
- **NeoForge client check:** a written checklist run by hand in the NeoForge dev client before release (shoot a roll
  through the viewfinder, develop both film types, print, frame, album on a lectern, third-person camera, the darkroom
  screen, the bath tints, creative tab), with screenshots kept under `docs/previews/neoforge/`. The owner plays it;
  the builder writes the checklist and sets up the dev client. It gates the release, not the merge: the branch can merge
  once every automated check passes.
- **Startup check:** a NeoForge dev client and a NeoForge dedicated server each start with the mod and log no mixin
  or registration errors.

### Release

- Both jars carry the same version number. Version stays 1.0.0 if 1.0.0 hasn't been published by the time this lands;
  otherwise 1.1.0.
- `neoforge.mods.toml` mirrors `fabric.mod.json`: name, description, authors, MIT licence, icon, and dependencies on
  NeoForge for 26.3 and Minecraft 26.3.
- The README gains a NeoForge section (install, build, run) and its build commands are updated for the new layout.

## Constraints

- Minecraft 26.3, Java 25. Minecraft 26.x is unobfuscated, so no remapping or mappings are needed on either side.
- Fabric: loader 0.20.1, Fabric API 0.167.0+26.3, Loom 1.19. NeoForge: a current 26.3 build (26.3.0.1xx) with
  ModDevGradle.
- Gradle finds JDK 25 itself through `gradle/gradle-daemon-jvm.properties`; keep it that way.
- Git history stays intact: move files with `git mv` so their history follows them.
- Work happens on a new branch off `main`; merging and pushing need the owner's word.

## Left to the builder

- Exact versions of NeoForge and ModDevGradle, and whether `common` compiles through ModDevGradle's vanilla mode or
  Loom: whichever builds cleanly.
- The exact shape of the loader interface and how registration entries are described.
- How each loader registers the shared gametest functions.
- Package names for the loader-specific code.
