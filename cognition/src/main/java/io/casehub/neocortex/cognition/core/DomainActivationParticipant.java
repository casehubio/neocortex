package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.index.CorrelationStrength;
import io.casehub.neocortex.cognitive.index.DomainActivation;
import io.casehub.neocortex.cognitive.index.DomainActivationQuery;
import io.casehub.neocortex.cognitive.index.DomainCorrelation;
import io.casehub.neocortex.cognitive.index.DomainPair;
import io.casehub.neocortex.cognitive.index.DomainSignal;
import io.casehub.neocortex.cognitive.index.EventImpact;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.mood.MoodEvents;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.MindMapSubgraph;
import io.casehub.neocortex.mindmap.NodeOwnership;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.platform.api.identity.PrincipalId;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class DomainActivationParticipant implements CognitionTickParticipant {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private static final int MAX_PAIRS = 5;
    /** How far back cross-domain affect correlation reads (memory hygiene keeps experiences this long when it is wired). */
    static final Duration DEFAULT_WINDOW = Duration.ofDays(7);

    private final DomainActivation domainActivation;
    private final MindMapStore mindMapStore;
    private final @Nullable ConsolidationMediator consolidationMediator;
    private final CognitionConfig config;

    /**
     * When each agent's picture was last computed, and the picture itself, by agent and tenant. The picture
     * is one agent's own (which of its domains move together), so nothing here is shared between agents.
     * Both are in the agent save point ({@link #snapshot} / {@link #restore}): the picture is computed
     * only after a consolidation, over a window ending at that moment, so it cannot be recomputed
     * identically later.
     */
    private final Map<String, Instant> lastComputedAt = new ConcurrentHashMap<>();
    private final Map<String, DomainActivationSnapshot> snapshots = new ConcurrentHashMap<>();

    private static String key(String agentId, String tenantId) {
        return tenantId + "\u0000" + agentId;
    }

    public DomainActivationParticipant(DomainActivation domainActivation,
                                       MindMapStore mindMapStore,
                                       @Nullable ConsolidationMediator consolidationMediator,
                                       CognitionConfig config) {
        this.domainActivation = Objects.requireNonNull(domainActivation);
        this.mindMapStore = Objects.requireNonNull(mindMapStore);
        this.consolidationMediator = consolidationMediator;
        this.config = config;
    }

    @Override
    public void tick(CognitionTickContext context) {
        String key = key(context.agentId(), context.tenantId());
        if (!config.domainActivationEnabled()) {
            snapshots.remove(key);
            return;
        }

        if (consolidationMediator != null) {
            var ts = consolidationMediator.lastConsolidationTimestamp(context.tenantId());
            if (ts == null || !ts.isAfter(lastComputedAt.getOrDefault(key, Instant.EPOCH))) {
                return;
            }
        }

        // Only the domains this agent has something in: subgraphs holding at least one node that is its
        // own or public. Another agent's subgraphs, and nodes with no owner, are not its domains.
        var cognitiveSubgraphs = mindMapStore.listSubgraphs(context.tenantId()).stream()
                .filter(sg -> SubgraphTypes.COGNITIVE.equals(sg.type()))
                .filter(sg -> mindMapStore.nodesIn(sg.id(), context.tenantId()).stream()
                        .anyMatch(n -> NodeOwnership.visibleTo(n, context.agentId())))
                .toList();

        if (cognitiveSubgraphs.size() < 2) {
            snapshots.remove(key);
            return;
        }

        snapshots.put(key, computeCascade(context, cognitiveSubgraphs));
        lastComputedAt.put(key, clock.instant());
    }

    /** The cross-domain picture last computed for this agent in this tenant, or null. */
    public @Nullable DomainActivationSnapshot lastSnapshot(String agentId, String tenantId) {
        return snapshots.get(key(agentId, tenantId));
    }

    /** What is held for this agent in this tenant, for the agent save point; null when nothing is. */
    public io.casehub.neocortex.cognition.snapshot.@Nullable DomainActivationStateSnapshot snapshot(
            String agentId, String tenantId) {
        String key = key(agentId, tenantId);
        Instant computedAt = lastComputedAt.get(key);
        DomainActivationSnapshot picture = snapshots.get(key);
        if (computedAt == null && picture == null) {return null;}
        return new io.casehub.neocortex.cognition.snapshot.DomainActivationStateSnapshot(computedAt,
                io.casehub.neocortex.cognition.snapshot.DomainActivationStateSnapshot.pictureOf(picture));
    }

    /** Replaces what is held for this agent in this tenant; null clears it. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable DomainActivationStateSnapshot saved) {
        String key = key(agentId, tenantId);
        lastComputedAt.remove(key);
        snapshots.remove(key);
        if (saved == null) {return;}
        if (saved.lastComputedAt() != null) {lastComputedAt.put(key, saved.lastComputedAt());}
        DomainActivationSnapshot picture = saved.livePicture();
        if (picture != null) {snapshots.put(key, picture);}
    }

    private DomainActivationSnapshot computeCascade(CognitionTickContext context,
                                                     List<MindMapSubgraph> subgraphs) {
        var principal = PrincipalId.agent(context.agentId());
        var tenantId = context.tenantId();
        var from = clock.instant().minus(DEFAULT_WINDOW);
        var to = clock.instant();

        var pairCorrelations = new LinkedHashMap<DomainPair, DomainCorrelation>();
        var domainSignals = new LinkedHashMap<String, DomainSignal>();
        var subgraphNames = subgraphs.stream()
                .collect(Collectors.toMap(MindMapSubgraph::id, MindMapSubgraph::name,
                        (a, b) -> a, LinkedHashMap::new));

        for (int i = 0; i < subgraphs.size(); i++) {
            for (int j = i + 1; j < subgraphs.size(); j++) {
                var query = DomainActivationQuery.between(principal, tenantId,
                        subgraphs.get(i).id(), subgraphs.get(j).id())
                        .withFrom(from).withTo(to);
                domainActivation.correlate(query).ifPresent(result -> {
                    pairCorrelations.putAll(result.correlations());
                    domainSignals.putAll(result.domains());
                });
            }
        }

        var strongPairs = pairCorrelations.entrySet().stream()
                .filter(e -> e.getValue().strength().ordinal() <= CorrelationStrength.MODERATE.ordinal())
                .sorted(Comparator.comparingDouble(e -> -e.getValue().dtwSimilarity()))
                .limit(MAX_PAIRS)
                .map(Map.Entry::getKey)
                .toList();

        var contextDomains = Set.of(MoodEvents.DOMAIN, ExperienceEvents.DOMAIN);
        var moodCorrelations = new LinkedHashMap<DomainPair, Map<String, DomainCorrelation>>();
        var experienceImpacts = new LinkedHashMap<DomainPair, Map<String, EventImpact>>();

        for (var pair : strongPairs) {
            var detailQuery = DomainActivationQuery.between(principal, tenantId,
                    pair.subgraphIdA(), pair.subgraphIdB())
                    .withContextDomains(contextDomains)
                    .withEventWindow(Duration.ofHours(2))
                    .withFrom(from).withTo(to);
            domainActivation.correlate(detailQuery).ifPresent(detail -> {
                var moodCorrs = detail.contextCorrelations().get(MoodEvents.DOMAIN);
                if (moodCorrs != null && !moodCorrs.isEmpty()) {
                    moodCorrelations.put(pair, moodCorrs);
                }
                var expImpacts = detail.eventImpacts().get(ExperienceEvents.DOMAIN);
                if (expImpacts != null && !expImpacts.isEmpty()) {
                    experienceImpacts.put(pair, expImpacts);
                }
            });
        }

        return new DomainActivationSnapshot(
                pairCorrelations, moodCorrelations, experienceImpacts,
                domainSignals, subgraphNames, clock.instant());
    }
}
