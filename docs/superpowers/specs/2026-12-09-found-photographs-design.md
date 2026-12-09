# Found photographs: old prints that tell a story

## Why

The owner wants world building in the mod: old photographs found at points of interest that tell a story tied to
Minecraft's own lore, with some light horror. The game leaves its history unexplained (ancient cities under the deep
dark, trail ruins, abandoned mineshafts, ruined portals); found photos let players piece it together, using the
camera, prints and album the mod already has.

A found photo cannot show the player's own terrain: the server cannot draw a picture, and every world differs. So
found photos are **story pieces and collectibles**, made ahead of time and shipped with the mod, not treasure maps.

## The story (agreed with the owner)

Two sets of found photos, one mystery:

- **Ancient photos (about 6):** Minecraft before the fall. The builders' world whole: cities lit and lived in, places
  that are ruins now. No words on them, which keeps their age a mystery.
- **The explorer's photos (about 8):** a more recent traveller with a camera like the player's, who found ancient
  plates in the ruins and went looking for the places shown. Early shots are ordinary travel pictures; later ones turn
  uneasy; the last are taken in an ancient city, and the story stops.
- **Light horror, inside the pictures only:** no jump scares, no new mobs. A figure at the edge of a cave shot, sculk
  spreading through the frame, the same dark shape in several photos, a last photo blurred or half taken.
- The counts are the builder's starting point (owner's note: "about"); more can follow once the owner has seen them.

## What a player experiences

- **Finding them:**
  - Ancient photos are dug up by brushing suspicious gravel at trail ruins and suspicious sand at desert pyramids,
    rarely (owner's choice: about as likely as
    one particular rare sherd, since a brushed block gives one item and a photo takes the place of a vanilla find),
    and found in ancient city chests.
  - Explorer's photos are found where a traveller leaves things: abandoned mineshaft and shipwreck chests and
    ruined portals for the early ones, ancient city chests for the last.
  - Photos turn up singly and rarely, as loot alongside vanilla's.
- **Looking at them:** a found photo is a print. It shows at once (no develop-in: it is already old). Held, framed, on
  the photo screen and in the album it looks the same everywhere: the ageing is part of the picture, and the print
  sits on its own worn paper (owner's choice), not the clean paper the player's prints use.
- **Worn paper:** yellowed and stained, with ragged edges and a corner torn away. Where the paper is torn it is
  see-through: the hand or the world behind it in your hand, the wall behind it in an item frame.
- **Ageing (part of each image):**
  - Ancient: deep brown sepia, faded nearly away at the edges, cracked like an old glass plate.
  - Explorer's: yellowed, water-stained, creased across the middle, a torn corner or a missing piece; the later,
    darker photos are in the worst state.
- **Telling them apart:** in the inventory a found photo has its own icon, a worn, dog-eared print.
- **The words (a trial; the owner may drop them):** each explorer's photo carries a short handwritten line "on the
  back", shown in its tooltip and under the picture on the photo screen. Example: *"Third night below. The lanterns we
  left keep going out."* Each note is one line in the language file, so removing them is deleting lines.
- **Collecting:** found photos go into an album like any print; their look comes with them. In the album the note
  shows as a tooltip when hovering the photo (builder's call: not pre-filled into the caption, which would store it in
  the album and survive deleting the language line; not a second page line, which would change the page layout).

## Goals

- Two sets of found photos, findable in survival through vanilla loot, each telling its part of the story.
- Pictures that look like real photos of Minecraft (shot in game with the mod's camera), then aged.
- No change to how the player's own photos, prints, darkroom or album work.

## Non-goals (for now)

- Photos of the player's own world, taken when found ("option D": the server asks the finder's game to shoot the real
  structure around them). Deferred by the owner; a later step for "the explorer was here" photos.
- New structures, mobs, sounds, advancements or a collection screen.
- Text on the ancient photos.

## Anti-goals

- Jump scares or anything outside the pictures that frightens (sounds, screen effects, mobs).
- Found photos that look like the player's own prints (they must read as old at a glance), or player prints that
  change in any way.
- Found photos crowding out vanilla loot or appearing so often that they stop feeling found.
- Pictures that look drawn rather than photographed.

## Constraints

- Minecraft 26.3, Fabric and NeoForge from the shared `common` module; the loot hook must work on both loaders.
- Photos are 256 x 256 (`PhotoImages.SIZE`).
- A print is `ModItems.PHOTO` with `ModComponents.PHOTO = PhotoData(UUID id, FilmType type)`; album entries store
  `PhotoData` plus a caption, so anything a found photo needs must follow from its `PhotoData` alone.
- A brushed suspicious block gives exactly one item (`BrushableBlockEntity` keeps the first and warns about more), so a
  found photo there is an entry inside vanilla's pool, not an extra pool as in chests.
- Found prints carry neither develop mark (`undeveloped`, `developing`), so they never fade in.
- Every image and note must be replaceable by a resource pack, like the mod's other textures.

## Approaches considered

- **A. Found photos are ordinary prints; their pictures come from the mod's own files (chosen).** A found photo is a
  print whose fixed id is one of the shipped photos. Games load that picture from the mod's assets instead of asking
  the server; nothing extra is sent, every display path works unchanged, and resource packs can replace them.
- **B. Ordinary prints; the server copies the shipped images into each world's photo store and serves them.** No new
  client code, but every image is sent to every player and stored in every world, and resource packs can't change
  them.
- **C. A separate "old photograph" item with its own drawing.** Most freedom of shape (torn paper outlines), but a
  second way of drawing prints everywhere (hand, frame, screen, album).
- **D. Photos taken of the player's world when found.** Most realistic, but only shows where it is found, can't do
  the ancient set, needs a client to shoot it, and horror details would have to be added to the view just for the
  shot. Deferred (see Non-goals).

All of A to C ship pre-made pictures, so they are equally realistic; realism comes from shooting the scenes in game.

## Design (approach A)

- **Identity from the id alone.** Each found photo has a name (e.g. `ancient_1`, `explorer_5`) and a fixed id,
  `UUID.nameUUIDFromBytes("filmcamera:found/<name>")`. A list of found photos (name, set, order, film type) lives in
  `common` so the server (loot) and the client (pictures, icon, note) agree. Because it follows from `PhotoData`, a
  found photo keeps its picture, icon and note in item frames and albums, and when taken back out of an album.
- **Pictures:** `assets/filmcamera/textures/photo/found/<name>.png`, 256 x 256. When the client is asked for a found
  id's picture it loads it from there (no request to the server); on paper for item frames it is mounted as any
  photo is. A missing file shows blank paper.
- **Worn paper:** `textures/misc/photo_print_found.png` (the same size and margin as `photo_print.png`, so the picture
  sits where it always does), with transparent tears. Every place a print is drawn picks the paper by the photo's id:
  in hand (the held-print renderer), the photo screen and album (`PrintPaper`), and item frames (the mounted
  on-paper texture, where torn pixels stay transparent so the wall shows through).
- **Icon:** an item model condition (alongside the existing black-and-white one) picks a worn, dog-eared print icon
  for found ids; ancient and explorer's may share it or differ, the builder's call within the vanilla style.
- **Notes:** language keys `filmcamera.found.<name>.note`, shown as a grey italic tooltip line and under the picture
  on the photo screen. A photo whose note key is missing from the language file shows no note.
- **Film type:** ancient photos `BLACK_AND_WHITE`, explorer's `COLOR` (their ageing is baked into the image).
- **Loot:** chests get an extra pool; archaeology gets an entry in vanilla's existing pool, so the platform hook
  needs both on each loader. Loot tables in `data/filmcamera/loot_table/found/` make found prints (a print with its `PhotoData` set);
  a new platform hook adds them to vanilla tables on load (Fabric's loot table modify event; NeoForge's equivalent):
  - ancient: `archaeology/trail_ruins_rare` and `archaeology/desert_pyramid` (an entry in each pool, weighted like one
    of its rarer finds), `chests/ancient_city`;
  - explorer's early: `chests/abandoned_mineshaft`, `chests/shipwreck_supply`, `chests/ruined_portal`;
  - explorer's last: `chests/ancient_city`.
  Chances are low (the builder picks them, around one chest in ten for chests); which photo drops is random within
  the photos allowed there.
- **Making the pictures:**
  - The builder builds each scene in a test world and shoots it through the mod's own camera and film look, from a
    client game test that only runs when asked (a system property), so the normal test run is unchanged.
  - A script in `tools/` ages each shot (sepia, fading, cracks; or yellowing, stains, creases, tears) into the
    shipped PNGs, as `tools/textures` scripts make the mod's other textures.
  - The owner reviews every picture and note before they ship.

## Left to the builder

- The scenes, shots and note wording for each photo (reviewed by the owner).
- Exact loot weights and which explorer photos are "early" vs "last".
- Whether ancient and explorer's share one found-print icon.
- How the shooting test drives the camera (its own capture, or the game's screenshot cropped and passed through the
  film processing), as long as the result looks like a photo taken with the mod.
