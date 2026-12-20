package io.casehub.neocortex.cognition.psyche.review.dimensions;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognition.psyche.review.StoreContext;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MindMapDimensionTest {

    private static final String TENANT = "test";
    private InMemoryMindMapStore mindMap;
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
        mindMap = new InMemoryMindMapStore();
        var memory = new InMemoryMemoryStore(principal());
        ctx = new StoreContext(mindMap, memory, new InMemoryCapsEngine(),
                new CognitiveDefaultsRegistry(), TENANT);
    }

    @Test
    void graphStructureExtractIncludesSubgraphTypes() {
        mindMap.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        var doc = new GraphStructureDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("graph-structure");
        assertThat(doc.content()).contains("Graph Structure Review").isNotBlank();
    }

    @Test
    void entityRichnessExtractProducesDocument() {
        mindMap.createSubgraph(new SubgraphInput("People", SubgraphTypes.PERSON, null), TENANT);
        var doc = new EntityRichnessDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("entity-richness");
        assertThat(doc.content()).isNotBlank();
    }

    @Test
    void goalStructureExtractReportsGoals() {
        mindMap.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        var doc = new GoalStructureDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("goal-structure");
        assertThat(doc.content()).contains("Total goals");
    }

    @Test
    void temporalCoherenceExtractProducesDocument() {
        var doc = new TemporalCoherenceDimension().extract(ctx);
        assertThat(doc.dimensionName()).isEqualTo("temporal-coherence");
        assertThat(doc.content()).isNotBlank();
    }

    @Test
    void allDimensionsHaveNonEmptySystemPrompts() {
        assertThat(new GraphStructureDimension().systemPrompt()).isNotBlank();
        assertThat(new EntityRichnessDimension().systemPrompt()).isNotBlank();
        assertThat(new GoalStructureDimension().systemPrompt()).isNotBlank();
        assertThat(new TemporalCoherenceDimension().systemPrompt()).isNotBlank();
    }
}
