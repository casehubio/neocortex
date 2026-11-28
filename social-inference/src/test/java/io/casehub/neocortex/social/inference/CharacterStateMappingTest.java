package io.casehub.neocortex.social.inference;

import org.junit.jupiter.api.Test;

import static io.casehub.neocortex.social.inference.SocialEvent.*;
import static org.assertj.core.api.Assertions.assertThat;

class CharacterStateMappingTest {

    @Test
    void accusationMapsToApproachByTheAccuserAndThreatOnTheAccused() {
        SocialMind m = Games.faithful("Alice");
        ObservationOutcome o1 = m.witness(accused(1, 1, "Bob", "Dan"));
        assertThat(o1.characterStates()).containsExactly(
                new CharacterStateSignal("Bob", ObservedBehavior.APPROACH, ObservedThreat.NONE, "accused Dan"),
                new CharacterStateSignal("Dan", ObservedBehavior.NEUTRAL, ObservedThreat.MILD, "accused by Bob"));
        ObservationOutcome o2 = m.witness(voted(1, 2, "Eve", "Dan"));
        assertThat(o2.characterStates()).contains(
                new CharacterStateSignal("Dan", ObservedBehavior.NEUTRAL, ObservedThreat.SEVERE, "voted against by Eve"));
    }

    @Test
    void silenceIsAvoidantAndTheObserverIsNeverSignalled() {
        SocialMind m = Games.faithful("Alice");
        assertThat(m.witness(silent(1, 1, "Eve")).characterStates()).containsExactly(
                new CharacterStateSignal("Eve", ObservedBehavior.AVOIDANT, ObservedThreat.NONE, "stayed silent"));
        assertThat(m.witness(accused(1, 2, "Bob", "Alice")).characterStates())
                .noneMatch(s -> s.characterId().equals("Alice"));
        assertThat(m.witness(murdered(1, 3, "Hal")).characterStates()).isEmpty();
    }

    @Test
    void enumConstantsMatchTheExistingTheoryOfMindPathByName() {
        assertThat(ObservedBehavior.values()).extracting(Enum::name).containsExactly("APPROACH", "NEUTRAL", "AVOIDANT");
        assertThat(ObservedThreat.values()).extracting(Enum::name).containsExactly("NONE", "MILD", "SEVERE");
    }
}
