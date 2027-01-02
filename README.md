# BruzFactions 0.2.1-alpha — source release

Native NeoForge factions, physical chunk claims and industrial logistics for Minecraft **1.21.1**, **NeoForge 21.1.268**, **Java 21**. No KubeJS runtime dependency, no formal warfare/diplomacy, no economy or vehicle-management subsystem. A native command-backed faction management UI includes a territory atlas; the local text map respects private-by-default claim visibility.

**Development alpha.** See [Structural integrity](docs/INTEGRITY.md) for raid balance, migration and compatibility limits. Run the dedicated server checklist before opening a competitive world.

## Build and install

1. Use JDK 21. The repository includes the Gradle 8.10 wrapper.
2. Run `bash gradlew clean build` (Windows `gradlew.bat clean build`). The first run downloads the toolchain dependencies.
3. Use `build/libs/bruzfactions-0.2.1-alpha.jar`. Only build with `-PraidTests` on a disposable GameTest instance.
4. Alternatively download the verified installable JAR ZIP from the latest successful [GitHub Actions build](https://github.com/bruz-dev/BruzFactions/actions/workflows/verify.yml) on `master`, extract the JAR and check its supplied SHA-256. Remove previous BruzFactions JARs (especially `bruzfactions-0.2.0-alpha.jar`) from the instance's `mods` folder. The new filename and the `BruzFactions 0.2.1-alpha using native SI raid adapters` startup log prove the new version is loaded. Fully restart Minecraft for singleplayer; for multiplayer use the same JAR on the server and every client (custom registered block/item). First test on a new disposable world with NeoForge alone, then with your entire pack. Never put the ZIP in the mods directory.
5. Keep KubeJS for recipes and progression, but **disable the old faction commands, faction event handlers, faction data startup script and old claim block registration** on both server and clients. The old block ID is `kubejs:claimblock`; the new one is `bruzfactions:claimblock`. These are not automatically remapped. Back up the existing world and KubeJS directory before changing registrations. Existing faction data and old claim blocks require an explicit migration; no migration is supplied. For a new server this is not an issue.

Official references used to check target API signatures and build layout: [NeoForge 1.21.1 ModDevGradle MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle), [NeoForge 1.21.1 Javadocs](https://lexxie.dev/neoforge/1.21.1/), [Minecraft 1.21.1 mappings](https://mappings.dev/1.21.1/). The source project is independently written; the claim-block texture is reused from the supplied KubeJS project.

## Quick start

```
/f create Ironworks
/f settings recruitment invite
/f invite Steve
/f rank create engineer
/f rank assign Steve engineer
/f perm set faction rank engineer claim.create allow
/f perm set faction rank engineer "machine.*" allow
```

Steve must first have joined the server and then accept with `/f join Ironworks`. Place a Claim Block to claim its entire chunk. The first faction owner can do so immediately; ordinary members need `claim.create` granted. Craft it with 4 iron ingots, 4 redstone dust and 1 emerald, or test with `/give @s bruzfactions:claimblock`. Destroying the actual anchor through an eligible explosion removes the claim after world updates settle (next tick). Authorized users may also remove it directly or use `/f unclaim here` (loaded anchor only). The item is recoverable when normally mined with a pickaxe. A Large Claim Block (`bruzfactions:large_claimblock`) has no built-in crafting recipe; obtain it through a configured acquisition route or operator command. It claims 25 chunks in a centered 5×5 square, with atomic overlap and capacity validation. Its shared anchor releases all 25 chunks when removed.

## Configuration and data

The world directory contains `bruzfactions/config.json` (claimLimit, default 128, range 0–100000), `bruzfactions/integrity.json` (SI rules) and `bruzfactions/state.json` (factions). Use `/fa reload` for JSON configuration, `/reload` for datapack tags. A faction-specific override uses `/fa faction limit <faction> <amount>` with -1 to reset. Back up the entire world, including dimension data. SI uses separate dimension SavedData files.

Faction metadata storage is a world-local atomic JSON snapshot, loaded once and indexed in memory. It is intentionally NOT Minecraft SavedData to allow independent validation, backups and straightforward inspection. Writes are dirty-state batched (every 200 ticks, overworld save and orderly shutdown). The world and JSON snapshots are not a single crash-atomic transaction: if a crash creates mismatches, `/fa claim validate` reports loaded missing anchors; repair explicitly. Always back up both world and metadata together. Restore only permits metadata backups with identical anchor locations; it cannot restore physical blocks.

`/fa bypass on` is opt-in for a level-2+ operator, not automatic. `/fa validate` checks the model and loaded anchor consistency. `/fa backup` makes a state snapshot; `/fa restore <filename>` requires confirmation. Backups are not world backups.

## Project layout

- `core/State.java` — Java-only faction, rank, group, claim, location and rule model; indexed lookups and permission evaluation.
- `Store.java` — atomic persistence, configuration, metadata backup and restore.
- `FactionCommands.java` — Brigadier registration, contextual arguments, command handlers, confirmation checks, administration.
- `BruzFactions.java` — registries, server lifecycle, central authorization and claim anchor.
- `Protection.java` — NeoForge events, physical claiming, colored faction chat and menu context.
- `mixin/` — SI contacts and movement checks, hopper, fluid, fire, destruction, menu and optional CC:Tweaked 1.122.0 turtle hooks.
- `src/main/resources` — original claim texture, native block/item models, recipe, loot table, tool/contraption tags, mod metadata.
- `src/test` — offline Java-only tests.

Read `docs/GUI.md`, `docs/COMMANDS.md`, `docs/PROTECTION.md`, `docs/TESTING.md` before deployment.

New factions seed explicit Everyone denies for territorial actions except waystone.use and waystone.arrive, and Members allows for all territorial nodes plus location.view. Existing faction rule sets are preserved; entity and item permission nodes are removed from all scopes. Waystone permissions are modeled but a dedicated Waystones integration is not implemented in this revision.

Scaling: claim ownership is indexed by faction; membership and names update incrementally, and physical footprint operations inspect at most 25 chunks. Real-player permission checks use a bounded per-tick cache, invalidated on every mutation. Periodic saves serialize on the server thread, then write immutable compact JSON on one dedicated worker with no accumulating queue. World saves, backups, restores and shutdown wait for prior writes. Existing GUI snapshot limits remain. The standalone regression suite includes a 600-player / 15,000-chunk fixture; actual modpack load testing is still required.

Individual permissions are available under Members. Offline usernames bind to the actual UUID on first subsequent login; no player membership or prior server visit is required. Explicit territorial precedence is claim > group > global, irrespective of numeric priority. Global individual entries are owner-managed and do not grant faction administration.
