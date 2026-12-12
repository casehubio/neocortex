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

    // ------------------------------------------------------------------ the orchestrators the core does tick,
    // when their own tick is gated: the host holds state in them (it wrote it, or ticked them itself) and the
    // core's tick is the only activity. One test per orchestrator.

    /** ava and ben tick for 35 minutes, then only ava for another 70 (eviction passes run while ben is idle). */
    private static void avaKeepsTickingBenStops(FlowHost h) {
        for (int i = 0; i < 70; i++) {
            tick(h, AVA, Duration.ofSeconds(15));
            tick(h, BEN, Duration.ofSeconds(15));
        }
        for (int i = 0; i < 70; i++) {
            tick(h, AVA, Duration.ofMinutes(1));
        }
    }

    /** A bare core tick: no observation, no partner, so nothing but the tick itself touches the orchestrators. */
    private static void tick(FlowHost h, String agent, Duration advance) {
        h.clock.advance(advance);
        h.core.tick(agent, TENANT, h.descriptors.get(agent), (a, t) -> java.util.Set.of(), null, null, null);
    }

    @Test
    void aTickingAgentKeepsItsGoalStateWhileGoalsAreGatedAndAnIdleOneLosesIt() {
        // Regulation off as well: its goal participant writes goal state on every tick, which is activity of its own.
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all().without(CognitionConfig.Subsystem.GOALS)
                                                                   .without(CognitionConfig.Subsystem.REGULATION));
        var goals = h.core.goals();
        assertThat(goals).isNotNull();
        for (var agent : new String[]{AVA, BEN}) {
            goals.registerGoals(agent, TENANT, java.util.List.of(new io.casehub.neocortex.cognition.goal.DriveGoalProposal(
                    io.casehub.neocortex.cognition.drive.DriveAxis.AUTONOMY, "host-goal", "d", "r", 0.6)));
        }
        avaKeepsTickingBenStops(h);
        assertThat(goals.registeredGoals(AVA, TENANT)).as("ava kept ticking").isNotEmpty();
        assertThat(goals.registeredGoals(BEN, TENANT)).as("ben stopped ticking").isEmpty();
    }

    @Test
    void aTickingAgentKeepsItsStrategyStateWhileStrategyIsGatedAndAnIdleOneLosesIt() {
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all().without(CognitionConfig.Subsystem.STRATEGY));
        var strategy = h.core.strategy();
        assertThat(strategy).isNotNull();
        for (var agent : new String[]{AVA, BEN}) {
            strategy.record(new io.casehub.neocortex.cognition.strategy.EngagementSignal.TurnOutcome(
                    new io.casehub.neocortex.memory.engagement.EngagementEvent(
                            agent, "sam", TENANT, "case-1", "turn-1", null, "a turn", null, java.util.Map.of(),
                            true, null, 100, 0.5, null, true),
                    java.util.Map.of("verbosity", 0.5), "excerpt"), agent, "sam", TENANT);
            strategy.tick(agent, TENANT);       // the host ticks it itself: the core's tick is gated
        }
        avaKeepsTickingBenStops(h);
        assertThat(strategy.snapshot(AVA, TENANT)).as("ava kept ticking").isNotNull();
        assertThat(strategy.snapshot(AVA, TENANT).totalSignals()).as("ava's counters").isEqualTo(1);
        assertThat(strategy.snapshot(BEN, TENANT)).as("ben stopped ticking").isNull();
    }

    @Test
    void aTickingAgentKeepsItsNarrativeWhileNarrativeIsGatedAndAnIdleOneLosesIt() {
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all().without(CognitionConfig.Subsystem.NARRATIVE));
        var narrative = h.core.narrative();
        assertThat(narrative).isNotNull();
        var memory = new io.casehub.neocortex.cognition.narrative.NarrativeMemory(
                h.cbr, h.beans.get(io.casehub.neocortex.cognition.narrative.NarrativeConfig.class));
        for (var agent : new String[]{AVA, BEN}) {
            memory.store(new io.casehub.neocortex.cognition.narrative.NarrativeState(
                    agent, TENANT, io.casehub.neocortex.cognition.narrative.NarrativeScope.INDIVIDUAL,
                    java.util.List.of(new io.casehub.neocortex.cognition.narrative.IndividualEpisode(
                            "e1", h.clock.instant(), null, java.util.List.of("tag"), "met Sam", 0.5, java.util.List.of())),
                    h.clock.instant(), 5));
            narrative.tick(agent, TENANT);      // the host ticks it itself: the core's tick is gated
            assertThat(narrative.currentNarrative(agent, TENANT)).as(agent + " has a narrative").isPresent();
        }
        avaKeepsTickingBenStops(h);
        assertThat(narrative.currentNarrative(AVA, TENANT)).as("ava kept ticking").isPresent();
        assertThat(narrative.currentNarrative(BEN, TENANT)).as("ben stopped ticking").isEmpty();
    }

    @Test
    void aTickingAgentKeepsItsDriveProfileWhileDrivesAreGatedAndAnIdleOneLosesIt() {
        var h = new FlowHost(FlowHost.Path.FACTORY, CognitionConfig.all().without(CognitionConfig.Subsystem.DRIVES));
        var drives = h.core.drives();
        for (var agent : new String[]{AVA, BEN}) {
            drives.tick(agent, TENANT, h.descriptors.get(agent));   // the host ticks it itself: the core's tick is gated
            assertThat(drives.currentDrives(agent, TENANT)).as(agent + " has a drive profile").isPresent();
        }
        avaKeepsTickingBenStops(h);
        assertThat(drives.currentDrives(AVA, TENANT)).as("ava kept ticking").isPresent();
        assertThat(drives.currentDrives(BEN, TENANT)).as("ben stopped ticking").isEmpty();
    }
}
