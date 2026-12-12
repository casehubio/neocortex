package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.summarisation.EventLevel;
import io.casehub.neocortex.summarisation.LevelEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * A15: an agent that keeps ticking keeps its per-agent state through the idle-eviction passes that other
 * agents' ticks trigger, in every orchestrator that holds such state — not only those whose own entry point
 * the core happens to call. Inner life is host-called (the core never ticks it), so its state is the case
 * that showed the defect; an agent that stops ticking is still evicted.
 */
class IdleEvictionActivityTest {

    @Test
    void aTickingAgentKeepsItsInnerLifeStateAndAnIdleOneLosesIt() {
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all());
        var innerLife = h.core.innerLife();
        assertThat(innerLife).isNotNull();
        for (var agent : new String[]{AVA, BEN}) {
            innerLife.observe(new LevelEvent<>("Sam said hello", h.clock.millis(), new EventLevel("L1", 1), null),
                              h.descriptors.get(agent));
        }
        // ava and ben both tick for 70 minutes; then only ava ticks for another 70 (past the 10-minute idle limit
        // and the 60-tick eviction cadence, so eviction passes run while ben is idle).
        for (int i = 0; i < 70; i++) {
            h.step(AVA, Duration.ofSeconds(30), "friendly", "Sam welcomed you warmly", "sam");
            h.step(BEN, Duration.ofSeconds(30), "friendly", "Sam welcomed you warmly", "sam");
        }
        for (int i = 0; i < 70; i++) {
            h.step(AVA, Duration.ofMinutes(1), "friendly", "Sam welcomed you warmly", "sam");
        }
        assertThat(innerLife.holds(AVA, TENANT)).as("ava kept ticking").isTrue();
        assertThat(innerLife.holds(BEN, TENANT)).as("ben stopped ticking").isFalse();
    }
}
