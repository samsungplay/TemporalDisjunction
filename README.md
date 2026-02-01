# Temporal Disjunction

Manipulate time in localized regions of your world — speed it up, slow it down, pause it, or even rewind it.

- Modrinth: https://modrinth.com/mod/temporaldisjunction
- CurseForge: https://www.curseforge.com/minecraft/mc-mods/temporal-disjunction

## What This Mod Adds

- **Disjunction Fields**: configurable 3D regions where time flows at a different rate (including negative multipliers for rewind).
- **Temporal Disjunction Unit (block)**: a redstone-controlled device for creating and managing fields in-world.
- **MTDU (item)**: a portable way to create a field centered on the player (use it from your off-hand).
- **Progression items**: Temporal Ore/Block and crafting ingredients like Temporal Fragments/Ingots/Essence.
- **Enchantment-based upgrades**: expand field size and widen allowed time multipliers (see in-game enchantment names).
- **Temporal insulation**: options intended to protect entities/items from rewind-side effects.

## Quick Start (In-Game)

1. Obtain a **Temporal Disjunction Unit** (block) or **MTDU** (item).
2. Configure a **time multiplier** (e.g. `0.5` for slower time, `2.0` for faster time, negative values for rewind fields).
3. Define the field bounds (size/offset), then power the block with redstone (or toggle MTDU in your off-hand).
4. Step into the field and watch the timeline diverge.

## Requirements

- Minecraft `1.21.7`
- Fabric Loader (see `src/main/resources/fabric.mod.json`)
- Fabric API

## Development

- Java `21`
- Build: `./gradlew build`
- Run client: `./gradlew runClient`

## License

See `LICENSE`.
