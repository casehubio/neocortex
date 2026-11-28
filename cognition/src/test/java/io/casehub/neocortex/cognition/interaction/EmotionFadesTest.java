package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.appraisal.AppraisalResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static io.casehub.neocortex.cognition.interaction.InteractionHarness.TENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** What an appraisal leaves behind is felt less as time passes, and then not at all. */
class EmotionFadesTest {

    private static double strongest(AppraisalResult r) {
        return r.emotions().stream().mapToDouble(e -> e.intensity()).max().orElse(0.0);
    }

    @Test
    void anEmotionHalvesInTenMinutesAndIsGoneWithinHours() {
        var h = new InteractionHarness();
        var appraisal = h.core.appraisalParticipant();
        double felt = strongest(h.turn("alice", "bob", "That is an insult to everyone who did the work."));
        assertThat(felt).isGreaterThan(0.3);

        h.clock.advance(Duration.ofMinutes(10));
        h.idle("alice");
        var later = appraisal.currentResult("alice", TENANT).orElseThrow();
        assertThat(strongest(later)).isCloseTo(felt / 2, within(0.03));
        assertThat(appraisal.freshResult("alice", TENANT)).as("nothing was appraised on the idle tick").isEmpty();

        h.clock.advance(Duration.ofHours(3));
        h.idle("alice");
        assertThat(appraisal.currentResult("alice", TENANT)).as("nothing of it is felt three hours on").isEmpty();
        assertThat(appraisal.currentInputActivations("alice", TENANT)).isEmpty();
    }

    @Test
    void aFreshAppraisalIsFeltInFull() {
        var h = new InteractionHarness();
        double first = strongest(h.turn("alice", "bob", "That is an insult to everyone who did the work."));
        h.clock.advance(Duration.ofHours(3));
        var again = h.turn("alice", "carol", "Another insult, and in front of the whole team.");
        assertThat(strongest(again)).isGreaterThan(0.3);
        assertThat(strongest(h.core.appraisalParticipant().currentResult("alice", TENANT).orElseThrow()))
                .as("thirty seconds on it is all but undiminished").isCloseTo(strongest(again), within(0.03));
        assertThat(first).isPositive();
    }
}
