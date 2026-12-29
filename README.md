# GROW WITH RAIN

A Roblox garden simulator prototype built with Roblox Lua and Rojo.

## First playable slice
- Six personal garage plots, assigned to players.
- Six cardboard soil boxes per garage.
- Plant, grow, inspect and harvest a starter plant.
- Coins and seed inventory with a small seed shop.
- Shared server weather cycle: Sunny, Rain, Golden Rain and Rainbow Shower.
- Bright Future lighting and a compact HUD.
- Basic DataStore persistence for coins and seeds.

## Open in Roblox Studio
This repository is a Rojo project. Install Rojo, then from this folder run:

```sh
rojo build -o GROW_WITH_RAIN.rbxlx
```

Open the generated `GROW_WITH_RAIN.rbxlx` in Roblox Studio.

For saving, publish the place to Roblox and enable **Game Settings → Security → Enable Studio Access to API Services**. DataStores do not work in an unpublished local place.

## Controls
Walk to a soil box and use its ProximityPrompt to plant or harvest. Use the HUD button to buy seeds.

## Prototype note
Plant visuals currently use procedural Parts as clean placeholders. Custom meshes, multiple plant species, full mutation progression, offline growth, and expanded biomes are planned for later iterations.
