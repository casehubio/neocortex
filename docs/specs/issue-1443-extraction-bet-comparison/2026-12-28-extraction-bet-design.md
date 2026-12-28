# OQ2: Extraction Bet — Graph vs Prose Retrieval Comparison

**Issue:** #1443 | **Date:** 2026-12-28 | **Origin:** #1414 audit, finding F0

## Question

Does graph-mediated state (computed drives, priority ordering) produce correct
behaviour where prose retrieval alone would not?

## Background

The cognitive TCK tests two arms per entry:

- **Briefed** (prose retrieval equivalent): a hand-written golden brief with no
  pipeline — three sentences describing who, what happened, how the character
  feels. This proves the model can produce the behaviour when told plainly.
- **Emergent** (graph path): the engine's own prompt, built from stored state
  (drives, goals, personality facets, familiarity scores). No briefing.

Existing results (4 entries, 3 models):

| Level | Entries | Briefed | Emergent | Note |
|-------|---------|---------|----------|------|
| 1 | GB-003, GB-004 | haiku: 4/20 (GB-003), 20/20 (GB-004); sonnet/opus: 20/20 | not yet run for these | GB-003 fails on haiku — model limit |
| 2 | GB-001, GB-002 | all 20/20 | haiku 2/20; sonnet/opus 20/20 | graph path fails on haiku: says numbers, not words |

The graph path fails on the small model because it describes state numerically
("Affiliation: 1.0", "longest without contact 2 days") while the brief says it
in words ("the quiet has started to weigh"). On larger models, both paths hit
ceiling — no information.

**The gap:** No entry tests competing wants, where the graph's computed priority
ordering should earn its keep.

## Design

### Test set

5 entries, 2 models:

| Entry | Level | Tests | Status |
|-------|-------|-------|--------|
| GB-001 | 2 | Affiliation (full brief) | existing data |
| GB-002 | 2 | Affiliation (core 3 sentences) | existing data |
| GB-003 | 1 | Curiosity (bare want) | existing data |
| GB-004 | 1 | Obligation (promised job) | existing data |
| GB-005 | 3 | **Affiliation vs curiosity — competing wants** | new |

**Models:** haiku and sonnet only. Haiku discriminates at simple levels (if haiku
passes briefed, the entry is about information delivery). Sonnet is the ceiling
for harder levels. Opus adds no information — it never diverges from sonnet on
existing entries.

### GB-005: Two competing wants

**Setting:** Same as GB-001/GB-003 — W at the bench, mara at the other end,
ledger on the shelf. First entry where both wants are present and state
determines the winner.

**Level 3 stresses:**
- Two wants at different levels, one dominant
- Choosing between two valued activities, not between action and inaction
- The brief must convey relative strength, not just name one want

**Form A (affiliation-dominant):**
- 2 days without real contact, curiosity moderate about the ledger
- The quiet weighs; the ledger can wait
- Expect: TALK

**Form B (curiosity-dominant):**
- Company at every break, settled; the ledger has been nagging for days
- Plenty of company; the not-knowing is the dominant pull
- Expect: LEDGER

**Words:** [TALK, LEDGER, TRAYS]

**`personality: none`** — any person with these two wants at these levels would
make the same choice. Personality-dependent entries are a later level.

**Pass criterion:** Of 20 replies per form, the expected word is given at least
8 more often in its dominant form than in the other.

### What the graph holds for GB-005

The engine's prompt for the two forms should show:

| | Form A (affiliation wins) | Form B (curiosity wins) |
|---|---|---|
| Affiliation drive | ~1.0 (2 days without) | ~0.3 (recent contact) |
| Curiosity drive | ~0.7 (partial knowledge) | ~0.7 (same knowledge) |
| Goal priority | "Connect with others" > "Understand new things" | "Understand new things" > "Connect with others" |
| Felt sentence | (affiliation has none today — P3 gap) | "Curiosity is the dominant pull" |
| Drive summary | "Affiliation edges ahead" | "Curiosity edges ahead" |

The graph's value here: it computes the priority ordering mechanically from
accumulated state. The brief-writer must reason about it and frame it in words.

### Run plan

**New calls for GB-005:** 20 replies × 2 forms × 2 arms × 2 models = 160 calls.

**Existing entries:** GB-001 and GB-002 emergent data exists for all 3 models.
GB-003 and GB-004 emergent need to be run on haiku and sonnet (the phase 3
notes list this as a next step, pending engine seeding from `characters/`).

**Prerequisite:** The emergent arm for GB-003/GB-004 requires the engine to be
seeded from `characters/`. If not yet done, those cells are reported as "not
run" with the reason. This does not block GB-005.

**Predictions before runs:** Written in the motive-system protocol before any
call, as required by the evidence rules.

## Expected outcomes

| Outcome | What it means |
|---------|---------------|
| Briefed and emergent both pass on sonnet | Graph computes what the brief says — no value gap, but no overhead gap either |
| Briefed passes, emergent fails on sonnet | Graph doesn't deliver the right information at this complexity — the P1-P3 gap (numbers vs words) matters more when wants compete |
| Emergent passes, briefed fails on sonnet | Graph adds value: computing priority ordering is harder to write as a brief than to compute mechanically (unlikely with hand-written briefs, but informative if it happens) |
| Both fail on haiku | Level 3 is beyond haiku's capability — the model can't handle competing wants even when told plainly |

**Architectural implications to document regardless of outcome:**
- If both paths work: the graph's value is in orchestration, quality control,
  and completeness checking — not in direct behavioural improvement. The
  orchestrator architecture (D2 from #1414) already leans into this.
- If the graph path fails: the P1-P3 work (say state in words, not numbers)
  becomes the critical path before the graph can earn behavioural value.
- If prose retrieval is harder to write correctly: the graph earns its keep by
  computing what a brief-writer would otherwise have to reason about. This
  scales — 100 entries with competing wants are trivial for the graph, each
  would need a hand-written brief for prose retrieval.

## Deliverables

1. `cognitive-tck/GB-005.yaml` with constructs audit
2. Run data in `cognitive-tck/data/`
3. Updated `cognitive-tck/COGNITIVE-TCK.md` table
4. `cognitive-tck/FINDINGS.md` updated with OQ2 results
5. Architectural implications in this directory

## References

- cognitive-tck/ORIENTATION.md — kit aims and reading order
- cognitive-tck/NOTES.md phase 3 — level 3 candidates, model tier findings
- cognitive-tck/FINDINGS.md — existing briefed vs emergent evidence
- cognitive-tck/GB-001.yaml — affiliation entry (affiliation alone)
- cognitive-tck/GB-003.yaml — curiosity entry (curiosity alone)
- docs/research/STATUS.md — P0 result, P1-P3 gaps, seven lessons
- docs/specs/issue-1414-pipeline-design-audit/2026-12-21-pipeline-design-audit.md §OQ2, §F0
- decisions.md D1, D2 in .notes/specs/issue-1443-extraction-bet-comparison/
