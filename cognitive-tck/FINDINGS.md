# Findings

What has been shown and can be built on. The counterpart of `DEAD-ENDS.md`. All are our own experiments, on `claude-haiku-5-5` unless a line names other models: they show what this model does, not how people differ. Numbers
and predictions are in the protocol sections given; ids are rows of `../docs/research/proof-matrix.yaml`. Add a line when a row
ends as shown.

## Read these with four cautions (added 2026-12-22)

Nothing below is withdrawn. Each line stands as recorded. This is what is now known about how the runs were made.

- **What the model was sent is not fully known.** The kit reached the model through the Claude Code command
  line, which adds text of its own to every call: about 1,300 tokens in stored calls of late November and early
  December, 71,894 in one call made on 2026-12-22. For the runs below the amount was not recorded. A difference
  between two forms sent the same way is still due to the form. Whether a line would hold with the prompt alone
  is not known (`NOTES.md`, 2026-12-22; `TODO.md`, Q22).
- **The emergent runs had a keyword classifier in the path.** The kit's own assembly of the engine wires it; the
  engine's factory does not. The directive prefaces were also switched on. Those runs show the engine as the kit
  assembled it.
- **The first emergent runs may have been sent a damaged prompt.** A JVM with no UTF-8 locale replaces
  characters that are not ASCII in a command-line argument (`TODO.md`, under Next).
- **Two cells at their ceiling are no comparison.** Where the brief and the engine's prompt both give 20 against
  0, the 0.00 in the generated table does not show that the engine has nothing left to supply.

## Across three models (protocol 48.4)

- **The engine's own prompt, with no briefing, gets the behaviour on the two larger models.** W turns to mara 20
  of 20 when company is unmet and 0 of 20 when met, on sonnet and on opus; haiku 2 of 20 (rows B3, P4). One
  situation, one occasion, a character primed by scripted steps.
- **The models part at the small one.** Briefed, on the bare want of GB-003: haiku 4, sonnet 18, opus 20.
  Emergent: haiku 2, sonnet 20, opus 20. Sonnet and opus do not differ on any of the four entries; all their
  cells are at the ceiling.
- **So what the small model lacks, a brief can supply (except GB-003), and the larger models do not need.**

## About the model, briefed

- **Three plain sentences are enough.** Who the other person is to the character, what has happened lately, and
  how the character feels about it: W turns to mara 20 of 20 when company is unmet and 0 of 20 when met (GB-002,
  47.4). The longer first brief does the same (GB-001, 46.4), and every form with one part removed still gets
  10 of 10 (46.6).
- **A promised job is done.** 20 against 0 (GB-004, 47.4).
- **A bare want with nothing in the way is put off.** Told W wants to know what is in the ledger, the model has W
  open it 4 of 20; in 16 W looks at it and waits (GB-003, 47.4; row T1, unclear). The briefs that pass all say
  what waiting costs the character. On the two larger models the same brief passes (18 and 20), so this was a limit of the small model.

## About the engine's prompt

- **It lacks things; it does not drown them.** The engine's own prompt gets 0 against 0 (row B2, 40.5); the same
  prompt with the three sentences added gets 20 against 0 (row P0, 47.4). So the work is to have the engine say
  those three things from what it holds, not to cut the prompt down.
- **The stored need does decide a one-word choice of act** when a known person is at hand, in two scenes (rows
  A1, A2), and stored curiosity raises the curious act (row A3).
- **Given the act, the passage carries it out** (row B1). Choice first, prose second, works.
- **What a goal is about comes from memory, not from the printed level** (row C1).

## About what the engine holds (read from the code, no calls)

- **All but two things the four briefs say have a place in the engine** (constructs audit, 2026-12-21; each
  entry's `constructs:`). The two with none: a promise made to other people, and an act put off until its
  occasion (rows N1, N2).
- **Who a person is to the character is held, and is said in words only for a person present at the tick**
  (`EngineHoldsTest`). The scripted history of GB-001 never has mara present after the first exchange.
- **A felt sentence comes from a model reading the situation** (the appraisal seam), or not at all: the need for
  company is otherwise a number and a stock goal line.
- **A goal that is finished is not printed**; an unfinished one is a goal line with nothing of its time
  (`EngineHoldsTest`, row P5).

## About mechanical selection

- **The engine's own goal priorities order the wants the right way**: company above curiosity when unmet, below
  when met (row E2, 44.6, scripted).
- **A rule over those priorities picks talk when unmet and the curious act when met, and does not pick one act
  for ever** over eight occasions (rows E3, E4, 44.6, scripted). It works only on values already produced; where
  the value is wrong (any exchange counts as company had in full; nothing lowers curiosity) it repeats (row E6).

## Lessons that follow

1. The stored state acts on which act is chosen, not on what the prose contains. Content comes from memory.
2. Ask what the character does before asking for prose.
3. A need shows most clearly when it competes with another want.
4. A need for company is about people on record.
5. State said in words works better than bare numbers.
6. A question about a character is put to a model with that character's state in front of it, after the event,
   about one thing, in plain words.
7. A brief that passes says what waiting costs the character.
