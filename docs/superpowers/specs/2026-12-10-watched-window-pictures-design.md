# Watched photos: pictures through the window — design

**Date:** 2026-12-10
**Builds on:** `2026-12-10-watched-photos-design.md` (the watcher, Strange Photographs found in chests).

## Intent

Now and then, when the player is indoors, the watcher photographs them **from outside, through a window**, as if
something stood out there looking in. Found later in a chest, it should be a **rare, unsettling find** in a stack
of ordinary Strange Photographs: the window frame and glass in the shot make it plain the picture was taken from
outside the player's own house.

## Goals

- A window picture happens only when the player is indoors and a window has a view of them.
- It is rare: most chances to take one are passed up, and two never come one after the other.
- The watcher stands **mostly out in the dark, 6–12 blocks back**, the lit window small in the wall; **now and
  then pressed to the glass, 1–2 blocks out**, the window frame filling the edges. (Owner's choice: "either, chosen
  per picture", mostly far.)
- The player is in the picture, seen through the glass, every time one is taken.

## Non-goals

- No change to outdoor pictures, the light rule, the timer, the list of waiting pictures, the ageing, the chests or
  the name. A window picture is an ordinary Strange Photograph otherwise (same item, same "Day N" note).
- No new config option.
- Indoors with no window view, the watcher keeps waiting as today; it does not take indoor pictures any other way.

## Anti-goals

- Window pictures common enough to feel routine.
- A window picture where the wall or the window frame hides the player, or that shows only glass.
- A camera inside a wall, inside the glass, or in another room of the house (the line from the camera must reach the
  player through glass, and only through glass and air).

## Approach (chosen: look outward from the player)

Considered:

1. **Look outward from the player** (chosen). From the player's head, cast sight lines out in many directions. A
   line that meets glass carries on through it; if it comes out into the open (sky above) within a block or two, the
   window can see the player, and the camera goes on that line, outside, at the chosen distance. Every spot found
   this way looks at the player through the glass by construction; small windows and panes work.
2. Scan the blocks near the player for glass with open air beyond, and try camera spots on the line from the
   player through each. Same windows found, but many more blocks checked every attempt, and extra work to make sure
   the wall beside the window doesn't hide the player.
3. Let today's picker (30 random spots 8–24 blocks out) see through glass, and count spots whose line crosses glass.
   Smallest change, but random spots rarely line up with a small window and it can never make the close shot.

Owner picked 1.

## The design

### When a window picture is tried

On each attempt the watcher makes today (same timer, same checks of the player's state, same light rule at the
player's head, same full list):

- The player is **indoors**: no sky above their head (the block at their head cannot see the sky).
- The previous picture taken of this player was **not** a window picture.
- A random draw passes: **1 in 4**.

If all three hold and a window spot is found, the watcher asks for a window picture. Otherwise it does exactly what it
does today (try the ordinary picker; if that finds nothing, wait a minute).

"The previous picture was a window picture" is remembered per player for as long as they're online (in
`WatchedShots`' per-player state), set when the picture is kept and cleared when a non-window picture is kept.
*Builder's call:* it need not survive a restart.

### Finding the window spot

From the player's head (feet + 1.62):

- Cast **sight lines** out around the player: every 7.5° of yaw (48 directions), at pitches −10°, 0° and +10°
  (144 lines). Order does not matter.
- Walk each line outward up to **10 blocks**. It may pass through air (blocks a camera could be in, as
  `Viewpoints.World.isClear` today). The first thing that is not air must be **glass**; anything else ends the line.
  It then passes through any further glass (a window two panes thick) and must come out into air.
- The air just beyond the glass must be **outside**: within 2 blocks past the glass, some block on the line can see
  the sky.
- **Camera spot:** on the same line, beyond the glass, at a distance measured from the glass:
  - **far:** 6–12 blocks (chosen for 3 in 4 window pictures),
  - **close:** 1–2 blocks (1 in 4).
  If the chosen kind finds no spot, try the other kind before giving up.
- The spot must be loaded, clear (a camera can be there), with **open air and only glass** between it and the
  player's head, and between it and the player's chest (feet + 1.0), so the player is seen through the window, not
  hidden by its sill or frame. Glass may be crossed only at the window this line went through, not walls of glass
  elsewhere: the check is "every block crossed is air or glass".
- **Ground under the watcher:** none required (owner's decision). Upstairs windows and close shots work anywhere; a
  watcher with nothing to stand on outside a second-floor window is in keeping with the feeling wanted.
- **Prefer shade** (owner's decision): "out in the dark" is the mood, not a rule. Window pictures can happen at any
  time of day; among the spots that work, the darker ones are preferred (lower light at the camera spot), and the
  spot is picked at random among the few darkest, as today's picker picks among its best few. No spot is refused
  for being lit.

**Glass** means: glass blocks, stained glass, tinted glass, glass panes and stained glass panes (the convention
`c:glass_blocks` and `c:glass_panes` tags where both loaders have them, else the vanilla block classes). **Not** iron
bars, leaves, ice or other see-through blocks.

### The request and the picture

- The request to the player's game says whether it is a window picture. Window pictures are **aimed straight at the
  chest, not framed off centre** (the off-centre turn could put the player behind the wall). Outdoor pictures keep
  the off-centre framing.
- The game renders the hidden frame as it does today; glass, its tint and the window frame are drawn as the world
  draws them. Nothing new on the client but honouring "no off-centre turn".
- The kept picture is aged and stored like any other; it is a Strange Photograph with its "Day N".

### Testing

- Unit tests of the window picker against a small test world (as `ViewpointsTest`): a room with a glass window
  finds a spot outside on the line through it; far spots 6–12 and close spots 1–2 blocks from the glass; no window
  → nothing; the player outdoors → nothing; iron bars instead of glass → nothing; a line that would cross a wall
  after the glass → not used; the player hidden below the sill → not used.
- Game tests in a real level: glass blocks, stained glass and panes count as glass, iron bars and leaves don't;
  a built room with a window gives a window spot.
- `WatchedShots` tests: indoors with a window spot and the draw forced to pass → a window request, centred; the next
  attempt after a kept window picture is never a window picture; outdoors → never a window request.
- A client test: a window request is answered with a picture in which the player shows (as the existing capture
  test checks the body is in the picture), and the frame is aimed at the chest with no turn.

## Constraints

- Minecraft 26.3, Fabric and NeoForge from the shared `common` module, as the rest of the watcher.
- The window search runs on the server tick with today's picker; it must stay cheap (144 short lines, only when
  the player is indoors and the 1-in-4 draw has passed).
- The request payload changes shape; client and server ship together, so no compatibility shim is needed.

## Left to the builder

- How the "window picture" flag travels (a field on the request payload, or an aim mode).
- Exact line stepping, and the World-interface methods the picker needs (glass, sky, crossing glass).
- Where the 1-in-4 and far/close draws live, and how tests force them.
- Whether the close/far distances are counted from the glass block or the point the line leaves it.
