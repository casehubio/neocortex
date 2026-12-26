package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Hop check for "experience → consolidation graduation → node": every graduated node carries the
 * agent whose memory it came from, and one agent's experiences neither appear in nor change another
 * agent's graduated nodes.
 */
class ExperienceConsolidationIsolationTest {

    static final String TENANT = "t";

    final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() {return "actor";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return TENANT;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    static String store(InMemoryMemoryStore memory, String agent, String eventType, String text, String subject) {
        var attrs = new HashMap<String, String>();
        attrs.put(ExperienceAttributeKeys.EVENT_TYPE, eventType);
        attrs.put("subject", subject);
        return memory.store(new MemoryInput(Subject.of("agent", agent), ExperienceEvents.DOMAIN, TENANT, null, text, attrs,
                                            Confidence.unknown(0.8), null, null, null, null, null));
    }

    /** Graduates ava's experiences, with or without ben's interleaved; returns ava's node texts. */
    Set<String> avaNodes(boolean withBen, Map<String, String> sourceAgent, List<MindMapNode> out) {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        String[][] ava = {{"observation", "Sam looked tired at the meeting", "Sam"},
                          {"action", "I offered to take over the report", "report"},
                          {"outcome", "The report went out on time", "report"}};
        String[][] ben = {{"observation", "Sam shouted at the courier", "Sam"},
                          {"action", "I refused to cover for Sam", "Sam"},
                          {"outcome", "The courier complained about Sam", "Sam"}};
        for (int i = 0; i < ava.length; i++) {
            sourceAgent.put(store(memory, "ava", ava[i][0], ava[i][1], ava[i][2]), "ava");
            if (withBen) sourceAgent.put(store(memory, "ben", ben[i][0], ben[i][1], ben[i][2]), "ben");
        }
        new ExperienceConsolidationPhase(memory, mindMap, new DefaultGraduationScorer(0, 0.5, 0.5, 1, 1), new DefaultGraduationClassifier(),
                                         0.5, 20, 0).run(TENANT, List.of());
        var nodes = mindMap.search(MindMapQuery.of(TENANT, 1000).withType(SubgraphTypes.COGNITIVE));
        out.addAll(nodes);
        var texts = new TreeSet<String>();
        for (var n : nodes) {
            if ("ava".equals(n.property("agent-id").orElse(null))) texts.add(n.name() + "|" + n.properties());
        }
        return texts;
    }

    @Test
    void everyGraduatedNodeCarriesTheAgentOfItsSourceMemory() {
        var source = new HashMap<String, String>();
        var nodes = new java.util.ArrayList<MindMapNode>();
        avaNodes(true, source, nodes);
        assertThat(nodes).as("graduated nodes").hasSizeGreaterThanOrEqualTo(4);
        for (var n : nodes) {
            String memoryId = n.property("source-memory-id").orElse(null);
            assertThat(memoryId).as(n.name()).isNotNull();
            assertThat(n.property("agent-id").orElse(null)).as(n.name()).isEqualTo(source.get(memoryId));
        }
    }

    @Test
    void anotherAgentsExperiencesNeitherAppearInNorChangeThisAgentsNodes() {
        var alone = avaNodes(false, new HashMap<>(), new java.util.ArrayList<>());
        var together = avaNodes(true, new HashMap<>(), new java.util.ArrayList<>());
        assertThat(alone).isNotEmpty();
        for (String t : together) {
            assertThat(t).doesNotContain("courier").doesNotContain("refused to cover");
        }
        // memory ids and the wall-clock lastObserved differ between runs; everything else must match
        assertThat(strip(together)).isEqualTo(strip(alone));
    }

    static Set<String> strip(Set<String> nodes) {
        var out = new TreeSet<String>();
        for (String n : nodes) {
            out.add(n.replaceAll("(?:recent-)?source-memory-ids?=[^,}]*", "").replaceAll("lastObserved=[^,}]*", ""));
        }
        return out;
    }
}
