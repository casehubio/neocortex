package io.casehub.neocortex.cognitive.index;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.ConfidenceOrigin;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Goal-derived subgraph proximity weights must reach TemporalFocus scoring. */
class TemporalFocusSubgraphWeightTest {

    private static final Instant NOW = Instant.parse("2026-09-01T12:00:00Z");

    private static StubNode node(String id, String subgraphType) {
        return new StubNode(id, id, "sg-" + subgraphType, subgraphType,
                            new Confidence(ConfidenceOrigin.STATED, 0.9, NOW), null, NOW, NOW,
                            NOW.plus(2, ChronoUnit.DAYS), null, Set.of(), Set.of(), null, null, null, Map.of(), null, Set.of());
    }

    private static double score(TemporalFocusConfig config, StubNode n) {
        var entry = new TemporalEntry(n.validFrom(), new TemporalSource.FromMindMap(n), "t1", null);
        return TemporalFocus.focus(List.of(entry), NOW, Map.of(), config).get(0).salience();
    }

    @Test
    void careerGoalBoostsUpcomingProjectEvents() {
        var derived = CognitiveDerivationEngine.deriveTemporalFocus(List.of("advance my career"));
        // Store subgraph types are lowercase; derived keys are upper case. The lookup must be case-insensitive.
        double project = score(derived, node("p", "project"));
        double person  = score(derived, node("q", "person"));
        assertThat(project).isGreaterThan(person);
        assertThat(project / score(TemporalFocusConfig.defaults(), node("p", "project"))).isCloseTo(1.3, within(1e-9));
    }

    @Test
    void lookupIsCaseInsensitive() {
        var cfg = TemporalFocusConfig.defaults().withSubgraphProximityWeights(Map.of("PROJECT", 1.3));
        assertThat(cfg.subgraphProximityWeight("project")).isEqualTo(1.3);
        assertThat(cfg.subgraphProximityWeight("Project")).isEqualTo(1.3);
        assertThat(cfg.subgraphProximityWeight("person")).isEqualTo(1.0);
    }
}
