package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.NodeActivity;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.decay.UseDependentConfidenceDecay;
import io.casehub.neocortex.mindmap.decay.UseDependentDecayStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O6: dormancy must follow disuse, not age. A goal created 45 days ago that is still being
 * worked on stays active; one that has not been touched since creation goes dormant.
 */
class GoalDormancyDecayTest {

    private static final String TENANT = "t1";

    @Test
    void anActiveGoalThatIsBeingWorkedOnDoesNotGoDormantFromAge() {
        var raw = new InMemoryMindMapStore();
        var store = new UseDependentDecayStore(raw, UseDependentConfidenceDecay.withDefaults(30.0, Clock.systemUTC()));
        String goals = raw.createSubgraph(new SubgraphInput("Goals", SubgraphTypes.GOAL, null), TENANT);
        Instant created = Instant.now().minus(Duration.ofDays(45));

        String idle = raw.addNode(NodeInput.of("Learn the cello", goals)
                .withConfidence(Confidence.inferred(0.7, created))
                .withProperties(Map.of("status", "active", "urgency", "0.3")), TENANT);
        String worked = raw.addNode(NodeInput.of("Finish the report", goals)
                .withConfidence(Confidence.inferred(0.7, created))
                .withProperties(Map.of("status", "active", "urgency", "0.3")), TENANT);
        String subGoal = raw.addNode(NodeInput.of("Write section 3", goals)
                .withConfidence(Confidence.inferred(0.7, created))
                .withProperties(Map.of("status", "completed")), TENANT);
        raw.addEdge(EdgeInput.of(worked, subGoal, "decomposes-into"), TENANT);

        // Progress on the worked goal (a sub-goal completed) is recorded by goal resolution.
        new GoalResolutionPhase(store, (io.casehub.neocortex.mindmap.CognitiveGoalDecomposer) null,
                                (io.casehub.neocortex.mindmap.GoalLifecycleProvider) null).run(TENANT, List.of());
        assertThat(raw.getNode(worked, TENANT).properties()).containsKey(NodeActivity.LAST_OBSERVED);

        new GoalPrioritizationPhase(store).run(TENANT, List.of());

        assertThat(raw.getNode(worked, TENANT).property("status")).contains("active");
        assertThat(raw.getNode(idle, TENANT).property("status")).contains("dormant");
    }
}
