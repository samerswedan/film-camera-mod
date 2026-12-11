# Camera loading, bundle-style: design

## Why

Loading film and fitting and charging the flash should feel like something Mojang shipped. Today the camera already takes
film and a flash by clicking them onto it, but its contents show only as text lines. A plain right-click with an empty
cursor pulls the roll straight out. A partly shot roll comes out exposed, and its remaining shots are lost for good.
Players lose film by accident and can't see at a glance what the camera holds.

The model to copy is the vanilla bundle, Mojang's own "item that holds items": click things in, hover to see slots,
scroll to pick one, right-click to take it out. The wording follows Mojang's tooltip style, which describes items and
doesn't give instructions.

## Goals

- Hovering over the camera shows what's inside as slots with item icons, like the bundle tooltip.
- An unfinished roll can't be taken out by a plain right-click.
- Every camera interaction is bundle-style, including charging the flash with glowstone dust.
- Every camera action has its own sound, ready for recordings from a real Kodak Brownie.
- The wording reads like vanilla.

## Non-goals

- No fill bar on the camera (it doesn't make sense for two fixed slots).
- No crafting recipe for charging (considered and dropped, see Approaches).
- No changes to the camera's look in the hand or in the inventory (`camera_flash.png` already shows a fitted flash).
- No change to exposed film being single-use. Opening the camera on a partly shot roll still exposes it.

## Anti-goals

- Anything a player could do out of habit that ruins a roll, such as a plain right-click or right-clicking the camera
  onto an empty slot.
- Instruction-style tooltip text ("Click X onto Y").
- A second way of doing something the bundle-style clicks already do.

## Constraints

- Minecraft 26.3, Fabric and NeoForge, shared code in `common`.
- A shift-click in an inventory is a quick-move and never reaches `Item.overrideOtherStackedOnMe`. Removal therefore
  can't use shift.
- Vanilla's scroll-to-pick (`BundleMouseActions`, an `ItemSlotMouseAction` added in `AbstractContainerScreen`'s
  constructor) is wired for bundles only. The camera needs its own `ItemSlotMouseAction`, added by a mixin on
  `AbstractContainerScreen` (or a loader hook, if either loader has one).
- The highlighted slot must reach the server, as vanilla's `ServerboundSelectBundleItemPacket` does for bundles. The
  mod already has its own payloads in `net/ModPayloads`.

## Approaches considered

Removing an unfinished roll on purpose:

1. **Shift-right-click.** Dropped: shift-click is quick-move and would need a mixin in the click handler that takes
   over a vanilla gesture. The user also judged players wouldn't think to try it.
2. **Crouch and use in the world to open the back.** Dropped: it can't be done from the inventory, and players
   wouldn't know it exists.
3. **Click twice to confirm.** Dropped: no vanilla item works this way.
4. **Scroll to pick a slot, right-click to take it out (chosen).** This is the bundle's own gesture, so players who
   know bundles will find it. It's made safe by the rule that a plain right-click never takes an unfinished roll.

Charging the flash:

1. **Crafting recipe (flash or camera + glowstone dust in the grid).** Dropped: it feels older-era, it splits the
   camera's controls between clicks and the crafting grid, and it's hidden from the recipe book.
2. **Click dust onto the camera or flash, as with a bundle (chosen).** It's consistent with how film and the flash go
   in, and a Mojang-style description line and a slot outline give the hint.

Building the tooltip: there is one sensible way, which is to copy vanilla's bundle machinery: a `TooltipComponent`
returned from `Item.getTooltipImage`, drawn by a client tooltip component that is registered once per loader.

## The design

### Tooltip

Hovering over a camera shows, under its name, two slots side by side in the bundle tooltip's style: **film**, then
**flash**. There is no fill bar.

```
Camera
 ┌────┐ ┌────┐
 │roll│ │flsh│
 │ 18 │ │ 24 │
 └────┘ └────┘
```

- A filled slot shows the real item: the loaded roll's fresh item (Color or B&W) or the flash item.
- Each filled slot shows a count in the corner, drawn like a stack count. On the film slot it's shots left. On the
  flash slot it's charges left. A count of 0 still shows, so a dead flash reads "0".
- An empty slot shows a grey outline of what goes there (a roll, a flash) in vanilla's slot-hint style. The mod
  already makes these from item textures (`print/SlotHint`, `client/print/PaperSlotHint`).
- If the flash is fitted with 0 charges, the flash slot shows a grey glowstone dust outline behind the flash.
- The highlighted slot (see below) is drawn highlighted, as in the bundle.
- The text lines that the slots replace go: no film, film type, shots left, flash charge. The flash mode stays as a
  text line ("Flash: Auto"), because it's a setting and not contents.
- One description line, in Mojang's style, under the slots: **"Uses Glowstone Dust"**, shown only while a flash is
  fitted and not full ("full" is defined under Putting things in). It is also added to the flash item's own tooltip under the same rule.
- When the film slot is highlighted and the roll is partly shot, a red line appears: **"Opening exposes the film"**.

### Putting things in

These are the same clicks as now. Left-click while carrying the item over the camera in its slot:

- a fresh roll, into an empty film slot
- a flash, onto a camera with no flash (the flash's charge moves with it)
- glowstone dust, onto a camera with a flash: it takes the whole dust that fits (4 charges each, 32 max), and the rest
  stays on the cursor

Bundle's reverse direction, also included: pick up the camera and left-click it onto a fresh roll, a flash, or
glowstone dust in a slot. It takes the item in by the same rules. This only adds things to the camera, so it can't
ruin a roll.

Not accepted: a roll when one is already loaded, an exposed or developed roll, a second flash, dust with no flash or
with a full flash. These play the bundle's "won't fit" sound and change nothing.

*Design call:* the camera claims a click only when the other item is camera-related (a film roll at any stage, a
flash, glowstone dust). Then it either takes the item or refuses it with the sound, and no vanilla swap happens. Any
other item, in either direction, gets vanilla's normal pick-up and swap, so carrying a camera onto a sword still swaps
them. This differs on purpose from the bundle, which claims every click.

*Design call:* "full" means the flash can't take one whole dust: 29 charges or more, since each dust is 4 and the most
is 32. Charging keeps today's rule of only taking dust that fits whole (`FlashCharge.dustToUse`). The same test decides
when "Uses Glowstone Dust" shows.

A loose flash still takes glowstone dust clicked onto it, as now.

### Taking things out

- **Picking a slot.** While hovering over the camera in an inventory, the scroll wheel moves the highlight between
  film and flash, and then off both, like the bundle's selection. The highlight clears when the mouse leaves the
  camera. The client tells the server which slot is highlighted.
- **Right-click with an empty cursor, a slot highlighted.** That slot's item comes out onto the cursor: the roll (fresh
  if unshot, exposed if any shots were taken) or the flash with its charge.
- **Right-click with an empty cursor, nothing highlighted.** Only safe things come out, in this order: a fresh roll or a
  finished roll (no shots left); otherwise the flash. A partly shot roll never comes out this way. If nothing is safe
  to take, it plays the "won't fit" sound and nothing happens.
- Right-clicking the carried camera onto an empty slot keeps vanilla's behaviour (it places the camera there). The
  camera doesn't drop its contents bundle-style.

### Sounds

The mod gets its own sound event for each camera action, registered in `ModSounds` alongside the shutter and advance
sounds and listed in `sounds.json` with subtitles. The user will record the real sounds later on their Kodak Brownie,
so until then each event points at a vanilla bundle sound file as a stand-in:

| Event | Plays when | Stand-in |
|-------|------------|----------|
| `camera.load_film` | a roll goes in | bundle insert |
| `camera.unload_film` | a roll comes out | bundle remove-one |
| `camera.attach_flash` | a flash is fitted | bundle insert |
| `camera.remove_flash` | a flash comes off | bundle remove-one |
| `camera.charge_flash` | glowstone dust goes into a flash (on the camera or loose) | bundle insert |
| `camera.refuse` | anything is refused | bundle insert-fail |

Swapping in the recordings must take no code change: add the `.ogg` files under `assets/filmcamera/sounds/camera/` and
point the `sounds.json` entries at them. The README or a comment next to `sounds.json` should say this. The shutter
and film-advance sounds are unchanged.

### Dead flash in use

When a shot is taken with the flash mode on (or auto deciding to fire) and the fitted flash has 0 charges, the player
sees an action-bar message: **"Flash is out of power"**. Today this is silent.

*Design call:* this is for handheld shots only, decided on the client where `ShotCapture` already decides whether the
flash fires. Tripod self-timer shots show no message, because the owner may be far away. The photo coming out without
flash is feedback enough.

### Wording (en_us)

- "Uses Glowstone Dust"
- "Opening exposes the film"
- "Flash is out of power"
- Existing keys that only the old text lines used are removed.

## Left to the builder

- Whether the scroll hook is a mixin on `AbstractContainerScreen` or a loader hook, per loader.
- The data component that stores the highlighted slot (bundle-style, on the stack) and its payload.
- Exact slot spacing and highlight drawing, matched to the bundle tooltip.
- How the count is drawn (vanilla's item-decoration path or drawn by hand).
- Updating `README.md`'s camera and flash sections, existing tests (`ItemsGameTest`, `FlashGameTest`, client game
  tests), and adding tests for the safe right-click rule and the reverse-direction clicks.
- Creative inventory: it handles clicks differently. Check that the clicks work there, and note any gap.
