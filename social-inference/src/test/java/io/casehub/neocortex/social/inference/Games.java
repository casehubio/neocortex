package io.casehub.neocortex.social.inference;

import java.util.List;
import java.util.Set;

/** Shared fixtures. Eight players, two traitors: Bob and Carol. */
final class Games {
    static final List<String> EIGHT = List.of("Alice", "Bob", "Carol", "Dan", "Eve", "Fred", "Gina", "Hal");
    static final Set<String> TRAITORS = Set.of("Bob", "Carol");
    static final GameSetup SETUP = new GameSetup(EIGHT, 2);

    static SocialMind faithful(String self) {
        return new SocialMind(SETUP, ObserverKnowledge.faithful(self), InferenceParameters.ideal());
    }

    static SocialMind faithful(String self, InferenceParameters p) {
        return new SocialMind(SETUP, ObserverKnowledge.faithful(self), p);
    }

    static SocialMind traitor(String self) {
        return new SocialMind(SETUP, ObserverKnowledge.traitor(self, TRAITORS), InferenceParameters.ideal());
    }

    private Games() {}
}
