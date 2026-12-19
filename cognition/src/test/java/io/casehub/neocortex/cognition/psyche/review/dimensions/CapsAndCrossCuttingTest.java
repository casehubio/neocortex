package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognition.psyche.review.DimensionGrade;
import io.casehub.neocortex.cognition.psyche.review.Grade;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CapsAndCrossCuttingTest {

    private static final String TENANT = "test";

    private static CurrentPrincipal principal() {
        return new CurrentPrincipal() {
            @Override public String actorId() { return "actor"; }
            @Override public Set<String> groups() { return Set.of(); }
            @Override public String tenancyId() { return TENANT; }
            @Override public boolean isCrossTenantAdmin() { return true; }
        };
    }

    @Test
    void capsCoherenceExtractsTopologyInfo() {
        var ctx = new StoreContext(new InMemoryMindMapStore(),
                new InMemoryMemoryStore(principal()), new InMemoryCapsEngine(),
                new CognitiveDefaultsRegistry(), TENANT);
        var doc = new CapsCoherenceDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("caps-coherence");
        assertThat(doc.content()).contains("Topology").isNotBlank();
    }

    @Test
    void crossCuttingExtractIncludesAllDimensionSummaries() {
        var grades = List.of(
                new DimensionGrade("graph-structure", Grade.STRONG, List.of(), "clean graph"),
                new DimensionGrade("entity-richness", Grade.WEAK, List.of(), "thin entities"));
        var doc = new CrossCuttingDimension().extract(grades);
        assertThat(doc.dimensionName()).isEqualTo("cross-cutting");
        assertThat(doc.content()).contains("graph-structure");
        assertThat(doc.content()).contains("entity-richness");
    }

    @Test
    void crossCuttingSystemPromptMentionsAllFourChecks() {
        var prompt = new CrossCuttingDimension().systemPrompt();
        assertThat(prompt).containsIgnoringCase("caps");
        assertThat(prompt).containsIgnoringCase("affect");
        assertThat(prompt).containsIgnoringCase("goal");
        assertThat(prompt).containsIgnoringCase("relationship");
    }

    @Test
    void capsCoherenceHasSystemPrompt() {
        assertThat(new CapsCoherenceDimension().systemPrompt()).isNotBlank();
    }
}
