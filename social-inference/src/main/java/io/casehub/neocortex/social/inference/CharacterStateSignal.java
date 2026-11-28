package io.casehub.neocortex.social.inference;

/**
 * What one social event implies for the existing emotional theory-of-mind path,
 * {@code CognitionObservationBuilder.observeCharacterState(characterId, BehaviorType, ThreatLevel)}.
 */
public record CharacterStateSignal(String characterId, ObservedBehavior behavior, ObservedThreat threat, String reason) {
}
