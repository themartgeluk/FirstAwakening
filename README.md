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
- In singleplayer, the selected steering offset determines the intended landing column. The client checks nearby ground columns, caps vertical displacement, rejects liquids and common hazardous blocks, and verifies player-sized collision space before applying a landing position; if no clear nearby column is found, it keeps the current position rather than forcing the player into a block.
- A detached landing camera holds on an empty establishing shot for five seconds, then reveals the player's own skin falling into frame before smoothly swiping back to first-person.
- Separate, restrained first-person camera shake during ordinary gameplay falls, scaled by fall distance and downward speed.
- Ordinary movement input is suppressed while the sequence plays, while the four cinematic steering keys remain readable by the intro controller.
- The controller activates its elevated camera as soon as the local player becomes available, so the ground-level player view is never shown during the opening fade. It cancels cleanly on death, damage (including absorption damage), burning, water/lava contact, vehicles, creative/spectator/flight state, or world/dimension loss.

## Client settings

The mod creates `config/firstawakening.properties` on first launch:

```properties
intro.enabled=true
fallShake.enabled=true
wind.volume=0.82
```

- Set `intro.enabled=false` to disable the first-entry sequence.
- Set `fallShake.enabled=false` to disable cinematic and gameplay fall shake.
- Set `wind.volume` to a value from `0.0` (silent) to `1.0` (full mod volume).
- Restart Minecraft after editing the file; settings are loaded at client startup.
- Hold Space for 0.5 seconds to skip the intro. WASD steers during the falling portion.

## Important limitations

- The custom loading interstitial covers the game view as soon as the client world is attached; Fabric HUD rendering cannot replace Minecraft's earlier bootstrap screen before a client world exists.
- The fall itself remains a cinematic camera path; in singleplayer, the player is placed at the selected safe landing column at the landing cut rather than physically simulated falling through the world.
- In singleplayer, the selected landing is synchronized to the integrated server and checked again before the server moves the player. On remote multiplayer servers, no client-side landing teleport is attempted: the landing camera uses the current server-approved player position. A server-side companion would be needed for steer-selected landing relocation on remote servers.
- In-game testing is still required, especially with other client mods and multiplayer servers.

World history is stored at `config/firstawakening/seen-worlds.txt` as salted identifiers. A random salt is stored in `config/firstawakening/history.salt`; this is not encryption against someone who can read both files. Local saves receive a small `firstawakening-world-id.txt` marker so their identity survives folder moves. Server aliases (for example, an IP and a hostname for the same server) are still treated as separate entries.

## Build

Requires JDK 21. The checked-in Gradle Wrapper downloads the pinned Gradle 9.2.1 distribution automatically. CI runs unit tests and the mod build:

```sh
./gradlew test build
```

On Windows, run `gradlew.bat test build`.

The distributable JAR is written to `build/libs/`.

## Target

- Minecraft Java Edition 1.21.11
- Fabric Loader 0.18.1+
- Fabric API 0.141.7+1.21.11
- Java 21
