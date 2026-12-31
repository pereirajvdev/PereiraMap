package kaptainwutax.seedcrackerX.cracker.storage;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Owns connection sessions, dimension blocks, and their runtime seed-analysis stores. */
public final class WorldDataManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("worldDataManager");

    private final List<WorldDataBlock> blocks = new ArrayList<>();
    private final List<WorldDataGroup> groups = new ArrayList<>();
    private final WorldDataRepository repository;
    private final Map<String, DataStorage> runtimeStorage = new HashMap<>();
    private final Map<String, WorldAnalysisContext> analysisContexts = new LinkedHashMap<>();
    private String currentSessionId;
    private Object currentConnection;
    private WorldDataBlock activeBlock;
    private boolean analysisDirty;
    private long lastAnalysisRefresh;
    private String activeGroupId;

    public WorldDataManager() {
        this(new WorldDataRepository());
    }

    public WorldDataManager(WorldDataRepository repository) {
        this.repository = repository;
        this.blocks.addAll(repository.loadBlocks());
        this.groups.addAll(repository.loadGroups());
        this.activeGroupId = this.groups.stream().filter(group -> group.active && !group.archived)
            .map(group -> group.id).findFirst().orElse(null);
        rebuildGroupBlockLinks();
        for (WorldDataGroup group : this.groups) normalizeStructureIds(group.id);
        markAnalysisDirty();
        rebuildGroupAnalyses();
    }

    /** Starts exactly one new session per connection object, even if login hooks repeat. */
    public synchronized WorldDataBlock startSession(Object connectionIdentity, String sourceServer,
                                                    ResourceKey<Level> dimension, DimensionType type) {
        if (connectionIdentity != null && connectionIdentity == currentConnection && currentSessionId != null) {
            return enterDimension(dimension, type);
        }
        currentConnection = connectionIdentity;
        currentSessionId = UUID.randomUUID().toString();
        return enterDimension(dimension, type, sourceServer);
    }

    /** Selects or creates this session's block for the exact registry dimension. */
    public synchronized WorldDataBlock enterDimension(ResourceKey<Level> dimension, DimensionType type) {
        return enterDimension(dimension, type, activeBlock == null ? "unknown" : activeBlock.sourceServer);
    }

    private WorldDataBlock enterDimension(ResourceKey<Level> dimension, DimensionType type, String sourceServer) {
        if (currentSessionId == null) currentSessionId = UUID.randomUUID().toString();
        String dimensionId = dimension.identifier().toString();
        for (WorldDataBlock block : blocks) {
            if (currentSessionId.equals(block.sessionId) && dimensionId.equals(block.dimensionId)) {
                this.activeBlock = block;
                storageFor(block);
                return block;
            }
        }

        WorldDataBlock block = new WorldDataBlock(uniqueBlockId(), currentSessionId,
                sourceServer == null || sourceServer.isBlank() ? "unknown" : sourceServer,
                dimensionId, type.skybox().name().toLowerCase(java.util.Locale.ROOT), System.currentTimeMillis());
        WorldDataGroup activeWorld = requireOptionalGroup(activeGroupId);
        if (activeWorld != null) {
            block.worldId = activeWorld.worldId;
            block.defaultGroupId = activeWorld.id;
        }
        blocks.add(block);
        activeBlock = block;
        storageFor(block);
        persist(block);
        return block;
    }

    /** Ends the active session while leaving every block available for later management. */
    public synchronized void endSession(Object connectionIdentity) {
        if (connectionIdentity != null && currentConnection != connectionIdentity) return;
        String endingSession = currentSessionId;
        if (endingSession != null) {
            for (WorldDataBlock block : blocks) {
                if (!endingSession.equals(block.sessionId)) continue;
                DataStorage storage = runtimeStorage.get(block.id);
                persist(block);
                if (storage != null) storage.getTimeMachine().terminate();
                runtimeStorage.remove(block.id);
            }
        } else if (activeBlock != null) {
            persist(activeBlock);
        }
        currentConnection = null;
        currentSessionId = null;
        activeBlock = null;
    }

    public synchronized WorldDataBlock getActiveBlock() {
        return activeBlock;
    }

    public synchronized DataStorage getActiveStorage() {
        return activeBlock == null ? null : storageFor(activeBlock);
    }

    public synchronized List<WorldDataBlock> getBlocks() {
        return List.copyOf(blocks);
    }

    public synchronized List<WorldDataGroup> getGroups() {
        return groups.stream().filter(group -> !group.archived).toList();
    }

    public synchronized String getActiveGroupId() {
        return activeGroupId;
    }

    public synchronized void selectGroup(String groupId) {
        if (groupId != null) requireGroup(groupId);
        activeGroupId = groupId;
        for (WorldDataGroup group : groups) group.active = group.id.equals(groupId);
        if (activeBlock != null) {
            WorldDataGroup selectedWorld = requireOptionalGroup(groupId);
            if (selectedWorld != null) {
                activeBlock.worldId = selectedWorld.worldId;
                persist(activeBlock);
                rebuildGroupBlockLinks();
                markAnalysisDirty();
            }
        }
        saveGroups();
        if (groupId != null) {
            WorldDataGroup group = requireGroup(groupId);
            if (group.worldId != null && group.serverContextId != null) {
                cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
                if (app != null && app.clientMultiworldService() != null) {
                    app.clientMultiworldService().selectWorldFromSeedcracker(group.serverContextId, group.worldId);
                }
            }
        }
    }

    /** Read-only source observations effective for the requested logical world. */
    public synchronized List<StoredObservation> getObservationsForGroup(String groupId) {
        WorldDataGroup group = requireGroup(groupId);
        List<StoredObservation> result = new ArrayList<>();
        for (WorldDataBlock block : blocks) {
            if (group.dimensionId != null && !group.dimensionId.equals(block.dimensionId)) continue;
            for (StoredObservation observation : block.observations) {
                String effective = observation.groupId == null ? block.defaultGroupId : observation.groupId;
                if (groupId.equals(effective) && WorldDataCodec.isDimensionCompatible(block, observation)) result.add(observation);
            }
        }
        return List.copyOf(result);
    }
    public synchronized WorldDataGroup createGroup(String name, String dimensionId) {
        String normalized = requireName(name);
        String groupId;
        do groupId = UUID.randomUUID().toString(); while (findGroup(groupId) != null);
        WorldDataGroup group = new WorldDataGroup(groupId, normalized, dimensionId, System.currentTimeMillis());
        group.serverContextId = currentPereiraContext();
        groups.add(group);
        saveGroups();
        markAnalysisDirty();
        syncWorldToPereira(group);
        return group;
    }

    /** Creates or finds the Seedcracker side of a shared PereiraMap World identity. */
    public synchronized WorldDataGroup ensureWorld(String worldId, String name, String serverContextId) {
        if (worldId == null || worldId.isBlank()) throw new IllegalArgumentException("worldId is required");
        WorldDataGroup linked = groups.stream().filter(group -> worldId.equals(group.worldId)).findFirst().orElse(null);
        if (linked != null) {
            boolean changed = false;
            if (linked.archived) {
                linked.archived = false;
                changed = true;
            }
            if (name != null && !name.isBlank() && !linked.name.equals(name.trim())) {
                linked.name = name.trim();
                changed = true;
            }
            if (serverContextId != null && !serverContextId.isBlank()
                && !serverContextId.equals(linked.serverContextId)) {
                linked.serverContextId = serverContextId;
                changed = true;
            }
            if (changed) saveGroups();
            return linked;
        }
        String id = worldId;
        if (findGroup(id) != null) {
            do id = UUID.randomUUID().toString(); while (findGroup(id) != null);
        }
        WorldDataGroup created = new WorldDataGroup(id, requireName(name), null, System.currentTimeMillis());
        created.worldId = worldId;
        created.serverContextId = serverContextId;
        if (groups.stream().anyMatch(group -> !group.archived && !worldId.equals(group.worldId)
            && group.serverContextId == null && group.name.equalsIgnoreCase(created.name))) {
            created.migrationConflict = "Legacy same-name World kept separate; confirm identity before merging";
            LOGGER.warn("World identity migration conflict for '{}': a legacy World has the same name; records remain separate",
                created.name);
        }
        groups.add(created);
        saveGroups();
        markAnalysisDirty();
        syncWorldToPereira(created);
        return created;
    }

    public synchronized WorldDataGroup findWorld(String worldId) {
        if (worldId == null) return null;
        return groups.stream().filter(group -> worldId.equals(group.worldId)).findFirst().orElse(null);
    }

    /** Renames a World by its shared stable identity. */
    public synchronized boolean renameWorld(String worldId, String name) {
        WorldDataGroup group = findWorld(worldId);
        if (group == null) return false;
        group.name = requireName(name);
        saveGroups();
        syncWorldRenameToPereira(group);
        return true;
    }

    public synchronized void renameGroup(String groupId, String name) {
        WorldDataGroup group = requireGroup(groupId);
        group.name = requireName(name);
        saveGroups();
        syncWorldRenameToPereira(group);
    }

    private static String currentPereiraContext() {
        cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
        return app == null || app.clientMultiworldService() == null ? null
            : app.clientMultiworldService().currentServerId().orElse(null);
    }

    private static void syncWorldToPereira(WorldDataGroup group) {
        if (group.serverContextId == null || group.worldId == null) return;
        cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
        if (app != null && app.clientMultiworldService() != null) {
            app.clientMultiworldService().ensureWorldFromSeedcracker(
                group.serverContextId, group.worldId, group.name
            );
        }
    }

    private static void syncWorldRenameToPereira(WorldDataGroup group) {
        if (group.serverContextId == null || group.worldId == null) return;
        cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
        if (app != null && app.clientMultiworldService() != null) {
            app.clientMultiworldService().renameWorldFromSeedcracker(
                group.serverContextId, group.worldId, group.name
            );
        }
    }

    private static void syncWorldArchiveToPereira(WorldDataGroup group) {
        if (group.serverContextId == null || group.worldId == null) return;
        cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
        if (app != null && app.clientMultiworldService() != null) {
            app.clientMultiworldService().archiveWorldFromSeedcracker(group.serverContextId, group.worldId);
        }
    }

    private static void syncWorldSelectionToPereira(WorldDataGroup group) {
        if (group.serverContextId == null || group.worldId == null) return;
        cn.net.rms.confluxmap.ConfluxMapClient app = cn.net.rms.confluxmap.ConfluxMapClient.get();
        if (app != null && app.clientMultiworldService() != null) {
            app.clientMultiworldService().selectWorldFromSeedcracker(group.serverContextId, group.worldId);
        }
    }

    public synchronized void setGroupDimension(String groupId, String dimensionId) {
        WorldDataGroup group = requireGroup(groupId);
        group.dimensionId = dimensionId;
        saveGroups();
        markAnalysisDirty();
    }

    public synchronized void deleteGroup(String groupId) {
        WorldDataGroup deleted = requireGroup(groupId);
        deleted.archived = true;
        if (groupId.equals(activeGroupId)) {
            activeGroupId = groups.stream().filter(group -> !group.archived)
                .map(group -> group.id).findFirst().orElse(null);
            for (WorldDataGroup group : groups) group.active = !group.archived && group.id.equals(activeGroupId);
            WorldDataGroup next = requireOptionalGroup(activeGroupId);
            if (activeBlock != null && next != null) {
                activeBlock.worldId = next.worldId;
                persist(activeBlock);
            }
        }
        saveGroups();
        markAnalysisDirty();
        syncWorldArchiveToPereira(deleted);
        WorldDataGroup next = requireOptionalGroup(activeGroupId);
        if (next != null) syncWorldSelectionToPereira(next);
    }

    public synchronized void setBlockDefaultGroup(String blockId, String groupId) {
        WorldDataBlock block = requireBlock(blockId);
        if (groupId != null) requireGroup(groupId);
        String previousGroupId = block.defaultGroupId;
        block.defaultGroupId = groupId;
        normalizeStructureIds(previousGroupId);
        normalizeStructureIds(groupId);
        persist(block);
        rebuildGroupBlockLinks();
        saveGroups();
        markAnalysisDirty();
    }

    /** Removes all stored solver observations owned by one World and rebuilds its analysis from zero. */
    public synchronized int clearWorldData(String groupId) {
        WorldDataGroup world = requireGroup(groupId);
        int clearedStructures = 0;
        for (WorldDataBlock block : blocks) {
            boolean blockChanged = false;
            for (int index = block.observations.size() - 1; index >= 0; index--) {
                StoredObservation observation = block.observations.get(index);
                String effectiveGroupId = observation.groupId == null ? block.defaultGroupId : observation.groupId;
                if (!groupId.equals(effectiveGroupId)) continue;
                if ("feature".equals(observation.kind)) clearedStructures++;
                block.observations.remove(index);
                blockChanged = true;
            }

            boolean blockBelongsToWorld = groupId.equals(block.defaultGroupId)
                || world.worldId != null && world.worldId.equals(block.worldId);
            if (blockChanged || blockBelongsToWorld) {
                DataStorage previous = runtimeStorage.remove(block.id);
                if (previous != null) previous.getTimeMachine().terminate();
                runtimeStorage.put(block.id, createRuntimeStorage(block));
                if (blockChanged) saveBlockDirect(block);
            }
        }

        normalizeStructureIds(groupId);
        rebuildGroupBlockLinks();
        saveGroups();
        markAnalysisDirty();
        rebuildGroupAnalyses();
        return clearedStructures;
    }

    public synchronized void associateBlocks(String groupId, Collection<String> blockIds) {
        requireGroup(groupId);
        for (String blockId : blockIds) requireBlock(blockId);
        for (String blockId : blockIds) setBlockDefaultGroup(blockId, groupId);
    }

    public synchronized void clearBlockGroup(String blockId) {
        setBlockDefaultGroup(blockId, null);
    }

    /** Corrects an imported/unknown dimension without changing the stored observation payloads. */
    public synchronized void setBlockDimension(String blockId, String dimensionId, String dimensionType) {
        WorldDataBlock block = requireBlock(blockId);
        if (dimensionId == null || dimensionId.isBlank() || dimensionType == null || dimensionType.isBlank()) {
            throw new IllegalArgumentException("Dimension id and type are required");
        }
        block.dimensionId = dimensionId;
        block.dimensionType = dimensionType;
        for (StoredObservation observation : block.observations) observation.dimensionId = dimensionId;
        persist(block);
        markAnalysisDirty();
    }

    public synchronized void setObservationGroup(String blockId, String observationId, String groupId) {
        WorldDataBlock block = requireBlock(blockId);
        if (groupId != null) requireGroup(groupId);
        StoredObservation observation = block.observations.stream()
                .filter(item -> item.id.equals(observationId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown observation " + observationId));
        String previousGroupId = observation.groupId == null ? block.defaultGroupId : observation.groupId;
        observation.groupId = groupId;
        String nextGroupId = groupId == null ? block.defaultGroupId : groupId;
        normalizeStructureIds(previousGroupId);
        normalizeStructureIds(nextGroupId);
        persist(block);
        rebuildGroupBlockLinks();
        saveGroups();
        markAnalysisDirty();
    }

    public synchronized void associateObservations(String blockId, Collection<String> observationIds, String groupId) {
        WorldDataBlock block = requireBlock(blockId);
        if (groupId != null) requireGroup(groupId);
        Set<String> ids = Set.copyOf(observationIds);
        Set<String> found = new HashSet<>();
        for (StoredObservation observation : block.observations) if (ids.contains(observation.id)) found.add(observation.id);
        if (!found.equals(ids)) throw new IllegalArgumentException("One or more observations do not belong to block " + blockId);
        Set<String> affectedGroups = new LinkedHashSet<>();
        for (StoredObservation observation : block.observations) {
            if (ids.contains(observation.id)) {
                affectedGroups.add(observation.groupId == null ? block.defaultGroupId : observation.groupId);
                observation.groupId = groupId;
            }
        }
        affectedGroups.add(groupId);
        affectedGroups.forEach(this::normalizeStructureIds);
        persist(block);
        rebuildGroupBlockLinks();
        saveGroups();
        markAnalysisDirty();
    }

    public synchronized String getEffectiveGroupId(String blockId, String observationId) {
        WorldDataBlock block = requireBlock(blockId);
        for (StoredObservation observation : block.observations) {
            if (observation.id.equals(observationId)) {
                return observation.groupId == null ? block.defaultGroupId : observation.groupId;
            }
        }
        throw new IllegalArgumentException("Unknown observation " + observationId);
    }

    public synchronized List<WorldAnalysisContext> getAnalysisContexts() {
        return List.copyOf(analysisContexts.values());
    }

    public synchronized List<WorldAnalysisContext> getAnalysisContexts(String groupId) {
        return analysisContexts.values().stream().filter(context -> java.util.Objects.equals(context.groupId, groupId)).toList();
    }

    public synchronized void analyzeGroupsNow() {
        rebuildGroupAnalyses();
    }

    public synchronized void tick() {
        if (analysisDirty && System.currentTimeMillis() - lastAnalysisRefresh >= 750) rebuildGroupAnalyses();
        for (WorldAnalysisContext context : analysisContexts.values()) context.storage.tick();
    }

    public synchronized void saveBlock(WorldDataBlock block) {
        persist(block);
    }

    public synchronized void saveGroups() {
        try {
            repository.saveGroups(groups);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.error("Could not save world groups", e);
        }
    }

    private DataStorage storageFor(WorldDataBlock block) {
        return runtimeStorage.computeIfAbsent(block.id, ignored -> createRuntimeStorage(block));
    }

    private DataStorage createRuntimeStorage(WorldDataBlock block) {
        DataStorage storage = new DataStorage();
        WorldDataCodec.restore(block, storage);
        storage.setAnalysisEnabled(!isBlockGroupManaged(block));
        storage.setMutationListener(() -> {
            synchronized (WorldDataManager.this) {
                captureForWorld(block, storage);
                persist(block);
                markAnalysisDirty();
            }
        });
        return storage;
    }

    private void persist(WorldDataBlock block) {
        try {
            DataStorage storage = runtimeStorage.get(block.id);
            if (storage != null) captureForWorld(block, storage);
            repository.saveBlock(block);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.error("Could not save data block {}", block.id, e);
        }
    }

    private void captureForWorld(WorldDataBlock block, DataStorage storage) {
        Set<String> existing = new HashSet<>();
        for (StoredObservation observation : block.observations) existing.add(observation.id);
        WorldDataCodec.capture(block, storage);
        WorldDataGroup owner = requireOptionalGroup(block.defaultGroupId);
        if (owner == null && block.worldId != null) owner = findWorld(block.worldId);
        if (owner == null) return;
        for (StoredObservation observation : block.observations) {
            if (!existing.contains(observation.id) && observation.groupId == null) {
                observation.groupId = owner.id;
            }
        }
        normalizeStructureIds(owner.id);
    }

    private void normalizeStructureIds(String groupId) {
        if (groupId == null) {
            for (WorldDataBlock block : blocks) {
                boolean changed = false;
                for (StoredObservation observation : block.observations) {
                    if ("feature".equals(observation.kind) && observation.worldSequenceId != 0
                        && observation.groupId == null && block.defaultGroupId == null) {
                        observation.worldSequenceId = 0;
                        changed = true;
                    }
                }
                if (changed) saveBlockDirect(block);
            }
            return;
        }

        List<WorldStructureRef> structures = new ArrayList<>();
        Set<WorldDataBlock> changedBlocks = new LinkedHashSet<>();
        for (WorldDataBlock block : blocks) {
            for (StoredObservation observation : block.observations) {
                if (!"feature".equals(observation.kind)) continue;
                String effectiveGroupId = observation.groupId == null ? block.defaultGroupId : observation.groupId;
                if (groupId.equals(effectiveGroupId)) {
                    structures.add(new WorldStructureRef(block, observation));
                } else if (effectiveGroupId == null && observation.worldSequenceId != 0) {
                    observation.worldSequenceId = 0;
                    changedBlocks.add(block);
                }
            }
        }
        structures.sort(Comparator
            .comparingInt((WorldStructureRef ref) -> ref.observation.worldSequenceId > 0 ? 0 : 1)
            .thenComparingInt(ref -> ref.observation.worldSequenceId > 0
                ? ref.observation.worldSequenceId : Integer.MAX_VALUE)
            .thenComparingLong(ref -> ref.block.createdAt)
            .thenComparingInt(ref -> ref.observation.chunkX)
            .thenComparingInt(ref -> ref.observation.chunkZ)
            .thenComparing(ref -> ref.observation.type)
            .thenComparing(ref -> ref.observation.id));
        for (int index = 0; index < structures.size(); index++) {
            WorldStructureRef ref = structures.get(index);
            int nextId = index + 1;
            if (ref.observation.worldSequenceId != nextId) {
                ref.observation.worldSequenceId = nextId;
                changedBlocks.add(ref.block);
            }
        }
        for (WorldDataBlock block : changedBlocks) saveBlockDirect(block);
    }

    private void saveBlockDirect(WorldDataBlock block) {
        try {
            repository.saveBlock(block);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.error("Could not save World structure IDs for data block {}", block.id, e);
        }
    }

    private void rebuildGroupAnalyses() {
        analysisDirty = false;
        lastAnalysisRefresh = System.currentTimeMillis();
        for (WorldAnalysisContext context : analysisContexts.values()) context.storage.getTimeMachine().terminate();
        analysisContexts.clear();

        Map<String, List<ObservationSource>> byGroup = new LinkedHashMap<>();
        Map<String, List<ObservationSource>> ungroupedByBlock = new LinkedHashMap<>();
        Map<String, Long> blockHashes = new HashMap<>();
        for (WorldDataBlock block : blocks) {
            for (StoredObservation observation : block.observations) {
                if ("hashed_seed".equals(observation.kind) && observation.payload != null) {
                    try {
                        if (observation.payload.has("hash") && !observation.payload.get("hash").isJsonNull()) {
                            long hash = observation.payload.get("hash").getAsLong();
                            blockHashes.put(block.id, hash);
                        }
                    } catch (RuntimeException e) {
                        LOGGER.warn("Ignoring invalid seed hash observation {} in block {}", observation.id, block.id, e);
                    }
                    break;
                }
            }
        }

        for (WorldDataBlock block : blocks) {
            for (StoredObservation observation : block.observations) {
                String groupId = observation.groupId == null ? block.defaultGroupId : observation.groupId;
                if (!WorldDataCodec.isDimensionCompatible(block, observation)) {
                    LOGGER.warn("Skipping dimension-incompatible {} observation {} in block {} during seed analysis",
                            observation.type, observation.id, block.id);
                    continue;
                }
                if (groupId == null || findGroup(groupId) == null) {
                    ungroupedByBlock.computeIfAbsent(block.id, ignored -> new ArrayList<>())
                            .add(new ObservationSource(block.id, observation, blockHashes.get(block.id)));
                    continue;
                }
                WorldDataGroup group = findGroup(groupId);
                if (group.dimensionId != null && !group.dimensionId.equals(block.dimensionId)) {
                    LOGGER.warn("Skipping {} observation {} because block dimension {} does not match group {} dimension {}",
                            observation.type, observation.id, block.dimensionId, group.id, group.dimensionId);
                    continue;
                }
                byGroup.computeIfAbsent(groupId, ignored -> new ArrayList<>())
                        .add(new ObservationSource(block.id, observation, blockHashes.get(block.id)));
            }
        }

        for (Map.Entry<String, List<ObservationSource>> entry : byGroup.entrySet()) {
            String groupId = entry.getKey();
            List<ObservationSource> sources = entry.getValue();
            Set<Long> hashes = new LinkedHashSet<>();
            for (ObservationSource source : sources) if (source.blockHash != null) hashes.add(source.blockHash);
            Set<String> sourceBlocks = new LinkedHashSet<>();
            for (ObservationSource source : sources) sourceBlocks.add(source.blockId);
            if (sourceBlocks.size() == 1) {
                addAnalysisContext("group:" + groupId + ":block:" + sourceBlocks.iterator().next(), groupId,
                        hashes.stream().findFirst().orElse(null), sources);
            } else {
                Map<Long, List<ObservationSource>> byHash = new LinkedHashMap<>();
                Map<String, List<ObservationSource>> unverifiedByBlock = new LinkedHashMap<>();
                for (ObservationSource source : sources) {
                    if (source.blockHash == null) unverifiedByBlock.computeIfAbsent(source.blockId, ignored -> new ArrayList<>()).add(source);
                    else byHash.computeIfAbsent(source.blockHash, ignored -> new ArrayList<>()).add(source);
                }
                for (Map.Entry<Long, List<ObservationSource>> hashEntry : byHash.entrySet()) {
                    addAnalysisContext("group:" + groupId + ":hash:" + Long.toUnsignedString(hashEntry.getKey()),
                            groupId, hashEntry.getKey(), hashEntry.getValue());
                }
                for (Map.Entry<String, List<ObservationSource>> blockEntry : unverifiedByBlock.entrySet()) {
                    addAnalysisContext("group:" + groupId + ":unverified:" + blockEntry.getKey(),
                            groupId, null, blockEntry.getValue());
                }
            }
        }
        for (Map.Entry<String, List<ObservationSource>> entry : ungroupedByBlock.entrySet()) {
            addAnalysisContext("block:" + entry.getKey() + ":ungrouped", null, blockHashes.get(entry.getKey()), entry.getValue());
        }
    }

    private void addAnalysisContext(String contextId, String groupId, Long hash, List<ObservationSource> sources) {
        DataStorage storage = new DataStorage();
        Set<String> blockIds = new LinkedHashSet<>();
        for (ObservationSource source : sources) {
            WorldDataCodec.restoreObservation(source.observation, storage);
            blockIds.add(source.blockId);
        }
        storage.startDiscovery();
        analysisContexts.put(contextId, new WorldAnalysisContext(contextId, groupId, hash, blockIds, storage));
    }

    private void markAnalysisDirty() {
        analysisDirty = true;
    }

    private void rebuildGroupBlockLinks() {
        for (WorldDataGroup group : groups) group.blockIds.clear();
        for (WorldDataBlock block : blocks) {
            if (block.defaultGroupId != null && findGroup(block.defaultGroupId) != null) findGroup(block.defaultGroupId).blockIds.add(block.id);
            for (StoredObservation observation : block.observations) {
                if (observation.groupId != null && findGroup(observation.groupId) != null) findGroup(observation.groupId).blockIds.add(block.id);
            }
        }
        for (WorldDataBlock block : blocks) updateAnalysisMode(block);
    }

    private boolean isBlockGroupManaged(WorldDataBlock block) {
        return block.defaultGroupId != null || block.observations.stream().anyMatch(observation -> observation.groupId != null);
    }

    private void updateAnalysisMode(WorldDataBlock block) {
        DataStorage storage = runtimeStorage.get(block.id);
        if (storage != null) storage.setAnalysisEnabled(!isBlockGroupManaged(block));
    }

    private WorldDataBlock requireBlock(String blockId) {
        return blocks.stream().filter(block -> block.id.equals(blockId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown block " + blockId));
    }

    private String uniqueBlockId() {
        while (true) {
            String id = UUID.randomUUID().toString();
            if (blocks.stream().noneMatch(block -> block.id.equals(id))) return id;
        }
    }

    private WorldDataGroup requireGroup(String groupId) {
        WorldDataGroup group = findGroup(groupId);
        if (group == null || group.archived) throw new IllegalArgumentException("Unknown world " + groupId);
        return group;
    }

    private WorldDataGroup findGroup(String groupId) {
        if (groupId == null) return null;
        return groups.stream().filter(group -> group.id.equals(groupId)).findFirst().orElse(null);
    }

    private WorldDataGroup requireOptionalGroup(String groupId) {
        return groupId == null ? null : findGroup(groupId);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank() || name.length() > 80) throw new IllegalArgumentException("Group name must be 1 to 80 characters");
        return name.trim();
    }

    private record ObservationSource(String blockId, StoredObservation observation, Long blockHash) {}

    private record WorldStructureRef(WorldDataBlock block, StoredObservation observation) {}
}



