package io.casehub.neocortex.cognition.flow;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.character.CharacterSource;
import io.casehub.neocortex.cognition.character.LintPolicy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.psyche.Psyche;
import io.casehub.neocortex.cognition.psyche.PsycheJson;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.EmotionType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static io.casehub.neocortex.cognition.flow.FlowHost.AVA;
import static io.casehub.neocortex.cognition.flow.FlowHost.BEN;
import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * News of what happened to somebody else, from the model's reading of it to the prompt: Ava comes to trust Sam and
 * to distrust Mara by what they do to her, then Cal, whom she hardly knows, tells her what happened to one of them.
 * The news itself is neither good nor bad for Ava, so what she feels comes from what she holds about the person.
 */
class FortunesOfOthersFlowTest {

    private static final Set<EmotionType> FOUR =
            EnumSet.of(EmotionType.HAPPY_FOR, EmotionType.PITY, EmotionType.RESENTMENT, EmotionType.GLOATING);
    private static final Duration STEP = Duration.ofMinutes(20);
    private static final FlowModel.Dims NEWS = new FlowModel.Dims(0.4, 0.0, 0.5, 0.3, 0.1, 0.8, 0.8, 0.0, 0.0);

    /** Ava after a history with Sam (good) and Mara (bad); no one has told her anything yet. */
    private static FlowHost withHistory(FlowHost.Path path, boolean emergent) {
        var h = new FlowHost(path, CognitionConfig.all());
        if (emergent) {
            h.core.setCharacterSource(CharacterSource.EMERGENT);
            h.core.setEmergentLint(LintPolicy.FAIL);
        }
        for (String person : List.of("Sam", "Mara", "Zoe")) {
            h.model.situation(person + "-wins", NEWS, person, 0.8);
            h.model.situation(person + "-loses", NEWS, person, -0.8);
        }
        h.model.situation("plain", NEWS);
        for (int i = 0; i < 4; i++) {
            h.step(AVA, STEP, "friendly", "Sam welcomed you warmly and helped, time " + i, "sam");
            h.step(AVA, STEP, "betrayal", "Mara lied about you to the group, time " + i, "mara");
        }
        h.step(AVA, Duration.ofDays(1), null, null, null);
        return h;
    }

    private static AppraisalResult hear(FlowHost h, String agent, String key) {
        h.step(agent, STEP, key, "Cal tells you the news", "cal");
        return h.core.appraisalParticipant().freshResult(agent, TENANT).orElseThrow();
    }

    private static List<CognitiveEmotion> fortunes(AppraisalResult felt) {
        return felt.emotions().stream().filter(e -> FOUR.contains(e.type()))
                   .sorted(Comparator.comparingDouble(CognitiveEmotion::intensity).reversed()).toList();
    }

    /** What the prompt says for each cell: the person's news, the strongest feeling, its words, and the sign of its push on mood. */
    private record Cell(String key, EmotionType strongest, String words, int push) {}

    private static final List<Cell> CELLS = List.of(
            new Cell("Sam-wins", EmotionType.HAPPY_FOR, "happiness for sam", 1),
            new Cell("Sam-loses", EmotionType.PITY, "pity for sam", -1),
            new Cell("Mara-wins", EmotionType.RESENTMENT, "resentment at mara's good fortune", -1),
            new Cell("Mara-loses", EmotionType.GLOATING, "pleasure at mara's misfortune", 1),
            new Cell("Zoe-wins", EmotionType.HAPPY_FOR, "happiness for Zoe", 1),
            new Cell("Zoe-loses", EmotionType.PITY, "pity for Zoe", -1));

    /** Null when every cell reaches feeling, mood and prompt, before and after a restore; otherwise what did not. */
    static String problem(FlowHost.Path path) {
        for (var cell : CELLS) {
            var h = withHistory(path, false);
            var world = Psyche.of(h.core, TENANT).with("cbr", h.cbr).agents(AVA).clock(h.clock);
            var before = world.capture();
            hear(h, AVA, "plain");
            double control = PipelineFlowTest.pleasure(h, AVA);
            h.step(AVA, STEP, null, null, null);
            double controlLater = PipelineFlowTest.pleasure(h, AVA);
            world.restore(before);

            int copingCalls = h.model.prompts("coping").size();
            var felt = fortunes(hear(h, AVA, cell.key()));
            boolean coped = h.model.prompts("coping").size() > copingCalls;
            if (felt.isEmpty() || felt.getFirst().type() != cell.strongest()) {return cell + ": felt " + felt;}
            String prompt = PipelineFlowTest.render(h, AVA, "cal");
            if (h.core.appraisalParticipant().currentRegulatedNarrative(AVA, TENANT).isPresent()) {
                // Strong enough to be regulated or coped with: the wording is then that step's, which has to be told of the feeling.
                String regulator = PipelineFlowTest.last(h.model.prompts.stream()
                        .filter(p -> p.startsWith("regulation\u0000") || p.startsWith("coping\u0000")).toList());
                if (regulator.lines().noneMatch(l -> l.contains(cell.strongest().name()) && l.contains("subject=" + felt.getFirst().subjectId()))) {
                    return cell + ": not in the regulator's prompt: " + regulator;
                }
            } else if (!prompt.contains(cell.words())) {
                return cell + ": not in the prompt: " + prompt;
            }
            double moved = PipelineFlowTest.pleasure(h, AVA) - control;
            if (Math.signum(moved) != cell.push()) {return cell + ": mood moved by " + moved;}
            var heard = world.capture();
            h.step(AVA, STEP, null, null, null);
            double later = PipelineFlowTest.pleasure(h, AVA) - controlLater;
            // Coping lifts the mood of the next tick, so the direction holds only for what was not coped with.
            if (later == 0 || !coped && Math.signum(later) != cell.push()) {return cell + ": a tick later mood differs by " + later;}
            var first = PsycheJson.canonical(world.capture());
            world.restore(heard);
            h.step(AVA, STEP, null, null, null);
            if (!first.equals(PsycheJson.canonical(world.capture()))) {return cell + ": differs after a restore";}
        }
        return null;
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void eachCellReachesFeelingMoodAndPrompt(FlowHost.Path path) {
        assertThat(problem(path)).isNull();
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void aStrangerBringsLessThanAFriendAndNoCounterFeeling(FlowHost.Path path) {
        for (String news : List.of("-wins", "-loses")) {
            var friend = fortunes(hear(withHistory(path, false), AVA, "Sam" + news));
            var stranger = fortunes(hear(withHistory(path, false), AVA, "Zoe" + news));
            assertThat(friend).hasSize(1);
            assertThat(stranger).hasSize(1);
            assertThat(stranger.getFirst().intensity()).isPositive().isLessThan(friend.getFirst().intensity());
        }
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void newsAboutNobodyElseBringsNoneOfTheFour(FlowHost.Path path) {
        assertThat(fortunes(hear(withHistory(path, false), AVA, "plain"))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void whatIsFeltAboutSomebodyElseIsNotHeldAgainstTheMessenger(FlowHost.Path path) {
        var plain = withHistory(path, false);
        hear(plain, AVA, "plain");
        for (String key : List.of("Sam-loses", "Mara-wins", "Mara-loses")) {
            var h = withHistory(path, false);
            hear(h, AVA, key);
            var withNews = h.core.interactionDynamics().pattern(AVA, TENANT, "cal").orElseThrow();
            var without = plain.core.interactionDynamics().pattern(AVA, TENANT, "cal").orElseThrow();
            assertThat(withNews.partnerIrritation()).as(key).isEqualTo(without.partnerIrritation());
            assertThat(PipelineFlowTest.trust(h, AVA, "cal")).as(key).isEqualTo(PipelineFlowTest.trust(plain, AVA, "cal"));
        }
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void anotherAgentFeelsByWhatItHoldsItself(FlowHost.Path path) {
        var h = withHistory(path, false);
        // Ben has met none of them: Mara is a stranger to him, whatever Ava holds against her.
        assertThat(fortunes(hear(h, BEN, "Mara-loses"))).extracting(CognitiveEmotion::type).containsExactly(EmotionType.PITY);
        hear(h, AVA, "Mara-loses");
        assertThat(PipelineFlowTest.render(h, BEN, "cal")).doesNotContain("pleasure at mara's misfortune");
    }

    @ParameterizedTest
    @EnumSource(FlowHost.Path.class)
    void anEmergentCharacterFeelsItUnderTheStrictLint(FlowHost.Path path) {
        var h = withHistory(path, true);
        assertThat(fortunes(hear(h, AVA, "Mara-loses")).getFirst().type()).isEqualTo(EmotionType.GLOATING);
        assertThat(PipelineFlowTest.render(h, AVA, "cal")).contains("pleasure at mara's misfortune");
    }
}
