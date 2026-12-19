# First Awakening

A client-side cinematic first-entry sequence for **Minecraft Java 1.21.11 + Fabric**.

## Current development status

This branch contains the Gradle/Fabric project setup, a one-shot world-entry lifecycle controller, and a HUD overlay for the fade to black, a simple custom interstitial with a progress bar, the reveal, and two eye blinks.

**Still not implemented:** replacing Minecraft's actual world-loading screen, the sky-fall camera/scene, limited steering, landing animation, and smooth return to the vanilla camera. The interstitial currently appears after the client world is attached; it does not replace the vanilla loading process. No real player movement is performed yet.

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

The intro is client-side and is intended not to replay on ordinary death/respawn.
