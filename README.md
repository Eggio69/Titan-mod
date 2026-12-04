# Titan Mod

Admin-only giant VR avatars for Minecraft **1.21.11 Fabric**, integrated with **Vivecraft 1.21.11-1.3.15**.

## Current implementation

- Fabric 1.21.11 project scaffold and GitHub Actions build workflow.
- Vivecraft server API adapter reads world-space head, off-hand and main-hand positions.
- JSON configuration is created at `config/titan-mod.json`.
- OP-only commands: `/titan reload`, `/titan enable`, `/titan scale`, `/titan headscale`, `/titan handscale`, `/titan radius`, `/titan force`, `/titan threshold`, `/titan breakblocks`, `/titan launchplayers`, `/titan protectblockentities`.
- Server-side hand movement detection with independent left/right cooldowns.
- Client mixins enlarge the head and both separate controller-tracked arm model parts.
- A VR hand-touch gesture opens a control screen: touch the left palm with the right hand while holding the right-hand interact trigger.
- The menu offers avatar-size controls and four selectable hand abilities: shockwave, pull, burst and slam.
- Configurable player knockback and spherical block-breaking radius.
- Unbreakable blocks, world-border checks and block entities are filtered by default.

## Important status note

This is still an early development build. The hand-touch menu and selectable abilities have been added to the source, but this latest revision has not yet been confirmed by CI or tested in-game. The split-arm model must be selected by Vivecraft. The menu sends OP commands to the server; server permissions remain authoritative. Client-side size preview is local to the client.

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

The CI workflow runs the same build on pushes and pull requests. Successful runs upload the JAR as the `titan-mod-1.21.11-fabric` artifact for 14 days. Build run [#36](https://github.com/Eggio69/Titan-mod/actions/runs/47314643634) contains the first client-model mixin build.

## Architecture

Rendering is intended to be client-side. Permissions, impact calculations, and block changes are server-authoritative. Vivecraft must be present on the server and clients using Titan's VR features.
