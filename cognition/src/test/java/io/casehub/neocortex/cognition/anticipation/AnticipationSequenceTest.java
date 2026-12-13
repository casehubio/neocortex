package io.casehub.neocortex.cognition.anticipation;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.EmotionMapper;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.appraisal.SecResult;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.core.CognitivePipelineBuilder;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodTestClocks;
import io.casehub.neocortex.cognition.prompt.CognitionRenderContext;
import io.casehub.neocortex.cognitive.CognitiveEmotion;
import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.EmotionType;
import io.casehub.neocortex.cognitive.index.prospect.AnticipationConfig;
import io.casehub.neocortex.cognitive.index.prospect.StandingProspects;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An agent with an exam two weeks off, followed day by day and then through the result.
 */
class AnticipationSequenceTest {

    private static final String AGENT = "alice";
    private static final String TENANT = "tenant";
    private static final Instant START = Instant.parse("2026-11-01T09:00:00Z");
    private static final Instant EXAM = START.plus(Duration.ofDays(14));

    private static final class TestClock extends Clock {
        Instant now = START;
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }

    private TestClock clock;
    private MoodOrchestrator mood;
    private CognitionCore core;
    private volatile double outcomeConduciveness;
    private volatile String standingContextSeen;

    @BeforeEach
    void setUp() {
        clock = new TestClock();
        var store = new InMemoryMindMapStore();
        var sg = store.createSubgraph(new SubgraphInput("events", SubgraphTypes.ACTIVITY, null), TENANT);
        store.addNode(NodeInput.of("final exam", sg).withProperties(java.util.Map.of("visibility", "public")).withValidFrom(EXAM).withPleasure(-0.8)
                               .withConfidence(Confidence.stated(1.0, START)), TENANT);

        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {return KnowledgeGapSummary.empty();}
        };
        // The appraisal knows nothing of the exam: it only says how good or bad the news is.
        AppraisalStrategy strategy = ctx -> {
            standingContextSeen = ctx.standingContext();
            var dims = Map.of(SecDimensions.RELEVANCE, 0.9, SecDimensions.CONDUCIVENESS, outcomeConduciveness,
                              SecDimensions.CONTROLLABILITY, 0.5);
            return new AppraisalResult(EmotionMapper.mapEmotions(List.of(new SecResult("test", dims)), "subject"),
                                       List.of(), null, null, dims);
        };
        mood = MoodTestClocks.create(MoodConfig.defaults(), clock);
        var config = CognitionConfig.none().with("mood", true).with("appraisal", true).with("anticipation", true);
        core = CognitivePipelineBuilder.create(mood, drives)
                .memoryHygiene(noOpHygiene)
                .config(config)
                .mindMapStore(store)
                .appraisal(strategy, new NoOpSalienceStrategy())
                .anticipation(new StandingProspects(store, null, clock, AnticipationConfig.defaults()), clock)
                .build();
    }

    private void tick(String observation) {
        core.tick(AGENT, TENANT, null, (a, t) -> Set.of(), observation, null, null);
    }

    private Set<EmotionType> emotions() {
        return core.appraisalParticipant().freshResult(AGENT, TENANT).map(AppraisalResult::emotions).orElse(List.of())
                   .stream().map(CognitiveEmotion::type).collect(Collectors.toSet());
    }

    private String prompt() {
        var ctx = new CognitionRenderContext(AGENT, TENANT, null);
        return core.promptSections(AGENT, TENANT).stream().map(s -> s.render(ctx))
                   .filter(java.util.Objects::nonNull).collect(Collectors.joining(" "));
    }

    @Test
    void dreadBuildsDayByDayAndShowsInMoodAndInThePrompt() {
        assertThat(core.enabledButUnwired()).doesNotContain("anticipation");

        double firstWeek = 0, lastDay = 0;
        double previousIntensity = 0;
        for (int day = 0; day < 14; day++) {
            clock.now = START.plus(Duration.ofDays(day));
            tick(null);
            tick(null);   // a second idle tick the same day must not push mood further
            var held = core.anticipationParticipant().held(AGENT, TENANT);
            assertThat(held).hasSize(1);
            assertThat(held.getFirst().intensity()).isGreaterThan(previousIntensity);
            previousIntensity = held.getFirst().intensity();
            double pleasure = mood.currentMood(AGENT, TENANT).orElseThrow().pleasure();
            if (day == 3) {firstWeek = pleasure;}
            if (day == 13) {lastDay = pleasure;}
        }
        assertThat(lastDay).as("mood is lower the day before than early on").isLessThan(firstWeek);
        assertThat(lastDay).isGreaterThan(-1.0);
        assertThat(prompt()).contains("Final exam is tomorrow").contains("dreading");
    }

    @Test
    void theOutcomeOfTheDreadedEventIsReliefAndUnrelatedGoodNewsIsNot() {
        clock.now = EXAM.minus(Duration.ofHours(6));
        tick(null);

        outcomeConduciveness = 0.8;
        tick("The coffee machine has been fixed at last.");
        assertThat(emotions()).contains(EmotionType.JOY).doesNotContain(EmotionType.RELIEF);

        clock.now = clock.now.plus(Duration.ofHours(2));
        tick("The final exam has been cancelled and everyone passes.");
        assertThat(emotions()).contains(EmotionType.RELIEF);
        assertThat(standingContextSeen).as("the appraisal is told what the agent was dreading")
                .contains("Final exam").contains("dreading");
    }

    @Test
    void aBadResultForTheDreadedEventIsFearsConfirmed() {
        clock.now = EXAM.minus(Duration.ofHours(6));
        tick(null);

        outcomeConduciveness = -0.8;
        tick("The final exam has been moved forward to this afternoon.");
        assertThat(emotions()).contains(EmotionType.FEARS_CONFIRMED);
    }

    @Test
    void newsArrivingJustAfterTheEventIsStillItsOutcome() {
        clock.now = EXAM.minus(Duration.ofHours(6));
        tick(null);

        // The exam's time passes with no word: the dread is still held.
        clock.now = EXAM.plus(Duration.ofHours(1));
        tick(null);
        assertThat(core.anticipationParticipant().held(AGENT, TENANT)).hasSize(1);
        assertThat(prompt()).contains("Final exam has happened and you do not yet know how it went");

        outcomeConduciveness = -0.8;
        tick("The final exam results are out and you have failed.");
        assertThat(emotions()).contains(EmotionType.FEARS_CONFIRMED);
        assertThat(core.anticipationParticipant().held(AGENT, TENANT)).as("the outcome ends the prospect").isEmpty();

        clock.now = clock.now.plus(Duration.ofHours(1));
        tick(null);
        assertThat(prompt()).doesNotContain("do not yet know");
    }

    @Test
    void reliefEndsADreadAndIsNotFeltTwice() {
        clock.now = EXAM.minus(Duration.ofHours(6));
        tick(null);
        outcomeConduciveness = 0.8;
        tick("The final exam has been cancelled and everyone passes.");
        assertThat(emotions()).contains(EmotionType.RELIEF);

        clock.now = clock.now.plus(Duration.ofHours(1));
        tick(null);
        assertThat(core.anticipationParticipant().held(AGENT, TENANT)).isEmpty();
        assertThat(mood.currentMood(AGENT, TENANT).orElseThrow()).isNotNull();
        clock.now = clock.now.plus(Duration.ofHours(1));
        tick("Someone mentions the final exam being cancelled again.");
        assertThat(emotions()).doesNotContain(EmotionType.RELIEF);
    }

    @Test
    void badNewsBeforeTheEventLeavesItStillAhead() {
        clock.now = EXAM.minus(Duration.ofHours(6));
        tick(null);
        outcomeConduciveness = -0.8;
        tick("The final exam will include the chapters nobody revised.");
        assertThat(emotions()).contains(EmotionType.FEARS_CONFIRMED);

        clock.now = clock.now.plus(Duration.ofHours(1));
        tick(null);
        assertThat(core.anticipationParticipant().held(AGENT, TENANT)).as("it is still to come").hasSize(1);
    }

    @Test
    void onceTheEventHasPassedItNoLongerWeighsOnMood() {
        // Mood moves toward its settling point as time passes, so the hours have to pass.
        clock.now = EXAM.minus(Duration.ofHours(30));
        for (int i = 0; i < 5; i++) {
            clock.now = clock.now.plus(Duration.ofHours(5));
            tick(null);
        }
        double before = mood.currentMood(AGENT, TENANT).orElseThrow().pleasure();
        assertThat(before).isNegative();

        clock.now = EXAM.plus(Duration.ofDays(2));
        for (int i = 0; i < 5; i++) {
            clock.now = clock.now.plus(Duration.ofHours(6));
            tick(null);
        }
        assertThat(core.anticipationParticipant().held(AGENT, TENANT)).isEmpty();
        assertThat(mood.currentMood(AGENT, TENANT).orElseThrow().pleasure()).isGreaterThan(before);
        assertThat(prompt()).doesNotContain("exam");
    }
}
