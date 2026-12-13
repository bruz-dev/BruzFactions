# JourneyMap claim management (development branch)

Requires Minecraft 1.21.1, NeoForge 21.1.268, Java 21 and JourneyMap 6.0.11 (API 2.0.0) for the intended modpack. Build this branch, not master, and install the resulting updated BruzFactions JAR and JourneyMap on the server and clients. The JourneyMap compileOnly API dependency is not the runtime mod. The prior 0.1.0-alpha source archive contains no map integration. No compiled or runtime-tested JAR is supplied.

## Controls

- Place a physical Claim Block in a chunk. Claims are private by default.
- Open JourneyMap fullscreen (J by default). Shift + right-click a chunk to open the native BruzFactions editor. The ordinary empty-map right-click menu also offers Manage chunk when the click event has been delivered.
- Rename or clear a claim name; assign/remove an existing group; choose inherit/private/shared/public; inspect; open scoped permissions; unclaim after confirmation; refresh.
- Permission editor accepts everyone, members, outsiders, rank, player or faction, with a specific node or category wildcard. Allow, deny or unset. Server authorization is unchanged.
- Responses appear in the editor and remain in chat. This is a command-backed editor; it does not yet prepopulate editable fields or offer a complete rank/group browser.

## Troubleshooting

1. Run /f map status. If unrecognized, the server is using an older build or master.
2. Expected: JourneyMap server API: ready, Visible claims: at least 1 for your own claims, Overlay: enabled.
3. Run /f map show then /f map refresh. Refresh now clears and resends all visible overlays for your player, including at normal zoom levels.
4. In latest.log look for "BruzFactions JourneyMap server overlay API initialized" and "BruzFactions JourneyMap client editor initialized" on the corresponding sides.
5. Check JourneyMap addon display settings, correct dimension and current faction membership.
6. If still not working, preserve client/server logs and exact installed JAR names.

## Acceptance tests (not yet run in Minecraft)

- Owner sees own chunks at normal and high zoom in fullscreen and minimap.
- Outsider sees none until public or explicitly shared; public group override and individual private override work.
- Switch back to private, revoke map.view or leave faction; stale overlays disappear without reconnecting.
- Reconnect and switch dimensions; overlays resynchronize.
- Rename from map; server updates all authorized clients; unauthorized clients cannot mutate a claim even using manually crafted commands.
- Assign group, change visibility, edit a permission, clear a name, unclaim a loaded physical anchor; confirm no remote claiming and no chunk force loading.
- Verify no hidden-claim coordinates are transmitted to unauthorized clients. Terrain itself and previously seen coordinates cannot be erased.
- Confirm vanilla and modded protection independently; existing turtle and Waystone nodes are not yet fully enforced.

Core privacy policy was tested independently in Java (46 total regression checks). Minecraft-dependent code has not been dependency-compiled or runtime-tested.
