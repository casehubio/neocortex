# Synthetic Cognitive Graph Generator

**Issue:** casehubio/neocortex#1305
**Date:** 2026-12-07
**Status:** Design

## Problem

An agent with a disposition profile but no experience history has empty MindMap and memory stores. The cognitive pipeline's dynamic capabilities (drives, curiosity channels, goal proposals, affect trajectories, behavioural attractors) have no material to work with until real interactions accumulate. The agent feels flat for its first interactions.

The drive system, CAPS topology, and consolidation pipeline are all present from tick 1 — but they operate over empty stores. There's no mechanism to generate synthetic cognitive graph content from a disposition profile alone.

## Solution

A generator that takes a cognitive profile and populates the cognitive stores — MindMap, CaseMemoryStore, CapsEngine — as if the agent had lived through formative experiences and consolidation had graduated them. No biography required.

The generator uses the CAPS topology as a semantic backbone. Rather than mapping disposition keywords to template text (which misses dimension interactions), it settles the CAPS network against archetypal situations and reads the emergent attractor patterns. These patterns account for the full multi-dimensional disposition — high anxiousness with high risk-taking produces cautious-approach attractors, not simple avoidance.

Rules determine the structure (which nodes, edges, memories, PAD values). An LLM generates the prose text of seed memories and cognitive nodes from the structured plan. A template fallback exists for environments without an LLM.

## Module

Extend existing module `memory-seeding` with a `synthetic` package.

**Package:** `io.casehub.neocortex.memory.seeding.synthetic`

**Additional dependency:** `cognitive-index` (CognitiveDefaults, CognitiveDerivationEngine, DispositionAxes). All other dependencies (memory-api, mindmap-api, caps-api, caps-engine, cognitive-api, casehub-platform-agent-api) are already present in memory-seeding.

**Not depended on:** cognition (the emergent pipeline), mindmap-intelligence (consolidation phases). The generator uses `CapsSettler` directly, not the full consolidation infrastructure.

## Architecture

### Generation Pipeline

Five phases, each with a clear input/output contract:

```
CognitiveDefaults + DispositionAxes + Stores
        │
        ▼
┌─────────────────────────┐
│ Phase 1: Derive Config  │  Existing code — CognitiveDerivationEngine
│ → PersonalityWeights    │  if not already derived
│ → MoodBaseline          │
│ → AppraisalWeights      │
│ → HabituationConfig     │
└─────────┬───────────────┘
          │
          ▼
┌─────────────────────────────────┐
│ Phase 2: CAPS Init + Settling   │  CapsEngine.initializeAgent()
│ → Settle each archetypal        │  CapsSettler against each situation
│   situation through topology    │
│ → Record attractor patterns     │
│ → Write CAPS state to engine    │
└─────────┬───────────────────────┘
          │
          ▼
┌─────────────────────────────────┐
│ Phase 3: Seed Content Planning  │  Pure rules, no LLM
│ For each strong attractor:      │
│ → Plan formative memory         │
│ → Plan COGNITIVE node           │
│ → Plan BEHAVIORAL node (if      │
│   attractor strong enough)      │
│ → Derive PAD values             │
│ → Plan affect trajectory        │
│ → Plan drive-seed content       │
└─────────┬───────────────────────┘
          │
          ▼
┌─────────────────────────────────┐
│ Phase 4: Text Generation        │  LLM or template fallback
│ → Batch structured records      │
│   into one LLM call per agent   │
│ → Input: situation type,        │
│   attractor, PAD, tendency      │
│ → Output: metacognitive text    │
└─────────┬───────────────────────┘
          │
          ▼
┌─────────────────────────────────┐
│ Phase 5: Store Writes           │  Through store SPIs
│ → Experience memories           │
│ → COGNITIVE subgraph nodes      │
│ → BEHAVIORAL attractor nodes    │
│ → Affect trajectory memories    │
│ → Drive-seed content            │
└─────────────────────────────────┘
```

### Public API

```java
public interface CognitiveGraphGenerator {

    GenerationResult generate(GenerationRequest request);
}
```

```java
public record GenerationRequest(
    String agentId,
    String tenantId,
    CognitiveDefaults defaults,
    DispositionAxes disposition,
    MindMapStore mindMapStore,
    CaseMemoryStore memoryStore,
    CapsEngine capsEngine,
    @Nullable SessionPipeline pipeline,
    GenerationConfig config
) {}
```

```java
public record GenerationConfig(
    double attractorStrengthThreshold,   // min strength to generate content (default 0.15)
    double behaviouralThreshold,         // min strength for BEHAVIORAL node (default 0.3)
    int maxSeedMemories,                 // cap on total memories generated (default 24)
    boolean generateAffectTrajectory,    // seed initial PAD history (default true)
    boolean generateDriveSeeds           // seed drive-related content (default true)
) {
    public static GenerationConfig defaults() {
        return new GenerationConfig(0.15, 0.3, 24, true, true);
    }
}
```

```java
public record GenerationResult(
    String agentId,
    String tenantId,
    int memoriesCreated,
    int cognitiveNodesCreated,
    int behaviouralNodesCreated,
    int affectPointsCreated,
    List<String> situationsSettled,
    boolean llmTextGenerated
) {}
```

### Preconditions

The generator expects empty stores for the given `agentId`/`tenantId`. If CAPS state already exists for the agent (a prior `initializeAgent` call), the generator skips Phase 2 CAPS initialisation and uses the existing state for settling. If experience memories with `provenance=cognitive-seeding` already exist for the agent, `generate()` returns immediately with zero counts — it is idempotent but not additive.

### Phase 2: Archetypal Situation Derivation

Situations are derived programmatically from the CAPS topology, not maintained as a separate YAML catalogue. The topology defines ~35 input nodes across 8 categories (relationship, threat, achievement, social, resource, autonomy, consequence, social_context), each with a description and vocabulary.

The derivation algorithm:
1. Traverse `topology.nodes()`, filter for input nodes
2. Group by category
3. For each category, select 2 high-contrast representative nodes — one positive polarity, one negative — based on connection weight patterns (the node whose connections most strongly activate approach vs the one that most strongly activates avoidance)
4. Each selected node becomes an archetypal situation with activation level 0.7 (moderate-to-strong)

This produces ~16 situations covering the full input space. The selection stays automatically synchronized with topology changes and uses the topology's own descriptions.

```java
record ArchetypalSituation(
    String inputNodeId,
    String description,      // from topology
    String category,         // topology input category
    double activationLevel,  // default 0.7
    String seedDomain        // mapped from category
) {}
```

Each situation is settled through the CAPS topology with the agent's disposition-weighted connections. The settling produces a `SettlingResult` with attractor activations — the output nodes and their strengths after convergence.

**Avatar bank determinism:** For reproducible avatar bank snapshots, the situation derivation is deterministic (topology-driven, sorted by node ID). Text generation uses template-only mode (no LLM). LLM text generation is reserved for runtime cold-start where variation is desirable.

### Phase 3: Seed Content Planning

For each settled situation, the planner reads the competition group outcomes:

| Competition Group | Winner tells us... |
|---|---|
| defensive_direction (approach/cautious_approach/withdraw/fight/flight/freeze/fawn) | Core behavioural tendency in this situation |
| trust_stance (trust/distrust) | Relational orientation |
| proximity (proximity_seek/distance_maintain) | Social approach/avoidance |
| persistence (persist/abandon) | Achievement resilience |
| compliance (comply/rebel) | Authority response |
| self_direction (self_direct/depend) | Autonomy vs dependence |
| exploration (explore/consolidate) | Novelty response |

The planner creates a `SeedContentUnit` per situation where any attractor exceeds the strength threshold:

```java
record SeedContentUnit(
    String situationId,
    String category,
    String dominantAttractor,       // strongest output in defensive_direction
    double attractorStrength,
    Map<String, Double> competitionOutcomes,  // winner per competition group
    double pleasure, double arousal, double dominance,  // derived PAD
    String actionTendency,          // from Frijda mapping
    String seedDomain               // from situation catalogue
) {}
```

PAD values are derived from the attractor pattern:
- **Pleasure:** positive for approach/trust/persist/explore; negative for withdraw/distrust/abandon/freeze
- **Arousal:** high for fight/flight/rebel; moderate for approach/cautious_approach; low for freeze/fawn/consolidate
- **Dominance:** high for fight/assert/self_direct/rebel; low for freeze/fawn/submit/depend

These are offset by the agent's `MoodBaseline` to stay consistent with the derived resting state.

### Phase 4: Text Generation

The LLM receives a structured prompt with all `SeedContentUnit` records and generates metacognitive self-reflective text. The constraint from the issue: seed memories are metacognitive, not domain-specific. "I tend to hold back in new relationships" (derivable from low trust formation), not "I am interested in marine biology" (requires domain knowledge).

**LLM prompt structure:**
```
You are generating formative self-knowledge for a character with the
following disposition. Each entry describes a pattern the character
has noticed about themselves — how they tend to react, what they've
learned about their own responses. The character doesn't remember
specific events that taught them this; it's just something they know
about themselves.

Disposition summary: [from CognitiveDefaults]
Mood baseline: [PAD values]

For each situation below, generate two texts:
1. A formative memory (~1-2 sentences): a vague metacognitive observation
2. A cognitive belief (~1 sentence): a generalised self-knowledge proposition

Situation: [situationId]
Dominant response: [attractor] (strength [n])
Competition outcomes: [map]
Emotional tone: pleasure=[p] arousal=[a] dominance=[d]
Action tendency: [tendency]
```

**Template fallback** when no LLM available:

Templates are keyed by `(situationCategory × dominantAttractor)`. Each template has slots for intensity modifiers derived from attractor strength.

Example: `(relationship × cautious_approach)` →
- Memory: "I've learned to be careful about how quickly I open up to people. Something about new relationships makes me want to hold back until I know it's safe."
- Belief: "New relationships require caution — trust should be earned gradually."

The templates are stored in the archetypal situations YAML alongside the situation definitions.

### Phase 5: Store Writes

**Experience memories** (formative):
- Domain: "experience"
- Event type: `FormativeExperience` with `catalogueEntryId="synthetic:<situationId>"`
- `situationTypes` from the archetypal situation's category
- Attributes: `event-type=formative`, `subject=self`
- Confidence: `ConfidenceOrigin.STATED` (the agent "knows" this about itself)
- PAD: from the seed content unit
- Note: `FormativeExperience` is excluded from `ExperienceConsolidationPhase` entirely (the phase returns null for formative cognitiveKind). The generator's COGNITIVE nodes are a distinct kind of content, not a simulation of the consolidation pipeline.

**COGNITIVE subgraph nodes:**
- Subgraph: `COGNITIVE`
- No traits (matches `ExperienceConsolidationPhase` which creates traitless nodes)
- Provenance: via `NodeInput.withProvenance("cognitive-seeding")` (first-class field, not a properties entry)
- Properties: `cognitiveKind=synthetic-seed`, `agent-id`
- Confidence: `ConfidenceOrigin.STATED`
- PAD: from the seed content unit

**BEHAVIORAL subgraph nodes** (when attractor strength ≥ behaviouralThreshold):
- Subgraph: `BEHAVIORAL`
- Traits: `["CapsGenerated"]` only (`prompt-eligible` is set by consolidation's `selectForPrompt()`, not at creation)
- Provenance: via `NodeInput.withProvenance("cognitive-seeding")`
- Properties: `caps-node-id=[attractor]`, `category=[category]`, `dominant-input=[situationId]`, `agent-id`, `generation=0` (matching `BehavioralSynthesisPhase` property conventions)
- No edges from BEHAVIORAL to COGNITIVE (BehavioralSynthesisPhase doesn't create such edges)

**Affect trajectory** (domain="affect" memories):
- 5-7 data points spanning a synthetic history window
- PAD values centered on MoodBaseline with small perturbations derived from the strongest attractor patterns
- Timestamps spread across the history window

**Drive seeds:**
- GOAL subgraph nodes for drives with intensity above threshold (from CognitiveDefaults curiosity/competence/affiliation/autonomy)
- Properties: `horizon`, `priority`, `source-drive`

### Avatar Bank Pattern

The generator writes through store SPIs. For the avatar bank use case (pre-computed, cached):

```java
// Generate into in-memory stores
var mindMap = new InMemoryMindMapStore();
var memory = new InMemoryMemoryStore();
var caps = new InMemoryCapsEngine();
generator.generate(new GenerationRequest(agentId, tenantId, defaults, disposition,
    mindMap, memory, caps, pipeline, GenerationConfig.defaults()));

// Capture snapshots via existing machinery
var world = CognitiveWorld.empty(core, tenantId)
    .with("mindmap", mindMap)
    .with("memory", memory)
    .with("caps", caps);
WorldSnapshot snapshot = world.capture();
String json = WorldJson.write(snapshot);
// Store keyed by profile fingerprint
```

### Extension Point for #499

When #499 (behavioural template extraction) is implemented, it produces Tier 2 schemas — generalised patterns with richer semantic content than what the disposition axes alone can derive. The generator's Phase 3 planner can accept an optional `BehaviouralTemplate` that provides pre-written schemas. This replaces the CAPS-settling-driven planning for situations the template covers, while the generator still fills gaps for situations the template doesn't address.

The API extension is a nullable field on `GenerationRequest`. No code changes to the existing pipeline — just richer input.

## Testing Strategy

**Unit tests (no LLM, no stores):**
- Phase 2: settle known disposition profiles against situations, verify expected attractor patterns
- Phase 3: given fixed settling results, verify correct seed content units planned
- PAD derivation: verify PAD values follow attractor → PAD mapping

**Integration tests (in-memory stores, no LLM):**
- Full pipeline with template fallback text
- Verify store state: correct number of memories, nodes, edges
- Verify provenance markers: `provenance=cognitive-seeding` on all generated content
- Verify formative flag: seed memories exempt from graduation corroboration
- Verify BEHAVIORAL nodes have correct traits and properties
- Verify affect trajectory spans correct time window

**Personality contrast tests:**
- Generate for two contrasting profiles (e.g. bold/autonomous vs conservative/directed)
- Verify different attractor patterns emerge
- Verify different BEHAVIORAL nodes crystallised
- Verify PAD values differ in expected directions

**Avatar bank round-trip:**
- Generate → snapshot → serialize → deserialize → restore → verify store state matches

## References

- `caps-engine/src/main/resources/caps-topology.yaml` — CAPS network topology with 112 nodes, 200 connections, 9 competition groups
- `cognitive-index/.../CognitiveDerivationEngine.java` — 15+ derivation pathways from disposition to CognitiveDefaults
- `cognition-longitudinal/.../LongRunPipeline.java:303-313` — existing `initialiseCaps()` pattern
- `memory-seeding/.../BackstorySeeder.java` — existing biography-based seeding (peer, not parent)
- `mindmap-intelligence/.../BehavioralSynthesisPhase.java` — how BEHAVIORAL nodes are created from COGNITIVE nodes
- `mindmap-intelligence/.../ExperienceConsolidationPhase.java` — how experiences graduate to COGNITIVE nodes
- `cognitive-api/.../world/Snapshottable.java` — save-point interface
- `cognition/.../world/CognitiveWorld.java` — world save-point system
- Issue #499 — behavioural template extraction (future richer input)
- Issue #1254 — cold-start seeding (consumer of this generator)
