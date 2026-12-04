# Titan Mod

Admin-only giant VR gameplay for Minecraft **1.21.11 Fabric**. The server gameplay module is designed to run without requiring Titan on every player's client. Vivecraft is an optional integration and is required only for the VR player whose tracked poses drive the titan.

## Installation model

### Singleplayer (including Vivecraft VR)

Install Titan Mod in the same `mods` folder as Fabric API. Start Minecraft 1.21.11 with Fabric; for VR testing, also launch through the compatible Vivecraft profile. Titan has both Fabric main and client entrypoints, so its server gameplay code runs on the integrated singleplayer server while the client entrypoint handles local VR input and visuals. The singleplayer host has operator permissions by default, so the default Titan permission level 2 allows testing commands and abilities. Without Vivecraft running, the mod can load in singleplayer, but tracked-hand abilities remain inactive.

### Dedicated server
Install:
- Fabric Loader for Minecraft 1.21.11
- Fabric API
- Titan Mod

Install Vivecraft's server-side integration if VR pose support is required. Titan no longer declares Vivecraft as a mandatory Fabric dependency: without its server API the mod loads safely, but VR-driven features remain inactive.

### Players without Titan installed
Ordinary players do not need Titan installed to join. They receive normal Minecraft server-side effects such as knockback, block changes and vanilla particles.

### Optional client installation
A player who installs Titan on the client gets the local Titan menu, onboarding and Vivecraft avatar scaling. Client classes resolve Vivecraft reflectively and safely stay inactive if Vivecraft is absent.

**Custom client-only 3D effects are a separate optional visual layer and are not yet implemented in this build.** Until that layer is added, all players see the same server-spawned vanilla particles.

## Architecture note

The giant head and controller-tracked hands remain client-rendered model parts. Clients that want these custom models install Titan; other players can still join without the client mod. Client-side smoothing/interpolation is required for fluid visual motion and is handled by the local renderer rather than by forcing every server tick to become a model animation.

## Current implementation

- Server-authoritative permissions, impact calculations, grab/throw logic and block changes.
- Optional reflective Vivecraft server API adapter: absence or API linkage failure returns no VR pose instead of crashing server startup.
- OP-only commands: `/titan reload`, `/titan enable`, `/titan scale`, `/titan headscale`, `/titan handscale`, `/titan radius`, `/titan force`, `/titan threshold`, `/titan ability`, `/titan breakblocks`, `/titan launchplayers`, `/titan protectblockentities`.
- Independent left/right hand trajectory detection and cooldowns.
- Hammer requires a raised/active wind-up followed by a fast downward swing; faster swings increase impact strength.
- Default player state is normal: Titan abilities are disabled until the player activates a Titan mode from the hand-gesture menu.
- Classic Titan mode: grab, move and throw nearby players, or punch them.
- Sukuna Titan mode: Cleave, Dismantle, Spiderweb and World Cut gesture attacks.
- The VR menu opens and closes by bringing the controller hands together and pressing either controller trigger. Vivecraft presents the normal Minecraft screen as a floating VR panel; its standard buttons can be selected with the controller pointer.
- Additional server ability IDs: shockwave, pull, burst, slam, repulse, drill, quake and crush.
- Configurable player knockback and spherical block-breaking radius.
- Unbreakable blocks, world-border checks and block entities are filtered by default.
- Bounded vanilla particle trails, emitted only when a technique is launched.
- Optional client menu, first-run tutorial and avatar model mixins.
- Vivecraft is listed as suggested, not required, in Fabric metadata.

## PICO 4 Ultra

Titan does not poll Pico-specific hardware buttons. Vivecraft exposes controller actions; the PC VR runtime must first make the Pico controllers available to Vivecraft. The Titan menu gesture reads Vivecraft's Attack or Use trigger action and does not depend on the separate VR Interact action. Selecting panel buttons still uses Vivecraft's GUI pointer/click input.

This is not a standalone Pico headset build. Minecraft Java runs on a PC with Vivecraft.

## Safety and compatibility status

The server core no longer directly links Vivecraft classes in its pose adapter, and the client integration resolves Vivecraft at runtime. This substantially reduces missing-dependency class-loading failures, but it does not prove compatibility with every Vivecraft build or every other mod. Test on a staging server before production use.

## Build

- JDK 21
- Gradle 9.2.1
- Minecraft 1.21.11 / Fabric
- Fabric Loom 1.14.7

```bash
gradle build --stacktrace
```


### Sniper scope and player aura (new client options)
- The Titan menu includes a local player-aura toggle. It only changes rendering on the player who enabled it.
- When the sniper is selected, the Vivecraft `Sprint` action toggles a narrower FOV. On PICO 4 Ultra, bind `Sprint` to a convenient thumbstick click in Vivecraft/SteamVR controller bindings.
- This is currently a zoom toggle, not smooth analog zoom. Dedicated voxel weapon models and a reticle overlay are still pending.


### VR transition crash troubleshooting
Titan's Vivecraft renderer mixins are enabled as soft-targeted optional mixins (`@Pseudo`, string targets, `require=0`) for the custom head and separate hands. They do not directly link Vivecraft classes. The latest user log shows the VR main-menu crash is instead triggered by Debugify's `scaleNearClipDistance` injection: it dereferences the local player while Vivecraft is rendering the menu room, where no player exists. Temporarily remove/disable Debugify and retest VR; do not remove Titan's head/hand mixins for this test. If the crash remains, provide a fresh `latest.log` and crash report.
