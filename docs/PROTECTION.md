# Protection implementation and limitations

This is a development alpha, not an exploit-proof mod. The test suite samples specific paths on 1.21.1. Permission definitions do not imply enforcement of every gameplay path.

## Implemented source paths

| Mechanic | Implementation |
|---|---|
| Physical claims | Server-side placement event, faction eligibility, 1 claim/chunk, single or 25-chunk atomic footprint, dimension-aware ownership, exact shared anchor position |
| Claim removal | Anchor state replacement callback, deferred validation after world update; `/f unclaim` removes loaded anchor explicitly |
| Player block place/break | NeoForge place/break events including multi-placement validation; explicit claim.create/remove authority |
| Generic destruction | Level.destroyBlock mixin; actorless and fake-player destruction controlled by universal automation.break; claim anchors protected from automation |
| Right click | Door, trapdoor, gate, button, lever, bed, inventory, ComputerCraft namespace, machine and generic block interaction classification |
| Wrenches/buckets/TNT ignition | Additional contextual item checks (registry path and vanilla item classes) |
| Entity access | Player entity interaction, direct attacks and item pickup/drop are unrestricted by faction permissions |
| Block tools/farmland | Tool modification and universal farmland trample events |
| Container menus | Block-backed slots and tracked block-opened menus; conservative insertion/extraction checks, including complex clicks |
| Vanilla pistons | Claim anchors immovable; affected source and destination chunks must allow environment.piston |
| Vanilla hoppers | Both endpoints must allow environment.hopper for block hopper transfer |
| Fluids | Both endpoints must allow environment.fluid for vanilla flow and fluid placement events |
| Explosions | Server SI for claimed targets, vanilla resistance unchanged. See [raids](INTEGRITY.md). |
| Fire | Universal target checks in vanilla fire spread and burn-out methods |
| Mob griefing | Vanilla mob position check, target-aware living destruction event and generic destroy hook |
| CC:Tweaked turtles | Optional 1.122.0 command-dispatch hook checks source/target universal turtle nodes and actual fake-player block events, without owner lookup |
| Create anchor movement | `create:non_movable` data tag included; behavior against installed Create version not tested |

Claims use dimension and packed chunk indexes. SI records exist only at damaged positions. Permission policies resolve per target. Faction save snapshots are written asynchronously on the periodic path.

## Remaining limitations / extension points

- **Create Aeronautics / Sable** — Project plot positions for territorial checks. Check assembled blocks and transformed landing positions. Test nested contraptions, splitting and third-party movement against the exact server build.
- **Create Big Cannons / TaCZ** — See [SI coverage and limitations](INTEGRITY.md) for damage and projectile behavior.
- **Automation** — Turtle commands, drill destruction and deployer activation are gated. Custom upgrades, inventories, pipes, trains, remote peripherals and custom direct writes need separate tests.
- **Menus:** some complex menu operations require both permissions; custom mod menus, remote menus, special packets, double chests across boundaries and previously untracked inventories need verification. Do not treat `container.insert`/`extract` as universal security boundaries yet.
- **Environment:** Vanilla fire and selected mob paths have hooks, but lightning/lava ignition, tree growth, falling-block, enderman boundary cases, wither, mob AI, projectile/entity damage, pressure-plate and redstone protection are not comprehensive. Use server gamerules/configs as needed until these paths are integrated. Disabling fire tick is a sensible temporary mitigation for an explosives-focused server.
- **Administrative authority:** rank and permission modification is owner-only to prevent escalation. `rank.*` and `permission.modify` are present as reserved nodes for future delegation. Faction color is used for faction chat and map display; tags remain metadata.
- **No vehicle management, economy, wars, alliances, diplomacy, faction homes or teleport commands.** Foreign faction and foreign rank subjects are only access-control constructs.
- **No automated migration:** KubeJS faction data and old block registry entries must be migrated separately. Test in a fresh world.
- **Crash recovery:** the JSON and Minecraft chunks are not transactionally synchronized. Missing anchors remain protected until repaired; no automatic full-world scanning. A claim block created by `/setblock` without a matching record is inert (admin repair only repairs existing records). A copied/moved anchor can be inert or lose its claim; integration required.

## Permission catalog

Territorial categories: `block` (break, place, modify), `container` (open, insert, extract), `access` (door, trapdoor, gate, button, lever, bed, pressure_plate), `machine` (use, configure, assemble, disassemble, wrench), `computer` (use, program, peripheral), `transport` (operate, configure, dock), `fluid` (place, pickup), `explosive` (place, ignite).

Some names are reserved in the resolver but have no complete enforcement hook, including access.pressure_plate, machine.assemble/disassemble, computer.program/peripheral, transport.*, waystone.*. Entity and item nodes have been removed. `explosive.ignite` covers direct vanilla ignition-item interaction, not all indirect redstone mechanisms. Actorless environmental/automation rules are independent of player permissions. See below. These limitations are intentional disclosures, not guarantees.

Administrative catalog: `faction` (rename, configure), `member` (invite, kick, ban), `rank` (create, delete, modify, assign), `permission` (view, modify), `claim` (create, remove, configure), `group` (create, delete, modify), `location` (view, create, delete, modify), `communication` (announce, motd), `log` (view).

## Universal settings

The default for environment.tnt is allow; all other universal nodes default deny. These are evaluated without a player or rank, including for faction owners and operators. Most-specific scope wins. Wildcards are supported for setting rules. The former global creeper/boundary switches are no longer consulted. Old per-player automation and turtle rules remain in persisted data but no longer control those actions; reconfigure as universal policies.

- turtle.enter/dig/place/interact/transfer: vanilla CC:Tweaked command paths. Except movement, the origin and target are checked. Turtles can never mine physical anchors. Placement can also require turtle.interact for interactive blocks. Remote peripherals, custom turtle upgrades, direct writes  are not secured by this hook.
- automation.break/place/transfer/interact: generic actorless/fake-player hooks, not a full capability firewall.
- environment.tnt/creeper: affected blocks of exact vanilla TNT entities (including TNT minecarts) and creepers. Not an entity-damage toggle.
- environment.fire/fluid/piston/hopper/mob_griefing/farmland: vanilla hooks listed above, with the documented limitations. The default deny for hopper, piston and fluid operations applies even within owned chunks; explicitly opt in for industrial areas.
- outside.assemble, outside.disassemble and outside.unknown_explosion govern unattributed movement and unclassified blasts. Defaults deny.

See [testing](TESTING.md) for runtime coverage.

Baseline permissions are materialized for Everyone (territorial nodes), Members (territorial and administrative nodes), and faction Universal mechanics. One-time migration fills missing values without overwriting explicit allow/deny; custom roles and territories inherit on unset. This does not add enforcement hooks for previously reserved or partially integrated nodes.

### Player-specific rules and scope precedence

An applicable explicit chunk rule wins over any group rule; an applicable group rule wins over all global role, individual and faction rules. Unset falls through to the next scope. Within one scope, higher priority wins, then specificity, then deny on a tie. Owner bypass, operator bypass and faction-only administrative restrictions are unchanged. Universal mechanics retain their existing nearest-scope inheritance.

Individual player rules are territorial only. Offline reservations match the first subsequent login using that username (case-insensitive), then bind to that login's UUID. No account lookup or guessed offline UUID is used. A previously bound rule stays with its UUID after a rename. If a reservation collides with an existing UUID entry, the existing entry wins and the reservation is removed. Use an authenticated online-mode server to protect identity; offline-mode usernames are not independently verified.
