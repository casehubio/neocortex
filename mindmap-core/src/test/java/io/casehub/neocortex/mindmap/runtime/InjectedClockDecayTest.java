package io.casehub.neocortex.mindmap.runtime;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.decay.UseDependentConfidenceDecay;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** With an injected clock, decay depends only on the clock, never on the wall clock. */
class InjectedClockDecayTest {

    private static final String  T     = "t1";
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
    void decoratorConfidenceMovesOnlyWhenTheClockMoves() {
        var delegate = new InMemoryMindMapStore();
        var clock = new MutableClock(START);
        var decorator = new ConfidenceDecayDecorator(delegate, 30.0, clock);
        String sg = delegate.createSubgraph(new SubgraphInput("G", SubgraphTypes.GENERAL, null), T);
        String id = delegate.addNode(NodeInput.of("A", sg).withConfidence(Confidence.inferred(1.0, START)), T);

        // Wall-clock time since 2020 is irrelevant: at the clock's START nothing has decayed.
        assertThat(decorator.getNode(id, T).confidence().value()).isCloseTo(1.0, within(1e-9));
        assertThat(decorator.getNode(id, T).confidence().value()).isCloseTo(1.0, within(1e-9));

        clock.advance(Duration.ofDays(30)); // one inferred half-life
        assertThat(decorator.getNode(id, T).confidence().value()).isCloseTo(0.5, within(1e-9));
        clock.advance(Duration.ofDays(30));
        assertThat(decorator.getNode(id, T).confidence().value()).isCloseTo(0.25, within(1e-9));
    }

    @Test
    void useDependentDecayFollowsTheClock() {
        var clock = new MutableClock(START.plus(Duration.ofDays(4 * 30)));
        var decay = UseDependentConfidenceDecay.withDefaults(30.0, clock);
        // stated: half-life 4 × 30 days
        assertThat(decay.decay(Confidence.stated(0.8, START), Map.of())).isCloseTo(0.4, within(1e-9));
        assertThat(decay.decay(Confidence.stated(0.8, START), Map.of())).isCloseTo(0.4, within(1e-9));
        clock.advance(Duration.ofDays(4 * 30));
        assertThat(decay.decay(Confidence.stated(0.8, START), Map.of())).isCloseTo(0.2, within(1e-9));
    }

    @Test
    void staticApplyDecayUsesTheGivenNow() {
        assertThat(ConfidenceDecayDecorator.applyDecay(1.0, START, 1.0, START)).isEqualTo(1.0);
        assertThat(ConfidenceDecayDecorator.applyDecay(1.0, START, 1.0, START.plus(Duration.ofDays(1))))
                .isCloseTo(0.5, within(1e-9));
    }
}
