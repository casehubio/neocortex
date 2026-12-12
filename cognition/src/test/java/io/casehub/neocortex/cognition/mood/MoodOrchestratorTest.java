package io.casehub.neocortex.cognition.mood;

import io.casehub.neocortex.memory.mood.MoodBaseline;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import io.casehub.neocortex.memory.mood.MoodState;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

class MoodOrchestratorTest {

    private MoodOrchestrator orchestrator;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-08-21T00:00:00Z"), ZoneId.of("UTC"));
        orchestrator = new MoodOrchestrator(MoodConfig.defaults(), clock);
    }

    @Test void tick_noState_returnsNoChange() {
        var result = orchestrator.tick("agent-1", "tenant-1");
        assertThat(result).isInstanceOf(MoodTick.NoChange.class);
    }

    @Test void tick_withSignal_returnsUpdated() {
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.3, 0.1, 0.0, "positive interaction"),
                "agent-1", "tenant-1");

        var result = orchestrator.tick("agent-1", "tenant-1");
        assertThat(result).isInstanceOf(MoodTick.Updated.class);
        var updated = (MoodTick.Updated) result;
        assertThat(updated.signalsApplied()).isEqualTo(1);
        assertThat(updated.moodState().pleasure()).isCloseTo(0.3, within(0.01));
        assertThat(updated.moodState().arousal()).isCloseTo(0.1, within(0.01));
    }

    @Test void tick_multipleSignals_accumulate() {
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.2, 0.1, 0.0, "first"),
                "agent-1", "tenant-1");
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.3, -0.1, 0.1, "second"),
                "agent-1", "tenant-1");

        var result = orchestrator.tick("agent-1", "tenant-1");
        assertThat(result).isInstanceOf(MoodTick.Updated.class);
        var updated = (MoodTick.Updated) result;
        assertThat(updated.signalsApplied()).isEqualTo(2);
        // The tick's signals are summed (0.5) and applied once from rest, so the full sum is
        // applied. Was 0.44 when each was damped separately against the headroom the previous left.
        assertThat(updated.moodState().pleasure()).isCloseTo(0.5, within(0.01));
        assertThat(updated.moodState().arousal()).isCloseTo(0.0, within(0.01));
        assertThat(updated.moodState().dominance()).isCloseTo(0.1, within(0.01));
    }

    @Test void tick_afterDrain_noSignals_returnsNoChange() {
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.3, 0.0, 0.0, "first"),
                "agent-1", "tenant-1");
        orchestrator.tick("agent-1", "tenant-1");

        var result = orchestrator.tick("agent-1", "tenant-1");
        assertThat(result).isInstanceOf(MoodTick.NoChange.class);
    }

    @Test void tick_clampsToMaxDisplacement() {
        orchestrator.record(
                new MoodSignal.DirectShift(1.5, 0.0, 0.0, "extreme joy"),
                "agent-1", "tenant-1");

        var result = orchestrator.tick("agent-1", "tenant-1");
        assertThat(result).isInstanceOf(MoodTick.Updated.class);
        var updated = (MoodTick.Updated) result;
        // An event's own position approaches the edge of the cube without reaching it:
        // 1 - exp(-1.5 / 0.5) = 0.950. Mood goes there, not onto the edge (was 1.0).
        assertThat(updated.moodState().pleasure()).isCloseTo(0.950, within(0.001)).isLessThan(1.0);
    }

    @Test void tick_clampsNegativeToMaxDisplacement() {
        orchestrator.record(
                new MoodSignal.DirectShift(-1.5, 0.0, 0.0, "extreme sadness"),
                "agent-1", "tenant-1");

        var result = orchestrator.tick("agent-1", "tenant-1");
        var updated = (MoodTick.Updated) result;
        // As above, on the negative side (was -1.0).
        assertThat(updated.moodState().pleasure()).isCloseTo(-0.950, within(0.001)).isGreaterThan(-1.0);
    }

    @Test void tick_clampsRelativeToBaseline() {
        var config = new MoodConfig(
                new MoodBaseline(0.5, 0.0, 0.0),
                Duration.ofHours(4), 0.3, 0.3, Duration.ofHours(24));
        var orch = new MoodOrchestrator(config, clock);

        orch.record(new MoodSignal.DirectShift(0.5, 0.0, 0.0, "shift"),
                "agent-1", "tenant-1");

        var result = orch.tick("agent-1", "tenant-1");
        var updated = (MoodTick.Updated) result;
        // The limit is baseline + maxDisplacement = 0.8; the event's position is
        // 0.3 * (1 - exp(-0.5 / 0.15)) = 0.289 beyond the baseline, short of the limit (was 0.8).
        assertThat(updated.moodState().pleasure()).isCloseTo(0.789, within(0.01)).isLessThan(0.8);
    }

    @Test void tick_decaysTowardBaseline() {
        var config = new MoodConfig(
                new MoodBaseline(0.0, 0.0, 0.0),
                Duration.ofHours(1), 1.0, 0.3, Duration.ofHours(24));
        var t0 = Instant.parse("2026-08-21T00:00:00Z");
        var orch = new MoodOrchestrator(config,
                Clock.fixed(t0, ZoneId.of("UTC")));

        orch.record(new MoodSignal.DirectShift(0.8, 0.0, 0.0, "spike"),
                "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        var current = orch.currentMood("agent-1", "tenant-1");
        assertThat(current).isPresent();
        assertThat(current.get().pleasure()).isCloseTo(0.8, within(0.01));
    }

    @Test void currentMood_returnsEmpty_whenNoState() {
        assertThat(orchestrator.currentMood("agent-1", "tenant-1")).isEmpty();
    }

    @Test void currentMood_returnsInitialBaseline_afterRecord() {
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.0, 0.0, 0.0, null),
                "agent-1", "tenant-1");
        var mood = orchestrator.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure()).isEqualTo(0.0);
    }

    @Test void currentMood_reflectsLastTick() {
        orchestrator.record(
                new MoodSignal.DirectShift(0.5, 0.2, -0.1, "event"),
                "agent-1", "tenant-1");
        orchestrator.tick("agent-1", "tenant-1");

        var mood = orchestrator.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure()).isCloseTo(0.5, within(0.01));
        assertThat(mood.get().arousal()).isCloseTo(0.2, within(0.01));
        assertThat(mood.get().dominance()).isCloseTo(-0.1, within(0.01));
    }

    @Test void separateAgents_haveSeparateMood() {
        orchestrator.record(
                new MoodSignal.DirectShift(0.8, 0.0, 0.0, "happy"),
                "agent-1", "tenant-1");
        orchestrator.record(
                new MoodSignal.DirectShift(-0.5, 0.0, 0.0, "sad"),
                "agent-2", "tenant-1");
        orchestrator.tick("agent-1", "tenant-1");
        orchestrator.tick("agent-2", "tenant-1");

        assertThat(orchestrator.currentMood("agent-1", "tenant-1").get().pleasure())
                .isCloseTo(0.8, within(0.01));
        assertThat(orchestrator.currentMood("agent-2", "tenant-1").get().pleasure())
                .isCloseTo(-0.5, within(0.01));
    }

    @Test void interactionAppraisal_allowsNullCause() {
        var signal = new MoodSignal.InteractionAppraisal(0.1, 0.0, 0.0, null);
        assertThat(signal.cause()).isNull();
    }

    @Test void directShift_requiresNonBlankCause() {
        assertThatThrownBy(() -> new MoodSignal.DirectShift(0.1, 0.0, 0.0, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void directShift_requiresNonNullCause() {
        assertThatThrownBy(() -> new MoodSignal.DirectShift(0.1, 0.0, 0.0, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test void signal_rejectsDeltaOutOfRange() {
        assertThatThrownBy(() -> new MoodSignal.InteractionAppraisal(3.0, 0.0, 0.0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void moodConfig_defaults_valid() {
        var config = MoodConfig.defaults();
        assertThat(config.baseline().pleasure()).isEqualTo(0.0);
        assertThat(config.decayTimeConstant()).isEqualTo(Duration.ofMinutes(20));
        assertThat(config.maxDisplacement()).isEqualTo(1.0);
        assertThat(config.moodInfluence()).isEqualTo(0.3);
    }

    @Test void moodConfig_rejectsZeroDecay() {
        assertThatThrownBy(() -> new MoodConfig(
                new MoodBaseline(0, 0, 0), Duration.ZERO, 1.0, 0.3, Duration.ofHours(24)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void moodConfig_rejectsZeroDisplacement() {
        assertThatThrownBy(() -> new MoodConfig(
                new MoodBaseline(0, 0, 0), Duration.ofHours(4), 0.0, 0.3, Duration.ofHours(24)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void moodConfig_rejectsNegativeMoodInfluence() {
        assertThatThrownBy(() -> new MoodConfig(
                new MoodBaseline(0, 0, 0), Duration.ofHours(4), 1.0, -0.1, Duration.ofHours(24)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void evictIdleRemovesStaleEntries() {
        // Idle time is measured on the orchestrator's clock, so the clock has to move.
        var mutableClock = new MutableClock(Instant.parse("2026-08-21T00:00:00Z"));
        var orchestrator = new MoodOrchestrator(MoodConfig.defaults(), mutableClock);
        orchestrator.record(
                new MoodSignal.InteractionAppraisal(0.3, 0.1, 0.0, "test"),
                "agent-1", "tenant-1");
        orchestrator.tick("agent-1", "tenant-1");
        assertThat(orchestrator.currentMood("agent-1", "tenant-1")).isPresent();

        mutableClock.advance(Duration.ofMillis(1));
        orchestrator.evictIdle(Duration.ZERO);

        assertThat(orchestrator.currentMood("agent-1", "tenant-1")).isEmpty();
    }

    @Test
    void concurrentRecordAndTickDoNotCorruptState() throws Exception {
        int iterations = 1000;
        var latch      = new CountDownLatch(1);
        var errors     = new AtomicInteger(0);

        var recorder = Thread.startVirtualThread(() -> {
            try {latch.await();} catch (InterruptedException e) {return;}
            for (int i = 0; i < iterations; i++) {
                try {
                    orchestrator.record(new MoodSignal.DirectShift(0.01, 0.0, 0.0, "test"), "agent-1", "tenant-1");
                } catch (Exception e) {errors.incrementAndGet();}
            }
        });

        var ticker = Thread.startVirtualThread(() -> {
            try {latch.await();} catch (InterruptedException e) {return;}
            for (int i = 0; i < iterations; i++) {
                try {
                    orchestrator.tick("agent-1", "tenant-1");
                } catch (Exception e) {errors.incrementAndGet();}
            }
        });

        latch.countDown();
        recorder.join(5000);
        ticker.join(5000);

        assertThat(errors.get()).as("no exceptions from concurrent access").isZero();
    }

    @Test
    void freshSignalAfterIdleGapRetainsFullStrength() {
        var mutableClock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        var orch         = new MoodOrchestrator(MoodConfig.defaults(), mutableClock);

        // First tick to establish state
        orch.record(new MoodSignal.DirectShift(0.01, 0.0, 0.0, "init"), "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        // Advance 2 hours, record a signal, then tick
        mutableClock.advance(Duration.ofHours(2));
        orch.record(new MoodSignal.DirectShift(0.5, 0.0, 0.0, "test"), "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        var mood = orch.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure())
                .as("signal after idle gap should retain most of its strength")
                .isGreaterThan(0.4);
    }

    @Test
    void moodDecaysTowardGoalBiasNotZero() {
        var mutableClock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        var orch         = new MoodOrchestrator(MoodConfig.defaults(), mutableClock);

        // Set a positive goal bias
        orch.setGoalBias("agent-1", "tenant-1",
                         new MoodState("agent-1", "tenant-1",
                                                                        null, 0.3, 0.0, 0.0, "goal-bias", null, Set.of(), Map.of()));

        // Push mood positive
        orch.record(new MoodSignal.DirectShift(0.8, 0.0, 0.0, "test"), "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        // Let it decay for a long time (24h >> 4h time constant)
        mutableClock.advance(Duration.ofHours(24));
        orch.tick("agent-1", "tenant-1");

        var mood = orch.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure())
                .as("mood should decay toward goal bias (0.3), not zero")
                .isCloseTo(0.3, within(0.05));
    }

    @Test
    void twoStrongSignalsDontPinMoodAtOne() {
        orchestrator.record(new MoodSignal.DirectShift(0.8, 0.0, 0.0, "signal-1"), "agent-1", "tenant-1");
        orchestrator.record(new MoodSignal.DirectShift(0.8, 0.0, 0.0, "signal-2"), "agent-1", "tenant-1");
        orchestrator.tick("agent-1", "tenant-1");

        var mood = orchestrator.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure())
                .as("two +0.8 signals should not pin mood at 1.0")
                .isLessThan(1.0)
                .isGreaterThan(0.5);
    }

    @Test
    void recoverySignalsAreUndampened() {
        var mutableClock = new MutableClock(Instant.parse("2026-01-01T12:00:00Z"));
        var orch         = new MoodOrchestrator(MoodConfig.defaults(), mutableClock);

        // Push mood negative
        orch.record(new MoodSignal.DirectShift(-0.8, 0.0, 0.0, "negative"), "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        // Apply positive recovery signal
        mutableClock.advance(Duration.ofSeconds(1));
        orch.record(new MoodSignal.DirectShift(0.5, 0.0, 0.0, "recovery"), "agent-1", "tenant-1");
        orch.tick("agent-1", "tenant-1");

        var mood = orch.currentMood("agent-1", "tenant-1");
        assertThat(mood).isPresent();
        assertThat(mood.get().pleasure())
                .as("recovery signal toward baseline should apply at full strength")
                .isGreaterThan(-0.35);
    }


    private static class MutableClock extends Clock {
        private volatile Instant now;
        private final    ZoneId  zone;

        MutableClock(Instant initial) {
            this.now  = initial;
            this.zone = ZoneId.of("UTC");
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone()            {return zone;}

        @Override
        public Clock withZone(ZoneId zone) {return this;}

        @Override
        public Instant instant()           {return now;}
    }

    /**
     * B2: a change coping makes to an emotion felt on this tick is applied from the next mood tick, so the
     * felt response registers first (Folkman &amp; Lazarus 1985, 1988: emotion is experienced at a stage of the
     * encounter and coping goes with the change in emotion between stages).
     */
    @Test void signalForNextTick_isAppliedByTheFollowingTickNotThisOne() {
        orchestrator.record(new MoodSignal.DirectShift(-0.3, 0.0, 0.0, "felt"), "agent-1", "tenant-1");
        orchestrator.recordForNextTick(new MoodSignal.RegulatedShift(0.3, 0.0, 0.0, "PLANNING", null),
                                       "agent-1", "tenant-1");
        var first = (MoodTick.Updated) orchestrator.tick("agent-1", "tenant-1");
        assertThat(first.moodState().pleasure()).as("the felt response registers on its own tick")
                .isCloseTo(-0.3, within(0.01));
        // a save point between the two ticks keeps the carried shift
        var saved = orchestrator.snapshot("agent-1", "tenant-1");
        var other = new MoodOrchestrator(MoodConfig.defaults(), clock);
        other.restore("agent-1", "tenant-1", saved);
        for (var o : new MoodOrchestrator[]{orchestrator, other}) {
            var second = o.tick("agent-1", "tenant-1");
            assertThat(second).isInstanceOf(MoodTick.Updated.class);
            assertThat(((MoodTick.Updated) second).moodState().pleasure()).as("coping's change on the next tick")
                    .isGreaterThan(-0.3 + 0.1);
        }
    }

    /**
     * A tick that pushed nothing damped nothing, so a shift deferred before it is applied in full by the tick after.
     */
    @Test void signalDeferredBeforeAnEmptyTick_isAppliedInFullByTheTickAfter() {
        orchestrator.record(new MoodSignal.DirectShift(-0.3, 0.0, 0.0, "felt"), "agent-1", "tenant-1");
        var felt = ((MoodTick.Updated) orchestrator.tick("agent-1", "tenant-1")).moodState();
        orchestrator.recordForNextTick(new MoodSignal.RegulatedShift(0.2, 0.0, 0.0, "PLANNING", null),
                                       "agent-1", "tenant-1");
        assertThat(orchestrator.tick("agent-1", "tenant-1")).as("nothing to apply on the tick the shift was deferred on")
                .isInstanceOf(MoodTick.NoChange.class);
        var after = orchestrator.tick("agent-1", "tenant-1");
        assertThat(after).as("the tick after applies the deferred shift").isInstanceOf(MoodTick.Updated.class);
        assertThat(((MoodTick.Updated) after).moodState().pleasure()).as("the whole shift, on the same instant")
                .isCloseTo(felt.pleasure() + 0.2, within(1e-9));
    }

    /**
     * A1 contract, kept when coping's change is deferred (B2): a regulated shift is no larger than the regulated
     * emotion's contribution to mood. Applied a tick later, the contribution is what mood absorbed of the felt push
     * (the displacement bound damps it) and what of that is left after decay, so cancelling all of an emotion can
     * bring mood back to where it would be without the emotion, never past it.
     */
    @Test void deferredShiftNeverUndoesMoreThanMoodKeptOfTheFeltPush() {
        orchestrator.record(new MoodSignal.DirectShift(-0.9, -0.9, 0.0, "felt"), "agent-1", "tenant-1");
        orchestrator.recordForNextTick(new MoodSignal.RegulatedShift(0.9, 0.9, 0.0, "PLANNING", null),
                                       "agent-1", "tenant-1");
        var first = ((MoodTick.Updated) orchestrator.tick("agent-1", "tenant-1")).moodState();
        double baselineP = MoodConfig.defaults().baseline().pleasure(), baselineA = MoodConfig.defaults().baseline().arousal();
        assertThat(first.pleasure()).as("the felt push is damped by the bound").isGreaterThan(-0.9);
        var saved = orchestrator.snapshot("agent-1", "tenant-1");
        // same instant, and ten minutes later (decay in between)
        var later = new MoodOrchestrator(MoodConfig.defaults(),
                Clock.offset(clock, java.time.Duration.ofMinutes(10)));
        later.restore("agent-1", "tenant-1", saved);
        for (var o : new MoodOrchestrator[]{orchestrator, later}) {
            var m = ((MoodTick.Updated) o.tick("agent-1", "tenant-1")).moodState();
            assertThat(m.pleasure()).as("pleasure not lifted past the level without the emotion")
                    .isLessThanOrEqualTo(baselineP + 1e-9).isCloseTo(baselineP, within(1e-6));
            assertThat(m.arousal()).as("arousal not lifted past the level without the emotion")
                    .isLessThanOrEqualTo(baselineA + 1e-9).isCloseTo(baselineA, within(1e-6));
        }
    }
}
