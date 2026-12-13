# Protection implementation and limitations

This is a development alpha, not an exploit-proof mod. All Minecraft/NeoForge hooks below are written against 1.21.1 mappings but remain unverified at runtime. Permission definitions do not imply enforcement of every gameplay path.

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
| Explosions | Redirect calculator resistance result during vanilla ray propagation; universal blast.resistance toggle and configurable multiplier; exact vanilla TNT/creeper affected-block filtering |
| Fire | Universal target checks in vanilla fire spread and burn-out methods |
| Mob griefing | Vanilla mob position check, target-aware living destruction event and generic destroy hook |
| CC:Tweaked turtles | Optional 1.119.0 command-dispatch hook checks source/target universal turtle nodes and actual fake-player block events, without owner lookup |
| Create anchor movement | `create:non_movable` data tag included; behavior against installed Create version not tested |

Explosion scaling is not per-block persistent HP and introduces no scanning of a claim's blocks. Claim lookup is dimension map -> packed chunk key. The permission resolver searches only applicable subjects and at most three scopes. No forced chunk loads, no global per-tick claim scans. Management operations can enumerate faction claims and perform index rebuilds. Snapshot writes are synchronous and batched; large state sizes should be profiled with spark. No cached decision invalidation complexity in this alpha: decisions are resolved from current state on each protected operation.

## Remaining limitations / extension points

- **Create Aeronautics / Sable:** no direct sublevel ownership or coordinate-transform integration. World-coordinate protection is not reliable for moving sublevels. Assembly/disassembly may bypass events. The Create immovable tag is not a Sable guarantee. Do not advertise this as Sable-compatible protection yet.
- **Create Big Cannons / TACZ:** only explosions that execute vanilla `Explosion.explode` receive the multiplier. Projectile penetration, custom explosion engines and direct block writes are not intercepted. Verify actual installed versions and build explicit compatibility adapters before public raiding.
- **ComputerCraft / Create automation:** Turtle command hooks have been written for vanilla CC movement, digging, placement, attacks and item transfers. Fake-player and generic destruction calls are covered when they emit the relevant event or method. Direct writes, drills, deployers, remote peripherals, networked inventory capabilities, trains, contraptions, pipes and machine interfaces can bypass these hooks. Vanilla hopper hooks are not a universal item capability firewall.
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

The default for environment.tnt and blast.resistance is allow; all other universal nodes default deny. These are evaluated without a player or rank, including for faction owners and operators. Most-specific scope wins. Wildcards are supported for setting rules. The former global creeper/boundary switches are no longer consulted. Old per-player automation and turtle rules remain in persisted data but no longer control those actions; reconfigure as universal policies.

- turtle.enter/dig/place/interact/transfer: vanilla CC:Tweaked command paths. Except movement, the origin and target are checked. Turtles can never mine physical anchors. Placement can also require turtle.interact for interactive blocks. Remote peripherals, custom turtle upgrades, direct writes and Sable sublevel coordinates are not secured by this hook.
- automation.break/place/transfer/interact: generic actorless/fake-player hooks, not a full capability firewall.
- environment.tnt/creeper: affected blocks of exact vanilla TNT entities (including TNT minecarts) and creepers. Not an entity-damage toggle.
- environment.fire/fluid/piston/hopper/mob_griefing/farmland: vanilla hooks listed above, with the documented limitations. The default deny for hopper, piston and fluid operations applies even within owned chunks; explicitly opt in for industrial areas.
- blast.resistance: applies the server multiplier during vanilla explosion propagation. Raid projectiles (RPGs, CBC shells) have no faction-controlled allow/deny permission; they remain subject to the multiplier where they use vanilla explosions. Direct custom projectile damage/penetration and custom explosion engines still need dedicated adapters, so they are not verified to respect resistance or remain raid-capable through every destruction path.

All of these game hooks are source-level implementations; full NeoForge build and runtime tests remain outstanding.

Baseline permissions are materialized for Everyone (territorial nodes), Members (territorial and administrative nodes), and faction Universal mechanics. One-time migration fills missing values without overwriting explicit allow/deny; custom roles and territories inherit on unset. This does not add enforcement hooks for previously reserved or partially integrated nodes.

### Player-specific rules and scope precedence

An applicable explicit chunk rule wins over any group rule; an applicable group rule wins over all global role, individual and faction rules. Unset falls through to the next scope. Within one scope, higher priority wins, then specificity, then deny on a tie. Owner bypass, operator bypass and faction-only administrative restrictions are unchanged. Universal mechanics retain their existing nearest-scope inheritance.

Individual player rules are territorial only. Offline reservations match the first subsequent login using that username (case-insensitive), then bind to that login's UUID. No account lookup or guessed offline UUID is used. A previously bound rule stays with its UUID after a rename. If a reservation collides with an existing UUID entry, the existing entry wins and the reservation is removed. Use an authenticated online-mode server to protect identity; offline-mode usernames are not independently verified.
