# Watched: photos of you, found in chests

## Why

The owner wants a creepy, uneasy vibe: the player finds photographs **of themselves** that they never took, as if
something has been watching them, or as if the photos came from the past. This replaces the found photographs idea
(ready-made story photos shipped with the mod), which the owner has dropped.

## What the owner decided

- **Option 1: taken earlier, found later.** Every so often the player's own game secretly takes a picture of them
  from a hidden spot nearby. The pictures are kept, and later one may turn up in a chest.
- **Only in chests of structures that already exist in the world:** vanilla structure chests (mineshafts, ruined
  portals, shipwrecks and the like), when they are first opened. **Not in item frames**, not left at the player's base,
  not dropped on their bed.
- **Every dimension, matched to the chest.** Pictures are taken in the Overworld, the Nether and the End. A chest
  only ever gives a picture taken in its own dimension: a Nether fortress chest holds a picture of the player in the
  Nether, an End city chest one of them in the End.
- **Nether and End structure chests count**, alongside the Overworld ones.
- **The line on the back is the day**, *"Day 14"*.
- **A setting** turns the whole feature off.
- "Taken right now" (a picture of the player at the very chest they open) is not part of this design. It may come
  later as a rare extra.

## What a player experiences

- **Nothing while it happens.** No flash, no sound, no flicker, no hitch they would notice. They never learn when a
  picture was taken until they find it.
- **Later, in a chest.** Opening a structure chest for the first time, now and then, there is an old print among the
  loot. On it is the player themselves, seen from behind or from the side, some distance away: crossing a field,
  standing in a cave, at their own door; in a Nether chest, somewhere in the Nether they crossed. The view is from where nobody was standing.
- **It looks old.** The print is yellowed, faded and stained, on worn paper with a torn corner, so it reads as
  something that has been lying in that chest for years, even though it shows something from last week.
- **The back.** A line written on the back says only which day it was (e.g. *"Day 14"*), the in-game day the picture
  was taken. Nothing else explains it.
- **Their own.** In multiplayer each player only ever finds pictures of themselves. Other players may be in the
  picture if they were nearby.
- **Like any print.** It goes into albums, item frames (placed there by the player), chests and bundles like any
  print, and keeps its worn look wherever it goes.

## Goals

- Photos of the player, taken secretly from a believable hidden viewpoint, through the mod's own rendering.
- Found only in vanilla structure chests, rarely, and only by the player they show.
- A real delay between the picture being taken and it being found.
- No change to how the player's own camera, prints, darkroom or album work.

## Non-goals (for now)

- "Taken right now" pictures (option 2).
- Pictures of places the player hasn't been yet, or of the player somewhere they never went.
- Any figure, mob, sound or event outside the pictures.
- Archaeology (brushed blocks), item frames, or any place other than chests.

## Anti-goals

- **Being noticed while taking a picture:** anything on screen, any sound, a stutter the player connects to something.
- **Jump scares** or any fright outside the pictures.
- **Crowding out vanilla loot,** or photos so common they stop being unsettling.
- **A player finding someone else's pictures.**
- **A picture that shows nothing:** a wall, the inside of a block, the player hidden behind a tree.

## Constraints

- Minecraft 26.3, Fabric and NeoForge from the shared `common` module.
- The server cannot render, so the player's own game takes each picture, at the server's request.
- Photos are 256 x 256 (`PhotoImages.SIZE`); client uploads go through `ShotBeginPayload` / `ShotChunkPayload`
  (under 32 KiB per packet, 512 KiB per photo).
- The server picks every photo id; a client never names one.
- A chest rolls its loot once, when it is first opened (or emptied by a hopper or minecart). The picture must
  therefore exist, developed, before then.
- Every photo must be developed (`<id>.png` in the store) before any client can see it.

## Approaches considered

- **A. The server asks, the player's game renders it off screen (chosen).** The server chooses when and where, sends
  a request, and the client renders the view into a hidden frame buffer, exactly as the self-timer already does
  (`ShotCapture.takeTimerShot`, `TimerTarget`). The server checks the upload against its own request, so a client
  can't upload arbitrary pictures.
- **B. The client decides when to take pictures.** Rejected: the server could not check what it receives or keep
  the pace fair across players, and a modified client could fill the store.
- **C. Remember only where the player stood, and render it when the chest is opened.** Rejected: the player would
  no longer be standing there, so they would not be in the picture, and the world may have changed.

## Design

### 1. When a picture is taken (server)

- A per-player timer: once a player has played for a while since the last picture (**about every 20 to 40 minutes
  of play**, picked at random each time), the server tries to take one. If the moment is wrong it tries again a
  little later.
- **Not now if** the player is in spectator mode, dead or sleeping, has a screen open (the client says it is busy and
  the server retries), has just joined (first five minutes), or is riding something fast (elytra, minecart).
- **In every dimension the player is in.** The timer is per player, not per dimension; each picture belongs to the
  dimension it was taken in.
- **Waiting pictures are capped** (8 per player per dimension). Once a dimension is full, no new pictures are taken
  there until one is found.

### 2. Where the camera stands (server)

The server picks a hidden viewpoint with real ray casts in the world:

- **Candidates:** 30 or so random spots 8 to 24 blocks from the player, mostly **behind or to the side** (outside a
  100° cone around where the player is looking, so they would not see anyone standing there).
- **A spot is valid if:** it is air, at standing height above a solid floor (as if someone stood there); the line from
  it to the player's head is clear of blocks (`level.clip`); and its chunk is loaded.
- **Preferred:** spots in shade or under leaves, and spots a little higher than the player. Among valid spots one of
  the best few is picked at random.
- **If none is valid,** no picture this time; the timer retries soon.
- **Aim:** at the player's chest, so the whole body is in frame, with a normal lens (no zoom), level horizon.

### 3. Taking it (client)

- The server sends `WatchedShotPayload(UUID requestId, Vec3 pos)` and records a permit, like the tripod's
  (`TripodService.Permit`): the player, the position, and an expiry a few seconds ahead.
- The client renders one frame from that position into the off-screen target, using the self-timer path:
  - `TripodView.beginCapture` generalised from a tripod's `BlockPos` to any `Vec3` position, yaw, pitch and FOV;
  - the camera is detached, so the player's own body is drawn;
  - the camera is aimed at the player's position **as the client has it at that moment**, so a player who moved
    since the request is still in frame;
  - no hand, no block outline, no HUD.
- Nothing is shown on screen: `tripodFramesShownForTests` stays 0, as for the self-timer.
- The client uploads it through the existing chunked upload, tagged with the request id rather than a camera or
  tripod. If a screen is open or the game is paused, the client answers "busy" instead.

### 4. Keeping it (server)

- On upload, the server checks the permit (right player, not expired, used once), and that the shape and size are
  valid. It does not go through the camera's film or the camera's upload limits; the permit is the limit.
- The server picks the photo id, saves the raw frame, and **develops it at once** with its own look (section 6), on
  the existing `PhotoDeveloper` thread, so it is ready to be seen.
- It records the picture in a new per-world saved data file (`SavedData`, `filmcamera_watched`): for each player,
  a list of waiting pictures, each with its photo id, the game time it was taken, the dimension and the position.
- The cap is per dimension, so time spent in the Overworld can't crowd out Nether pictures. If a capped list gets
  one more (a request that was already on its way), the oldest is dropped and its file deleted: nobody ever held it.

### 5. Finding it (server, loot)

- A new loot pool is added to the chosen vanilla chest tables through the existing hook
  (`Platform.onLootTableLoad` / `LootTableEditor.addPool`, on both loaders).
- The pool has one roll: a **watched photo** entry, or nothing. **About 1 chest in 8** (the builder tunes it).
- The entry is a photo item with a new registered loot function, `filmcamera:watched_photo`. When the chest is
  unpacked, it reads the player who opened it (`LootContextParams.THIS_ENTITY`) and:
  - takes that player's **oldest waiting picture taken in the chest's own dimension that is at least one in-game day
    old** (the delay that makes it feel like the past),
  - removes it from the waiting list (each picture is found once),
  - and turns the stack into a print of it (below).
  - If there is no player (a hopper or minecart emptied the chest), or the player has no picture from this dimension
    old enough, the stack becomes empty and the chest's loot is just vanilla's.
- **Tables:**
  - Overworld: abandoned mineshaft, shipwreck (supply, map and treasure), desert pyramid, jungle temple, pillager
    outpost, igloo, stronghold (corridor and library), woodland mansion, ancient city, buried treasure;
  - Nether: nether fortress (`chests/nether_bridge`), bastion (treasure, other, bridge and hoglin stable);
  - End: end city treasure;
  - ruined portal, which spawns in both the Overworld and the Nether: the chest's own dimension decides, as for every
    chest.
  Village chests are left out: they belong to villagers, not to whatever is watching.
- Data packs that replace these tables: the builder follows what the loot hook does today on each loader.

### 6. How it looks

- **The picture is aged on the server when it is developed:** a new `FilmLook` (or a step after it) that yellows it,
  lifts the blacks, drains some colour, fades the edges and adds a stain or two and some foxing, seeded by the photo
  id so it is always the same. This is a Java version of the explorer's ageing in `tools/textures/found_photos.py`,
  kept light enough that the player is still easy to make out.
- **The print** is `ModItems.PHOTO` with `PhotoData(id, COLOR)` and two new components:
  - *(Plan ruling, as built: instead of these two components, `PhotoData` carries an optional `watched_day`. A print
    with a day is a watched print: worn paper, the old-print icon and the line on the back follow from it everywhere
    `PhotoData` goes, albums and frames included. The player sees the same thing.)*
  - `filmcamera:worn` (no value): it is drawn on the worn, torn paper and gets the old-print icon;
  - `filmcamera:taken_day` (int): the in-game day it was taken, shown as the line on the back.
  - It carries neither develop mark, so it never fades in: it is already old.
- **Worn paper and icon** come from the found photos work (`photo_print_found.png`, the `photo_found` icon), but are
  chosen by the `worn` component instead of by a fixed list of ids. Every place a print is drawn that picks paper by id
  today (`PrintPaper`, `PhotoTextures.onPaper`, the held-print renderer, `PhotoScreen`, `AlbumScreen`, the item model
  condition) is changed to look at the stack's component, so the look survives albums and item frames.
- **The line on the back** (the owner's choice) shows in grey italic in the tooltip, under the picture on the photo screen, and on hover in
  the album, as found photo notes do: *"Day 14"* (a language key with the day as its argument, so resource packs can
  reword it). The day is counted from the world's game time (`gameTime / 24000 + 1`), the same in every dimension,
  so a Nether picture has a day too even though the Nether has no sun.
- Album entries store `PhotoData` and a caption. To keep the worn look and the day when a print goes into an album and
  back out, the entry must keep the two new components too.

### 7. Settings

In the mod's config (`FilmCameraConfig`), server side (the owner wants the switch):
- `watchedPhotos` (on/off, default on). Off means no pictures are taken and chests give none; waiting pictures are
  kept, so turning it back on carries on where it left off,
- the time between pictures (minimum and maximum minutes of play),
- the chance per chest.

### 8. Built on

The found photographs branch already has the pieces this needs: the loot hook on both loaders, the worn paper and
icon, notes under the picture and in tooltips. This feature is built on that branch, with the 14 shipped pictures,
their notes, their loot and the scene-shooting test removed.

## Testing

- **Unit:** the per-dimension waiting lists; the viewpoint picker (behind the player, clear line of sight, never inside a block, nothing when nothing
  is valid) on small test worlds; the waiting list (cap, oldest first, one day minimum, found once); the ageing
  (deterministic by id, keeps the alpha and size).
- **Game tests (server):** a chest opened by a player with an old enough picture gives exactly that print, with the
  `worn` and `taken_day` components, and removes it from the list; the same chest opened by a player with none, or
  emptied by a hopper, gives only vanilla loot; a second player never gets the first player's picture; a Nether chest never gives an Overworld picture,
  and gives the Nether one when there is one; with `watchedPhotos` off no picture is requested and no chest gives one; an upload with
  no permit, an expired permit, or someone else's permit is refused.
- **Client game tests:** a watched shot request is answered with an upload whose picture shows the player's body; no
  frame of it ever reaches the screen; a worn print looks worn in hand, in an item frame, on the photo screen and in
  the album, and after going in and out of an album.

## Left to the builder

- Exact timings, chances, candidate counts and the ageing's strength.
- The "busy" answer and retry timing.
- How the album keeps the two components.

## Open questions for the owner

None for now. Settled by the owner: the Nether and the End are included, each chest giving only pictures from its own
dimension; the line on the back is the day; there is a setting to turn it off.
