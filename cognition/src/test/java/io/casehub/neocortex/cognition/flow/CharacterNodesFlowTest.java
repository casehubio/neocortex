package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.character.CharacterNodeWriter;
import io.casehub.neocortex.cognition.character.CharacterSource;
import io.casehub.neocortex.cognition.character.EmergentLint;
import io.casehub.neocortex.cognition.character.EmergentLintException;
import io.casehub.neocortex.cognition.character.LintFinding;
import io.casehub.neocortex.cognition.character.LintPolicy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognitive.index.AttachmentProfile;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.PersonalityProfile;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.consolidation.CognitionConsolidationAccess;
import io.casehub.neocortex.session.testing.StubPipelines;
import io.casehub.platform.agent.AgentEvent;
import io.casehub.platform.agent.AgentSession;
import io.casehub.eidos.api.AmpdFacet;
import io.smallrye.mutiny.Multi;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The agent's own character nodes on both assembly paths: the core copies an agent's personality facets (and
 * its attachment profile, when its defaults carry one) into nodes the agent owns, writes no
 * {@code drive-intensity} node and no prose, leaves a host's node alone, and for an emergent character reports
 * authored prose on character nodes as briefing.
 *
 * <p>Ben's descriptor has four facets (Hostility 85, Emotional Lability 85, Suspiciousness 75, Impulsivity 70);
 * Ava's has none.
 */
class CharacterNodesFlowTest {

    private static final Duration STEP = Duration.ofMinutes(10);

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void firstTickWritesTheAgentsOwnFacetNodes_once_ownedByTheAgent(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        assertThat(nodes(h, CharacterNodeWriter.FACET_KIND)).isEmpty();

        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        h.step(AVA, STEP, "cold", "Mara ignored your greeting", "mara");

        var facets = nodes(h, CharacterNodeWriter.FACET_KIND);
        assertThat(facets).extracting(n -> n.properties().get("facet") + "=" + n.properties().get("score"))
                          .containsExactlyInAnyOrder("Hostility=85", "Emotional Lability=85", "Suspiciousness=75", "Impulsivity=70");
        String bensMind = h.mindMap.listSubgraphs(TENANT).stream()
                                   .filter(sg -> ("cognitive-" + BEN).equals(sg.name())).findFirst().orElseThrow().id();
        for (var n : facets) {
            assertThat(NodeOwnership.ownedBy(n, BEN)).as("owned by Ben: %s", n.name()).isTrue();
            assertThat(NodeOwnership.visibleTo(n, AVA)).as("not visible to Ava: %s", n.name()).isFalse();
            assertThat(NodeOwnership.isPublic(n)).isFalse();
            assertThat(n.subgraphId()).isEqualTo(bensMind);
            // structured values only: no prose of any kind
            assertThat(n.properties()).doesNotContainKeys("description", "rel.description");
        }
        // Ava has no facets: nothing is invented for her.
        assertThat(facets).noneMatch(n -> NodeOwnership.ownedBy(n, AVA));
        // Never a drive-intensity node, and no attachment node: the defaults carry no attachment profile.
        assertThat(nodes(h, "drive-intensity")).isEmpty();
        assertThat(nodes(h, CharacterNodeWriter.ATTACHMENT_KIND)).isEmpty();

        // More ticks add nothing.
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        h.step(BEN, STEP, "warm", "Mara thanked you", "mara");
        assertThat(nodes(h, CharacterNodeWriter.FACET_KIND)).hasSize(4);
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aChangedDescriptorUpdatesTheNodesInPlace(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        var before = nodes(h, CharacterNodeWriter.FACET_KIND);

        h.descriptors.put(BEN, FlowHost.descriptor(BEN, "collaborative", "flexible", "bold", "autonomous", "competing", List.of(
                new AmpdFacet("Hostility", 40), new AmpdFacet("Emotional Lability", 85),
                new AmpdFacet("Suspiciousness", 75), new AmpdFacet("Impulsivity", 70))));
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");

        var after = nodes(h, CharacterNodeWriter.FACET_KIND);
        assertThat(after).extracting(MindMapNode::id).containsExactlyInAnyOrderElementsOf(
                before.stream().map(MindMapNode::id).toList());
        assertThat(after).filteredOn(n -> "Hostility".equals(n.properties().get("facet")))
                         .extracting(n -> n.properties().get("score")).containsExactly("40");
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aHostSeededFacetNodeWins(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        String mind = h.mindMap.createSubgraph(new SubgraphInput("cognitive-" + BEN, SubgraphTypes.COGNITIVE, null), TENANT);
        String hostNode = h.mindMap.addNode(NodeInput.of("facet-hostility", mind).withProperties(Map.of(
                "cognitiveKind", "personality-facet", "agent-id", BEN, "facet", "Hostility", "score", "10")), TENANT);

        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");

        var facets = nodes(h, CharacterNodeWriter.FACET_KIND);
        assertThat(facets).hasSize(4);
        var hostility = facets.stream().filter(n -> "Hostility".equals(n.properties().get("facet"))).toList();
        assertThat(hostility).hasSize(1);
        assertThat(hostility.get(0).id()).isEqualTo(hostNode);
        assertThat(hostility.get(0).properties().get("score")).isEqualTo("10");
        assertThat(CharacterNodeWriter.ours(hostility.get(0))).isFalse();
    }

    /** Attachment is copied only when the agent's defaults carry it (here: the host's explicit profile). */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void attachmentIsCopiedWhenTheDefaultsCarryIt(FlowHost.Path path) {
        var explicit = CognitiveDefaults.empty(BEN).withPersonalityProfile(
                new PersonalityProfile(null, null, null, new AttachmentProfile("fearful", 0.8, 0.7), List.of()));
        var h = new FlowHost(path, CognitionConfig.all(), true,
                             host -> host.beans.put(EffectiveCognitiveDefaults.class,
                                                    EffectiveCognitiveDefaults.forTesting(host.clock, explicit)),
                             f -> {});

        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        h.step(AVA, STEP, "cold", "Mara ignored your greeting", "mara");
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");

        var attachment = nodes(h, CharacterNodeWriter.ATTACHMENT_KIND);
        assertThat(attachment).hasSize(1);
        var n = attachment.get(0);
        assertThat(n.properties()).containsEntry("style", "fearful").containsEntry("anxiety", "0.8")
                                  .containsEntry("avoidance", "0.7").containsEntry("agent-id", BEN);
        assertThat(NodeOwnership.ownedBy(n, BEN)).isTrue();
        assertThat(NodeOwnership.visibleTo(n, AVA)).isFalse();
    }

    /**
     * Downstream, before and after: the one reader of facet nodes is the drive-description phase, which runs
     * only for an agent with a host-seeded drive node. With such a node and no formation memories it made no
     * model call before the agent's facet nodes existed; with them it makes one, and the facets are in it.
     */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void theDriveDescriptionPhaseNowHasFacetsToRead(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        h.core.setCharacterSource(CharacterSource.BRIEFED);   // a host that seeds drives is running a briefed character
        String mind = h.mindMap.createSubgraph(new SubgraphInput("cognitive-" + BEN, SubgraphTypes.COGNITIVE, null), TENANT);
        h.mindMap.addNode(NodeInput.of("recognition", mind).withProperties(Map.of(
                "cognitiveKind", "drive-intensity", "agent-id", BEN, "drive-type", "recognition", "intensity", "0.8")), TENANT);
        var prompts = new ArrayList<String>();
        var phase = CognitionConsolidationAccess.driveDescription(h.mindMap);
        phase.setClock(h.clock);
        phase.setSessionPipeline(StubPipelines.create(init -> new AgentSession() {
            @Override
            public Multi<AgentEvent> query(String userPrompt) {
                prompts.add(userPrompt);
                return Multi.createFrom().items(new AgentEvent.TextDelta("{\"description\": \"A tightness under the ribs.\"}"));
            }

            @Override
            public io.smallrye.mutiny.Uni<Void> interrupt() {return io.smallrye.mutiny.Uni.createFrom().voidItem();}

            @Override
            public void close(Duration timeout) {}
        }));

        phase.run(TENANT, List.of());
        assertThat(prompts).as("before the first tick: no facet nodes, no formation memories, nothing to describe").isEmpty();

        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        phase.run(TENANT, List.of());

        assertThat(prompts).as("after the first tick").hasSize(1);
        assertThat(prompts.get(0)).contains("Personality profile:").contains("Hostility: 85/100").contains("Impulsivity: 70/100");
        // The facets are listed once each, and the prompt carries no attachment line.
        assertThat(prompts.get(0).split("Hostility:", -1)).hasSize(2);
        assertThat(prompts.get(0)).doesNotContain("Attachment:");
    }

    // ------------------------------------------------------------------ the lint

    /** Structured values pass; authored prose on an emergent agent's character nodes is a briefing finding. */
    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void emergent_authoredProseOnCharacterNodesIsBriefing(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all(), true);
        assertThat(h.core.characterSource()).isEqualTo(CharacterSource.EMERGENT);
        String mind = h.mindMap.createSubgraph(new SubgraphInput("cognitive-" + BEN, SubgraphTypes.COGNITIVE, null), TENANT);
        h.mindMap.addNode(NodeInput.of("attachment-style", mind).withProperties(Map.of(
                "cognitiveKind", "attachment-style", "agent-id", BEN, "style", "dismissive", "anxiety", "0.2", "avoidance", "0.8")), TENANT);
        h.mindMap.addNode(NodeInput.of("rel-ben-mara", mind).withProperties(Map.of(
                "cognitiveKind", "relational-schema", "agent-id", BEN, "target-id", "mara", "rel.role", "rival")), TENANT);
        h.core.setEmergentLint(LintPolicy.FAIL);

        // Structured host values and the core's own facet copy: clean, the tick runs.
        h.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
        assertThat(EmergentLint.checkCharacterNodes(allCharacterNodes(h)).findings()).isEmpty();

        // The host now adds prose: a worded motive, and a worded relationship.
        h.mindMap.addNode(NodeInput.of("recognition", mind).withProperties(Map.of(
                "cognitiveKind", "drive-intensity", "agent-id", BEN, "drive-type", "recognition", "intensity", "0.8",
                "description", "You need the room to see that you were right all along")), TENANT);
        h.mindMap.addNode(NodeInput.of("rel-ben-cal", mind).withProperties(Map.of(
                "cognitiveKind", "relational-schema", "agent-id", BEN, "target-id", "cal", "rel.role", "ally",
                "rel.description", "Cal covered for you once and you owe him")), TENANT);

        var report = EmergentLint.checkCharacterNodes(allCharacterNodes(h));
        assertThat(report.isClean()).isFalse();
        assertThat(report.findings()).allMatch(f -> f.rule() == LintFinding.Rule.CHARACTER_NODE_PROSE
                                                    && f.kind() == LintFinding.Kind.BRIEFING);
        assertThat(report.findings()).extracting(LintFinding::where).containsExactlyInAnyOrder(
                "drive-intensity[ben/recognition].description", "relational-schema[ben/rel-ben-cal].rel.description");

        // At run time: a new emergent agent whose character nodes carry prose is refused under FAIL ...
        var h2 = new FlowHost(path, CognitionConfig.all(), true);
        String mind2 = h2.mindMap.createSubgraph(new SubgraphInput("cognitive-" + BEN, SubgraphTypes.COGNITIVE, null), TENANT);
        h2.mindMap.addNode(NodeInput.of("recognition", mind2).withProperties(Map.of(
                "cognitiveKind", "drive-intensity", "agent-id", BEN, "drive-type", "recognition", "intensity", "0.8",
                "description", "You need the room to see that you were right all along")), TENANT);
        h2.core.setEmergentLint(LintPolicy.FAIL);
        assertThatThrownBy(() -> h2.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara"))
                .isInstanceOf(EmergentLintException.class).hasMessageContaining("CHARACTER_NODE_PROSE");
        // ... again on the next tick (the refusal is not a one-off), and Ava, who has no such nodes, is not.
        assertThatThrownBy(() -> h2.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara"))
                .isInstanceOf(EmergentLintException.class);
        h2.step(AVA, STEP, "cold", "Mara ignored your greeting", "mara");

        // A briefed pipeline is not checked: authored motives are what briefed means.
        h2.core.setCharacterSource(CharacterSource.BRIEFED);
        h2.step(BEN, STEP, "cold", "Mara ignored your greeting", "mara");
    }

    private static List<MindMapNode> nodes(FlowHost h, String kind) {
        return h.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.COGNITIVE)
                                            .withPropertyFilter("cognitiveKind", kind));
    }

    private static List<MindMapNode> allCharacterNodes(FlowHost h) {
        var out = new ArrayList<MindMapNode>();
        for (String kind : CharacterNodeWriter.CHARACTER_KINDS) {out.addAll(nodes(h, kind));}
        return out;
    }
}
