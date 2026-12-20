# Cinematic camera design

The intro uses a client-side camera override applied after vanilla camera positioning. It has three distinct camera sections:

1. **Sky fall:** the camera descends from above the player while WASD smoothly steers the landing target. The real player remains still during this camera-only section.
2. **Landing shot:** at the landing cut, the target position is checked against nearby ground, fluid, and player-sized collision space. The player is placed at the selected safe position. The camera cuts to a detached third-person-style angle so the player's own skin is visible.
3. **Return swipe:** the detached camera moves back to the player's eye position and rotation. The local player model is hidden near the end of the move, then the original perspective and controls are restored.

In singleplayer, the selected landing is also synchronized to the integrated server and checked again there. On a remote multiplayer server, the mod is client-side only; the server remains authoritative and may correct or reject the landing position.

The normal gameplay fall shake is separate from the scripted camera. It is active only in first-person and scales with fall distance and downward speed.
