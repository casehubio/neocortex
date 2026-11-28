package io.casehub.neocortex.social.inference;

import java.util.List;

/** Result of recording one perceived event: its index in the observer's log, and the emotional-ToM signals it implies. */
public record ObservationOutcome(int eventIndex, List<CharacterStateSignal> characterStates) {
}
