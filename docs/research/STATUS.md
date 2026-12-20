# Needs and goals in the cognitive pipeline: where the work stands

Last revised: 2026-12-19. Covers the motive protocol through section 43.

**This file is replaced, not added to.** When a result changes what is below, rewrite the part it changes
and move the date. It holds no history: the history is in the protocol and the diary. It may not grow past
150 lines. `ResearchStatusTest` fails the build when this file names a path or a protocol section that does
not exist, when the protocol has a section newer than the one named in the line above, or when the file is
too long. So a new protocol section cannot be merged without this file being looked at again.

A new session on issue #1255 starts here, then reads only what this file points to.
The work is paused; issue #1411 (casehubio/neocortex) is the reminder to return to it and carries the same next steps.

## What the work is for

Characters whose behaviour comes from their own state and memory, with no briefing and no script. The first
target is narrow: a need (company, curiosity) that rises and is met, and a goal chosen because of it. The
known obstacle is that a language model is content to repeat itself and never tires of waiting.

The owner's working model (protocol section 39): memories are the context for choosing a goal; needs and
emotions are the constraints on the choice. The stored values (drives, goal priorities, the graph) are a
working model the language model writes as it goes, so that a later decision reads a few lines and not the
whole history. If the stored values do not move behaviour, the fault is in the model of them, in what is
retrieved, or in how the prompt tells the language model to use them.

## How to read the numbers

Every result below is our own experiment: one small model (`claude-haiku-5-5`), 20 replies per cell, one
draw unless it says otherwise. The rule fixed beforehand for two cells of 20: a difference of 8 or more is
shown, 3 or fewer is not shown, between those is unclear. None of this says how people differ. Nothing here
is validated.

## What is shown

| Finding | Numbers | Protocol |
|---|---|---|
| Asked for one word (what the character does next), the stored need for company decides it | TALK 17 of 20 when unmet, 0 of 20 when met; repeated: 11 against 1, and 17 against 0 with the words in the other order | 41.5, 42.5 |
| Given the act, the written passage carries it out | 20 of 20 | 43.6 |
| Stored curiosity moves the one-word choice | LEDGER 12 against 0; in an earlier scene 11 against 3, and 0 with no stored state | 43.6, 39.6 |
| The same holds in a second scene | kitchen: TALK 10 against 2, LETTERS 10 against 0 | 43.6 |
| What a formed goal is about comes from memory, not from the printed level | 9 against 10, and 10 against 10 | 34.2, 36.9 |

## What is not shown, or failed

| Finding | Numbers | Protocol |
|---|---|---|
| Asked for a passage and nothing else, the need does not show in it | TALK 0 of 40 with the person at the same bench | 40.5 |
| No single printed line carries the effect (sentence, numbers, order of goals, attention line) | 6, 4, 4, 6 against reference cells of 3 and 11 | 40.5 |
| A need for company does not send the character to find someone it has no record of | YARD 1 of 100; unknown others at the bench: TALK 2 against 0 | 39.6, 43.6 |
| Low curiosity does not lower the choice of the curious act | 14 against 11 | 43.6 |
| Choice and passage in one reply | 6 against 0, unclear | 42.5 |
| The small model as a yes/no coder of passages | agreement with a blind reading 10, 10, 18, 19, 10 and 14 of 20; the bar was 17 | 36.9, 37.5, 38.1 |
| The repetition and patience stages | not readable: two questions to the coder were badly worded (our fault) | 35, 36.9 |

Two cautions. The order of the words offered matters a great deal: the word listed last gains 6 or 7 of 10,
so every one-word test is run in both orders. And the bench result with both orders pooled was 13 against 6
(unclear) in 43.6, though four draws pooled give 58 of 80 against 7 of 80.

## Six lessons

1. The stored state acts on selection, not on content. Content comes from memory.
2. It acts on a decision, not on a passage. Ask what the character does; do not expect prose to show it.
3. Ask twice: one call for the act, then a call for the prose with the act given.
4. A need shows most clearly when it competes with another want.
5. A need for company is about people on record. With no recorded relationship it has nothing to aim at.
6. State said in words, more than once, works better than bare numbers. Bare numbers were the weakest form.

## Direction agreed with the owner (2026-12-19)

Small things, each proved, each built on the last. No long multi-day runs and no model as coder until the
small pieces hold. Emotion layers are parked.

Next steps, none started. Each real-model run needs the owner's go-ahead with the call count stated, and its
predictions committed before it runs.

1. **An explicit act-selection step, then the prose.** Open decision for the owner before any design: the
   model answers with one word, or the model only tags which need each candidate act serves and the need
   levels choose mechanically. The second can be tested in the scripted pipeline with no model calls.
2. **Repetition as a decision.** Does a character that has said a thing twice choose a different act? About
   80 calls, both word orders. This is the first small test of the obstacle the work exists for.
3. **The passage form with a larger model.** Is "the need does not show in a passage" a limit of the small
   model? About 100 calls.

After those: state in words in the prompt sections; a line in the consumer guide that a need for company
requires recorded relationships.

## Known and not fixed

- Any exchange meets the need for company in full. The smoothing constant, its interval, and the fact that a
  rise is not smoothed are unsourced; a search for how long a satisfied want takes to subside is owed.
- The level is printed twice in the prompt; the drives section can print "up to 0% of exchanges negative".
- Appraisal is asked about goals it is not shown.
- `EmergentGoalPromptSection` formats numbers without a fixed locale.
- The seeder can repeat one sentence up to seven times in a new character's memories.
- Stored values are not marked as written by the model or computed by a formula, and there is no rule for
  which wins when they disagree.
- The guides do not mention `smoothingInterval`.

## Where things are

| What | Where |
|---|---|
| Protocol, predictions and results, in order | `docs/research/2026-12-13-motive-system-protocol.md` |
| Every reply from every run | `docs/research/data/` |
| Probe code (test scope; real-model runs are gated by `-Drealmodel=true`) | `cognition-longitudinal/src/test/java/io/casehub/neocortex/cognition/longitudinal/realmodel/` |
| The one-word tests | `NeedsAtom3Test`, `NeedsAtom4Test`, `NeedsAtom5Test` in that directory |
| Scripted days for the probes | `cognition-longitudinal/src/test/java/io/casehub/neocortex/cognition/flow/motive/NeedsProbeScript.java` |
| Labels and sources for every derivation term | `docs/research/provenance-register.yaml` |
| What was seen of each cited source | `docs/research/2026-12-12-citation-audit-2.md` |
| The story as it happened | `docs/blog/`, entries from 2026-12-13 |
| Rules of the work (provenance, two kinds of character, no tuning) | `CLAUDE.md` |

`docs/HANDOVER.md` (2026-12-14) describes the wider pipeline repair and is older than everything above;
where the two disagree, this file is right.
