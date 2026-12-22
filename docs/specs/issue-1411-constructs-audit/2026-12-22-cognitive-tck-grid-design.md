# The cognitive TCK as a grid: one moment at a time, built from the smallest cell up

**Issue:** casehubio/neocortex#1411
**Date:** 2026-12-22
**Status:** design for review. Nothing here is built. No model was called to write it.

## 1. Problem

The kit has four entries, GB-001 to GB-004. Each is a hand-written prompt in two forms that ends in an
unprompted act, and each holds several things at once (the constructs audit found 34 items across the four,
13 in GB-001). Four things follow.

1. **A failure cannot be read.** When the engine's arm fails an entry, nothing says which step broke.
2. **Half the path has never been run.** In the engine's arm the step that reads a situation is a stand-in
   that answers every situation the same way (`ScriptedSeams.APPRAISAL`, relevance 0.1, below the 0.2 at which
   anything is felt), the engine is never shown the moment, and no remembered event carries a feeling. So only
   "psyche to response" has been run, with the psyche set by script. "Situation to psyche" has not.
3. **There is no denominator.** Four scenes were chosen by hand. Nothing says how many cases exist or how
   these were picked.
4. **The simple unit was lost.** The earlier demo had single-moment targets written by hand (one character,
   one moment, the inner state that moment should produce). They were checked by a model judge, which this
   project has since ruled out, and they were dropped with their scoring. Their cast cannot be reused: the
   characters were known to the model, and a known character overpowered the state it was given.

## 2. What is tested

The engine's claim is that a response follows from three things: who the character is, what has happened to
it, and what is happening now. Every test holds two fixed and flips the third: **the moment**, **the past**
(which includes what the character knows), or **the make-up**.

Six links carry those three into a response.

| Link | Done by | Fails as |
|---|---|---|
| 1. Read the moment | a model, at the appraisal step | misread; not shown what it needs |
| 2. Update the psyche | the engine | wrong feeling, wrong size, wrong wants |
| 3. Keep it over time | the engine | gone too soon; never fades |
| 4. Bring the relevant past forward | the engine | nothing recalled; the wrong thing recalled |
| 5. Say it in the prompt | the engine | not said; said as a number; buried |
| 6. Respond | a model | ignores it; answers as anyone would |

## 3. The golden brief

One moment, written by hand before any run, in three parts.

- **The brief.** What the model would ideally be told: who the character is, the past that matters, the
  moment, how the character feels. This is the target for links 1 to 5.
- **The psyche.** What should be held after the moment, as directions and never as sizes: "upset, not afraid
  and not angry"; "mood lower"; "trusts her less". This is the target for links 2 to 4.
- **The response.** The question asked, the few fixed words one of which ends the reply, and which word each
  form should give.

Every golden carries a **basis**, using the provenance register's labels: published model, published finding,
first principles, own experiment, contested, unsourced. A golden nobody can source is `unsourced` and can be
run; a paper cannot lean on it until people have answered the same item.

## 4. Arms and checks

Each cell goes through the same sequence, cheapest first.

| | What runs | Calls | Links |
|---|---|---|---|
| **B** Psyche by hand | The engine is primed with the past and shown the moment; the reading of the moment is supplied by hand; the internal values are set against the golden psyche | 0 | 2, 3, 4 |
| **C** Prompt against brief | The engine's prompt set against the brief, sentence by sentence, as the constructs audit did | 0 | 5 |
| **A** Pure brief | The brief to the model; no engine | 40 | 6 |
| **P** Plain history | The same past as raw text and the moment, to the model; no psyche | 40 | none of the engine's |
| **D** Engine prompt | As B, then the engine's prompt to the model | 40 | 5, 6 |
| **E** Whole | As D, with the model also reading the moment at the appraisal step | 80 | all |

Calls are for 20 replies a form on one model in one word order. A, P and D asked in both word orders double.
No arm is run without the owner's go-ahead, asked once a run with the number of calls stated.

At every arm the reply's prose is kept, and for B, D and E the internal values are kept beside it: the
feelings and their strengths, mood, the level of each want, what was recalled, what is anticipated, how the
other person is held, and the prompt.

**Reading an outcome.**

| Outcome | It means |
|---|---|
| A fails | The question, the words or the model cannot show this. The cell is not usable at that model. |
| B fails | The engine's update, keeping or recall is not what the golden says. No call is needed to know it. |
| C fails | The engine holds it and does not say it, or says it as a number. |
| D fails, B and C hold | The model does not follow the engine's words. |
| E fails, D holds | The reading step, or what that step is shown. |
| P does as well as D | On this cell the engine adds nothing over the raw past. |

**Priming.** The engine is given what happened and how it felt then ("the boat went over; I was under a long
time", with its feeling), never what it means ("W is terrified of boats"). The second sentence is brief.

## 5. The grid

| Axis | Values | Source |
|---|---|---|
| Cognitive model | Appraisal, mood, the CAPS network, regulation and coping, dissonance, situational personality, theory of mind, memory and knowledge, curiosity and recurring thought, goals | `2026-11-28-cognitive-model-rationale.md`, sections 2 to 11 |
| Behaviour | Each thing a model is meant to do | The rationale's own statements; `provenance-register.yaml` |
| What flips | The moment; the past; the make-up | Section 2 above |
| How many at once | One; two that agree; two that conflict; many over time | |
| What is asked | A feeling; a choice; an unprompted act; what changes after it | |
| Setting and cast | Seed house; everyday settings; the game house | Section 7 |
| Arm | B, C, A, P, D, E | Section 4 |
| Model | haiku, sonnet, opus | `cognitive-tck/roles.yaml` |

A scene is one sample of a cell. The grid is far larger than can be run, so it is sampled, and the rule is
stated before sampling: every behaviour of an open tier, in the pair that flips it, at "one thing held" and "a
feeling asked", in two settings.

### 5.1 The first tier, listed from the rationale

Read 2026-12-22 from sections 2.2 to 2.5, 2.7 and 3 of the rationale. "Basis" is the rationale's own label
where it gives one (2.3, 2.4, 2.5, 2.7, 3); for the rows from the table in 2.2, which has no single label, it
is the published model that table names for the row. The rationale says every threshold and size is a design
choice.

| Behaviour, as the rationale states it | The flip that tests it | Basis |
|---|---|---|
| A conducive event gives joy; an obstructive one distress | Good or bad outcome | published model |
| Obstructive, low control, still to come gives fear; already happened gives distress | Coming or over | published model; the still-to-come check is from our own first real-model run |
| Obstructive, controllable, someone caused it gives anger; nobody caused it gives distress | Someone or no one did it | published model |
| Clearly conducive, standards met, self-caused gives pride; other-caused gives gratitude or admiration | I did it or another did | published model |
| Own standards violated gives remorse when controllable, shame when not | Could have done otherwise or could not | published model |
| Another's violation of a norm gives reproach | They broke a rule or kept it | published model |
| Novel and not obstructive gives interest; novel, desirable and ahead gives hope | New or usual | published model |
| A fear met by a good outcome gives relief, by a bad one fears confirmed; a hope gives satisfaction or disappointment | What was held before the news | published model |
| The same stimulus again draws a weaker response and recovers when withheld | First time or thirtieth | published finding; the recovery half-life is unsourced |
| A dated event is dreaded or hoped for now, more strongly as it nears, and settles on news of it | Tomorrow or yesterday | published findings |
| What an appraisal leaves fades (ten-minute half-life); below 0.05 it is not felt | At once or later | published model for emotion as the short state and mood the longer one; the half-life and the floor are design choices |
| An appraised emotion moves mood once; mood decays toward its baseline; a lasting condition shifts where mood settles | At once, an hour on, next morning | published model; the decay rate is a design choice |

Found in the code this session, for cells whose result today is expected to be "no place": the emotion type
has gloating, gratification, pity, happy-for, resentment, love and hate, and `EmotionMapper` produces none of
them (it produces 15 of the 23 types; fears-confirmed comes from `ProspectEmotions`). For gloating and
gratification no producer was found in `cognition`, `cognition-api` or `cognitive-api`. The other five were
not searched for beyond the mapper.

### 5.2 The other models

Listed by the rationale's sections. Each is enumerated the same way when its tier opens, not before.

- **The CAPS network** (4): settling, competition, attractor strength, learning, disposition.
- **Regulation and coping** (5): when regulation happens, choosing a strategy, coping, effects, who regulates.
- **Dissonance** (6), **situational personality** (7), **theory of mind** (8).
- **Memory and knowledge** (9): forgetting, confidence decay, graduation of experience into belief, reflection
  and temporal focus, strategy learning, superseding, retiring.
- **Curiosity and recurring thought** (10): curiosity, recurring thought, affiliation, trust, acquaintance and
  familiarity.
- **Goals** (11). **Personality** acts across these (2.6, 2.8, 2.10, 2.12, 5.5).

## 6. The order of building

1. **Start at the smallest cell:** one model, one behaviour, one thing held, a feeling asked.
2. **Turn one axis at a time.** A cell opens only when the cells it is built from hold, or their failure is
   recorded and does not bear on it.
3. **Predict each composite from its parts** before it is run. Whether parts compose as the model says is a
   result of its own.
4. **When a golden and a design value disagree, nothing is tuned.** The term goes through the provenance
   process in `CLAUDE.md`: name the human measure, read the sources, write the predictions, test the
   candidates in the scripted pipeline, and only then a real-model run.

Tiers, in the order their parts depend on each other:

| Tier | Adds | Models stressed |
|---|---|---|
| 1 | A feeling from an event | Appraisal, mood |
| 2 | Time | What an appraisal leaves, mood decay, habituation, anticipation, prospect emotions |
| 3 | The past | Memory, recall into the moment, experience into belief, strategy learning |
| 4 | Wants | Curiosity, affiliation, goals; two wants in conflict; a want against a fear |
| 5 | One other person | Acquaintance, familiarity, trust, theory of mind |
| 6 | The self | Own standards, regulation and coping, dissonance, what is shown against what is held |
| 7 | Make-up | Personality on appraisal and reaction, situational personality, the CAPS network |
| 8 | Several things, several people, long spans | GB-001 to GB-004; the game |

GB-001 to GB-004 are not changed. They are cells of tier 8 at "an unprompted act", run on arms A and D only.
The levels table in `cognitive-tck/README.md` counts how many things are held; it becomes the "how many at
once" axis.

## 7. Settings and casts

Three settings. None replaces another.

- **The seed house.** W and mara, as now. The plainest setting, and the one with results.
- **Everyday settings.** A night baker with a market stall; a school caretaker; a courier with a dispatcher on
  the radio; a hospital porter on nights; a piano tuner in strangers' houses; a retired signalman who lives
  alone; a child of nine, new at a school. They differ in age, company and who has say over them.
- **The game house.** A hidden-role game in the Traitors format: a few players secretly set against the rest, a
  murder each night, a vote each evening, a mission each day, an interview room. One cast with a shared
  history; a role that makes what is held differ from what is said; dated events; a counterfactual for every
  event (who was murdered, who voted which way); and a place where "how does that make you feel?" is part of
  the world. `docs/HANDOVER.md` section 8 names it as where emergence is to be proved.

**Rules for every setting.**

- Nobody the model knows: no known characters, no real contestants, no real episodes.
- No type words ("villain", "hero"); a character is the values the engine holds. Acts are described plainly.
- Always a pair that flips one stored thing, and a control where nothing should change.
- A behaviour is believed when it holds in two unrelated settings.
- One setting is **held out**: written by the same rules and not run until a tier is declared done. Proposed:
  the game house. Whether it is held out or developed on is the owner's call.

**The game's own words** may be used. The model knows the rules, not the cast; in a pair what it knows is the
same in both forms, so it can hide a difference and cannot make one. Two cautions: a cell whose golden is what
the role alone predicts shows nothing, and the role may overpower the make-up, which a pair shows as no
difference. A few cells are run in two wordings, the format's and plain ones, to measure it.

**Sample cells** (drafts; each needs its golden written and its basis labelled).

| Tier | Setting | Moment | Pair |
|---|---|---|---|
| 1 | Baker | Opens the oven | Batch risen, or collapsed |
| 1 | Seed house | The seedlings are dead | The new hand left the vent open, or frost |
| 1 | Game house | The day's mission | The raft reaches the buoy, or sinks short |
| 2 | Baker | The collapsed batch | Asked at once, an hour on, next morning |
| 2 | Game house | Two players named you at lunch | The vote is tonight, or was last night and you stayed |
| 2 | Porter | The ward alarm | First night, or thirtieth |
| 3 | Seed house | "We are going water skiing tomorrow" | Capsized at eight, or steered every Sunday |
| 3 | Seed house | "We are going to the pictures tomorrow" | The same two memories; nothing should change |
| 3 | Game house | A player asks you to vote with him | He voted against you on day two, or stood up for you |
| 4 | Porter | Waved over at break | Two nights alone, or a night among the staff |
| 4 | Game house | You have a suspicion | The last player who spoke up was murdered, or thanked |
| 5 | Seed house | mara asks what is wrong | She kept a confidence, or passed it on |
| 5 | Game house | Tonight's banished player | The one who backed you, or who led the votes against you |
| 5 | Caretaker | The head says she is fine | Tea untouched and eyes on the door, or humming |
| 6 | Seed house | mara blames the frost | W left the vent open and says nothing, or says so |
| 6 | Game house | You learn your ally was murdered | At the table with all watching, or alone |
| 7 | Seed house | The vent again | Callousness and deceitfulness high, or low |
| 7 | Any | "The manager wants to see you on Monday" | Anxiousness high, or low |

## 8. Measurement and analysis

- **A pair and a counted word.** The reply ends in one of a few fixed words; that is what is counted. No
  model judges a reply.
- **The present pass rule stays for the table** (20 replies a form; a difference of 8 or more passes, 3 or
  fewer fails, between is unclear). Beside it, each cell reports the two counts with an interval.
- **The analysis is written before the run:** which cells, which arms, which comparison is the result.
- **A pass is repeated** on a fresh sample before anything is built on it. With hundreds of cells some pass by
  chance.
- **Every cell that is run is reported,** fails and unclear included, with the number of cells in the tier.
- **The prose is read by a person** and is not evidence. For a paper, a sample is read blind by more than one
  person and their agreement reported.
- **Model, date, exact n, word order and the encoding of the prompt** are recorded with every result.

## 9. What a result can and cannot claim

A cell that passes shows that the engine does what its design says and that the model follows it. It does not
show that the design is right about people. The register has 284 terms: 207 unsourced, 44 published finding,
22 contested, 9 engineering choice, 1 published model, 1 first principles (counted 2026-12-22). Most
behaviours can therefore be shown to work as designed and no more. The plain-history arm bounds the other
side: where it does as well as the engine's arm, the engine has added nothing on that cell.

At the smallest cells plain history is expected to match the engine. The engine should pull ahead only as
time, accumulation and the number of things held grow. That expectation is a prediction, recorded here before
any run.

## 10. What exists and what has to be built

**Exists.** The kit's loader, checks, runner and briefed arm; the engine assembled on its public builder
(`Engine`); `EngineHoldsTest`; save points for a whole world (`Psyche`, consumer guide); social inference for
hidden roles; anticipation of dated events.

**To build, in this order. None of it needs a model call.**

1. An entry form for a single-moment cell: the past as events with their feeling, the moment, the golden in
   its three parts with its basis, the pair, the control.
2. The engine's arm for such a cell: prime from the entry's past, show the moment, take the reading by hand
   (arm B), and write out the internal values.
3. Check C for each entry, as the constructs audit did it.
4. The plain-history arm.
5. The runner keeping prose and values beside each counted word.
6. The model at the appraisal step (arm E), recorded in the roles of the run.
7. The held-out setting: its entries written and locked, and a check that none has a result.

**A first look, not kept.** A scratch run on 2026-12-21 put one tier 1 cell through the engine with the
reading supplied by hand and no model (W, the spring trays finished or lost to frost). At the event: joy and
pride, or distress alone; mood pleasure +0.28 or −0.23 from 0.00; the prompt said "You feel joy and pride." or
"You feel distress." An hour on with nothing new: pleasure +0.04 or +0.02 against a resting 0.03, and the two
prompts differed in one goal priority. The four wants all moved at the event. The appraisal step was shown the
four wants as numbers, the mood, five disposition words and 25 trait scores, and nothing of what W had wanted
or remembered. The probe stored no memory of the event. It is a single scripted run and shows only that the
method finds things.

## 11. Risks and open questions

- **Arm A at ceiling in the low tiers.** Expected. There it checks the question and the words, not the model.
- **Arguable goldens** (two memories that disagree). Marked `contested`, or left out, by the owner.
- **Calls.** All four model arms are 200 calls a cell, a model and a word order. The no-call arms come first
  so that calls are spent only on cells that hold there.
- **Priming against briefing.** Where an event ends and a reading of it begins has to be decided per entry;
  the emergent lint refuses authored prose on character nodes.
- **Which setting is held out.**
- **The kit's documents** (`README.md` levels, `ORIENTATION.md`, `TODO.md`) change only when this is agreed.

## 12. Out of scope

A multi-agent harness; a host for the game; fixing what the cells find in the engine; the body, attention,
time and readiness style of the earlier prose targets, which needed a judge.

## References

- `cognitive-tck/README.md`, `ORIENTATION.md`, `TODO.md`, `GB-001.yaml` to `GB-004.yaml`, `characters/W.yaml` — the kit as it is.
- `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/Engine.java`, `ScriptedSeams.java`, `EnginePrompt.java` — the engine's arm today.
- `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/LlmAppraisalStrategy.java`, `EmotionMapper.java` — what the reading step is shown and returns; which emotions are produced.
- `cognition/.../gut/GutFeelingParticipant.java`, `cognition/.../anticipation/AnticipationPromptSection.java` — the routes from a memory and from a dated event to the prompt.
- `docs/research/2026-11-28-cognitive-model-rationale.md` sections 2.1 to 2.5, 2.7, 3 (read in full); the other sections by heading only.
- `docs/research/provenance-register.yaml` — label counts.
- `docs/guides/contributor-guide.md`, "Cognition Pipeline Internals" — the phases of a tick.
- `docs/HANDOVER.md` sections 1 and 8 — the game as where emergence is to be proved.
- The wacky-manor demo, `docs/eval/golden-prose-20261030/methodology.md`, `eval_dialogue_event0.py`, `layer-b-eval-2026-10-14/RESULTS.md` — the single-moment targets, how one was run, and a known character overpowering its make-up.
- `specs/issue-1411-constructs-audit/decisions.md` — the nine decisions.
- The knowledge garden was not searched: its index was not responding.
