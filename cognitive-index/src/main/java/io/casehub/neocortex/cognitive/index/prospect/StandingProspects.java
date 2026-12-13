package io.casehub.neocortex.cognitive.index.prospect;

import io.casehub.neocortex.cognitive.AffectType;
import io.casehub.neocortex.cognitive.AlmaPadTable;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.mood.AffectEvents;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.platform.api.identity.PrincipalId;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The prospects an agent is holding, read from the dated events it knows about.
 *
 * <p>Prospects are not stored: they are derived each time from the knowledge graph and the
 * clock, so they persist exactly as long as the event is ahead and need no state to save.
 * What is stored is the feeling: each time a prospect's intensity moves by a noticeable amount,
 * an anticipatory affect entry is written against the event. That makes the build-up toward an
 * event a trajectory that can be read back, separate from how the event itself is regarded.
 */
public final class StandingProspects {

    /** A change in intensity smaller than this is not written to the affect history. */
    static final double RECORD_STEP = 0.05;
    private static final int QUERY_LIMIT = 200;

    private final MindMapStore store;
    private final CaseMemoryStore memoryStore;
    private final Clock clock;
    private final AnticipationConfig config;
    private final Map<String, Double> lastRecorded = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> settled = new ConcurrentHashMap<>();

    /**
     * @param memoryStore where anticipatory affect is written; may be null, in which case
     *                    prospects are still derived but leave no history
     */
    public StandingProspects(MindMapStore store, CaseMemoryStore memoryStore, Clock clock,
                             AnticipationConfig config) {
        this.store = store;
        this.memoryStore = memoryStore;
        this.clock = clock;
        this.config = config;
    }

    /** The agent's prospects now, strongest first. Reads only what the agent is allowed to see. */
    public List<Prospect> current(String agentId, String tenantId) {
        Instant now = clock.instant();
        var upcoming = store.search(MindMapQuery.of(tenantId, QUERY_LIMIT)
                                                .withValidAfter(now.minus(config.awaitingOutcome()))
                                                .withValidBefore(now.plus(config.horizon()))
                                                .withCallerPrincipal(PrincipalId.agent(agentId)))
                            // The agent's own events and the public ones: an event with no owner is
                            // nobody's prospect (io.casehub.neocortex.cognitive.AgentVisibility).
                            .stream().filter(n -> io.casehub.neocortex.mindmap.NodeOwnership.visibleTo(n, agentId)).toList();
        var settledHere = settled.getOrDefault(agentId + "\u0000" + tenantId, Set.of());
        return Anticipation.anticipate(upcoming, now, config).stream()
                           .filter(p -> !settledHere.contains(p.nodeId())).toList();
    }

    /**
     * The agent has learned how this event turned out, or that it will not happen. It is no
     * longer a prospect for this agent, whatever the clock says.
     */
    public void settle(String agentId, String tenantId, String nodeId) {
        settled.computeIfAbsent(agentId + "\u0000" + tenantId, k -> ConcurrentHashMap.newKeySet()).add(nodeId);
    }

    /** The events this agent has seen settled. */
    public Set<String> settled(String agentId, String tenantId) {
        return Set.copyOf(settled.getOrDefault(agentId + "\u0000" + tenantId, Set.of()));
    }

    /**
     * Reads the agent's prospects and writes anticipatory affect for those whose intensity has
     * moved since it was last written.
     */
    public List<Prospect> currentAndRecord(String agentId, String tenantId) {
        var prospects = current(agentId, tenantId);
        if (memoryStore == null) {return prospects;}
        for (Prospect prospect : prospects) {
            String key = agentId + "\u0000" + tenantId + "\u0000" + prospect.nodeId();
            Double previous = lastRecorded.get(key);
            if (previous != null && Math.abs(prospect.intensity() - previous) < RECORD_STEP) {continue;}
            var pad = AlmaPadTable.project(prospect.kind(), prospect.intensity());
            try {
                memoryStore.store(AffectEvents.toMemoryInput(prospect.nodeId(), tenantId,
                                                             pad.pleasure(), pad.arousal(), pad.dominance(),
                                                             AffectType.ANTICIPATORY, PrincipalId.agent(agentId)));
                lastRecorded.put(key, prospect.intensity());
            } catch (SecurityException e) {
                throw e;
            } catch (RuntimeException e) {
                // History is best effort; the prospect itself is unaffected.
            }
        }
        return prospects;
    }

    /**
     * The intensity last written to the affect history for each of the agent's events, keyed by
     * event node id. With {@link #settled(String, String)} this is everything this object holds
     * for the agent; the prospects themselves are derived from the graph and the clock.
     */
    public Map<String, Double> lastRecorded(String agentId, String tenantId) {
        String prefix = agentId + "\u0000" + tenantId + "\u0000";
        var out = new java.util.TreeMap<String, Double>();
        lastRecorded.forEach((k, v) -> {if (k.startsWith(prefix)) {out.put(k.substring(prefix.length()), v);}});
        return Map.copyOf(out);
    }

    /**
     * Replaces what is held for the agent with saved values: the intensity last written per
     * event and the events it has seen settled. Other agents are untouched.
     */
    public void restore(String agentId, String tenantId, Map<String, Double> recorded, Set<String> settledNodes) {
        forget(agentId, tenantId);
        String prefix = agentId + "\u0000" + tenantId + "\u0000";
        recorded.forEach((nodeId, value) -> lastRecorded.put(prefix + nodeId, value));
        if (!settledNodes.isEmpty()) {
            var set = ConcurrentHashMap.<String>newKeySet();
            set.addAll(settledNodes);
            settled.put(agentId + "\u0000" + tenantId, set);
        }
    }

    /** Forgets what was last written for an agent, for example when it is evicted. */
    public void forget(String agentId, String tenantId) {
        String prefix = agentId + "\u0000" + tenantId + "\u0000";
        lastRecorded.keySet().removeIf(k -> k.startsWith(prefix));
        settled.remove(agentId + "\u0000" + tenantId);
    }
}
