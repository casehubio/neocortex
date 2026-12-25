# Biography Corpus Quickstart

**Pipeline stages: all five** — Inventory, Authoring, Extraction, Gestation, Assembly.

End-to-end guide: from "I have a subject" to "I have an engram." This document covers the full five-stage pipeline.

## Prerequisites

- Python 3.14+ with venv at `scripts/.venv` (see `scripts/requirements.txt`)
- Anthropic API credentials (direct or Vertex AI)
- spaCy model: `python3 -m spacy download en_core_web_lg`

## Five Pipeline Stages

| Stage | Verb | What happens | Input → Output |
|-------|------|-------------|----------------|
| **Inventory** | Catalog | LLM produces exhaustive entity catalog | Source material → entity inventory |
| **Authoring** | Write | LLM writes biography prose guided by inventory | Inventory + sources → biography.md → passages |
| **Extraction** | Extract | LLM produces structured data from passages | Passages → entities, edges, memories |
| **Gestation** | Mature | Consolidation phases enrich and repair | Engram → connectome |
| **Assembly** | Package | Serialize, validate, deduplicate | Stores → engram.json |

> **Note:** "Generation" must not be used as a stage name — it is ambiguous between Authoring and Extraction.

## The Process

```
1. Author writes biography + omissions manifest       (Authoring stage)
2. Adversary reviews (blind scan → manifest challenge) (Authoring stage)
3. Judge scores gaps and decides inclusions             (Authoring stage)
4. Author incorporates INCLUDE items                    (Authoring stage)
5. Second adversarial pass (quality gate)               (Authoring stage)
6. Pipeline extraction (automated)                      (Extraction + Gestation + Assembly stages)
```

Steps 1–5 follow `biography-authoring.md` §0.7 (Authoring stage).
Step 6 follows `cognitive-extraction-methodology.md` (Extraction stage), then Gestation and Assembly.

## Step-by-Step

### 1. Create the biography directory

```
biographies/<subject-slug>/
  biography.md          — source text (§0.1–0.6 guidance)
  omissions.yaml        — what Author excluded and why
  verify_schema.yaml    — copy from frida-kahlo, update subject_name + entity_aliases
  aliases.yaml          — entity name aliases for edge resolution
  edge-corrections.yaml — factual edge fixes (initially empty)
  corpus/               — pipeline intermediates (auto-created)
```

### 2. Write the biography

Follow `biography-authoring.md`:
- At least 15 passages, 300–600 words each, at least 8,000 words total
- Cover all 10 passage types (§0.3)
- Thick across all 15 cognitive richness dimensions (§0.2)
- Produce `omissions.yaml` alongside the biography

### 3. Run the authoring quality pipeline (§0.7)

```
Author → Adversary (two-phase) → Judge → incorporate → second Adversary → Judge → done
```

This produces `gaps.yaml` and `inclusions.yaml` alongside the biography.

### 4. Run the extraction pipeline

```bash
./scripts/run_pipeline.sh biographies/<subject>/biography.md biographies/<subject> \
    --schema biographies/<subject>/verify_schema.yaml
```

This runs a convergence loop — after entity synthesis produces new memories,
those go through structural extraction and enrichment until no new memories
are generated (or max passes reached). Then post-convergence steps finalize.

**Pass 1 (initial extraction):**
- Step 1: Chunk — split biography into addressable passages
- Step 2: NLP baseline — spaCy NER + heuristic coreference + sentiment
- Step 3: LLM gap sweep — LLM identifies entities/relationships NLP missed
- Step 4: Structural extraction — entities, edges, memories
- Step 5a: Passage-level cognitive enrichment (§4.1–§4.35 checklist)
- Step 5b: Entity-level synthesis (drives, CAPS, goals, relationships)
- Step 5c: Backfill enrichment — enrich new memories created by entity synthesis

**Convergence passes (2–N):**
- Convergence extraction → backfill enrichment → incremental entity synthesis → backfill new memories
- Loop terminates when no new memories are generated

**Post-convergence:**
- Step 5d: Personality profile extraction (13 frameworks + archetypes)
- Step 5e: Subject profile extraction (moral foundations, defense mechanisms, decision-making, affinity)
- Step 6: Reference overlay — passage↔entity linkage for provenance
- Step 6.5: Trajectory synthesis — connect per-memory point estimates into longitudinal trajectories
- Step 7: Assembly — entity dedup, goal dedup (cluster + semantic sweep), edge normalization, coverage gate
- Step 7.5: Dangling edge resolution — name matching + entity back-fill
- Step 7.6: Co-location gap closure — passage-level connectivity repair
- Step 8: Verification — import readiness gate
- Step 9: Dimensional richness — scores 15 §0.2 dimensions as RICH/ADEQUATE/THIN

### 5. Check results

```bash
# Goal count and dedup stats
python3 -c "
import json
with open('biographies/<subject>/engram.json') as f:
    c = json.load(f)
goals = [n for n in c['nodes'] if n.get('subgraph_type') == 'goal']
print(f'Goals: {len(goals)}')
print(f'Nodes: {len(c[\"nodes\"])}')
print(f'Memories: {len(c[\"memories\"])}')
print(f'Edges: {len(c[\"edges\"])}')
"

# Verification report
cat biographies/<subject>/verification-report.json | python3 -m json.tool | head -30

# Dimensional richness
cat biographies/<subject>/richness-report.json | python3 -m json.tool | head -30

# Cross-memory trajectories
cat biographies/<subject>/corpus/trajectories.json | python3 -m json.tool | head -30
```

### 6. Update aliases and edge corrections

After reviewing the engram:
- Add entries to `aliases.yaml` for unresolved entity names
- Add entries to `edge-corrections.yaml` for factual errors
- Re-run assembly: `scripts/assemble_corpus.py biographies/<subject>/corpus/enriched.json ...`

### 7. Quality regression check (re-runs only)

When re-running the pipeline after authoring changes, the pipeline automatically:
1. Snapshots the existing `richness-report.json` as a baseline
2. Scores the new engram
3. Compares current vs baseline — flags any dimension that decreased (RICH→ADEQUATE, ADEQUATE→THIN)

The regression report is written to `regression-report.json`. The `--compare` flag exits with code 1 on regression (useful for CI). Within `run_pipeline.sh`, regressions are advisory — the pipeline continues and prints the report, but does not halt.

Manual comparison:
```bash
python3 scripts/dimensional_richness.py biographies/<subject>/engram.json \
    --compare biographies/<subject>/richness-baseline.json \
    -o biographies/<subject>/regression-report.json
```

After each pipeline run, the corpus-wide coverage matrix (`richness-matrix.json`) is automatically refreshed. This matrix feeds the Judge's corpus coverage boost in the three-agent pipeline (§0.7).

## Reference Documents

| Document | What it covers |
|----------|---------------|
| `biography-authoring.md` | Three-agent authoring pipeline, cognitive richness dimensions, inclusion scoring |
| `cognitive-extraction-methodology.md` | Extraction process: NLP baseline, structural extraction, cognitive enrichment, quality gates |
| `cognitive-model-reference.md` | Model types and values referenced by the methodology |
| `field-registry.yaml` | Exhaustive field list across all extraction stages |
