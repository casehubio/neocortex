# Implementation Intentions: Goal-Directed Habit Overrides

**Issue:** casehubio/neocortex#1260
**Date:** 2026-12-01
**Parent:** casehubio/neocortex#597 (Habit vs. Deliberation: Dual-Process Action Selection)
**Literature:** Adriaanse, M.A. et al. (2011). Breaking habits with implementation intentions.

## 1. Overview

Implementation intentions are pre-committed if-then plans that override habitual responses at the moment of triggering: "If situation X, then do Y instead of Z." They are goal-directed — owned by the goal system, not the habit system — and work because they create a competing cue-response association that fires alongside the habit when the triggering context is recognised.

This design adds implementation intention support as an extension of the habit rendering path in `BehavioralPromptSection`, using property annotations on existing GOAL subgraph nodes. No new modules, SPIs, or node types are introduced.

### 1.1 Key Insight

Implementation intentions are **not habit modifications**. The habit system (#597) is intentionally outcome-insensitive — habits persist after goal changes, value changes, or outcome devaluation (Wood & Rünger 2016). Implementation intentions work *alongside* habits: the cue still triggers the habitual response, but the pre-committed intention provides a competing response that the character has explicitly decided to pursue instead. The prompt describes this tension; the LLM decides whether the override succeeds.

### 1.2 Scope

**In scope:**
- Intention properties on GOAL nodes (`intention-trigger`, `intention-suppress`, `intention-replace`)
- Goal-graph-derived intention inference (GOAL `blocks` BEHAVIORAL)
- Override framing in BehavioralPromptSection's habit path, graded by reliability
- Longitudinal test coverage

**Out of scope:**
- Planner integration (desiredstate/engine as intention formation source) — future follow-up
- Habit replacement training (explicit counter-habit formation) — #1261
- Cross-system feedback from CBR outcome learning — #1262
- IntentionSource SPI — extractable when a second consumer or source materialises

## 2. Architecture

### 2.1 Data Flow

```
Formation (two paths):

Path 1 — Explicit declaration:
  Host/agent sets properties on GOAL node:
    intention-trigger: social_evaluation
    intention-suppress: withdraw
    intention-replace: address the concern directly

Path 2 — Goal-graph derived (at render time):
  GOAL node --[blocks]--> BEHAVIORAL node
    → intention-suppress = BEHAVIORAL.caps-node-id
    → intention-trigger = BEHAVIORAL.dominant-input
    → intention-replace = GOAL.description

Rendering (BehavioralPromptSection, habit path extension):

  For each habit-matched BEHAVIORAL node with reliability ≥ pullBand:
    1. Query GOAL nodes: intention-suppress == caps-node-id
                      AND intention-trigger matches current dominant input
                      AND goal is active (status != completed/abandoned)
    2. If matched: render override framing (graded by reliability)
    3. If not matched: render normal habit framing (unchanged)
```

### 2.2 Relationship to Existing Systems

| System | Relationship |
|---|---|
| BehavioralPromptSection | Extended: intention query + override rendering in habit path |
| GOAL subgraph | Data source: intention properties on goal nodes |
| GoalVocabulary | Existing `blocks` edge type used for graph-derived intentions |
| HabitReliabilityComputer | Unchanged: reliability computation is independent of intentions |
| BehavioralSynthesisPhase | Unchanged: consolidation pipeline unaffected |
| CognitiveGoalOrchestrator | Unchanged: goal lifecycle management unaffected |
| MindMapExtractor | Potential formation path: extracts intention properties from conversation |

## 3. GOAL Node Properties

### 3.1 Property Schema

| Property | Type | Description | Example |
|---|---|---|---|
| `intention-trigger` | String (pipe-delimited CAPS input IDs) | Situation(s) that trigger the intention | `social_evaluation` or `social_evaluation\|rejection` |
| `intention-suppress` | String (CAPS output node ID) | The habitual response to override | `withdraw` |
| `intention-replace` | String (free text) | The replacement behavior | `address the concern directly` |

All three properties must be present for a valid intention. Missing any one property means no intention is active on that goal.

### 3.2 Explicit Declaration

Properties are set directly on GOAL nodes via the standard MindMapStore API. Formation sources:
- **MindMapExtractor:** When conversation text contains implementation intention language ("when X happens, I want to Y instead of Z"), the extractor creates or updates a GOAL node with the intention properties.
- **Host API:** External systems set properties directly on goal nodes.

### 3.3 Goal-Graph Derived Intentions

At render time, BehavioralPromptSection checks for GOAL nodes with `blocks` edges to BEHAVIORAL nodes:

1. For the BEHAVIORAL node being rendered, call `mindMapStore.neighbors(behavioralNodeId, "blocks", tenantId)`.
2. Filter for edges where the BEHAVIORAL node is the target (`edge.targetNodeId() == behavioralNodeId`) and the source node is in the GOAL subgraph (`getNode(edge.sourceNodeId()).subgraphType() == GOAL`). The `neighbors()` API is bidirectional (returns edges where the node is either source or target), so direction filtering is required.
3. If found: derive `intention-suppress` from the BEHAVIORAL node's `caps-node-id`, `intention-trigger` from its `dominant-input`, and `intention-replace` from the source GOAL node's description.

Explicit properties override graph-derived values — if a GOAL node has both a `blocks` edge and explicit `intention-replace`, the explicit property wins.

### 3.4 Validation

Runtime validation only (no compile-time enforcement):
- Unknown `intention-suppress` values (caps-node-id not matching any BEHAVIORAL node) are silently ignored — no match, no rendering.
- Unknown `intention-trigger` values (CAPS input node ID not in topology) are silently ignored — no trigger, no match.
- Empty `intention-replace` skips the intention — the habit renders normally.

## 4. Override Rendering

### 4.1 Integration Point

The override check is inserted into `BehavioralPromptSection.renderHabitPath()` after reliability computation and before rendering. For each habit-matched BEHAVIORAL node with reliability ≥ pullBand:

```java
Optional<IntentionMatch> intention = findMatchingIntention(
    context, capsNodeId, dominantInputs);
if (intention.isPresent()) {
    sb.append(renderIntentionOverride(capsNodeId, reliability, intention.get()));
    renderedCapsNodeIds.add(capsNodeId);
    continue;  // skip normal habit rendering for this node
}
// ... existing habit rendering
```

### 4.2 Intention Matching

```java
private Optional<IntentionMatch> findMatchingIntention(
        CognitionRenderContext context, String capsNodeId,
        List<String> currentDominantInputs) {

    // Path 1: explicit properties
    var goals = mindMapStore.search(
        MindMapQuery.of(context.tenantId(), 50)
            .withType(SubgraphTypes.GOAL)
            .withPropertyFilter("intention-suppress", capsNodeId));

    for (MindMapNode goal : goals) {
        if (!isActiveGoal(goal)) continue;
        String trigger = goal.property("intention-trigger").orElse(null);
        String replace = goal.property("intention-replace").orElse(null);
        if (trigger == null || replace == null || replace.isBlank()) continue;
        if (triggerMatches(trigger, currentDominantInputs)) {
            return Optional.of(new IntentionMatch(replace, goal.id()));
        }
    }

    // Path 2: graph-derived (blocks edge)
    // ... query for GOAL nodes with blocks edges to the BEHAVIORAL node

    return Optional.empty();
}
```

`isActiveGoal` checks that the goal's status is not `completed`, `abandoned`, or `dormant`. Active and in-progress goals can carry intentions.

`triggerMatches` splits the pipe-delimited `intention-trigger` and checks for intersection with the current dominant inputs.

### 4.3 Rendering Bands

| Habit Reliability | Override Framing |
|---|---|
| ≥ automaticBand (0.7) | "You feel a strong automatic pull to [habit], but you've committed to [replacement] — it takes effort." |
| ≥ pullBand (0.3) | "You feel the pull to [habit], but your commitment to [replacement] kicks in." |
| < pullBand | No habit rendering, no override rendering (reliability too low to trigger either) |

The override replaces (not supplements) the habit framing for this BEHAVIORAL node. The node is marked as rendered in `renderedCapsNodeIds` and excluded from the tendency path.

### 4.4 Competition Group Interaction

If a habit node is competition-capped (§5.3 of #597 spec), the intention override applies to the capped reliability:

- Competition-capped to pull-toward band → moderate override framing
- Not capped → reliability determines framing normally

The intention does not override the competition mechanism — if a habit is weaker than a rival tendency, it stays capped. The intention addresses the capped habit.

## 5. Module Changes

| Change | Module | Rationale |
|---|---|---|
| `findMatchingIntention()` method | `cognition` (BehavioralPromptSection) | Query GOAL nodes for intention properties |
| `renderIntentionOverride()` method | `cognition` (BehavioralPromptSection) | Override framing by reliability band |
| `IntentionMatch` record | `cognition` (BehavioralPromptSection inner or package-private) | Carry matched intention data |
| `triggerMatches()` utility | `cognition` (BehavioralPromptSection) | Pipe-delimited trigger matching |
| `isActiveGoal()` utility | `cognition` (BehavioralPromptSection) | Goal lifecycle filter |

No changes to `mindmap-intelligence`, `mindmap-api`, `cognition-api`, or any other module. The goal properties are standard MindMap node properties — no schema changes needed.

## 6. Testing

### 6.1 Unit Tests

- `BehavioralPromptSectionTest`: extend with intention scenarios:
  - Explicit intention matches habit → override framing rendered
  - Graph-derived intention (blocks edge) → override framing rendered
  - High vs moderate reliability → different override text
  - No matching intention → normal habit framing unchanged
  - Inactive goal (completed/abandoned) → intention not applied
  - Missing properties (no trigger, no replace) → intention skipped
  - Multi-trigger matching (pipe-delimited)
  - Explicit property overrides graph-derived

### 6.2 Longitudinal Tests

Extend S15HabitDynamicsTest or add S16:
- **Intention override trajectory:** Established habit + active goal with intention → override framing replaces automatic framing
- **Goal completion removes override:** Complete the goal → intention no longer active → habit renders normally again
- **Intention with arousal:** High arousal suppresses habit AND intention (arousal gate fires before intention check)

## 7. Configuration

No new configuration. Implementation intentions use the existing:
- `HabitConfig.enabled` — gates the entire habit path (intentions are part of the habit path)
- `HabitConfig.automaticBand` / `pullBand` — band thresholds for graded framing
- Goal lifecycle (status property on GOAL nodes) — determines intention activation

## 8. Future Extensions

- **Planner integration:** desiredstate/engine planner generates intention properties when plans conflict with habitual responses. Requires the core mechanism from this issue to exist first.
- **IntentionSource SPI:** If a second consumer or formation source materialises, extract the GOAL query into a `cognition-api` SPI with a default MindMap-backed implementation.
- **Intention strength / fatigue:** Adriaanse reports that implementation intentions weaken with repeated use. A usage counter on the goal node could decay intention effectiveness over time.
- **Intention formation via LLM:** `LlmCognitiveGoalRecognizer` could be extended to detect intention language in experience memories and create intention-annotated goals.

## References

- Adriaanse, M.A. et al. (2011). Breaking habits with implementation intentions. *Journal of Experimental Social Psychology*, 47(2), 502-507.
- Wood, W. & Rünger, D. (2016). Psychology of habit. *Annual Review of Psychology*, 67, 289-314.
- #597 spec — `docs/specs/issue-597-habit-deliberation-dual-process/2026-11-30-habit-deliberation-dual-process-design.md` (§6.4 future extensions, D8 outcome insensitivity)
- #597 decisions — `specs/issue-597-habit-deliberation-dual-process/decisions.md` (D1-D8)
- BehavioralPromptSection — `cognition/src/main/java/.../BehavioralPromptSection.java`
- HabitReliabilityComputer — `cognition/src/main/java/.../habit/HabitReliabilityComputer.java`
- GoalVocabulary — `mindmap-api/src/main/java/.../GoalVocabulary.java` (blocks edge type)
- S15HabitDynamicsTest — `cognition-longitudinal/src/test/java/.../S15HabitDynamicsTest.java`
