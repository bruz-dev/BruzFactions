# Faction management UI — journal design

The standalone native screen is separate from JourneyMap, which remains display-only. Open with /f, /f ui or the optional Open Factions key mapping under Controls > BruzFactions (unbound by default). /f help still shows text commands. No extra UI library.

## Design direction

Compact worn brown journal with brass details, fitted pixel-serif bookmarks, framed list cards, underlined actions and high-contrast input fields, contextual detail screens, searchable lists with mouse wheel and draggable scrollbars. No warfare, diplomacy, vehicles or economy. Standard Minecraft widgets retain keyboard navigation and narration. 

- Overview: compact faction details and scrollable online roster with highest role; directory and invitations on the right page.
- Members: invite, view roles, assign/remove ranks, kick, ban and transfer ownership.
- Ranks: create, rename, duplicate, priority, default and delete.
- Claims: show names/coordinates/group; rename/reset, assign/remove group, scoped permissions, unclaim. New claims still require physically placed claim blocks.
- Groups: create, rename, color, assign claims, privacy, scoped permissions, delete.
- Permissions: expandable category headers and a compact Allow/Deny/Unset dropdown. Role rules are faction-wide; group and chunk permissions use the same browser and apply to everyone at the region's priority. The Settings menu opens the same permission browser for faction-wide Universal mechanics; the legacy Personal tab is no longer exposed. Roles and territorial permissions show each node’s explicit state on the right. Advanced subject-specific rules remain available through commands. All permission writes remain owner-only in the current backend.
- Locations: commands remain available; the Shared Locations journal shortcut was removed.
- Settings: faction name, description, tag, color, recruitment, directory privacy, map privacy, MOTD, leave/disband.
- Directory: public factions and incoming invitations, create/join/decline.
- Activity and outgoing invitations: permission-gated lists.

The first version uses explicit refresh plus refresh following UI actions. No background polling. List snapshots are limited to 128 entries per category (selected-scope personal rule list capped at 256); actual claim/member counts remain accurate. Larger factions can use existing commands for omitted entries. Compact role and territory permission-state snapshots are sent only to players with permission.view; detailed policies are loaded for the selected scope. No foreign private claim coordinates are sent. Private invited faction descriptions are omitted. No changes are trusted based on client-side button state. UI actions execute existing Brigadier commands as the actual player. Server responses appear in the footer when delivered as faction system messages and remain in chat. Journal actions execute directly; CLI/admin confirmations are retained. Individual chunk visibility overrides have been removed; chunks inherit group or faction visibility.

## Acceptance checklist

- Client and dedicated server both load; /f and keybind open the appropriate screen.
- Create/join/leave a faction; check that the directory updates.
- At GUI scales 1–4, test search, wheel scrolling, scrollbar dragging, keyboard navigation, dialogs and resizing.
- Invite and assign ranks; verify non-owners cannot edit ranks or permissions.
- Rename claim and assign group; JourneyMap updates but gains no interaction.
- Edit universal rule and verify inherited effective state; role and territory node state; edit existing wildcard and priority.
- Check private claims are never present in outsiders' view packets.
- Test command failures, stale state, server confirmation, logout, reconnect and payload size limits.
- Confirm all prior environmental, turtle, and raid integration tests independently.

The NeoForge 1.21.1 GUI and networking APIs were inspected, but the new Minecraft-dependent source has not been dependency-compiled or tested in a game. Do not treat this as a production-ready build.

- Verify the territory cursor reports horizontal world/block X/Z and chunk X/Z, including negative coordinates, and that the local player marker appears only in the matching dimension.

## Regional permission priorities

Roles use their role priority. Legacy regional priority fields remain supported for resolving conflicts within a scope, but are no longer shown in the regional journal. Chunk overrides group overrides faction regardless of numeric priority. Within a scope, higher priority wins; deny wins an exact tie. Owner bypass and faction-only administration remain unchanged. Actorless universal mechanics retain nearest-scope inheritance. Legacy targeted regional rules remain subject-specific and retain their previous priority; they are not automatically broadened to everyone. Existing faction-role per-rule priority overrides are superseded by role priority. Back up and audit old permissions before upgrading. Multi-chunk edits show a common explicit setting when all selected chunks agree, or Mixed when they differ.

Large Claim Blocks occupy a 5×5 area. Each chunk is independently configurable, but unclaiming any part releases the shared physical anchor and all 25 chunks. The detail and selection menus indicate area removal.

Reset map returns to the current player dimension and centers on their chunk at an 8-chunk radius (17 chunks across the shorter axis, subject to GUI pixel rounding). Announcements and their network payload have been removed. Faction-wide default sources display explicit Allow/Deny, and Default restores the baseline; custom roles and territories use Unset to inherit.

Members → Individual Permissions lists global player-specific entries, including legacy UUID rules. Add player asks for a Minecraft username and priority (0–100), then select the entry to configure Allow/Deny/Unset. Offline names show Awaiting login until bound to a UUID. The same editor supports priority changes and removal. Only owners edit; permission.view is required to inspect.
