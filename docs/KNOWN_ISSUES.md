# Known issues and compatibility

## Versions

- Tested with **SC4J 0.1.15** and **StarCraft: Remastered 1.23.10.11269**.
- Other SC4J or game builds may fail at class load or when a patched method is called.
- The mod jar is a set of replacements for SC4J classes, not a normal API plugin. Upgrade with care
  and keep a backup of the working jar and runtime.

## Reflection and private fields

Some features use reflection into SC4J internals:

- `LocalSelection.submitSelection`
- `WorldInterface.Responses.respondToSelection`
- `CommandInput.console`
- placement/command fields

These are not stable APIs. SC4J updates can break them with `NoSuchMethodException`,
`IllegalAccessException` or `VerifyError`.

## Saves

- Zerg army rally points and the worker mineral flag are stored in the save **extension block**
  with a `PKJR` magic/version header.
- Saves without that header are read as before; the data is skipped.
- Vanilla SC4J and other mods do not understand this data.
- Old saves created before this feature have no persisted rally data.
- Back up saves before testing a new build.

## Replays and multiplayer

- All players need the same jar version.
- Queued building commands use a spare bit of the tile-X field. Replays containing queued builds
  may not play correctly without this mod.
- Some command-queue behavior depends on the server-side patched classes, not client-only state.

## Limits and behavior

- `F2` selects at most 48 army units (the game selection cap); excess units are not selected.
- The selection limit means F2 cannot select an unlimited army; this is intentional.
- Stasis/Lockdown bars are shown only for your units or enemies currently visible to you.
- Range circles, saturation numbers, status bars and queue ghosts are client-local.
- Tooltip damage is theoretical raw damage by size, before the target's armor; attack speed is
  derived from weapon cooldown frames at 24 fps.
- UI text is currently hard-coded Chinese; no localization system yet.
- No settings UI yet; some hotkeys, colors, cooldowns and overlays are compiled constants.
- The mod writes debug lines such as `PKJ ...` to the SC4J log. They are useful for bug reports but
  can be noisy.

## Not included

No StarCraft: Remastered assets, maps, sounds, campaign data, CD keys or account data are included.
You must own and install the game.
