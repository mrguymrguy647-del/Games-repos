# Hollow Hours

A horror modpack for **Minecraft 1.20.1 + Forge**, built around a custom core mod written for it.

## The core mod (`mod/`)

- **The Hollow**: a tall black figure with glowing eyes. It watches from far away and only moves
  while you are not looking at it. Stare at it and it vanishes... usually. Get too close in the dark
  and it screams and runs at you. It will not follow you into bright light, and it cannot be killed.
- **Fear**: rises in the dark, at night, underground and when you are alone; falls in light, daylight
  and near friends. High fear means a heartbeat, darkness pulses, and more frequent scares.
- **Dread**: the world gets worse the longer you survive (ramps up over about 90 minutes of play).
- **Scares**: footsteps behind you, whispers, breathing, knocking on your door, doors creaking open,
  torches knocked off the walls, chest lids opening, someone mining nearby, fake chat and fake
  "joined the game" messages, and being woken up at night.
- All textures and sounds are generated from code by `tools/make_assets.py`.
- Settings: `config/hollowhours-common.toml` (intensity, light level, which scares are on).
- Commands (cheats on): `/hollow summon [watch|creep|chase|flash]`, `/hollow fear [value]`, `/hollow event <name>`.

## The pack (`pack/`)

`mods.json` lists the other mods. `build_pack.py` finds each one's newest Forge 1.20.1 file on
Modrinth, adds the libraries they need, and writes a `.mrpack`.

## Build and test

GitHub Actions (`.github/workflows/hollow-hours.yml`) compiles the mod, builds the pack, launches a
headless client and a dedicated server with every mod, and runs a self test of every scare.
Results go to the `hollow-hours-ci` branch.
