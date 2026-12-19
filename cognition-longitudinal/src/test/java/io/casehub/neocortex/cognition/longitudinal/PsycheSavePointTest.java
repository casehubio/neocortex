package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.psyche.Psyche;
import io.casehub.neocortex.cognition.psyche.PsycheJson;
import io.casehub.neocortex.cognition.psyche.PsycheSnapshot;
import io.casehub.neocortex.memory.MemoryStoreSnapshot;
import io.casehub.neocortex.mindmap.MindMapStoreSnapshot;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static io.casehub.neocortex.cognition.longitudinal.WorldScenario.AVA;
import static io.casehub.neocortex.cognition.longitudinal.WorldScenario.BEN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exact replay, stop/resume and forking of a whole world ({@link WorldScenario}: two agents, a
 * hidden-role game, a dreaded dated event, interaction dynamics, experience consolidation and
 * behavioural synthesis every twelve simulated hours, memory hygiene), compared through the
 * canonical JSON of the world save point. Ids are counted from one and every store reads the
 * simulated clock.
 */
class PsycheSavePointTest {

    static final int N = 300, M = 120;

    static String         uninterrupted;
    static PsycheSnapshot atN;
    static String         atNJson;

    static Psyche world(WorldScenario w) {
        return w.p.world().with("behavioural-synthesis", w.behavioural);
    }

    @BeforeAll
    static void run() {
        var reference = WorldScenario.fresh(true);
        reference.run(0, N + M);
        uninterrupted = world(reference).canonicalJson();

        var first = WorldScenario.fresh(true);
        first.run(0, N);
        atN = world(first).capture();
        atNJson = PsycheJson.write(atN);
        Report.println("World save point at step " + N + ": " + atNJson.length() + " characters of JSON, "
                       + atN.components().keySet() + ", not captured " + atN.notCaptured());
        Report.println("World canonical JSON after " + (N + M) + " steps, sha256 " + sha256(uninterrupted));
        Report.write("PsycheSavePointTest-canonical-digest", sha256(uninterrupted) + "\n");
    }

    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theSameScriptFromTheSameStartGivesAByteIdenticalWorld() {
        var again = WorldScenario.fresh(true);
        again.run(0, N + M);
        assertThat(world(again).canonicalJson()).isEqualTo(uninterrupted);
    }

    @Test
    void stopSaveLoadIntoAFreshWorldAndContinueIsTheSameAsNeverStopping() {
        var loaded = WorldScenario.empty(true);
        world(loaded).restore(PsycheJson.read(atNJson));
        assertThat(loaded.p.clock.instant()).isEqualTo(atN.takenAt());
        loaded.run(N, N + M);
        assertThat(world(loaded).canonicalJson()).isEqualTo(uninterrupted);
    }

    @Test
    void theSavePointHoldsWhatTheRunExercised() throws Exception {
        var mapper = PsycheJson.mapper();
        var mind = mapper.treeToValue(atN.component("mindmap"), MindMapStoreSnapshot.class);
        var memory = mapper.treeToValue(atN.component("memory"), MemoryStoreSnapshot.class);
        assertThat(mind.nodes()).as("graduated experience").anyMatch(n -> SubgraphTypes.COGNITIVE.equals(n.subgraphType()));
        assertThat(memory.memories()).as("retired experiences, superseded not erased").anyMatch(e -> e.supersededAt() != null);
        assertThat(atN.component("caps").get("agents")).hasSize(2);
        assertThat(atN.component("caps").get("agents").get(0).get("generation").asLong()).isGreaterThan(0);
        assertThat(atN.component("cbr").get("cases")).isNotEmpty();
        assertThat(atN.component("behavioural-synthesis").get("settling")).isNotEmpty();
        assertThat(atN.agents()).extracting(a -> a.agentId()).containsExactly(AVA, BEN);
        assertThat(atN.notCaptured()).as("every component of this world saves itself").isEmpty();
        assertThat(atN.components().keySet())
                .containsExactly("behavioural-synthesis", "caps", "cbr", "defaults", "hygiene", "memory", "mindmap");
        for (var agent : atN.agents()) {
            assertThat(agent.userModel()).as("trust").isNotNull();
            assertThat(agent.anticipation()).as("anticipation").isNotNull();
            assertThat(agent.social()).as("social inference").isNotNull();
            assertThat(agent.social().mind().events()).isNotEmpty();
            assertThat(agent.interaction()).as("interaction dynamics").isNotNull();
            assertThat(agent.mood()).isNotNull();
        }
        assertThat(atN.agents().get(0).mood()).as("two agents, two states").isNotEqualTo(atN.agents().get(1).mood());
    }

    @Test
    void twoWhatIfBranchesFromOneSavePointRunIndependentlyAndEachReplaysExactly() {
        String before = PsycheJson.canonical(atN);
        var calm = branch(false);
        var betrayed = branch(true);
        assertThat(calm).isNotEqualTo(betrayed);
        assertThat(branch(true)).as("the same branch twice").isEqualTo(betrayed);
        assertThat(calm).as("the unchanged branch is the uninterrupted run").isEqualTo(uninterrupted);
        assertThat(PsycheJson.canonical(atN)).as("the save point is untouched").isEqualTo(before);
    }

    /** From the save point at N: the script as written, or with ava seeing sam accuse and vote against her first. */
    static String branch(boolean accusedBySam) {
        var w = WorldScenario.empty(true);
        world(w).restore(atN);
        if (accusedBySam) {
            int round = N / 12 + 1;
            w.p.core.socialBeliefs().witness(AVA, io.casehub.neocortex.social.inference.SocialEvent.accused(round, N * 10L + 5, "sam", AVA), null);
            w.p.core.socialBeliefs().witness(AVA, io.casehub.neocortex.social.inference.SocialEvent.voted(round, N * 10L + 6, "sam", AVA), null);
        }
        w.run(N, N + M);
        return world(w).canonicalJson();
    }

    @Test
    void consolidationAndCapsReplayExactlyIncludingTheirOrder() {
        // Was audit noise: S09's observation counts came out in a different order from run to run, and the
        // CAPS weight sum differed in the fourteenth decimal. With counted ids and sorted maps both are exact.
        var a = S09Replay.run();
        var b = S09Replay.run();
        assertThat(b.observationCounts()).isEqualTo(a.observationCounts());
        assertThat(b.capsWeightSum()).isEqualTo(a.capsWeightSum());
        assertThat(b.world()).isEqualTo(a.world());
        Report.println("S09 replay: observation counts " + a.observationCounts() + ", CAPS weight sum "
                       + a.capsWeightSum());
    }
}
