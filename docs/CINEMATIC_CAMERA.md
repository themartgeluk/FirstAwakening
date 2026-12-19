# Cinematic camera design

The intro uses a client-side camera override. The player's real entity is not teleported, so the sequence does not send artificial position changes to a multiplayer server. A/D steers the camera path only. Normal movement input is suppressed until the camera returns to the player.

The camera override is applied after vanilla camera positioning and is active only during the intro. The original perspective is restored when the sequence completes or the client disconnects.
