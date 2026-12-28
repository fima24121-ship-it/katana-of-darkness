# KATANA OF DARKNESS

A dark anime-inspired katana combat mod for **Minecraft 1.18.2 / Fabric**.

## Requirements
- Minecraft 1.18.2
- Fabric Loader 0.14.25 or newer
- Fabric API for Minecraft 1.18.2
- Java 17

## Controls
| Key | Ability |
|---|---|
| Right-click with the katana | Three-stage melee combo |
| V | Void dash in the look direction |
| Z | Shadow Run (10 seconds) |
| G | Black Flame Life Siphon |
| Hold X for 3.5 seconds | Black Hole Ultimate |
| Hold F, then release | Charge coin cannon: 3 / 6 / 9 coins |
| R | Precision coin; successful hits build toward a final railgun shot |

## Build
Windows: `gradlew.bat clean build --no-daemon`

Linux/macOS: `chmod +x ./gradlew && ./gradlew clean build --no-daemon`

The distributable JAR is written to `build/libs/`.

## Configuration
After first launch, edit `config/katana-of-darkness.json`. Values include melee damage/range, ability cooldowns, dash speed, siphon radius/damage, black-hole radius/damage and terrain-destruction toggle. Terrain destruction is disabled by default.

## Implementation notes
Combat decisions and projectile simulation run on the logical server. Client code is limited to key input and packet sending. The project is under active development; visual polish, final animation work, sounds and additional effects are still being expanded.
