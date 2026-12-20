# First Awakening

A client-side cinematic first-entry sequence for **Minecraft Java 1.21.11 + Fabric**.

## Implemented

- Client-only first-world-entry trigger.
- Persistent per-world/server history: a completed intro is not replayed every time the player reopens that world or reconnects to the same server.
- Fade to black and a branded interstitial with the supplied grass-block artwork as a rotating loader emblem, plus a progress indicator.
- Camera movement begins underneath the fade/reveal, avoiding a stationary reveal followed by a sudden camera jump.
- Two full eye-blink transitions during the camera-only sky-fall shot.
- A fully scripted cinematic camera remains first-person throughout the intro; the landing shot uses a controlled camera push, impact shake, and smooth recovery instead of a third-person player view.
- Separate, restrained first-person camera shake during ordinary gameplay falls, scaled by fall distance and downward speed.
- The supplied falling-wind SFX starts exactly three seconds before the eyes-open reveal, loops as one continuous sound instance throughout the fall, and stops at landing or when the intro is cancelled.
- Limited left/right camera steering during the fall (A/D by default).
- Brief landing impact pulse and smooth camera transition back to the player's real first-person view.
- Ordinary movement input is suppressed while the sequence plays.
- The controller waits for the local player object before starting, including on slower joins.
- The actual player entity is not teleported or moved by the cinematic; this avoids client/server position desynchronization in multiplayer.

## Important limitations

- The interstitial is rendered after the client world is attached. It does **not** replace Minecraft's true world-loading screen.
- The fall is a cinematic camera path, not physical player flight. The player remains at the server-authoritative spawn position.
- A dedicated third-person player-body landing shot using the player's skin is not implemented yet.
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
