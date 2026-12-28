# OQ2: Extraction Bet — Comparison Framework

**Date:** 2026-12-28 | **Issue:** #1443

## Existing data

All results are our own experiments: 20 per form, one draw, model named.

| Entry | Level | Briefed haiku | Briefed sonnet | Briefed opus | Emergent haiku | Emergent sonnet | Emergent opus |
|-------|-------|---------------|----------------|--------------|----------------|-----------------|---------------|
| GB-001 | 2 | 20/0 pass | 20/0 pass | 20/0 pass | 2/0 fail | 20/0 pass | 20/0 pass |
| GB-002 | 2 | 20/0 pass | 20/0 pass | 20/0 pass | 2/0 fail | 20/0 pass | 20/0 pass |
| GB-003 | 1 | 4/0 unclear | 18/0 pass | 20/0 pass | — | — | — |
| GB-004 | 1 | 20/0 pass | 20/0 pass | 20/0 pass | — | — | — |
| GB-005 | 3 | — | — | — | — | — | — |

**Briefed** = prose retrieval equivalent (hand-written golden brief, three sentences, no pipeline).
**Emergent** = graph path (engine's own prompt from stored drives, goals, personality).

## What is already known

1. **At levels 1–2, both paths hit ceiling on sonnet and opus.** No information about which path is better — both produce 20/0.
2. **On haiku, the graph path fails (2/0) where the brief passes (20/0).** The engine says things as numbers ("Affiliation: 1.0", "longest without contact 2 days") while the brief says them in words ("the quiet has started to weigh"). The gap is P1–P3.
3. **Adding the brief's three sentences to the engine's prompt passes (20/0, row P0).** The engine does not drown the information; it lacks it.

## What GB-005 adds

GB-005 is the first entry where both wants are present. The two forms differ in which want dominates:

- **Affiliation-dominant:** 2 days without contact, curiosity moderate → expect TALK
- **Curiosity-dominant:** company at every break, curiosity nagging → expect LEDGER

The engine already says the drive ordering in words (CuriosityPromptSection.appendDriveRank):
- `"Affiliation edges ahead, but curiosity is present."` (when affiliation > curiosity)
- `"Curiosity is the dominant pull right now."` (when curiosity > affiliation)

This is a stronger position than the engine was in for GB-001: at level 2 the engine had no sentence for how the character feels about the need. At level 3 the engine already has a sentence for which want is stronger.

## Gating prerequisites

| Cell | Gate | Status |
|------|------|--------|
| GB-005 briefed (haiku, sonnet) | Clean model route (TODO.md) + owner go-ahead | pending |
| GB-005 emergent (haiku, sonnet) | EnginePrompt histories for competing states + engine seeded from characters/ | not ready |
| GB-003/GB-004 emergent (all) | Engine seeded from characters/ | not ready |

## Expected outcomes

The briefed arm should pass on sonnet: the brief clearly states which want is stronger, and GB-001 and GB-003 both pass briefed on sonnet (one want at a time). Two wants together may be harder, but the brief gives the ordering explicitly.

On haiku: unclear. GB-003 (curiosity alone) was 4/0 (unclear), so competing wants may be beyond haiku.

The emergent arm is not yet runnable. When it is, the engine already says the ordering in words — a stronger starting position than for GB-001 (where the engine had no felt sentence for affiliation). If the emergent arm passes on sonnet, the graph demonstrates value: computing the priority ordering mechanically and saying it in words, where a brief-writer would have to reason about it.
