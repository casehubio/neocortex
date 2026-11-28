package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Scenario 1: 500 ticks with no observation. Everything stays at baseline, nothing grows, nothing calls a model. */
class S01IdleTest {

    static LongRunPipeline p;
    static Recorder rec;
    static Map<String, Integer> censusAfterFirstTick;
    static Map<String, Integer> censusAtEnd;
    static int nodesAfterFirstTick;

    @BeforeAll
    static void run() {
        p = pipeline(Profiles.NEUTRAL, null);
        p.step(AGENT, MINUTE, null, null);
        censusAfterFirstTick = StateCensus.take(p);
        nodesAfterFirstTick = p.mindMapNodeCount();
        rec = Scenarios.run(p, "s01-idle", 500, MINUTE, Scenarios.idle(), null);
        censusAtEnd = StateCensus.take(p);
        Report.println("S01 census after first tick " + censusAfterFirstTick);
        Report.println("S01 census after 501 ticks " + censusAtEnd);
        Report.println("S01 grown " + StateCensus.grown(censusAfterFirstTick, censusAtEnd));
        Report.println("S01 capability manifest " + p.core.capabilityManifest());
        Report.println("S01 enabled but unwired " + p.core.enabledButUnwired());
    }

    @Test
    void everyRecordedVariableStaysAtItsFirstValue() {
        for (var column : rec.at(0).keySet()) {
            if (column.equals("tick") || column.equals("minutes")) {continue;}
            Object first = rec.at(0).get(column);
            for (int i = 1; i < rec.rows().size(); i++) {
                Object v = rec.at(i).get(column);
                if (first instanceof Double f && v instanceof Double d) {
                    if (Double.isNaN(f) && Double.isNaN(d)) {continue;}
                    assertThat(Math.abs(d - f)).as("%s at row %d", column, i).isLessThan(1e-9);
                } else {
                    assertThat(v).as("%s at row %d", column, i).isEqualTo(first);
                }
            }
        }
    }

    @Test
    void moodSitsAtTheDerivedBaseline() {
        assertThat(rec.lastD("P")).isEqualTo(0.0);
        assertThat(rec.lastD("D")).isEqualTo(0.0);
        // a neutral profile's derived arousal baseline
        assertThat(rec.lastD("A")).isCloseTo(0.1, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void noModelCallsAreMade() {
        assertThat(p.model.totalCalls()).isZero();
    }

    @Test
    void noStateGrowsAfterTheFirstIdleTicks() {
        // one-off: DriveOrchestrator.preTickBaselines gains its entry on the second drive tick
        var grown = StateCensus.grown(censusAfterFirstTick, censusAtEnd);
        assertThat(grown).allSatisfy(g -> assertThat(g).startsWith("DriveOrchestrator.preTickBaselines: 0 -> 1"));
        // the first tick writes one node (the situational personality state); idle ticks add none
        assertThat(nodesAfterFirstTick).isEqualTo(1);
        assertThat(p.mindMapNodeCount()).isEqualTo(nodesAfterFirstTick);
    }
}
