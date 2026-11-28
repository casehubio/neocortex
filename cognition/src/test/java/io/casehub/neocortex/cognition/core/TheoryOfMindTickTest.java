package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.appraisal.ActionReadiness;
import io.casehub.neocortex.cognition.appraisal.ActionTendency;
import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.appraisal.SecDimensions;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.TheoryOfMindPosterior;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The tick may only infer another person's state from evidence about that person: the
 * exchange it has just appraised, with the person it was with.
 */
class TheoryOfMindTickTest {

    private static final String TENANT = "tenant";

    private MentalModelOrchestrator mentalModel;
    private CognitionCore core;

    @BeforeEach
    void setUp() {
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        mentalModel = mock(MentalModelOrchestrator.class);
        var noOpHygiene = new MemoryHygieneOrchestrator() {
            @Override public void tick(String a, String t) {}
            @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
                return KnowledgeGapSummary.empty();
            }
        };
        AppraisalStrategy hostile = ctx -> new AppraisalResult(
                List.of(), List.of(new ActionTendency(ActionReadiness.AVOIDANCE, 0.8, "")), null, null,
                Map.of(SecDimensions.RELEVANCE, 0.8, SecDimensions.CONDUCIVENESS, -0.7,
                       SecDimensions.CONTROLLABILITY, 0.2));
        core = CognitivePipelineBuilder.create(new MoodOrchestrator(MoodConfig.defaults()), drives)
                                       .memoryHygiene(noOpHygiene)
                                       .mentalModel(mentalModel)
                                       .config(CognitionConfig.none().with("appraisal", true))
                                       .appraisal(hostile, new NoOpSalienceStrategy())
                                       .build();
    }

    @Test
    void inferenceIsMadeOnlyForThePersonTheExchangeWasWith() {
        core.tick("alice", TENANT, null, (a, t) -> Set.of("bob", "carol"), "Bob snapped at me", "bob", null);

        verify(mentalModel).recordTomPosterior(eq("alice"), eq("bob"), eq(TENANT), any());
        verify(mentalModel, never()).recordTomPosterior(eq("alice"), eq("carol"), eq(TENANT), any());
    }

    @Test
    void aTickWithNothingNewInfersNothing() {
        core.tick("alice", TENANT, null, (a, t) -> Set.of("bob"), "Bob snapped at me", "bob", null);
        core.tick("alice", TENANT, null, (a, t) -> Set.of("bob"), null, "bob", null);

        verify(mentalModel, times(1)).recordTomPosterior(eq("alice"), eq("bob"), eq(TENANT), any());
    }

    @Test
    void aReadingFromDirectObservationIsNotOverwritten() {
        var observed = new TheoryOfMindPosterior(0.1, 0.2, 0.7);
        core.recordObservedTomPosterior("alice", "bob", TENANT, observed);

        core.tick("alice", TENANT, null, (a, t) -> Set.of("bob"), "Bob snapped at me", "bob", null);

        verify(mentalModel, times(1)).recordTomPosterior(eq("alice"), eq("bob"), eq(TENANT), any());
        verify(mentalModel).recordTomPosterior("alice", "bob", TENANT, observed);
    }

    @Test
    void noInferenceWithoutAPartner() {
        core.tick("alice", TENANT, null, (a, t) -> Set.of("bob"), "It started to rain", null, null);

        verify(mentalModel, never()).recordTomPosterior(any(), any(), any(), any());
    }
}
