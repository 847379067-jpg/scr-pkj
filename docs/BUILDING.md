# Building

The public repository contains only **modified/new sources**, not a copy of SC4J. Build against an
SC4J base jar of the same line (tested with SC4J 0.1.15 and game build 1.23.10.11269).

## Prerequisites

- JDK 25 (`javac` and `jar` on `PATH`, or pass `-Jdk`)
- ASM 9.11.1 (`asm-9.11.1.jar`) for the two bytecode patches
- SC4J base jar (the unmodified `scr-pkj.jar` shipped with SC4J)
- SC4J `runtime/lib` directory for engine classes

## Build

```powershell
.\tools\build.ps1 `
  -BaseJar "C:\path\to\scr-pkj-base.jar" `
  -RuntimeLib "C:\path\to\SC4J\runtime\lib" `
  -AsmJar "C:\path\to\asm-9.11.1.jar" `
  -Jdk "C:\path\to\jdk-25" `
  -OutDir "dist" `
  -StripMetaImages
```

Output: `dist\scr-pkj.jar`.

What the script does:

1. Compiles every file under `src/main/java` against the base jar and runtime libraries.
2. Compiles `tools/asm-src/PatchWheelZoom.java` and `PatchStructureMenu.java` and runs them against
   the base `GameClientState` and `ButtonConditionEvaluator` classes.
3. Replaces the game-version constant in `ScrMod.class` using `tools/patch-version.py`.
4. Adds `src/main/resources` (the `ScrGameExtension` service file) and `meta/sc4j-mod.json`.
5. Updates a copy of the base jar; it does not modify the base jar.
6. `-StripMetaImages` removes the SC4J banner/icon from the release jar. Without it, those upstream
   images remain in the jar; confirm their license before redistributing.

`CommandInput` and `WorldInterface` already contain the addon/queue edits in the source tree. The
files `PatchAddonAutoPlace.java` and `PatchWorldInterfaceQueue.java` are kept for reference; the
build script does **not** apply them twice.

## Version constant

The script accepts:

```powershell
-FromVersion 1.23.10.13515 -ToVersion 1.23.10.11269
```

If your base jar already matches the target build, the patch is a no-op.

## Checking the jar

```powershell
Get-FileHash .\dist\scr-pkj.jar -Algorithm SHA256
```

Expected startup log lines:

```text
PkjIdleWorkerPlugin - PKJ IDLE WORKER: plugin created
PkjIdleWorkerPlugin - PKJ IDLE WORKER: startup tips shown
```

Test:

1. Clean SC4J install with no other mods.
2. Start, enter a game, confirm the plugin log.
3. Test rally, queue, tooltip, F2, tank range and status bar.
4. Save/load and confirm Zerg rally persistence.
5. Remove the jar and confirm official SC4J still starts.

## Source layout

- `src/main/java` — patched SC4J classes and new helper classes, by package.
- `src/main/resources/META-INF/services` — plugin registration.
- `tools/asm-src` — ASM patchers.
- `meta/sc4j-mod.json` — mod metadata; replace author/website placeholders.
- `docs/PATCHES.md` — detailed feature-to-class map and porting notes.

The sources were reconstructed from the current mod jar with Vineflower 1.12.0, then checked to
compile. They are derivative works of SC4J (Apache 2.0); retain the license and notices.

## Porting to a new SC4J/game version

Do not copy old `.class` files over a new jar. Decompile the new version's corresponding classes,
re-apply the changes described in `docs/PATCHES.md`, and recompile. The reflection-based helpers are
the most likely to break.
