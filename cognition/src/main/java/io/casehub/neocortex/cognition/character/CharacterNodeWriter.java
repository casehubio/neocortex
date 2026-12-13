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
package io.casehub.neocortex.cognition.character;

import io.casehub.neocortex.cognitive.AgentVisibility;
import io.casehub.neocortex.cognitive.index.AttachmentProfile;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.SubgraphUtils;
import io.casehub.platform.api.identity.PrincipalId;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Writes the part of an agent's "character nodes" that the agent already is: its personality facets and, when
 * its cognitive defaults carry one, its attachment profile, as MindMap nodes in the agent's own cognitive
 * subgraph ({@code cognitive-<agentId>}).
 *
 * <h2>What it does</h2>
 * For each {@link PersonalityFacet} it is given it keeps one node of kind {@value #FACET_KIND} with the
 * properties {@code facet} (the facet's name) and {@code score} (the facet's score on the 0–100 scale the node
 * form uses; the in-memory form is 0–1, so the value is the same number with the decimal point moved). For an
 * {@link AttachmentProfile} it keeps one node of kind {@value #ATTACHMENT_KIND} with {@code style},
 * {@code anxiety} and {@code avoidance}. The values come from the same place the rest of the pipeline reads
 * them ({@code EffectiveCognitiveDefaults.restingFor}: the descriptor's facets, the host's explicit profile).
 * Nothing is computed, estimated or defaulted here: a facet the agent does not have gets no node, and an agent
 * with no attachment profile gets no attachment node (the derivation engine derives none, so by default there
 * is none; it stays host-supplied).
 *
 * <p>Every node is owned by the agent it describes ({@code agent-id} and the agent principal), is not public,
 * and carries {@value #SOURCE_PROPERTY}={@value #SOURCE_DESCRIPTOR} so a later run can tell its own nodes from
 * a host's. A re-run updates its own nodes in place and never adds a second node for the same facet. A node a
 * host seeded for the same agent and facet (one without the marker) is the host's: it is left as it is and no
 * second node is written beside it. Nothing is ever deleted.
 *
 * <h2>What it deliberately does not do</h2>
 * <ul>
 *   <li><b>No {@code drive-intensity} nodes.</b> Where an emergent character's motives come from is undecided
 *       (docs/research/2026-12-13-where-character-motives-come-from.md): no published list of motives was
 *       found to be agreed, and trait-to-motive links are reported as modest, so a motive profile computed
 *       from traits would claim more than the literature seen supports. The four drive axes the core does
 *       compute already reach appraisal through the drive profile; written as nodes they would reach it a
 *       second time (one signal acting twice in one process).</li>
 *   <li><b>No prose.</b> No {@code description}, no relationship text, no generated wording. For an emergent
 *       character authored prose on a character node is briefing ({@link EmergentLint#checkCharacterNodes});
 *       this writer must not be a way around that.</li>
 *   <li><b>No {@code relational-schema} nodes.</b> What an agent thinks of another person is written from its
 *       own experience as an overlay ({@code RelationalSchemaWriter}).</li>
 *   <li><b>No tracking of lived drift.</b> The copy is taken when the agent is first ticked and again when its
 *       descriptor's disposition changes; the slow lived change of resting facets between those moments is
 *       not copied.</li>
 * </ul>
 *
 * <h2>What reads the nodes</h2>
 * One reader: {@code DriveDescriptionGenerationPhase} lists them in the prompt of the sub-model that words a
 * character drive. It runs only for agents with host-seeded {@code drive-intensity} nodes, so for a character
 * with no drive nodes these nodes change nothing. No reader applies a facet node to a number the derivation
 * engine already derived from the same facet, so no trait acts twice through them.
 *
 * <p>Provenance: engineering choice. The writer makes no claim about minds: it copies values the agent already
 * has into the form an existing reader expects, under the isolation rule (every node has an owner; only the
 * host writes public content). Unit conversion (0–1 to 0–100) is exact, not a model.
 */
public final class CharacterNodeWriter {

    public static final String KIND_PROPERTY = "cognitiveKind";
    public static final String FACET_KIND = "personality-facet";
    public static final String ATTACHMENT_KIND = "attachment-style";
    /** Marks a node this writer wrote; a node of these kinds without it is the host's. */
    public static final String SOURCE_PROPERTY = "character-node-source";
    public static final String SOURCE_DESCRIPTOR = "agent-descriptor";
    /** MindMap provenance string of the nodes (who wrote the node, not the provenance of a rule). */
    public static final String NODE_PROVENANCE = "character-node-writer";

    private CharacterNodeWriter() {}

    /**
     * Writes or updates the agent's own facet and attachment nodes. Does nothing (and creates no subgraph)
     * when there is nothing to copy.
     *
     * @return the number of nodes added or updated
     */
    public static int writeOwn(MindMapStore store, String tenantId, String agentId,
                               @Nullable List<PersonalityFacet> facets, @Nullable AttachmentProfile attachment) {
        boolean hasFacets = facets != null && !facets.isEmpty();
        boolean hasAttachment = attachment != null && attachment.style() != null && !attachment.style().isBlank();
        if (!hasFacets && !hasAttachment) {return 0;}

        String subgraph = SubgraphUtils.cognitiveSubgraphOf(store, tenantId, agentId);
        if (subgraph == null) {
            subgraph = SubgraphUtils.ensureNamedSubgraph(store, "cognitive-" + agentId, SubgraphTypes.COGNITIVE, tenantId);
        }
        int changed = 0;
        if (hasFacets) {
            var existing = new LinkedHashMap<String, MindMapNode>();
            for (var n : owned(store, tenantId, agentId, FACET_KIND)) {
                String name = n.properties().get("facet");
                // A host node wins over one of ours for the same facet, whichever the store returns first.
                if (name != null) {existing.merge(key(name), n, (a, b) -> ours(a) ? b : a);}
            }
            for (var facet : facets) {
                if (facet.facet() == null || facet.facet().isBlank()) {continue;}
                var props = Map.of("facet", facet.facet(), "score", percent(facet.score()));
                changed += put(store, tenantId, agentId, subgraph, Map.of("cognitiveKind", "personality-facet"),
                               "facet-" + key(facet.facet()).replace(' ', '-'), existing.get(key(facet.facet())), props);
            }
        }
        if (hasAttachment) {
            MindMapNode existing = null;
            for (var n : owned(store, tenantId, agentId, ATTACHMENT_KIND)) {
                if (existing == null || ours(existing)) {existing = n;}
            }
            var props = Map.of("style", attachment.style(),
                               "anxiety", String.valueOf(attachment.anxiety()),
                               "avoidance", String.valueOf(attachment.avoidance()));
            changed += put(store, tenantId, agentId, subgraph, Map.of("cognitiveKind", "attachment-style"),
                           ATTACHMENT_KIND, existing, props);
        }
        return changed;
    }

    /** True for a node this writer wrote. */
    public static boolean ours(MindMapNode node) {
        return SOURCE_DESCRIPTOR.equals(node.properties().get(SOURCE_PROPERTY));
    }

    private static int put(MindMapStore store, String tenantId, String agentId, String subgraph, Map<String, String> kind,
                           String name, @Nullable MindMapNode existing, Map<String, String> values) {
        if (existing != null) {
            if (!ours(existing)) {return 0;}                 // the host's node: never overwritten
            boolean same = values.entrySet().stream()
                                 .allMatch(e -> e.getValue().equals(existing.properties().get(e.getKey())));
            if (same) {return 0;}
            store.updateNode(existing.id(), NodeUpdate.empty().withPropertiesToSet(values), tenantId);
            return 1;
        }
        var props = new LinkedHashMap<String, String>(values);
        props.putAll(kind);
        props.put(AgentVisibility.AGENT_ID, agentId);
        props.put(SOURCE_PROPERTY, SOURCE_DESCRIPTOR);
        store.addNode(NodeInput.of(name, subgraph)
                               .withPrincipalId(PrincipalId.agent(agentId))
                               .withProvenance(NODE_PROVENANCE)
                               .withProperties(Map.copyOf(props)), tenantId);
        return 1;
    }

    /** The agent's nodes of one kind; the owner is in the query, so another agent's volume cannot hide them. */
    private static List<MindMapNode> owned(MindMapStore store, String tenantId, String agentId, String kind) {
        return store.search(MindMapQuery.of(tenantId, 2000).withType(SubgraphTypes.COGNITIVE)
                                        .withPropertyFilter(KIND_PROPERTY, kind)
                                        .withPropertyFilter(AgentVisibility.AGENT_ID, agentId));
    }

    private static String key(String facetName) {return facetName.strip().toLowerCase(Locale.ROOT);}

    /** A 0–1 score in the node form's 0–100 scale: the same number, exactly, with no trailing zeros. */
    static String percent(double score) {
        var v = BigDecimal.valueOf(score).movePointRight(2).stripTrailingZeros();
        return v.scale() < 0 ? v.setScale(0).toPlainString() : v.toPlainString();
    }

    /** The node kinds that describe a character and that a host may seed. */
    public static final Set<String> CHARACTER_KINDS =
            Set.of("drive-intensity", FACET_KIND, ATTACHMENT_KIND, "relational-schema");
}
