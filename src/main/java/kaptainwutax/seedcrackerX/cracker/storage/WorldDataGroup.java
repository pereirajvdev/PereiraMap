package kaptainwutax.seedcrackerX.cracker.storage;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** A user-defined logical world used to explicitly select compatible data blocks. */
public final class WorldDataGroup {
    public String id;
    /** Stable identity shared with PereiraMap's World record. Null on unlinked legacy worlds. */
    public String worldId;
    /** PereiraMap server/profile namespace; null for legacy or offline Seedcracker worlds. */
    public String serverContextId;
    /** Soft deletion keeps structures and observations recoverable. */
    public boolean archived;
    /** Persisted warning when a legacy same-name record could not be safely linked. */
    public String migrationConflict;
    public String name;
    public String dimensionId;
    public long createdAt;
    public boolean active;
    public Set<String> blockIds = new LinkedHashSet<>();

    public WorldDataGroup() {
        this(UUID.randomUUID().toString(), "New group", null, System.currentTimeMillis());
    }

    public WorldDataGroup(String id, String name, String dimensionId, long createdAt) {
        this.id = id;
        this.worldId = id;
        this.name = name;
        this.dimensionId = dimensionId;
        this.createdAt = createdAt;
        this.blockIds = new LinkedHashSet<>();
    }
}


