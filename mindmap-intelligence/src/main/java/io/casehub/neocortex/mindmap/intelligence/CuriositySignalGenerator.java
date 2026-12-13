package io.casehub.neocortex.mindmap.intelligence;

import io.casehub.neocortex.cognitive.index.AffectTrajectory;
import io.casehub.neocortex.cognitive.index.AffectTrajectoryAnalyzer;
import io.casehub.neocortex.cognitive.index.CognitiveDefaults;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.TemporalFocusConfig;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryQuery;
import io.casehub.neocortex.memory.mood.AffectEvents;
import io.casehub.neocortex.mindmap.CuriosityConfig;
import io.casehub.neocortex.mindmap.MindMapEdge;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.runtime.MindMapAnalyzer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

@ApplicationScoped
public class CuriositySignalGenerator implements CuriositySignalProvider {

    private final MindMapStore store;
    final CaseMemoryStore memoryStore;
    final CuriosityConfig config;
    final TemporalFocusConfig temporalFocusConfig;
    /** Per-agent derived curiosity and temporal-focus weights; null when not deployed. */
    private final EffectiveCognitiveDefaults effectiveDefaults;
    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    @Inject
    public CuriositySignalGenerator(MindMapStore store,
                                     Instance<CaseMemoryStore> memoryStore,
                                     Instance<CuriosityConfig> config,
                                     Instance<TemporalFocusConfig> temporalFocusConfig,
                                     Instance<EffectiveCognitiveDefaults> effectiveDefaults) {
        this.store = store;
        this.memoryStore = memoryStore.isResolvable() ? memoryStore.get() : null;
        this.config = config.isResolvable() ? config.get() : CuriosityConfig.defaults();
        this.temporalFocusConfig = temporalFocusConfig.isResolvable() ? temporalFocusConfig.get() : null;
        this.effectiveDefaults = effectiveDefaults.isResolvable() ? effectiveDefaults.get() : null;
    }

    CuriositySignalGenerator(MindMapStore store, CaseMemoryStore memoryStore, CuriosityConfig config) {
        this(store, memoryStore, config, null);
    }

    CuriositySignalGenerator(MindMapStore store, CaseMemoryStore memoryStore, CuriosityConfig config,
                              TemporalFocusConfig temporalFocusConfig) {
        this(store, memoryStore, config, temporalFocusConfig, null);
    }

    public CuriositySignalGenerator(MindMapStore store, CaseMemoryStore memoryStore, CuriosityConfig config,
                                    TemporalFocusConfig temporalFocusConfig,
                                    EffectiveCognitiveDefaults effectiveDefaults) {
        this.store = store;
        this.memoryStore = memoryStore;
        this.config = config != null ? config : CuriosityConfig.defaults();
        this.temporalFocusConfig = temporalFocusConfig;
        this.effectiveDefaults = effectiveDefaults;
    }

    /** As the five-argument constructor, reading time from {@code clock}. */
    public CuriositySignalGenerator(MindMapStore store, CaseMemoryStore memoryStore, CuriosityConfig config,
                                    TemporalFocusConfig temporalFocusConfig,
                                    EffectiveCognitiveDefaults effectiveDefaults,
                                    java.time.Clock clock) {
        this(store, memoryStore, config, temporalFocusConfig, effectiveDefaults);
        setClock(clock);
    }

    /** Clock used for every time-dependent decision; replace it to replay deterministically. */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    /** Agents with a cognitive profile in {@code tenantId}; empty when no profiles are deployed. */
    public Set<String> profiledAgents(String tenantId) {
        if (effectiveDefaults == null) {return Set.of();}
        try {
            return effectiveDefaults.agentIds(tenantId);
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    /**
     * Tenant-wide signals with the configured (or default) weights, over every node of the tenant whoever
     * owns it. For tenant-level bookkeeping only (the consolidation scheduler's subgraph priority); never
     * hand these to an agent — use the per-agent overload or {@link #computePublicSignals}.
     */
    @Override
    public List<CuriositySignal> computeSignals(String tenantId, Set<String> recentEntityIds) {
        return compute(tenantId, recentEntityIds, config, temporalFocusConfig);
    }

    /**
     * Signals ranked by one agent's derived curiosity category weights and temporal-focus subgraph
     * weights ({@link io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine}), falling back
     * to the configured weights when the agent has none.
     */
    @Override
    public List<CuriositySignal> computeSignals(String tenantId, String agentId, Set<String> recentEntityIds) {
        CuriosityConfig c = config;
        TemporalFocusConfig tf = temporalFocusConfig;
        if (effectiveDefaults != null && agentId != null) {
            try {
                CognitiveDefaults d = effectiveDefaults.forAgentOrDefaults(tenantId, agentId);
                if (d.curiosity() != null) {c = d.curiosity();}
                if (d.temporalFocus() != null) {tf = d.temporalFocus();}
            } catch (RuntimeException e) {
                // fall back to the configured weights
            }
        }
        // Asked on behalf of one agent: look only at what that agent may see. Every question names a node,
        // and a node of another agent (or one with no owner) must not be named to this one.
        return scopedTo(agentId).compute(tenantId, recentEntityIds, c, tf);
    }

    /**
     * Signals built only from nodes marked public ({@code visibility=public}): the questions that may be
     * put to every agent of the tenant.
     */
    public List<CuriositySignal> computePublicSignals(String tenantId, Set<String> recentEntityIds) {
        return scopedTo(null).compute(tenantId, recentEntityIds, config, temporalFocusConfig);
    }

    /** This generator over the view of the graph one agent may see (null: public nodes only). */
    private CuriositySignalGenerator scopedTo(String agentId) {
        return new CuriositySignalGenerator(
                io.casehub.neocortex.mindmap.AgentScopedMindMapStore.forAgent(store, agentId),
                memoryStore, config, temporalFocusConfig, effectiveDefaults, clock);
    }

    private List<CuriositySignal> compute(String tenantId, Set<String> recentEntityIds,
                                          CuriosityConfig config, TemporalFocusConfig temporalFocusConfig) {
        List<MindMapSubgraph> subgraphs = store.listSubgraphs(tenantId);
        if (subgraphs.isEmpty()) {return List.of();}

        List<CuriositySignal> signals = new ArrayList<>();

        for (MindMapSubgraph sg : subgraphs) {
            collectStructuralSignals(sg, tenantId, signals, config);
            collectQualitySignals(sg, tenantId, signals, config);
            collectTemporalSignals(sg, tenantId, signals, config);
            collectCentralitySignals(sg, tenantId, signals, config);
            collectProximitySignals(sg, tenantId, signals, config, temporalFocusConfig);
        }

        applyCategoryWeights(signals, config);
        applyAffectDampening(signals, tenantId, config);
        applyTopicalDistanceDampening(signals, recentEntityIds, tenantId, config);

        signals.sort(Comparator.comparingDouble(CuriositySignal::score).reversed());
        return signals;
    }

    private void collectStructuralSignals(MindMapSubgraph sg, String tenantId,
                                           List<CuriositySignal> signals, CuriosityConfig config) {
        for (var orphan : MindMapAnalyzer.orphanNodes(store, sg.id(), tenantId)) {
            signals.add(new CuriositySignal(
                SignalCategory.STRUCTURAL, 1.0,
                orphan.nodeId(), sg.type(),
                "What is " + orphan.name() + "'s connection to other entities?",
                "Orphan node: " + orphan.name()));
        }

        var density = MindMapAnalyzer.subgraphDensity(store, sg.id(), tenantId);
        if (density != null && density.density() < config.densityThreshold() && density.nodeCount() > 1) {
            signals.add(new CuriositySignal(
                SignalCategory.STRUCTURAL, 1.0 - density.density(),
                null, sg.type(),
                "What else is part of " + sg.name() + "?",
                "Sparse subgraph: " + sg.name() + " (density " +
                    String.format("%.2f", density.density()) + ")"));
        }
    }

    private void collectQualitySignals(MindMapSubgraph sg, String tenantId,
                                        List<CuriositySignal> signals, CuriosityConfig config) {
        for (var contradiction : MindMapAnalyzer.contradictions(store, sg.id(), tenantId)) {
            String targets = String.join(" vs ", contradiction.conflictingTargets());
            signals.add(new CuriositySignal(
                SignalCategory.QUALITY, 0.9,
                contradiction.nodeId(), sg.type(),
                "Is the information about " + contradiction.name() + " still accurate? "
                    + "Multiple " + contradiction.edgeType() + " targets: " + targets,
                "Contradiction: " + contradiction.name() + " has " +
                    contradiction.conflictingTargets().size() + " " +
                    contradiction.edgeType() + " targets"));
        }

        var lowConf = MindMapAnalyzer.lowConfidenceCluster(store, sg.id(), tenantId, config.lowConfidenceThreshold());
        if (lowConf != null && lowConf.ratio() > config.lowConfidenceRatio()) {
            signals.add(new CuriositySignal(
                SignalCategory.QUALITY, lowConf.ratio(),
                null, sg.type(),
                "Much of the knowledge in " + sg.name() + " is uncertain. Can you confirm?",
                "Low confidence cluster: " + lowConf.lowConfidence() +
                    "/" + lowConf.total() + " nodes below threshold"));
        }

        var unvalidated = MindMapAnalyzer.unvalidatedEdgeRatio(store, sg.id(), tenantId);
        if (unvalidated != null && unvalidated.ratio() > config.unvalidatedRatio()) {
            signals.add(new CuriositySignal(
                SignalCategory.QUALITY, unvalidated.ratio(),
                null, sg.type(),
                "Is the information about " + sg.name() + " still accurate? "
                    + unvalidated.unvalidated() + " unvalidated relationships",
                "Unvalidated edge ratio: " + String.format("%.0f%%", unvalidated.ratio() * 100)));
        }
    }

    private void collectTemporalSignals(MindMapSubgraph sg, String tenantId,
                                         List<CuriositySignal> signals, CuriosityConfig config) {
        Instant now = clock.instant();
        for (var stale : MindMapAnalyzer.staleNodes(store, sg.id(), tenantId, Duration.ofDays(config.staleDaysThreshold()), now)) {
            double staleDays = stale.age().toDays();
            double score = Math.min(1.0, staleDays / config.stalenessDivisor());
            signals.add(new CuriositySignal(
                SignalCategory.TEMPORAL, score,
                stale.nodeId(), sg.type(),
                "Is " + stale.name() + " still relevant? Last updated " +
                    stale.age().toDays() + " days ago.",
                "Stale node: " + stale.name()));
        }
    }

    private void collectCentralitySignals(MindMapSubgraph sg, String tenantId,
                                          List<CuriositySignal> signals, CuriosityConfig config) {
        var betweenness = MindMapAnalyzer.approximateBetweennessCentrality(
                store, sg.id(), tenantId, 100);
        int count = 0;
        for (var bc : betweenness) {
            if (count >= config.topCentrality() || bc.score() <= 0) {break;}
            signals.add(new CuriositySignal(
                    SignalCategory.CENTRALITY, Math.min(1.0, bc.score()),
                    bc.nodeId(), sg.type(),
                    "Tell me more about " + bc.name() + " — it connects many areas of knowledge.",
                    "High betweenness centrality: " + bc.name()));
            count++;
        }

        var degrees = MindMapAnalyzer.degreeCentrality(store, sg.id(), tenantId);
        count = 0;
        for (var deg : degrees) {
            if (count >= config.topCentrality() || deg.degree() <= 1) {break;}
            signals.add(new CuriositySignal(
                    SignalCategory.CENTRALITY, Math.min(1.0, deg.degree() / 10.0),
                    deg.nodeId(), sg.type(),
                    "Tell me more about " + deg.name() + " — it has many connections.",
                    "High degree centrality: " + deg.name()));
            count++;
        }
    }

    private void collectProximitySignals(MindMapSubgraph sg, String tenantId,
                                          List<CuriositySignal> signals, CuriosityConfig config,
                                          TemporalFocusConfig temporalFocusConfig) {
        double sgWeight = temporalFocusConfig != null ? temporalFocusConfig.subgraphProximityWeight(sg.type()) : 1.0;
        Instant now = clock.instant();
        for (MindMapNode node : store.nodesIn(sg.id(), tenantId)) {
            if (node.validFrom() != null && node.validFrom().isAfter(now)) {
                double daysUntil = Duration.between(now, node.validFrom()).toHours() / 24.0;
                double score = (1.0 / (1.0 + daysUntil / config.proximityScale())) * sgWeight;
                signals.add(new CuriositySignal(
                    SignalCategory.PROXIMITY, score,
                    node.id(), sg.type(),
                    "What should I know about " + node.name() + " before it happens?",
                    "Approaching event: " + node.name()));
            }

            if (node.validUntil() != null && node.validUntil().isBefore(now)) {
                signals.add(new CuriositySignal(
                    SignalCategory.TEMPORAL, 0.8,
                    node.id(), sg.type(),
                    "Did " + node.name() + " happen? What was the outcome?",
                    "Past event: " + node.name()));
            }
        }
    }


    private void applyCategoryWeights(List<CuriositySignal> signals, CuriosityConfig config) {
        if (config.categoryWeights().isEmpty()) {return;}
        for (int i = 0; i < signals.size(); i++) {
            CuriositySignal signal = signals.get(i);
            double          weight = config.categoryWeight(signal.category().name());
            if (weight != 1.0) {
                signals.set(i, new CuriositySignal(
                        signal.category(), signal.score() * weight,
                        signal.targetNodeId(), signal.targetSubgraphType(),
                        signal.question(), signal.description()));
            }
        }
    }

    private void applyAffectDampening(List<CuriositySignal> signals, String tenantId, CuriosityConfig config) {
        Map<String, AffectTrajectory> trajectoryCache = new HashMap<>();

        for (int i = 0; i < signals.size(); i++) {
            CuriositySignal signal = signals.get(i);
            if (signal.targetNodeId() == null) {continue;}

            MindMapNode node = store.getNode(signal.targetNodeId(), tenantId);
            if (node == null) {continue;}

            double factor = computeTrajectoryFactor(signal.targetNodeId(), node, tenantId, trajectoryCache, config);
            if (factor != 1.0) {
                signals.set(i, new CuriositySignal(
                        signal.category(), signal.score() * factor,
                        signal.targetNodeId(), signal.targetSubgraphType(),
                        signal.question(), signal.description()));
            }
        }}

    private double computeTrajectoryFactor(String nodeId, MindMapNode node,
                                           String tenantId,
                                           Map<String, AffectTrajectory> cache,
                                           CuriosityConfig config) {
        if (memoryStore == null) {return snapshotFactor(node, config);}

        AffectTrajectory trajectory = cache.computeIfAbsent(nodeId,
                                                            id -> computeTrajectory(id, tenantId, config));

        if (trajectory.sampleCount() < 2) {return snapshotFactor(node, config);}

        double factor = switch (trajectory.trend()) {
            case WORSENING -> 1.0 + Math.min(config.maxBoostFactor(), Math.abs(trajectory.pleasureSlope()));
            case IMPROVING -> Math.max(config.minDampenFactor(),
                                       1.0 - Math.min(config.improvingDampenCap(), Math.abs(trajectory.pleasureSlope())));
            case STABLE -> {
                double p = node.pleasure() != null ? node.pleasure() : 0.0;
                yield p < 0 ? Math.max(config.minDampenFactor(), 1.0 + p) : 1.0;
            }
        };

        if (trajectory.arousalVolatility() > config.volatilityThreshold()) {
            factor *= 1.0 + Math.min(config.volatilityBoostCap(), trajectory.arousalVolatility());
        }

        return factor;
    }

    private double snapshotFactor(MindMapNode node, CuriosityConfig config) {
        if (node.pleasure() != null && node.pleasure() < 0) {
            return Math.max(config.minDampenFactor(), 1.0 + node.pleasure());
        }
        return 1.0;
    }

    private AffectTrajectory computeTrajectory(String nodeId, String tenantId, CuriosityConfig config) {
        var query = MemoryQuery.forSubject(io.casehub.neocortex.memory.Subject.of("node", nodeId), AffectEvents.DOMAIN, tenantId)
                               .withLimit(config.trajectoryLimit());
        List<Memory> memories = memoryStore.query(query);
        return AffectTrajectoryAnalyzer.analyze(memories);
    }


    private void applyTopicalDistanceDampening(List<CuriositySignal> signals,
                                                Set<String> recentEntityIds,
                                                String tenantId,
                                                CuriosityConfig config) {
        if (recentEntityIds == null || recentEntityIds.isEmpty()) return;

        Map<String, Integer> distanceCache = new HashMap<>();
        for (int i = 0; i < signals.size(); i++) {
            CuriositySignal signal = signals.get(i);
            if (signal.targetNodeId() == null) continue;
            if (recentEntityIds.contains(signal.targetNodeId())) continue;

            int distance = distanceCache.computeIfAbsent(signal.targetNodeId(),
                nodeId -> bfsDistance(nodeId, recentEntityIds, tenantId, config));
            if (distance > 0 && distance <= config.maxBfsDepth()) {
                double factor = 1.0 / (1.0 + distance);
                signals.set(i, new CuriositySignal(
                    signal.category(), signal.score() * factor,
                    signal.targetNodeId(), signal.targetSubgraphType(),
                    signal.question(), signal.description()));
            }
        }
    }

    private int bfsDistance(String fromNodeId, Set<String> targetIds, String tenantId, CuriosityConfig config) {
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        Queue<Integer> depths = new LinkedList<>();
        queue.add(fromNodeId);
        depths.add(0);
        visited.add(fromNodeId);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            int depth = depths.poll();

            if (targetIds.contains(current)) return depth;
            if (depth >= config.maxBfsDepth()) continue;

            for (MindMapEdge edge : store.neighbors(current, tenantId)) {
                String neighbor = edge.sourceNodeId().equals(current)
                    ? edge.targetNodeId() : edge.sourceNodeId();
                if (visited.add(neighbor)) {
                    queue.add(neighbor);
                    depths.add(depth + 1);
                }
            }
        }
        return config.maxBfsDepth() + 1;
    }
}
