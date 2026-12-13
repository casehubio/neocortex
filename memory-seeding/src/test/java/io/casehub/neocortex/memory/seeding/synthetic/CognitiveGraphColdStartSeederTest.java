package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognition.core.ColdStartSeeder;
import io.casehub.neocortex.cognition.core.SeedResult;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CognitiveGraphColdStartSeederTest {

    private static final String TENANT = "tenant-1";

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "agent-1"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @Test
    void seedsEmptyStores() {
        var defaults = createDefaults("agent-1");
        var seeder = createSeeder(defaults);
        var result = seeder.seed("agent-1", TENANT);
        assertFalse(result.alreadySeeded());
        assertTrue(result.memoriesCreated() > 0);
    }

    @Test
    void skipsWhenAlreadySeeded() {
        var defaults = createDefaults("agent-1");
        var seeder = createSeeder(defaults);
        seeder.seed("agent-1", TENANT);
        var result = seeder.seed("agent-1", TENANT);
        assertTrue(result.alreadySeeded());
        assertEquals(0, result.memoriesCreated());
    }

    @Test
    void skipsWhenNoDisposition() {
        var defaults = CognitiveDefaults.empty("agent-1");
        var seeder = createSeeder(EffectiveCognitiveDefaults.forTesting(defaults));
        var result = seeder.seed("agent-1", TENANT);
        assertFalse(result.alreadySeeded());
        assertEquals(0, result.memoriesCreated());
    }

    @Test
    void skipsWhenExistingContent() {
        var defaults = createDefaults("agent-1");
        var memoryStore = new InMemoryMemoryStore(principal);
        memoryStore.store(MemoryInput.of(
                Subject.of("agent", "agent-1"),
                new MemoryDomain("experience"),
                TENANT,
                "Some backstory memory"));
        var seeder = createSeeder(defaults, memoryStore);
        var result = seeder.seed("agent-1", TENANT);
        assertTrue(result.alreadySeeded());
    }

    @Test
    void eachDeclaredAffinityBecomesOneGoal() {
        var descriptor = new DescriptorView("agent-1",
                new DispositionAxes("collaborative", "principled",
                        "bold", "autonomous", "competing"),
                null, null, null, null);
        var affinities = new io.casehub.neocortex.cognitive.index.AffinityProfile(java.util.List.of(
                new io.casehub.neocortex.cognitive.index.SeededAffinity("art", "painting", 0.7, null)), null);
        var defaults = CognitiveDefaults.empty("agent-1")
                .withDescriptor(descriptor)
                .withBehavioralDefaults(new io.casehub.neocortex.cognitive.index.BehavioralDefaults(
                        null, null, null, null, null, affinities, null));
        var mindMapStore = new InMemoryMindMapStore();
        var seeder = new CognitiveGraphColdStartSeeder(
                EffectiveCognitiveDefaults.forTesting(defaults), mindMapStore,
                new InMemoryMemoryStore(principal), new InMemoryCapsEngine(), null);

        seeder.seed("agent-1", TENANT);

        long affinityGoals = mindMapStore.search(
                        io.casehub.neocortex.mindmap.MindMapQuery.of(TENANT, 500))
                .stream()
                .filter(n -> "art".equals(n.properties().get("source-affinity")))
                .count();
        assertEquals(1, affinityGoals);
    }

    private EffectiveCognitiveDefaults createDefaults(String agentId) {
        var descriptor = new DescriptorView(agentId,
                new DispositionAxes("collaborative", "principled",
                        "bold", "autonomous", "competing"),
                null, null, null, null);
        var defaults = CognitiveDefaults.empty(agentId)
                .withDescriptor(descriptor);
        return EffectiveCognitiveDefaults.forTesting(defaults);
    }

    private ColdStartSeeder createSeeder(EffectiveCognitiveDefaults defaults) {
        return createSeeder(defaults, new InMemoryMemoryStore(principal));
    }

    private ColdStartSeeder createSeeder(EffectiveCognitiveDefaults defaults,
                                          CaseMemoryStore memoryStore) {
        var mindMapStore = new InMemoryMindMapStore();
        var capsEngine = new InMemoryCapsEngine();
        return new CognitiveGraphColdStartSeeder(
                defaults, mindMapStore, memoryStore, capsEngine, null);
    }
}
