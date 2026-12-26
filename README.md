# Echo Debug (Meteor addon, Minecraft 1.21.11)

Status: NOT compiled against Minecraft or Meteor, and never run in game.
Only `Heuristics.java` is compiled and tested.

## Build
JDK 21, then `./gradlew build` (Windows: `gradlew.bat build`).
Put `build/libs/echo-debug-0.1.0.jar` in `mods` next to Meteor. The module is under Render.

## What scores a chunk (at or below max-y, default 0)
- light: block light with no source that explains it (e.g. a torch whose block was swapped out)
- deepslate: sideways deepslate
- blocks: crafting tables, hoppers, redstone and so on
- storage: chests, barrels, shulkers, hoppers

## Limits
It only reads what the server sends. If the anti-cheat withholds chunk sections or rewrites
light data, there is nothing to find. Not tested against DeepslateAC or any other anti-ESP.
Mineshafts, trial chambers and other structures can trigger false hits.
