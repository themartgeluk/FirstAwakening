# First Awakening

A client-side cinematic first-entry sequence for **Minecraft Java 1.21.11 + Fabric**.

## Implemented

- Client-only first-world-entry trigger.
- Persistent per-world/server history: a completed intro is not replayed every time the player reopens that world or reconnects to the same server.
- Fade to black and a branded interstitial with an animated loading glyph and progress indicator.
- Fade back into the world.
- Two full eye-blink transitions.
- Camera-only sky-fall shot beginning as the eyes open and continuing through both blinks.
- Limited left/right camera steering during the fall (A/D by default).
- Brief landing impact pulse and smooth camera transition back to the player's real first-person view.
- Ordinary movement input is suppressed while the sequence plays.
- The actual player entity is not teleported or moved by the cinematic; this avoids client/server position desynchronization in multiplayer.

## Important limitations

- The interstitial is rendered after the client world is attached. It does **not** replace Minecraft's true world-loading screen.
- The fall is a cinematic camera path, not physical player flight. The player remains at the server-authoritative spawn position.
- A custom player-body landing animation using the player's skin is not implemented yet.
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
