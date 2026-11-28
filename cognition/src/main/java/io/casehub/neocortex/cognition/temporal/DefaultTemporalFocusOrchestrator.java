package io.casehub.neocortex.cognition.temporal;

import io.casehub.neocortex.cognitive.index.AttentionItem;
import io.casehub.neocortex.cognitive.index.EffectiveCognitiveDefaults;
import io.casehub.neocortex.cognitive.index.TemporalEntry;
import io.casehub.neocortex.cognitive.index.TemporalFocus;
import io.casehub.neocortex.cognitive.index.TemporalFocusConfig;
import io.casehub.neocortex.cognitive.index.TemporalQuery;
import io.casehub.platform.api.identity.PrincipalId;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Works out what is temporally salient for an agent: what is coming up and what changed
 * recently, ranked by {@link TemporalFocus} (nearness of upcoming items, recency of past ones).
 *
 * <p>Scoring weights come from the agent's own derived {@link TemporalFocusConfig}, so
 * personality-derived temporal weights have an effect. The look-back window and item cap are
 * design choices, not published values: a week of history and the seven highest-ranked items
 * (the cap follows the usual working-memory span, Miller 1956).
 */
public final class DefaultTemporalFocusOrchestrator implements TemporalFocusOrchestrator {

    private static final Duration LOOK_BACK = Duration.ofDays(7);
    private static final int      QUERY_LIMIT = 40;
    private static final int      MAX_ITEMS   = 7;

    private final Function<TemporalQuery, List<TemporalEntry>> index;
    private final @Nullable EffectiveCognitiveDefaults         defaults;
    private final Clock                                        clock;
    private final Map<String, List<AttentionItem>>             focusByAgent = new ConcurrentHashMap<>();
    private volatile List<AttentionItem>                       latest       = List.of();

    public DefaultTemporalFocusOrchestrator(Function<TemporalQuery, List<TemporalEntry>> index,
                                            @Nullable EffectiveCognitiveDefaults defaults,
                                            Clock clock) {
        this.index    = index;
        this.defaults = defaults;
        this.clock    = clock;
    }

    @Override
    public void tick(String agentId, String tenantId, Set<String> relevantSubjects) {
        Instant now       = clock.instant();
        var     principal = PrincipalId.agent(agentId);
        var     tenants   = List.of(tenantId);

        var entries = new ArrayList<TemporalEntry>();
        entries.addAll(index.apply(TemporalQuery.upcoming(tenants, now, QUERY_LIMIT)
                                                .withCallerPrincipal(principal)));
        entries.addAll(index.apply(TemporalQuery.since(tenants, now.minus(LOOK_BACK), QUERY_LIMIT)
                                                .withEntityIds(relevantSubjects)
                                                .withCallerPrincipal(principal)));

        var ranked = TemporalFocus.focus(entries, now, Map.of(), configFor(agentId, tenantId));
        var top    = ranked.size() > MAX_ITEMS ? List.copyOf(ranked.subList(0, MAX_ITEMS)) : ranked;
        focusByAgent.put(key(agentId, tenantId), top);
        latest = top;
    }

    @Override
    public List<AttentionItem> lastFocus() {
        return latest;
    }

    @Override
    public List<AttentionItem> lastFocus(String agentId, String tenantId) {
        return focusByAgent.getOrDefault(key(agentId, tenantId), List.of());
    }

    private TemporalFocusConfig configFor(String agentId, String tenantId) {
        if (defaults != null) {
            var config = defaults.forAgentOrDefaults(tenantId, agentId).temporalFocus();
            if (config != null) {return config;}
        }
        return TemporalFocusConfig.defaults();
    }

    private static String key(String agentId, String tenantId) {
        return agentId + ":" + tenantId;
    }
}
