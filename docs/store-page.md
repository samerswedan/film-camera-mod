# Store page draft

Text to paste into Modrinth and CurseForge. Both take Markdown. Everything between the two `---` lines under
"Description" is the page body. Check in the preview that the spoiler section (`<details>`) is collapsed;
if a site shows it open, use that site's own spoiler block instead.

## Name

Film Camera

## Summary

Modrinth allows 256 characters; this is 205.

> Shoot rolls of black & white or colour film, develop them in a sulfur bath and print them in a darkroom. Hang your photos in item frames or keep them in albums, in singleplayer or with friends on a server.

## Page settings

| Setting | Value |
|---|---|
| Loaders | Fabric, NeoForge (one jar each) |
| Game version | 26.3 |
| Environment | Required on the client and the server |
| Dependencies | Fabric jar: Fabric API (required). NeoForge jar: none |
| Categories | Decoration, Utility |
| License | MIT |
| Icon | `docs/store/icon-512.png`: the mod icon enlarged 4× with no smoothing, so the pixels stay sharp |
| Links | None for now (the GitHub repo is private) |

## Description

---

A film camera for Minecraft. Load a roll, take your shots, then develop and print them yourself. There is no preview: you only see what you got once the roll is developed.

<!-- Gallery or inline image: the camera raised, looking through the viewfinder -->

### Features

- A **camera** you raise to your eye, with a viewfinder and an 18–55 mm zoom lens
- **Black & white** and **colour** film, 16 shots a roll
- A **flash** that runs on glowstone dust and really lights up the scene, for caves and night shots (off, auto or on)
- A **tripod** to look through from a fixed spot, with a **self-timer** so you can be in the photo
- **Developing** in a cauldron of water with sulfur, or sulfur and cinnabar for colour, from the sulfur caves added in 26.2
- A **darkroom table** that shows the roll as a strip of negative film: pick a frame and print it on paper, as many times as you like
- Prints you can hold like a map, view full-screen, hang in **item frames** and **glow item frames**, or keep in a **photo album** with captions
- **Save a photo to your computer** with one click, to share it outside the game
- Albums go on **lecterns** for others to page through, and in **chiseled bookshelves**
- Every new print develops in from blank paper the first time someone holds it
- **Strange Photographs** turn up in old chests. Look closely
- Shutter and film-advance sounds recorded from a real camera
- Works on **multiplayer servers**: photos are stored on the server and everyone sees the same ones
- Translated into Spanish, French, Portuguese, German, Italian, Dutch, Polish, Russian, Ukrainian, Turkish, Japanese, Korean and Chinese

<!-- Image: the darkroom table screen with its film strip -->

### Getting started

**1. Craft a camera and film**

| Item | Recipe |
|---|---|
| Camera | Planks, a gold ingot and planks across the top; planks, a spyglass and planks in the middle; three planks across the bottom (any kind of planks) |
| Black & White Film (×2) | Paper, dried kelp and an iron nugget |
| Colour Film (×2) | Paper, dried kelp, an iron nugget, and cyan, magenta and yellow dye |
| Darkroom Table | Paper, redstone lamp, paper across the top; three planks in the middle; a plank in each bottom corner |
| Photo Album | Book and leather |
| Flash | A glass pane at the top; iron ingot, redstone lamp and iron ingot in the middle; an iron ingot at the bottom |
| Tripod | An iron ingot at the top; three sticks across the middle; a stick in each bottom corner |

The camera loads like a bundle: click a roll of film onto it in your inventory, and a flash the same way. Hover over it to see what's inside. Right-click it with an empty cursor to take out a fresh or finished roll, or the flash. A roll you've started shooting stays in, because opening the camera exposes the film: to take it out anyway, scroll over the camera to highlight the film slot, then right-click. Click glowstone dust onto a flash, or a camera with a flash on it, to charge it.

**2. Shoot**

Hold right-click to raise the camera, scroll to change the focal length, and left-click to take a photo. The counter shows how many shots are left. Press G to switch the flash between off, auto and on.

Set the camera on a tripod and right-click the tripod to look through it. Right-click again from the view to start the clockwork self-timer, then step into the picture before it runs out.

**3. Develop**

Fill a cauldron with water and right-click it with sulfur to make a black & white bath. Add cinnabar as well for a colour bath. Right-click the bath with an exposed roll to develop it. Each roll uses one level of the bath. An empty bucket pours a bath away.

Sulfur and cinnabar come from the sulfur caves added in 26.2. They only generate in chunks created in 26.2 or later, so on an older world you may have to travel to new terrain to find them.

**4. Print**

Put the developed roll and some paper in a darkroom table. Click a frame on the film strip and take the print from the result slot. Each print uses one paper; shift-click prints until the paper runs out.

<!-- Image: a wall of framed photos -->

### Strange Photographs

Now and then you'll find an old photograph in a structure chest, yellowed and worn, with a day written on the back. Look closely.

### Installing

- **Fabric:** Fabric Loader 0.20.1 or newer and Fabric API 0.167.0 or newer.
- **NeoForge:** NeoForge 26.3.0.118 or newer. Nothing else is needed.

The mod has to be installed on the server and on every player's game.

### For server owners

Photos are saved in the world folder under `data/filmcamera/photos/`. Players download each photo the first time they see it, and shots that haven't been developed never leave the server.

The mod never deletes photos by itself (just as the game keeps every map it has made), so `maxPhotoStorageMb` caps how much disk they may use. Once the world's photos reach it, no new pictures are taken, players are told, and the server log says why.

Admins can free space: `/filmcamera photos` shows what the photos take, `/filmcamera photos clean` looks through the world for photos nothing uses any more and sets them aside, and `/filmcamera photos delete_unused` deletes those for good. A photo set aside comes back by itself if someone looks at a print of it.

`config/filmcamera.json`:

| Key | Default | Meaning |
|---|---|---|
| `shotsPerRoll` | `16` | Shots on a newly loaded roll |
| `shotCooldownMillis` | `1000` | Shortest time between two shots from one player |
| `maxUploadsPerMinute` | `20` | Most shots one player can take per minute |
| `maxPhotoStorageMb` | `1024` | Most disk the world's photos may use, in megabytes; `0` for no limit |

The other settings are under Privacy (spoilers), at the bottom of this page.

The developing ingredients come from the item tags `filmcamera:developer_sulfur` and `filmcamera:developer_cinnabar`, so a data pack can change them.

### Compatibility

Shader packs work on Fabric with Iris and Sodium, on both OpenGL and Vulkan, tested with Complementary (Reimagined and Unbound), BSL, Bliss, MakeUp Ultra Fast, Mellow, Solas, Photon and AstraLex. Soft clouds may be slightly grainy in self-timer photos. Other packs, and shaders on NeoForge, haven't been tested yet.

### Privacy (spoilers)

What the mod sends from your game to the server besides the photos you take, and how to turn it off.

<details>
<summary>Show (spoils Strange Photographs)</summary>

**How Strange Photographs are made.** Every 20 to 40 minutes of play, the server asks each player's game to draw one extra frame of the world, unseen, from a spot near the player and aimed at them, and send it to the server. That picture is aged and later turns up in a chest. It shows whatever your game draws at that moment, including other players nearby. Drawing it renders the world a second time in one frame, which can show as a brief hitch on a slower computer. With a shader pack on it takes a few extra draws, so the hitch is longer, and soft clouds can look grainy for a moment afterwards. Nothing is taken while a menu is open or the game is paused.

- **Players** can turn it off: set `allowWatchedPictures` to `false` in `config/filmcamera-client.json`.
- **Server owners** can turn it off for everyone: set `watchedPhotos` to `false` in `config/filmcamera.json`.

With a shader pack, soft clouds may also be slightly grainy in the pictures themselves.

More settings in `config/filmcamera.json`:

| Key | Default | Meaning |
|---|---|---|
| `watchedPhotos` | `true` | Whether Strange Photographs are made: whether the server asks players' games for hidden pictures of them |
| `watchedMinMinutes` | `20` | Least time between two of them for one player, in minutes of play |
| `watchedMaxMinutes` | `40` | Most time between two of them for one player |
| `watchedChestOneIn` | `8` | About one structure chest in this many can hold one (after `/reload` or a restart) |

</details>

### Credits

Inspired by [Exposure](https://github.com/mortuusars/Exposure) by mortuusars.

---

## Changelog for 1.0.0

> First release.
>
> - Film camera with a viewfinder and an 18–55 mm zoom lens
> - Black & white and colour film, 16 shots a roll (set by the server)
> - Flash that runs on glowstone dust and lights the scene, with off, auto and on
> - Tripod to look through, with a clockwork self-timer
> - Developing in sulfur, or sulfur and cinnabar, baths made from water cauldrons
> - Darkroom table with a strip of negatives for printing
> - Prints that can be held, viewed full-screen, framed, or kept in photo albums with captions
> - Save photos to your computer as picture files
> - Albums on lecterns and in chiseled bookshelves
> - Strange Photographs found in structure chests
> - Multiplayer: photos stored on the server and shared with every player, with a disk limit and cleanup commands for server owners
> - 14 translations besides English
> - Fabric and NeoForge versions

## Screenshots to take

In the order to show them. Take them in a world with good light and something worth photographing.

1. The camera raised, looking through the viewfinder
2. A player holding the camera up, seen in third person
3. The darkroom table screen with a roll on the film strip and a frame selected
4. A wall of framed photos, some colour and some black & white
5. A print held in both hands
6. An open photo album with two captioned photos
7. The two developer baths next to each other
8. A camera on a tripod, and a self-timer photo with the player in it
9. A cave shot with the flash
