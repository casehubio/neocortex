package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionTestAccess;
import io.casehub.neocortex.cognition.journal.CognitiveEntry;
import io.casehub.neocortex.cognition.world.CognitiveWorld;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.mood.MoodEvents;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mood history is sampled once a step: a step hands the mood persister at most one mood, the mood the step
 * ended on, and only when that is at least the history step away from the last mood handed over. Checked on
 * both assembly paths with the mood memories the host's persister stores.
 *
 * <p>The case that showed the defect is a steady aversive stream under coping (cognition-longitudinal's S02
 * regulated stream on the host path, reproduced here with the same check vector): coping's relief applies on
 * the next step's first mood tick and the new insult on its second, so mood moves within every step and ends
 * each step where the last one ended. Sampling at both mood ticks wrote two mood memories a step for a mood
 * that, step to step, did not move.
 */
class MoodHistoryOncePerStepTest {

    static final String INSULT = "Mara mocked you in front of everyone";
    static final double HISTORY_STEP = CognitionTestAccess.moodHistoryStep();

    /** What one host step did: the mood memories it wrote and the mood it ended on. */
    record Outcome(int index, List<Memory> written, double[] end) {}

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aSteadyAversiveStreamWritesAtMostOneMoodAStepAndNoneWhileTheEndOfStepMoodHolds(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all());
        var steps = new ArrayList<Outcome>();
        for (int i = 0; i < 120; i++) {steps.add(insult(h, i, Duration.ofMinutes(1)));}

        // The stream is the one in question: over its second half mood ends every step where the step before
        // ended, and moves by more than the history step inside each of those steps (both journal entries are
        // still written, the first after the relief and the second after the insult).
        var settled = steps.subList(60, 120);
        for (var s : settled) {
            assertThat(distance(s.end(), steps.get(s.index() - 1).end()))
                    .as("end-of-step mood, step %d against the step before", s.index()).isLessThan(1e-3);
        }
        var shifts = h.journal.entriesOfType(CognitiveEntry.MoodShifted.class).stream()
                              .filter(e -> AVA.equals(e.agentId())).toList();
        assertThat(shifts).as("two mood journal entries a step").hasSize(2 * steps.size());
        for (int i = 60; i < 120; i++) {
            var pre = shifts.get(2 * i);
            var post = shifts.get(2 * i + 1);
            assertThat(pre.trigger()).isEqualTo("pre-appraisal");
            assertThat(post.trigger()).isEqualTo("post-appraisal");
            assertThat(distance(pad(pre), pad(post))).as("mood moves inside step %d", i).isGreaterThan(HISTORY_STEP);
            assertThat(distance(pad(post), steps.get(i).end())).as("the second entry is the end-of-step mood").isLessThan(1e-12);
        }

        int inSettledHalf = settled.stream().mapToInt(s -> s.written().size()).sum();
        assertThat(inSettledHalf).as("mood memories written over the %d steps in which the end-of-step mood held", settled.size())
                .isZero();
        for (var s : steps) {
            assertThat(s.written().size()).as("mood memories written by step %d", s.index()).isLessThanOrEqualTo(1);
        }
        assertOncePerStep(steps);
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aStepWhoseMoodMovedWritesItOnceWithTheEndOfStepValue(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all());
        var steps = new ArrayList<Outcome>();
        // The agent's first step ever, with an observation: one mood, the one the step ended on.
        steps.add(insult(h, 0, Duration.ofMinutes(20)));
        assertThat(steps.get(0).written()).as("first step").hasSize(1);
        assertThat(distance(pad(steps.get(0).written().get(0)), steps.get(0).end())).isLessThan(1e-12);
        // A step with no observation in which mood decays by more than the history step.
        steps.add(quiet(h, 1, Duration.ofHours(2)));
        assertThat(distance(steps.get(1).end(), steps.get(0).end())).as("mood moved over the quiet step")
                .isGreaterThanOrEqualTo(HISTORY_STEP);
        assertThat(steps.get(1).written()).as("quiet step").hasSize(1);
        assertThat(distance(pad(steps.get(1).written().get(0)), steps.get(1).end())).isLessThan(1e-12);
        // An observed step again, after a gap long enough for the first mood tick to move mood too.
        steps.add(insult(h, 2, Duration.ofMinutes(20)));
        assertThat(distance(steps.get(2).end(), steps.get(1).end())).as("mood moved over the observed step")
                .isGreaterThanOrEqualTo(HISTORY_STEP);
        assertThat(steps.get(2).written()).as("observed step").hasSize(1);
        assertThat(distance(pad(steps.get(2).written().get(0)), steps.get(2).end())).isLessThan(1e-12);
        // And a mix of both kinds, each checked the same way.
        for (int i = 3; i < 40; i++) {
            steps.add(i % 3 == 0 ? quiet(h, i, Duration.ofMinutes(i % 2 == 0 ? 45 : 5)) : insult(h, i, Duration.ofMinutes(7)));
        }
        assertOncePerStep(steps);
        assertThat(steps.stream().mapToInt(s -> s.written().size()).sum()).as("the mix wrote mood history").isGreaterThan(5);
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void theLastMoodWrittenRoundTripsThroughTheSavePoint(FlowHost.Path path) {
        var h = new FlowHost(path, CognitionConfig.all());
        for (int i = 0; i < 40; i++) {insult(h, i, Duration.ofMinutes(1));}
        var lastWritten = last(moodHistory(h));
        var world = CognitiveWorld.of(h.core, TENANT).with("cbr", h.cbr).agents(AVA).clock(h.clock);
        var saved = world.capture();
        var savedAgent = h.core.snapshot(AVA, TENANT);
        assertThat(savedAgent.core()).isNotNull();
        assertThat(savedAgent.core().lastPersistedMood()).as("the save point holds the last mood written")
                .containsExactly(lastWritten.pleasure(), lastWritten.arousal(), lastWritten.dominance());

        var first = continuation(h);
        assertThat(first.stream().mapToInt(s -> s.written().size()).sum()).as("the continuation writes mood history").isGreaterThan(0);
        assertThat(h.core.snapshot(AVA, TENANT).core().lastPersistedMood()).as("the continuation moved the last mood written")
                .isNotEqualTo(savedAgent.core().lastPersistedMood());

        world.restore(saved);
        assertThat(h.core.snapshot(AVA, TENANT).core().lastPersistedMood()).as("restored")
                .isEqualTo(savedAgent.core().lastPersistedMood());
        var second = continuation(h);
        assertThat(describe(second)).as("mood history written after the restore").isEqualTo(describe(first));
    }

    // ------------------------------------------------------------------ helpers

    /** Stream steps, then quiet steps over which mood decays and is written again. */
    private static List<Outcome> continuation(FlowHost h) {
        var out = new ArrayList<Outcome>();
        for (int i = 100; i < 105; i++) {out.add(insult(h, i, Duration.ofMinutes(1)));}
        for (int i = 105; i < 109; i++) {out.add(quiet(h, i, Duration.ofMinutes(30)));}
        return out;
    }

    private static List<String> describe(List<Outcome> steps) {
        return steps.stream().map(s -> s.index() + ":" + s.written().stream()
                .map(m -> m.pleasure() + "/" + m.arousal() + "/" + m.dominance() + "@" + m.createdAt()).toList()).toList();
    }

    /**
     * The rule, step by step: a step writes a mood exactly when the mood it ended on is at least the history
     * step from the last mood written (or none was written yet), and what it writes is the mood it ended on.
     */
    private static void assertOncePerStep(List<Outcome> steps) {
        double[] lastWritten = null;
        for (var s : steps) {
            boolean moved = lastWritten == null || distance(s.end(), lastWritten) >= HISTORY_STEP;
            assertThat(s.written().size()).as("mood memories written by step %d (end-of-step mood moved: %s)", s.index(), moved)
                    .isEqualTo(moved ? 1 : 0);
            if (moved) {
                lastWritten = pad(s.written().get(0));
                assertThat(distance(lastWritten, s.end())).as("step %d wrote the mood it ended on", s.index()).isLessThan(1e-12);
            }
        }
    }

    /** One insult; the wording carries {@code index}, so the stream is not one repeated stimulus (no habituation). */
    private static Outcome insult(FlowHost h, int index, Duration advance) {
        return step(h, index, () -> h.step(AVA, advance, "aversive", INSULT + " " + index, "mara"));
    }

    private static Outcome quiet(FlowHost h, int index, Duration advance) {
        return step(h, index, () -> h.step(AVA, advance, null, null, null));
    }

    private static Outcome step(FlowHost h, int index, Runnable action) {
        int before = moodHistory(h).size();
        action.run();
        var after = moodHistory(h);
        var mood = h.core.mood().currentMood(AVA, TENANT).orElseThrow();
        return new Outcome(index, List.copyOf(after.subList(before, after.size())),
                           new double[]{mood.pleasure(), mood.arousal(), mood.dominance()});
    }

    /** The mood memories the host's persister has stored for ava, oldest first. */
    private static List<Memory> moodHistory(FlowHost h) {
        return h.memory.scan(new MemoryScanRequest(TENANT, MoodEvents.DOMAIN.name(), null, null, 1_000_000, null)).stream()
                       .filter(m -> AVA.equals(m.subject().id())).toList();
    }

    private static double[] pad(Memory m) {return new double[]{m.pleasure(), m.arousal(), m.dominance()};}

    private static double[] pad(CognitiveEntry.MoodShifted e) {
        return new double[]{e.after().pleasure(), e.after().arousal(), e.after().dominance()};
    }

    private static double distance(double[] a, double[] b) {
        double dp = a[0] - b[0], da = a[1] - b[1], dd = a[2] - b[2];
        return Math.sqrt(dp * dp + da * da + dd * dd);
    }

    private static <T> T last(List<T> xs) {return xs.get(xs.size() - 1);}
}
