# Structural integrity in claims

BruzFactions 0.2.1-alpha applies SI to raid damage **inside active claims**. Wilderness retains the installed mods' normal behavior. Players with build authority can still mine. Denied mining never deals SI damage. Neither the old blast multiplier nor the blast permission controls raids. Existing config files can retain the obsolete key, which is ignored. Loading a faction removes stale blast rules.

## Inspect a block

Look at a block with Jade on both sides, or use a Structural Integrity Meter (one iron ingot, redstone dust and glass pane, shapeless). Right-click with the meter to print the server's reading in chat. An unclaimed block shows potential maximum HP only. Operators can use `/give @s bruzfactions:integrity_meter`.

## Balance

Start once to generate `<world>/bruzfactions/integrity.json`. Edit that file, then run `/fa reload`. Invalid rules reject the reload. Reload datapack changes with `/reload`. Deploy identical mod versions on clients and the server.

| Rule | Default HP |
| --- | ---: |
| Indestructible, including bedrock | -1 |
| Both physical anchors | 100 |
| Armour or obsidian | 300 |
| Glass and fragile blocks | 20 |
| Industrial metals | 100 |
| Wood and decorations | 40 |
| Stone, bricks and unmatched blocks | 60 |

Bedrock and blocks with negative destroy speed always win. Next comes an exact registry ID in `blocks`, then the first matching tag in `tags` in JSON order, then `defaultHealth`. Each positive value can range from 1 through 1,000,000. Use -1 for indestructible. Air and pure liquid blocks do not acquire damage. Copycats use the placed block ID, independent of the appearance of their skin.

For example, add a datapack file at `data/bruzfactions/tags/block/si/armour.json` with the following contents, replacing the example ID with the desired pack block. The supplied tags also accept tag references. Use F3 to confirm IDs.

```json
{
  "replace": false,
  "values": [
    { "id": "copycats:copycat_panel", "required": false }
  ]
}
```

| Damage category | HP per affected position |
| --- | ---: |
| tnt | 5 |
| small_explosive | 10 |
| rocket | 30 |
| autocannon | 1 |
| shell | 30 |
| he_shell | 50 |
| siege | 70 |
| small_arms | 0 |
| unknown_explosion | 10, denied by default |

Exact overrides in `ammo` (TaCZ round ID), `guns` (TaCZ gun ID) and `entities` (entity type ID) take precedence in that order, followed by the `damage` category. Zero disables damage. Maximum damage is 1,000,000. Use the actual IDs from the installed packs. Example edits to the generated file, keeping the other fields:

```json
{
  "blocks": { "create:brass_casing": 120 },
  "entities": { "createbigcannons:ap_shot": 65 },
  "guns": { "example:launcher": 35 },
  "ammo": { "example:training_round": 0 }
}
```

AP shot and AP shell use siege damage. HE shell uses he_shell. Explosive TaCZ ammo uses rocket damage across the native blast's ray contacts, not an additional direct-hit debit; other TaCZ bullets use small_arms. The default RPG-7 and M320 (`tacz:rpg7`, `tacz:m320`) also affect SI when their pack's `destroy_block` is false, without changing wilderness. TaCZ's global `ExplosiveAmmoDestroysBlock` setting still disables their terrain SI damage. A blast that hits a claim face is shifted outward by half a block so rays do not all start inside the wall. CBC add-ons use registry-name fallbacks or shell damage. Tune individual projectiles before opening raids. Vanilla block resistance still determines ray travel. A touched surface can take SI damage even when its resistance stops the ray. A surviving claimed wall is solid to CBC's native penetration calculation. The installed cannon mod decides whether the round lodges, ricochets, shatters, detonates or, after a breach, penetrates. On a breach SI still authorizes normal block destruction and drops. An impact fuze uses CBC's actual impact result and its configured chance and durability; timed and proximity fuzes keep their normal behaviour. An unfuzed HE shell is not forced to explode. A successful explosion breach uses the block’s native explosion callback, including the original blast loot context, explosion decay gamerules, block-entity contents and TNT chain reactions. Direct projectile breaches use normal block destruction with drops and fluid replacement. No loot is produced by SI damage that leaves the block standing. Resistant ray contacts can still be breached by SI even when vanilla would not destroy them. Claimed blast drops are spawned separately from the wilderness blast’s merged drop stacks. The normal deferred anchor callback releases the full footprint.

## Faction choices

Use universal rules for machinery without verifiable ownership. They apply to all operators, including members. Claim, group and faction scopes follow the existing universal precedence. Only enable outside movement where any player may operate machinery.

```text
/f perm set faction universal outside.assemble deny
/f perm set faction universal outside.disassemble deny
/f perm set faction universal outside.unknown_explosion deny
/f perm set claim here universal automation.break allow
/f perm set claim here universal automation.interact allow
/f perm set claim here universal automation.place allow
```

TNT defaults on. Creepers, unknown blasts, assembly, disassembly and automation default off. An exact configured explosive entity counts as a recognized weapon. TNT and creeper rules still apply to their own entity IDs. Factions cannot switch off recognized raid weapons. Permissions affect block damage independently of entity damage.

## Storage and recovery

Each dimension stores damaged positions only in `data/bruzfactions_si.dat`. Each record packs position, last maximum, accumulated damage and last hit time into three longs. Reads compute remaining damage from server game ticks, including while chunks are unloaded. Server downtime pauses healing. After ten idle minutes, each complete additional minute repairs 1 HP. A hit at minute 0 heals first at minute 11. No zero-damage hit restarts the timer. Expiry uses an ordered index with one entry per wound and a cleanup budget of 512 entries per dimension per second. Cleanup never loads chunks.

Removing, replacing, unclaiming or breaching a block leaves its position's damage until healed. A replacement uses its own maximum and inherits the absolute damage, even when weaker. A replacement showing zero HP breaks on its next positive hit. Claims are looked up at the projected world position on Sable. The ledger uses the actual storage position, so moving a plot does not heal the same plot block. Assembly and disassembly do not transfer wounds to different coordinates.

Back up all dimension data with the world. Faction-only `/fa backup` and `/fa restore` do not roll back SI or blocks.

## Integration boundaries

| Mechanic | Enforcement |
| --- | --- |
| Vanilla and NeoForge explosions | Filter claimed entries at detonation and again at finalization. Also observe vanilla ray contacts. World damage modes that keep blocks do not debit SI. |
| CBC 5.11.7 and High Speed Fix 0.3.0 | Wrap the virtual penetration call after the trajectory sweep; gate its physical terrain-break decision on SI. Run the original collision, grounding, ricochet, particles, fuze and Sable logic. Suppress duplicate CBC partial damage and claimed block conversions; respect the terrain damage veto for collisions and blasts. |
| CBC Advanced Technology | Inherited CBC penetration, explosions and synchronous projectile writes share the same policy. Test individual shell, cluster and rocket variants. |
| TaCZ 1.2.0-hotfix2 | Use actual gun and ammo IDs and the explosive flag. Observe TaCZ's custom blast rays, including resistant surfaces, and preserve the native explosion radius, entity effects and wilderness mode. Guard synchronous glass removal and fire writes. |
| Create 6.0.10 | Check BlockHelper before drops, deployer activation, captured contraption positions, removal offsets and transformed destinations. |
| Simulated 1.3.3 and Sable 2.0.7 | Check gathered positions before and after including nested Create contraptions, landing transforms and the final Sable move. Claim anchors cannot be placed on a plot. |
| Other mods | Registered blocks receive tag or fallback health. Custom projectiles can use NeoForge impact events, synchronous projectile tick guards or the explosion path. |

SI does not intercept arbitrary operator commands, WorldEdit, trusted scripts, delayed writes outside these paths, or mods writing chunk sections directly. It does not model support physics or prevent secondary neighbor updates, inventory spills or multiblock teardown after a legal breach. Test vehicles with nested contraptions, plot splits, loaded and unloaded borders and controller state after a denied landing. Denial of a low-level transfer does not roll back third-party side effects that occurred earlier. Inspect the exact pack in a disposable world before deployment.
