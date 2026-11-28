package io.casehub.neocortex.social.inference;

import java.util.List;

/**
 * The whole belief state of one observer as plain data. The state is a deterministic function of these fields:
 * {@link SocialMind#restore} replays {@code events} in order, so a restored mind equals the original and a fork
 * can be continued two ways without touching the original.
 */
public record SocialMindSnapshot(int formatVersion, GameSetup setup, ObserverKnowledge knowledge,
                                 InferenceParameters parameters, List<PerceivedEvent> events) {
    public static final int FORMAT_VERSION = 1;

    public SocialMindSnapshot {
        events = List.copyOf(events);
    }
}
