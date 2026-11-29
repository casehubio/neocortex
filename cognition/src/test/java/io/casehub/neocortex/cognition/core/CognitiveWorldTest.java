package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.core.AgentSnapshotTest.Rig;
import io.casehub.neocortex.cognition.world.CognitiveWorld;
import io.casehub.neocortex.cognition.world.WorldJson;
import io.casehub.neocortex.cognition.world.WorldSnapshot;
import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.cognition.core.AgentSnapshotTest.AGENT;
import static io.casehub.neocortex.cognition.core.AgentSnapshotTest.assertSameStates;
import static io.casehub.neocortex.cognition.core.AgentSnapshotTest.step;
import static io.casehub.neocortex.cognition.core.AgentSnapshotTest.steps;
import static io.casehub.neocortex.cognition.core.PipelineDeterminismTest.START;
import static io.casehub.neocortex.cognition.core.PipelineDeterminismTest.TENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A whole world saved, restored and forked: the agent's in-pipeline state and the content of the
 * stores it runs over (MindMap, case memory, CBR), on the determinism harness's scripted model and
 * hand-moved clock, with ids counted from one.
 */
class CognitiveWorldTest {

    /** A pipeline with anticipation, social inference and interaction dynamics over new deterministic stores. */
    static Rig rig() {
        return new Rig(START, null, true, true);
    }

    static CognitiveWorld world(Rig rig) {
        return CognitiveWorld.of(rig.core, TENANT).with("cbr", rig.stores.cbr).agents(AGENT).clock(rig.clock);
    }

    @Test
    void theSameScriptGivesByteIdenticalWorlds() {
        var a = rig();
        steps(a, AGENT, 0, 30);
        var b = rig();
        steps(b, AGENT, 0, 30);
        String ja = world(a).canonicalJson();
        assertThat(world(b).canonicalJson()).isEqualTo(ja);
        // The run reached the stores and the subsystems the save point is about.
        assertThat(ja).contains("\"mindmap\"").contains("\"memory\"").contains("\"cbr\"")
                      .contains("\"node-000000000001\"").contains("\"mem-000000000001\"").contains("\"case-0000000000")
                      .contains("\"social\"").contains("\"interaction\"").contains("\"anticipation\"");
    }

    @Test
    void stopCaptureRestoreIntoAFreshWorldAndContinueIsTheSameAsNeverStopping() {
        var reference = rig();
        steps(reference, AGENT, 0, 20);
        var expectedStates = steps(reference, AGENT, 20, 35);
        String expected = world(reference).canonicalJson();

        var first = rig();
        steps(first, AGENT, 0, 20);
        String json = WorldJson.write(world(first).capture());

        var loaded = rig();
        world(loaded).restore(WorldJson.read(json));
        assertThat(loaded.clock.instant()).isEqualTo(first.clock.instant());
        var actualStates = steps(loaded, AGENT, 20, 35);

        assertSameStates(expectedStates, actualStates, 20);
        assertThat(world(loaded).canonicalJson()).isEqualTo(expected);
    }

    @Test
    void twoWhatIfBranchesFromOneSavePointDoNotTouchEachOtherOrTheSavePoint() {
        var base = rig();
        steps(base, AGENT, 0, 20);
        WorldSnapshot save = world(base).capture();
        String before = WorldJson.canonical(save);

        var hostile = rig();
        world(hostile).restore(save);
        var friendly = rig();
        world(friendly).restore(save);
        hostile.exchange(AGENT, "insult: you are useless");
        friendly.exchange(AGENT, "praise: that was well done");
        assertThat(hostile.mood.currentMood(AGENT, TENANT).orElseThrow().pleasure())
                .isLessThan(friendly.mood.currentMood(AGENT, TENANT).orElseThrow().pleasure());
        assertThat(world(hostile).canonicalJson()).isNotEqualTo(world(friendly).canonicalJson());
        assertThat(WorldJson.canonical(save)).as("the save point is not touched by playing on").isEqualTo(before);

        // The same branch twice is byte-identical.
        var hostileAgain = rig();
        world(hostileAgain).restore(save);
        hostileAgain.exchange(AGENT, "insult: you are useless");
        assertThat(world(hostileAgain).canonicalJson()).isEqualTo(world(hostile).canonicalJson());

        // And the branches did not reach back into the world the save point was taken from.
        assertThat(WorldJson.canonical(world(base).capture())).isEqualTo(before);
    }

    @Test
    void aWorldRoundTripsThroughJson() {
        var rig = rig();
        steps(rig, AGENT, 0, 25);
        var save = world(rig).capture();
        String json = WorldJson.write(save);
        var copy = WorldJson.read(json);
        assertThat(copy).isEqualTo(save);
        assertThat(WorldJson.canonical(copy)).isEqualTo(WorldJson.canonical(save));
        assertThat(copy.components().keySet()).contains("mindmap", "memory", "cbr", "defaults");
        assertThat(copy.agents()).extracting(s -> s.agentId()).containsExactly(AGENT);
    }

    @Test
    void componentsThatCannotSaveThemselvesAreNamedNotSkipped() {
        var rig = rig();
        step(rig, AGENT, 0);
        var save = world(rig).with("durable", new Object()).capture();
        assertThat(save.notCaptured()).anyMatch(s -> s.startsWith("durable: java.lang.Object"));
        // The rig's no-op hygiene orchestrator is not snapshottable either, and says so.
        assertThat(save.notCaptured()).anyMatch(s -> s.startsWith("hygiene: "));
    }

    @Test
    void aNewerFormatOrAMismatchedWorldIsRefusedAndNothingChanges() {
        var rig = rig();
        steps(rig, AGENT, 0, 10);
        var save = world(rig).capture();
        var newer = new WorldSnapshot(WorldSnapshot.FORMAT_VERSION + 1, save.tenantId(), save.takenAt(), save.core(),
                                      save.agents(), save.components(), save.notCaptured());
        var target = rig();
        steps(target, AGENT, 0, 3);
        String targetBefore = world(target).canonicalJson();
        assertThatThrownBy(() -> world(target).restore(newer))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("format version " + (WorldSnapshot.FORMAT_VERSION + 1)).hasMessageContaining("newer");
        assertThatThrownBy(() -> CognitiveWorld.of(target.core, TENANT).agents(AGENT).restore(save))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("[cbr]");
        assertThatThrownBy(() -> CognitiveWorld.of(target.core, "other").restore(save))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("tenant");
        assertThat(world(target).canonicalJson()).isEqualTo(targetBefore);
    }

    @Test
    void restoringAnEmptySavePointForgetsTheAgent() {
        var empty = world(rig()).capture();
        var rig = rig();
        steps(rig, AGENT, 0, 10);
        world(rig).restore(empty);
        assertThat(rig.mood.currentMood(AGENT, TENANT)).isEmpty();
        assertThat(rig.core.snapshot(AGENT, TENANT).mood()).isNull();
        assertThat(world(rig).capture().component("memory").get("memories")).isEmpty();
    }
}
