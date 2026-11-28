package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.memory.mood.MoodBaseline;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A steady stream of mild events leaves headroom on every PAD axis, from the resting points of
 * the four personality profiles used in the long-run audit.
 */
class MoodHeadroomTest {

    /** Resting P/A/D of the audit's neutral, anxious-cautious, bold-calm and hostile-labile profiles. */
    static final double[][] RESTING = {
            {0.000, 0.100, 0.000}, {-0.385, 0.268, -0.385}, {0.445, -0.145, 0.565}, {0.100, 0.040, 0.200}};
    /** The mild positive exchange's first step from rest in the audit (S02): P, A, D. */
    static final double[] MILD_POS = {0.222, 0.176, -0.072};
    static final double[] MILD_NEG = {-0.056, 0.087, 0.028};

    @Test
    void aMildStreamOnceAMinuteSettlesWithHeadroomOnEveryAxisForEveryProfile() {
        for (double[] rest : RESTING) {
            for (double[] event : new double[][]{MILD_POS, MILD_NEG}) {
                var clock = new MutableMoodClock(Instant.parse("2026-11-28T10:00:00Z"));
                var config = new MoodConfig(new MoodBaseline(rest[0], rest[1], rest[2]), Duration.ofMinutes(20), 1.0, 0.3,
                                            Duration.ofHours(24));
                var mood = new MoodOrchestrator(config, clock);
                double[] extreme = new double[3];
                for (int i = 0; i < 300; i++) {
                    mood.record(new MoodSignal.DirectShift(event[0], event[1], event[2], "mild"), "a", "t");
                    mood.tick("a", "t");
                    var m = mood.currentMood("a", "t").orElseThrow();
                    extreme[0] = Math.max(extreme[0], Math.abs(m.pleasure()));
                    extreme[1] = Math.max(extreme[1], Math.abs(m.arousal()));
                    extreme[2] = Math.max(extreme[2], Math.abs(m.dominance()));
                    clock.advance(Duration.ofMinutes(1));
                }
                for (int axis = 0; axis < 3; axis++) {
                    // Headroom: the axis is never closer than 0.2 to the edge, and the stream moves
                    // mood at most about twice one event's step from where it rests.
                    assertThat(extreme[axis]).as("axis %d from rest %s", axis, java.util.Arrays.toString(rest))
                                             .isLessThan(0.8)
                                             .isLessThanOrEqualTo(Math.abs(rest[axis]) + 2 * Math.abs(event[axis]) + 1e-9);
                }
            }
        }
    }

    @Test
    void noRunOfEventsReachesTheEdge() {
        var clock = new MutableMoodClock(Instant.parse("2026-11-28T10:00:00Z"));
        var mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
        for (int i = 0; i < 1000; i++) {
            mood.record(new MoodSignal.DirectShift(0.9, 0.9, -0.9, "strong"), "a", "t");
            mood.tick("a", "t");
            clock.advance(Duration.ofSeconds(10));
        }
        var m = mood.currentMood("a", "t").orElseThrow();
        assertThat(m.pleasure()).isLessThan(1.0);
        assertThat(m.arousal()).isLessThan(1.0);
        assertThat(m.dominance()).isGreaterThan(-1.0);
    }

    @Test
    void aSingleEventFromRestMovesMoodByItsOwnStep() {
        assertThat(MoodOrchestrator.push(0.0, 0.3, 0.0, -1.0, 1.0)).isCloseTo(0.3, org.assertj.core.data.Offset.offset(1e-12));
        // ... and the same event again cannot carry mood past its own position.
        double position = 1.0 - Math.exp(-0.3 / MoodOrchestrator.EVENT_REACH);
        double x = 0.0;
        for (int i = 0; i < 100; i++) {x = MoodOrchestrator.push(x, 0.3, 0.0, -1.0, 1.0);}
        assertThat(x).isLessThanOrEqualTo(position + 1e-12);
    }

    @Test
    void twoStandingBiasesShareTheRoomInsteadOfAdding() {
        var clock = new MutableMoodClock(Instant.parse("2026-11-28T10:00:00Z"));
        var mood = new MoodOrchestrator(MoodConfig.defaults(), clock);
        mood.setStandingBias("one", "a", "t", -0.6, 0.0, 0.0);
        mood.setStandingBias("two", "a", "t", -0.6, 0.0, 0.0);
        mood.record(new MoodSignal.DirectShift(0.0, 0.0, 0.0, "start"), "a", "t");
        mood.tick("a", "t");
        for (int i = 0; i < 50; i++) {clock.advance(Duration.ofHours(1)); mood.tick("a", "t");}
        // 1 - (1 - 0.6)(1 - 0.6) = 0.84 of the way to -1, not -1.2 clamped to -1.
        assertThat(mood.currentMood("a", "t").orElseThrow().pleasure()).isCloseTo(-0.84, org.assertj.core.data.Offset.offset(0.01));
    }

    static final class MutableMoodClock extends java.time.Clock {
        private Instant now;

        MutableMoodClock(Instant start) {this.now = start;}

        void advance(Duration d) {now = now.plus(d);}

        @Override public java.time.ZoneId getZone() {return java.time.ZoneOffset.UTC;}

        @Override public java.time.Clock withZone(java.time.ZoneId zone) {return this;}

        @Override public Instant instant() {return now;}
    }
}
