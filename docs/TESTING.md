# Release validation checklist

## Automated checks

- `bash scripts/test-core.sh` runs the Java 21 core suite, including a 100,000-position expiry fixture.
- `bash gradlew build` compiles against the optional APIs and runs the core suite.
- `bash gradlew -PraidTests runGameTestServer` runs a disposable game server under build/raidServer. Use a clean build directory for the standalone fixture. Run `bash scripts/check-raid-apis.sh` first for the pinned raid mods. This downloads third-party JARs for testing only.
- Check the server log for a nonzero test count and successful completion. Client rendering, multiplayer, long-lived worlds and the full mod list need separate testing.

## Required before multiplayer use

1. Build with `gradle clean build`; verify `coreTest` runs, review compiler and Mixin diagnostics. Run a dedicated dev server and two clients. Verify registry, recipe, model, loot table and commands load without errors.
2. Confirm `/f` aliases, every syntax in COMMANDS.md (particularly `/f perm copy` with each scope/subject combination), tab completion, quoted wildcards and coordinate references, console admin commands and offline players. Test `/fa` denied to ordinary users. Test confirmation expiration, position changes, logout, and changed targets.
3. Create two factions, invite/join/leave, owner transfer, member ranks, bans, private recruitment; test same-priority deny, exact/wildcard precedence, group/claim overrides, foreign rank rename, administrative rule rejection, lower-rank kick restrictions and owner-only rank/permission writes.
4. Place claim blocks in positive/negative coordinates and each dimension. Confirm same chunk cannot contain two active anchors. Validate claim limits, ordinary member claim.create denial, placement cancellation/rollback, normal anchor breaking and exact-coordinate deletion. Unclaim loaded vs unloaded chunks. Verify restart, save, backups, invalid JSON fail-closed, and simulated world/metadata mismatch recovery. Check `/fa claim repair` and transfer. Test physical block duplication and world edit behavior separately.
5. Use two players and a control build to compare vanilla TNT craters in claimed and unclaimed terrain, identical block materials, explosion distances and settings. Verify one debit per position and blast, even on obsidian. Replace a damaged block and verify remaining HP in Jade and chat. Verify cooldown, healing and save/restart with chunks unloaded. Test block/anchor destruction, multiple explosions in one tick, chain reactions, creepers, blast drops and rollback. Ensure claim release occurs after the anchor is destroyed. Check obsidian, bedrock and modded blocks for balance.
6. Test doors, levers, buttons, chests, double chests on chunk boundaries, crafting tables, buckets, tools, hoppers, menu shift-click/hotbar swapping/dragging, permission changes while a screen remains open, pistons, fire, fluids, mobs and direct destruction. Verify denied clicks do not duplicate/delete inventory.
7. Add the exact Create 6.0.10, Sable 2.0.7, Aeronautics 1.3.3, Create Big Cannons 5.11.7, CC:Tweaked 1.122.0 and TACZ 1.2.0-hotfix2 installations. Test every relevant assembly, drilling, contraption, projectile and remote transfer path. **Add explicit compatibility hooks for any bypass before public deployment.**
8. Load test with spark: ordinary TPS/MSPT, claims at scale, physics vehicles, busy factories, menus, command spam, concurrent explosions, periodic disk writes. Compare a baseline without BruzFactions. Verify there are no extra chunk tickets and no material tick regression.
9. Only after all checks pass should this become a candidate for a public competitive factions SMP.

- Large Claim Block: verify 25 chunks at positive and negative coordinates, world-border rejection, overlap rejection with no partial claims, claim-limit rejection, save/restart, admin repair/transfer and single-drop removal from both center and peripheral chunk commands. Bulk removal must deduplicate shared anchors. Verify recipe, texture and Create immovability.

- Scale: run `scripts/test-core.sh` (Java 21) for the deterministic 600-player / 15,000-chunk fixture, incremental indexes, transfer/removal and permission migration. Measure server MSPT, heap, native journal and atlas response latency and autosave latency under representative 100–300 player activity for several hours; test write failures, backup/restore and shutdown with a save in flight. No production performance guarantee is inferred from the standalone fixture.

- Individual rules: add a never-seen username, save/restart, verify the rule is not applied to unrelated UUIDs, join with that name, verify binding and priority, rename, revoke, reject malformed names and admin nodes, test collision with existing UUID entry. Test scope precedence with claim priority 0, group priority 100, and global individual priority 100; unset must fall through. Confirm GUI search, priority editing and removal.

For the broader server fixture run `python3 scripts/extended-fixture.py` after the basic fixture download, then launch the same GameTest command. The extension verifies each downloaded JAR against the pinned digest. Missing optional artifacts produce warnings. Use the loaded mod list in the job log to determine coverage. Third-party mods may log errors about missing optional loot, recipes or physics properties. Inspect those separately from SI assertions. Neither fixture includes production scripts, live faction data or client rendering.

On NeoForge 21.1, the test launcher reflects over other mods' test signatures before filtering namespaces. Optional test classes such as Hearth & Harvest's CaskBlockEntity may be missing. The raidTests-only discovery filter limits annotation scanning to BruzFactions tests. It is excluded from normal builds. The PR workflow adds the extended fixture to the focused push checks.
