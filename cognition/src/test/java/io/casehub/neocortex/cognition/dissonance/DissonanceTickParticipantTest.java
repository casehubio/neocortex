package io.casehub.neocortex.cognition.dissonance;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class DissonanceTickParticipantTest {

    private static final DissonanceDetectionConfig CONFIG =
        new DissonanceDetectionConfig(true, 0.1, 0.15, 0.3, 3,
            0.15, 0.3, 0.10, 0.2, 0.05, 0.1, 0.5);

    @Test
    void computesArousalIncrease() {
        var tensions = List.of(snapshot(0.8), snapshot(0.6));
        var deltas = DissonanceTickParticipant.computePadDeltas(tensions, CONFIG);
        double expected = Math.min(CONFIG.arousalCap(),
            (0.8 + 0.6) * CONFIG.arousalWeight());
        assertThat(deltas.arousal()).isCloseTo(expected, offset(0.001));
    }

    @Test
    void computesPleasureDecrease() {
        var tensions = List.of(snapshot(0.8));
        var deltas = DissonanceTickParticipant.computePadDeltas(tensions, CONFIG);
        double expected = -Math.min(CONFIG.pleasureCap(),
            0.8 * CONFIG.pleasureWeight());
        assertThat(deltas.pleasure()).isCloseTo(expected, offset(0.001));
    }

    @Test
    void computesDominanceFromMaxTension() {
        var tensions = List.of(snapshot(0.5), snapshot(0.9));
        var deltas = DissonanceTickParticipant.computePadDeltas(tensions, CONFIG);
        double expected = -Math.min(CONFIG.dominanceCap(),
            0.9 * CONFIG.dominanceWeight());
        assertThat(deltas.dominance()).isCloseTo(expected, offset(0.001));
    }

    @Test
    void capsArousalAtConfiguredCap() {
        var tensions = List.of(snapshot(1.0), snapshot(1.0), snapshot(1.0));
        var deltas = DissonanceTickParticipant.computePadDeltas(tensions, CONFIG);
        assertThat(deltas.arousal()).isCloseTo(CONFIG.arousalCap(), offset(0.001));
    }

    @Test
    void returnsZeroDeltasWhenNoTensions() {
        var deltas = DissonanceTickParticipant.computePadDeltas(List.of(), CONFIG);
        assertThat(deltas.arousal()).isCloseTo(0.0, offset(0.001));
        assertThat(deltas.pleasure()).isCloseTo(0.0, offset(0.001));
        assertThat(deltas.dominance()).isCloseTo(0.0, offset(0.001));
    }

    private static io.casehub.neocortex.cognition.core.CognitionTickContext ctx() {
        return new io.casehub.neocortex.cognition.core.CognitionTickContext("a1", "t1", null, (a, t) -> java.util.Set.of());
    }

    @Test
    void aPersistingTensionDoesNotKeepPushingMood() {
        var phase = org.mockito.Mockito.mock(DissonanceDetectionPhase.class);
        org.mockito.Mockito.when(phase.activeTensionSnapshots("a1", "t1")).thenReturn(List.of(snapshot(0.8)));
        var mood = new io.casehub.neocortex.cognition.mood.MoodOrchestrator(
                io.casehub.neocortex.cognition.mood.MoodConfig.defaults());
        var participant = new DissonanceTickParticipant(phase, CONFIG, mood);

        double afterTen = 0;
        for (int i = 1; i <= 200; i++) {
            participant.tick(ctx());
            mood.tick("a1", "t1");
            if (i == 10) {afterTen = mood.currentMood("a1", "t1").orElseThrow().pleasure();}
        }
        double afterTwoHundred = mood.currentMood("a1", "t1").orElseThrow().pleasure();
        double cap = Math.min(CONFIG.pleasureCap(), 0.8 * CONFIG.pleasureWeight());

        // The same unresolved tension reported 200 times moves mood no further than its bias.
        assertThat(afterTwoHundred).isGreaterThanOrEqualTo(-cap - 1e-9);
        assertThat(afterTwoHundred).isLessThanOrEqualTo(0.0);
        assertThat(Math.abs(afterTwoHundred)).isLessThanOrEqualTo(Math.abs(afterTen) + cap);
    }

    @Test
    void theBiasEndsWhenTheTensionIsResolved() {
        var phase = org.mockito.Mockito.mock(DissonanceDetectionPhase.class);
        org.mockito.Mockito.when(phase.activeTensionSnapshots("a1", "t1"))
                .thenReturn(List.of(snapshot(0.8)), List.of());
        var mood = org.mockito.Mockito.mock(io.casehub.neocortex.cognition.mood.MoodOrchestrator.class);
        var participant = new DissonanceTickParticipant(phase, CONFIG, mood);

        participant.tick(ctx());
        participant.tick(ctx());

        org.mockito.Mockito.verify(mood).setStandingBias(org.mockito.ArgumentMatchers.eq(DissonanceTickParticipant.BIAS_SOURCE),
                org.mockito.ArgumentMatchers.eq("a1"), org.mockito.ArgumentMatchers.eq("t1"),
                org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                org.mockito.ArgumentMatchers.anyDouble());
        org.mockito.Mockito.verify(mood).clearStandingBias(DissonanceTickParticipant.BIAS_SOURCE, "a1", "t1");
        org.mockito.Mockito.verify(mood, org.mockito.Mockito.never()).record(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void aStrongTensionIsBroughtToAttentionOnce() {
        var phase = org.mockito.Mockito.mock(DissonanceDetectionPhase.class);
        org.mockito.Mockito.when(phase.activeTensionSnapshots("a1", "t1")).thenReturn(List.of(snapshot(0.8)));
        var mood = org.mockito.Mockito.mock(io.casehub.neocortex.cognition.mood.MoodOrchestrator.class);
        var attention = new io.casehub.neocortex.cognition.core.CognitiveAttentionMediator();
        var participant = new DissonanceTickParticipant(phase, CONFIG, mood, attention);

        participant.tick(ctx());
        assertThat(attention.drainAttention("a1")).isPresent();

        participant.tick(ctx());
        assertThat(attention.drainAttention("a1")).as("the same tension is not raised again").isEmpty();
    }

    @Test
    void aWeakTensionDoesNotDemandAttention() {
        var phase = org.mockito.Mockito.mock(DissonanceDetectionPhase.class);
        org.mockito.Mockito.when(phase.activeTensionSnapshots("a1", "t1")).thenReturn(List.of(snapshot(0.3)));
        var mood = org.mockito.Mockito.mock(io.casehub.neocortex.cognition.mood.MoodOrchestrator.class);
        var attention = new io.casehub.neocortex.cognition.core.CognitiveAttentionMediator();

        new DissonanceTickParticipant(phase, CONFIG, mood, attention).tick(ctx());

        assertThat(attention.drainAttention("a1")).isEmpty();
    }

    private TensionSnapshot snapshot(double strength) {
        return new TensionSnapshot("n1", "belief-belief",
                                   "a", "b", "text-a", "text-b", strength, "reason",
                                   Map.of(), Map.of());
    }
}
