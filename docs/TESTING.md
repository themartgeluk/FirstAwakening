# Manual test checklist

Run this checklist in a clean Minecraft 1.21.11 Fabric instance after the CI build succeeds.

## Singleplayer

- Create a new single-player world and confirm the intro starts once.
- Confirm the loader interstitial appears after the world is ready.
- Confirm the camera begins its descent underneath the fade/reveal.
- Confirm the wind loop starts three seconds before the eyes-open moment and plays continuously through the fall.
- Confirm both eye blinks play at the intended points.
- Hold A, D, W, and S separately; confirm each moves the cinematic landing target in the matching direction relative to the player's original facing.
- Release each key and confirm steering decelerates smoothly rather than continuing to drift at full speed.
- Confirm ordinary walking, jumping, and sneaking remain locked during the sequence.
- Confirm the chosen landing position is on a clear, non-liquid collision surface.
- Confirm the integrated server and client agree on the final player position.
- Confirm the landing cut shows the player's own skin from the detached cinematic camera.
- Confirm the landing impact has a brief, restrained camera response.
- Confirm the camera smoothly swipes back into first-person and hides the player model before gameplay resumes.
- Confirm movement and the player's original perspective are restored.
- Die and respawn; confirm the intro does not replay.
- Reopen the same world; confirm the intro does not replay.

## Multiplayer

- Join a remote server and confirm the cinematic still runs without breaking the connection.
- Confirm the server remains authoritative over the final position; a server may correct or reject a client-side landing adjustment.
- Confirm normal gameplay and controls are restored after the sequence.
- Confirm leaving during the intro stops the wind loop and restores the previous perspective.

## Compatibility

- Test with Iris/Sodium and other camera or HUD mods enabled.
- Test window resizing while the loader is visible.
- Test low frame rates and a delayed player join.
- Check the log for mixin or sound errors.
