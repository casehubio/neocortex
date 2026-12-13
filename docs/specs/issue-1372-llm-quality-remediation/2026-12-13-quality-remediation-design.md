# QualityRemediationPhase Design

## Overview

A `ConsolidationPhase` that processes inspection findings from `QualityInspectionPhase`, sends targeted LLM questions with graph context, and applies the answers back to the graph. Each finding's pre-built question and context map drive the remediation prompt. Outcomes are classified heuristically from the extraction result.

## Architecture

`QualityRemediationPhase` runs at `@Priority(51)`, immediately after `QualityInspectionPhase(50)`. It follows the established `KnowledgeEnrichmentPhase` pattern:

1. Call `QualityInspectionPhase.inspect()` to get the `InspectionReport`
2. Filter and prioritise findings by severity
3. Group findings by `FindingCategory` for batched LLM calls
4. Build remediation prompts using each finding's `question()` and `context()`
5. Invoke `MindMapExtractor.parse()` → `extractor.apply()` to create/update graph
6. Classify each outcome heuristically from the extraction result
7. Return a `RemediationReport` with all outcomes

### Graceful Degradation

If `MindMapExtractor` is null (no LLM configured), the phase logs and returns an empty report. No error, no side effects.

## Data Model

### New types in `cognition-api` inspection package

```java
public enum RemediationOutcome {
    RESOLVED,
    PARTIALLY_RESOLVED,
    UNRESOLVABLE,
    REMOVAL_RECOMMENDED
}
```

```java
public record RemediationResult(
    InspectionFinding finding,
    RemediationOutcome outcome,
    int appliedEntities,
    int appliedRelationships,
    String reason
) {}
```

```java
public record RemediationReport(
    String tenantId,
    Instant remediatedAt,
    List<RemediationResult> results,
    Map<RemediationOutcome, Integer> outcomeSummary
) {}
```

### New type in `mindmap-intelligence` consolidation package

```java
public record QualityRemediationConfig(
    int maxPerPass,
    InspectionSeverity minSeverity
) {}
```

Default: `maxPerPass=20`, `minSeverity=MEDIUM` (skip INFO findings).

### ConsolidationArtifact variant

Add to `ConsolidationArtifact`:

```java
record RemediationCompleted(String tenantId, int resolved, int unresolvable,
        int removalRecommended, Instant timestamp) implements ConsolidationArtifact {}
```

## Prompt Strategy

### Grouping

Findings are grouped by `FindingCategory`. Each group produces one LLM call via `MindMapExtractor.parse()`. This matches `KnowledgeEnrichmentPhase.enrichTypeGroup()` — batching similar questions reduces LLM overhead and allows the model to reason across related findings.

### Prompt Construction

Each remediation prompt includes:

1. **System context**: Task description, entity type, instruction to use `INFERRED` confidence
2. **Per-finding block**: The finding's `question()`, its `context()` map entries, and the graph neighbourhood for each affected entity (properties, edges, connected node names)
3. **Existing entity names**: Passed to `extractor.parse()` so the extractor can resolve references to existing nodes rather than creating duplicates

### Category-Specific Prompt Templates

| Category | Prompt focus | Expected extraction |
|---|---|---|
| `ORPHANED_NODE` | "What relationships does X have?" | New edges connecting the orphan |
| `NOISE_NODE` | "Is X a distinct entity or noise?" | Empty (remove) or merge target |
| `KNOWLEDGE_GAP` | "Fill missing properties for X" | Updated entity properties |
| `UNRESOLVED_CONTRADICTION` | "Which of A/B is correct for X?" | Edge confidence adjustments |
| `WEAK_EDGE` | "Is the relationship X→Y supported?" | Confidence update or removal |
| `MISSING_REFERENCE` | "Who/what is X in this context?" | New entity + edges |

`CONFIDENCE_CLUSTERING` and `STRUCTURAL_ANOMALY` are skipped — they are structural observations that require human judgment, not LLM remediation. They go directly to the unresolved list.

## Outcome Classification

Heuristic from `ParsedExtraction` and `ExtractionResult`:

```
if extraction is null or empty → UNRESOLVABLE
if extraction.contradictions() flags the finding's entity → REMOVAL_RECOMMENDED  
if result.entities().size() + result.relationships().size() > 0:
    if addresses the specific finding → RESOLVED
    else → PARTIALLY_RESOLVED
```

"Addresses the specific finding" means: for orphan findings, new edges exist for the orphan node; for gap findings, the node has new properties; for contradiction findings, edge confidences were adjusted. The check is category-specific.

## Phase Implementation

```java
@ApplicationScoped
@Priority(51)
public class QualityRemediationPhase implements ConsolidationPhase {

    private final QualityInspectionPhase inspectionPhase;
    private final MindMapStore store;
    private final MindMapExtractor extractor;  // nullable
    private final QualityRemediationConfig config;

    // CDI constructor with Instance<MindMapExtractor>
    // Plain constructor for tests

    @Override
    public void run(String tenantId, List<String> subgraphPriority) {
        if (extractor == null) { return; }
        InspectionReport report = inspectionPhase.inspect(tenantId);
        remediate(report, tenantId);
    }

    public RemediationReport remediate(InspectionReport report, String tenantId) {
        // filter by minSeverity, group by category, build prompts,
        // invoke extractor, classify outcomes, return report
    }
}
```

### Progress Reporting

Uses `ProgressScope` with one sub-stage per finding category group:
```
detect → "Remediating {category}" → item per finding in group
```

## Pipeline Wiring

### Factory method

```java
public static QualityRemediationPhase qualityRemediation(
        QualityInspectionPhase inspection, MindMapStore store,
        MindMapExtractor extractor) {
    return new QualityRemediationPhase(inspection, store, extractor,
            new QualityRemediationConfig(20, InspectionSeverity.MEDIUM));
}
```

### GenerationPipeline

After `inspection` in `runGestation()`:
```java
var remediation = InceptionConsolidationFactory.qualityRemediation(inspection, mindMap, extractor);
```

Added to the phase list after `inspection`.

## Testing Strategy

### Unit tests (no LLM)

- `QualityRemediationPhaseTest` with `InMemoryMindMapStore` and a mock `MindMapExtractor` that returns canned `ParsedExtraction` responses
- Test each outcome classification path: RESOLVED, PARTIALLY_RESOLVED, UNRESOLVABLE, REMOVAL_RECOMMENDED
- Test filtering by severity (INFO findings skipped)
- Test maxPerPass cap
- Test graceful no-op when extractor is null
- Test prompt construction includes finding question and context
- Test ConsolidationArtifact production

### Integration (with LLM, gated by DarwinGestationTest)

- Quality metrics should improve after remediation (fewer orphans, gaps)
- Covered by the existing DarwinGestationTest gate

## Constraints

- `cognition-api` is zero-dep from casehub. New types (RemediationOutcome, RemediationResult, RemediationReport) go there because `mindmap-intelligence` depends on `cognition-api`.
- `MindMapExtractor` is in `mindmap-intelligence` — no cross-module dependency issue.
- Applied answers use `ConfidenceOrigin.INFERRED` via `KnowledgeEnrichmentPhase.forceInferred()` (reuse that static method or extract to a utility).
- Provenance set to `quality-remediation` on all created/updated nodes.

## References

- `mindmap-intelligence/src/main/java/.../consolidation/KnowledgeEnrichmentPhase.java` — primary pattern reference
- `mindmap-intelligence/src/main/java/.../MindMapExtractor.java` — LLM interaction (parse, apply, invokeLlm)
- `mindmap-intelligence/src/main/java/.../consolidation/QualityInspectionPhase.java` — produces InspectionReport
- `cognition-api/src/main/java/.../inspection/InspectionFinding.java` — finding with question() and context()
- `mindmap-intelligence/src/main/java/.../consolidation/ConfidenceCalibrationPhase.java` — CDI constructor pattern
- `mindmap-api/src/main/java/.../ConsolidationArtifact.java` — sealed interface for variants
- `generation-pipeline/src/main/java/.../GenerationPipeline.java:139-162` — phase wiring
- GitHub #1372 — focal issue
- GitHub #1371 — quality inspection (dependency)
- GitHub #1373 — concern management (blocked by this, consumes RemediationReport)
- GitHub #1370 — epic
