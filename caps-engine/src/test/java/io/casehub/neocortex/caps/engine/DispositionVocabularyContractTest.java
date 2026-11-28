package io.casehub.neocortex.caps.engine;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every canonical term on every axis either changes the agent's CAPS state or is the documented
 * neutral midpoint of its axis; every synonym behaves exactly like its canonical term; unknown
 * terms are reported and treated as neutral.
 */
class DispositionVocabularyContractTest {

    private static CapsTopology topology;
    private static DispositionWeightMapper mapper;

    @BeforeAll
    static void load() {
        topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        mapper = new DispositionWeightMapper(topology);
    }

    private static AgentCapsState only(String axis, String term) {
        DispositionAxes d = switch (axis) {
            case CapsDispositionTerms.SOCIAL_ORIENT -> new DispositionAxes(term, null, null, null, null);
            case CapsDispositionTerms.RULE_FOLLOWING -> new DispositionAxes(null, term, null, null, null);
            case CapsDispositionTerms.RISK_APPETITE -> new DispositionAxes(null, null, term, null, null);
            case CapsDispositionTerms.AUTONOMY -> new DispositionAxes(null, null, null, term, null);
            case CapsDispositionTerms.CONFLICT_MODE -> new DispositionAxes(null, null, null, null, term);
            default -> throw new IllegalArgumentException(axis);
        };
        return mapper.initializeWeights("t", "a", d);
    }

    private static AgentCapsState neutral() {
        return mapper.initializeWeights("t", "a", new DispositionAxes(null, null, null, null, null));
    }

    private static boolean sameState(AgentCapsState a, AgentCapsState b) {
        return a.weights().equals(b.weights()) && a.nodeStates().equals(b.nodeStates());
    }

    @Test
    void everyNonNeutralCanonicalTermChangesTheState() {
        List<String> inert = new ArrayList<>();
        for (String axis : CapsDispositionTerms.AXES) {
            for (String term : CapsDispositionTerms.canonicalTerms(axis)) {
                boolean midpoint = CapsDispositionTerms.midpoint(axis).map(term::equals).orElse(false);
                boolean same = sameState(only(axis, term), neutral());
                if (midpoint != same) {
                    inert.add(axis + "=" + term + (midpoint ? " (midpoint must be neutral)" : " (has no effect)"));
                }
            }
        }
        assertThat(inert).isEmpty();
    }

    @Test
    void canonicalTermsOnAnAxisAreDistinct() {
        for (String axis : CapsDispositionTerms.AXES) {
            List<String> terms = CapsDispositionTerms.canonicalTerms(axis);
            for (int i = 0; i < terms.size(); i++) {
                for (int j = i + 1; j < terms.size(); j++) {
                    assertThat(sameState(only(axis, terms.get(i)), only(axis, terms.get(j))))
                            .as("%s: %s vs %s", axis, terms.get(i), terms.get(j)).isFalse();
                }
            }
        }
    }

    @Test
    void synonymsReachTheSameModifiersAsTheirCanonicalTerm() {
        for (String axis : CapsDispositionTerms.AXES) {
            for (var synonym : CapsDispositionTerms.synonyms(axis).entrySet()) {
                assertThat(sameState(only(axis, synonym.getKey()), only(axis, synonym.getValue())))
                        .as("%s: %s -> %s", axis, synonym.getKey(), synonym.getValue()).isTrue();
            }
        }
    }

    @Test
    void unknownTermsAreReportedAndTreatedAsNeutral() {
        Logger logger = Logger.getLogger(CapsDispositionTerms.class.getName());
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override public void publish(LogRecord r) {records.add(r);}
            @Override public void flush() {}
            @Override public void close() {}
        };
        logger.addHandler(handler);
        try {
            for (String axis : CapsDispositionTerms.AXES) {
                String unknown = "no-such-term-" + axis + "-" + System.nanoTime();
                assertThat(sameState(only(axis, unknown), neutral())).as(axis).isTrue();
                assertThat(records).as(axis).anyMatch(r -> r.getLevel() == Level.WARNING && r.getMessage().contains(unknown));
            }
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    void socialOrientationTermsAreNotAutonomyTerms() {
        assertThat(CapsDispositionTerms.canonical(CapsDispositionTerms.AUTONOMY, "independent")).isEmpty();
        assertThat(CapsDispositionTerms.canonical(CapsDispositionTerms.AUTONOMY, "dependent")).isEmpty();
        assertThat(CapsDispositionTerms.canonical(CapsDispositionTerms.AUTONOMY, "guided")).contains("directed");
    }
}
