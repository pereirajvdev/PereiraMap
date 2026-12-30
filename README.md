# PereiraMap

PereiraMap is one Fabric client mod for Minecraft 26.3. It combines the PereiraSeedcracker capture and seed solver with ConfluxMap's minimap, fullscreen map, waypoints, and navigation.

## Build

Use JDK 25 and run:

```powershell
.\gradlew.bat build
```

The output is `build/libs/pereiramap-1.0.0.jar`. Fabric API and Cloth Config are required runtime mods. Mod Menu and MaLiLib are compile-only compatibility integrations.

## Seedcracker and groups

The original capture, Finder, observation codec, TimeMachine, and seed-finding dependency revisions are retained. World data stays in the existing block and group repository. On first start after migration, `config/pereiraseedcracker/data` moves to `config/pereiramap/data` if the new location does not yet exist.

Groups keep block defaults and individual observation overrides. The selected group is a field in the existing `groups.json`; it does not introduce another store. Each analysis context owns a distinct `DataStorage` and `TimeMachine`. The map marker provider reads structure observations from that group's repository view and returns markers to ConfluxMap's existing renderer. It does not write waypoint copies.

Open the group manager with `/pereiramap groups` (also available from the Seedcracker world-data screen). Select a group there; its structures appear on the minimap and fullscreen map in their stored dimension.

## Integration notes

- ConfluxMap's 26.3-preprocessed client sources, common sources, API sources, native prediction libraries, and web resources are compiled into this project. There is one Fabric mod id, `pereiramap`, and one main/client entrypoint pair.
- `WorldDataManager`, `WorldDataGroup`, `WorldDataRepository`, and `WorldDataScreens` have structural changes for active-group selection, filtered observation views, and old config migration.
- `PereiraMapClient` connects stored structure observations to the existing custom-marker pipeline. Seedcracker capture and seed mathematics were not rewritten.
- The combined distribution is GPL-3.0 because it includes ConfluxMap. `LICENSE-PereiraSeedcracker` and `THIRD_PARTY_NOTICES-ConfluxMap.md` retain the incorporated notices.

See `INTEGRATION_REPORT.md` for the source scope, checks, and known limits.
