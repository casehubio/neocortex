# Biography Corpus Quickstart

End-to-end guide: from "I have a subject" to "I have an engram."

## Prerequisites

- Python 3.14+ with venv at `scripts/.venv` (see `scripts/requirements.txt`)
- Anthropic API credentials (direct or Vertex AI)
- spaCy model: `python3 -m spacy download en_core_web_lg`

## The Process

```
1. Author writes biography + omissions manifest
2. Adversary reviews (blind scan → manifest challenge)
3. Judge scores gaps and decides inclusions
4. Author incorporates INCLUDE items
5. Second adversarial pass (quality gate)
6. Pipeline extraction (automated)
```

Steps 1–5 follow `biography-authoring.md` §0.7.
Step 6 follows `cognitive-extraction-methodology.md`.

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

This runs:
- Phase 0: NLP baseline (spaCy NER + heuristic coreference + sentiment)
- Phase 0.5: LLM gap sweep
- Phase 1: Structural extraction (entities, edges, memories)
- Phase 2a: Passage-level cognitive enrichment (18 checklist items)
- Phase 2b: Entity-level synthesis (drives, CAPS, goals, relationships)
- Phase 3: Personality profile extraction
- Assembly: entity dedup, goal dedup (cluster + semantic sweep), edge normalization, coverage gate
- Post-assembly: dangling resolution, orphan closure, verification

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
```

### 6. Update aliases and edge corrections

After reviewing the engram:
- Add entries to `aliases.yaml` for unresolved entity names
- Add entries to `edge-corrections.yaml` for factual errors
- Re-run assembly: `scripts/assemble_corpus.py biographies/<subject>/corpus/enriched.json ...`

## Reference Documents

| Document | What it covers |
|----------|---------------|
| `biography-authoring.md` | Three-agent authoring pipeline, cognitive richness dimensions, inclusion scoring |
| `cognitive-extraction-methodology.md` | Extraction process: NLP baseline, structural extraction, cognitive enrichment, quality gates |
| `cognitive-model-reference.md` | Model types and values referenced by the methodology |
| `field-registry.yaml` | Exhaustive field list across all extraction stages |
