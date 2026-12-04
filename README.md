# Titan Mod

Admin-only giant VR avatars for Minecraft **1.21.11 Fabric**, integrated with **Vivecraft 1.21.11-1.3.15**.

## Current implementation

- Fabric 1.21.11 project scaffold and GitHub Actions build workflow.
- Vivecraft server API adapter reads world-space head, off-hand and main-hand positions.
- JSON server configuration at `config/titan-mod.json`; client preferences at `config/titan-client.properties`.
- OP-only commands: `/titan reload`, `/titan enable`, `/titan scale`, `/titan headscale`, `/titan handscale`, `/titan radius`, `/titan force`, `/titan threshold`, `/titan ability`, `/titan breakblocks`, `/titan launchplayers`, `/titan protectblockentities`.
- Server-side hand trajectory detection with independent left/right cooldowns and direction-based technique triggers.
- Per-player Classic/Sukuna mode and per-player ability selection.
- Client mixins enlarge the head and both separate controller-tracked hand model parts.
- Hand geometry keeps Vivecraft's normal player-skin texture and UV mapping.
- A VR hand-touch gesture opens a control screen: touch the left palm with the right hand while holding the right-hand VR Interact action.
- The menu switches between Classic mode (grab/throw or punch with a controller trigger) and Sukuna mode (gesture-based techniques: Cleave, Dismantle, Spiderweb and World Cut).
- Gesture attacks now emit a capped, short-lived vanilla-particle slash trail: up to 18 bright trail points, sparse impact sparks, one sweep cue and a small cloud puff. No custom shader, texture atlas, per-frame mesh or permanent particle emitter is used.
- Visual particles are spawned only when an attack is launched; the count is bounded per attack to keep the effect inexpensive.
- First-time VR onboarding explains the hand gesture and menu. Hints can be disabled or re-enabled and reopened from the Titan menu.
- Controller input is read through Vivecraft's named VR Interact action rather than a hard-coded Pico button. This is the intended route for Pico 4 Ultra controllers when the PC-VR streaming/runtime exposes them to Vivecraft/SteamVR; users may need to map VR Interact to a convenient physical button in Vivecraft/SteamVR bindings.
- Configurable player knockback and spherical block-breaking radius; pull/repulse/crush avoid block damage, while drill focuses block breaking into a one-block radius.
- Unbreakable blocks, world-border checks and block entities are filtered by default.

## Pico 4 Ultra compatibility notes

Titan does not directly poll Pico-specific hardware buttons. Vivecraft provides an action-based input layer, and Titan listens to `vivecraft.key.vrinteract`. For Pico 4 Ultra used with a PC, the headset/controllers must first be visible to the PC VR runtime used by the installed Vivecraft build. If the controller profile does not bind VR Interact, open Vivecraft/SteamVR controller bindings and assign that action to a controller button. The exact streaming/runtime path depends on the user's Pico PC connection software and setup.

This is not a standalone Pico headset build; Titan is a Fabric mod for Minecraft Java on a PC with Vivecraft.

## Important status note

This is an early development build. Source changes need CI confirmation and in-game Vivecraft testing. The split-arm model must be selected by Vivecraft. A successful Gradle build does not prove controller mappings or visual behavior in the headset.

## Documents

- [Mod concept](MOD_CONCEPT.md)
- [Development log](DEVELOPMENT_LOG.md)
- [Example configuration](docs/titan-mod.example.json)

## Build environment

- JDK 21
- Gradle 9.2.1
- Fabric Loom 1.14.7 remapping plugin
- Minecraft 1.21.11 / Yarn mappings
- Fabric Loader and Fabric API versions are pinned in `gradle.properties`

Run:

```bash
gradle build --stacktrace
```

The CI workflow runs the same build on pushes and pull requests. Successful runs upload the JAR as the `titan-mod-1.21.11-fabric` artifact for 14 days.

## Architecture

Avatar rendering and onboarding are client-side. Permissions, impact calculations, and block changes are server-authoritative. Slash particles use Minecraft’s built-in particle renderer and a fixed per-attack budget. Vivecraft must be present on the server and clients using Titan's VR features.
