package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.inference.DenseEmbedder;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.memory.experience.GraduationClassifier;
import io.casehub.neocortex.memory.experience.GraduationContext;
import io.casehub.neocortex.memory.experience.GraduationResult;
import io.casehub.neocortex.memory.experience.GraduationScorer;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.MindMapConfidenceDefaults;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SignalCategory;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.intelligence.SubgraphUtils;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

// Models sleep-dependent memory consolidation — Walker (2017), Stickgold & Walker (2013)
@ApplicationScoped
@Priority(15)
public class ExperienceConsolidationPhase implements ConsolidationPhase {

    private static final Logger LOG = Logger.getLogger(
        ExperienceConsolidationPhase.class.getName());
    private static final String SENTINEL_NAME = "_consolidation-state";
    private static final String CURSOR_PROPERTY = "graduation-cursor";
    /** Pre-rework sentinel keys; removed on the next save. */
    private static final String LEGACY_BLOCKED_TICKS_PREFIX = "blocked-ticks:";
    private static final String PENDING_PREFIX = "pending:";
    /** Design heuristic: bounds the pending set kept on the sentinel node. */
    static final int MAX_PENDING = 200;
    /** Design heuristic: read bound for one agent's experiences about one subject. */
    static final int MAX_EVIDENCE = 100;
    /** Design heuristic: graduated node names are short propositions. */
    static final int MAX_NAME_LENGTH = 80;


    private final CaseMemoryStore memoryStore;
    private final MindMapStore mindMapStore;
    private final List<AttentionSignal> pendingSignals = new ArrayList<>();
    private final GraduationScorer scorer;
    private final GraduationClassifier classifier;
    private final double threshold;
    private final int maxPerPass;
    private final int minCorroboration;
    private final TextSimilarityCorroborator textSimilarity;
    private final io.casehub.neocortex.cognition.memory.ConsolidationSummariser summariser;


    @Inject
    public ExperienceConsolidationPhase(
            CaseMemoryStore memoryStore,
            MindMapStore mindMapStore,
            Instance<GraduationScorer> scorer,
            Instance<GraduationClassifier> classifier,
            Instance<ExperienceConsolidationConfig> config,
            Instance<DenseEmbedder> embeddingModel,
            Instance<io.casehub.neocortex.cognition.memory.ConsolidationSummariser> summariser) {
        this.memoryStore  = memoryStore;
        this.mindMapStore = mindMapStore;
        ExperienceConsolidationConfig c = config.isResolvable() ? config.get() : null;
        this.threshold        = c != null ? c.threshold() : 0.5;
        this.maxPerPass       = c != null ? c.maxPerPass() : 20;
        this.minCorroboration = c != null ? c.minCorroboration() : 2;
        this.scorer       = scorer.isResolvable() ? scorer.get() : new DefaultGraduationScorer(this.minCorroboration);
        this.classifier   = classifier.isResolvable() ? classifier.get() : new DefaultGraduationClassifier();
        boolean tsEnabled = c != null && c.textSimilarity() != null && c.textSimilarity().enabled();
        if (tsEnabled) {
            double         embThreshold = c.textSimilarity().embeddingThreshold();
            double         kwThreshold  = c.textSimilarity().keywordThreshold();
            DenseEmbedder  model         = embeddingModel.isResolvable() ? embeddingModel.get() : null;
            this.textSimilarity = new TextSimilarityCorroborator(model, embThreshold, kwThreshold);
        } else {
            this.textSimilarity = null;
        }
        // LLM naming is opt-in: it costs one model call per graduated memory.
        boolean llmNaming = c != null && c.llmNaming();
        this.summariser = llmNaming && summariser.isResolvable() ? summariser.get() : null;
    }

    ExperienceConsolidationPhase(CaseMemoryStore memoryStore,
                                  MindMapStore mindMapStore,
                                  GraduationScorer scorer,
                                  GraduationClassifier classifier,
                                  double threshold,
                                  int maxPerPass) {
        this(memoryStore, mindMapStore, scorer, classifier, threshold, maxPerPass, 2);
    }

    ExperienceConsolidationPhase(CaseMemoryStore memoryStore,
                                 MindMapStore mindMapStore,
                                 GraduationScorer scorer,
                                 GraduationClassifier classifier,
                                 double threshold,
                                 int maxPerPass,
                                 int minCorroboration) {
        this(memoryStore, mindMapStore, scorer, classifier, threshold, maxPerPass, minCorroboration, null);
    }

    ExperienceConsolidationPhase(CaseMemoryStore memoryStore,
                                 MindMapStore mindMapStore,
                                 GraduationScorer scorer,
                                 GraduationClassifier classifier,
                                 double threshold,
                                 int maxPerPass,
                                 int minCorroboration,
                                 TextSimilarityCorroborator textSimilarity) {
        this(memoryStore, mindMapStore, scorer, classifier, threshold, maxPerPass, minCorroboration,
             textSimilarity, null);
    }

    ExperienceConsolidationPhase(CaseMemoryStore memoryStore,
                                 MindMapStore mindMapStore,
                                 GraduationScorer scorer,
                                 GraduationClassifier classifier,
                                 double threshold,
                                 int maxPerPass,
                                 int minCorroboration,
                                 TextSimilarityCorroborator textSimilarity,
                                 io.casehub.neocortex.cognition.memory.ConsolidationSummariser summariser) {
        this.summariser       = summariser;
        this.memoryStore      = memoryStore;
        this.mindMapStore     = mindMapStore;
        this.scorer           = scorer;
        this.classifier       = classifier;
        this.threshold        = threshold;
        this.maxPerPass       = maxPerPass;
        this.minCorroboration = minCorroboration;
        this.textSimilarity   = textSimilarity;
    }


    private volatile java.time.Clock clock = java.time.Clock.systemUTC();

    /** Clock used for every time-dependent decision; replace it to replay deterministically. */
    @Override
    public void setClock(java.time.Clock clock) {
        this.clock = java.util.Objects.requireNonNull(clock, "clock");
    }

    @Override
    public String name() {
        return "experience-consolidation";
    }

    @Override
    public void beginTick() {
        pendingSignals.clear();
    }

    @Override
    public List<AttentionSignal> signals() {
        var result = List.copyOf(pendingSignals);
        pendingSignals.clear();
        return result;
    }

    /**
     * One graduation pass.
     *
     * <p>The cursor always advances over the scanned window. A memory that would graduate but
     * lacks corroboration is parked in a pending set (on the sentinel node) and re-checked
     * only when a later window brings new experiences of the same agent about the same
     * subject: new evidence is what can change its score. The previous design held the cursor
     * behind the first blocked memory, so one uncorroborated observation pinned the
     * {@code maxPerPass} window for ten passes and was then dropped.
     *
     * <p>Corroboration counts distinct <em>other</em> experiences of the same perceiver about
     * the same subject. Repetition by one observer is the evidence for consolidating an
     * episodic trace into a semantic one (complementary learning systems; McClelland,
     * McNaughton &amp; O'Reilly 1995); other agents' memories are not this agent's evidence.
     */
    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        String cursor = loadCursor(tenantId);

        List<Memory> window = memoryStore.scan(
                new MemoryScanRequest(tenantId,
                                      ExperienceEvents.DOMAIN.name(),
                                      null, null,
                                      maxPerPass,
                                      cursor));
        Map<String, PendingKey> pending = loadPending(tenantId);

        LOG.fine("Experience consolidation: cursor=" + cursor + " found=" + window.size()
                 + " pending=" + pending.size() + " for tenant=" + tenantId);
        if (window.isEmpty()) {return;}

        // Evidence keys touched by this window; only pending memories with one of these are re-checked.
        Set<PendingKey> touched = new java.util.HashSet<>();
        for (Memory m : window) {
            PendingKey key = PendingKey.of(m);
            if (key != null) {touched.add(key);}
        }
        Map<PendingKey, List<Memory>> evidence = new HashMap<>();
        for (PendingKey key : touched) {
            evidence.put(key, loadEvidence(key, tenantId));
        }

        List<Memory> candidates = new ArrayList<>(window);
        Set<String> windowIds = window.stream().map(Memory::memoryId).collect(Collectors.toSet());
        for (var entry : new ArrayList<>(pending.entrySet())) {
            if (windowIds.contains(entry.getKey()) || !touched.contains(entry.getValue())) {continue;}
            Optional<Memory> memory = evidence.get(entry.getValue()).stream()
                                              .filter(m -> m.memoryId().equals(entry.getKey()))
                                              .findFirst();
            if (memory.isPresent()) {
                candidates.add(memory.get());
            } else {
                pending.remove(entry.getKey()); // erased, or outside the evidence read bound
            }
        }

        Map<String, String> agentSubgraphs    = new HashMap<>();
        Set<String>         existingSourceIds = new java.util.HashSet<>(loadExistingSourceMemoryIds(tenantId));
        List<NodeInput>     graduatedInputs   = new ArrayList<>();

        for (Memory memory : candidates) {
            try {
                if (existingSourceIds.contains(memory.memoryId())) {
                    pending.remove(memory.memoryId());
                    continue;
                }
                PendingKey key = PendingKey.of(memory);
                String memoryAgentId = memory.subject() != null ? memory.subject().id() : null;
                GraduationContext context = key != null
                        ? corroborationContext(memory, evidence.get(key), tenantId, memoryAgentId)
                        : new GraduationContext(Integer.MAX_VALUE, 0, tenantId, memoryAgentId);
                double score = scorer.score(memory, context);
                if (score < threshold) {
                    if (key != null && wouldGraduateWithCorroboration(memory, tenantId, memoryAgentId)) {
                        pending.put(memory.memoryId(), key);
                    } else {
                        pending.remove(memory.memoryId());
                    }
                    continue;
                }

                graduatedInputs.add(graduatedNode(memory, score, tenantId, agentSubgraphs));
                existingSourceIds.add(memory.memoryId());
                pending.remove(memory.memoryId());
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to graduate memory "
                                       + memory.memoryId() + " for tenant " + tenantId, e);
            }
        }

        LOG.fine("Experience consolidation: " + graduatedInputs.size() + " memories graduated for tenant=" + tenantId);
        if (!graduatedInputs.isEmpty()) {
            mindMapStore.addNodes(graduatedInputs, tenantId);
            for (NodeInput input : graduatedInputs) {
                pendingSignals.add(new AttentionSignal(
                        input.properties().get("agent-id"), tenantId,
                        SignalCategory.EXPERIENCE_GRADUATED,
                        null, input.name(), 0.6,
                        "experience graduated to " + input.properties().getOrDefault("cognitiveKind", "unknown")));
            }
        }

        String lastId = window.get(window.size() - 1).memoryId();
        savePendingAndCursor(tenantId, pending, lastId.equals(cursor) ? null : lastId);
    }

    /** Agent + observed subject: the unit of corroborating evidence. */
    record PendingKey(String agentId, String subject) {
        static PendingKey of(Memory m) {
            String observed = m.attributes().get(ExperienceAttributeKeys.SUBJECT);
            String agent = m.subject() != null ? m.subject().id() : null;
            return observed == null || agent == null ? null : new PendingKey(agent, observed);
        }

        String encode() { return agentId + SEP + subject; }

        static PendingKey decode(String value) {
            int i = value.indexOf(SEP);
            return i <= 0 ? null : new PendingKey(value.substring(0, i), value.substring(i + 1));
        }

        private static final String SEP = "\u001F";
    }

    /** The agent's own experiences about the subject, most recent first, bounded. */
    private List<Memory> loadEvidence(PendingKey key, String tenantId) {
        var scan = new MemoryScanRequest(tenantId,
                                         ExperienceEvents.DOMAIN.name(),
                                         ExperienceAttributeKeys.SUBJECT, key.subject(),
                                         MAX_EVIDENCE, null,
                                         io.casehub.platform.api.identity.PrincipalId.agent(key.agentId()),
                                         MemoryScanRequest.Order.NEWEST_FIRST);
        return memoryStore.scan(scan).stream()
                          .filter(m -> m.subject() != null && key.agentId().equals(m.subject().id()))
                          .toList();
    }

    private GraduationContext corroborationContext(Memory memory, List<Memory> evidence,
                                                   String tenantId, String agentId) {
        List<Memory> others = evidence == null ? List.of()
                : evidence.stream().filter(m -> !m.memoryId().equals(memory.memoryId())).toList();
        int count = others.size();
        int textSimCount = 0;
        if (textSimilarity != null && count < minCorroboration) {
            textSimCount = textSimilarity.countSimilar(memory, others);
        }
        return new GraduationContext(count, textSimCount, tenantId, agentId);
    }

    /** True when the memory fails only for lack of corroboration (so new evidence can change it). */
    private boolean wouldGraduateWithCorroboration(Memory memory, String tenantId, String agentId) {
        // Integer.MAX_VALUE means "no entity to corroborate" (gate-exempt, no corroboration
        // evidence); this question is about ample corroboration, so use a large finite count.
        return scorer.score(memory, new GraduationContext(AMPLE_CORROBORATION, 0, tenantId, agentId)) >= threshold;
    }

    /** A corroboration count above any configured gate. */
    static final int AMPLE_CORROBORATION = 1_000;

    private NodeInput graduatedNode(Memory memory, double score, String tenantId,
                                    Map<String, String> agentSubgraphs) {
        GraduationResult result = classifier.classify(memory);

        Map<String, String> properties = new HashMap<>(result.properties());
        properties.put("source-memory-id", memory.memoryId());
        properties.put("source-text", memory.text() != null ? memory.text() : "");
        properties.put("graduation-score", String.valueOf(score));
        properties.put("event-type",
                       memory.attributes().getOrDefault(
                               ExperienceAttributeKeys.EVENT_TYPE, "unknown"));
        properties.put("agent-id", memory.subject().id());
        properties.put("cognitiveKind", result.cognitiveKind());

        String agentId = memory.subject().id();
        String subgraphId = agentSubgraphs.computeIfAbsent(agentId,
                id -> SubgraphUtils.ensureNamedSubgraph(mindMapStore,
                        "cognitive-" + id, SubgraphTypes.COGNITIVE, tenantId));

        NodeInput nodeInput = NodeInput.of(propositionName(result, memory), subgraphId)
                                       .withConfidence(MindMapConfidenceDefaults.forOrigin(
                                               result.confidenceOrigin(), clock.instant()))
                                       .withProvenance("experience-consolidation")
                                       .withProperties(properties);

        if (memory.pleasure() != null) {nodeInput = nodeInput.withPleasure(memory.pleasure());}
        if (memory.arousal() != null) {nodeInput = nodeInput.withArousal(memory.arousal());}
        if (memory.dominance() != null) {nodeInput = nodeInput.withDominance(memory.dominance());}
        return nodeInput;
    }

    private String propositionName(GraduationResult result, Memory memory) {
        if (summariser != null && memory.text() != null && !memory.text().isBlank()) {
            try {
                String summary = summariser.summarise(List.of(memory.text()));
                if (summary != null && !summary.isBlank()) {
                    return shorten(firstSentence(summary), MAX_NAME_LENGTH);
                }
            } catch (Exception e) {
                LOG.log(Level.FINE, "Summariser failed; using deterministic name", e);
            }
        }
        return graduatedNodeName(result, memory);
    }

    private Map<String, PendingKey> loadPending(String tenantId) {
        var result = new java.util.TreeMap<String, PendingKey>();
        findSentinelNode(tenantId).ifPresent(sentinel -> {
            for (var entry : sentinel.properties().entrySet()) {
                if (entry.getKey().startsWith(PENDING_PREFIX)) {
                    PendingKey key = PendingKey.decode(entry.getValue());
                    if (key != null) {result.put(entry.getKey().substring(PENDING_PREFIX.length()), key);}
                }
            }
        });
        return result;
    }

    private void savePendingAndCursor(String tenantId, Map<String, PendingKey> pending, String newCursor) {
        // Bound the pending set; the oldest (lowest id) are dropped first.
        var bounded = new java.util.TreeMap<>(pending);
        while (bounded.size() > MAX_PENDING) {bounded.pollFirstEntry();}

        Map<String, String> wanted = new HashMap<>();
        bounded.forEach((id, key) -> wanted.put(PENDING_PREFIX + id, key.encode()));
        if (newCursor != null) {wanted.put(CURSOR_PROPERTY, newCursor);}

        Optional<MindMapNode> sentinel = findSentinelNode(tenantId);
        if (sentinel.isEmpty()) {
            if (wanted.isEmpty()) {return;}
            mindMapStore.addNode(
                NodeInput.of(SENTINEL_NAME, findOrCreateTypeSystemSubgraph(tenantId))
                    .withProperties(wanted)
                    .withProvenance("experience-consolidation"),
                tenantId);
            return;
        }
        var toRemove = new java.util.HashSet<String>();
        for (var key : sentinel.get().properties().keySet()) {
            if ((key.startsWith(PENDING_PREFIX) || key.startsWith(LEGACY_BLOCKED_TICKS_PREFIX))
                && !wanted.containsKey(key)) {
                toRemove.add(key);
            }
        }
        var toSet = new HashMap<String, String>();
        wanted.forEach((k, v) -> {
            if (!v.equals(sentinel.get().properties().get(k))) {toSet.put(k, v);}
        });
        if (toSet.isEmpty() && toRemove.isEmpty()) {return;}
        NodeUpdate update = NodeUpdate.empty();
        if (!toSet.isEmpty()) {update = update.withPropertiesToSet(toSet);}
        if (!toRemove.isEmpty()) {update = update.withPropertiesToRemove(toRemove);}
        mindMapStore.updateNode(sentinel.get().id(), update, tenantId);
    }

    /**
     * A concise proposition for the node name; the full experience text is kept in the
     * {@code source-text} property. Deterministic: the first sentence of the text, cut at a
     * word boundary, with the graduation anchor (subject, goal or target) prefixed when the
     * sentence does not mention it. The kind is in {@code cognitiveKind}, not the name.
     */
    static String graduatedNodeName(GraduationResult result, Memory memory) {
        String sentence = firstSentence(memory.text() != null ? memory.text() : "");
        String anchor = switch (result.cognitiveKind()) {
            case "belief" -> result.properties().getOrDefault("subject", "");
            case "intention" -> result.properties().getOrDefault("goal", "");
            case "judgment" -> result.properties().getOrDefault("target", "");
            default -> "";
        };
        String name = !anchor.isBlank()
                      && !sentence.toLowerCase(java.util.Locale.ROOT).contains(anchor.toLowerCase(java.util.Locale.ROOT))
                      ? anchor + ": " + sentence : sentence;
        return shorten(name, MAX_NAME_LENGTH);
    }

    static String firstSentence(String text) {
        String collapsed = text.strip().replaceAll("\\s+", " ");
        var m = java.util.regex.Pattern.compile("[.!?;](\\s|$)").matcher(collapsed);
        String first = m.find() ? collapsed.substring(0, m.start()) : collapsed;
        return first.replaceAll("[\\s,:;.!?-]+$", "");
    }

    static String shorten(String text, int maxLen) {
        if (text.length() <= maxLen) {return text;}
        int cut = text.lastIndexOf(' ', maxLen - 1);
        if (cut < maxLen / 2) {cut = maxLen - 1;}
        return text.substring(0, cut).replaceAll("[\\s,:;.!?-]+$", "") + "…";
    }

    private Set<String> loadExistingSourceMemoryIds(String tenantId) {
        return mindMapStore.search(
                MindMapQuery.of(tenantId, 2000).withType(SubgraphTypes.COGNITIVE))
            .stream()
            .map(n -> n.property("source-memory-id"))
            .flatMap(Optional::stream)
            .collect(Collectors.toSet());
    }

    private String loadCursor(String tenantId) {
        return findSentinelNode(tenantId)
            .flatMap(n -> n.property(CURSOR_PROPERTY))
            .orElse(null);
    }

    private Optional<MindMapNode> findSentinelNode(String tenantId) {
        return mindMapStore.search(
                MindMapQuery.of(tenantId, 100).withType(SubgraphTypes.TYPE_SYSTEM))
            .stream()
            .filter(n -> SENTINEL_NAME.equals(n.name()))
            .findFirst();
    }

    private String findOrCreateTypeSystemSubgraph(String tenantId) {
        return SubgraphUtils.ensureSubgraph(mindMapStore, "Type System", SubgraphTypes.TYPE_SYSTEM, tenantId);
    }
}
