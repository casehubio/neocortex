package io.casehub.neocortex.cognition.goal;

import java.util.Objects;

/**
 * A goal the agent holds as its own and can therefore give up or put off: one on its registered list, or an
 * active goal node it owns. A public goal belongs to the host and a proposal nobody adopted is not held yet;
 * neither is one of these.
 *
 * @param putOff whether the agent has already put it off
 */
public record HeldGoal(String name, String description, boolean putOff) {

    public HeldGoal {
        Objects.requireNonNull(name, "name");
        description = description == null || description.isBlank() ? name : description;
    }
}
