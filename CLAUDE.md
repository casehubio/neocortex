<!-- GENERATED FILE — do not edit directly.
     Edit claude-md.yaml in this repo + platform.yaml in parent,
     then run: python3 ../parent/docs/claude-md/generate.py
     Source: docs/claude-md/template.md + platform.yaml + claude-md.yaml -->

# CLAUDE.md

**Name:** casehub-neocortex

## CaseHub Platform Context

**This repo:** Neural inference, RAG, CBR case reasoning, agent memory (5 backends), knowledge graph, cognitive pipeline (CARMA appraisal, BDI, CAPS personality)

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
| Agent save/restore/fork | `docs/guides/consumer-guide.md` | §Saving and restoring an agent |
| Consumer configuration | `docs/guides/consumer-guide.md` | §Configuration |
| Pipeline defaults | `cognition/src/main/resources/cognitive-pipeline-defaults.properties` | — |
| Corpus SPIs & storage | `docs/guides/contributor-guide.md` | §Corpus Internals |
| Cognitive exploration (curiosity, search budget) | `docs/guides/contributor-guide.md` | §Cognitive Exploration Subsystem |
| Experience-to-behaviour catalogue | `docs/guides/contributor-guide.md` | §Experience-to-Behaviour Catalogue |
| Entity tokenisation pipeline | `docs/guides/consumer-guide.md` | §Inline Entity Tokenisation |
| Knowledge lifecycle | `docs/guides/consumer-guide.md` | §Knowledge Lifecycle |
| Corpus management & web capture | `docs/guides/consumer-guide.md` | §Web Capture Pipeline |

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

## Five Capability Areas

1. **Neural Text Inference** (`inference-*`) — ONNX inference for NLI, classification, SPLADE, cross-encoder. Shared with Hortora.
2. **RAG Integration** (`rag-*`) — LangChain4j RAG pipeline with hybrid dense+sparse+BM25 search via RRF fusion.
3. **CBR Memory** (`memory-*`) — Agent memory SPI + all backends (in-memory, JPA, SQLite, Mem0, Graphiti) + CBR record store.
4. **MindMap** (`mindmap-*`) — Structural knowledge graph SPI for cognitive subsystem integration.
5. **Cognition** (`cognition-api`, `cognition`) — Single-agent cognitive stack (CARMA appraisal, BDI, mood, drives, personality).


---

## Generator-First Annotation Hygiene

When adding annotations that feed code generators (`@McpDomain`, `@PlatformQuery`, etc.),
check whether richer metadata would improve the generated output. Generators amplify
annotation quality across every consumer.


---

## Critical Gotchas

These cause silent failures — read before making changes in the relevant area.

- **`inference-api` is zero-dep.** No casehub imports, no Quarkus. Shared with Hortora.
- **CDI decorator ordering matters.** The priority chain is documented in contributor-guide §CDI Decorator Priority Chain Summary. Incorrect priority causes silent data loss in memory stores.
- **Memory backend exclusivity.** Do NOT combine `memory-inmem` with `memory-jpa` or `memory-sqlite` in the same scope — silent store split.
- **`@ObservesAsync` delivery is unreliable in `@QuarkusTest`.** Use direct method calls for cognitive pipeline testing.
- **CBR store isolation in tests.** `InMemoryCbrCaseMemoryStore` is `@ApplicationScoped` — cases persist across test classes. Call `eraseByScope()` at test start.
- **Cognition config records require non-empty defaults.** SmallRye Config rejects `@WithDefault("")` on non-Optional fields.

---

## IntelliJ MCP Tools

Two servers available: `mcp__intellij__*` and `mcp__intellij-index__*`. Prefer IntelliJ over Bash for all code navigation. Check availability at session start.


---

## Writing Style Guide

Blog and diary entries: load `~/claude-workspace/writing-styles/blog-technical.md` before drafting.
