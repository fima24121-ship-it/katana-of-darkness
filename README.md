# KATANA OF DARKNESS

Dark anime-inspired katana combat for **Minecraft 1.18.2 / Fabric**.

## Requirements

- Minecraft 1.18.2
- Fabric Loader 0.14.25 or newer
- Fabric API for Minecraft 1.18.2
- Java 17

## Controls

| Input | Ability |
|---|---|
| Right-click with the katana | Three-stage melee combo |
| V | Void dash (up to 15 blocks, collision checked) |
| Z | Shadow Run (10 seconds, aerial mobility and spectral attack pulses) |
| G | Black Flame Life Siphon |
| Hold X for 3.5 seconds | Black Hole Ultimate |
| Hold C, then release | Charge cannon: 3 / 6 / 9 coins |
| R | Toss a 3D precision coin; hit it with a C cannon shot to launch it. Up to 10 successful interactions build a powerful final coin finisher (no terrain destruction) |

The cannon charge duration is measured by the server from a charge-start packet. The client cannot choose the 3/6/9-coin tier by sending an arbitrary tick count.

## Build

Windows:
```bat
gradlew.bat clean build --no-daemon
```

Linux/macOS:
```sh
chmod +x ./gradlew
./gradlew clean build --no-daemon
```

The distributable mod JAR is written to `build/libs/`. It contains compiled mod classes and all runtime resources (models, textures, language files and metadata). The build intentionally produces one runtime JAR only; source code remains in this repository and is not shipped as a separate `-sources.jar` that could be mistaken for the installable mod.

## Configuration

After first launch, edit `config/katana-of-darkness.json`. Configuration includes:

- Melee damage, range and cooldown
- Dash speed and cooldown
- Shadow Run duration, speed and cooldown
- Siphon radius, damage, healing fraction, duration and cooldown
- Black Hole radius, damage, duration, terrain radius and cooldown
- Coin damage, active projectile limit, cannon cooldown, charge thresholds, projectile speed and spread
- 3 / 6 / 9 coin multipliers, precision progression and final-shot multiplier
- Railgun terrain penetration limit and impact values
- Dash distance, combo knockback, black-hole freeze radius/duration and shockwave radius/damage
- Precision hit requirement and cooldown
- Optional terrain destruction (disabled by default)

## Technical notes

- Damage, cooldowns, movement abilities, coin simulation and ultimate effects are processed on the logical server.
- Client code handles key input, local weapon pose selection and packet transmission.
- Cannon charge timing is verified by the server.
- Projectiles are removed on collision or timeout.
- Terrain destruction is opt-in and additionally checks the player's block-modification permission.
- Core combat visuals use custom 3D render entities: coins, slash arcs, siphon beams, shadow afterimages, black-hole geometry, shockwaves and lightning. No external resource pack is required. Dash activation also creates an expanding multi-ring 3D wave and a forward slash.
- The katana uses a layered 21-part item model with a separate rear-mounted cannon, actual cubic chain links, dedicated first-/third-person transforms for both hands, and four distinct held-pose models. Model geometry is validated against Minecraft's 0–16 item coordinate space.
- The CI distribution check opens the built JAR and verifies metadata, item models, PNG textures, and all 14 custom entity/renderer classes are packaged in the runtime JAR.

This project is under active development. The current build is a functional implementation milestone; visual polish and in-game multiplayer verification are still ongoing.
