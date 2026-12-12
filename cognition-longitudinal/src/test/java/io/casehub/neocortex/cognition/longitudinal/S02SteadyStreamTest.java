package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.drive.DriveAxis;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 2: a steady mild positive stream and a steady mild negative stream, one exchange a minute for
 * 300 minutes, then 300 quiet minutes. Mood should settle short of the boundary, drives should not pin,
 * the resource pool should reach an equilibrium and recover when the stream stops, CAPS weights should
 * converge.
 */
class S02SteadyStreamTest {

    static final int STREAM = 300, TOTAL = 600;
    static Recorder pos, neg, regulated;
    static LongRunPipeline negPipeline, regulatedPipeline;

    @BeforeAll
    static void run() {
        pos = Scenarios.run(pipeline(Profiles.NEUTRAL, null), "s02-mildpos", TOTAL, MINUTE,
                            steady(MILD_POS, T_MILD_POS, STREAM), "sam");
        negPipeline = pipeline(Profiles.NEUTRAL, null);
        var before = StateCensus.take(negPipeline);
        neg = Scenarios.run(negPipeline, "s02-mildneg", TOTAL, MINUTE, steady(MILD_NEG, T_MILD_NEG, STREAM), "sam");
        var after = StateCensus.take(negPipeline);
        Report.println("S02 neg census grown over 600 ticks " + StateCensus.grown(before, after));
        Report.println("S02 neg CBR records stored (= held before storage by kind) " + negPipeline.cbr.stored()
                       + ", held now " + negPipeline.cbr.held());
 // A stream strong enough to be regulated on every exchange (the mild one is below the
        // regulation target since finding 8 was fixed, so it teaches CAPS nothing).
        regulatedPipeline = pipeline(Profiles.NEUTRAL, null);
        regulated = Scenarios.run(regulatedPipeline, "s02-regulated", TOTAL, MINUTE, steady(AVERSIVE, T_AVERSIVE, STREAM), "mara");
        var copingCounts = new java.util.TreeMap<String, Integer>();
        regulatedPipeline.model.copingLog.forEach(c -> copingCounts.merge(c, 1, Integer::sum));
        Report.println("S02 regulated stream: coping calls " + copingCounts);
        Report.println("S02 regulated stream: regulation log " + regulatedPipeline.model.regulationLog.size()
                       + " largest CAPS weight at 0/100/200/250/300: " + regulated.d(0, "caps_max_w") + " / "
                       + regulated.d(99, "caps_max_w") + " / " + regulated.d(199, "caps_max_w") + " / "
                       + regulated.d(249, "caps_max_w") + " / " + regulated.d(STREAM - 1, "caps_max_w")
                       + "; weight sum at 0/200/300: " + regulated.d(0, "caps_sum_w") + " / "
                       + regulated.d(199, "caps_sum_w") + " / " + regulated.d(STREAM - 1, "caps_sum_w")
                       + "; MindMap nodes after the run " + regulatedPipeline.mindMapNodeCount());
        Report.println("S02 neg model calls " + negPipeline.model.callCounts() + " regulation log size "
                       + negPipeline.model.regulationLog.size() + " memories " + negPipeline.memoryCount()
                       + " mindmap nodes " + negPipeline.mindMapNodeCount());
    }

    static double extreme(Recorder r, String col) {
        return Math.max(Math.abs(r.max(col, 0, STREAM)), Math.abs(r.min(col, 0, STREAM)));
    }

    @Test
    void negativeStreamMoodSettlesShortOfTheBoundary() {
        for (var c : Scenarios.moodColumns()) {
            assertThat(extreme(neg, c)).as(c).isLessThan(0.8);
        }
        // settled: the last 50 stream ticks move by less than 0.01
        assertThat(neg.max("P", STREAM - 50, STREAM) - neg.min("P", STREAM - 50, STREAM)).isLessThan(0.01);
    }

    // Was finding 4 of the audit; fixed by letting an event carry mood at most to its own position.
    @Test
    void positiveStreamMoodSettlesShortOfTheBoundary() {
        for (var c : Scenarios.moodColumns()) {
            assertThat(extreme(pos, c)).as(c).isLessThan(0.8);
        }
    }

    @Test
    void positiveStreamDrivesDoNotPin() {
        assertNoPinnedDrive(pos);
    }

    // Was finding 5 of the audit; fixed by grading affiliation from the time since contact and the share of
    // hostile exchanges (eased with time), instead of a threshold on familiarity.
    @Test
    void negativeStreamDrivesDoNotPin() {
        assertNoPinnedDrive(neg);
        assertThat(neg.lastD("drive_affiliation")).isLessThan(0.5);
    }

    static void assertNoPinnedDrive(Recorder r) {
        for (var axis : DriveAxis.values()) {
            String c = "drive_" + axis.name().toLowerCase();
            int pinned = 0;
            for (int i = 0; i < STREAM; i++) {
                double v = r.d(i, c);
                if (v >= 0.999 || v <= 0.0201) {pinned++;}
            }
            // the 0.02 floor is the idle value of three axes; only count the top
            int top = 0;
            for (int i = 0; i < STREAM; i++) {if (r.d(i, c) >= 0.999) {top++;}}
            assertThat(top).as("%s ticks at 1.0", c).isLessThan(STREAM / 10);
        }
    }

    // Was finding 2 of the audit; fixed by letting the pool recover with the clock.
    @Test
    void resourcePoolReachesEquilibriumAndRecovers() {
        double slope = (neg.d(STREAM - 1, "pool") - neg.d(STREAM - 51, "pool")) / 50;
        assertThat(slope).as("pool slope over the last 50 exchanges").isLessThan(1e-4);
        // isLessThanOrEqualTo (was isLessThan): with regulation effort counted only above the
        // target intensity the mild negative stream (emotions near 0.22) no longer draws on the
        // pool at all, so both values can be 0.
        assertThat(neg.lastD("pool")).as("pool 300 minutes after the stream").isLessThanOrEqualTo(neg.d(STREAM - 1, "pool") / 2);
    }

    // Was finding 6 of the audit. After finding 8 the mild negative stream is no longer regulated, so it
    // taught CAPS nothing and this passed trivially; it now runs on a stream that is regulated on every
    // exchange, and passes because each episode teaches the strategy used toward its effectiveness.
    @Test
    void capsWeightsConverge() {
        assertThat(regulatedPipeline.model.regulationLog.size()).as("exchanges regulated").isGreaterThan(STREAM / 2);
        assertThat(Math.abs(regulated.d(STREAM - 1, "caps_sum_w") - regulated.d(0, "caps_sum_w")))
                .as("the stream teaches the network something").isGreaterThan(0.05);
        assertCapsConverges();
    }

    /** The convergence half of {@link #capsWeightsConverge}, shared with the host path. */
    static void assertCapsConverges() {
        double change = Math.abs(regulated.d(STREAM - 1, "caps_max_w") - regulated.d(STREAM - 101, "caps_max_w"));
        assertThat(change).as("largest CAPS weight change over the last 100 exchanges").isLessThan(0.05);
        double sumChange = Math.abs(regulated.d(STREAM - 1, "caps_sum_w") - regulated.d(STREAM - 101, "caps_sum_w"));
        assertThat(sumChange).as("weight sum change over the last 100 exchanges").isLessThan(0.05);
        assertThat(regulated.d(STREAM - 1, "caps_at_bound")).isZero();
    }

    /** Regulation history keeps the most recent outcomes per agent instead of one node per regulated exchange. */
    @Test
    void regulationHistoryIsBounded() {
        assertThat(regulatedPipeline.mindMapNodeCount()).as("MindMap nodes after 300 regulated exchanges")
                .isLessThanOrEqualTo(io.casehub.neocortex.cognition.regulation.EmotionRegulationMindMapAdapter.MAX_HISTORY_PER_AGENT + 10);
    }

    /** The ratchet property of finding 2 on a stream that charges the resource pool. */
    @Test
    void regulatedStreamLeavesNoLastingFatigue() {
        // The re-based insult charges the pool to 0.0080 at most (0.0115 on the vectors before the re-basing). On
        // both, the charge stays below the 0.05 recovery bound, so this test is a weak check of the ratchet.
        assertThat(regulated.max("pool", 0, STREAM)).as("the stream charges the pool").isGreaterThan(0.005);
        assertThat(regulated.lastD("pool")).as("pool 300 minutes after the stream").isLessThan(0.05);
    }

    @Test
    void moodAndDrivesReturnToBaselineAfterTheStream() {
        for (var r : new Recorder[]{pos, neg}) {
            assertThat(Math.abs(r.lastD("P"))).isLessThan(0.01);
            assertThat(Math.abs(r.lastD("A") - 0.1)).isLessThan(0.01);
            assertThat(Math.abs(r.lastD("drive_curiosity") - 0.02)).isLessThan(0.01);
        }
    }

    @Test
    void oneAppraisalPerExchangeAndNoneWhenQuiet() {
        assertThat(negPipeline.model.callCounts().get("appraisal")).isEqualTo(STREAM);
        assertThat(neg.d(TOTAL - 1, "model_calls")).isEqualTo(neg.d(STREAM, "model_calls"));
    }

    /** State records (profiles, models, strategy, narrative) are one current record per identity plus a few superseded versions. */
    @Test
    void stateRecordsAreBoundedPerIdentity() {
        var held = negPipeline.cbr.held();
        int bound = io.casehub.neocortex.cognition.memory.StateRecords.KEEP_SUPERSEDED_VERSIONS + 1;
        for (String stateType : java.util.List.of(
                io.casehub.neocortex.cognition.usermodel.UserModelConfig.defaults().caseType(),
                io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig.defaults().caseType(),
                io.casehub.neocortex.cognition.strategy.StrategyLearningConfig.defaults().profileCaseType(),
                io.casehub.neocortex.cognition.narrative.NarrativeConfig.defaults().caseType())) {
            // One agent and one interlocutor: one identity per state type.
            assertThat(held.getOrDefault(stateType, 0)).as(stateType).isLessThanOrEqualTo(bound);
        }
    }
}
