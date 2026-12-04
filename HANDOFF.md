# HANDOFF — casehub-neocortex

## Completed: #499 — Behavioural template extraction

**Status:** All 5 batches complete. Issue ready to close.

### Delivered

| Batch | Deliverable | Tests |
|---|---|---|
| Design | Spec, 8 decisions (D1-D8), implementation plan — 5 batches | — |
| 1: Foundation | `SubgraphTypes.COGNITIVE_SCHEMA`, `Schemalike` trait, `SchemalikeTraitRule` | 4 |
| 2: Import | `CognitiveSchemaEntry`, `CognitiveSchemaHandler`, `BiographyProfile` extension | 5 |
| 3: Revision | `BeliefRevisionPhase` schema scanning, min-3 threshold, disposition signals | 3 |
| 4: Extraction | `extract_template.py` — aggregate, derive schemas/disposition, export YAML | 12 |
| 5: Integration | Round-trip test, contributor guide, CLAUDE.md module structure | 3 |
| Blog | `docs/blog/2026-12-03-mdp02-instinct-without-autobiography.md` | — |

### Review notes (all Notes, no action needed)

- `Schemalike.relatedSchemaIds()` returns `List<String>` but `Thing.as()` proxy doesn't support List coercion — consumers should use `neighbors()` for related schema traversal
- `scrub_proper_nouns` is regex-based NER-lite — LLM generalisation is the primary privacy layer
- `BeliefRevisionPhase.processAgentSchemas` reuses belief contradiction prompt language — functionally irrelevant
- `ensureSubgraph` finds first COGNITIVE_SCHEMA subgraph by type, not by agent — per-agent isolation is at the node level via `principalId`
