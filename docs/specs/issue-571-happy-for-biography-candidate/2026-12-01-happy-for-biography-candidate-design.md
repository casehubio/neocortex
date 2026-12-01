# Third Biography Candidate: Charles Darwin — Happy-For OCC Emotion Gap

**Issue:** casehubio/neocortex#571
**Parent:** Epic #551 (quality standard #2 — generality)
**Scale:** S | **Complexity:** Med

## Problem

21/22 canonical OCC emotions are covered across the Frida Kahlo and Napoleon Bonaparte corpora. Happy-for (vicarious joy — genuine pleasure at another person's good fortune) remains at zero instances in both. Napoleon's trial run (#560) confirmed this gap cannot be filled by selecting a biography with competitive or hierarchical relationships — Napoleon's attitude toward subordinates' successes was proprietary, not disinterested.

## Candidate: Charles Darwin (1809–1882)

### Why Darwin fills happy-for

Happy-for requires the subject to be pleased about an event that is desirable for someone else, where the subject did not cause it and does not benefit from it. This distinguishes it from pride (I taught them), gratitude (they helped me), admiration (their work is excellent), and satisfaction (my expectations were met).

Darwin's documented correspondence provides the structural profile that produces extractable happy-for:

1. **Peer friendships with independent domains.** Darwin's closest scientific friends (Wallace, Hooker, Henslow, Lyell) worked in adjacent but separate fields. Their successes did not reflect on Darwin's achievement and did not benefit him directly.

2. **The Wallace paradigm case.** In 1858, Wallace independently discovered natural selection — an event that was bad for Darwin (twenty years pre-empted) but good for Wallace. Darwin's letters explicitly separate distress-for-himself from pleasure-for-Wallace. This forced emotional separation makes extraction unambiguous: the LLM enrichment pipeline can classify the happy-for component without confusing it with admiration or gratitude.

3. **The Hooker correspondence.** Darwin's letters express genuine delight at Hooker's botanical discoveries, career appointments, and honours. These are not pride (Darwin didn't cause them), not gratitude (they didn't help Darwin), not admiration (the focus is on Hooker's good fortune, not on the quality of his work).

4. **15,000+ published letters with emotional candour.** Darwin's inner emotional life is the best-documented of any candidate. The extraction pipeline needs explicit inner states, not inferred emotions.

### Secondary value

| Dimension | Value added |
|-----------|------------|
| Cultural diversity | Victorian English science — third domain after Mexican art and French military |
| Emotional palette | Anxiety, self-doubt, grief (Annie's death), intellectual passion, domestic happiness |
| OCC strengthening | Likely strengthens interest (scientific curiosity) and pity (documented compassion) |
| Cognitive distortions | Adds catastrophizing (health anxiety), mental filter (focus on criticisms) |
| Risk of zero happy-for | Very low — primary sources contain explicit instances |

### Candidates considered and rejected

- **Florence Nightingale** — caretaker-to-patient relationships produce pride/satisfaction, not disinterested happy-for; domineering personality makes generous celebration unlikely; real risk of zero instances
- **Marie Curie** — joint discoveries with Pierre make emotional separation difficult; private letters largely destroyed
- **William James** — viable (generous temperament, brother Henry's separate literary domain), but Darwin is strictly better-documented with more unambiguous instances

## Biography Authoring Guidance

The biography.md (~6-7K words, ~20 passages) should cover Darwin's life chronologically with particular attention to passages that will produce happy-for extraction:

### Passages that should produce happy-for

| Passage topic | Happy-for source | Supporting evidence |
|---------------|-----------------|---------------------|
| Wallace's 1858 letter and the Linnean Society presentation | Darwin's pleasure at Wallace's independent discovery alongside his own distress | Letters to Lyell and Hooker, June-July 1858 |
| Hooker's Himalayan botanical expedition results | Darwin's delight at Hooker's discoveries | Correspondence 1847-1851 |
| Hooker's appointment as Director of Kew Gardens | Pleasure at a friend's career success | Letters 1865 |
| Wallace's later work on biogeography | Continued championing of Wallace's contributions | Correspondence 1860s-1870s |
| Henslow's botanical work in Suffolk | Appreciation of a mentor's independent achievements | Earlier correspondence |

### Passages for emotional breadth

| Life phase | Key emotions expected |
|-----------|----------------------|
| Childhood and Beagle voyage | Interest, hope, joy |
| Development of theory (1837-1858) | Fear (reception anxiety), interest, hope |
| Annie's death (1851) | Distress, grief, pity |
| Origin publication and reception (1859) | Fear, relief, pride, gratitude |
| Wallace encounter (1858) | **Happy-for**, distress, relief |
| Hooker friendship across decades | **Happy-for**, gratitude, love |
| Illness and reclusion | Fear, distress, determination |
| Later life and legacy | Satisfaction, relief, pride |

### Entity graph expectations

| Type | Expected count | Notes |
|------|---------------|-------|
| Person | 10-15 | Emma, Wallace, Hooker, Henslow, Lyell, Huxley, Annie, children, FitzRoy |
| Place | 5-10 | Down House, Beagle route, Cambridge, Edinburgh |
| Organisation | 3-5 | Royal Society, Linnean Society, universities |
| Goal | 15-25 | Theory development, health management, family, scientific standing |
| Concept | 5-10 | Natural selection, evolution, religious doubt |
| Project | 3-5 | Origin of Species, Beagle journal, barnacle monograph |

## Pipeline Execution Plan

No code changes expected (Napoleon trial run confirmed pipeline generality).

### Per-corpus configuration

Create `biographies/darwin/`:
- `biography.md` — ~6-7K word narrative from published biographies and letter collections
- `aliases.yaml` — entity name variants (Charles Darwin / Darwin / Charles, etc.)
- `verify_schema.yaml` — subject name "Charles Darwin", entity aliases
- `edge-corrections.yaml` — initially empty, populated after first run if needed

### Execution steps

1. Write `biography.md` from published sources (primary: Darwin Correspondence Project, Desmond & Moore biography, Browne biography)
2. Create per-corpus config files
3. Run full pipeline: `run_pipeline.sh --schema biographies/darwin/verify_schema.yaml`
4. Review enriched corpus for happy-for instances
5. If happy-for count > 0: success — document findings alongside napoleon-trial-findings.md
6. If happy-for count = 0: investigate whether the biography passages are insufficiently explicit about Darwin's inner responses to others' fortunes, and revise

### Success criteria

- At least 3 happy-for instances extracted (conservative estimate based on 5 candidate passages)
- Combined OCC coverage reaches 22/22 across three biographies
- Zero code changes to pipeline scripts
- Pipeline runs end-to-end without manual intervention beyond aliases.yaml refinement

## References

- napoleon-trial-findings.md — gap identification and Napoleon's failure to fill happy-for
- EmotionType.java:14 — HAPPY_FOR enum definition in fortunes-of-others group
- EmotionMapper.java — SEC→OCC mapping rules (happy-for not yet mapped in runtime)
- AlmaPadTable.java:34 — happy-for PAD projection (0.4, 0.2, 0.2)
- EmotionReinforcementMapper.java:76 — happy-for CAPS reinforcement (BAS activation)
- casehubio/neocortex#560 — Napoleon trial run confirming happy-for gap persists
- casehubio/neocortex#551 — parent epic (quality standard #2 generality)
- OCC theory: Ortony, Clore & Collins (1988) — fortunes-of-others emotion taxonomy
