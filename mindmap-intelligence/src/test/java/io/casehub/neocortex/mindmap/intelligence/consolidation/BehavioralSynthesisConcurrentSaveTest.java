package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.caps.AgentCapsState;
import io.casehub.neocortex.caps.CapsEngine;
import io.casehub.neocortex.caps.CapsTopology;
import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.ConnectionWeight;
import io.casehub.neocortex.caps.SettlingResult;
import io.casehub.neocortex.caps.SituationActivation;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.caps.StaleCapsStateException;
import io.casehub.neocortex.caps.WeightUpdateContext;
import io.casehub.neocortex.caps.engine.CapsSettler;
import io.casehub.neocortex.caps.engine.CapsTopologyLoader;
import io.casehub.neocortex.caps.engine.CapsWeightUpdater;
import io.casehub.neocortex.caps.engine.DispositionWeightMapper;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consolidation learning and a concurrent CAPS writer (per-tick regulation, for example) must not
 * lose each other's updates.
 *
 * <p>The engine below has caps-testing's {@code InMemoryCapsEngine} contract (generation
 * compare-and-set in {@code saveState}, {@link StaleCapsStateException} on a stale write, the
 * interface's retrying {@code updateAndSave}). caps-testing itself cannot be a dependency here:
 * caps-testing depends on memory-seeding, which has a test dependency on mindmap-intelligence.
 */
class BehavioralSynthesisConcurrentSaveTest {

    private static final String TENANT = "t1";
    private static final String AGENT = "agent1";
    /** Connection the concurrent writer changes; not touched by reward learning. */
    private static final String OTHER_CONN = "betrayal__FFFS_activation";

    static class CasCapsEngine implements CapsEngine {
        final CapsTopology topology = new CapsTopologyLoader().loadFromClasspath("caps-topology.yaml");
        final CapsSettler settler = new CapsSettler(topology);
        final CapsWeightUpdater updater = new CapsWeightUpdater(topology);
        final DispositionWeightMapper mapper = new DispositionWeightMapper(topology);
        final Map<String, AgentCapsState> states = new ConcurrentHashMap<>();
        /** Runs once, after the phase settled and before its write. */
        Runnable interleave;
        final AtomicBoolean interleaved = new AtomicBoolean();

        @Override public CapsTopology topology() {return topology;}

        @Override public AgentCapsState loadState(String t, String a) {return states.get(t + "/" + a);}

        @Override public void saveState(AgentCapsState s) {
            states.compute(s.tenantId() + "/" + s.agentId(), (k, stored) -> {
                if (stored == null) {return s;}
                if (s.generation() < stored.generation()) {
                    throw new StaleCapsStateException(s.tenantId(), s.agentId(), s.generation(), stored.generation());
                }
                long next = s.generation() > stored.generation() ? s.generation() : stored.generation() + 1;
                return new AgentCapsState(s.agentId(), s.tenantId(), next, s.weights(), s.nodeStates());
            });
        }

        @Override public AgentCapsState initializeAgent(String t, String a, DispositionAxes d) {
            AgentCapsState s = mapper.initializeWeights(t, a, d);
            states.put(t + "/" + a, s);
            return s;
        }

        @Override public SettlingResult settle(AgentCapsState state, Map<String, Double> in) {
            SettlingResult r = settler.settle(state, in);
            if (interleave != null && interleaved.compareAndSet(false, true)) {
                interleave.run();
            }
            return r;
        }

        @Override public AgentCapsState updateWeights(AgentCapsState state, WeightUpdateContext ctx) {
            return updater.update(state, ctx);
        }
    }

    @Test
    void learningAndAConcurrentWriteAreBothKept() {
        var store = new InMemoryMindMapStore();
        var engine = new CasCapsEngine();
        engine.initializeAgent(TENANT, AGENT,
                new DispositionAxes("collaborative", "principled", "measured", "semi-autonomous", null));
        AgentCapsState initial = engine.loadState(TENANT, AGENT);

        // Another writer saves between the phase's load and its save.
        engine.interleave = () -> {
            AgentCapsState current = engine.loadState(TENANT, AGENT);
            Map<String, ConnectionWeight> w = new HashMap<>(current.weights());
            w.put(OTHER_CONN, new ConnectionWeight(0.99, w.get(OTHER_CONN).precision()));
            engine.saveState(new AgentCapsState(AGENT, TENANT, current.generation(), w, current.nodeStates()));
        };

        SituationClassifier classifier = (d, m, c) ->
                new ClassificationResult(List.of(new SituationActivation("reward", 0.9)));
        var phase = new BehavioralSynthesisPhase(store, engine, classifier, 20);
        String cognitive = store.createSubgraph(new SubgraphInput("Cognitive", SubgraphTypes.COGNITIVE, null), TENANT);
        store.addNode(NodeInput.of("Rewarded for the work", cognitive)
                               .withProperties(Map.of("source-memory-id", "m1", "agent-id", AGENT,
                                                      "event-type", "outcome", "graduation-score", "0.9"))
                               .withPad(0.8, 0.4, 0.3), TENANT);

        phase.run(TENANT, List.of());

        assertThat(engine.interleaved).isTrue();
        AgentCapsState end = engine.loadState(TENANT, AGENT);
        // The concurrent writer's change survives ...
        assertThat(end.weights().get(OTHER_CONN).excitatory()).isEqualTo(0.99);
        // ... and so does the consolidation learning step (reward -> BAS strengthened by a positive outcome).
        assertThat(end.weights().get("reward__BAS_activation").excitatory())
                .isNotEqualTo(initial.weights().get("reward__BAS_activation").excitatory());
        assertThat(end.generation()).isGreaterThanOrEqualTo(initial.generation() + 2);
    }
}
