# Third-party notices

## SC4J

This project is based on **SC4J** by Fog of War Labs.

- Project: https://github.com/fogofwarlabs/sc4j
- License: Apache License 2.0
- The `LICENSE` and `NOTICE` files in this repository are retained from the SC4J distribution.
- The sources under `src/main/java` are modified/reconstructed SC4J classes plus new helper classes.
  Changes are described in `docs/PATCHES.md`; the project is not the original SC4J.

SC4J is not affiliated with or endorsed by Blizzard Entertainment. StarCraft is a trademark of
Blizzard Entertainment, Inc.

## Build tools

The public source references the following tools; they are not distributed in this repository:

- **Vineflower 1.12.0** — decompiler used to reconstruct class sources. Apache License 2.0.
  https://github.com/Vineflower/vineflower
- **ASM 9.11.1** — bytecode patching library. BSD 3-Clause.
  https://asm.ow2.io/
- **JDK 25** — build/runtime toolchain. GPLv2 with Classpath Exception.

## Game assets

No StarCraft: Remastered game data, maps, art, audio, campaign files or other Blizzard assets are
included. Users must own and install the game. SC4J and this mod load the user's installation at
runtime.

## Blizzard

StarCraft and StarCraft: Remastered are trademarks or registered trademarks of Blizzard
Entertainment, Inc. This is an unofficial fan project. It is not approved, endorsed or sponsored by
Blizzard Entertainment.
