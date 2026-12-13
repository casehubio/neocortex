package io.casehub.neocortex.memory.inmem;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryOrder;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.testing.CaseMemoryStoreContractTest;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryMemoryStoreTest extends CaseMemoryStoreContractTest {

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId()             { return "actor"; }
        @Override public Set<String> groups()         { return Set.of(); }
        @Override public String tenancyId()           { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return false; }
    };

    private InMemoryMemoryStore sut;

    @BeforeEach
    void setUp() {
        sut = new InMemoryMemoryStore(principal);
    }

    @Override
    protected CaseMemoryStore store() {
        return sut;
    }

    // In-mem specific: question + CHRONOLOGICAL does substring filter (adapter behaviour, not contract)
    @Test
    void query_with_question_filters_by_text_containment() {
        sut.store(input("the cat sat on the mat"));
        sut.store(input("the dog barked loudly"));
        var results = sut.query(query().withQuestion("cat"));
        assertEquals(1, results.size());
        assertEquals("the cat sat on the mat", results.get(0).text());
    }

    @Test
    void relevance_order_accepted_without_error() {
        sut.store(input("some text"));
        assertDoesNotThrow(() ->
            sut.query(query().withOrder(MemoryOrder.RELEVANCE).withQuestion("some")));
    }

    @Test
    void eraseEntityAcrossTenants_removes_entity_from_admin_store() {
        // Admin store shares no backing map with sut — tests security gate + return value
        // using a store where the principal IS the admin.
        var adminPrincipal = new CurrentPrincipal() {
            @Override public String actorId()             { return "admin"; }
            @Override public Set<String> groups()         { return Set.of(); }
            @Override public String tenancyId()           { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };
        var adminStore = new InMemoryMemoryStore(adminPrincipal);
        adminStore.store(new MemoryInput("entity-1", DOMAIN, TENANT, null, "data", Map.of(), null, null, null, null));
        int count = adminStore.eraseEntityAcrossTenants("entity-1", Set.of(TENANT));
        assertEquals(1, count);
        assertTrue(adminStore.query(MemoryQuery.forEntity("entity-1", DOMAIN, TENANT)).isEmpty());
    }

    @Test
    void eraseEntityAcrossTenants_requires_cross_tenant_admin() {
        // sut uses the default non-admin principal (isCrossTenantAdmin=false)
        assertThrows(SecurityException.class,
            () -> sut.eraseEntityAcrossTenants("entity-1", Set.of(TENANT)));
    }

    @Test
    void scanByDomain_returnsMatchingMemories() {
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                  TENANT, null, "event one", Map.of(), null, null, null, null, null, null));
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("reflection"),
                                  TENANT, null, "reflect one", Map.of(), null, null, null, null, null, null));
        sut.store(new MemoryInput(Subject.of("agent", "a2"), new MemoryDomain("experience"),
                                  TENANT, null, "event two", Map.of(), null, null, null, null, null, null));

        var result = sut.scan(new MemoryScanRequest(TENANT, "experience", null, null, 100, null));

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(m -> m.domain().name().equals("experience")));
    }

    @Test
    void scanWithCursor_resumesFromAfterMemoryId() {
        String id1 = sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                               TENANT, null, "event one", Map.of(), null, null, null, null, null, null));
        String id2 = sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                               TENANT, null, "event two", Map.of(), null, null, null, null, null, null));
        String id3 = sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                               TENANT, null, "event three", Map.of(), null, null, null, null, null, null));

        var page1 = sut.scan(new MemoryScanRequest(TENANT, "experience", null, null, 2, null));
        assertEquals(2, page1.size());

        var page2 = sut.scan(new MemoryScanRequest(TENANT, "experience", null, null, 2, page1.get(1).memoryId()));
        assertEquals(1, page2.size());
        assertEquals("event three", page2.get(0).text());
    }

    @Test
    void scanWithAttributeFilter_filtersCorrectly() {
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                  TENANT, null, "obs", Map.of("event-type", "observation"), null, null, null, null, null, null));
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                  TENANT, null, "act", Map.of("event-type", "action"), null, null, null, null, null, null));

        var result = sut.scan(new MemoryScanRequest(TENANT, "experience", "event-type", "observation", 100, null));
        assertEquals(1, result.size());
        assertEquals("obs", result.get(0).text());
    }

    @Test
    void scanNoDomain_returnsAllTenantsMemories() {
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("experience"),
                                  TENANT, null, "exp", Map.of(), null, null, null, null, null, null));
        sut.store(new MemoryInput(Subject.of("agent", "a1"), new MemoryDomain("reflection"),
                                  TENANT, null, "ref", Map.of(), null, null, null, null, null, null));

        var result = sut.scan(new MemoryScanRequest(TENANT, null, null, null, 100, null));
        assertEquals(2, result.size());
    }

    /** A scan for one subject counts its limit after the subject rule, in the store and in the SPI default. */
    @Test
    void scanSubject_countsItsLimitAfterTheSubjectRule_soAnotherSubjectsVolumeHidesNothing() {
        sut.store(new MemoryInput(Subject.of("agent", "ava"), new MemoryDomain("experience"),
                                  TENANT, null, "ava old", Map.of(), null, null, null, null, null, null));
        for (int i = 0; i < 450; i++) {
            sut.store(new MemoryInput(Subject.of("agent", "ben"), new MemoryDomain("experience"),
                                      TENANT, null, "ben " + i, Map.of(), null, null, null, null, null, null));
        }
        sut.store(new MemoryInput(Subject.of("agent", "ava"), new MemoryDomain("experience"),
                                  TENANT, null, "ava new", Map.of(), null, null, null, null, null, null));
        var newest = new MemoryScanRequest(TENANT, "experience", null, null, 2, null, null,
                                           MemoryScanRequest.Order.NEWEST_FIRST);
        // A backend with only the plain scan: the SPI default pages through it.
        io.casehub.neocortex.memory.CaseMemoryStore plain = new io.casehub.neocortex.memory.CaseMemoryStore() {
            @Override public String store(MemoryInput input) { return sut.store(input); }
            @Override public java.util.List<io.casehub.neocortex.memory.Memory> query(io.casehub.neocortex.memory.MemoryQuery q) { return sut.query(q); }
            @Override public int erase(io.casehub.neocortex.memory.EraseRequest r) { return sut.erase(r); }
            @Override public java.util.List<io.casehub.neocortex.memory.Memory> scan(MemoryScanRequest r) { return sut.scan(r); }
        };

        for (var store : java.util.List.of(sut, plain)) {
            assertEquals(java.util.List.of("ava new", "ava old"),
                         store.scanSubject(newest, "ava").stream().map(io.casehub.neocortex.memory.Memory::text).toList());
            assertEquals(java.util.List.of("ava old"),
                         store.scanSubject(newest.withOrder(MemoryScanRequest.Order.OLDEST_FIRST).withCursor(null), "ava")
                              .stream().limit(1).map(io.casehub.neocortex.memory.Memory::text).toList());
        }
        assertEquals(2, sut.scan(newest).size());
        assertEquals("ava new", sut.scan(newest).get(0).text());
        assertTrue(sut.scan(newest).get(1).text().startsWith("ben"), "the plain scan is unchanged");
    }
}
