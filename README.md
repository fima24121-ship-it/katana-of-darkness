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
| R | Precision coin; successful hits build toward a final railgun shot |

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
- Particle effects are bounded and use vanilla particle assets; no external resource pack is required.
- The CI distribution check opens the built JAR and verifies that the mod metadata, item models and PNG textures are actually packaged inside it.

This project is under active development. The current build is a functional implementation milestone; visual polish and in-game multiplayer verification are still ongoing.
