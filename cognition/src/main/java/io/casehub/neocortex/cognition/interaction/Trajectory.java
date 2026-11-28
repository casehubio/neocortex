package io.casehub.neocortex.cognition.interaction;

/** The shape of the recent exchanges with one partner, read from the provocation series. */
public enum Trajectory {
    /** Fewer than three partner turns in the window: no shape to read. */
    INSUFFICIENT,
    STEADY,
    ESCALATING,
    DE_ESCALATING,
    /** Repeated flare-ups and settling: the provocation series changes direction often. */
    OSCILLATING
}
