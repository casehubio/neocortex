package io.casehub.neocortex.cognition.core;

/**
 * Shared per-agent cognitive resource pool tracking total cognitive depletion
 * from all effortful subsystems. A single shared pool is a design choice motivated by
 * Hockey's (1997) compensatory control model (effort drawn on a limited resource).
 * &lt;p&gt;
 * Sources call {@link #recordEffort} when active and {@link #recordRecovery}
 * when idle. Consumers call {@link #currentDepletion} and apply their own
 * domain-specific effects.
 */
public interface CognitiveResourcePool {

    void recordEffort(String agentId, String tenantId, double amount);

    void recordRecovery(String agentId, String tenantId, double recoveryRate);

    double currentDepletion(String agentId, String tenantId);

    /**
     * The agent's spent effort as plain values, for saving; null when the pool holds nothing
     * for the agent or does not support saving. The default supports nothing.
     */
    default @org.jspecify.annotations.Nullable ResourcePoolSnapshot snapshot(String agentId, String tenantId) {
        return null;
    }

    /**
     * Replaces what the pool holds for the agent with a saved value; null clears it. Other
     * agents are untouched. The default does nothing.
     */
    default void restore(String agentId, String tenantId, @org.jspecify.annotations.Nullable ResourcePoolSnapshot snapshot) {}
}
