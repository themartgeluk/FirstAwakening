# Manual test checklist

Run this checklist in a clean Minecraft 1.21.11 Fabric instance after the CI build succeeds.

- Create a new single-player world and confirm the intro starts once.
- Confirm the loader interstitial is displayed after the world is ready.
- Confirm the view descends while the two eye blinks play.
- Hold A and D separately and confirm only the camera shifts sideways.
- Confirm WASD movement and jumping do not move the player during the intro.
- Confirm the camera returns to the exact player eye position and normal view.
- Die and respawn; confirm the intro does not replay.
- Join and leave a multiplayer server; confirm no player teleport or server movement occurs.
- Disconnect during the intro; confirm the previous camera perspective is restored.
