# Ambivalence Representation in the Graph Model

**Issue:** #1439 — F7: Ambivalence representation in the graph model
**Epic:** #1432 — Pipeline audit follow-up
**Date:** 2026-12-29

## Problem

PAD (pleasure, arousal, dominance) is a single triple per MindMapNode. Genuine ambivalence — competing evaluations of the same entity — is structurally unrepresentable. Darwin's publishing tension becomes either an averaged PAD (losing the tension) or two separate nodes (losing the connection to the same referent).

The evaluative space model (Cacioppo & Berntson, 1994) establishes that approach and avoidance are independent dimensions, not opposite ends of one scale. An agent can be simultaneously high-approach AND high-avoidance toward the same object. The current model collapses this into a single point in PAD space.

## Design Overview

Introduce **evaluative stance nodes** — MindMapNode entities that represent an agent's approach or avoidance evaluation of a subject entity. Each stance carries its own PAD values, provenance, confidence, and descriptive text. Ambivalence emerges from the graph structure when both an approach and an avoidance stance exist for the same subject.

Stances are both **authored** (from BioML extraction) and **emergent** (discovered by consolidation when accumulated memories carry conflicting affect about the same entity).

### Darwin's Three Cases

| Case | Type | Representation |
|------|------|----------------|
| Publishing ambivalence | Intra-entity | Approach stance (scientific ambition) + avoidance stance (social/religious dread) on "publishing" node |
| Emma religious conflict | Intra-entity | Approach stance (love, attachment) + avoidance stance (religious disagreement pain) on "Emma" relationship node |
| Slavery/FitzRoy tension | Inter-node | Existing dissonance subsystem: contradiction between moral-conviction belief node and FitzRoy-loyalty relationship node |

## Graph Model

### Stance Node Convention

A stance node is a standard `MindMapNode` — no interface changes required. Convention defines:

**Traits:**
- `evaluative-stance` — identifies the node as a stance
- `approach` or `avoidance` — the evaluative direction

**Properties:**
- `subject-id` — the id of the entity node being evaluated
- `subject-name` — the name of the subject (denormalised for display)
- `description` — prose explaining this evaluation
- `agent-id` — the agent whose evaluation this is
- `ambivalence-source` — `authored` or `emergent`

**Edge:**
- Type `evaluates`, from stance node to subject node
- Makes graph traversal natural: "find all stances for entity X" = find all incoming `evaluates` edges

**Subgraph:** Stance nodes live in the `cognitive` subgraph alongside belief and tension nodes.

**PAD values:** The stance's own pleasure/arousal/dominance represent the emotional signature of this evaluative direction.

### Constants

Add to a new `StanceConstants` class in `cognition-api`:

```java
public final class StanceConstants {
    public static final String STANCE_TRAIT = "evaluative-stance";
    public static final String APPROACH_TRAIT = "approach";
    public static final String AVOIDANCE_TRAIT = "avoidance";
    public static final String EVALUATES_EDGE = "evaluates";
    public static final String SUBJECT_ID_PROP = "subject-id";
    public static final String SUBJECT_NAME_PROP = "subject-name";
    public static final String AMBIVALENCE_SOURCE_PROP = "ambivalence-source";
    public static final String SOURCE_AUTHORED = "authored";
    public static final String SOURCE_EMERGENT = "emergent";
    
    private StanceConstants() {}
}
```

### Cardinality Constraint

At most **one approach stance and one avoidance stance per entity per agent**. Multiple reasons for approach or avoidance are consolidated into a single stance's description and PAD. This aligns with the evaluative space model where approach and avoidance are single activation levels.

The constraint is enforced at creation time: before creating a stance, check for an existing stance with the same direction, subject-id, and agent-id.

### Subject Node PAD

The subject node's existing PAD values are **unchanged** when stances exist. Stances are additive information. Code that doesn't know about ambivalence sees the same graph it always did. Ambivalence-aware consumers query for stance nodes via `evaluates` edges.

## Ambivalence Computation

### Intensity

Stance intensity is the magnitude of its PAD vector:

```
intensity = sqrt(pleasure² + arousal² + dominance²)
```

### Ambivalence Strength

When both approach and avoidance stances exist for the same subject, ambivalence strength uses the Griffin formula:

```
ambivalence = (approach_intensity + avoidance_intensity) / 2
              - |approach_intensity - avoidance_intensity|
```

Properties:
- Maximal when both poles are strong and balanced
- Zero when only one pole exists
- Low when one pole dominates
- Range: [0, max_intensity]

Add an `AmbivalenceComputation` utility in `cognition`:

```java
public final class AmbivalenceComputation {
    public static double intensity(Double pleasure, Double arousal, Double dominance) {
        double p = pleasure != null ? pleasure : 0;
        double a = arousal != null ? arousal : 0;
        double d = dominance != null ? dominance : 0;
        return Math.sqrt(p * p + a * a + d * d);
    }
    
    public static double griffinAmbivalence(double approachIntensity,
                                             double avoidanceIntensity) {
        return (approachIntensity + avoidanceIntensity) / 2.0
               - Math.abs(approachIntensity - avoidanceIntensity);
    }
}
```

## BioML Extension

### Extended @tension Block

Extend the existing `@tension` block with structured `approach` and `avoidance` sub-blocks:

```
@tension publishing-ambivalence
  subject: publishing
  approach
    description: Scientific ambition and desire to establish truth
    pad: 0.7, 0.8, 0.5
  avoidance
    description: Fear of religious backlash and upsetting Emma
    pad: -0.3, 0.6, -0.2
```

Old-format `@tension` blocks (description-only) remain valid — they are thematic developmental dimensions with no dual evaluation.

### Parser Changes

`BiomlParser.parseTheme()` currently handles `@tension` as a generic theme-like block. Extend to detect `approach`/`avoidance` sub-blocks:

- When `approach` and/or `avoidance` sub-blocks are present, parse into a new `BiomlBlock.AmbivalentTension` record
- When absent, parse as before (`BiomlBlock.Theme`)

New record:

```java
public record AmbivalentTension(
    String id,
    String subject,
    Pole approach,
    Pole avoidance,
    BlockMeta meta
) {
    public record Pole(String description, PadValues pad) {}
}
```

`BiomlDocument` gains a `List<BiomlBlock.AmbivalentTension> ambivalentTensions()` field alongside the existing `themes()`.

### Schema Validation

`BiomlSchemaValidator` gains rules:
- If `@tension` has `approach` or `avoidance`, it must have a `subject`
- `pad` values must be three doubles in [-1, 1]
- Both approach and avoidance are optional (a tension with only one pole is a one-directional evaluation, not ambivalence)

## Extraction Pipeline

### Authored Ambivalence

When the BioML generator produces a `@tension` block with approach/avoidance, the memory seeding pipeline:

1. Finds or creates the subject entity node in the cognitive subgraph
2. Creates an approach stance node with PAD, traits `[evaluative-stance, approach]`, and properties (`subject-id`, `description`, `agent-id`, `ambivalence-source=authored`)
3. Creates an avoidance stance node similarly
4. Creates `evaluates` edges from each stance to the subject node

The seeder enforces the one-per-direction cardinality constraint: if a stance already exists for the same direction/subject/agent, it is updated rather than duplicated.

### BioML Generator Prompt

Extend the BioML generator's prompt to request ambivalence identification:

> When you identify genuine competing evaluations of the same entity — where the subject experiences both attraction and repulsion, desire and dread, love and resentment toward the same person, goal, or concept — represent them as @tension blocks with approach and avoidance sub-blocks. Reserve this for genuine ambivalence, not for entities with a single clear evaluation.

## Consolidation Pipeline — Emergent Ambivalence Detection

### AmbivalenceDetectionPhase

A new `ConsolidationPhase` in the `cognition` module. Runs after DissonanceDetectionPhase (which handles inter-node contradictions). Discovers intra-entity ambivalence from the accumulated graph.

**Algorithm:**

1. For each entity node in the cognitive subgraph that has incoming edges from other nodes with PAD values:
   a. Collect all nodes connected to this entity via edges (relationships, associations, event-of, relates-to, etc.)
   b. For each connected node that carries PAD, classify its affective direction:
      - Positive pleasure → approach signal
      - Negative pleasure → avoidance signal
   c. Compute aggregate approach intensity (weighted average of approach-signalling nodes' PAD, weighted by confidence)
   d. Compute aggregate avoidance intensity (same for avoidance-signalling nodes)
   e. If both approach and avoidance intensities exceed `minimumSignalThreshold`, and no authored stances already exist for this entity/agent:
      - Create an approach stance node with the aggregate approach PAD
      - Create an avoidance stance node with the aggregate avoidance PAD
      - Both with `ambivalence-source=emergent` and provenance listing the contributing node ids
2. Skip entities that already have authored stances (authored stances have higher precedence)
3. Emergent stances are re-evaluated each consolidation run:
   - If the underlying affect signals converge (all positive or all negative), the opposing stance decays via the same mechanism as tension decay (strength reduction → supersede when below threshold)
   - If signals shift, stance PAD is updated to the new aggregate

**Configuration:**

```java
public interface AmbivalenceDetectionConfig {
    @WithDefault("true")
    boolean enabled();
    
    @WithDefault("0.3")
    double minimumSignalThreshold();
    
    @WithDefault("0.1")
    double decayRate();
    
    @WithDefault("0.15")
    double resolutionThreshold();
}
```

### Relationship to DissonanceDetectionPhase

| Aspect | DissonanceDetectionPhase | AmbivalenceDetectionPhase |
|--------|-------------------------|---------------------------|
| Detects | Inter-node contradictions | Intra-entity competing evaluations |
| Input | Belief/attractor node pairs | Entity + its associated memories |
| Output | Tension nodes (tension-trait) | Stance nodes (evaluative-stance trait) |
| Uses LLM | Yes (contradiction detection) | No (PAD-based, mechanical) |
| Decay | Decays when LLM no longer confirms | Decays when affect signals converge |

Both feed into the same downstream rendering and mood-effect pipeline via TensionSnapshot.

## Dissonance Integration

### TensionSnapshot Extension

The existing `TensionSnapshot` already carries elementA/elementB with text and CAPS activations. For ambivalence-sourced tensions:

- `elementAId` / `elementBId` = approach/avoidance stance node ids
- `elementAText` / `elementBText` = approach/avoidance descriptions
- `tensionType` = `"approach-avoidance"` (new type alongside existing `"belief-belief"` and `"belief-behavior"`)

Add a convenience method to `DissonanceDetectionPhase` or the new AmbivalenceDetectionPhase:

```java
static TensionSnapshot fromStances(MindMapNode approach, MindMapNode avoidance, 
                                    double ambivalenceStrength) {
    return new TensionSnapshot(
        null, // tension node id — stances ARE the representation, no separate tension node
        "approach-avoidance",
        approach.id(), avoidance.id(),
        approach.property("description").orElse(approach.name()),
        avoidance.property("description").orElse(avoidance.name()),
        ambivalenceStrength,
        "Approach/avoidance ambivalence toward " + approach.property("subject-name").orElse("entity"),
        Map.of(), Map.of() // CAPS activations computed from stance PAD
    );
}
```

### DissonanceTickParticipant

No changes needed — it already computes `PadDelta` from a list of `TensionSnapshot`s regardless of tension type. Ambivalence-sourced tensions flow through the same mood effect pipeline.

## Cognitive Pipeline Rendering

### AmbivalencePromptSection

A new `CognitionPromptRenderer` sibling to `DissonancePromptSection`. Renders with `BlockTag.AMBIVALENCE` (new tag).

```
You feel torn about [subject]:
- Part of you [approach description] — this pulls you toward it.
- Another part of you [avoidance description] — this pushes you away.
[If ambivalence strength >= 0.7: This conflict is deep and unresolved,
 colouring how you think about [subject].]
```

Rendering threshold and max-rendered limits mirror DissonancePromptSection's configuration.

### Why Not Extend DissonancePromptSection?

Dissonance is "Your belief X sits uneasily alongside your pattern of Y" — inter-node.
Ambivalence is "You feel torn about X" — within one entity, approach vs avoidance.
Different phenomenology, different rendering. A separate section keeps the prompt clean.

## Module Impact Summary

| Module | Changes |
|--------|---------|
| `cognition-api` | New `StanceConstants`, `AmbivalenceComputation`, `BlockTag.AMBIVALENCE` |
| `cognition` | New `AmbivalenceDetectionPhase`, new `AmbivalencePromptSection`, cache integration with `DissonanceTickParticipant` |
| `generation-pipeline` | `BiomlParser` extension for structured `@tension`, `BiomlBlock.AmbivalentTension` record, `BiomlSchemaValidator` rules |
| `memory-seeding` | Stance node creation from BioML data, cardinality enforcement |
| `mindmap-api` | No changes — stances use existing node/edge model |

## Verification: Darwin's Three Ambivalences

### 1. Publishing Ambivalence

```
@tension publishing-ambivalence
  subject: publishing
  approach
    description: Scientific ambition, desire to share truth with the world, legacy
    pad: 0.7, 0.8, 0.5
  avoidance
    description: Fear of religious backlash, upsetting Emma, social ostracism
    pad: -0.4, 0.7, -0.3
```

→ Two stance nodes, `evaluates` edges to "publishing" node
→ Griffin ambivalence: (1.18 + 0.86) / 2 - |1.18 - 0.86| = 0.70 (strong)
→ Prompt: "You feel torn about publishing — part of you is driven by scientific ambition... while another part dreads the religious backlash..."

### 2. Emma Religious Conflict

```
@tension emma-religious-conflict
  subject: emma
  approach
    description: Deep love, companionship, shared life and family
    pad: 0.8, 0.4, 0.3
  avoidance
    description: Pain from religious disagreement, fear of spiritual separation
    pad: -0.5, 0.5, -0.4
```

→ Two stance nodes on "emma" relationship node
→ Griffin ambivalence: (0.95 + 0.81) / 2 - |0.95 - 0.81| = 0.74 (strong)
→ Prompt: "You feel torn about Emma — part of you cherishes the deep love... while another part aches over the religious divide..."

### 3. Slavery/FitzRoy Tension

This is **inter-node dissonance**, not intra-entity ambivalence. Darwin was not ambivalent about slavery — he was firmly against it. The tension was between his moral stance and his friendship with FitzRoy.

→ Handled by existing `DissonanceDetectionPhase`: belief node "slavery is abhorrent" contradicts relationship-loyalty attractor for FitzRoy
→ No change needed

## References

- `mindmap-api/src/main/java/io/casehub/neocortex/mindmap/MindMapNode.java` — node interface with single PAD
- `cognition/src/main/java/io/casehub/neocortex/cognition/dissonance/DissonanceDetectionPhase.java` — existing tension detection pattern
- `cognition/src/main/java/io/casehub/neocortex/cognition/dissonance/TensionSnapshot.java` — elementA/elementB shape
- `cognition/src/main/java/io/casehub/neocortex/cognition/dissonance/DissonancePromptSection.java` — rendering pattern
- `cognition/src/main/java/io/casehub/neocortex/cognition/dissonance/DissonanceTickParticipant.java` — mood effect computation
- `generation-pipeline/src/main/java/io/casehub/neocortex/generation/bioml/BiomlParser.java:137` — @tension parsing
- `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/biography/PadValues.java` — PAD record
- `mindmap-api/src/main/java/io/casehub/neocortex/mindmap/SubgraphTypes.java` — COGNITIVE subgraph
- Cacioppo & Berntson (1994) — evaluative space model (approach/avoidance as independent dimensions)
- Griffin formula — ambivalence strength computation
