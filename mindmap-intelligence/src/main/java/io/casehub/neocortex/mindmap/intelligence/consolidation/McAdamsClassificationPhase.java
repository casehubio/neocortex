package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.memory.NarrativeClassification;
import io.casehub.neocortex.cognition.memory.NarrativeClassifier;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

// Provenance: published model — McAdams (1993, 2001, 2006) narrative identity taxonomy
@ApplicationScoped
@Priority(55)
public class McAdamsClassificationPhase implements ConsolidationPhase {

    private static final Logger LOG = Logger.getLogger(McAdamsClassificationPhase.class.getName());

    private final MindMapStore mindMapStore;
    private final CaseMemoryStore memoryStore;
    private final NarrativeClassifier classifier;
    private final boolean enabled;
    private final int maxPerPass;
    private final int contextWindow;
    private int lastNodesUpdated;

    @Inject
    public McAdamsClassificationPhase(
            MindMapStore mindMapStore,
            CaseMemoryStore memoryStore,
            NarrativeClassifier classifier,
            Instance<McAdamsClassificationCdiConfig> config) {
        this.mindMapStore = mindMapStore;
        this.memoryStore = memoryStore;
        this.classifier = classifier;
        McAdamsClassificationCdiConfig c = config.isResolvable() ? config.get() : null;
        this.enabled = c == null || c.enabled();
        this.maxPerPass = c != null ? c.maxPerPass() : 20;
        this.contextWindow = c != null ? c.contextWindow() : 10;
    }

    McAdamsClassificationPhase(MindMapStore mindMapStore, CaseMemoryStore memoryStore,
                                NarrativeClassifier classifier,
                                boolean enabled, int maxPerPass, int contextWindow) {
        this.mindMapStore = mindMapStore;
        this.memoryStore = memoryStore;
        this.classifier = classifier;
        this.enabled = enabled;
        this.maxPerPass = maxPerPass;
        this.contextWindow = contextWindow;
    }

    @Override
    public String name() {
        return "mcadams-classification";
    }

    @Override
    public void beginTick() {
        lastNodesUpdated = 0;
    }

    @Override
    public PhaseOutcome runWithOutcome(String tenantId, List<String> subgraphPriority) {
        run(tenantId, subgraphPriority);
        return new PhaseOutcome(0, lastNodesUpdated, 0, 0, 0);
    }

    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        if (!enabled) {
            LOG.fine("McAdams classification skipped — disabled");
            return;
        }

        List<MindMapNode> candidates = findUnclassifiedNodes(tenantId);
        if (candidates.isEmpty()) {
            LOG.fine("McAdams classification: no unclassified nodes");
            return;
        }

        LOG.info("McAdams classification: " + candidates.size() + " nodes to classify");
        Map<String, List<String>> periodGroups = new LinkedHashMap<>();

        for (MindMapNode node : candidates) {
            try {
                classifyNode(node, tenantId, periodGroups);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to classify node " + node.id(), e);
            }
        }

        classifyNarrativeArcs(periodGroups, tenantId);
    }

    private List<MindMapNode> findUnclassifiedNodes(String tenantId) {
        List<MindMapNode> all = mindMapStore.search(
            MindMapQuery.of(tenantId, maxPerPass * 2)
                .withType(SubgraphTypes.COGNITIVE)
                .withRequiredProperty("source-memory-id"));

        return all.stream()
            .filter(n -> n.property("narrative-role").isEmpty())
            .limit(maxPerPass)
            .toList();
    }

    private void classifyNode(MindMapNode node, String tenantId,
                               Map<String, List<String>> periodGroups) {
        String sourceMemoryId = node.property("source-memory-id").orElse(null);
        String agentId = node.property("agent-id").orElse(null);
        if (sourceMemoryId == null || agentId == null) return;

        String subject = node.property("subject")
            .or(() -> node.property(ExperienceConsolidationPhase.IDENTITY_ANCHOR))
            .orElse(null);

        Memory sourceMemory = findMemory(sourceMemoryId, subject, tenantId);
        if (sourceMemory == null) {
            setNarrativeRoleNone(node.id(), tenantId);
            return;
        }

        List<Memory> context = loadContext(subject, tenantId);
        NarrativeClassification result = classifier.classify(sourceMemory, context);

        Map<String, String> props = new HashMap<>();
        if (result.isEmpty()) {
            props.put("narrative-role", "none");
        } else {
            props.put("narrative-role", result.narrativeRole() != null ? result.narrativeRole() : "none");
            if (!result.agencyThemes().isEmpty()) {
                props.put("agency-themes", String.join("|", result.agencyThemes()));
            }
            if (!result.communionThemes().isEmpty()) {
                props.put("communion-themes", String.join("|", result.communionThemes()));
            }
            if (result.reasoningLevel() != null) {
                props.put("reasoning-level", result.reasoningLevel());
            }
        }

        mindMapStore.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(props), tenantId);
        lastNodesUpdated++;

        String period = sourceMemory.attributes().get(ExperienceAttributeKeys.PERIOD);
        if (period == null) period = sourceMemory.attributes().get(ExperienceAttributeKeys.DEVELOPMENTAL_PERIOD);
        if (period != null && !period.isBlank()) {
            periodGroups.computeIfAbsent(period, k -> new ArrayList<>()).add(node.id());
        }
    }

    private Memory findMemory(String memoryId, String subject, String tenantId) {
        if (subject == null || subject.isBlank()) return null;
        var request = new MemoryScanRequest(tenantId, "experience",
            ExperienceAttributeKeys.SUBJECT, subject, contextWindow, null);
        List<Memory> memories = memoryStore.scan(request);
        return memories.stream()
            .filter(m -> m.memoryId().equals(memoryId))
            .findFirst()
            .orElse(null);
    }

    private List<Memory> loadContext(String subject, String tenantId) {
        if (subject == null || subject.isBlank()) return List.of();
        var request = new MemoryScanRequest(tenantId, "experience",
            ExperienceAttributeKeys.SUBJECT, subject, contextWindow, null);
        return memoryStore.scan(request);
    }

    private void setNarrativeRoleNone(String nodeId, String tenantId) {
        mindMapStore.updateNode(nodeId,
            NodeUpdate.empty().withPropertiesToSet(Map.of("narrative-role", "none")), tenantId);
        lastNodesUpdated++;
    }

    private void classifyNarrativeArcs(Map<String, List<String>> periodGroups, String tenantId) {
        for (var entry : periodGroups.entrySet()) {
            List<String> nodeIds = entry.getValue();
            if (nodeIds.size() < 2) continue;

            try {
                classifyArc(nodeIds, tenantId);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to classify arc for period " + entry.getKey(), e);
            }
        }
    }

    private void classifyArc(List<String> nodeIds, String tenantId) {
        List<MindMapNode> nodes = new ArrayList<>();
        for (String id : nodeIds) {
            MindMapNode node = mindMapStore.getNode(id, tenantId);
            if (node != null) nodes.add(node);
        }
        if (nodes.size() < 2) return;

        nodes.sort(java.util.Comparator.comparing(
            n -> n.property("source-memory-id").orElse("")));

        Double firstPleasure = nodes.getFirst().pleasure();
        Double lastPleasure = nodes.getLast().pleasure();
        if (firstPleasure == null || lastPleasure == null) return;

        String firstSign = ExperienceConsolidationPhase.sign(firstPleasure);
        String lastSign = ExperienceConsolidationPhase.sign(lastPleasure);

        String arc = null;
        if ("negative".equals(firstSign) && "positive".equals(lastSign)) {
            arc = "redemption";
        } else if ("positive".equals(firstSign) && "negative".equals(lastSign)) {
            arc = "contamination";
        }

        if (arc != null) {
            for (MindMapNode node : nodes) {
                mindMapStore.updateNode(node.id(),
                    NodeUpdate.empty().withPropertiesToSet(Map.of("narrative-arc", arc)), tenantId);
                lastNodesUpdated++;
            }
        }
    }
}
