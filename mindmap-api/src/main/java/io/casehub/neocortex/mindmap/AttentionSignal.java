package io.casehub.neocortex.mindmap;

/**
 * Something an agent's attention should be drawn to.
 *
 * <p>{@code principalId} is the bare id of the one agent the signal is for. A signal that every agent of
 * the tenant may see carries {@link #PUBLIC} there, and must then be built only from content that is itself
 * public (a node marked {@code visibility=public}). A signal with a null {@code principalId} has no
 * addressee and is delivered to nobody: its source did not know whose content it was looking at.
 */
public record AttentionSignal(
    String principalId,
    String tenantId,
    SignalCategory category,
    String sourceNodeId,
    String sourceName,
    double significance,
    String reason
) {

    /**
     * The explicit "every agent of the tenant" addressee. Provenance: engineering choice — an agent id
     * cannot contain a colon-prefixed marker by accident, and a forgotten addressee (null) must not
     * broadcast.
     */
    public static final String PUBLIC = "visibility:public";

    /** Whether the signal is addressed to every agent of its tenant. */
    public boolean isPublic() {
        return PUBLIC.equals(principalId);
    }
}
