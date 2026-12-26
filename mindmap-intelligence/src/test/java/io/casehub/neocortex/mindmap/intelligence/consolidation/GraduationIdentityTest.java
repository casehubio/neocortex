package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Graduation produces knowledge: one node per proposition (agent, what it is about, kind,
 * valence sign, and the proposition by the corroboration test), strengthened by further
 * evidence instead of copied.
 */
class GraduationIdentityTest {

    private static final String TENANT = "t";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC);

    private InMemoryMemoryStore memory;
    private InMemoryMindMapStore mindMap;

    private final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() { return "actor"; }
        @Override public Set<String> groups() { return Set.of(); }
        @Override public String tenancyId() { return TENANT; }
        @Override public boolean isCrossTenantAdmin() { return true; }
    };

    @BeforeEach
    void setUp() {
        memory = new InMemoryMemoryStore(principal);
        mindMap = new InMemoryMindMapStore();
    }

    private ExperienceConsolidationPhase phase(TextSimilarityCorroborator ts) {
        var p = new ExperienceConsolidationPhase(memory, mindMap, new DefaultGraduationScorer(2, 0.5, 0.5, 1, 1),
                                                 new DefaultGraduationClassifier(), 0.3, 50, 2, ts);
        p.setClock(CLOCK);
        return p;
    }

    private String store(String agent, String eventType, String text, Map<String, String> attrs, Double pleasure) {
        var a = new HashMap<>(attrs);
        a.put(ExperienceAttributeKeys.EVENT_TYPE, eventType);
        return memory.store(new MemoryInput(Subject.of("agent", agent), ExperienceEvents.DOMAIN, TENANT, null, text, a,
                                            Confidence.unknown(0.6), pleasure, null, null, null, null));
    }

    private List<MindMapNode> nodes() {
        return mindMap.search(MindMapQuery.of(TENANT, 1000).withType(SubgraphTypes.COGNITIVE)).stream()
                      .filter(n -> n.property("source-memory-id").isPresent()).toList();
    }

    @Test
    void similarExperiencesBecomeOneNodeWithTheirCountAndRaisedConfidence() {
        for (int i = 0; i < 4; i++) {
            store("a1", "outcome", "the negotiation worked " + i,
                  Map.of(ExperienceAttributeKeys.RESULT, "success", ExperienceAttributeKeys.CAPABILITY, "negotiate"), null);
        }
        phase(null).run(TENANT, List.of());

        assertThat(nodes()).hasSize(1);
        var node = nodes().get(0);
        assertThat(node.property(NodeActivity.OBSERVATION_COUNT)).hasValue("4");
        // INFERRED starts at 0.7; four observations raise it by the scorer's noisy-OR.
        assertThat(node.confidence().value()).isGreaterThan(0.7)
                .isEqualTo(ExperienceConsolidationPhase.knowledgeConfidence(
                        io.casehub.neocortex.cognitive.ConfidenceOrigin.INFERRED, 4));
    }

    @Test
    void furtherEvidenceStrengthensTheNodeInsteadOfCopyingIt() {
        for (int i = 0; i < 3; i++) {
            store("a1", "observation", "Sam helped me " + i, Map.of("subject", "sam"), null);
        }
        var p = phase(null);
        p.run(TENANT, List.of());
        assertThat(nodes()).hasSize(1);
        double scoreBefore = Double.parseDouble(nodes().get(0).property("graduation-score").orElseThrow());

        for (int i = 3; i < 15; i++) {
            store("a1", "observation", "Sam helped me " + i, Map.of("subject", "sam"), null);
        }
        p.run(TENANT, List.of());

        assertThat(nodes()).hasSize(1);
        var node = nodes().get(0);
        assertThat(node.property(NodeActivity.OBSERVATION_COUNT)).hasValue("15");
        assertThat(node.property(NodeActivity.LAST_OBSERVED)).hasValue(CLOCK.instant().toString());
        assertThat(node.property(ExperienceConsolidationPhase.RECENT_SOURCES).orElseThrow().split(","))
                .hasSize(ExperienceConsolidationPhase.MAX_RECENT_SOURCES);
        assertThat(Double.parseDouble(node.property("graduation-score").orElseThrow())).isGreaterThan(scoreBefore);
    }

    @Test
    void oppositeValenceAboutTheSamePersonStaysTwoNodes() {
        for (int i = 0; i < 3; i++) {
            store("a1", "observation", "Mara helped me " + i, Map.of("subject", "mara", "emotion-type", "GRATITUDE"), null);
            store("a1", "observation", "Mara insulted me " + i, Map.of("subject", "mara", "emotion-type", "ANGER"), null);
        }
        phase(null).run(TENANT, List.of());

        assertThat(nodes()).hasSize(2);
        assertThat(nodes()).extracting(n -> n.property(ExperienceConsolidationPhase.VALENCE_SIGN).orElse(""))
                           .containsExactlyInAnyOrder("positive", "negative");
        assertThat(nodes()).allSatisfy(n -> assertThat(n.property(NodeActivity.OBSERVATION_COUNT)).hasValue("3"));
    }

    @Test
    void padPleasureSetsTheValenceSign() {
        for (int i = 0; i < 3; i++) {
            store("a1", "observation", "x " + i, Map.of("subject", "lena"), 0.4);
            store("a1", "observation", "y " + i, Map.of("subject", "lena"), -0.4);
        }
        phase(null).run(TENANT, List.of());
        assertThat(nodes()).hasSize(2);
    }

    @Test
    void differentKindsAboutTheSameSubjectAreSeparateNodes() {
        for (int i = 0; i < 3; i++) {
            store("a1", "observation", "Sam is at the forge " + i, Map.of("subject", "sam"), null);
            store("a1", "action", "I asked Sam for help " + i, Map.of("subject", "sam"), null);
        }
        phase(null).run(TENANT, List.of());
        assertThat(nodes()).extracting(n -> n.property("cognitiveKind").orElse(""))
                           .containsExactlyInAnyOrder("belief", "intention");
    }

    @Test
    void withTextSimilarityDifferentPropositionsAboutOnePersonAreDifferentNodes() {
        var ts = new TextSimilarityCorroborator(null, 0.8, 0.5);
        for (int i = 0; i < 3; i++) {
            store("a1", "observation", "Sam fixed the broken plough today", Map.of("subject", "sam"), null);
            store("a1", "observation", "Sam sings loudly in the tavern", Map.of("subject", "sam"), null);
        }
        phase(ts).run(TENANT, List.of());
        assertThat(nodes()).hasSize(2);
        assertThat(nodes()).allSatisfy(n -> assertThat(n.property(NodeActivity.OBSERVATION_COUNT)).hasValue("3"));

        store("a1", "observation", "Sam fixed the broken plough again today", Map.of("subject", "sam"), null);
        phase(ts).run(TENANT, List.of());
        assertThat(nodes()).hasSize(2);
        assertThat(nodes()).extracting(n -> n.property(NodeActivity.OBSERVATION_COUNT).orElse(""))
                           .containsExactlyInAnyOrder("3", "4");
    }

    @Test
    void aSingleUncorroboratedObservationIsNotKnowledge() {
        store("a1", "observation", "Bob looked at me", Map.of("subject", "bob"), null);
        phase(null).run(TENANT, List.of());
        assertThat(nodes()).isEmpty();
    }

    @Test
    void formativeMemoriesStayExemptAndOneEach() {
        for (int i = 0; i < 2; i++) {
            var a = new HashMap<String, String>();
            a.put(ExperienceAttributeKeys.EVENT_TYPE, "formative");
            a.put(io.casehub.neocortex.memory.experience.FormativeAttributeKeys.SALIENCE_MULTIPLIER, "1.0");
            a.put(io.casehub.neocortex.memory.experience.FormativeAttributeKeys.CATALOGUE_ENTRY_ID, "e");
            memory.store(new MemoryInput(Subject.of("agent", "a1"), ExperienceEvents.DOMAIN, TENANT, null,
                                         "formative " + i, a, Confidence.unknown(0.9), null, null, null, null, null));
        }
        phase(null).run(TENANT, List.of());
        assertThat(nodes()).hasSize(2);
    }
}
