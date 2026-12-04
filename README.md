# Titan Mod

Admin-only giant VR avatars for Minecraft **1.21.11 Fabric**, integrated with **Vivecraft 1.21.11-1.3.15**.

## Current implementation

- Fabric 1.21.11 project scaffold and GitHub Actions build workflow.
- Vivecraft server API adapter reads world-space head, off-hand and main-hand positions.
- JSON configuration is created at `config/titan-mod.json`.
- OP-only commands: `/titan reload`, `/titan enable`, `/titan scale`, `/titan headscale`, `/titan handscale`, `/titan radius`, `/titan force`, `/titan threshold`, `/titan breakblocks`, `/titan launchplayers`, `/titan protectblockentities`.
- Server-side hand movement detection with independent left/right cooldowns.
- Client mixins extend Vivecraft's VR player model: the head and hat are scaled to 3x, and the two separate controller-tracked arm model parts are scaled to 1.35x.
- Configurable player knockback and spherical block-breaking radius.
- Unbreakable blocks, world-border checks and block entities are filtered by default.

## Important status note

This is still an early development build. The client now modifies Vivecraft's VR player model to enlarge the head and scale its separate arm model parts. The arms use Vivecraft's own controller-pose rendering; the split-arm model must be selected by Vivecraft. The current client defaults are fixed at 3.0x head and 1.35x arms; server commands are not yet synchronized to those client-side values. Build run #36 compiled and uploaded the JAR, but the mod has not yet been tested in-game.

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
