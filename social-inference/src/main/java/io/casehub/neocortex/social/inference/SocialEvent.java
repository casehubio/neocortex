package io.casehub.neocortex.social.inference;

import java.util.List;
import java.util.Objects;

/**
 * One observable social act. A flat record so that it serialises as plain data.
 *
 * <p>Time comes in with the event ({@code round} and a host-supplied logical {@code time}); nothing here
 * reads a clock. {@code publicEvent} means every living player witnessed it (a round-table act). A private
 * event is witnessed by its {@code audience} plus its actor and target.
 *
 * @param type        the kind of act
 * @param round       the game round
 * @param time        host logical time, for ordering in reports only
 * @param actor       who acted (null for {@link EventType#BANISHED_REVEALED} and {@link EventType#MURDERED})
 * @param target      whom the act was directed at
 * @param other       {@link EventType#VOTE_CHANGED}: the speaker after whom the vote changed
 * @param role        {@link EventType#BANISHED_REVEALED}: the revealed role
 * @param claimId     {@link EventType#CLAIM} and {@link EventType#CLAIM_RESOLVED}
 * @param proposition {@link EventType#CLAIM}: what was asserted
 * @param claimTrue   {@link EventType#CLAIM_RESOLVED}: the outcome
 * @param forced      {@link EventType#VOTED}: vote cast with an already-decided majority
 * @param audience    listeners (claims) or witnesses (private events); empty for public events
 * @param publicEvent whether all living players witnessed it
 */
public record SocialEvent(EventType type, int round, long time, String actor, String target, String other,
                          Role role, String claimId, Proposition proposition, Boolean claimTrue, Boolean forced,
                          List<String> audience, boolean publicEvent) {

    public SocialEvent {
        Objects.requireNonNull(type, "type");
        audience = audience == null ? List.of() : List.copyOf(audience);
        switch (type) {
            case ACCUSED, DEFENDED, VOTED, CONFERRED -> {
                require(actor, "actor");
                require(target, "target");
                if (actor.equals(target)) {
                    throw new IllegalArgumentException(type + ": actor and target must differ");
                }
            }
            case BANISHED_REVEALED -> {
                require(target, "target");
                Objects.requireNonNull(role, "role");
            }
            case MURDERED, SHIELDED -> require(target, "target");
            case NO_MURDER -> {
            }
            case VOTE_CHANGED -> {
                require(actor, "actor");
                require(target, "target");
            }
            case SILENT -> require(actor, "actor");
            case CLAIM -> {
                require(actor, "actor");
                require(claimId, "claimId");
                Objects.requireNonNull(proposition, "proposition");
            }
            case CLAIM_RESOLVED -> {
                require(actor, "actor");
                require(claimId, "claimId");
                Objects.requireNonNull(claimTrue, "claimTrue");
            }
        }
    }

    private static void require(String s, String name) {
        if (s == null || s.isBlank()) {
            throw new IllegalArgumentException(name + " required");
        }
    }

    public static SocialEvent accused(int round, long time, String actor, String target) {
        return new SocialEvent(EventType.ACCUSED, round, time, actor, target, null, null, null, null, null, null, null, true);
    }

    public static SocialEvent defended(int round, long time, String actor, String target) {
        return new SocialEvent(EventType.DEFENDED, round, time, actor, target, null, null, null, null, null, null, null, true);
    }

    public static SocialEvent voted(int round, long time, String actor, String target) {
        return voted(round, time, actor, target, false);
    }

    public static SocialEvent voted(int round, long time, String actor, String target, boolean forced) {
        return new SocialEvent(EventType.VOTED, round, time, actor, target, null, null, null, null, null, forced, null, true);
    }

    public static SocialEvent banished(int round, long time, String target, Role role) {
        return new SocialEvent(EventType.BANISHED_REVEALED, round, time, null, target, null, role, null, null, null, null, null, true);
    }

    public static SocialEvent murdered(int round, long time, String target) {
        return new SocialEvent(EventType.MURDERED, round, time, null, target, null, null, null, null, null, null, null, true);
    }

    /** Conferring, seen by {@code witnesses} only. */
    public static SocialEvent conferred(int round, long time, String a, String b, List<String> witnesses) {
        return new SocialEvent(EventType.CONFERRED, round, time, a, b, null, null, null, null, null, null, witnesses, false);
    }

    public static SocialEvent voteChanged(int round, long time, String actor, String newTarget, String afterSpeaker) {
        return new SocialEvent(EventType.VOTE_CHANGED, round, time, actor, newTarget, afterSpeaker, null, null, null, null, null, null, true);
    }

    public static SocialEvent silent(int round, long time, String actor) {
        return new SocialEvent(EventType.SILENT, round, time, actor, null, null, null, null, null, null, null, null, true);
    }

    /** A claim made to the given listeners only. */
    public static SocialEvent claim(int round, long time, String speaker, String claimId, Proposition p, List<String> listeners) {
        return new SocialEvent(EventType.CLAIM, round, time, speaker, null, null, null, claimId, p, null, null, listeners, false);
    }

    /** A claim made at the round table. */
    public static SocialEvent publicClaim(int round, long time, String speaker, String claimId, Proposition p) {
        return new SocialEvent(EventType.CLAIM, round, time, speaker, null, null, null, claimId, p, null, null, null, true);
    }

    public static SocialEvent claimResolved(int round, long time, String speaker, String claimId, boolean truth) {
        return new SocialEvent(EventType.CLAIM_RESOLVED, round, time, speaker, null, null, null, claimId, null, truth, null, null, true);
    }

    /** {@code holder} holds a shield on the night of {@code round}, announced to everyone before the night. */
    public static SocialEvent shielded(int round, long time, String holder) {
        return new SocialEvent(EventType.SHIELDED, round, time, null, holder, null, null, null, null, null, null, null, true);
    }

    /** A shield known only to its holder and {@code witnesses} before the night. */
    public static SocialEvent shieldedPrivately(int round, long time, String holder, List<String> witnesses) {
        return new SocialEvent(EventType.SHIELDED, round, time, null, holder, null, null, null, null, null, null, witnesses, false);
    }

    /** The night of {@code round} passed with no murder (announced to everyone). */
    public static SocialEvent noMurder(int round, long time) {
        return new SocialEvent(EventType.NO_MURDER, round, time, null, null, null, null, null, null, null, null, null, true);
    }

    /** The traitors' view of a failed night: they aimed at {@code target}, who survived. Private to {@code traitors}. */
    public static SocialEvent noMurderAfterTargeting(int round, long time, String target, List<String> traitors) {
        return new SocialEvent(EventType.NO_MURDER, round, time, null, target, null, null, null, null, null, null, traitors, false);
    }

    /** Copy of this event made private to the given witnesses. */
    public SocialEvent privately(List<String> witnesses) {
        return new SocialEvent(type, round, time, actor, target, other, role, claimId, proposition, claimTrue, forced, witnesses, false);
    }

    boolean isForced() {
        return Boolean.TRUE.equals(forced);
    }
}
