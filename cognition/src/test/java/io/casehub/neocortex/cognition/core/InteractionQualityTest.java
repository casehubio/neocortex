package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import io.casehub.neocortex.cognition.appraisal.AppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodSignal;
import io.casehub.neocortex.memory.KnowledgeGapSummary;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.platform.agent.session.SessionPipeline;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InteractionQualityTest {

    private static final MemoryHygieneOrchestrator NO_HYGIENE = new MemoryHygieneOrchestrator() {
        @Override public void tick(String a, String t) {}
        @Override public KnowledgeGapSummary knowledgeGaps(String a, String t) {
            return KnowledgeGapSummary.empty();
        }
    };

    private static DriveOrchestrator noDrives() {
        var drives = mock(DriveOrchestrator.class);
        when(drives.currentDrives(any(), any())).thenReturn(Optional.empty());
        return drives;
    }

    private static CognitionCore moodOnlyCore() {
        return CognitivePipelineBuilder.create(new MoodOrchestrator(MoodConfig.defaults()), noDrives())
                                       .memoryHygiene(NO_HYGIENE)
                                       .config(CognitionConfig.none().with("mood", true))
                                       .build();
    }

    private static QualitySignal qualityAfter(double pleasure, double arousal) {
        var core = moodOnlyCore();
        core.recordInteraction("alice", "tenant", null, "msg", "reply",
                               new CognitiveImpact(null,
                                                   new MoodSignal.InteractionAppraisal(pleasure, arousal, 0.0, "test"),
                                                   false, null, null));
        return core.deriveQualitySignal("alice", "tenant", "msg").quality();
    }

    @Test
    void aHostileExchangeIsNegativeEvenThoughItIsArousing() {
        assertThat(qualityAfter(-0.2, 0.25)).isEqualTo(QualitySignal.NEGATIVE);
    }

    @Test
    void aCalmPleasantExchangeIsPositive() {
        assertThat(qualityAfter(0.2, -0.1)).isEqualTo(QualitySignal.POSITIVE);
    }

    @Test
    void aFlatExchangeIsNeutral() {
        assertThat(qualityAfter(0.01, 0.3)).isEqualTo(QualitySignal.NEUTRAL);
    }

    @Test
    void moodIsNotAppraisedASecondTimeWhenAppraisalIsLive() {
        var pipeline = mock(SessionPipeline.class);
        AppraisalStrategy strategy = ctx -> new AppraisalResult(List.of(), List.of(), null);
        var core = CognitivePipelineBuilder.create(new MoodOrchestrator(MoodConfig.defaults()), noDrives())
                                           .memoryHygiene(NO_HYGIENE)
                                           .config(CognitionConfig.none().with("mood", true).with("appraisal", true))
                                           .sessionPipeline(pipeline)
                                           .appraisal(strategy, new NoOpSalienceStrategy())
                                           .build();
        core.tick("alice", "tenant", null, (a, t) -> Set.of(), "Bob snapped at me", "bob", null);

        core.recordInteraction("alice", "tenant", null, "Bob snapped at me", "I walked away");

        // The tick already appraised this exchange; no separate mood-appraisal model call.
        verifyNoInteractions(pipeline);
    }
}
