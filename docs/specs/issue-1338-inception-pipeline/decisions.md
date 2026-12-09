## D1: Inception pipeline module placement

**Choice:** In `cognition/` as `InceptionPipeline`
**Alternatives:**
- New `inception/` module — avoids adding dependency but creates thin wrapper module with no standalone purpose
- In `memory-seeding/` with `cognition` dependency — inverts the natural dependency direction
**Rationale:** `cognition/` owns `CognitiveWorld`, `CognitivePipelineBuilder`, and the consolidation machinery. `memory-seeding` is plain Java with no CDI — adding it as a compile dep to `cognition` is clean and doesn't pull in Quarkus. The inception pipeline IS cognitive processing.
**Trade-offs:** `cognition` gains a compile dependency on `memory-seeding` (currently test-only via longitudinal). Acceptable because `memory-seeding` is lightweight.
**Sources:** `cognition/src/main/java/.../world/CognitiveWorld.java`, `memory-seeding/src/main/java/.../engram/EngramImporter.java`, `cognition-longitudinal/` (shows the wiring pattern)
**Exploration:** quick
**Status:** captured

## D2: Cognitive processing depth at inception

**Choice:** CAPS init + non-LLM consolidation pass (experience graduation, behavioural synthesis, goal resolution)
**Alternatives:**
- Minimal (CAPS init only) — brain has reactions but no graduated experiences or behavioural attractors; too raw
- Full (+ LLM-backed phases) — requires SessionPipeline/LLM infrastructure at inception time; engram data is already LLM-enriched by extraction
**Rationale:** Produces a meaningfully formed brain — graduated beliefs, crystallised behavioural attractors, wired goal graph — from pure computation over the LLM-enriched engram data. No LLM calls needed. LLM-backed phases (edge inference, community summaries, curiosity descriptions) can run in later ticks once live.
**Trade-offs:** Some consolidation phases skipped (edge inference, community summaries). These are refinements, not foundations — acceptable to defer to runtime.
**Depends on:** D1 (pipeline in cognition/ has access to consolidation phases)
**Sources:** `cognition-longitudinal/WorldScenario.java` (consolidation pattern), `mindmap-intelligence/.../consolidation/` (phase implementations)
**Exploration:** quick
**Status:** captured

## D3: InceptionPipeline API shape

**Choice:** Builder pattern — caller provides stores, pipeline wires CognitionCore, runs import, consolidation, and capture internally. Returns `Connectome`.
**Alternatives:**
- Static factory method — simpler but harder to extend with optional components; doesn't follow established codebase patterns
**Rationale:** Follows the `CognitiveWorld.of(core, tenant).with(...).agents(...)` pattern. Gives caller control over store implementations (in-memory for tests, SQLite for production). Builder can wire consolidation phases internally — caller doesn't need to know which phases run.
**Trade-offs:** Slightly more ceremony than a static method. Worth it for consistency and extensibility.
**Depends on:** D1 (lives in cognition/), D2 (consolidation phases wired internally)
**Sources:** `CognitiveWorld.java` (builder pattern), `LongRunPipeline.java` (store wiring)
**Exploration:** quick
**Status:** captured

## D4: Restore verification strategy

**Choice:** Byte-level canonical comparison — capture, write, read back, restore into fresh world, capture again, compare `WorldJson.canonical()` byte-for-byte. Deterministic IDs via `IdSource.sequence()`.
**Alternatives:**
- Structural comparison (count nodes/edges/memories, compare CAPS state) — weaker, could miss subtle ordering or precision differences
**Rationale:** `WorldJson.canonical()` exists for this purpose. `WorldSavePointTest` in cognition-longitudinal already uses this pattern. If canonical bytes match, SHA matches, brain is identical. Deterministic IDs via `IdSource.sequence()` eliminates the only source of non-determinism.
**Trade-offs:** Requires deterministic ID generation throughout the pipeline. Already solved by `IdSource.sequence()` pattern from `LongRunPipeline`.
**Depends on:** D3 (builder accepts IdSource)
**Sources:** `WorldSavePointTest.java`, `WorldJson.canonical()`, `IdSource.sequence()`
**Exploration:** quick
**Status:** captured

## D5: InceptionResult return type

**Choice:** `InceptionResult` record wrapping `Connectome` + `ImportResult` + `ProcessingSummary`. Caller gets the connectome to serialize and diagnostics for reporting.
**Alternatives:**
- Return bare `Connectome` — loses import/processing stats; caller would need to track separately
**Rationale:** Both the connectome and the diagnostic report are always needed. `ImportResult` already exists from `EngramImporter`. `ProcessingSummary` captures what consolidation produced (graduated count, attractor count, goal stats).
**Trade-offs:** None significant — small wrapper record.
**Depends on:** D3 (builder returns this from `incept()`)
**Sources:** `ImportResult.java`
**Exploration:** quick
**Status:** captured
