package io.casehub.neocortex.cognition.interaction;

/**
 * The coarse speech act of one turn, classified lexically (no model call).
 *
 * <p>Only three distinctions are needed by the temporal mechanisms: a request makes a demand on
 * the agent (so repeating it nags and asking again after an answer ignores the answer), a repair
 * (apology or concession) releases accumulated irritation, and everything else is a statement.
 */
public enum ExchangeAct {
    REQUEST,
    STATEMENT,
    REPAIR
}
