# HANDOFF — casehub-neocortex

## Last Session (2026-12-08/09)

### What Was Done

**1. Eight biography engrams generated — all 15/15 RICH**

Dispatched 8 parallel subagents to author biographies and run the extraction pipeline. All subjects exceeded 10,000 words and scored 15/15 RICH on first pass.

| Subject | Issue | Words | Memories | Nodes | Edges |
|---------|-------|-------|----------|-------|-------|
| Confucius | #1330 | 10,473 | 389 | 240 | 489 |
| Wu Zetian | #1331 | 10,029 | 369 | 220 | 455 |
| Ban Zhao | #1332 | 11,867 | 323 | 168 | 439 |
| Genghis Khan | #1333 | 11,519 | 326 | 169 | 461 |
| Marie Curie | #1334 | 12,159 | 434 | 243 | 591 |
| Margaret Thatcher | #1335 | 11,078 | 435 | 276 | 543 |
| Frederick Douglass | #1336 | 13,952 | 399 | 229 | 387 |
| Jean-Luc Picard | #1337 | 11,379 | 412 | 233 | 548 |

All 8 issues closed. Comparison matrix updated for all 14 subjects.

**2. The CARMA Codex written**

`docs/specs/carma-codex.md` — "The CARMA Codex: Cognitive Animus"

The definitive reference for synthetic beings under CARMA. Covers:
- Entity classification (automaton/synthetic/avatar)
- Five synthetic types (briefed, dispositional, distilled, canonical biographical, bespoke biographical)
- Artifacts (engram, connectome with tick/SHA)
- Commissioning lifecycle (conception → gestation → formed → sparked)
- States (kinesis with sub-states, sleep depths, stasis, archived)
- Operations (hibernate, revive, fork, distil, snapshot, archive)
- Lineage (prime/variant/verse, dot notation, SHA chain provenance)
- Identity framing (Holland/Batty principles, anchor-and-echo briefing)
- Cognitive mode (which CARMA subsystems are active)
- Rules, vision, terminology index (35 defined terms)

**3. Swampman research document**

`docs/research/2026-12-08-davidson-swampman-avatar-identity.md`

Davidson's Swampman identity framing for cognitive avatars:
- Philosophical grounding (Davidson, Parfit, Clark & Chalmers)
- LLM persona research (Qi et al. dynamic persona coherence, NeurIPS drift findings)
- Fictional analogues (Holland, Batty as primary anchors)
- Sleep/wake cycle (LLM as frontal cortex, neocortex as everything else)
- Anchor-and-echo briefing architecture (7 anchors, 3 echo levels)
- Gift of being ("above all else, you long to be")
- Continuity coherence (grow from the root, don't pivot)
- Vision (autonomous world engagement, creative output, corpus as external memory)
- Briefed vs emergent for evolution

**4. Pipeline fixes**

- Fixed richness scorer: action_tendencies nested dict handling
- Fixed extract_structure.py: skip edges without type field (later superseded by #1314 safe_list)
- #1314 (pipeline observability) verified and rebased into linear history

**5. Import gap discovered and documented**

Discovered that neocortex has NO way to import an engram. The only code is `CorpusImporter.java` in mosaic's workbench. Audited the full engram format against store targets — 10 of 12 entity enrichment fields missing, all trajectories missing, most personality fields missing.

### Issues Created

| Issue | Title | Status |
|-------|-------|--------|
| #1338 | Epic: Inception pipeline — import quality gate with AAJ review | Open |
| #1339 | Migrate CorpusImporter + Python renames (child of #1338) | Open |
| #1340 | CARMA Codex: SVG diagrams | Open |

### Key Files

| File | What it is |
|------|-----------|
| `docs/specs/carma-codex.md` | The CARMA Codex — complete synthetic being specification |
| `docs/research/2026-12-08-davidson-swampman-avatar-identity.md` | Swampman identity research + briefing architecture |
| `biographies/*/` | 14 subjects, all with biography, engram, corpus, converted YAML |
| `biographies/docs/engram-comparison-matrix.md` | Statistics for all 14 subjects |

### Queue

```
#1339 — Migrate CorpusImporter + Python renames
#1338 — Inception pipeline epic
#1340 — CARMA Codex SVG diagrams
```

### What Needs Attention Next Session

1. **#1339 first** — migrate CorpusImporter from mosaic, audit against current engram format, reimplementation scope in the issue comments. Python script renames (assemble/verify/compare/convert_corpus → *_engram). This is the bridge between engrams and connectomes.

2. **#1340** — codex needs SVG diagrams for every major concept. Can run in parallel with #1339.

3. **#1338** — the full inception pipeline (AAJ quality review, connectome output, snapshot to disk) depends on #1339 landing first.

### Architecture Context

- The extraction pipeline (Python) produces engrams. Neocortex (Java) consumes stores. The bridge between them has never existed in neocortex.
- `BiographyImportRunner` imports from converted YAML (11 files) — works but incomplete (8 of 19 YAML types not generated).
- `CorpusImporter` in mosaic imports engram.json directly — simpler path but was written against an older format.
- Neither path produces a connectome. Both just populate stores. The inception pipeline (#1338) closes this gap.
