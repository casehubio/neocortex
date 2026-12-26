package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.platform.api.identity.CurrentPrincipal;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** What the consolidation phases have finished with, read from their saved progress. */
class ConsolidationProgressTest {

    static final String TENANT = "t1";
    final CurrentPrincipal principal = new CurrentPrincipal() {
        @Override public String actorId() {return "actor";}
        @Override public Set<String> groups() {return Set.of();}
        @Override public String tenancyId() {return TENANT;}
        @Override public boolean isCrossTenantAdmin() {return true;}
    };

    String store(InMemoryMemoryStore memory, String subject, String text) {
        return memory.store(MemoryInput.of(Subject.of("agent", "ava"), ExperienceEvents.DOMAIN, TENANT, text)
                                       .withAttributes(Map.of(ExperienceAttributeKeys.EVENT_TYPE, "observation",
                                                              ExperienceAttributeKeys.SUBJECT, subject)));
    }

    List<Memory> all(InMemoryMemoryStore memory) {
        return memory.scan(new MemoryScanRequest(TENANT, ExperienceEvents.DOMAIN.name(), null, null, 1000, null));
    }

    @Test
    void beforeAnyPassNothingIsFinished() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        store(memory, "sam", "Sam helped me");
        var progress = ExperienceConsolidationPhase.progress(mindMap, TENANT);
        assertThat(progress.cursor()).isNull();
        assertThat(all(memory)).allMatch(progress::stillNeeds);
    }

    @Test
    void aPassedMemoryIsFinishedButAPendingOneAndItsEvidenceAreNot() {
        var memory = new InMemoryMemoryStore(principal);
        var mindMap = new InMemoryMindMapStore();
        // corroboration 2: three about sam graduate together; one about lena waits for evidence
        for (int i = 0; i < 3; i++) {store(memory, "sam", "Sam helped me with the harvest (" + i + ")");}
        store(memory, "lena", "Lena welcomed me to her table");
        var phase = new ExperienceConsolidationPhase(memory, mindMap, new DefaultGraduationScorer(2, 0.5, 0.5, 1, 1),
                                                     new DefaultGraduationClassifier(), 0.3, 50, 2);
        phase.run(TENANT, List.of());
        var progress = ExperienceConsolidationPhase.progress(mindMap, TENANT);
        assertThat(progress.cursor()).isNotNull();
        for (var m : all(memory)) {
            boolean lena = "lena".equals(m.attributes().get(ExperienceAttributeKeys.SUBJECT));
            assertThat(progress.stillNeeds(m)).as(m.text()).isEqualTo(lena);
        }
        String later = store(memory, "sam", "Sam helped me again");
        assertThat(all(memory).stream().filter(m -> m.memoryId().equals(later)).findFirst().map(progress::stillNeeds))
                .as("beyond the cursor").contains(true);
    }

    @Test
    void cursorReadersReportTheirCursor() {
        var mindMap = new InMemoryMindMapStore();
        assertThat(SubThoughtConsolidationPhase.cursor(mindMap, TENANT)).isNull();
        assertThat(GoalRecognitionPhase.cursor(mindMap, TENANT)).isNull();
    }
}
