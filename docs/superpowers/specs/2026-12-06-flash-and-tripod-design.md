# Camera flash and tripod

Design, 2026-12-06. The user asked for two features after comparing the mod with Exposure: a flash and a tripod.

## The user's choices

- **Flash:** a flash unit is clicked onto the camera in the inventory, the way film is loaded.
- **Light:** a real burst of light in the world. For a moment the server puts an invisible light at the camera, and the photo is taken once the area is lit. The light fades with distance the way torch light does, and nearby players see it too.
- **Fuel:** the flash runs on glowstone dust.
- **Tripod:** you can look through a camera on a tripod, and there is a self-timer so the photographer can be in the photo. There is no remote shutter.

Not in this design: swappable lenses, a remote shutter, and flash sounds or particles.

## Flash

### Items and data

- **New item `filmcamera:flash`** ("Flash"), which stacks to 1.
  - It stores its charge in the component `filmcamera:flash_charge`, a number from 0 to 32.
  - Recipe: a glass pane on top; iron ingot, redstone lamp, iron ingot in the middle; an iron ingot in the bottom centre. (A redstone lamp rather than redstone dust, at the user's request.) A new flash has 0 charges.
  - Tooltip: `Charge: 12 / 32`.
- **Charging:** click glowstone dust onto a flash, or onto a camera with a flash on it, in the inventory, the way film is loaded.
  - Each dust gives 4 flashes.
  - Only as much dust as fits is used, so a full flash takes no more.
- **Camera component `filmcamera:flash`:** stores `{charges, mode}`. It is absent when no flash is fitted.
  - The mode is `off`, `auto` or `on`. A newly fitted flash starts on `auto`.
- **Fitting:** click a flash onto the camera. The flash item's charge moves into the camera.
- **Taking it off:** right-click the camera with an empty cursor.
  - The flash comes off **before** the film. Taking the flash off costs nothing. Taking the film out ends the roll.
  - The flash comes back as an item with its charge.
- **Camera tooltip** adds a line such as `Flash: Auto, 12 / 32`.

### Mode key

- A new key mapping, **Flash mode** (default `G`, in the Gameplay category), cycles off → auto → on while you hold a camera or look through a tripod.
- The client sends `FlashModePayload`. The server changes the camera's component, so the mode is saved with the item.
- An action-bar message confirms the new mode.

### When it fires

- `on`: every shot, as long as there is charge.
- `auto`: when the light at the camera is below 8. That is the same raw brightness test that lets mobs spawn in the dark, so it fires in caves and at night.
- A flash with no charge doesn't fire. The shot is taken as usual.

### The light burst

1. The client decides the flash should fire and sends `FlashPayload(tripod?)`.
2. The server checks the camera and its charge. It finds a spot for the light: the block at the camera's eye, or failing that the block in front of the lens. The spot must be air, or water (the light is then waterlogged).
   - If it places the light, it uses one charge and answers `FlashLitPayload(pos)`.
   - If it can't (no charge, or no free block), it answers `FlashLitPayload(empty)` and no charge is used.
3. The server removes the light **6 ticks** later, but only if it is still that light block. Any lights left when the server stops are removed then too.
4. The client waits until the light block shows in its own world, then 4 rendered frames and at least 80 ms so the chunk is redrawn with the new light. Then it takes the shot as usual.
   - If no answer comes within 1 s, or the light is already gone, it shoots straight away.
5. The shooter's screen flashes white instead of blinking black. Everyone nearby sees the area light up for 0.3 s.

The shutter sound still plays on the click. With the flash, the photo is taken a moment later: about one round trip to the server plus a few frames.

### Viewfinder

- Shows the flash state next to the focal length, for example `35mm  ⚡Auto 12`.
- With no flash fitted, nothing is shown.

## Tripod

### The block

- **New block `filmcamera:tripod`** with a block entity.
  - Recipe: an iron ingot at top centre, three sticks across the middle row, and a stick in each bottom corner.
  - Its model is three splayed spruce legs and a small iron head, built from vanilla textures, so the jar ships no Mojang pixels.
  - It is not a full block, is broken by hand or axe, and drops itself and any camera on it.
- **The block entity stores:**
  - the camera (one item stack);
  - its aim (yaw and pitch) and focal length;
  - the self-timer (ticks left and who started it).
  - It syncs to clients, and a block-entity renderer draws the camera's 3D model on the head, pointing where it aims.
- When placed, the tripod aims the way the player faces.

### Using it

| Action | Result |
|---|---|
| Use the tripod holding a camera, with no camera on it | The camera goes onto the tripod |
| Sneak and use with an empty hand | The camera comes back to your hand |
| Use it in any other case, while it holds a camera | Look through it |
| Use it while its timer runs | Cancels the timer |

### Looking through

- The server sends `TripodViewPayload(pos, yaw, pitch, focal)`. The client:
  - turns the player to the tripod's aim and sets the lens to its focal length;
  - raises the camera state, so the viewfinder, lens FOV, scroll-to-zoom and shutter all work as with a handheld camera.
- **The view** comes from the tripod's head: a mixin at the end of `Camera.alignWithEntity` moves the eye there and makes the camera detached, so your own body is drawn. The mouse aims the view.
- **Movement keys do nothing** while you look through (a mixin on `KeyboardInput.tick`).
- **Leaving:** sneak to leave. You also leave if you get more than 4 blocks away, or if the tripod or its camera goes.
- **Aim updates:** the client sends `TripodAimPayload(pos, yaw, pitch, focal)` every 4 ticks while the aim changes, and when you leave. Other players see the camera turn.
- **Controls:** left-click shoots, with the flash if the tripod's camera has one. Right-click starts the self-timer and takes you out of the view.

### Self-timer

- **10.7 seconds**, counted on the server by the block entity. (First designed as 10 s with a click each second; changed when the owner recorded their camera's mechanical self-timer, see the last section.)
  - It plays the recorded clockwork whirr once, as it starts; the shot comes as the whirr runs out. Stopping the timer cuts the whirr off.
  - Only one timer runs at a time.
- **When it ends, the server:**
  1. checks that the camera has film with room on the roll, and that whoever started the timer is online, in the same dimension and within 48 blocks. If not, it cancels the shot with an action-bar message to that player;
  2. decides on the flash itself, using the same `auto` test, and places the light at the block above the tripod;
  3. gives that player permission for one shot on this tripod for 5 s;
  4. sends them `TripodFirePayload(pos, yaw, pitch, focal, light?)`.
- **The client** takes that one frame from the tripod's head, with the tripod's aim and lens and the player's body drawn. The light handling is the same as for a handheld shot.
  - The rendered frame shows on the player's screen for one frame. It is covered by the white flash, or by the black blink.

### Shots on a tripod

- `ShotBeginPayload` gains an optional tripod position.
- The server writes the frame to the tripod's camera if:
  - the player is within 6 blocks of it (looking through), or
  - the player has the timer's permission for it.
- Otherwise it writes the frame to the camera in the player's hand, as now.
- For a tripod shot, the shutter and film-advance sounds play at the tripod.
- The cooldown, rate limit and roll checks are unchanged.

## Code layout

- **Pure logic, with unit tests:**
  - `filmcamera.flash.FlashCharge`: charging arithmetic and caps.
  - `filmcamera.flash.FlashMode`: cycling.
  - `filmcamera.flash.FlashDecision`: auto threshold.
  - `filmcamera.tripod.SelfTimer`: countdown and when to click.
- **Server:**
  - `filmcamera.flash.ServerFlash`: places and removes the lights and handles the payloads.
  - `filmcamera.block.TripodBlock` and `TripodBlockEntity`.
  - `filmcamera.tripod.TripodService`: payloads and shot permission.
  - `ServerShotHandler` resolves which camera a shot goes to.
- **Client:**
  - `client.camera.FlashShot`: waits for the light.
  - `client.tripod.TripodView`: look-through and capture-only state.
  - `client.tripod.TripodRenderer`.
  - Mixins `TripodCameraMixin` (`Camera`) and `TripodInputMixin` (`KeyboardInput`).
- **Platform:**
  - `ClientPlatform.keyMapping(...)` (Fabric `KeyMappingHelper`, NeoForge `RegisterKeyMappingsEvent`).
  - `ClientPlatform.blockEntityRenderer(...)` (Fabric `BlockEntityRendererRegistry`, NeoForge `EntityRenderersEvent.RegisterRenderers`).
- **Tests:**
  - Server gametests: fitting and removing the flash, charging, the light being placed and removed, the charge being used, mounting and dismounting the tripod, a tripod shot landing on the tripod's camera, and the shot permission.
  - Fabric client gametests: screenshots of a flash shot in a dark room, and of the tripod.

## Left to the builder

- The exact model shapes and the text layout in the viewfinder.

## Changes after the first playtest (2026-12-06)

The user played the first version and asked for these changes, keeping to the rule that everything should look and feel as if Mojang had added it.

- **Brighter flash that reaches further.** One light at the camera only lit about 7 blocks. The flash now puts full-strength lights along the lens's line of sight, one every 6 blocks up to 32 blocks, plus one in the free block in front of whatever the lens points at. The subject gets light level 15 wherever it is. One charge still pays for all of them. The lights stay 8 ticks, and the client waits until they all show before taking the shot.
- **Old-style bulb flash.**
  - The item icon is a flashgun from the box-camera era seen from the front: a round polished reflector with a clear bulb, on a short brass stand. The user picked it (option B) from mock-ups that also had a single flashbulb and a side view. It uses the camera's brass and vanilla iron's silver.
  - The 3D flash sits on top of the camera at the front left. A round reflector, made from two crossed boxes, stands on the box facing forward like the lens, with a bulb in its middle. A brass shoe behind it shows where it is fixed. The user found a side-mounted flash on a long handle odd.
  - The camera's viewfinder on top is 1 px long instead of 3, at the user's request (shortened in two steps). Its back stays where it was, so the raise animation still brings the eyepiece onto the crosshair.
  - A camera with a flash gets its own icon (`camera_flash.png`) and 3D model (`camera_shape_flash.json`), chosen through vanilla's `minecraft:has_component` condition on `filmcamera:flash`.
- **Film comes out first.** Right-click takes the roll out. The flash comes off only when no roll is in. This replaces the earlier ruling, because getting the film out is the common case.
- **First-person hold.** The camera is held level: no upward tilt, and turned 20° instead of 30°. It sits further forward so all of it is on screen. `RaisePose` and `RaisePoseTest` were updated to match.

## Tripod redesign and new sound events (2026-12-06)

- **Tripod look.** The user found the first tripod un-vanilla: thin 1.5 px legs at free angles, wearing textures borrowed from logs and blackstone. It is rebuilt the way vanilla builds its small blocks (brewing stand, lectern, lantern):
  - whole-pixel boxes;
  - three thin (1 px) legs, evenly spread 120° apart. Each is tilted 22.5° outward, then turned about the upright axis using 26.x's per-element x/y/z rotation; one-axis tilts alone left the feet in a squashed triangle. Their tops end flush with the collar's underside, so none shows through the brass;
  - a small brass collar matching the camera, and a dark iron head with a brass screw where the camera stands. The head is 4 × 4 px, the size of the camera's base, so the camera covers it;
  - one small texture of its own (`textures/block/tripod.png`).
  - Like the brewing stand, it now has a flat inventory icon (`textures/item/tripod.png`) instead of the 3D block. All of it comes from `tools/models/tripod_model.py`.
- **Sound events for the owner's recordings.**
  - `filmcamera:camera.timer` is the self-timer's click; the server raises its pitch near the end.
  - `filmcamera:camera.flash` plays at the camera when a flash fires.
  - Until the recordings exist, `sounds.json` points them at vanilla sounds by name (note block hi-hat, copper bulb toggle), so the jar ships no Mojang audio.

## The owner's recordings (2026-12-06)

- **Self-timer:** three runs of the owner's SLR's mechanical self-timer: the lever press, the clockwork whirr, and the shutter release.
  - Measured from press to release, the runs are 10.7 to 11.05 s. Each take is cut to exactly 10.7 s from the press, dropping the release, because the mod's own shutter plays when the photo is taken.
  - The self-timer is now 214 ticks (10.7 s) and plays one take once as it starts, so the shot comes as the whirr ends. Stopping the timer, or breaking the tripod, sends a stop-sound for `camera.timer` to players within 48 blocks.
  - The press is turned down so it peaks no louder than the shutter, and the whirr sits well under it (about -36 dB).
- **Flash:** one 60 s file with nine flashes, each a pop followed by a recharge whine of about two seconds. Each take is the pop plus 0.75 s of the whine, fading out over its last 0.35 s, levelled by the pop (peak -6 dB). Five clean takes are used. One take had a stray noise and was left out.
- **Kodak Brownie shutter:** five takes, added as `camera.shutter_brownie` next to the SLR shutter, for the owner to compare.
- **Processing:** all of these go through `tools/sounds/minecraftify.py`: the same clean-up and vanilla-style tone as the original takes, with options added for exact or capped lengths, levelling by peak, and turning down a loud start.
- **Bitcrushing:** the new takes (Brownie shutter, flash, timer) are rounded to 8 bits by `tools/sounds/bitcrush.py`, which gives them about the same grit as the owner's SLR shutter and film advance. Those two were crushed already, so they are left alone. Lowering the sample rate as well (to 16, 22 or 32 kHz) was measured and dropped, because it added far more grit than the SLR takes have. The uncrushed takes are kept in `tools/sounds/clean/`.

## Second round of sound and timer fixes (2026-12-06)

- **Flash:** each take keeps the whole recharge whine, about 3.2 s with a fade at the end. The user found 0.75 s too short.
- **Timer, the moment of the shot:** the camera's shutter now plays at the tripod as the timer runs out, for everyone near it. Before, it played only once the photo had uploaded, and the recorded release had been cut off the whirr. The user missed a sign that the photo was being taken.
- **Timer, no flicker:** the player's game drew the self-timer's frame from the tripod, so the screen showed the tripod's view for one frame. Right after that frame is copied for the photo, the game now draws the world again from the player's own eyes (`update`, `extract`, clear, `renderLevel`, the way vanilla's panorama screenshots draw several views in one frame). That frame shows no blink or view nudge either. `FlashAndTripodClientGameTest` saves the frame that reaches the screen, through a test-only probe, to check this.
- **Timer, no winding on:** nobody is at the camera, so a self-timer shot plays no film-advance sound. The server knows a shot is the timer's by the player's permission for that tripod. When looking through a tripod, the advance at the tripod is played for everyone but the shooter, whose game plays it.
- **Comparison camera:** `filmcamera:brownie_camera` is the camera with `camera.shutter_brownie` (`CameraItem` takes a shutter sound). It is in the creative tab with no recipe, until the user picks a shutter.

## Third round of sound fixes (2026-12-06)

- **The flash cut out:** 8-bit crushing rounds anything quieter than about -42 dB down to silence, and the recharge whine sat at about -45 dB. So about half of it came out silent. Quiet sounds are now crushed at 10 bits.
- **The flash sounded too modern:** a recharge whine belongs to an electronic flash. The flash is now an old flashbulb, built by `tools/sounds/build_sounds.py`: the trigger click from the owner's flash recording, then the "pff" of the foil burning (filtered noise swelling in 6 ms and dying over about 150 ms) with sparse crackle, and on two of the five takes the faint tink of the hot glass. Each take is 0.22 to 0.32 s.
- **A Brownie winding sound:** the owner prefers the Brownie's shutter, but the film advance is an SLR lever, and their Brownie winds badly. `build_sounds.py` makes a Brownie-style winding knob from the lever clicks of the Brownie shutter takes: two twists of 5 to 7 soft ratchet ticks, 70 to 110 ms apart, with a pause between twists and a faint rub, about 1.4 s. Cameras now carry their own film-advance sound as well as their shutter. The comparison camera (renamed "Film Camera (Brownie Sounds)") uses both Brownie sounds.
- **Your own body when looking through:** the view from a tripod was always marked "detached", which drew the player's body standing where they were. Now only the self-timer's frame is detached, so the player appears in timer photos but not in their own view through the tripod. The client gametest turns the tripod to face the player and looks through it.

## Multiplayer (2026-12-06)

- **One viewer at a time.** The server keeps the player looking through each tripod (by dimension and position), and a player looks through one tripod at a time.
  - Anyone else who right-clicks it gets "Someone is already looking through this tripod".
  - Only the viewer may aim it, shoot through it, change its flash or start its timer.
  - The viewer is let go when the client sends `TripodLeavePayload` (sneaking away or starting the timer), when they log out, and, checked every 10 ticks, when they move more than 6 blocks away, change dimension, or the tripod loses its camera.
  - The client sends the timer request before leaving, so the server still counts it as the viewer when the request arrives.
- **Not changed:** anyone may still take the camera off a tripod or stop its timer, as with vanilla item frames and armor stands. The user chose this.
- **Tests.**
  - Server gametests cover a second player being refused, then allowed once the first steps away or walks off.
  - `TripodMultiplayerClientGameTest` runs a real client on a dedicated server: right-click a camera onto the tripod, right-click to look through, turn to aim (the server's aim follows), shoot, sneak away (the server lets go), then a self-timer shot at night with the flash. The photo shows the player lit by the flash.

## The owner's Brownie winding recordings (2026-12-06)

- Five takes of the owner's Brownie's winding knob replace the knob that was built from shutter clicks. They take 0.3 to 0.8 s once trimmed, are levelled to the SLR film advance's peak (-9 dB), and are crushed at 10 bits: at 8 bits, up to 42 % of a take came out silent. `build_sounds.py` now builds only the flash.

## The self-timer frame glitch, fixed properly (2026-12-06)

- **Cause.** `GameRenderer.render` sets the shaders' global settings, including the camera position the world is drawn relative to, once at the start of the frame. The earlier fix drew the self-timer's frame on screen and then redrew the player's view over it. That redraw ran with the global settings still at the tripod, so for one frame the world showed shifted: the glitch the user saw. The test's probe of that frame didn't show it.
- **Fix.** Nothing from the tripod is drawn on screen any more. After the player's own view is drawn in the normal frame:
  1. the tripod's pose is set, and the camera and snapshot are recomputed;
  2. the global settings are set for the tripod (through `GlobalSettingsAccessor`);
  3. the world is drawn into an off-screen `TimerTarget`. While it is drawn, `GameRenderer.mainRenderTarget()` and the sky's stored target are redirected to it (`TimerTargetMixin`, `TimerSkyMixin`);
  4. the photo is read back from it;
  5. the camera, snapshot and global settings are put back for the rest of the frame.
- **Tried and dropped:** drawing after the frame was presented (hooked on `FrontendGpuSurface.present`; `runTick`'s body is wrapped by another mod, so no injector can reach inside it). The image came out wrong for the same global-settings reason.
- **Tests.** The client gametests count frames meant for the screen that were drawn from a tripod, which must stay 0, and check the photo is the tripod's view with the player in it, both in singleplayer and on a dedicated server.

