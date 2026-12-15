package io.casehub.neocortex.cognition.drive;

import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Predictions S1 to S5 of docs/research/2026-12-13-motive-system-protocol.md section 29: a falling drive
 * level fades by elapsed time, not by the number of ticks.
 */
class DriveSmoothingInTimeTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    static final class MovingClock extends Clock {
        Instant now = T0;
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
        void advance(Duration d) {now = now.plus(d);}
    }

    private final MovingClock clock = new MovingClock();
    private final double[] curiosityValue = {0.8};
    private final io.casehub.eidos.api.AgentDescriptor descriptor = mock(io.casehub.eidos.api.AgentDescriptor.class);

    private static DriveSource forAxis(DriveAxis axis, double value) {
        return (agentId, tenantId) -> new DriveIntensity(axis, value, "test");
    }

    private DriveOrchestrator orchestrator(MovingClock c, double[] value) {
        var mood = mock(MoodOrchestrator.class);
        when(mood.currentMood(any(), any())).thenReturn(Optional.empty());
        DriveSource curiosity = (a, t) -> new DriveIntensity(DriveAxis.CURIOSITY, value[0], "test");
        return new DriveOrchestrator(curiosity, forAxis(DriveAxis.COMPETENCE, 0.3),
                forAxis(DriveAxis.AFFILIATION, 0.3), forAxis(DriveAxis.AUTONOMY, 0.3),
                mood, new DriveComposer(), DriveConfig.defaults(), c);
    }

    private static double curiosity(DriveOrchestrator o) {
        return o.currentDrives("a", "t").orElseThrow().drives().get(DriveAxis.CURIOSITY).intensity();
    }

    private double fallOver(Duration total, int ticks) {
        var c = new MovingClock();
        var value = new double[]{0.8};
        var o = orchestrator(c, value);
        o.tick("a", "t", descriptor);
        value[0] = 0.2;
        Duration step = total.dividedBy(ticks);
        for (int i = 0; i < ticks; i++) {
            c.advance(step);
            o.tick("a", "t", descriptor);
        }
        return curiosity(o);
    }

    @Test
    void s1_sameLevelHoweverManyTicksCoverTheSameTime() {
        Duration total = Duration.ofMinutes(6);
        double one = fallOver(total, 1);
        assertThat(one).isGreaterThan(0.2).isLessThan(0.8);
        for (int n : new int[]{2, 6, 60}) {
            assertThat(fallOver(total, n)).as("%d ticks over six minutes", n).isCloseTo(one, within(1e-9));
        }
    }

    @Test
    void s2_atOneTickPerMinuteEachStepIsTheOldLaws() {
        var o = orchestrator(clock, curiosityValue);
        o.tick("a", "t", descriptor);
        assertThat(curiosity(o)).isCloseTo(0.8, within(1e-12));
        curiosityValue[0] = 0.2;
        for (double expected : new double[]{0.62, 0.494, 0.4058}) {
            clock.advance(Duration.ofMinutes(1));
            o.tick("a", "t", descriptor);
            assertThat(curiosity(o)).isCloseTo(expected, within(1e-12));
        }
    }

    @Test
    void s3_aRiseIsTakenWholeAtAnyElapsedTime() {
        for (Duration d : new Duration[]{Duration.ZERO, Duration.ofMinutes(1), Duration.ofHours(6)}) {
            var c = new MovingClock();
            var value = new double[]{0.2};
            var o = orchestrator(c, value);
            o.tick("a", "t", descriptor);
            value[0] = 0.9;
            c.advance(d);
            o.tick("a", "t", descriptor);
            assertThat(curiosity(o)).as("after %s", d).isCloseTo(0.9, within(1e-12));
        }
    }

    @Test
    void s4_withNoTimePassedNothingFades_andTwoTicksAtOneInstantAreOne() {
        var o = orchestrator(clock, curiosityValue);
        o.tick("a", "t", descriptor);
        curiosityValue[0] = 0.2;
        o.tick("a", "t", descriptor);
        assertThat(curiosity(o)).as("no time passed").isCloseTo(0.8, within(1e-12));

        clock.advance(Duration.ofMinutes(1));
        o.tick("a", "t", descriptor);
        double once = curiosity(o);
        o.tick("a", "t", descriptor);
        assertThat(curiosity(o)).as("second tick at the same instant").isCloseTo(once, within(1e-12));
        assertThat(once).isCloseTo(0.62, within(1e-12));
    }

    @Test
    void s5_aRestoredOrchestratorFadesAsTheOriginalDoes() {
        var o = orchestrator(clock, curiosityValue);
        o.tick("a", "t", descriptor);
        curiosityValue[0] = 0.2;
        clock.advance(Duration.ofMinutes(1));
        o.tick("a", "t", descriptor);
        var saved = o.snapshot("a", "t");

        for (Duration d : new Duration[]{Duration.ofMinutes(1), Duration.ofMinutes(6)}) {
            var c1 = new MovingClock();
            c1.now = clock.now;
            var v1 = new double[]{0.2};
            var original = orchestrator(c1, v1);
            original.restore("a", "t", saved);
            var c2 = new MovingClock();
            c2.now = clock.now;
            var fork = orchestrator(c2, new double[]{0.2});
            fork.restore("a", "t", saved);

            c1.advance(d);
            original.tick("a", "t", descriptor);
            c2.advance(d);
            fork.tick("a", "t", descriptor);
            assertThat(curiosity(fork)).as("fork after %s", d).isCloseTo(curiosity(original), within(1e-12));

            var straight = new MovingClock();
            var vs = new double[]{0.8};
            var s = orchestrator(straight, vs);
            s.tick("a", "t", descriptor);
            vs[0] = 0.2;
            straight.advance(Duration.ofMinutes(1));
            s.tick("a", "t", descriptor);
            straight.advance(d);
            s.tick("a", "t", descriptor);
            assertThat(curiosity(original)).as("restored against never saved, after %s", d)
                    .isCloseTo(curiosity(s), within(1e-12));
        }
    }
}
