package io.casehub.neocortex.social.inference;

/** Kinds of observable social act. Game-agnostic: any hidden-team game maps its acts onto these. */
public enum EventType {
    /** {@code actor} accused {@code target} of being on the hidden team. */
    ACCUSED,
    /** {@code actor} defended {@code target}. */
    DEFENDED,
    /** {@code actor} voted to banish {@code target}; {@code forced} marks a vote cast with an already-decided majority. */
    VOTED,
    /** {@code target} was banished and revealed as {@code role}. Hard evidence. */
    BANISHED_REVEALED,
    /** {@code target} was killed by the hidden team. Hard evidence that the target was not on it. */
    MURDERED,
    /** {@code actor} and {@code target} were seen conferring. Usually private, with {@code audience} as witnesses. */
    CONFERRED,
    /** {@code actor} changed their vote to {@code target} after {@code other} spoke. */
    VOTE_CHANGED,
    /** {@code actor} stayed silent through a discussion. */
    SILENT,
    /** {@code actor} asserted {@code proposition} (id {@code claimId}) to {@code audience}, or to everyone if public. */
    CLAIM,
    /** Claim {@code claimId}, made by {@code actor}, proved true or false ({@code claimTrue}). */
    CLAIM_RESOLVED,
    /**
     * {@code target} holds a shield on the night of {@code round}. Public: announced before the traitors chose, so
     * they know of it. Private: known to the holder and the {@code audience} (who knew before the traitors chose).
     */
    SHIELDED,
    /**
     * The night of {@code round} passed with no murder. {@code target}, when given (privately, to the traitors), is
     * the player the traitors aimed at.
     */
    NO_MURDER
}
