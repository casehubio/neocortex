package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryDimensionTest {

    private static final String TENANT = "test";
    private InMemoryMemoryStore memory;
    private StoreContext ctx;

    private static CurrentPrincipal principal() {
        return new CurrentPrincipal() {
            @Override public String actorId() { return "actor"; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };
    }

    @BeforeEach
    void setUp() {
        memory = new InMemoryMemoryStore(principal());
        ctx = new StoreContext(new InMemoryMindMapStore(), memory,
                new InMemoryCapsEngine(), new CognitiveDefaultsRegistry(), TENANT);
    }

    @Test
    void memoryCoverageReportsDomainCounts() {
        memory.store(MemoryInput.of(Subject.of("unknown", "alice"), new MemoryDomain("experience"),
                TENANT, "experience memory"));
        memory.store(MemoryInput.of(Subject.of("unknown", "alice"), new MemoryDomain("relationship"),
                TENANT, "relationship memory"));
        var doc = new MemoryCoverageDimension().extract(ctx);
        assertThat(doc.content()).contains("experience");
        assertThat(doc.content()).contains("relationship");
    }

    @Test
    void affectTrajectoryExtractsAffectDomain() {
        memory.store(MemoryInput.of(Subject.of("unknown", "alice"), new MemoryDomain("affect"),
                TENANT, "affect state")
                .withAttributes(Map.of("pleasure", "0.5", "arousal", "0.3", "dominance", "0.4")));
        var doc = new AffectTrajectoryDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("affect-trajectory");
        assertThat(doc.content()).contains("0.5");
    }

    @Test
    void relationshipWebExtractsRelationshipDomain() {
        memory.store(MemoryInput.of(Subject.of("unknown", "alice"), new MemoryDomain("relationship"),
                TENANT, "relationship note")
                .withAttribute("other-agent", "bob"));
        var doc = new RelationshipWebDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("relationship-web");
        assertThat(doc.content()).contains("bob");
    }

    @Test
    void allMemoryDimensionsHaveSystemPrompts() {
        assertThat(new MemoryCoverageDimension().systemPrompt()).isNotBlank();
        assertThat(new AffectTrajectoryDimension().systemPrompt()).isNotBlank();
        assertThat(new RelationshipWebDimension().systemPrompt()).isNotBlank();
    }
}
