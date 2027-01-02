## D1: Pipeline priority

**Choice:** @Priority(55) — immediately after ExperienceConsolidationPhase (50)
**Alternatives:**
- @Priority 205 (after enrichment) — better graph context, but downstream phases can't use narrative data until next tick
**Rationale:** Classification is about the memory's content, not its graph relationships. Early placement lets BehavioralSynthesisPhase (100) and later phases eventually consume narrative metadata.
**Trade-offs:** Less graph context available at classification time; acceptable because narrative-role, agency, and communion are inherent to event content.
**Sources:** ConsolidationScheduler.java (priority sorting), ExperienceConsolidationPhase.java (@Priority 50)
**Exploration:** quick
**Status:** captured

## D2: Single phase with multiple classifiers

**Choice:** One McAdamsClassificationPhase handling all axes internally
**Alternatives:**
- Two phases (per-memory + period-level) — cleaner separation but unnecessary class proliferation
**Rationale:** All axes are conceptually one thing (McAdams narrative identity). Per-memory axes (narrative-role, agency, communion) can batch into one LLM call. Period-level arc is a second internal loop. Keeps consolidation phase count manageable.
**Trade-offs:** Single phase is slightly more complex internally.
**Sources:** Issue #1546 (McAdams §4.3–4.7)
**Exploration:** quick
**Status:** captured

## D3: NarrativeClassifier SPI

**Choice:** New NarrativeClassifier interface in cognition-api, following the GraduationClassifier/SituationClassifier pattern
**Alternatives:**
- Direct SessionPipeline calls — simpler but hard to test, couples prompt to phase
- ConsolidationSummariser-style functional interface — too simple for structured multi-axis output
**Rationale:** Testable with a deterministic stub. LLM implementation swappable. Reliability measurement (a stated success criterion) needs a clean SPI boundary.
**Trade-offs:** More classes (SPI + result record + default stub + eventual LLM impl). Worth it for testability.
**Sources:** GraduationClassifier.java, SituationClassifier pattern, caps-llm-classifier module
**Exploration:** quick
**Status:** captured

## D4: Store on MindMap node properties

**Choice:** Set narrative-role, agency-themes, communion-themes as properties on graduated cognitive MindMap nodes
**Alternatives:**
- enrichAttributes back to source memories — unusual back-channel from consolidation to memory store
- Both nodes and memories — more complete but more complex
**Rationale:** Follows existing pattern (cognitiveKind, valence-sign, identity-anchor are all node properties set by consolidation). MindMap is the queryable layer; memories are evidence.
**Trade-offs:** RAG retrieval needs to join through source-memory-id to see narrative metadata. Acceptable — that join already exists for all other node properties.
**Sources:** ExperienceConsolidationPhase.graduatedNode() (property pattern)
**Exploration:** quick
**Status:** captured

## D5: Property-based idempotency

**Choice:** Check whether node already has narrative-role set; skip if present
**Alternatives:**
- Cursor/sentinel node — more complex, handles reclassification but adds bookkeeping
**Rationale:** Classification is a one-time enrichment, not streaming. Property check is O(1), zero infrastructure. Reclassification (rare operational concern) can clear properties with a one-off script.
**Trade-offs:** No built-in reclassification path. Acceptable for now.
**Sources:** ExperienceConsolidationPhase sentinel pattern (what we're deliberately NOT following)
**Exploration:** quick
**Status:** captured

## D6: Module placement

**Choice:** SPI (NarrativeClassifier + NarrativeClassification) in cognition-api; phase in mindmap-intelligence
**Alternatives:**
- SPI in memory-api — expands memory-api surface beyond storage primitives; memory-api is zero-dep, shared with Hortora
**Rationale:** cognition-api hosts ConsolidationSummariser and SituationClassifier — SPIs consumed by consolidation phases, backed by LLM implementations. Same pattern.
**Trade-offs:** cognition-api dependency from mindmap-intelligence (already exists).
**Sources:** ConsolidationSummariser.java, SituationClassifier in cognition-api
**Exploration:** quick
**Status:** captured

## D7: Narrative-arc via grouped graduated nodes

**Choice:** Group graduated nodes by period-id (traced through source-memory-id → original memory → period attribute), classify arc across the group, stamp each node
**Alternatives:**
- Create dedicated period MindMap nodes — clean but creates node type the pipeline doesn't expect
**Rationale:** Works with existing infrastructure. BioML compiler sets period-id on memories; graduated nodes carry it through. No new node types needed.
**Trade-offs:** Arc classification is distributed across nodes rather than on a single period node. Acceptable — querying by period-id still retrieves the arc.
**Sources:** BiomlCompiler.compilePeriod() (period-id attribute), ExperienceAttributeKeys.PERIOD
**Exploration:** quick
**Status:** captured
