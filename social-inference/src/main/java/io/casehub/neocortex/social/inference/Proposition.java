package io.casehub.neocortex.social.inference;

import java.util.Objects;

/**
 * The content of a claim, structured so that it can be checked against what a listener saw.
 *
 * <ul>
 *   <li>{@link Kind#ROLE}: "{@code subject} is {@code role}".</li>
 *   <li>{@link Kind#ACT}: "{@code subject} did ({@code holds = true}) or did not ({@code holds = false})
 *       {@code act} toward {@code actTarget}".</li>
 *   <li>{@link Kind#SHIELD}: "{@code subject} holds a shield on the night of the claim's round".</li>
 * </ul>
 */
public record Proposition(Kind kind, String subject, Role role, EventType act, String actTarget, boolean holds) {

    public enum Kind { ROLE, ACT, SHIELD }

    public Proposition {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(subject, "subject");
        if (kind == Kind.ROLE) {
            Objects.requireNonNull(role, "role claim needs a role");
        } else if (kind == Kind.ACT) {
            Objects.requireNonNull(act, "act claim needs an act");
        }
    }

    public static Proposition role(String subject, Role role) {
        return new Proposition(Kind.ROLE, subject, role, null, null, true);
    }

    public static Proposition act(EventType act, String actor, String target, boolean holds) {
        return new Proposition(Kind.ACT, actor, null, act, target, holds);
    }

    /** "{@code holder} holds a shield tonight". */
    public static Proposition shield(String holder) {
        return new Proposition(Kind.SHIELD, holder, null, null, null, true);
    }

    /** True when the two propositions cannot both hold. */
    boolean contradicts(Proposition other) {
        if (kind != other.kind || !subject.equals(other.subject)) {
            return false;
        }
        if (kind == Kind.ROLE) {
            return role != other.role;
        }
        if (kind == Kind.SHIELD) {
            return false;
        }
        return act == other.act && Objects.equals(actTarget, other.actTarget) && holds != other.holds;
    }

    String describe() {
        if (kind == Kind.SHIELD) {
            return subject + " holds a shield";
        }
        if (kind == Kind.ROLE) {
            return subject + " is " + (role == Role.TRAITOR ? "a traitor" : "faithful");
        }
        String verb = switch (act) {
            case ACCUSED -> "accused";
            case DEFENDED -> "defended";
            case VOTED -> "voted against";
            case CONFERRED -> "conferred with";
            default -> act.name().toLowerCase();
        };
        return subject + (holds ? " " : " did not ") + (holds ? verb : verbBase(verb)) + (actTarget != null ? " " + actTarget : "");
    }

    private static String verbBase(String past) {
        return switch (past) {
            case "accused" -> "accuse";
            case "defended" -> "defend";
            case "voted against" -> "vote against";
            case "conferred with" -> "confer with";
            default -> past;
        };
    }
}
