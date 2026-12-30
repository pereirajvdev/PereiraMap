# PereiraMap integration report

## Source scope

- PereiraSeedcracker source and resources were copied into a separate destination; the original repository was not edited. The SeedCracker entrypoint and capture/Finder implementation remain in their original packages.
- ConfluxMap's existing 26.3 preprocessed Java source snapshot was combined with its `common` and `api` Java sources. Its 26.3 mixins, access widener entries, web resources, and native prediction libraries are included. The version matrix, Paper companion project, and separate API project are not part of the final build.
- The combined Fabric identity is `pereiramap`, with one main entrypoint and one client entrypoint. The client entrypoint delegates to the existing ConfluxMap client initialization.

## Preserved and adapted code

**Preserved byte-for-byte from PereiraSeedcracker:** `TimeMachine`, `DataStorage`, `WorldDataCodec`, `FinderQueue`, and `FinderControl`. The Finder and structure finder sources were copied without algorithm edits. Their SHA-256 comparisons against the original files matched.

**Moved:** the ConfluxMap 26.3-preprocessed client tree, common code, API code, resources, and native binaries into the single source/resource tree. Original package and class names remain intact.

**Structurally adapted:** `WorldDataManager` now keeps a selected group and returns an immutable list view of effective observations for a group. `WorldDataGroup` stores the selected flag in the existing `groups.json` format. `WorldDataRepository` migrates the old config directory to the PereiraMap directory when the destination is absent. The existing group screen can select the active group. `PereiraMapClient` exposes group management and registers a marker provider over Seedcracker's observation repository.

**Removed from build:** ConfluxMap's multi-version preprocessor graph, Paper module, separate API module, and extra version targets. Their source is not compiled as another mod. No Seedcracker finder or solver algorithm was removed.

## Group isolation

Every `WorldAnalysisContext` gets its own `DataStorage`, which owns its own `TimeMachine`, candidate sets, and queues. The existing manager partitions observations by explicit observation assignment or the containing block's default assignment. Group selection for the map only changes which repository view supplies markers; it does not replace or clear solver contexts. A regression test checks separate observation views, separate analysis stores, and persistence of the selected group.

The existing manager starts all derived analysis contexts through its current `startDiscovery()` flow. The integration did not change that scheduling or the solver's parallel search. The shared `Config` and immutable `Features` registry remain process-wide as in the original implementation; they are not observation or candidate stores.

## Build and validation

- Target: Minecraft 26.3, Fabric Loader 0.19.5, Fabric API 0.161.0+26.3, Java 25, Loom 1.17.21, Cloth Config 26.3.159.
- Seedfinding library revisions and LattiCG version match PereiraSeedcracker's Gradle properties.
- `gradlew clean build`: passed.
- `WorldDataSystemTest`: 10 tests passed, including the new active-group persistence/isolation test.
- Access widener validation: passed.
- Artifact: `build/libs/pereiramap-1.0.0.jar` (12,844,085 bytes), with one `pereiramap` metadata id and both mixin configurations.
- Critical Seedcracker source hashes: `TimeMachine`, `DataStorage`, `WorldDataCodec`, `FinderQueue`, and `FinderControl` match their original copies.

## Known limits

The build and automated repository tests passed; an interactive Minecraft client session was not launched in this validation. The map marker overlay shows recorded structures at the center of their stored chunk and uses a common structure marker color. The existing capture data records chunk coordinates for general structures, so exact structure block centers are not available for every observation. The combined mod requires Fabric API and Cloth Config. Optional Mod Menu and MaLiLib integrations compile against their APIs but are not bundled or declared as runtime requirements.
