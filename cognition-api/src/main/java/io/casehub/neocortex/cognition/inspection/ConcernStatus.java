package io.casehub.neocortex.cognition.inspection;

public enum ConcernStatus {
    OPEN,
    REVIEWED,
    ACCEPTED,
    REJECTED,
    APPLIED;

    public boolean isTerminal() {
        return this == APPLIED || this == REJECTED;
    }
}
