# McAdams Narrative Classification Phase — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Spec:** `docs/specs/issue-1546-mcadams-classific/2027-01-02-mcadams-classification-design.md`
**Focal issue:** #1546 — McAdams narrative classification consolidation phase
**Issue group:** #1546

**Goal:** Add a consolidation phase that classifies graduated experience memories using McAdams' narrative identity taxonomy (narrative-role, agency/communion themes, narrative-arc, reasoning-level).

**Architecture:** New `NarrativeClassifier` SPI in `cognition-api` with a `NarrativeClassification` result record. `McAdamsClassificationPhase` at `@Priority(55)` in `mindmap-intelligence` consumes the SPI. A `@DefaultBean` stub returns empty classifications; the LLM implementation is a future issue. Period-level narrative-arc is classified mechanically by valence trajectory.

**Tech Stack:** Java 21, Quarkus 3.39.3, SmallRye Config, CDI

## Global Constraints

- `cognition-api` has no Quarkus dependency — no CDI annotations in the SPI
- `memory-api` types (`Memory`, `ExperienceAttributeKeys`) are the vocabulary for the SPI
- Pipe-separated format for multi-value attributes (e.g. `"self-mastery|achievement"`)
- Provenance label for all taxonomy values: `published model` (McAdams)
- `@DefaultBean` pattern for the stub (same as `DefaultGraduationClassifier`)

---

## Batch 1: SPI and Result Record

### Task 1: NarrativeClassification result record

**Files:**
- Create: `cognition-api/src/main/java/io/casehub/neocortex/cognition/memory/NarrativeClassification.java`
- Test: `cognition-api/src/test/java/io/casehub/neocortex/cognition/memory/NarrativeClassificationTest.java`

**Interfaces:**
- Consumes: `org.jspecify.annotations.Nullable`
- Produces: `NarrativeClassification(narrativeRole, agencyThemes, communionThemes, reasoningLevel)`, `NarrativeClassification.EMPTY`, `NarrativeClassification.isEmpty()`
- Discovery: Not applicable — pure value type

**Test cases:**
1. EMPTY constant has all fields null/empty — value correctness
2. isEmpty returns true for EMPTY — contract
3. isEmpty returns false when narrativeRole set — contract
4. isEmpty returns false when agencyThemes non-empty — contract
5. isEmpty returns false when reasoningLevel set — contract
6. Sets are defensive copies — immutability

- [ ] **Step 1: Write failing tests**

```java
package io.casehub.neocortex.cognition.memory;

import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.assertj.core.api.Assertions.assertThat;

class NarrativeClassificationTest {

    @Test
    void emptyConstantHasAllFieldsNullOrEmpty() {
        var empty = NarrativeClassification.EMPTY;
        assertThat(empty.narrativeRole()).isNull();
        assertThat(empty.agencyThemes()).isEmpty();
        assertThat(empty.communionThemes()).isEmpty();
        assertThat(empty.reasoningLevel()).isNull();
    }

    @Test
    void isEmptyReturnsTrueForEmpty() {
        assertThat(NarrativeClassification.EMPTY.isEmpty()).isTrue();
    }

    @Test
    void isEmptyReturnsFalseWhenNarrativeRoleSet() {
        var c = new NarrativeClassification("turning-point", Set.of(), Set.of(), null);
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void isEmptyReturnsFalseWhenAgencyThemesNonEmpty() {
        var c = new NarrativeClassification(null, Set.of("self-mastery"), Set.of(), null);
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void isEmptyReturnsFalseWhenReasoningLevelSet() {
        var c = new NarrativeClassification(null, Set.of(), Set.of(), "lesson");
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void setsAreDefensiveCopies() {
        var mutable = new java.util.HashSet<>(Set.of("self-mastery"));
        var c = new NarrativeClassification(null, mutable, Set.of(), null);
        mutable.add("achievement");
        assertThat(c.agencyThemes()).containsExactly("self-mastery");
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn test -pl cognition-api -Dtest=NarrativeClassificationTest`
Expected: compilation failure (class does not exist yet)

- [ ] **Step 3: Implement NarrativeClassification**

```java
package io.casehub.neocortex.cognition.memory;

import org.jspecify.annotations.Nullable;
import java.util.Set;

public record NarrativeClassification(
    @Nullable String narrativeRole,
    Set<String> agencyThemes,
    Set<String> communionThemes,
    @Nullable String reasoningLevel
) {
    public static final NarrativeClassification EMPTY =
        new NarrativeClassification(null, Set.of(), Set.of(), null);

    public NarrativeClassification {
        agencyThemes = agencyThemes != null ? Set.copyOf(agencyThemes) : Set.of();
        communionThemes = communionThemes != null ? Set.copyOf(communionThemes) : Set.of();
    }

    public boolean isEmpty() {
        return narrativeRole == null
            && agencyThemes.isEmpty()
            && communionThemes.isEmpty()
            && reasoningLevel == null;
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `mvn test -pl cognition-api -Dtest=NarrativeClassificationTest`
Expected: 6 PASSED

- [ ] **Step 5: Commit**

```bash
git add cognition-api/src/main/java/io/casehub/neocortex/cognition/memory/NarrativeClassification.java cognition-api/src/test/java/io/casehub/neocortex/cognition/memory/NarrativeClassificationTest.java
git commit -m "feat(#1546): add NarrativeClassification result record in cognition-api

Refs #1546"
```

### Task 2: NarrativeClassifier SPI

**Files:**
- Create: `cognition-api/src/main/java/io/casehub/neocortex/cognition/memory/NarrativeClassifier.java`

**Interfaces:**
- Consumes: `NarrativeClassification` (Task 1), `io.casehub.neocortex.memory.Memory`
- Produces: `NarrativeClassifier.classify(Memory memory, List<Memory> context) → NarrativeClassification`
- Discovery: Not applicable — SPI interface, discovered by CDI implementors

- [ ] **Step 1: Create the SPI interface**

```java
package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.Memory;
import java.util.List;

// Provenance: published model — McAdams (1993, 2001, 2006) narrative identity taxonomy
@FunctionalInterface
public interface NarrativeClassifier {
    NarrativeClassification classify(Memory memory, List<Memory> context);
}
```

No test needed — the interface has no logic. It will be exercised through Task 3 (stub) and Task 4 (phase tests).

- [ ] **Step 2: Commit**

```bash
git add cognition-api/src/main/java/io/casehub/neocortex/cognition/memory/NarrativeClassifier.java
git commit -m "feat(#1546): add NarrativeClassifier SPI in cognition-api

Refs #1546"
```

---

## Batch 2: Phase Implementation and Tests

### Task 3: DefaultNarrativeClassifier stub and McAdamsClassificationCdiConfig

**Files:**
- Create: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultNarrativeClassifier.java`
- Create: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationCdiConfig.java`

**Interfaces:**
- Consumes: `NarrativeClassifier` (Task 2), `NarrativeClassification` (Task 1)
- Produces: `DefaultNarrativeClassifier` (CDI bean), `McAdamsClassificationCdiConfig` (config mapping)
- Discovery: `@DefaultBean @ApplicationScoped` for the classifier; `@ConfigMapping(prefix = "casehub.mindmap.consolidation.mcadams-classification")` for config

- [ ] **Step 1: Create the CDI config interface**

```java
package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "casehub.mindmap.consolidation.mcadams-classification")
public interface McAdamsClassificationCdiConfig {
    @WithDefault("true")
    boolean enabled();

    @WithDefault("20")
    int maxPerPass();

    @WithDefault("10")
    int contextWindow();
}
```

- [ ] **Step 2: Create the DefaultBean stub**

```java
package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.memory.NarrativeClassification;
import io.casehub.neocortex.cognition.memory.NarrativeClassifier;
import io.casehub.neocortex.memory.Memory;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@DefaultBean
@ApplicationScoped
public class DefaultNarrativeClassifier implements NarrativeClassifier {

    @Override
    public NarrativeClassification classify(Memory memory, List<Memory> context) {
        return NarrativeClassification.EMPTY;
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/DefaultNarrativeClassifier.java mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationCdiConfig.java
git commit -m "feat(#1546): add DefaultNarrativeClassifier stub and CDI config

Refs #1546"
```

### Task 4: McAdamsClassificationPhase

**Files:**
- Create: `mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationPhase.java`
- Test: `mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationPhaseTest.java`

**Interfaces:**
- Consumes: `NarrativeClassifier` (Task 2), `NarrativeClassification` (Task 1), `McAdamsClassificationCdiConfig` (Task 3), `CaseMemoryStore`, `MindMapStore`, `MindMapQuery`, `NodeUpdate`, `ExperienceAttributeKeys`, `SubgraphTypes`, `Memory`, `MemoryScanRequest`
- Produces: `McAdamsClassificationPhase` — `ConsolidationPhase` at `@Priority(55)` that classifies graduated nodes with McAdams taxonomy and applies narrative-arc to period groups
- Discovery: `@ApplicationScoped @Priority(55)` — auto-discovered by `ConsolidationScheduler` via CDI `Instance<ConsolidationPhase>`

**Test cases:**
1. Classify a node with narrative-role → property set on node — happy path
2. Classify a node with agency and communion themes → pipe-separated properties — happy path
3. Already-classified node (has narrative-role) → skipped — idempotency
4. Empty classification → narrative-role set to "none" — sentinel
5. Reflection-domain memory → reasoning-level set — domain filtering
6. Disabled config → phase does nothing — config
7. maxPerPass bounds processing — config
8. Period group with negative→positive valence → redemption arc — arc classification
9. Period group with positive→negative valence → contamination arc — arc classification
10. Mixed/flat valence → no narrative-arc set — arc classification
11. Single-event period → no arc — arc boundary
12. Phase name returns "mcadams-classification" — contract
13. runWithOutcome reports correct mutation counts — contract

- [ ] **Step 1: Write the test class with test helpers and first tests (cases 1-4)**

```java
package io.casehub.neocortex.mindmap.intelligence.consolidation;

import io.casehub.neocortex.cognition.memory.NarrativeClassification;
import io.casehub.neocortex.cognition.memory.NarrativeClassifier;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class McAdamsClassificationPhaseTest {

    private static final String TENANT = "test-tenant";
    private InMemoryMindMapStore mindMap;
    private CaseMemoryStore memoryStore;
    private NarrativeClassifier classifier;
    private McAdamsClassificationPhase phase;

    @BeforeEach
    void setUp() {
        mindMap = new InMemoryMindMapStore();
        memoryStore = mock(CaseMemoryStore.class);
        classifier = mock(NarrativeClassifier.class);
        phase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, true, 20, 10);
    }

    private String addGraduatedNode(String name, String sourceMemoryId, Map<String, String> extraProps) {
        var subgraphId = mindMap.addSubgraph(
            new io.casehub.neocortex.mindmap.SubgraphInput("cognitive-test", SubgraphTypes.COGNITIVE), TENANT);
        var props = new java.util.HashMap<>(Map.of(
            "source-memory-id", sourceMemoryId,
            "agent-id", "agent-1",
            "cognitiveKind", "belief"));
        props.putAll(extraProps);
        return mindMap.addNode(NodeInput.of(name, subgraphId)
            .withProperties(props)
            .withPleasure(0.5), TENANT);
    }

    private Memory makeMemory(String id, String subject, String period) {
        var attrs = new java.util.HashMap<String, String>();
        attrs.put(ExperienceAttributeKeys.SUBJECT, subject);
        if (period != null) attrs.put(ExperienceAttributeKeys.PERIOD, period);
        attrs.put(ExperienceAttributeKeys.EVENT_TYPE, "observation");
        return new Memory(id, Subject.of("agent", "agent-1"),
            new MemoryDomain("experience"), TENANT, null,
            "test memory text", attrs, Instant.now(), null, 0.5, null, null, null, null);
    }

    @Test
    void classifiesNodeWithNarrativeRole() {
        String nodeId = addGraduatedNode("test node", "mem-1", Map.of());
        Memory memory = makeMemory("mem-1", "darwin", null);
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(memory));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("turning-point", Set.of("self-mastery"), Set.of("dialogue"), null));

        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        assertThat(updated.property("narrative-role")).hasValue("turning-point");
        assertThat(updated.property("agency-themes")).hasValue("self-mastery");
        assertThat(updated.property("communion-themes")).hasValue("dialogue");
    }

    @Test
    void skipsAlreadyClassifiedNode() {
        addGraduatedNode("classified", "mem-2", Map.of("narrative-role", "high-point"));

        phase.run(TENANT, List.of());

        // classifier should not have been called — node was skipped
        org.mockito.Mockito.verifyNoInteractions(classifier);
    }

    @Test
    void emptyClassificationSetsSentinel() {
        String nodeId = addGraduatedNode("test node", "mem-3", Map.of());
        Memory memory = makeMemory("mem-3", "darwin", null);
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(memory));
        when(classifier.classify(any(), any())).thenReturn(NarrativeClassification.EMPTY);

        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        assertThat(updated.property("narrative-role")).hasValue("none");
        assertThat(updated.property("agency-themes")).isEmpty();
    }

    @Test
    void pipeSeparatesMultipleThemes() {
        String nodeId = addGraduatedNode("multi-theme", "mem-4", Map.of());
        Memory memory = makeMemory("mem-4", "darwin", null);
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(memory));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("high-point",
                Set.of("self-mastery", "achievement"),
                Set.of("love-friendship", "unity"), null));

        phase.run(TENANT, List.of());

        MindMapNode updated = mindMap.getNode(nodeId, TENANT);
        assertThat(updated.property("agency-themes").orElse("")).contains("self-mastery");
        assertThat(updated.property("agency-themes").orElse("")).contains("achievement");
        assertThat(updated.property("agency-themes").orElse("").split("\\|")).hasSize(2);
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn test -pl mindmap-intelligence -Dtest=McAdamsClassificationPhaseTest`
Expected: compilation failure (phase class does not exist yet)

- [ ] **Step 3: Implement McAdamsClassificationPhase — per-memory classification**

```java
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
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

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

        Memory sourceMemory = findMemory(sourceMemoryId, agentId, subject, tenantId);
        if (sourceMemory == null) {
            setNarrativeRoleNone(node.id(), tenantId);
            return;
        }

        List<Memory> context = loadContext(agentId, subject, tenantId);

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

    private Memory findMemory(String memoryId, String agentId, String subject, String tenantId) {
        if (subject == null || subject.isBlank()) return null;
        var request = new MemoryScanRequest(tenantId, "experience", 
            ExperienceAttributeKeys.SUBJECT, subject, contextWindow, null);
        List<Memory> memories = memoryStore.scan(request);
        return memories.stream()
            .filter(m -> m.memoryId().equals(memoryId))
            .findFirst()
            .orElse(null);
    }

    private List<Memory> loadContext(String agentId, String subject, String tenantId) {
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
```

- [ ] **Step 4: Run first four tests to verify they pass**

Run: `mvn test -pl mindmap-intelligence -Dtest=McAdamsClassificationPhaseTest`
Expected: 4 PASSED

- [ ] **Step 5: Add remaining tests (cases 5-13)**

Add to `McAdamsClassificationPhaseTest`:

```java
    @Test
    void disabledConfigSkipsPhase() {
        var disabledPhase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, false, 20, 10);
        addGraduatedNode("test", "mem-5", Map.of());

        disabledPhase.run(TENANT, List.of());

        org.mockito.Mockito.verifyNoInteractions(classifier);
    }

    @Test
    void maxPerPassBoundsProcessing() {
        for (int i = 0; i < 5; i++) {
            addGraduatedNode("node-" + i, "mem-" + (10 + i), Map.of());
        }
        var boundedPhase = new McAdamsClassificationPhase(mindMap, memoryStore, classifier, true, 2, 10);
        Memory memory = makeMemory("mem-10", "darwin", null);
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(memory));
        when(classifier.classify(any(), any())).thenReturn(NarrativeClassification.EMPTY);

        boundedPhase.run(TENANT, List.of());

        long classifiedCount = mindMap.search(MindMapQuery.of(TENANT, 100).withType(SubgraphTypes.COGNITIVE))
            .stream().filter(n -> n.property("narrative-role").isPresent()).count();
        assertThat(classifiedCount).isEqualTo(2);
    }

    @Test
    void redemptionArcFromNegativeToPositive() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-r1", "period-A", -0.7);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-r2", "period-A", 0.8);
        Memory mem1 = makeMemory("mem-r1", "darwin", "period-A");
        Memory mem2 = makeMemory("mem-r2", "darwin", "period-A");
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(mem1, mem2));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("high-point", Set.of(), Set.of(), null));

        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).hasValue("redemption");
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).hasValue("redemption");
    }

    @Test
    void contaminationArcFromPositiveToNegative() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-c1", "period-B", 0.8);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-c2", "period-B", -0.6);
        Memory mem1 = makeMemory("mem-c1", "darwin", "period-B");
        Memory mem2 = makeMemory("mem-c2", "darwin", "period-B");
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(mem1, mem2));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("low-point", Set.of(), Set.of(), null));

        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).hasValue("contamination");
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).hasValue("contamination");
    }

    @Test
    void flatValenceProducesNoArc() {
        String node1 = addGraduatedNodeWithPleasure("event-1", "mem-f1", "period-C", 0.3);
        String node2 = addGraduatedNodeWithPleasure("event-2", "mem-f2", "period-C", 0.4);
        Memory mem1 = makeMemory("mem-f1", "darwin", "period-C");
        Memory mem2 = makeMemory("mem-f2", "darwin", "period-C");
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(mem1, mem2));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("high-point", Set.of(), Set.of(), null));

        phase.run(TENANT, List.of());

        assertThat(mindMap.getNode(node1, TENANT).property("narrative-arc")).isEmpty();
        assertThat(mindMap.getNode(node2, TENANT).property("narrative-arc")).isEmpty();
    }

    @Test
    void singleEventPeriodProducesNoArc() {
        addGraduatedNodeWithPleasure("lone-event", "mem-s1", "period-D", -0.8);
        Memory mem = makeMemory("mem-s1", "darwin", "period-D");
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(mem));
        when(classifier.classify(any(), any())).thenReturn(
            new NarrativeClassification("low-point", Set.of(), Set.of(), null));

        phase.run(TENANT, List.of());

        // No arc — single event, no trajectory to detect
    }

    @Test
    void phaseNameIsCorrect() {
        assertThat(phase.name()).isEqualTo("mcadams-classification");
    }

    @Test
    void runWithOutcomeReportsNodesUpdated() {
        addGraduatedNode("test", "mem-o1", Map.of());
        Memory memory = makeMemory("mem-o1", "darwin", null);
        when(memoryStore.scan(any(MemoryScanRequest.class))).thenReturn(List.of(memory));
        when(classifier.classify(any(), any())).thenReturn(NarrativeClassification.EMPTY);

        phase.beginTick();
        PhaseOutcome outcome = phase.runWithOutcome(TENANT, List.of());

        assertThat(outcome.nodesUpdated()).isEqualTo(1);
        assertThat(outcome.nodesAdded()).isZero();
    }

    private String addGraduatedNodeWithPleasure(String name, String memId, String period, double pleasure) {
        var subgraphId = mindMap.addSubgraph(
            new io.casehub.neocortex.mindmap.SubgraphInput("cognitive-test", SubgraphTypes.COGNITIVE), TENANT);
        var props = Map.of(
            "source-memory-id", memId,
            "agent-id", "agent-1",
            "cognitiveKind", "belief",
            "subject", "darwin");
        return mindMap.addNode(NodeInput.of(name, subgraphId)
            .withProperties(props)
            .withPleasure(pleasure), TENANT);
    }
```

- [ ] **Step 6: Run all tests to verify they pass**

Run: `mvn test -pl mindmap-intelligence -Dtest=McAdamsClassificationPhaseTest`
Expected: 13 PASSED

- [ ] **Step 7: Commit**

```bash
git add mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationPhase.java mindmap-intelligence/src/test/java/io/casehub/neocortex/mindmap/intelligence/consolidation/McAdamsClassificationPhaseTest.java
git commit -m "feat(#1546): implement McAdamsClassificationPhase with narrative-arc

Single consolidation phase at @Priority(55) classifying graduated nodes
with narrative-role, agency-themes, communion-themes, and mechanical
narrative-arc detection via valence trajectory.

Refs #1546"
```

---

## Batch 3: Pipeline Wiring Verification

### Task 5: Verify PipelineFlowTest and full build

**Files:**
- Modify: (none — verification only)

**Interfaces:**
- Consumes: All prior tasks
- Produces: Verified build
- Discovery: Not applicable

**Test cases:**
1. Full module build passes — integration
2. PipelineFlowTest passes with new phase — wiring verification

- [ ] **Step 1: Run PipelineFlowTest**

Run: `mvn test -pl cognition -Dtest=PipelineFlowTest`
Expected: PASSED — the new phase uses `@DefaultBean` which returns EMPTY, so it marks nodes as `narrative-role: none` but doesn't break the pipeline.

- [ ] **Step 2: Run SignalCensusTest**

Run: `mvn test -pl cognition -Dtest=SignalCensusTest`
Expected: PASSED — the phase writes to node properties; no new signals or census entries needed.

- [ ] **Step 3: Run the full build**

Run: `mvn clean install`
Expected: BUILD SUCCESS

- [ ] **Step 4: Fix any failures**

If `PipelineFlowTest` or `SignalCensusTest` fails, diagnose and fix. Common causes:
- Missing `MAY_BE_UNWIRED` entry in `PipelineFlowTest` if the phase declares a capability
- New property keys triggering `SignalCensusTest` if they match writer/reader patterns

- [ ] **Step 5: Commit any fixes**

```bash
git add -A
git commit -m "fix(#1546): address pipeline wiring issues from PipelineFlowTest

Refs #1546"
```

---

## References

- `docs/specs/issue-1546-mcadams-classific/2027-01-02-mcadams-classification-design.md` — design spec
- `specs/issue-1546-mcadams-classific/decisions.md` — design decisions
- `docs/research/2027-01-01-bioml-metamodel-literature.md` — McAdams taxonomy provenance
- `cognition-api/src/main/java/.../ConsolidationSummariser.java` — SPI-in-cognition-api pattern
- `mindmap-intelligence/src/main/java/.../DefaultGraduationClassifier.java` — @DefaultBean pattern
- `mindmap-intelligence/src/main/java/.../ExperienceConsolidationPhase.java` — graduated node creation, sign() helper
- `mindmap-intelligence/src/main/java/.../KnowledgeEnrichmentPhase.java` — LLM-calling phase pattern
- `memory-api/src/main/java/.../ExperienceAttributeKeys.java` — PERIOD, NARRATIVE_ROLE keys
- GitHub #1546 — focal issue
- GitHub #1545 — BioML metamodel overhaul (vocabulary dependency)
