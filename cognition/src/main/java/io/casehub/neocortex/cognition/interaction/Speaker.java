package io.casehub.neocortex.cognition.interaction;

/** Who produced an entry in the interaction history. */
public enum Speaker {
    /** The other party: something said or asked to the agent. */
    PARTNER,
    /** The agent itself: something it said to the partner. */
    SELF
}
