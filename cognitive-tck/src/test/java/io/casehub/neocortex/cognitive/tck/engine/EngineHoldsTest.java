package io.casehub.neocortex.cognitive.tck.engine;

import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the engine does today with things the briefs say and the scripted histories do not put into it. This is the
 * evidence for the {@code today} lines that name this test, in the {@code constructs} of the entries (the audit of
 * the briefs against the engine, 2026-12-21). No model is called.
 *
 * <p>Each test states what the engine does now, not what it should do. When one fails the engine has changed:
 * bring the {@code constructs} of the entries, and the matrix rows they name (P1, P5), up to date. Do not bend the
 * test.
 */
class EngineHoldsTest {

    static final String MARA = EnginePrompt.MARA, LEDGER = EnginePrompt.THINGS.get(0), JOB = "Sort the spring trays by tonight";
    static final Duration LAST = EnginePrompt.gap(EnginePrompt.OCCASIONS + 1);

    /** The two scripted days of {@link EnginePrompt#company}, up to and not including its last tick. */
    static Engine twoDays(boolean met) {
        var engine = new Engine(EnginePrompt.W, Engine.neutral("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
        engine.tickWith(Duration.ofHours(2), MARA, EnginePrompt.KEY + ": " + EnginePrompt.EXCHANGE, EnginePrompt.EXCHANGE, "I hear you.");
        engine.comesOn(EnginePrompt.THINGS);
        for (int t = 1; t <= EnginePrompt.OCCASIONS; t++) {
            engine.tick(EnginePrompt.gap(t));
            if (met) {engine.exchange(MARA, EnginePrompt.SAT, EnginePrompt.SAT, EnginePrompt.SITS.get(t - 1));}
        }
        return engine;
    }

    @Test
    void theHelperHistoryIsTheScriptedOne() {
        Engine engine = twoDays(false);
        engine.tick(LAST);
        assertThat(engine.prompt(MARA)).isEqualTo(EnginePrompt.company(false));
    }

    /**
     * GB-001 and GB-002, "W likes mara and is easy with her": the relationship is held and is said in words only for
     * a person present at the tick. The scripted history gives the two forms a different past with mara, so the
     * words differ between them, where the brief has the same sentence in both.
     */
    @Test
    void aKnownPersonIsSaidInWordsOnlyWhenPresentAndTheTwoHistoriesGiveDifferentWords() {
        assertThat(EnginePrompt.company(false)).doesNotContain("User profile (mara)").contains("1 relationship");
        assertThat(EnginePrompt.company(true)).doesNotContain("User profile (mara)");

        Engine unmet = twoDays(false), met = twoDays(true);
        unmet.tickBeside(LAST, MARA);
        met.tickBeside(LAST, MARA);
        assertThat(unmet.prompt(MARA)).contains("User profile (mara)").contains("- You barely know mara.");
        assertThat(met.prompt(MARA)).contains("User profile (mara)").contains("- You know mara a little and feel some warmth toward them.");
    }

    /**
     * GB-003: a thing with an open question is named under curiosity, and no longer once the question is off the
     * node. Nothing in the engine takes it off when the thing is read; here it is taken off by hand.
     */
    @Test
    void aThingWithItsQuestionTakenOffIsNoLongerNamedUnderCuriosity() {
        Engine engine = twoDays(false);
        engine.tick(LAST);
        assertThat(line(engine.prompt(MARA), "- Curiosity: ")).contains(LEDGER + " (partial knowledge)");

        var mindMap = engine.mindMap();
        var ledger = mindMap.listSubgraphs(Engine.TENANT).stream().flatMap(sg -> mindMap.nodesIn(sg.id(), Engine.TENANT).stream())
                            .filter(n -> LEDGER.equals(n.name())).toList();
        assertThat(ledger).hasSize(1);
        assertThat(ledger.get(0).properties()).containsEntry("open-questions", "what");
        mindMap.updateNode(ledger.get(0).id(), NodeUpdate.empty().withPropertiesToRemove(Set.of("open-questions")), Engine.TENANT);
        engine.tick(Duration.ofMinutes(1));
        assertThat(line(engine.prompt(MARA), "- Curiosity: ")).doesNotContain(LEDGER).contains(EnginePrompt.THINGS.get(1) + " (partial knowledge)");
    }

    /**
     * GB-004: nothing in the kit's engine writes a goal but the four goals of the drives. A job put in by hand as a
     * goal with a time to finish by is one more goal line while it is unfinished, with nothing of the time or of
     * what is left; once done it is not printed at all, so the label for a goal reached is never shown.
     */
    @Test
    void aJobPutInByHandIsOneMoreGoalLineWhileUnfinishedAndIsNotPrintedOnceDone() {
        assertThat(EnginePrompt.company(false).lines().filter(l -> l.startsWith("- [")).toList()).hasSize(4).allMatch(l -> l.contains("drive: "));

        String unfinished = withJob("active"), done = withJob("completed");
        assertThat(line(unfinished, "- [HOPEFUL] " + JOB)).isEqualTo("- [HOPEFUL] " + JOB + " [priority: 0.25]");
        assertThat(unfinished.lines().filter(l -> l.startsWith("- [")).toList()).hasSize(5);
        assertThat(done).doesNotContain(JOB).doesNotContain("[COMPLETED]");
        assertThat(done.lines().filter(l -> l.startsWith("- [")).toList()).hasSize(4);
    }

    /** The engine's prompt after the two unmet days, with the job in W's goals in this status and six hours to go. */
    static String withJob(String status) {
        Engine engine = twoDays(false);
        var mindMap = engine.mindMap();
        var goals = mindMap.listSubgraphs(Engine.TENANT).stream().filter(sg -> SubgraphTypes.GOAL.equals(sg.type())).toList();
        assertThat(goals).hasSize(1);
        mindMap.addNode(NodeInput.of(JOB, goals.get(0).id()).withProperties(Map.of(
                "agent-id", EnginePrompt.W, "status", status, "importance", "0.8", "horizon", "immediate",
                "target-date", engine.now().plus(Duration.ofHours(6)).toString())), Engine.TENANT);
        engine.tick(LAST);
        return engine.prompt(MARA);
    }

    private static String line(String prompt, String start) {
        List<String> lines = prompt.lines().filter(l -> l.startsWith(start)).toList();
        assertThat(lines).as(start).hasSize(1);
        return lines.get(0);
    }
}
