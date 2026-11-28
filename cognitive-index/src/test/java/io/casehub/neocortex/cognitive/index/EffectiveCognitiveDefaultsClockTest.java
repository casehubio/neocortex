package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** EffectiveCognitiveDefaults reads time only from its clock. */
class EffectiveCognitiveDefaultsClockTest {

    private static final Instant START = Instant.parse("2020-01-01T00:00:00Z");

    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant now) {this.now = now;}
        void advance(Duration d) {now = now.plus(d);}
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    @Test
    void idleEvictionAndStateLookupFollowTheClock() {
        var clock = new MutableClock(START);
        var viewSource = new EffectiveCognitiveDefaultsTest.StubDescriptorViewSource();
        viewSource.add("t1", DescriptorView.of("agent-1",
                new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", "compromising"),
                List.of(new WeightedTerm("fe", 0.8)), List.of()));
        List<Instant> lookups = new ArrayList<>();
        PersonalityStateSource stateSource = (t, a, now) -> {
            lookups.add(now);
            return Optional.empty();
        };
        var effective = new EffectiveCognitiveDefaults(new CognitiveDefaultsRegistry(), viewSource, stateSource, clock);

        var first = effective.forAgent("t1", "agent-1");
        assertThat(lookups).containsExactly(START);

        // Plenty of wall-clock time has passed since 2020; with the clock still, nothing is idle.
        effective.evictIdle(Duration.ofMinutes(30));
        assertThat(effective.forAgent("t1", "agent-1")).isSameAs(first);
        assertThat(lookups).hasSize(1);

        clock.advance(Duration.ofMinutes(31));
        effective.evictIdle(Duration.ofMinutes(30));
        effective.forAgent("t1", "agent-1");
        assertThat(lookups).containsExactly(START, START.plus(Duration.ofMinutes(31)));
    }

    @Test
    void forTestingTakesAClock() {
        var clock = new MutableClock(START);
        var effective = EffectiveCognitiveDefaults.forTesting(clock);
        assertThat(effective.clock()).isSameAs(clock);
    }
}
