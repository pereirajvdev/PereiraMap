package cn.net.rms.confluxmap.core.multiworld;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClientWorldProfileResolverTest {
    @Test
    void seedcrackerWorldIdentityIsPreservedAcrossRenameArchiveAndRestore() {
        final ClientWorldProfileRegistry registry = new ClientWorldProfileRegistry();
        final ClientWorldProfileResolver resolver = new ClientWorldProfileResolver(
            registry, UUID::randomUUID
        );

        final ClientWorldProfile first = resolver.ensureWorld("server-a", "world-02", "over2", null);
        final ClientWorldProfile same = resolver.ensureWorld("server-a", "world-02", "over2", null);
        assertSame(first, same);
        assertEquals("world-02", same.id());
        assertEquals(1, resolver.profiles("server-a").size());

        resolver.rename("server-a", "world-02", "renamed");
        assertEquals("renamed", resolver.profiles("server-a").getFirst().displayName());
        assertTrue(resolver.archiveWorld("server-a", "world-02"));
        assertTrue(resolver.profiles("server-a").isEmpty());

        final ClientWorldProfile restored = resolver.ensureWorld("server-a", "world-02", "renamed", null);
        assertSame(first, restored);
        assertEquals("world-02", restored.id());
        assertEquals(1, resolver.profiles("server-a").size());
    }

    @Test
    void newWorldIdentityDoesNotCrossServerNamespaces() {
        final ClientWorldProfileResolver resolver = new ClientWorldProfileResolver(
            new ClientWorldProfileRegistry(), UUID::randomUUID
        );
        resolver.ensureWorld("server-a", "world-01", "over1", null);

        assertEquals("over1", resolver.ensureWorld("server-b", "world-01", "over1", null).displayName());
        assertEquals(1, resolver.profiles("server-a").size());
        assertEquals(1, resolver.profiles("server-b").size());
        assertNotSame(resolver.profiles("server-a").getFirst(), resolver.profiles("server-b").getFirst());
    }
}
