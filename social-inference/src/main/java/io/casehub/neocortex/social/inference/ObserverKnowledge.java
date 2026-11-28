package io.casehub.neocortex.social.inference;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * What the observer knows for certain at the start: its own role and, if it is a traitor, its fellow traitors.
 *
 * @param self           the observer's player id
 * @param role           the observer's role
 * @param knownTraitors  players the observer knows to be traitors (includes {@code self} when a traitor)
 */
public record ObserverKnowledge(String self, Role role, Set<String> knownTraitors) {
    public ObserverKnowledge {
        Objects.requireNonNull(self, "self");
        Objects.requireNonNull(role, "role");
        knownTraitors = knownTraitors == null ? Set.of() : Set.copyOf(new TreeSet<>(knownTraitors));
        if (role == Role.FAITHFUL && !knownTraitors.isEmpty()) {
            throw new IllegalArgumentException("a faithful observer knows no traitors at the start");
        }
        if (role == Role.TRAITOR && !knownTraitors.contains(self)) {
            throw new IllegalArgumentException("a traitor's known traitors include itself");
        }
    }

    public static ObserverKnowledge faithful(String self) {
        return new ObserverKnowledge(self, Role.FAITHFUL, Set.of());
    }

    public static ObserverKnowledge traitor(String self, Set<String> allTraitors) {
        return new ObserverKnowledge(self, Role.TRAITOR, allTraitors);
    }
}
