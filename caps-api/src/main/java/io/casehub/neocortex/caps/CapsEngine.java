package io.casehub.neocortex.caps;

import io.casehub.neocortex.cognitive.index.CopingDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * CAPS network engine: per-agent state storage, settling and learning.
 *
 * <h2>Versioning</h2>
 * {@link AgentCapsState#generation()} is the version of the stored state. A state returned by
 * {@link #loadState} or {@link #initializeAgent} carries the stored generation, and
 * {@link #updateWeights} keeps it, so a modified state still names the version it was derived
 * from. {@link #saveState} is an optimistic compare-and-set on that version:
 * <ul>
 *   <li>generation equal to the stored one: saved, and the stored generation becomes one higher;</li>
 *   <li>generation higher than the stored one (the caller bumped it): saved with that generation;</li>
 *   <li>generation lower than the stored one: another writer saved in between, so the write is
 *       rejected with {@link StaleCapsStateException} and nothing is changed.</li>
 * </ul>
 * Writers that load, compute and save while another writer may be active (per-tick regulation and
 * consolidation, for example) should use {@link #updateAndSave}, which re-applies the change to the
 * current state on conflict. Implementations that cannot detect conflicts may save unconditionally.
 */
public interface CapsEngine {
    CapsTopology topology();

    AgentCapsState loadState(String tenantId, String agentId);

    /**
     * Saves the state if it was derived from the stored generation (see the class documentation).
     *
     * @throws StaleCapsStateException if another write happened since the state was loaded
     */
    void saveState(AgentCapsState state);

    /**
     * Creates (or resets) the agent's state from its disposition and saves it unconditionally.
     * The returned state carries the stored generation.
     */
    AgentCapsState initializeAgent(String tenantId, String agentId,
                                   DispositionAxes disposition);

    default AgentCapsState initializeAgent(String tenantId, String agentId,
                                           DispositionAxes disposition,
                                           CopingDefaults copingDefaults) {
        return initializeAgent(tenantId, agentId, disposition);
    }

    SettlingResult settle(AgentCapsState state,
                          Map<String, Double> inputActivations);

    AgentCapsState updateWeights(AgentCapsState state, WeightUpdateContext context);

    /**
     * Loads the agent's state, applies {@code update} and saves the result, re-loading and
     * re-applying when another writer saved in between. {@code update} must therefore be a pure
     * function of the state it is given (for example a learning step computed from the episode's
     * activations).
     *
     * @return the saved state, or {@code null} when the agent has no state
     * @throws StaleCapsStateException if the write still conflicts after several attempts
     */
    default AgentCapsState updateAndSave(String tenantId, String agentId,
                                         UnaryOperator<AgentCapsState> update) {
        StaleCapsStateException last = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            AgentCapsState current = loadState(tenantId, agentId);
            if (current == null) {return null;}
            AgentCapsState next = update.apply(current);
            try {
                saveState(next);
                AgentCapsState saved = loadState(tenantId, agentId);
                return saved != null ? saved : next;
            } catch (StaleCapsStateException e) {
                last = e;
            }
        }
        throw last;
    }
}
