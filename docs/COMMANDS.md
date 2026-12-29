# Command reference

`/f`, `/faction` and `/factions` are aliases; `/fa` and `/fadmin` are operator-only. `<required>`, `[optional]`, and `a|b` denote syntax, not characters you type. Most identifiers use case-insensitive names (1–32 ASCII letters, digits, `_`, `-`). Player names resolve from the persisted list of players who have joined the server. Claim references: `here`, your faction's claim name (default `"minecraft:overworld/-1,12"`), or a **quoted** dimension/chunk pair, e.g. `"minecraft:overworld -1 12"`. Administrative claim references use `here` or coordinates (names are faction-local). Wildcard nodes also require quotes, e.g. `"block.*"`, because of standard Brigadier string syntax. Mode and permission suggestions are command-specific; check/explain suggest exact nodes only. Faction management applies to your own faction unless specified.

## General, settings and membership

```text
/f
/f ui
/f help [command]
/f info [faction]
/f list [page]
/f who <player>
/f map
/f map visibility [private|public|shared]
/f map visibility group <group> <inherit|private|public|shared>
/f confirm
/f cancel
/f create <name>
/f disband
/f rename <name>
/f transfer <player>
/f settings
/f settings description <text>
/f settings color <color>
/f settings tag <tag>
/f settings recruitment <open|invite|closed>
/f settings visibility <public|private>
/f join <faction>
/f leave
/f invite <player>
/f invite list
/f invite revoke <player>
/f invite decline <faction>
/f kick <player>
/f members [faction]
/f ban <player>
/f unban <player>
/f bans
/f chat [global|faction]
/f message <message>
/f motd [message]
```

`/f` and `/f ui` open the native management interface for players; `/f help` remains text help. `/f ui refresh` refreshes an open screen, and `/f ui policy <scope>` requests authorized details for its permission editor. `/f map` prints a local 9×9 chunk map. Claims are private by default; ungrouped claims inherit faction map visibility, and groups may override it. Shared visibility respects the `map.view` permission. These settings also protect remote claim information. Private factions are excluded from normal browsing, but physical claims remain discoverable. Colors and tags are saved settings; no scoreboard/nameplate integration is provided. `/f invite list` includes incoming and outgoing invitations. `closed` prevents even invited users from joining. Owner must transfer ownership before leaving. Disbanding requires removing all claims first. Faction communication is sent as server system messages, not signed player chat: the faction title is faction-colored, and there is no extra [Factions] prefix. Administrative access is based on internal faction membership rules; some sensitive actions are owner-only (see below).

## Ranks

```text
/f rank list
/f rank info <rank>
/f rank create <rank>
/f rank delete <rank>
/f rank rename <rank> <name>
/f rank copy <rank> <name>
/f rank priority <rank> <priority>
/f rank assign <player> <rank>
/f rank unassign <player> <rank>
/f rank default <rank>
```

Rank changes are owner-only in this alpha, deliberately preventing delegated privilege escalation. Rank copy duplicates the faction-scope rule only; it does not copy every claim/group rule. Default rank changes affect subsequent joins. Multiple ranks are allowed. Owners always have authorization. Priorities range from 0 to 100; owner authority is 101 for administrative hierarchy. Member kick/ban requires a lower-authority member target. Rank and faction UUIDs remain stable under renaming.

## Claims and groups

```text
/f claim
/f claim info [claim]
/f claim list [page]
/f claim rename <claim> [name]
/f claim locate <claim>
/f claim limits
/f unclaim [claim]
/f group list
/f group info <group>
/f group create <group>
/f group delete <group>
/f group rename <group> <name>
/f group add <group> <claim>
/f group remove <group> <claim>
/f group color <group> <color>
```

`/f claim` is informational; place a Claim Block to acquire territory. No remote claiming. Claims encompass the entire vertical chunk. A chunk can belong to one group; adding to another group moves it. Deleting a group clears assignments but does not unclaim. `locate` prints coordinates. `rename <claim>` with no name restores the default dimension/chunk name; custom names remain faction-local. `unclaim` removes the loaded anchor (never force-loads a chunk). Operators can repair missing anchors.

## Unified permissions

```text
/f perm nodes [category]
/f perm list [scope]
/f perm info <scope> <subject>
/f perm set <scope> <subject> <node> <allow|deny|unset>
/f perm priority <scope> <subject> <0..100>
/f perm reset <scope> <subject> [node]
/f perm copy <scope> <subject> to <scope> <subject>
/f perm check <scope> <player> [node]
/f perm explain <scope> <player> <node>
```

Scopes: `faction`, `group <group>`, `claim <claim>`.
Subjects: `everyone`, `members`, `outsiders`, `rank <rank>`, `player <player>`, `faction <faction>`, `faction <faction> rank <rank>`.

Examples:

```text
/f perm set faction rank engineer "machine.*" allow
/f perm set group warehouse members "container.*" deny
/f perm set group warehouse rank engineer container.open allow
/f perm priority group warehouse rank engineer 60
/f perm set claim here faction Market container.open allow
/f perm copy group warehouse rank engineer to claim here rank engineer
/f perm explain claim here Steve container.open
```

Permission modification and rank writes are owner-only in this alpha. `permission.view` may be delegated. `permission.modify`, `rank.create`, `rank.delete`, `rank.modify`, `rank.assign` exist in the node catalog but are reserved for future secure delegation; they do not bypass the owner restriction. `unset` deletes a rule. Default member territorial access is allow at priority 10; outsiders default deny. Rule order is highest priority, then scope specificity (claim > group > faction), then exact node > wildcard, then deny on tie. Default subject priority: everyone 0, members/outsiders 10, foreign faction 20, foreign rank 30, internal rank its rank priority, player 50. Administration rules only apply to internal `members` or `rank` subjects at faction scope. The owner cannot be denied by ordinary rules. `/f perm explain` prints evaluated rules, with source IDs in traces.

## Universal territory policies

Universal rules are evaluated without any player, owner, member or rank. They are separate from personal permissions, and the owner bypass does not apply to runtime universal checks. The nearest explicit scope wins (claim > group > faction), exact before wildcard inside that scope. No priorities or player targets.

```text
/f perm nodes universal
/f perm info <scope> universal
/f perm set <scope> universal <node> <allow|deny|unset>
/f perm reset <scope> universal [node]
/f perm check <scope> universal [node]
/f perm explain <scope> universal <node>
/fa perm check <admin-scope> universal [node]
/fa perm explain <admin-scope> universal <node>
```

Example:
```text
/f perm set faction universal "turtle.*" deny
/f perm set group factory universal "turtle.*" allow
/f perm set claim here universal turtle.dig deny
/f perm explain claim here universal turtle.dig
/f perm set claim here universal turtle.dig unset
/f perm set faction universal blast.resistance allow
```

Universal defaults: TNT block damage and increased blast resistance are allowed; turtles, generic automation, creeper block damage, vanilla fire spread/burning, fluid flow, piston moves, hopper transfers, mob griefing and farmland trampling are denied. The last three industrial mechanics need explicit opt-in in existing factories. Both endpoints must allow fluid/hopper transfers and piston movement. TNT and creeper settings control affected blocks, not player damage. RPG/cannon explosions are not in the environmental allow/deny category. Custom raid projectile paths are not fully integrated yet.

## Locations and auditing

```text
/f location list
/f location info <location>
/f location create <name>
/f location delete <location>
/f location rename <location> <name>
/f location move <location>
/f location description <location> <text>
/f location locate <location>
/f log [page]
/f log player <player> [page]
/f log claim <claim> [page]
/f log category <category> [page]
```

Locations are coordinates, not teleport targets. Audit categories: `faction`, `membership`, `ranks`, `permissions`, `claims`, `groups`, `locations`, `settings`. The rolling log is bounded to approximately 10,000 records. Claim log filtering is based on coordinate reference text; it is not a structured historical query for already-destroyed claims.

## Administration

```text
/fa
/fa help [command]
/fa reload
/fa save
/fa bypass [on|off]
/fa confirm
/fa cancel
/fa stats
/fa validate
/fa faction list
/fa faction info <faction>
/fa faction create <name> <owner>
/fa faction delete <faction>
/fa faction rename <faction> <name>
/fa faction transfer <faction> <player>
/fa faction limit <faction> <amount>
/fa member info <player>
/fa member add <faction> <player>
/fa member remove <player>
/fa rank assign <faction> <player> <rank>
/fa rank unassign <faction> <player> <rank>
/fa claim info <claim>
/fa claim remove <claim>
/fa claim transfer <claim> <faction>
/fa claim repair <claim>
/fa claim validate [faction]
/fa claim locate <claim>
/fa perm check <admin-scope> <player> [node]
/fa perm explain <admin-scope> <player> <node>
/fa log [page]
/fa log faction <faction> [page]
/fa log player <player> [page]
/fa debug [on|off]
/fa profile
/fa backup
/fa backups
/fa restore <backup>
```

Admin scopes: `faction <faction>`, `group <faction> <group>`, `claim <claim>`. `bypass` and `debug` require an in-game player. `profile` is a small indexed lookup benchmark, not an MSPT profiler. `repair` reconstructs an existing recorded anchor only in air at its saved position, in a loaded chunk. `transfer` clears claim group/name/permission overrides so the new faction's defaults apply. Confirmations expire after 30 seconds and are invalidated by intervening faction mutations or moving to another chunk/dimension. Metadata restoration only works with identical anchor positions, and creates a pre-restore backup. Use full world backups for disaster recovery.

## Regional permissions

`/f group priority <group> <0-100>` and `/f claim priority <claim> <0-100>` set regional priorities (owner only). Use `/f perm set group <group> everyone <node> <allow|deny|unset>` or `/f perm set claim <claim> everyone <node> <allow|deny|unset>`. Roles are edited at faction scope. Legacy subject-specific regional rules can still be inspected or removed, but new targeted regional writes are rejected.

### Large Claim Block

`bruzfactions:large_claimblock` claims a 5×5 chunk square centered on its placement chunk, consuming 25 claim-limit slots. Placement fails atomically on overlap, insufficient capacity or crossing the world border. Any part resolves to the same physical anchor for unclaim, repair and transfer; the entire footprint is removed/transferred together. Individual chunk names, priorities and group membership remain independently editable.

Faction names permit internal ASCII spaces (1–32 characters), but no leading/trailing spaces. Quote names in commands, e.g. `/f create "Iron Works"`, `/f join "Iron Works"`. Announcements are removed; ordinary CLI faction chat and MOTD remain. Baseline Everyone/Members/Universal unset restores the built-in default.

## Individual permissions

`/f individual list`, `/f individual add <player> <priority>`, `/f individual priority <entry> <priority>`, `/f individual set <entry> <node> <allow|deny|unset>`, `/f individual remove <entry>`; use the quoted entry identifier from list. Usernames need not be in the player database. Edits are owner-only and limited to territorial nodes. Offline reservations bind on login; online accounts bind immediately. The cap is 128 new entries per faction. Regional scopes override all global numeric priorities; numeric regional priorities remain meaningful only for conflicts in the same scope.
