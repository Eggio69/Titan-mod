# Titan Mod

Admin-only giant VR avatars for Minecraft **1.21.11 Fabric**, integrated with **Vivecraft 1.21.11-1.3.15**.

## Current implementation

- Fabric 1.21.11 project scaffold and GitHub Actions build workflow.
- Vivecraft server API adapter reads world-space head, off-hand and main-hand positions.
- JSON configuration is created at `config/titan-mod.json`.
- OP-only commands: `/titan reload`, `/titan enable`, `/titan scale`, `/titan headscale`, `/titan handscale`, `/titan radius`, `/titan force`, `/titan threshold`, `/titan ability`, `/titan breakblocks`, `/titan launchplayers`, `/titan protectblockentities`.
- Server-side hand movement detection with independent left/right cooldowns.
- Client mixins enlarge the head and both separate controller-tracked hand model parts.
- Hand geometry keeps Vivecraft's normal player-skin texture and UV mapping: skin hand/arm colors come from the skin loaded by Minecraft, rather than a hard-coded white material.
- No SkinMC account lookup is required. Online skins use the profile texture Minecraft has loaded; custom/offline launcher skins work when that launcher exposes them to the client. If no custom texture is supplied, Minecraft's normal default player skin is used.
- A VR hand-touch gesture opens a control screen: touch the left palm with the right hand while holding the right-hand interact trigger.
- The menu offers avatar-size controls and four selectable hand abilities: shockwave, pull, burst and slam. The selected ability is marked with a pointer in the menu.
- Configurable player knockback and spherical block-breaking radius.
- Unbreakable blocks, world-border checks and block entities are filtered by default.

## Important status note

This is an early development build. Menu selection and local selected-ability indication are implemented in source; the server command remains authoritative and requires OP permission. The skin-color approach deliberately reuses Minecraft/Vivecraft's player skin rendering instead of downloading skins from a third-party service. The latest source revision still needs CI confirmation and in-game Vivecraft testing. The split-arm model must be selected by Vivecraft.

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

Rendering is client-side. Permissions, impact calculations, and block changes are server-authoritative. Vivecraft must be present on the server and clients using Titan's VR features.
