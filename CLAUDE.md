<!-- GENERATED FILE — do not edit directly.
     Edit claude-md.yaml in this repo + platform.yaml in parent,
     then run: python3 ../parent/docs/claude-md/generate.py
     Source: docs/claude-md/template.md + platform.yaml + claude-md.yaml -->

# CLAUDE.md

**Name:** casehub-neocortex

## CaseHub Platform Context

**This repo:** Neural inference, RAG, CBR case reasoning, agent memory (5 backends), knowledge graph, cognitive pipeline (CARMA appraisal, BDI, CAPS personality), biographical pipeline (Inventory/Authoring/Extraction/Gestation/Assembly)

**CaseHub** is a 31-repo Quarkus/Java platform for accountable multi-agent AI systems.
Four tiers:
- **Foundation:** platform, ledger, work, qhorus, eidos, neocortex, connectors, worker, ras, desiredstate, iot, pages, mosaic
- **Orchestration:** engine
- **Integration:** agency, claudony, workers, openclaw, ops, chat-app, casehub-langchain4j
- **Applications:** aml, clinical, devtown, life, drafthouse, quarkmind, soc, fsitrading, scaffold

This repo sits in the **foundation** tier.

**Pre-release discipline:**
- Best design is paramount — APIs can change across repos. No backward compatibility constraints.
- Right work in the right repo. Check platform docs first: does this already exist? Is this the right owner?
- Check decisions against the platform for coherence. Don't reinvent what another repo provides.

**Documentation — read via parent, write locally:**

Read all docs — including this repo's — through parent:
- `../parent/docs/INDEX.md` — start here, links to every repo and topic
- `../parent/docs/brief/PLATFORM-BRIEF.md` — full capability catalog
- `../parent/docs/repos/<name>/` — any repo's guides via submodule
- GitHub fallback: `https://raw.githubusercontent.com/casehubio/parent/main/docs/`

Parent aggregates all 31 repos as submodules under `docs/repos/<name>/`.
That includes this repo — don't follow links back into your own repo
through parent; you're already here.

Parent is READ-ONLY. Never commit or write to parent.

Write guide updates to this repo's local copies:
- `docs/guides/consumer-guide.md`
- `docs/guides/contributor-guide.md`

CI syncs local guides into parent's copies automatically.

---

## Project Type

**Type:** java
**Stack:** Java 21 (on Java 26 JVM), Quarkus 3.39.3, LangChain4j 1.14.1, ONNX Runtime JVM

---

## Work Tracking

**Issue tracking:** enabled
**Repository:** casehubio/neocortex

All commits reference an issue — `Refs #N` or `Closes #N`. Before implementation,
check for an active issue. If none, run issue-workflow Phase 1 first.

---

## Documentation Index

| Topic | Document | Section |
|-------|----------|---------|
| Module structure (inference, RAG, CBR, memory, mindmap, cognition, CAPS) | `docs/guides/contributor-guide.md` | §Module Structure |
| Internal architecture (fusion, retrieval, decorators) | `docs/guides/contributor-guide.md` | §Internal Architecture |
| CDI decorator priority chain | `docs/guides/contributor-guide.md` | §CDI Decorator Priority Chain Summary |
| Store SPI API conventions | `docs/guides/contributor-guide.md` | §Store SPI API Conventions |
| Knowledge model internals (Thing, MindMap, TypeRegistry) | `docs/guides/contributor-guide.md` | §Knowledge Model Internals |
| Cognition pipeline internals | `docs/guides/contributor-guide.md` | §Cognition Pipeline Internals |
| CAPS engine internals | `docs/guides/contributor-guide.md` | §CAPS Engine Internals |
| Consolidation pipeline | `docs/guides/contributor-guide.md` | §Consolidation Pipeline |
| Configuration reference | `docs/guides/contributor-guide.md` | §Configuration Reference |
| Consumer APIs (InferenceModel, CaseRetriever, CbrRecordStore) | `docs/guides/consumer-guide.md` | §Key Abstractions |
| Cognitive pipeline hosting | `docs/guides/consumer-guide.md` | §Hosting the Cognitive Pipeline |
| What a host must call (per tick, exchanges, experiences, consolidation, social, inner life) and switches | `docs/guides/consumer-guide.md` | §What a host must call |
| Pipeline flow harness (scripted, both factory and builder paths, ~2 s) | `cognition/src/test/java/io/casehub/neocortex/cognition/flow/PipelineFlowTest.java` | — |
| Needs and goals work (#1255, #1411) — current status; start here, one living file, build-checked | `docs/research/STATUS.md` | — |
| Cognitive TCK — start here: what it is for, the reading order, and every file of that work (situations by level, each with a golden brief; briefed and emergent results by model; notes between phases) | `cognitive-tck/ORIENTATION.md` | — |
| Provenance register (label and sources for every personality derivation term) | `docs/research/provenance-register.yaml` | — |
| Citation audits (what was actually seen for each cited source) | `docs/research/2026-12-12-citation-audit-2.md` | — |
| Citation audit of published tests of emotion and persona in models (one read in full, six abstracts) | `docs/research/2026-12-22-citation-audit-3.md` | — |
| Agent save/restore/fork | `docs/guides/consumer-guide.md` | §Saving and restoring an agent |
| Consumer configuration | `docs/guides/consumer-guide.md` | §Configuration |
| Pipeline defaults | `cognition/src/main/resources/cognitive-pipeline-defaults.properties` | — |
| Corpus SPIs & storage | `docs/guides/contributor-guide.md` | §Corpus Internals |
| Cognitive exploration (curiosity, search budget) | `docs/guides/contributor-guide.md` | §Cognitive Exploration Subsystem |
| Experience-to-behaviour catalogue | `docs/guides/contributor-guide.md` | §Experience-to-Behaviour Catalogue |
| Entity tokenisation pipeline | `docs/guides/consumer-guide.md` | §Inline Entity Tokenisation |
| Knowledge lifecycle | `docs/guides/consumer-guide.md` | §Knowledge Lifecycle |
| Corpus management & web capture | `docs/guides/consumer-guide.md` | §Web Capture Pipeline |
| Biographical pipeline — five stages (Inventory/Authoring/Extraction/Gestation/Assembly) | `biographies/docs/quickstart.md` | §Five Pipeline Stages |
| Extraction methodology (checklist, NLP baseline, enrichment phases) | `biographies/docs/cognitive-extraction-methodology.md` | — |
| Biography authoring (three-agent quality pipeline, richness dimensions) | `biographies/docs/biography-authoring.md` | — |
| Biographical pipeline module (`GenerationPipeline`, `BiomlGenerator`) | `docs/guides/contributor-guide.md` | §Biographical Pipeline Module |

---

## Build & Test

```bash
mvn clean install                        # build all modules
mvn test                                  # full test suite
mvn test -pl api                          # single module
```

**Use `mvn` not `./mvnw`** — wrapper not configured.

**Versions:** Quarkus `3.39.3`, casehub `0.4-SNAPSHOT`. Bump together across all repos.

---

## Six Capability Areas

1. **Neural Text Inference** (`inference-*`) — ONNX inference for NLI, classification, SPLADE, cross-encoder. Shared with Hortora.
2. **RAG Integration** (`rag-*`) — LangChain4j RAG pipeline with hybrid dense+sparse+BM25 search via RRF fusion.
3. **CBR Memory** (`memory-*`) — Agent memory SPI + all backends (in-memory, JPA, SQLite, Mem0, Graphiti) + CBR record store.
4. **MindMap** (`mindmap-*`) — Structural knowledge graph SPI for cognitive subsystem integration.
5. **Cognition** (`cognition-api`, `cognition`) — Single-agent cognitive stack (CARMA appraisal, BDI, mood, drives, personality).
6. **Biographical Pipeline** (`generation-pipeline`, `biographies/`) — Five-stage pipeline: Inventory (catalog), Authoring (write prose), Extraction (structured data), Gestation (consolidation), Assembly (serialize). "Generation" must not be used as a stage name (#1460).


---

## Generator-First Annotation Hygiene

When adding annotations that feed code generators (`@McpDomain`, `@PlatformQuery`, etc.),
check whether richer metadata would improve the generated output. Generators amplify
annotation quality across every consumer.


---

## Provenance of Cognitive Rules and Constants

Every rule, constant, coefficient, threshold and mapping in the cognitive modules that shapes what a
character feels, thinks or does carries exactly one provenance label — in a comment or Javadoc where it is
defined, and in the register `docs/research/provenance-register.yaml`.

| Label | Meaning | Must record |
|-------|---------|-------------|
| `published model` | Its form or value comes from a published model | Citation; what was seen (full text / abstract / record only) |
| `published finding` | A published empirical result supports it | Citation; what was seen; "direction only" unless the magnitude was seen |
| `first principles` | Our own argument from stated premises | The argument, or a link to it |
| `own experiment` | Our own test supports it | Experiment id, model, exact n, date; predictions written before the run |
| `contested` | Published findings disagree | Both sides, each with what was seen |
| `unsourced` | No source found yet | What was searched, how (browser / metadata only), and when |
| `engineering choice` | Not a claim about minds (a clamp, a tie-break, a tick size) | The reason |

**Unsourced is an open TODO, not a defect.** Do not delete an `unsourced` or `contested` term and do not
replace it with a neutral value: a neutral value is also a claim — that characters do not differ on that
setting. A term is removed or reversed only when it is shown wrong: by published evidence against it,
read in full, with nothing published for it; by our own experiment; or by a first-principles argument (for
example, it makes one trait act twice in one process). When published findings point both ways the term is
`contested` and stays: it is settled by the process below, not by counting papers. Say which proof applied
in the commit, and keep the removed entry in the register with the proof. The same holds for a derived
value that nothing reads yet: it is unfinished wiring to track, not dead code to delete.

**How a term gets resolved** — work through `unsourced` and `contested` entries in this order:

1. Name what the term does in the model and which human measure it corresponds to. A source about a
   different measure counts neither for nor against it.
2. Search and read the sources — full text where it can be had, through a browser (Playwright), never from
   memory. Cite only what was seen in the session or is recorded as seen in the citation audits
   (`docs/research/2026-11-29-citation-audit.md`, `docs/research/2026-12-12-citation-audit-2.md`,
   `docs/research/2026-12-22-citation-audit-3.md`).
3. List the published findings the model must reproduce for that process (benchmark findings), each with
   what was seen.
4. Write the predictions down, then test the candidates in the scripted pipeline (seconds, no model
   calls): which candidate reproduces the benchmark findings.
5. Only then a real-model run: small, exact n, blind judging, predictions written first.
6. Relabel the term and record the evidence in the register.

Our own runs can show that a term has an effect, that the model reproduces a published human pattern, or
that judges find behaviour more believable. They cannot show how people differ; only human data can. Label
accordingly (`own experiment`, never `published finding`).

Never tune a number to make a test pass. Nothing is "validated"; give exact n and the model used.
Provenance lives in comments, Javadoc and the register only — never in prompt text for emergent
characters, which carries no citations, author names or theory names.

`ProvenanceRegisterTest` (`cognitive-index`) fails the build when a personality derivation term has no
register entry, or an entry lacks what its label must record.


---

## Cognitive TCK: what it is for, and where its record lives

The cognitive TCK (`cognitive-tck/`, issues #1255, #1411, #1418) has four aims, set 2026-12-22. They are
aims, not results.

1. **Show how far the architecture takes a model.** The engine's own prompt against a hand-written brief
   is where the architecture falls short; against the same past given as plain text it is what the
   architecture adds.
2. **Find the ceiling of each model class.** A situation no current model handles, even briefed, stays in
   the kit and is reported as such. The kit does not set out to fix what models cannot yet do.
3. **Be a public test that model makers can aim at.** Open, run the same way on any maker's model, hard to
   learn by rote.
4. **Foundations first.** Nothing is claimed about a strong model until the steps below that claim hold.

Where it leads: when the kit shows the engine is good enough on the behaviours a game needs, a whole
hidden-role game is played by emergent characters, as a demonstration; the kit stays the evidence. "Good
enough" is the game's requirements, a named list of the kit's behaviours, which the kit proves first
(issue #1419).

**One home.** Start at `cognitive-tck/ORIENTATION.md`: one page with the aims, the reading order and every
file of this work, inside that folder and outside it. What a session learns, or a discussion settles, goes
into that folder's existing files as it happens: aims in `ORIENTATION.md`, a dated note in `NOTES.md`, the
order of work and what is open with the owner in `TODO.md`, what held in `FINDINGS.md`, what failed in
`DEAD-ENDS.md`. Do not create another markdown file for this work when one of these is its home. A new
file that is really needed is named on the orientation page in the same change.


---

## Critical Gotchas

These cause silent failures — read before making changes in the relevant area.

- **`inference-api` is zero-dep.** No casehub imports, no Quarkus. Shared with Hortora.
- **CDI decorator ordering matters.** The priority chain is documented in contributor-guide §CDI Decorator Priority Chain Summary. Incorrect priority causes silent data loss in memory stores.
- **Memory backend exclusivity.** Do NOT combine `memory-inmem` with `memory-jpa` or `memory-sqlite` in the same scope — silent store split.
- **`@ObservesAsync` delivery is unreliable in `@QuarkusTest`.** Use direct method calls for cognitive pipeline testing.
- **CBR store isolation in tests.** `InMemoryCbrRecordStore` is `@ApplicationScoped` — cases persist across test classes. Call `eraseByScope()` at test start.
- **The core never records experiences.** The host stores them (and fires `ExperienceRecorded` in CDI); without that, consolidation and memory hygiene have nothing to work on. See consumer-guide §What a host must call.
- **Run `PipelineFlowTest` after wiring changes.** It fails when a manifest capability is enabled but unwired, when a value stops flowing between subsystems, or when a type has two default producers.
- **No default `SituationClassifier`.** Behavioural synthesis and per-tick CAPS situations need one: put `caps-llm-classifier` on the classpath (factory) or pass one to the builder. Without it the manifest reports `behavioral` and `caps-situations` as not wired. There is deliberately no keyword default. The classifier from `caps-llm-classifier` is a `@DefaultBean`: a host `SituationClassifier` bean replaces it.
- **The capability manifest names what the core never builds.** `CognitionCore.capabilityManifest()` lists host-supplied features (`character-nodes`, `action-emotions`, `group-narrative`, `corpus-knowledge-section`, `recurrence-expansion`) and classes left unwired on purpose (`mood-congruent-goal-appraisal`, `heuristic-action-appraisal`, `cbr-record-hygiene`), each with the reason. `SignalCensusTest` fails when a pipeline class is neither constructed nor listed with its reason.
- **What nothing can bring out is listed in `ReachabilityTest`** (cognition, `flow/`): traits that move no number, feelings and readiness no live code produces, coping the coping message never asks for, each with its issue. It fails on an unlisted gap and on a listed one that has closed: take the line out in the change that closes it.
- **Coping shifts mood from the next tick.** A coping episode's regulated mood shift is recorded with `MoodOrchestrator.recordForNextTick` and applied by the next mood tick, sized to what mood kept of the felt push; ordinary regulation shifts mood on its own tick. Waiting shifts are in the save point (`MoodSnapshot.carriedSignals`).
- **Character drives are host-seeded; facets are copied.** Neocortex writes no `drive-intensity` nodes: without host-seeded `drive-intensity` nodes the character-drive readers and five derivation phases do nothing. On an agent's first tick the core copies the agent's own personality facets (and its attachment profile, if its cognitive defaults carry one) into `personality-facet` / `attachment-style` nodes the agent owns: a copy, no new values, no prose; a host's node wins. Their only reader runs only with drive nodes. In an EMERGENT pipeline authored prose on character nodes is briefing: the emergent lint warns, or refuses the tick under FAIL. See consumer-guide §What a host must call.
- **Content with no owner is visible to nobody.** A goal, node or memory an agent should see needs that agent as owner (`agent-id` on nodes, agent principal on memories) or `visibility=public`; unmarked content is silently invisible. Public content is written only by the host: no agent enriches, merges or retires it. See consumer-guide §What a host must call (Whose is it).
- **`-Dsurefire.rerunFailingTestsCount=0` has no effect.** The parent POM sets `rerunFailingTestsCount` to 2 in the plugin configuration, which wins over the user property: a failing test is run three times.
- **Cognition config records require non-empty defaults.** SmallRye Config rejects `@WithDefault("")` on non-Optional fields.
- **Consolidation converges structurally in 3-5 passes; `totalMutations()` never reaches zero.** SchemaDiscoveryPhase always overwrites schema properties even when values haven't changed (#1412), reporting ~275 `nodesUpdated` per pass indefinitely. Use `PhaseOutcome.structuralMutations()` for convergence checks. Passes 0-2 are productive (node/edge creation); pass 3 is cleanup; passes 4+ produce zero structural change and zero quality improvement. See contributor-guide §Convergence Profile.
- **`EngramSerializer` mangles memory attribute keys.** Converts `-` to `_` in attribute keys during serialization (#1409). This breaks idempotency guards that depend on specific key names (`sub-thought-graduated-*`, `source-memory-id`) on round-trip. Do not use EngramSerializer round-trip for convergence testing until fixed.

---

## IntelliJ MCP Tools

Two servers available: `mcp__intellij__*` and `mcp__intellij-index__*`. Prefer IntelliJ over Bash for all code navigation. Check availability at session start.


---

## Writing Style Guide

Blog and diary entries: load `~/claude-workspace/writing-styles/blog-technical.md` before drafting.
