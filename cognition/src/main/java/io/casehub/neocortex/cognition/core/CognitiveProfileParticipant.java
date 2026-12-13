package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognitive.index.CognitiveProfile;
import io.casehub.neocortex.cognitive.index.CognitiveProfileQuery;
import io.casehub.neocortex.cognitive.index.EntityKnowledge;
import io.casehub.neocortex.cognitive.index.PerspectivalComparison;
import io.casehub.neocortex.cognitive.index.SocialComparison;
import io.casehub.neocortex.cognitive.index.TemporalSource;
import io.casehub.neocortex.cognition.temporal.TemporalFocusOrchestrator;
import io.casehub.platform.api.identity.PrincipalId;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class CognitiveProfileParticipant implements CognitionTickParticipant {

    private final CognitiveProfile profile;
    private final @Nullable TemporalFocusOrchestrator temporalFocus;
    private final CognitionConfig config;

    /**
     * What one agent knows about the things in front of it, as resolved on that agent's last tick. Kept by
     * agent and tenant: it holds the agent's own memories and feelings, so it is never another agent's.
     * Recomputed on every tick, so it is not in the save point.
     */
    private record Resolved(List<EntityKnowledge> entityKnowledge,
                            Map<String, Map<PrincipalId, EntityKnowledge>> comparisons,
                            Map<String, PerspectivalComparison> socialComparisons) {
        static final Resolved NONE = new Resolved(List.of(), Map.of(), Map.of());
    }

    private final Map<String, Resolved> resolvedByAgent = new ConcurrentHashMap<>();

    private static String key(String agentId, String tenantId) {
        return tenantId + "\u0000" + agentId;
    }

    public CognitiveProfileParticipant(CognitiveProfile profile,
                                       @Nullable TemporalFocusOrchestrator temporalFocus,
                                       CognitionConfig config) {
        this.profile = Objects.requireNonNull(profile);
        this.temporalFocus = temporalFocus;
        this.config = config;
    }

    @Override
    public void tick(CognitionTickContext context) {
        String key = key(context.agentId(), context.tenantId());
        if (!config.entityKnowledgeEnabled()) {
            resolvedByAgent.remove(key);
            return;
        }

        var agentPrincipal = PrincipalId.agent(context.agentId());
        var seeds = collectSeeds(context);
        var resolved = new ArrayList<EntityKnowledge>();
        var comparisons = new LinkedHashMap<String, Map<PrincipalId, EntityKnowledge>>();
        var socialComparisons = new LinkedHashMap<String, PerspectivalComparison>();

        for (var query : seeds) {
            var withPerspective = query.withAsSeenBy(agentPrincipal);
            profile.resolve(withPerspective).ifPresent(ek -> {
                resolved.add(ek);
                if (config.perspectiveComparisonEnabled()) {
                    var subjects = context.resolver().relevantSubjects(
                            context.agentId(), context.tenantId());
                    if (!subjects.isEmpty()) {
                        var agents = new LinkedHashSet<PrincipalId>();
                        for (var s : subjects) agents.add(PrincipalId.agent(s));
                        // What this agent may see of the others' views: never their private records.
                        var cmp = profile.compare(withPerspective, agents, agentPrincipal);
                        if (!cmp.isEmpty()) {
                            comparisons.put(ek.node().id(), cmp);
                            socialComparisons.put(ek.node().id(),
                                    SocialComparison.compare(cmp));
                        }
                    }
                }
            });
        }

        resolvedByAgent.put(key, new Resolved(List.copyOf(resolved), Map.copyOf(comparisons),
                Map.copyOf(socialComparisons)));
    }

    private List<CognitiveProfileQuery> collectSeeds(CognitionTickContext context) {
        var seen = new LinkedHashSet<String>();
        var seeds = new ArrayList<CognitiveProfileQuery>();
        var tenantId = context.tenantId();

        var subjects = context.resolver().relevantSubjects(context.agentId(), tenantId);
        for (var subjectId : subjects) {
            if (seen.add("name:" + subjectId)) {
                seeds.add(CognitiveProfileQuery.byName(subjectId, tenantId));
            }
        }

        if (context.briefing() != null) {
            for (var signal : context.briefing().signals()) {
                var nodeId = signal.sourceNodeId();
                if (nodeId != null && seen.add("id:" + nodeId)) {
                    seeds.add(CognitiveProfileQuery.byId(nodeId, tenantId));
                }
            }
        }

        if (temporalFocus != null) {
            for (var item : temporalFocus.lastFocus(context.agentId(), tenantId)) {
                if (item.entry().source() instanceof TemporalSource.FromMindMap fromMM) {
                    var nodeId = fromMM.node().id();
                    if (seen.add("id:" + nodeId)) {
                        seeds.add(CognitiveProfileQuery.byId(nodeId, tenantId));
                    }
                }
            }
        }

        return seeds;
    }

    private Resolved resolved(String agentId, String tenantId) {
        return resolvedByAgent.getOrDefault(key(agentId, tenantId), Resolved.NONE);
    }

    public List<EntityKnowledge> lastEntityKnowledge(String agentId, String tenantId) {
        return resolved(agentId, tenantId).entityKnowledge();
    }

    public Map<String, Map<PrincipalId, EntityKnowledge>> lastComparisons(String agentId, String tenantId) {
        return resolved(agentId, tenantId).comparisons();
    }

    public Map<String, PerspectivalComparison> lastSocialComparisons(String agentId, String tenantId) {
        return resolved(agentId, tenantId).socialComparisons();
    }
}
