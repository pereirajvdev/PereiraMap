# PereiraMap

PereiraMap is one Fabric client mod for Minecraft 26.3. It combines the PereiraSeedcracker capture and seed solver with ConfluxMap's minimap, fullscreen map, waypoints, and navigation.

## Build

Use JDK 25 and run:

```powershell
.\gradlew.bat build
```

The output is `build/libs/pereiramap-1.0.0.jar`. Fabric API and Cloth Config are required runtime mods. Mod Menu and MaLiLib are compile-only compatibility integrations.

## Worlds and Seedcracker

The original capture, Finder, observation codec, TimeMachine, and seed-finding dependency revisions are retained. Seedcracker's existing group records now carry the shared World ID and server context; the old storage format remains readable. On first start after migration, `config/pereiraseedcracker/data` moves to `config/pereiramap/data` if the new location does not yet exist.

Worlds keep block defaults and individual observation overrides. The active World remains in the existing `groups.json`; it does not introduce another Seedcracker store. Each analysis context owns a distinct `DataStorage` and `TimeMachine`. PereiraMap and Seedcracker share stable IDs for linked Worlds, and the active World's found structures appear on both maps without creating waypoint copies. Deleting a linked World archives its identity while retaining the stored structures and observations.

Open the World manager with `/pereiramap groups` (also available from the Seedcracker world-data screen). Selecting a World updates the active selection in both systems when the World belongs to the connected server context.

## Integration notes

- ConfluxMap's 26.3-preprocessed client sources, common sources, API sources, native prediction libraries, and web resources are compiled into this project. There is one Fabric mod id, `pereiramap`, and one main/client entrypoint pair.
- `WorldDataManager`, `WorldDataGroup`, `WorldDataRepository`, and `WorldDataScreens` have structural changes for active-group selection, filtered observation views, and old config migration.
- `PereiraMapClient` connects stored structure observations to the existing custom-marker pipeline. Seedcracker capture and seed mathematics were not rewritten.
- The combined distribution is GPL-3.0 because it includes ConfluxMap. `LICENSE-PereiraSeedcracker` and `THIRD_PARTY_NOTICES-ConfluxMap.md` retain the incorporated notices.

See `INTEGRATION_REPORT.md` for the source scope, checks, and known limits.
