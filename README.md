# Titan Mod

Admin-only giant VR avatars for Minecraft **1.21.11 Fabric**, designed to integrate with **Vivecraft**.

## Planned features

- Giant avatar for an authorized VR administrator.
- Large head (default target: 3 blocks) and **two independently tracked hands**.
- Hand impacts can launch players with configurable knockback.
- Block impacts can break blocks in a configurable radius, subject to server permissions and protection checks.
- Configurable avatar scale, block radius, and impact strength.
- Non-admin players do not receive titan abilities.

## Development status

**Scaffold only — gameplay features are not implemented yet.** This repository currently contains the initial Fabric project structure. Vivecraft pose acquisition, network synchronization, rendering, and server-authoritative interactions still need implementation.

The Vivecraft 1.21.11 JAR was inspected for its API package/class names. Before wiring it in, the exact method signatures and dependency coordinates must be verified against the matching Vivecraft source/API. This avoids shipping guessed method calls.

## Build

- JDK 21
- Gradle 8.14 or a compatible wrapper

Run `gradle build` from the project directory after Gradle is installed.

## Architecture

Rendering is client-side. Permissions, knockback, and block changes must be validated and executed server-side. The client must never decide which blocks can be broken or how much force is applied.
