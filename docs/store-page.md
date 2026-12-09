# Store page draft

Text to paste into Modrinth and CurseForge. Both take Markdown. Everything between the two `---` lines under
"Description" is the page body.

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
- A **darkroom table** that shows the roll as a contact sheet of negatives: pick a frame and print it on paper, as many times as you like
- Prints you can hold like a map, view full-screen, hang in **item frames** and **glow item frames**, or keep in a **photo album** with captions
- Albums go on **lecterns** for others to page through, and in **chiseled bookshelves**
- Prints develop in from blank paper the first time you look at them
- Shutter and film-advance sounds recorded from a real camera
- Works on **multiplayer servers**: photos are stored on the server and everyone sees the same ones

<!-- Image: the darkroom table screen with a contact sheet -->

### Getting started

**1. Craft a camera and film**

| Item | Recipe |
|---|---|
| Film Camera | Planks, a gold ingot and planks across the top; planks, a spyglass and planks in the middle; three planks across the bottom (any kind of planks) |
| Black & White Film (×2) | Paper, dried kelp and an iron nugget |
| Colour Film (×2) | Paper, dried kelp, an iron nugget, and red, green and blue dye |
| Darkroom Table | Paper, redstone lamp, paper across the top; three planks in the middle; a plank in each bottom corner |
| Photo Album | Book and leather |
| Flash | A glass pane at the top; iron ingot, redstone lamp and iron ingot in the middle; an iron ingot at the bottom |
| Tripod | An iron ingot at the top; three sticks across the middle; a stick in each bottom corner |

Click a roll of film onto the camera in your inventory to load it, and a flash the same way. Right-click the camera with an empty cursor to take the roll out (or, with no roll in, the flash off). Click glowstone dust onto a flash to charge it.

**2. Shoot**

Hold right-click to raise the camera, scroll to change the focal length, and left-click to take a photo. The counter shows how many shots are left. Press G to switch the flash between off, auto and on.

Set the camera on a tripod and right-click the tripod to look through it. Right-click again from the view to start the clockwork self-timer, then step into the picture before it runs out.

**3. Develop**

Fill a cauldron with water and right-click it with sulfur to make a black & white bath. Add cinnabar as well for a colour bath. Right-click the bath with an exposed roll to develop it. Each roll uses one level of the bath.

Sulfur and cinnabar come from the sulfur caves added in 26.2. They only generate in chunks created in 26.2 or later, so on an older world you may have to travel to new terrain to find them.

**4. Print**

Put the developed roll and some paper in a darkroom table. Click a frame on the contact sheet and take the print from the result slot. Each print uses one paper; shift-click prints until the paper runs out.

<!-- Image: a wall of framed photos -->

### Installing

- **Fabric:** Fabric Loader 0.20.1 or newer and Fabric API 0.167.0 or newer.
- **NeoForge:** NeoForge 26.3.0.118 or newer. Nothing else is needed.

The mod has to be installed on the server and on every player's game.

### For server owners

Photos are saved in the world folder under `data/filmcamera/photos/`. Players download each photo the first time they see it, and shots that haven't been developed never leave the server.

`config/filmcamera.json` sets the shots per roll (16), the shortest time between two shots from one player (1 second) and the most shots one player can take per minute (20). The developing ingredients come from the item tags `filmcamera:developer_sulfur` and `filmcamera:developer_cinnabar`, so a data pack can change them.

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
> - Darkroom table with a contact sheet of negatives for printing
> - Prints that can be held, viewed full-screen, framed, or kept in photo albums with captions
> - Albums on lecterns and in chiseled bookshelves
> - Multiplayer: photos stored on the server and shared with every player
> - Fabric and NeoForge versions

## Screenshots to take

In the order to show them. Take them in a world with good light and something worth photographing.

1. The camera raised, looking through the viewfinder
2. A player holding the camera up, seen in third person
3. The darkroom table screen with a roll on the contact sheet and a frame selected
4. A wall of framed photos, some colour and some black & white
5. A print held in both hands
6. An open photo album with two captioned photos
7. The two developer baths next to each other
8. A camera on a tripod, and a self-timer photo with the player in it
9. A cave shot with the flash
