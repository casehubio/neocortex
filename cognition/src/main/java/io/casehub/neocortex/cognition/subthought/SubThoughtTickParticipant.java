package io.casehub.neocortex.cognition.subthought;

import io.casehub.neocortex.cognition.core.CognitionTickContext;
import io.casehub.neocortex.cognition.core.CognitionTickParticipant;
import io.casehub.neocortex.cognition.core.SubjectResolver;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mentalmodel.MentalStateSignal;
import io.casehub.neocortex.mindmap.intelligence.SubThoughtsEnriched;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SubThoughtTickParticipant implements CognitionTickParticipant {

    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Replaces the clock this component reads time from (system UTC by default). */
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    public java.time.Clock clock() {
        return clock;
    }

    private static final Duration ASYNC_CACHE_TTL = Duration.ofMinutes(5);

    private final RuleBasedSubThoughtExtractor extractor;
    private final @Nullable MentalModelOrchestrator mentalModel;
    private final @Nullable SubjectResolver resolver;

    private final ConcurrentHashMap<String, SubThoughtResult> state = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AsyncCacheEntry> asyncCache = new ConcurrentHashMap<>();

    public SubThoughtTickParticipant(
            RuleBasedSubThoughtExtractor extractor,
            @Nullable MentalModelOrchestrator mentalModel,
            @Nullable SubjectResolver resolver) {
        this.extractor = extractor;
        this.mentalModel = mentalModel;
        this.resolver = resolver;
    }

    @Override
    public void tick(CognitionTickContext context) {
        var observation = context.observation();
        if (observation == null || observation.isBlank()) {return;}

        var agentId  = context.agentId();
        var tenantId = context.tenantId();
        var key      = agentId + ":" + tenantId;

        List<SubThought> sync = extractor.extract(observation, agentId, tenantId);

        var asyncEntry = asyncCache.get(key);
        List<SubThought> async = (asyncEntry != null && !asyncEntry.isExpired(clock.instant()))
                                 ? asyncEntry.subThoughts : List.of();

        List<SubThought> merged = SubThoughts.merge(sync, async);
        state.put(key, new SubThoughtResult(merged, ""));

        pushToMentalModel(merged, agentId, tenantId, context.resolver());
    }

    public @Nullable SubThoughtResult currentSubThoughts(String agentId, String tenantId) {
        return state.get(agentId + ":" + tenantId);
    }

    /** The agent's sub-thoughts, current and delivered asynchronously, or null when none are held. */
    public io.casehub.neocortex.cognition.snapshot.@Nullable SubThoughtSnapshot snapshot(String agentId, String tenantId) {
        var key = agentId + ":" + tenantId;
        var current = state.get(key);
        var async = asyncCache.get(key);
        if (current == null && async == null) {return null;}
        return new io.casehub.neocortex.cognition.snapshot.SubThoughtSnapshot(
                current != null ? current.subThoughts() : null, current != null ? current.observationHash() : null,
                async != null ? async.subThoughts() : null, async != null ? async.cachedAt() : null);
    }

    /** Replaces the agent's sub-thoughts; null clears them. Other agents are untouched. */
    public void restore(String agentId, String tenantId,
                        io.casehub.neocortex.cognition.snapshot.@Nullable SubThoughtSnapshot snapshot) {
        var key = agentId + ":" + tenantId;
        state.remove(key);
        asyncCache.remove(key);
        if (snapshot == null) {return;}
        if (snapshot.current() != null) {
            state.put(key, new SubThoughtResult(snapshot.current(),
                                                snapshot.observationHash() != null ? snapshot.observationHash() : ""));
        }
        if (snapshot.async() != null && snapshot.asyncAt() != null) {
            asyncCache.put(key, new AsyncCacheEntry(snapshot.async(), snapshot.asyncAt()));
        }
    }

    void handleEnriched(SubThoughtsEnriched event) {
        var enriched = event.subThoughts().stream()
                .map(p -> new SubThought(p.type(), p.text(), p.entity(),
                        p.confidence(), SubThought.Source.ASYNC))
                .toList();
        asyncCache.put(event.agentId() + ":" + event.tenantId(),
                new AsyncCacheEntry(enriched, clock.instant()));
    }

    private void pushToMentalModel(List<SubThought> subThoughts, String agentId,
                                   String tenantId, SubjectResolver contextResolver) {
        if (mentalModel == null) {return;}
        var resolverToUse = contextResolver != null ? contextResolver : this.resolver;
        if (resolverToUse == null) {return;}
        Set<String> subjects = resolverToUse.relevantSubjects(agentId, tenantId);
        for (var st : subThoughts) {
            if (!io.casehub.neocortex.memory.experience.SubThoughtTypes.INTENTION.equals(st.type())) {
                continue;
            }
            if (st.entity() != null && subjects.contains(st.entity())) {
                mentalModel.record(
                        new MentalStateSignal.SubThoughtCue(st.type(), st.text(), st.entity(), st.confidence()),
                        agentId, st.entity(), tenantId
                                  );
            }
        }
    }

    private record AsyncCacheEntry(List<SubThought> subThoughts, Instant cachedAt) {
        boolean isExpired(Instant now) {
            return Duration.between(cachedAt, now).compareTo(ASYNC_CACHE_TTL) > 0;
        }
    }
}
