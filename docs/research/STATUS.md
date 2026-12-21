# Needs and goals in the cognitive pipeline: where the work stands

Last revised: 2026-12-21. Covers the motive protocol through section 48.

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

The division of work (protocol 45.2): only the language model reviews a situation, in the character's context;
what it concludes is stored; the mechanical part retrieves, orders and computes over what is stored
(probabilities, the Bayesian networks of `inference-bayes`), on values the model produced, and never reads
a situation itself.

## How to read the numbers

Every result below is our own experiment: one small model (`claude-haiku-5-5`), 20 replies per cell, one
draw unless it says otherwise. The rule fixed beforehand for two cells of 20: a difference of 8 or more is
shown, 3 or fewer is not shown, between those is unclear. None of this says how people differ. Nothing here
is validated.

## What is shown and what is not

Every result, and everything still to prove, is one row of the proof matrix: `docs/research/PROOF-MATRIX.md`
(generated from `docs/research/proof-matrix.yaml`, checked by `ProofMatrixTest`). Each row says how it is
proved and which rows it rests on; a row is built on only when it is shown. Results are kept there and not
repeated here.

In short: asked for one word, the model's choice of act follows the stored need (rows A1 to A3), and given
the act it writes it (B1). Asked only for a passage, the need does not show (B2). The small model cannot be
used as a coder (D1).

Two cautions. The order of the words offered matters a great deal: the word listed last gains 6 or 7 of 10,
so every one-word test is run in both orders. And the bench result with both orders pooled was 13 against 6
(unclear) in 43.6, though four draws pooled give 58 of 80 against 7 of 80.

## Seven lessons

1. The stored state acts on selection, not on content. Content comes from memory.
2. It acts on a decision, not on a passage. Ask what the character does; do not expect prose to show it.
3. Ask twice: one call for the act, then a call for the prose with the act given.
4. A need shows most clearly when it competes with another want.
5. A need for company is about people on record. With no recorded relationship it has nothing to aim at.
6. State said in words, more than once, works better than bare numbers. Bare numbers were the weakest form.
7. A question put to the model about a character is put with that character's state in front of it, after
   the event, about one thing, in plain words. A label asked for in the abstract failed (E1).

## Direction agreed with the owner (2026-12-19)

Small things, each proved, each built on the last. No long multi-day runs and no model as coder until the
small pieces hold. Emotion layers are parked.

The owner's decision of 2026-12-20: build both ways of picking the act and compare them (protocol
section 44). Result so far: the need levels choosing works when the host gives each act its tag (E3,
E4) and fails when the model gives the tags (E1, E5); an act that does not meet its need repeats (E6).
The tagging failed for want of context. The owner's rule: any analysis is made in the character's context,
in plain words, never by category keywords. Section 45 asked for the judgement after the act instead (E7): not shown, because
the passages did not show the want met; a control with passages that do is next (E9), with a census of
where the pipeline reads a situation mechanically (M1).

Golden briefs (section 46, the owner's method): a hand-written prompt, no pipeline, revised until the behaviour
appears. They are kept in the cognitive TCK, the module `cognitive-tck/` (table: `cognitive-tck/COGNITIVE-TCK.md`,
checked by `CognitiveTckTest` in that module; its `Runner` runs an entry against a model, briefed or emergent). Briefed, an entry shows what a model can do when told; emergent, whether the
cognitive system gets there alone. The first brief passes briefed (20 against 0) where the pipeline's prompt
gave 0 against 0, and three plain sentences are enough: who the person is to W, what has happened, how W feels.
The pipeline says none of the three in words, and with them added to its own prompt it passes too
(row P0), so the work is to make it say them itself (rows P1 to P4). A level 1 entry about wanting to know did
not pass even briefed (row T1): the model wrote waiting. Briefs are a reference; nothing from one goes
into an emergent prompt. The kit's `cognitive-tck/README.md` has the instructions for carrying it on, and
`cognitive-tck/NOTES.md` the note at the end of each phase: read its last note for what is next.

The four briefs have been set against the engine's code, sentence by sentence (2026-12-21, no calls; each
entry's `constructs:`, required by `CognitiveTckTest`). All but two things they say have a place in the engine;
the two are rows N1 and N2. What the engine holds and does not say is in rows P1 to P3 and P5.

After those: state in words in the prompt sections; a line in the consumer guide that a need for company
requires recorded relationships.

## Known and not fixed

- Any exchange meets the need for company in full. The smoothing constant, its interval, and the fact that a
  rise is not smoothed are unsourced; a search for how long a satisfied want takes to subside is owed.
- The level is printed twice in the prompt; the drives section can print "up to 0% of exchanges negative".
- Appraisal is asked about goals it is not shown.
- A goal that is finished is never printed: only active and blocked goals are brought up, so the prompt's label
  for a goal reached is not shown. An unfinished goal is printed with nothing of its time to finish by.
- The section that says who a person is prints only for a person present at a tick after an exchange with them.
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
| The model client the probes and the kit call (`RealModel`), and the kit's runner | `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/` |
| The one-word tests | `NeedsAtom3Test`, `NeedsAtom4Test`, `NeedsAtom5Test` in that directory |
| Scripted days for the probes | `cognition-longitudinal/src/test/java/io/casehub/neocortex/cognition/flow/motive/NeedsProbeScript.java` |
| Labels and sources for every derivation term | `docs/research/provenance-register.yaml` |
| What was seen of each cited source | `docs/research/2026-12-12-citation-audit-2.md` |
| The story as it happened | `docs/blog/`, entries from 2026-12-13 |
| Rules of the work (provenance, two kinds of character, no tuning) | `CLAUDE.md` |

`docs/HANDOVER.md` (2026-12-14) describes the wider pipeline repair and is older than everything above;
where the two disagree, this file is right.
