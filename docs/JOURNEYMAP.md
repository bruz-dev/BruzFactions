# JourneyMap — passive faction territory display

Requires Minecraft 1.21.1, NeoForge 21.1.268, Java 21 (including java.desktop for headless polygon geometry), and JourneyMap 6.0.11 / API 2.0.0 as targeted by this branch. Build this branch rather than master. Install the updated BruzFactions JAR and JourneyMap on server and clients. The compileOnly API dependency is not the runtime JourneyMap mod. Full dependency compilation and Minecraft runtime tests remain outstanding.

## Display

- Fullscreen and minimap overlays only. No claim editing screens, mouse-click handlers, popup menu additions or custom controls.
- Edge-adjacent visible claims of the same faction, group and dimension are merged into continuous polygons. Ungrouped claims of the same faction also merge with one another.
- Internal borders are removed, collinear vertices simplified, gaps and enclosed holes preserved. Disconnected components and diagonal-only contacts remain separate polygons.
- Faction/group colors and concise labels retained. A merged territory uses a group or faction label; a single ungrouped custom-named claim uses that claim name. Coordinate-based default names are kept out of map labels; hover titles show faction, group and visible chunk count, with the claim name for singleton territories. Fill opacity is reduced and border contrast increased. JourneyMap controls the label font.
- Privacy is resolved per recipient BEFORE merging. No hidden claim contributes to geometry. Coordinates previously disclosed cannot be recalled.
- Geometry is rebuilt on faction revision changes, reconnect, dimension transition or explicit refresh; unchanged overlays are not resent.

## Management (commands only)

Place a physical Claim Block to acquire territory. Use /f claim, /f group and /f perm to manage it.
Claims are private by default. Visibility is set on factions and groups only; ungrouped chunks inherit the faction default. Legacy per-chunk visibility values are ignored on load. Before upgrading, review group/faction visibility to avoid revealing chunks previously marked private individually.

- /f map status
- /f map show
- /f map hide
- /f map refresh
- /f map visibility <private|public|shared>
- /f map visibility group <group> <inherit|private|public|shared>

## Troubleshooting

If /f map status is unrecognized, the server is running an older build. Check for JourneyMap server API: ready, a nonzero visible claim count, and Overlay: enabled. Run /f map show and /f map refresh. Logs should contain "BruzFactions JourneyMap server overlay API initialized" and "BruzFactions JourneyMap passive display initialized". Check addon display settings and correct dimension.

## Acceptance tests

- Two edge-adjacent same-group chunks appear as one rectangle with no internal seam.
- L-shaped territory and enclosed unclaimed holes retain their exact shapes.
- Different groups, factions, dimensions and diagonal contacts remain separate.
- Revoking map.view or switching a group to private removes it from the outsider's merged shape; owners still see their claims.
- Membership changes, claim destruction, group changes, reconnect and dimension changes update the visible overlay.
- JourneyMap has no BruzFactions editing UI or click/popup handlers.
- Verify all above in fullscreen and minimap with two clients.

Local Java 21 outline tests passed explicit geometry cases and 2,000 randomized grid coverage/area checks. Run gradle outlineTest (also part of check). These are geometry-only tests, not JourneyMap rendering tests. Full Minecraft integration remains unverified.
