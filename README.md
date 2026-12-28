# KATANA OF DARKNESS

A clean Fabric mod implementation for Minecraft 1.18.2 / Java 17.

## Build

Use JDK 17 and run `./gradlew clean build --no-daemon`.

## Controls

- Right-click with the Katana: melee strike (server-authoritative hit calculation).
- `V`: Void Dash.
- `Z`: Shadow Run.
- `G`: Black Flame Life Siphon.
- `X`: Black Hole Ultimate.

## Current implementation stage

This repository is being built in verified stages. The first source drop establishes the Fabric project, item registration, client/server networking, central configuration and server-side combat runtime. The full model, custom render/animation pipeline, coin/cannon projectiles, charged shots, precision coin, ultimate charge choreography, custom audio and VFX assets are not yet complete. No gameplay or build success is claimed until CI runs.

## Configuration

On first launch the mod writes `config/katana-of-darkness.json`. Damage, ranges, durations and cooldowns can be tuned there.
