# First Awakening

A client-side cinematic first-entry sequence for **Minecraft Java 1.21.11 + Fabric**.

## Implemented

- Client-only first-world-entry trigger.
- Persistent per-world/server history: a completed intro is not replayed every time the player reopens that world or reconnects to the same server.
- Fade to black and a branded interstitial with the supplied grass-block artwork as a rotating loader emblem, plus a progress indicator.
- Camera movement begins underneath the fade/reveal, avoiding a stationary reveal followed by a sudden camera jump.
- Two full eye-blink transitions during the sky-fall sequence.
- Continuous falling-wind SFX starts exactly three seconds before the eyes-open reveal and stops at landing or cancellation.
- Four-direction steering during the fall: A/D moves left/right and W/S moves forward/backward, with smooth acceleration, gradual release/deceleration, and bounded travel.
- The selected steering offset determines the intended landing column. The client checks nearby ground columns, rejects liquids and surfaces without a collision shape, and verifies player-sized collision space before applying a landing position; if no clear nearby column is found, it keeps the current position rather than forcing the player into a block.
- A hard cut to a detached landing camera briefly shows the player's own skin, then smoothly swipes back to the player's first-person view, hiding the player model as the camera reaches the eye position.
- Separate, restrained first-person camera shake during ordinary gameplay falls, scaled by fall distance and downward speed.
- Ordinary movement input is suppressed while the sequence plays, while the four cinematic steering keys remain readable by the intro controller.
- The controller waits for the local player object before starting, including on slower joins.

## Important limitations

- The interstitial is rendered after the client world is attached. It does **not** replace Minecraft's true world-loading screen.
- The fall itself remains a cinematic camera path; the player is placed at the selected safe landing column at the landing cut rather than physically simulated falling through the world.
- In singleplayer, the selected landing is also synchronized to the integrated server and checked again there before the server moves the player. On remote multiplayer servers, the mod is still client-side only: the client sends its normal movement update, but the server remains authoritative and may correct or reject the landing adjustment. A server-side companion would be needed for guaranteed authoritative landing on remote servers.
- In-game testing is still required, especially with other client mods and multiplayer servers.

The local history file is stored at `config/firstawakening/seen-worlds.txt`. It contains stable IDs, not readable world names or server addresses.

## Build

Requires JDK 21 and Gradle:

```sh
gradle build
```

The distributable JAR is written to `build/libs/`.

## Target

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.1+
- Fabric API 0.141.7+1.21.11
- Java 21
