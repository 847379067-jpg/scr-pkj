# SCR-PKJ Community Fork

A community fork of the **SCR-PKJ** mod for **StarCraft: Remastered**, built on the open-source
[SC4J](https://github.com/fogofwarlabs/sc4j) engine.

This project adds quality-of-life, rally-point, build-queue, tooltip and client-side overlay
features. It is a fan project and is **not affiliated with or endorsed by Blizzard Entertainment
or Fog of War Labs**.

> **No game assets are included.** You need your own copy of StarCraft: Remastered and a compatible
> SC4J installation.

## Requirements

- Windows 10/11 x64
- StarCraft: Remastered **1.23.10.11269**
- SC4J **0.1.15** (Java 25 runtime)
- The `scr-pkj` base mod jar from SC4J (for building; see [docs/BUILDING.md](docs/BUILDING.md))

## Features

- Minimap/rally: mineral and gas rally, bunker entry, nearest-mineral refill
- Zerg dual rally: normal worker rally plus Shift+right-click army rally
- Zerg Nydus Canal rally entry
- `~` / `F1`: cycle idle workers, with real selection and voice response
- `F2`: select all owned army units (up to 48)
- Mouse-wheel zoom enabled by default
- Opening tips and selected-building rally lines
- Worker saturation display for the selected base
- Tooltips for all races' command buttons
- Weapon tooltips: attack speed, damage vs light/medium/heavy armor, green bonus values
- Armor tooltips: light/medium/heavy size label
- Addon auto-placement
- Targeted spells cast by only the first eligible caster
- Multi-worker build menu and build command
- Shift-held continuous building placement and an 8-slot build queue
- Persistent pale-green queue ghosts
- Siege Tank range circle: hover the Siege button for both ranges; sieged tanks always show
  a translucent dashed siege range
- Stasis Field / Lockdown remaining-time bars
- Zerg rally persistence through the save's extension block
- Client-local overlays: other players never receive these drawings

## Install

1. Install SC4J 0.1.15 and point it at your StarCraft: Remastered folder.
2. Put the built `scr-pkj.jar` into `<SC4J_INSTALL>\mods\`.
3. Start SC4J and select the `SCR-PKJ` mod.
4. To uninstall, close SC4J and remove/rename the jar.

Back up your saves before switching between mod versions. See [Known issues](docs/KNOWN_ISSUES.md).

## Build

See [docs/BUILDING.md](docs/BUILDING.md). The build starts from an SC4J base jar and applies the
sources in `src/main/java`, the two ASM patches (wheel zoom and multi-worker structure menu) and
the game-version constant patch.

## Multiplayer and replays

- All players must use the **same jar version**.
- Range circles, status bars, saturation numbers and queue ghosts are client-local and are not sent
  over the network.
- Building queue commands use a spare bit in the tile-X field. Replays containing queued builds may
  require this mod to play correctly.

## License

This project is released under the **Apache License 2.0**. See [LICENSE](LICENSE) and
[NOTICE](NOTICE). It is based on SC4J, also Apache 2.0, by Fog of War Labs.

Third-party build tools and attribution are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Publishing notes

The metadata in `meta/sc4j-mod.json` is set to:

- author: `WOW8_PLD`
- website: `https://github.com/847379067-jpg/scr-pkj`

If your repository URL differs, update the website field and rebuild. Do not commit game data,
maps, screenshots, account files, logs, keys or backups.
