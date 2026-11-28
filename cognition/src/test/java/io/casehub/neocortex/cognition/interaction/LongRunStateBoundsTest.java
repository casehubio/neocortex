package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.core.CognitionConfig;
import io.casehub.neocortex.memory.mood.MoodState;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * State that must stay bounded over a long run: mood history once mood has recovered, and the
 * per-stimulus habituation kept by the appraisal participant.
 */
class LongRunStateBoundsTest {

    @Test
    void aRecoveredMoodWritesNoMoreHistory() {
        var h = new InteractionHarness();
        var written = new ArrayList<MoodState>();
        h.core.setMoodPersister(written::add);
        h.turn("alice", "bob", "That is an insult to my work.", Duration.ofMinutes(1));
        for (int i = 0; i < 120; i++) {h.idle("alice"); h.clock.advance(Duration.ofMinutes(1));}
        int afterTwoHours = written.size();
        var mood = h.mood.currentMood("alice", InteractionHarness.TENANT).orElseThrow();
        assertThat(Math.abs(mood.pleasure())).as("mood is back").isLessThan(0.01);
        for (int i = 0; i < 600; i++) {h.idle("alice"); h.clock.advance(Duration.ofMinutes(1));}
        System.out.printf("[bounded] mood history: %d after the event and two hours, %d ten hours later%n",
                          afterTwoHours, written.size());
        assertThat(written.size()).isEqualTo(afterTwoHours);
        assertThat(afterTwoHours).isLessThan(30);
    }

    @Test
    void theStimulusMapStaysBoundedOverTenThousandDistinctStimuli() {
        var options = new InteractionHarness.Options();
        options.config = CognitionConfig.none().with("appraisal", true).with("mood", true);
        options.wireDynamics = false;
        var h = new InteractionHarness(options);
        int largest = 0;
        for (int i = 0; i < 10_000; i++) {
            h.turn("alice", null, "The fridge hums, observation number " + i, Duration.ofSeconds(20));
            largest = Math.max(largest, h.core.appraisalParticipant().trackedStimuli("alice", InteractionHarness.TENANT));
        }
        var habituation = h.core.appraisalParticipant().currentHabituation("alice", InteractionHarness.TENANT);
        System.out.printf("[bounded] tracked stimuli: largest %d, habituation entries at the end %d%n",
                          largest, habituation == null ? 0 : habituation.observationCounts().size());
        assertThat(largest).isLessThanOrEqualTo(io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant.MAX_TRACKED_STIMULI);
        assertThat(habituation).isNotNull();
        assertThat(habituation.observationCounts().size())
                .isLessThanOrEqualTo(io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant.MAX_TRACKED_STIMULI);
    }

    @Test
    void aStimulusWhoseHabituationHasRecoveredIsForgottenAndARecentOneKept() {
        var options = new InteractionHarness.Options();
        options.config = CognitionConfig.none().with("appraisal", true).with("mood", true);
        options.wireDynamics = false;
        var h = new InteractionHarness(options);
        for (int i = 0; i < 5; i++) {h.turn("alice", null, InteractionHarness.BACKGROUND, Duration.ofMinutes(1));}
        assertThat(h.core.appraisalParticipant().trackedStimuli("alice", InteractionHarness.TENANT)).isEqualTo(1);
        // Ten hours later, about twenty half-lives: nothing of that habituation is left.
        h.clock.advance(Duration.ofHours(10));
        h.turn("alice", null, "Something else entirely happens.", Duration.ofMinutes(1));
        assertThat(h.core.appraisalParticipant().trackedStimuli("alice", InteractionHarness.TENANT)).isEqualTo(1);
        var hab = h.core.appraisalParticipant().currentHabituation("alice", InteractionHarness.TENANT);
        assertThat(hab.observationCounts()).hasSize(1);
    }
}
