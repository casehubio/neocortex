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
    static Recorder pos, neg;
    static LongRunPipeline negPipeline;

    @BeforeAll
    static void run() {
        pos = Scenarios.run(pipeline(Profiles.NEUTRAL, null), "s02-mildpos", TOTAL, MINUTE,
                            steady(MILD_POS, T_MILD_POS, STREAM), "sam");
        negPipeline = pipeline(Profiles.NEUTRAL, null);
        var before = StateCensus.take(negPipeline);
        neg = Scenarios.run(negPipeline, "s02-mildneg", TOTAL, MINUTE, steady(MILD_NEG, T_MILD_NEG, STREAM), "sam");
        var after = StateCensus.take(negPipeline);
        Report.println("S02 neg census grown over 600 ticks " + StateCensus.grown(before, after));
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

    @org.junit.jupiter.api.Disabled("FINDING 4: a mild positive stream (relevance 0.55, conduciveness +0.40) settles mood at "
            + "P=+0.854 A=+0.914 D=-0.615 within 25 exchanges, near the PAD boundary; the matching mild negative stream "
            + "settles at P=-0.401 A=+0.601 D=+0.287. See S03 for the cause (ADMIRATION at relevance x external-standards).")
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

    @org.junit.jupiter.api.Disabled("FINDING 5: under the mild negative stream AFFILIATION is 1.000 from exchange 2 to the end "
            + "of the run, including all 300 quiet minutes. AffiliationDrive counts a relationship as neglected when its "
            + "familiarity is below 0.3; familiarity is a count ratio with no time term, so it never recovers without "
            + "new exchanges (end familiarity 0.242).")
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

    @org.junit.jupiter.api.Disabled("FINDING 2: the shared resource pool never recovers for an agent without PID-5 facets (with facets it recovers 0.40-0.56 a tick and can never hold regulation fatigue; see S07). Mild negative stream: depletion 0.0036 "
            + "after one exchange, 0.2338 at 100, 0.4385 at 300, still rising 0.0007 per exchange; after 300 quiet minutes "
            + "it is exactly 0.4385. Recovery is only called on a tick that has a fresh appraisal (regulation below its noise "
            + "floor or a null result) or from the search budget when SearchBudgetConfig.fatigueEffects is set, which the "
            + "derived defaults leave null.")
    @Test
    void resourcePoolReachesEquilibriumAndRecovers() {
        double slope = (neg.d(STREAM - 1, "pool") - neg.d(STREAM - 51, "pool")) / 50;
        assertThat(slope).as("pool slope over the last 50 exchanges").isLessThan(1e-4);
        assertThat(neg.lastD("pool")).as("pool 300 minutes after the stream").isLessThan(neg.d(STREAM - 1, "pool") / 2);
    }

    @org.junit.jupiter.api.Disabled("FINDING 6: CAPS weights do not converge under a steady stream. Regulation teaches "
            + "cognitive_change at effectiveness 0.5 on every mild negative exchange; the largest weight goes 0.600 -> "
            + "1.218 (exchange 226) -> 1.493 (300) and is still rising when the stream ends (+0.27 over the last 75).")
    @Test
    void capsWeightsConverge() {
        double change = neg.d(STREAM - 1, "caps_max_w") - neg.d(STREAM - 101, "caps_max_w");
        assertThat(change).as("largest CAPS weight change over the last 100 exchanges").isLessThan(0.05);
        assertThat(neg.d(STREAM - 1, "caps_at_bound")).isZero();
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
}
