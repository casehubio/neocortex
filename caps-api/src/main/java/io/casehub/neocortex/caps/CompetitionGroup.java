package io.casehub.neocortex.caps;

import java.util.List;
import java.util.Objects;

/**
 * A set of mutually incompatible tendencies (output responses, or mediating systems such as
 * approach and avoidance) that compete during settling.
 *
 * <p>Each member is inhibited by the summed positive activation of the other members, scaled by
 * {@code inhibition} (within-level lateral inhibition, McClelland &amp; Rumelhart 1981). The
 * co-activation of members is the response conflict of Botvinick et al. (2001),
 * {@code inhibition * sum_{i<j} a_i a_j}; when {@code conflictTarget} is set, that conflict is fed
 * to the target node scaled by {@code conflictGain}, which is how goal conflict engages the
 * behavioural inhibition system in Gray &amp; McNaughton (2000).
 *
 * @param id             group name, for diagnostics
 * @param members        mediating or output node ids, at least two
 * @param inhibition     lateral inhibition weight, in [0, 1); below 1 the network keeps a unique
 *                       fixed point (graded competition, no winner-take-all hysteresis)
 * @param conflictTarget node that receives the group's conflict signal, or {@code null}
 * @param conflictGain   weight of the conflict signal on {@code conflictTarget}
 */
public record CompetitionGroup(
        String id,
        List<String> members,
        double inhibition,
        String conflictTarget,
        double conflictGain
) {
    public CompetitionGroup {
        Objects.requireNonNull(id, "id");
        members = List.copyOf(members);
        if (members.size() < 2) {
            throw new IllegalArgumentException("competition group " + id + " needs at least two members");
        }
        if (inhibition < 0.0 || inhibition >= 1.0) {
            throw new IllegalArgumentException("competition group " + id + ": inhibition must be in [0, 1)");
        }
    }

    public CompetitionGroup(String id, List<String> members, double inhibition) {
        this(id, members, inhibition, null, 0.0);
    }
}
