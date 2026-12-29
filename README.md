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
- Blender-authored mesh pipeline for the island, three tree variants, garage, planter and flower plant.
- Runtime mesh loader using `ServerStorage/GWR_Assets`.

## Open in Roblox Studio
This repository is a Rojo project. Install Rojo, then from this folder run:

```sh
rojo build -o GROW_WITH_RAIN.rbxlx
```

Open the generated `GROW_WITH_RAIN.rbxlx` in Roblox Studio.

For saving, publish the place to Roblox and enable **Game Settings → Security → Enable Studio Access to API Services**. DataStores do not work in an unpublished local place.

## Controls
Walk to a soil box and use its ProximityPrompt to plant or harvest. Use the HUD button to buy seeds.

## Custom art assets
Run `tools/blender/generate_gwr_assets.py` in Blender 3.6+ / 4.x, then follow [`ROBLOX_MESH_IMPORT.md`](ROBLOX_MESH_IMPORT.md) to import the seven FBX models into `ServerStorage/GWR_Assets`. The server script uses those meshes for the island, trees, garages, planters and planted flowers. The FBX files are not uploaded to Roblox automatically by Rojo.

## Prototype limitations
This is still an early playable slice. Full persistent plant records, complete mutation progression, offline growth, expanded biomes, and multiple plant species still need implementation and Studio testing.
