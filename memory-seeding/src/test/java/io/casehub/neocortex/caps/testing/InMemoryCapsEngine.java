package io.casehub.neocortex.caps.testing;

import io.casehub.neocortex.caps.StaleCapsStateException;
import java.util.function.UnaryOperator;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.caps.engine.CapsSettler;
import io.casehub.neocortex.caps.engine.CapsTopologyLoader;
import io.casehub.neocortex.caps.engine.CapsWeightUpdater;
import io.casehub.neocortex.caps.engine.DispositionWeightMapper;
import io.casehub.neocortex.cognitive.index.CopingDefaults;
import io.casehub.neocortex.cognitive.index.DispositionAxes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Test copy of caps-testing's {@code InMemoryCapsEngine} (caps-testing depends on memory-seeding, so
 * it cannot be a dependency here). Keep it in step with the {@link CapsEngine} contract: generation
 * compare-and-set in {@code saveState}, and {@code initializeAgent} saves.
 */
public class InMemoryCapsEngine implements CapsEngine {

    private final CapsTopology topology;
    private final CapsSettler settler;
    private final CapsWeightUpdater weightUpdater;
    private final DispositionWeightMapper dispositionMapper;
    private final Map<String, AgentCapsState> states = new ConcurrentHashMap<>();

    public InMemoryCapsEngine() {
        this.topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        this.settler = new CapsSettler(topology);
        this.weightUpdater = new CapsWeightUpdater(topology);
        this.dispositionMapper = new DispositionWeightMapper(topology);
    }

    @Override
    public CapsTopology topology() { return topology; }

    @Override
    public AgentCapsState loadState(String tenantId, String agentId) {
        return states.get(key(tenantId, agentId));
    }

    /** Optimistic compare-and-set on the generation, as specified by {@link CapsEngine}. */
    @Override
    public void saveState(AgentCapsState state) {
        states.compute(key(state.tenantId(), state.agentId()), (k, stored) -> {
            if (stored == null) {return state;}
            if (state.generation() < stored.generation()) {
                throw new StaleCapsStateException(state.tenantId(), state.agentId(),
                                                  state.generation(), stored.generation());
            }
            long next = state.generation() > stored.generation() ? state.generation() : stored.generation() + 1;
            return withGeneration(state, next);
        });
    }

    @Override
    public AgentCapsState initializeAgent(String tenantId, String agentId,
                                           DispositionAxes disposition) {
        return reset(dispositionMapper.initializeWeights(tenantId, agentId, disposition));
    }

    @Override
    public AgentCapsState initializeAgent(String tenantId, String agentId,
                                          DispositionAxes disposition,
                                          CopingDefaults copingDefaults) {
        return reset(dispositionMapper.initializeWeights(tenantId, agentId, disposition, copingDefaults));
    }

    /** Atomic per agent: the update is applied to the current state inside the map's compute. */
    @Override
    public AgentCapsState updateAndSave(String tenantId, String agentId,
                                        UnaryOperator<AgentCapsState> update) {
        return states.computeIfPresent(key(tenantId, agentId),
                                       (k, stored) -> withGeneration(update.apply(stored), stored.generation() + 1));
    }

    private AgentCapsState reset(AgentCapsState initial) {
        return states.compute(key(initial.tenantId(), initial.agentId()),
                              (k, stored) -> stored == null ? initial : withGeneration(initial, stored.generation() + 1));
    }

    private static String key(String tenantId, String agentId) {
        return tenantId + "/" + agentId;
    }

    private static AgentCapsState withGeneration(AgentCapsState s, long generation) {
        return new AgentCapsState(s.agentId(), s.tenantId(), generation, s.weights(), s.nodeStates());
    }

    @Override
    public SettlingResult settle(AgentCapsState state,
                                 Map<String, Double> inputActivations) {
        return settler.settle(state, inputActivations);
    }

    @Override
    public AgentCapsState updateWeights(AgentCapsState state, WeightUpdateContext context) {
        return weightUpdater.update(state, context);
    }

    public void clear() { states.clear(); }
}
