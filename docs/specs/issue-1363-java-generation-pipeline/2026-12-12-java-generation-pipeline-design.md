# Java Generation Pipeline — Design Spec

**Issue:** casehubio/neocortex#1363
**Date:** 2026-12-12
**Branch:** issue-1363-java-generation-pipeline

## Problem

The extraction pipeline that generates cognitive graphs from raw source material was implemented in Python scripts (no longer committed). The Java side already has everything downstream: `EngramImporter` (store population from engram.json), `InceptionPipeline` (store→connectome), and all consolidation phases. What's missing is the upstream step: **raw text → populated stores**.

## Solution

A two-pass Java generation pipeline in a new `generation-pipeline` module. Pass 1 (generation) processes text passages through entity scanning, LLM-backed extraction with enrichment, and direct store writes. Pass 2 (gestation) runs consolidation phases to repair early-passage entity resolution gaps and crystallise the cognitive graph.

## Architecture

### Two-Pass Pipeline

**Pass 1 — Generation (incremental trie, growing vocabulary):**

For each passage in order:
1. Build `SurfaceFormTrie` from current store state (node names + aliases)
2. `PassageEntityAnnotator.annotate()` — scan passage with trie, compute JW candidates for unmatched proper nouns, collect co-occurrence context
3. `MindMapExtractor.parse(AnnotatedPassage)` — LLM receives pre-annotated text, disambiguates entities, extracts relationships, captures enrichments (PAD, SEC, OCC, action tendencies, distortions) in one call
4. `MindMapExtractor.apply()` — persist entities, edges, memories to stores
5. Trie invalidated — next passage benefits from richer vocabulary

After all passages:
- Personality derivation from accumulated entity data
- CAPS initialisation from disposition

**Pass 2 — Gestation (full trie, batch repair):**

Run consolidation phases via `InceptionConsolidationFactory` (3 passes):
- `RetokenisationPhase` — re-scans all memories with full trie, catches what generation missed from early sparse-trie passages
- `MergeDetectionPhase` — alias-aware node merging
- `ContradictionResolutionPhase` — mechanical + confidence fallback
- `ExperienceConsolidationPhase`, `SubThoughtConsolidationPhase`, `BehavioralSynthesisPhase`, `SchemaDiscoveryPhase`, `GoalResolutionPhase`, `GoalAffectPhase`, `GoalPrioritizationPhase`, `AccessFrequencyPhase`, `SurfacingAggregationPhase`, `RecurringThoughtPhase`

After consolidation:
- Quality gates: `ImportQualityGate.analyze()` + `ConnectomeScorer.score()`
- Connectome export via `ConnectomeSerializer`

### Data Flow

```
List<Passage> (JSON)
    │
    ▼
┌─────────────────────────────────────────────┐
│  Pass 1 — Generation                        │
│                                             │
│  for each passage:                          │
│    SurfaceFormTrie.scan()                    │
│      ↓                                      │
│    PassageEntityAnnotator.annotate()         │
│      ↓                                      │
│    MindMapExtractor.parse(AnnotatedPassage)  │
│      ↓                                      │
│    MindMapExtractor.apply() → stores         │
│      ↓                                      │
│    trie invalidated                          │
│                                             │
│  PersonalityDerivation                      │
│  CAPS initialisation                        │
└─────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────┐
│  Pass 2 — Gestation                         │
│                                             │
│  3 × consolidation passes                   │
│    (InceptionConsolidationFactory phases)    │
│                                             │
│  Quality gates                              │
│  Connectome export                          │
└─────────────────────────────────────────────┘
    │
    ▼
connectome-0.json + populated stores
```

## New Module: `generation-pipeline`

**Maven coordinates:**
- artifactId: `casehub-neocortex-generation-pipeline`
- Root package: `io.casehub.neocortex.generation`

**Dependencies:**
- `entity-token` — SurfaceFormTrie, EntityTokeniser, SurfaceForm
- `mindmap-api` — MindMapStore, MindMapNode, MindMapEdge, JaroWinkler
- `mindmap-intelligence` — MindMapExtractor, InceptionConsolidationFactory, MindMapNameTrieProvider
- `memory-api` — CaseMemoryStore, ExperienceEvent, MemoryDomain
- `caps-api` — CapsEngine
- `caps-engine` — RuleBasedSituationClassifier
- `cognitive-index` — CognitiveDefaultsRegistry
- `memory-seeding` — ImportQualityGate, ConnectomeSerializer
- `cognition` — (test scope only, for InceptionPipeline comparison tests)

## New Types

### `Passage`

```java
package io.casehub.neocortex.generation;

public record Passage(
    String text,
    String source,
    String category,
    java.time.Instant dateHint
) {
    public Passage(String text) {
        this(text, null, null, null);
    }
}
```

Input record. Loaded from a JSON file as `List<Passage>`.

### `AnnotatedPassage`

```java
package io.casehub.neocortex.generation;

public record AnnotatedPassage(
    String originalText,
    List<ResolvedEntity> trieMatches,
    List<CandidateEntity> jwCandidates,
    List<String> coOccurrenceEntityIds,
    String source,
    String category,
    java.time.Instant dateHint
) {}

public record ResolvedEntity(
    String entityId,
    String entityName,
    String surfaceForm,
    int startOffset,
    int endOffset
) {}

public record CandidateEntity(
    String entityId,
    String entityName,
    String unmatchedText,
    double jwSimilarity
) {}
```

### `PassageEntityAnnotator`

```java
package io.casehub.neocortex.generation;

public final class PassageEntityAnnotator {

    private static final double JW_THRESHOLD = 0.80;
    private static final int CO_OCCURRENCE_WINDOW = 5;

    public static AnnotatedPassage annotate(
            Passage passage,
            SurfaceFormTrie trie,
            MindMapStore store,
            String tenantId,
            Deque<Set<String>> recentEntityIds) { ... }
}
```

**Algorithm:**
1. `trie.scan(passage.text())` → `List<TrieMatch>` → map to `ResolvedEntity` list
2. Extract unmatched proper nouns: regex `\b[A-Z][a-z]+(?:\s+[A-Z][a-z]+)*\b`, filter spans already covered by trie matches
3. For each unmatched proper noun, search all entity-type subgraphs for nodes, compute `JaroWinkler.similarity()`, keep candidates above `JW_THRESHOLD`
4. Collect co-occurrence entity IDs from the sliding window (last N passages)
5. Update sliding window with this passage's resolved entities

Stateless — the sliding window is passed in and managed by the orchestrator.

### `GenerationPipeline`

```java
package io.casehub.neocortex.generation;

public class GenerationPipeline {

    public GenerationPipeline(
            MindMapStore mindMap,
            CaseMemoryStore memory,
            CapsEngine caps,
            MindMapExtractor extractor,
            CognitiveDefaultsRegistry registry,
            GenerationConfig config) { ... }

    public GenerationResult generate(List<Passage> passages) { ... }
}
```

**`GenerationConfig`:**
```java
public record GenerationConfig(
    String tenantId,
    String agentId,
    String subjectName,
    String subjectSlug,
    int consolidationPasses,
    boolean enrichmentEnabled,
    boolean gestationEnabled
) {
    public GenerationConfig(String tenantId, String agentId,
                            String subjectName, String subjectSlug) {
        this(tenantId, agentId, subjectName, subjectSlug, 3, true, true);
    }
}
```

**`GenerationResult`:**
```java
public record GenerationResult(
    int passagesProcessed,
    int entitiesCreated,
    int edgesCreated,
    int memoriesCreated,
    int mergesPerformed,
    boolean personalityDerived,
    QualityReport qualityReport,
    java.nio.file.Path connectomePath
) {}
```

### `GenerationPipeline.generate()` flow

```
1. Create standard subgraphs (PERSON, GOAL, CONCEPT, PROJECT, etc.)
2. Initialise sliding co-occurrence window (Deque<Set<String>>)
3. For each passage:
   a. Build trie via MindMapNameTrieProvider.invalidate() + trieForTenant()
   b. PassageEntityAnnotator.annotate(passage, trie, store, tenantId, window)
   c. extractor.parse(annotatedPassage, tenantId) → ParsedExtraction
   d. extractor.apply(extraction, tenantId, principalId) → ExtractionResult
   e. Record experience memories from passage text
   f. Track extraction metrics (entities created, edges, etc.)
4. Personality derivation:
   a. Aggregate entity data → PID-5 profile
   b. Register CognitiveDefaults via registry
5. CAPS initialisation from disposition axes
6. If gestationEnabled:
   a. Build consolidation phases via InceptionConsolidationFactory
   b. Run consolidationPasses iterations
   c. Run ImportQualityGate.analyze()
   d. Run ConnectomeScorer.score()
7. Export connectome-0.json
8. Return GenerationResult
```

## MindMapExtractor Changes

Add one new overload to `MindMapExtractor`:

```java
public ParsedExtraction parse(AnnotatedPassage annotated, String tenantId) {
    // Build enriched prompt with pre-matched entities and candidates
    // Delegate to LLM with expanded schema (entities + enrichments)
    // Parse response
}
```

The enriched prompt structure:
- **Known entities** section: each trie-matched entity with ID, name, surface form
- **Candidate matches** section: JW candidates with similarity scores, the LLM picks or rejects
- **Recent context** section: co-occurrence entity names (the LLM knows what's been discussed)
- **Extraction instructions**: extract new entities, relationships, memories, AND enrichments (PAD, SEC, OCC, tendencies, distortions) for each entity mentioned

The existing `parse(text, tenantId, recentEntityNames)` overload remains unchanged.

## Trie Rebuild Strategy

`MindMapNameTrieProvider` has a 60s TTL cache. For the generation pipeline's incremental pattern, the trie must rebuild after each passage adds new entities.

**Approach:** Call `invalidate(tenantId)` before each passage's trie build. The provider rebuilds from the store on the next `trieForTenant()` call. No TTL changes needed — invalidation forces an immediate rebuild.

**Alternative if invalidation isn't sufficient:** Build the trie directly via `SurfaceFormTrie.build()` with surface forms from `store.search()` + `store.getAliases()`. This bypasses the provider entirely and fixes the #797 mismatch (provider reads `aliases` property, not alias table).

## Testing Strategy

### Unit Tests (generation-pipeline module)

- `PassageEntityAnnotatorTest` — trie scanning, JW candidate matching, co-occurrence window, proper noun extraction
- `AnnotatedPassageTest` — record construction and accessors
- `GenerationConfigTest` — defaults, validation
- `GenerationPipelineTest` — mock MindMapExtractor, verify passage ordering, trie rebuild, metric accumulation

### Integration Test

- `DarwinGenerationTest` — end-to-end test with Darwin source material (passages extracted from biography text). Verifies:
  - Entity resolution improves across passages (early passages have fewer matches, later passages benefit from richer trie)
  - Quality gates pass after gestation
  - Connectome scores are ADEQUATE or better across dimensions
  - Comparison with existing `DarwinGestationTest` baseline

## Decomposition into Sub-Issues

This XL/High issue decomposes into these implementation steps:

| # | Title | Scale | Depends on |
|---|-------|-------|-----------|
| 1 | `Passage` + `AnnotatedPassage` + `CandidateEntity` + `ResolvedEntity` types | XS/Low | — |
| 2 | `PassageEntityAnnotator` — trie scan + JW candidates + co-occurrence | S/Med | #1 |
| 3 | `MindMapExtractor.parse(AnnotatedPassage)` overload | M/Med | #1 |
| 4 | `GenerationPipeline` orchestrator — Pass 1 only | M/High | #2, #3 |
| 5 | `GenerationPipeline` — Pass 2 gestation integration | S/Med | #4 |
| 6 | `DarwinGenerationTest` — end-to-end with quality gates | M/Med | #5 |

## Entity Reference Audit Trail

Resolved references are tracked via `{{entity_id:variant:surface_form}}` tokens in memory text (produced by `EntityTokeniser`). Unresolved references are untokenised proper nouns — the gap metric.

**Coverage metric:** tokenised spans / (tokenised + unresolved proper nouns) — target approaches 100% after gestation's `RetokenisationPhase`.

LLM disambiguation decisions are recorded as properties on the created nodes: which candidates were offered, which was selected, with the JW similarity score.

## References

- `entity-token/src/main/java/.../SurfaceFormTrie.java` — Aho-Corasick scanner
- `mindmap-intelligence/src/main/java/.../MindMapExtractor.java` — LLM extraction
- `mindmap-intelligence/src/main/java/.../ConversationBridge.java` — text segmentation pattern
- `mindmap-intelligence/src/main/java/.../MindMapNameTrieProvider.java` — trie provider
- `mindmap-intelligence/src/main/java/.../consolidation/InceptionConsolidationFactory.java` — phase factory
- `memory-seeding/src/main/java/.../engram/ImportQualityGate.java` — quality gate
- `cognition/src/main/java/.../world/scoring/ConnectomeScorer.java` — connectome scoring
- `docs/specs/issue-1338-inception-pipeline/2026-12-09-inception-pipeline-design.md` — inception pipeline spec
- `docs/specs/pipeline-quality-overhaul/2026-12-06-pipeline-quality-overhaul-design.md` — quality dimensions
- `docs/specs/issue-539-migrate-extraction-pipeline/2026-10-11-import-readiness-verification-design.md` — import verification insights
- casehubio/neocortex#1363 — issue
- casehubio/neocortex#797 — alias table vs property mismatch
