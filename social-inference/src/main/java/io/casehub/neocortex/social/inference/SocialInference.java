package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * The interface the cognition pipeline calls. One belief state per observer; an observer's queries never read
 * another observer's state. All methods are deterministic given the sequence of calls.
 */
public interface SocialInference {

    /** Start (or replace) an observer's belief state. */
    void register(String observerId, GameSetup setup, ObserverKnowledge knowledge, InferenceParameters parameters);

    /** The observer witnessed {@code event}. Returns the emotional-ToM signals the event implies. */
    ObservationOutcome witness(String observerId, SocialEvent event);

    /** The observer was told about {@code event} by {@code tellerId}. */
    ObservationOutcome hear(String observerId, String tellerId, SocialEvent event);

    RoleBeliefs roleBeliefs(String observerId);

    SecondOrderBeliefs secondOrderBeliefs(String observerId);

    ExposureReport exposure(String observerId);

    AllianceReport alliances(String observerId);

    /** Why the observer believes what it does about {@code subject}; the {@code topN} largest contributions. */
    BeliefExplanation explain(String observerId, String subject, int topN);

    /** Explanations for every other living player whose belief has left its prior, most suspect first. */
    List<BeliefExplanation> explainAll(String observerId, int topN);

    SocialMindSnapshot snapshot(String observerId);

    void restore(String observerId, SocialMindSnapshot snapshot);
}
