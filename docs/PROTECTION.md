# Protection implementation and limitations

This is a development alpha, not an exploit-proof mod. All Minecraft/NeoForge hooks below are written against 1.21.1 mappings but remain unverified at runtime. Permission definitions do not imply enforcement of every gameplay path.

## Implemented source paths

| Mechanic | Implementation |
|---|---|
| Physical claims | Server-side placement event, faction eligibility, 1 claim/chunk, full dimension-aware ownership, exact anchor position |
| Claim removal | Anchor state replacement callback, deferred validation after world update; `/f unclaim` removes loaded anchor explicitly |
| Player block place/break | NeoForge place/break events including multi-placement validation; explicit claim.create/remove authority |
| Generic destruction | Level.destroyBlock mixin; actorless destruction denied in claims, except explicit authorized unclaim path |
| Right click | Door, trapdoor, gate, button, lever, bed, inventory, ComputerCraft namespace, machine and generic block interaction classification |
| Wrenches/buckets/TNT ignition | Additional contextual item checks (registry path and vanilla item classes) |
| Entity access | Direct entity interaction and non-player melee damage events; PvP not controlled |
| Block tools/farmland | Tool modification and trample events |
| Container menus | Block-backed slots and tracked block-opened menus; conservative insertion/extraction checks, including complex clicks |
| Vanilla pistons | Claim blocks immovable, cross-owner moves denied, claimed destruction denied |
| Vanilla hoppers | Boundary transfer checks for block hoppers |
| Fluids | Vanilla flow spread check and fluid placement event across ownership boundaries |
| Explosions | Redirect calculator resistance result during vanilla ray propagation; configurable multiplier; creeper affected-block filtering |
| Create anchor movement | `create:non_movable` data tag included; behavior against installed Create version not tested |

Explosion scaling is not per-block persistent HP and introduces no scanning of a claim's blocks. Claim lookup is dimension map -> packed chunk key. The permission resolver searches only applicable subjects and at most three scopes. No forced chunk loads, no global per-tick claim scans. Management operations can enumerate faction claims and perform index rebuilds. Snapshot writes are synchronous and batched; large state sizes should be profiled with spark. No cached decision invalidation complexity in this alpha: decisions are resolved from current state on each protected operation.

## Remaining limitations / extension points

- **Create Aeronautics / Sable:** no direct sublevel ownership or coordinate-transform integration. World-coordinate protection is not reliable for moving sublevels. Assembly/disassembly may bypass events. The Create immovable tag is not a Sable guarantee. Do not advertise this as Sable-compatible protection yet.
- **Create Big Cannons / TACZ:** only explosions that execute vanilla `Explosion.explode` receive the multiplier. Projectile penetration, custom explosion engines and direct block writes are not intercepted. Verify actual installed versions and build explicit compatibility adapters before public raiding.
- **ComputerCraft / Create automation:** fake-player and generic destruction calls are covered when they emit the relevant event or method. Direct writes, drills, deployers, remote peripherals, networked inventory capabilities, trains, contraptions, pipes and machine interfaces can bypass these hooks. Cross-owner vanilla hopper checks are not a universal item capability firewall.
- **Menus:** some complex menu operations require both permissions; custom mod menus, remote menus, special packets, double chests across boundaries and previously untracked inventories need verification. Do not treat `container.insert`/`extract` as universal security boundaries yet.
- **Environment:** no complete fire, tree growth, falling-block, wither, mob AI, projectile/entity damage, pressure-plate or redstone protection. Use server gamerules/configs as needed until these paths are integrated. Disabling fire tick is a sensible temporary mitigation for an explosives-focused server.
- **Administrative authority:** rank and permission modification is owner-only to prevent escalation. `rank.*` and `permission.modify` are present as reserved nodes for future delegation. Faction color/tag are metadata only.
- **No GUI, JourneyMap claim overlay, vehicle management, economy, wars, alliances, diplomacy, faction homes or teleport commands.** Foreign faction and foreign rank subjects are only access-control constructs.
- **No automated migration:** KubeJS faction data and old block registry entries must be migrated separately. Test in a fresh world.
- **Crash recovery:** the JSON and Minecraft chunks are not transactionally synchronized. Missing anchors remain protected until repaired; no automatic full-world scanning. A claim block created by `/setblock` without a matching record is inert (admin repair only repairs existing records). A copied/moved anchor can be inert or lose its claim; integration required.

## Permission catalog

Territorial categories: `block` (break, place, modify), `container` (open, insert, extract), `access` (door, trapdoor, gate, button, lever, bed, pressure_plate), `entity` (interact, damage, mount, leash), `item` (use, pickup, drop), `machine` (use, configure, assemble, disassemble, wrench), `computer` (use, program, peripheral), `automation` (break, place, transfer, interact), `transport` (operate, configure, dock), `fluid` (place, pickup, transfer), `explosive` (place, ignite).

Some names are reserved in the resolver but have no complete enforcement hook, including access.pressure_plate, entity.mount/leash, item.*, machine.assemble/disassemble, computer.program/peripheral, automation.place/transfer/interact, transport.*, fluid.transfer. `entity.damage` only covers direct attack events in this release. `explosive.ignite` covers direct vanilla ignition-item interaction, not all indirect redstone mechanisms. Boundary automation/fluid policy is server-wide and currently independent of per-subject rules. Explosion damage is not authorized by player identity; the configuration governs resistance regardless of owner. These limitations are intentional disclosures, not guarantees.

Administrative catalog: `faction` (rename, configure), `member` (invite, kick, ban), `rank` (create, delete, modify, assign), `permission` (view, modify), `claim` (create, remove, configure), `group` (create, delete, modify), `location` (view, create, delete, modify), `communication` (announce, motd), `log` (view).
