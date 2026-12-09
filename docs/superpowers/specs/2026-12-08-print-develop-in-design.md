# Prints develop in when first held

## Why

A print should come up out of blank paper the first time it is held, as a print does in the developer tray. Today
the fade is tracked per photo, per player (`filmcamera-seen-photos.txt`), so a reprint of a frame you have already
seen, and every photo from earlier play, shows at once. The owner wants every new print to develop in.

## What the owner decided

- The fade starts **the first time someone holds the print**, not when it leaves the darkroom.
- **Reprints fade too:** every print that comes out of the darkroom develops in once.
- **Once a print has developed, it is developed for everyone.** Nobody sees that print fade again, wherever it goes
  (an item frame, a chest, another player's hand).

## Approaches considered

- **A. The print remembers (chosen).** The print stack carries its developing state, set by the server, so every
  game agrees on it. Prints of a frame stack again once they have developed.
- **B. A unique id per print, with each player's game remembering which prints it has seen.** Rejected: prints of
  the same frame would never stack, and each player would see a print fade in the first time *they* looked at it,
  which goes against the owner's third point.

## Design

- **Two states on the print, as data components** (persistent, synced to clients):
  - `filmcamera:undeveloped` (no value): put on every print the darkroom makes.
  - `filmcamera:developing` (the game time, in ticks, at which it started).
- **Server, in `PhotoItem.inventoryTick`:**
  - an undeveloped print in a player's main hand or off hand → replace `undeveloped` with `developing` = now;
  - a developing print whose 4 s (80 ticks, `PrintFade.FADE_MILLIS`) have passed → remove `developing`. It is now
    an ordinary print and stacks with other developed prints of the frame.
- **Clients** draw a developing print from its start tick and the game time, so the holder and everyone watching see
  the same fade at the same moment: in hand (first person: in third person a held print is drawn as its item icon, which shows no photo), on the photo screen, and in an item frame if
  it is hung mid-fade. An undeveloped print that has never been held shows as blank paper wherever it is drawn
  (an item frame, the photo screen if it can be opened unheld).
- **Its own picture:** the fade is drawn into a separate texture for that print. The photo's shared texture stays
  whole, so a finished copy of the same shot on a wall does not fade along with it.
- **The fade itself** is unchanged: `PrintFade.blend`, shadows first, highlights last, over 4 s.
- **Old saves:** prints without either component are developed. Prints taken out of an album are made without them,
  so they are developed too.
- **Removed:** `SeenPhotos` and `filmcamera-seen-photos.txt`, with its test.

## Consequences the owner has accepted

- A developing print does not stack with finished prints of the same frame until it has developed.
- A shift-clicked stack of new prints develops all at once, the first time the stack is held.

## Left to the builder

- Where exactly the darkroom adds `undeveloped` (the result slot's stack, so shift-click and normal takes both get it).
- How the client finds the game time for a print in an item frame (the level's game time plus partial tick).
- Caching and freeing the per-print developing textures (one per photo and start tick, freed when the fade is done
  or the world is left).
- Tests: a game test that a new print is undeveloped, becomes developing when held and plain after 80 ticks, and
  that two finished prints of a frame stack; a client test screenshot part way through the fade.
