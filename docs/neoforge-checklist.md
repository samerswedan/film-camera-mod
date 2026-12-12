# NeoForge checklist

Play this by hand in the NeoForge dev client before releasing the NeoForge jar. The automated tests already cover the
server side on NeoForge (the same server gametests as Fabric, plus a NeoForge-only one) and that every mixin applies (`:neoforge:runClientAudit`);
this covers what only a person at the screen can see. Fabric's client gametests check the same things on Fabric.

Start the game with `./gradlew :neoforge:runClient` and make a new creative world (cheats on). Press F2 for each
screenshot: it lands in `neoforge/run/screenshots/`. Copy it to `docs/previews/neoforge/` under the name given.

For the third-person check, open the world to LAN and start a second player with `./gradlew :neoforge:runClient2`
in another terminal, then join from Multiplayer.

Tick each line when it looks right; write down anything that doesn't, and how it differs from Fabric.

- [ ] **Creative tab.** Tools & Utilities ends with the camera, flash, tripod, B&W film, colour film, album and darkroom
  table, each once. → `creative-tab.png`
- [ ] **Config.** `neoforge/run/config/filmcamera.json` exists after the first start, with `shotsPerRoll`,
  `shotCooldownMillis`, `maxUploadsPerMinute`, `maxPhotoStorageMb`, `watchedPhotos`, `watchedMinMinutes`,
  `watchedMaxMinutes` and `watchedChestOneIn`, and `filmcamera-client.json` exists with `allowWatchedPictures`.
  (A file check; no screenshot.)
- [ ] **Raise the camera.** With film loaded, hold right-click: the camera comes up to the eye without the arm
  swinging, the hand disappears once the camera is at the eye, the hotbar, health, food and XP bar fade out, and
  the viewfinder shows. Let go and it comes down.
  → `viewfinder.png`
- [ ] **Focal length.** Scroll while raised: the view narrows from 18 mm to 55 mm and back in steps, the wooden barrel at
  the bottom of the ring turns, and the hotbar slot doesn't change. Lower and raise again: the focal length is kept.
  → `viewfinder-zoomed.png`
- [ ] **Shoot.** Click once while raised: one shutter sound, one shot (the roll's count drops by one), no arm swing.
  Hold the left button while raised and looking at a block: no mining, no swing, no second shot. Lower the camera
  and left-click a block: it mines as normal. After each shot the view gives a small nudge as the film winds on.
- [ ] **Shoot a roll.** Shoot to the end of a B&W roll and of a colour roll, then take each roll out.
- [ ] **Bath tints.** A water cauldron with sulfur turns dull yellow (B&W bath); with cinnabar added it turns
  reddish-orange (colour bath). → `bath-tints.png`
- [ ] **Develop.** Put each exposed roll in its bath: you get developed negatives of the right type. Print one
  frame of each and look at it closely: it shows only what was in the viewfinder square, with no hand, HUD,
  viewfinder frame or black blink in it.
  → `develop.png`
- [ ] **Darkroom screen.** Open the darkroom table with negatives and paper: the film strip shows the frames,
  clicking one selects it and puts a print in the result slot. → `darkroom-screen.png`
- [ ] **Print and shift-click.** Taking the print uses one paper; shift-clicking the result prints until the paper
  runs out, into the inventory.
- [ ] **Held print and photo view.** A print in hand shows the photo on worn paper, two-handed when the other hand is
  empty, like a map. Using it opens the full photo; the corner button saves
  it into `screenshots` and chat links to the file. → `held-print.png`, `photo-view.png`
- [ ] **Frame.** A print in an item frame (and a glow frame) shows the photo on its paper and turns with the frame.
  → `framed-photo.png`
- [ ] **Album in hand.** Using an album opens it; Add photo takes a print from the inventory, a caption can be typed,
  Remove gives the print back. → `album-hand.png`
- [ ] **Album on a lectern.** Put the album on a lectern and use it: the album opens read-only (not the book screen).
  Sneak-use with an empty hand takes it back. → `album-lectern.png`
- [ ] **Third person and another player.** From the second player, watch the first raise the camera: the first
  player holds the camera up to the eye. Photos the first player develops and frames show up for the second.
  → `third-person.png`
- [ ] **Flash.** Fit a flash, charge it with glowstone dust, press G to switch it On/Off (the viewfinder's lamp shows it).
  In a dark room, a shot with the flash on lights the room for a moment and comes out lit; the screen flashes white.
  → `flash.png`
- [ ] **Tripod.** Put a camera on a tripod: it shows on the head, aimed where you faced. Right-click to look through,
  aim, zoom and shoot; you can't walk; sneak to leave, and the camera stays turned where you left it. Start the
  self-timer with right-click from the view, stand in front: the photo shows you. → `tripod.png`, `tripod-view.png`
- [ ] **Photo commands.** `/filmcamera photos` reports the count and disk used; `/filmcamera photos clean` sets
  unused photos aside and `/filmcamera photos delete_unused` deletes them. (Chat check; no screenshot.)
- [ ] **Strange Photographs.** Set `watchedMinMinutes` and `watchedMaxMinutes` to 1 and `watchedChestOneIn` to 1, play a
  few minutes, then open a new structure chest: a yellowed, worn print of you turns up. → `watched.png`
- [ ] **Shaders (Oculus).** If Oculus works on this version, load a shader pack and take a photo and a self-timer
  photo: both come out lit like the screen, with no black or blank frames. Skip if Oculus isn't out yet.
- [ ] **Leaving.** Leave the world and join again: no errors in the log, photos still show.
