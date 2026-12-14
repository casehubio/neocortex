package io.casehub.neocortex.mindmap;

/**
 * What the {@code status} property of a goal node means when it is absent.
 *
 * <p><b>Rule: a goal node with no {@code status} is active.</b> A goal a character was seeded with, and
 * that no writer has since marked dormant, abandoned, completed, blocked or planned, is a goal the character
 * holds. Readers that ask "is this goal active?" use {@link #isActive(MindMapNode)} so that they agree.
 *
 * <p>One reader does not use it yet, on purpose: {@code GoalPrioritizationPhase} keeps a literal
 * {@code status=active} test, because it rewrites the priority of every goal it treats as active from a
 * formula with no term for a seeded want's strength. See
 * {@code docs/research/2026-12-13-motive-system-protocol.md}, section 15.2.
 *
 * <p>Provenance: engineering choice (one meaning for a missing property across readers; it sets no number
 * and makes no claim about minds).
 */
public final class GoalStatus {

    public static final String PROPERTY = "status";
    public static final String ACTIVE   = "active";

    private GoalStatus() {}

    /** The node's status, or {@link #ACTIVE} when it has none (or a blank one). */
    public static String of(MindMapNode node) {
        String status = node.properties().get(PROPERTY);
        return status == null || status.isBlank() ? ACTIVE : status;
    }

    /** Whether the goal is active: its status is {@code active}, or it has no status. */
    public static boolean isActive(MindMapNode node) {
        return ACTIVE.equals(of(node));
    }
}
