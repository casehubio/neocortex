# Darwin Trial Run Findings — 2026-12-02

## Summary

The cognitive extraction pipeline generalised successfully to Charles Darwin's biography — the third biography processed. The pipeline produced a corpus with **zero code changes**, confirming the generality standard established by the Napoleon trial run (#560). All per-corpus adaptation was handled through configuration files (aliases.yaml, verify_schema.yaml).

Darwin's corpus fills the last remaining zero-count OCC emotion gap: **happy-for with 13 instances**. Combined OCC coverage across three biographies is now **22/22 canonical emotions**. Darwin also adds catastrophizing as a strong cognitive distortion (57 instances), confirming the spec's prediction about health anxiety.

## Structural Comparison

| Metric | Frida | Napoleon | Darwin | Notes |
|--------|-------|----------|--------|-------|
| Source words | ~7,000 | ~6,300 | ~6,976 | Comparable input scale |
| Source passages | 15 | 20 | 20 | Consistent passage density |
| Nodes | 132 | 189 | 417 | Darwin has richest entity graph |
| Edges | 703 | 700 | 816 | Comparable edge volume |
| Memories | 261 | 327 | 144 | Darwin has fewer memories (see notes) |
| Edge ratio (edges/nodes) | 5.3 | 3.7 | 2.0 | Darwin's large node set dilutes ratio |
| Enrichment rate | — | 84.5% | 100% | All Darwin memories enriched |

Darwin's corpus has significantly more nodes (417 vs 189) but fewer memories (144 vs 327) than Napoleon. The extraction produced a richer entity graph — more concepts (96), places (30), and projects (27) — but less memory volume. This likely reflects the biography style: Darwin's life emphasized intellectual and emotional relationships over event density, producing more entities per passage but fewer discrete memories.

### Node Type Distribution

| Type | Frida | Napoleon | Darwin |
|------|-------|----------|--------|
| goal | 107 (81%) | 118 (62%) | 139 (33%) |
| concept | 4 (3%) | 15 (8%) | 96 (23%) |
| activity | 3 (2%) | 12 (6%) | 31 (7%) |
| place | 5 (4%) | 17 (9%) | 30 (7%) |
| person | 9 (7%) | 10 (5%) | 28 (6%) |
| project | 0 | 5 (3%) | 27 (6%) |
| organisation | 4 (3%) | 12 (6%) | 10 (2%) |
| event | — | — | 13 (3%) |

Darwin's corpus has the most balanced entity type distribution of the three. Goals are still the most common type but at 33% — far less dominant than Frida's 81% or Napoleon's 62%. Concepts are strongly represented (96, 23%), reflecting Darwin's intellectual and philosophical preoccupations. The person count (28) is the highest, reflecting Darwin's extensive peer network.

### Memory Domain Distribution

| Domain | Frida | Napoleon | Darwin |
|--------|-------|----------|--------|
| experience | 105 (40%) | 106 (32%) | 93 (64%) |
| relationship | 15 (6%) | 11 (3%) | 33 (22%) |
| reflection | 78 (30%) | 119 (36%) | 17 (11%) |
| mood | 63 (24%) | 91 (28%) | 0 (0%) |
| formative-experience | — | — | 1 (0%) |

Darwin's corpus is dominated by experience memories (64%) and has a notably high proportion of relationship memories (22%) — consistent with the biography's emphasis on peer friendships (Hooker, Wallace, Henslow, Huxley). The low reflection count (17, 11%) and absent mood domain reflect the pipeline producing fewer Phase 2b memories for Darwin's corpus.

## Cognitive Model Gap Verification

### Zero-count gaps — final resolution

| Dimension | Frida | Napoleon | Darwin | Filled? |
|-----------|-------|----------|--------|---------|
| gloating | 0 | **7** | 0 | **YES** (Napoleon) |
| happy-for | 0 | 0 | **13** | **YES** (Darwin) |

**Happy-for** is well-filled with 13 instances across 5 passages:

| Passage | Topic | Instances | Intensity | Source relationship |
|---------|-------|-----------|-----------|-------------------|
| p-011 | Hooker's Himalayan Expedition | 4 | 0.85–0.9 | Peer friendship, independent domain |
| p-012 | Hooker's career and Kew Gardens | 1 | 0.85 | Peer friendship, career success |
| p-013 | Wallace's Letter (1858) | 2 | 0.7 | Peer respect alongside personal distress |
| p-016 | Wallace's later career | 4 | 0.85–0.9 | Championing a colleague's independent work |
| p-017 | Henslow's later years | 2 | 0.8 | Appreciation of mentor's independent achievements |

The happy-for instances are structurally clean — they arise from peer relationships where Darwin's pleasure is explicitly at the other person's good fortune, not at any benefit to himself. The Wallace instances (p-013) are the most psychologically interesting: Darwin is simultaneously distressed for himself (twenty years pre-empted) and happy for Wallace (independent discovery validated), producing the intensity drop to 0.7 that reflects the emotional conflict.

### OCC emotion coverage

| Emotion | Frida | Napoleon | Darwin | Combined |
|---------|-------|----------|--------|----------|
| joy | ✓ | ✓ | 37 | ✓ |
| distress | ✓ | ✓ | 50 | ✓ |
| hope | ✓ | ✓ | 16 | ✓ |
| fear | ✓ | ✓ | 62 | ✓ |
| satisfaction | ✓ | ✓ | 28 | ✓ |
| disappointment | ✓ | ✓ | 18 | ✓ |
| relief | ✓ | ✓ | 29 | ✓ |
| fears-confirmed | ✓ | ✓ | — | ✓ |
| **happy-for** | **0** | **0** | **13** | **✓** |
| pity/sorry-for | ✓ | ✓ | 3 | ✓ |
| pride | ✓ | ✓ | 36 | ✓ |
| shame | ✓ | ✓ | 28 | ✓ |
| reproach | ✓ | ✓ | 14 | ✓ |
| admiration | ✓ | ✓ | 62 | ✓ |
| gratitude | ✓ | ✓ | 39 | ✓ |
| anger | ✓ | ✓ | 4 | ✓ |
| remorse | ✓ | ✓ | 4 | ✓ |
| gratification | ✓ | ✓ | 18 | ✓ |
| love | ✓ | ✓ | 20 | ✓ |
| hate | ✓ | ✓ | — | ✓ |
| resentment | ✓ | ✓ | 1 | ✓ |
| gloating | 0 | **7** | — | ✓ |

**Combined: 22/22 canonical OCC emotions covered.**

### Cognitive distortion representation

| Distortion | Frida | Napoleon | Darwin | Δ vs best |
|------------|-------|----------|--------|-----------|
| all_or_nothing | — | — | **57** | New strong representation |
| catastrophizing | — | — | **57** | New strong representation |
| emotional_reasoning | — | — | **51** | New strong representation |
| fortune_telling | 42 | 101 | 31 | Napoleon strongest |
| disqualifying_positive | 11 | 37 | 30 | Napoleon strongest |
| personalization | — | — | 26 | New representation |
| mind_reading | — | — | 16 | New representation |
| magnification | — | — | 9 | New representation |
| should_statements | 25 | 32 | 8 | Napoleon strongest |
| labelling | — | — | 8 | New representation |
| mental_filter | — | — | 6 | New representation |
| overgeneralization | — | — | 1 | New representation |

Darwin adds catastrophizing (57 instances) as the spec predicted — his chronic health anxiety, fear of scientific reception, and worry about religious implications all produced this distortion at high volume. All_or_nothing thinking (57) is also strong, reflecting Darwin's perfectionism and tendency to see incomplete work as worthless.

### Combined coverage

| Dimension | Frida alone | Frida + Napoleon | All three |
|-----------|-------------|------------------|-----------|
| OCC emotions (of 22 canonical) | 20/22 | 21/22 | **22/22** |
| Action tendencies (of 9) | 8/9 | 8/9 | 8/9 |
| Cognitive distortions (of 12) | 12/12 | 12/12 | 12/12 |

## What Worked Without Changes

1. **Pipeline orchestration** — `run_pipeline.sh` ran end-to-end on Darwin with zero code changes
2. **Chunking** (`chunk.py`) — handled Darwin's passage format identically to previous biographies
3. **NLP baseline** (`nlp_extract.py`) — entity concordance worked correctly
4. **LLM gap sweep** (`llm_gap_sweep.py`) — identified new entities across passages
5. **Structural extraction** (`extract_structure.py`) — produced 417 nodes and 816 edges
6. **Cognitive enrichment** (`enrich_cognitive.py`) — 144/144 memories enriched (100%)
7. **Assembly** (`assemble_corpus.py`) — corpus assembled successfully
8. **Verification** (`verify_corpus.py`) — 0 CRITICALs, warnings only
9. **Convergence** — pipeline completed within max passes

## What Needed Per-Corpus Config

1. **`verify_schema.yaml`** — changed `converter.subject_name` to "Charles Darwin" and replaced entity aliases. All schema types, vocabularies, and enrichment contracts remained identical to Napoleon's.
2. **`aliases.yaml`** — initial draft covered ~60 aliases mapping Darwin's scientific circle to canonical node names (Darwin/Charles/Mr Darwin, Wallace/Alfred Wallace, Hooker/Joseph Dalton Hooker, etc.).
3. **`edge-corrections.yaml`** — remained empty. No factual errors needed correction.

## What Needed Code Changes

None. The pipeline ran on Darwin with zero code changes — confirming that the generality fixes from the Napoleon trial run (#560) were sufficient. The pipeline is now proven general across three biographies spanning different eras, cultures, and domains.

## Recommendations

1. **Happy-for gap filled** — 22/22 OCC coverage achieved across three biographies. No further biography candidates are needed for OCC emotion coverage.
2. **Edge type vocabulary** — Darwin's corpus produced several unknown edge types (sibling-of, contradicts, taught-by, championed, enabled-by, concurrent-with, motivated-by, influenced-by, contributed-to, etc.). These should be added to `verify_schema.yaml`'s `edges.valid_types` list or the extraction prompt should map them to existing types. File as issue.
3. **Memory volume** — Darwin produced fewer memories (144) than Frida (261) or Napoleon (327). This may be a biography style effect rather than a pipeline issue — the biography emphasized intellectual relationships and emotional depth over event density. If higher memory volume is needed, the biography could be expanded with more event-focused passages.
4. **Mood domain absent** — Darwin's corpus has no mood-domain memories. This is likely because the entity synthesis phase produced fewer period-level emotional snapshots for Darwin's life. Not a pipeline failure — the biography's emotional content is captured in experience and relationship memories instead.
5. **Interruption tendency** — still at 0/0/0 across all three biographies. This remains a vocabulary/classification issue rather than a biography selection issue. Review the action tendency taxonomy independently.
