/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognitive.runtime;

import io.casehub.neocortex.cognition.prompt.BlockTag;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognition.prompt.SectionTier;
import io.casehub.neocortex.mindmap.ConsolidationTraits;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConsolidationCapabilityTest {

    private static final String TENANT = "test-tenant";

    private InMemoryMindMapStore mindMapStore;
    private ConsolidationCapability capability;
    private String cognitiveSubgraph;

    @BeforeEach
    void setUp() {
        mindMapStore = new InMemoryMindMapStore();
        cognitiveSubgraph = mindMapStore.createSubgraph(
            new SubgraphInput("Cognitive", SubgraphTypes.COGNITIVE, null), TENANT);
        capability = new ConsolidationCapability(mindMapStore, false);
        capability.initialize(new CognitiveAvatarContext("agent-1", TENANT,
            io.casehub.neocortex.cognitive.index.CognitiveDefaults.empty("agent-1")));
    }

    @Test
    void rendersGraduatedNodes() {
        mindMapStore.addNode(NodeInput.of("Pattern recognition", cognitiveSubgraph).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.GRADUATED_SUB_THOUGHT)), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNotNull(content);
        assertTrue(content.contains("Pattern recognition"));
    }

    @Test
    void rendersSummaryNodes() {
        mindMapStore.addNode(NodeInput.of("Community overview", cognitiveSubgraph).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.SUMMARY)), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNotNull(content);
        assertTrue(content.contains("Community overview"));
    }

    @Test
    void rendersCuriosityNodes() {
        mindMapStore.addNode(NodeInput.of("Information gap about topology", cognitiveSubgraph).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.CURIOSITY_DESCRIPTION_GENERATED)), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNotNull(content);
        assertTrue(content.contains("topology"));
    }

    @Test
    void groupsByTraitType() {
        mindMapStore.addNode(NodeInput.of("Graduated entity", cognitiveSubgraph).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.GRADUATED_SUB_THOUGHT)), TENANT);
        mindMapStore.addNode(NodeInput.of("Summary node", cognitiveSubgraph).withProperties(Map.of("visibility", "public"))
            .withTraits(Set.of(ConsolidationTraits.SUMMARY)), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNotNull(content);
        assertTrue(content.contains("Graduated entity"));
        assertTrue(content.contains("Summary node"));
    }

    @Test
    void returnsNullWhenNoCognitiveNodes() {
        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNull(content);
    }

    @Test
    void skipsNodesWithoutConsolidationTraits() {
        mindMapStore.addNode(NodeInput.of("Plain node", cognitiveSubgraph), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNull(content);
    }

    @Test
    void rendersOnlyOwnAndPublicNodes_notOwnerless() {
        mindMapStore.addNode(NodeInput.of("Mine", cognitiveSubgraph)
            .withTraits(Set.of(ConsolidationTraits.SUMMARY))
            .withProperties(Map.of("agent-id", "agent-1")), TENANT);
        mindMapStore.addNode(NodeInput.of("Theirs", cognitiveSubgraph)
            .withTraits(Set.of(ConsolidationTraits.SUMMARY))
            .withProperties(Map.of("agent-id", "agent-2")), TENANT);
        mindMapStore.addNode(NodeInput.of("Shared", cognitiveSubgraph)
            .withTraits(Set.of(ConsolidationTraits.SUMMARY))
            .withProperties(Map.of("visibility", "public")), TENANT);
        mindMapStore.addNode(NodeInput.of("Ownerless", cognitiveSubgraph)
            .withTraits(Set.of(ConsolidationTraits.SUMMARY)), TENANT);

        var ctx = new CognitionRenderContext("agent-1", TENANT, null);
        var content = capability.promptSections().getFirst().render(ctx);
        assertNotNull(content);
        assertTrue(content.contains("Mine"));
        assertTrue(content.contains("Shared"));
        assertFalse(content.contains("Theirs"));
        assertFalse(content.contains("Ownerless"));
    }

    @Test
    void inactiveWhenCognitionActive() {
        var inactive = new ConsolidationCapability(mindMapStore, true);
        assertFalse(inactive.isActive());
    }

    @Test
    void activeWhenCognitionNotActive() {
        assertTrue(capability.isActive());
    }

    @Test
    void nameIsConsolidation() {
        assertEquals("consolidation", capability.name());
    }

    @Test
    void blockTagIsConsolidation() {
        assertEquals(BlockTag.CONSOLIDATION, capability.promptSections().getFirst().blockTag());
    }

    @Test
    void sectionTierIsSupplementary() {
        assertEquals(SectionTier.SUPPLEMENTARY, capability.promptSections().getFirst().sectionTier());
    }
}
