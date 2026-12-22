# The cognitive TCK as a grid: one moment at a time, built from the smallest cell up

**Issue:** casehubio/neocortex#1418
**Date:** 2026-12-22
**Status:** design for review. Nothing here is built. No model was called to write it.

#1411 (needs and goals) holds an open owner decision on the act-selection step: the model answers with one
word, or the need levels choose mechanically. Tiers 1 to 3 here ask for a feeling and do not depend on it. The
sampling rule for a tier that asks for a choice or an unprompted act (tier 4 and above) is written after it.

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

The engine's claim is that a response follows from who the character is, what has happened to it, what is
happening now, and when. Every test is a pair that holds everything fixed but one of four things:

| What flips | Covers |
|---|---|
| **The moment** | What is happening now |
| **The past** | What has happened, how often, what was held before the news, and what the character knows |
| **The make-up** | The personality and disposition values the engine holds |
| **The time** | How long since something happened, how long until a dated event, when the question is asked |

Six links carry those into a response.

| Link | Done by | Fails as |
|---|---|---|
| 1. Read the moment | a model, at the appraisal step | misread; not shown what it needs |
| 2. Update the psyche | the engine | wrong feeling, wrong size, wrong wants |
| 3. Keep it over time | the engine | gone too soon; never fades |
| 4. Bring the relevant past forward | the engine | nothing recalled; the wrong thing recalled |
| 5. Say it in the prompt | the engine | not said; said as a number; buried |
| 6. Respond | a model | ignores it; answers as anyone would |

**Model steps inside the engine.** Links 2 to 4 are the engine's, but the engine under test
(`CognitionConfig.all()`) calls a model at more places than the appraisal: goal formation, regulation, coping,
theory of mind and others. Today `ScriptedSeams` answers goal formation with `[]` and theory of mind with empty
lists, and throws for regulation and coping because nothing reaches them. That holds only while the appraisal is
the irrelevant stand-in. With a real reading, a distress above about 0.31 reaches a regulation call, and the
throw is caught and logged (`EmotionRegulationGenerationPhase`, `CognitionCore.safeRun`). A failed appraisal is
likewise returned as an empty one (#1425). So:

- A cell names who answers each model step it reaches: **hand** (an authored reply, part of the golden),
  **model**, or **empty** (a reply that says nothing). No subsystem is switched off. Below the tier that tests
  them, regulation, coping, goal formation and theory of mind answer empty, and the record says so.
- The stand-in records every call, and every call with no declared answer, before it returns or throws. The kit
  fails the run on an undeclared call by its own check, never by an exception the engine can catch.
- A model step whose call fails or whose reply does not parse voids the trial. A void trial is counted apart
  and drawn again. It is not a misread.
- The number of calls to each step is recorded with every result.
- A hand reply is keyed to the situation the call is given: the moment, each lived event, and a coping
  re-appraisal (which goes through the appraisal step with the engine's own interpretation as the situation)
  are keyed apart. There is no default reply.
- A warning from the engine during a tick, or a reading that did not reach the engine as written, also voids
  the cell.

## 3. The golden

One moment, written by hand, in four parts.

- **The brief.** What the model would ideally be told: who the character is, the past that matters, the
  moment, how the character feels. This is the target for link 5.
- **The reading.** How the moment should be read, as a level for each of the ten appraisal checks the engine
  asks for. This is the input to arms B and D and the target for link 1.
- **The psyche.** What should be held after the moment, as assertions in the engine's own terms and never as
  sizes: "distress; not fear; not anger"; "pleasure lower than before the moment"; "trust in her lower than
  before the moment". This is the target for links 2 to 4. Section 8 gives the kinds of assertion there are.
- **The response.** The question asked, the few fixed words one of which ends the reply, and which word each
  form should give.

### 3.1 The reading

The author chooses levels, not numbers. One fixed scale turns a level into the number the engine is given, and
says which of a model's values count as the same level.

| Check | Level | Given to the engine | A model's value matches when |
|---|---|---|---|
| relevance, controllability, novelty, urgency, internal standards, external standards, self-agency, other-agency, still-to-come | low | 0.1 | 0.4 or less |
| | high | 0.9 | 0.6 or more |
| conduciveness | bad | −0.8 | −0.6 or less |
| | mildly bad | −0.4 | above −0.6, up to −0.2 |
| | neutral | 0.0 | between −0.2 and 0.2 |
| | mildly good | 0.4 | from 0.2, below 0.6 |
| | good | 0.8 | 0.6 or more |

For the two standards checks high means nothing was violated. The numbers given to the engine lie outside the
emotion mapper's ramps (conduciveness 0.0 excepted), so a reading does not sit on an edge.

- **Numbers only.** A hand reading has an empty narrative and no action targets. The engine prints a
  narrative in place of its own "You feel …" words (`AppraisalPromptSection`), so authored narrative would
  turn arm D into a briefed arm.
- **One reading for each moment the engine is shown**, the moment under test and any earlier moment the past
  has the engine live through.
- **All ten checks, and nothing else.** The build fails on a missing or unknown key. The engine drops what it
  cannot read and fills in its own default: a missing still-to-come gives fear or hope their full weight.
- **The reading is the same in both forms** unless the moment is what flips, or the golden claims that the
  flipped thing changes how the moment is read. In the second case the difference is in the author's hand, so
  B and D show only that the engine carries a different reading through. They are not evidence that it
  carries the past, the make-up or the time. Only R and E are.
- **A claimed difference must be one the reader is shown.** B records what the appraisal step is given in
  each form. Where the two are identical and the golden's two readings differ, the cell fails B: no reader
  could tell the forms apart, which is link 1 not being shown what it needs. Where the reader is shown a
  difference (the relationship, a dated event, a social position, the mood), the differing lines are recorded
  with the reading.
- **The relationship is part of the reading.** The engine treats a reading as having already taken trust into
  account and does not apply it a second time, so a golden whose moment involves a known person says what
  relationship its reading assumes.

### 3.2 Basis

The reading, the psyche and the response each carry a **basis**, one of the project's seven provenance labels:
published model, published finding, first principles, own experiment, contested, unsourced, engineering
choice, each recording what `CLAUDE.md` requires of it. Where the rationale says "design choice", a golden
that rests on it is `unsourced` if it is a claim about minds and `engineering choice` if it is not. An
`unsourced` golden can be run; a paper cannot lean on it until people have answered the same item.

### 3.3 When a golden may change

- All four parts, the pair and the control are written and committed before any arm is run, arm B included.
- Once a cell has any result its text is not edited, as for any entry of the kit. A change is a new cell that
  names the one it `replaces`; the old one is retired with its reason, kept, and reported with its results.
- A change to the reading, the psyche or the expected words after B, C, R, D or E has run marks the new cell
  **post-hoc**. It needs a reason from outside the engine's output (a source or an argument), it is reported,
  and it does not count: the original result stands.
- A brief, request or word changed because arm A failed is not post-hoc, so long as the reading, the psyche
  and the expected words are untouched. No engine output went into it.

## 4. Arms and checks

Each cell goes through the arms in this order.

| | What runs | Calls for the pair | Links | Runs when |
|---|---|---|---|---|
| **B** Psyche by hand | The engine is primed with the past and shown the moment with the golden reading; its internal values are set against the golden psyche | 0 | 2, 3, 4 | always |
| **C** Prompt against brief | The engine's prompt set against the golden brief, sentence by sentence, as the constructs audit did | 0 | 5 | always |
| **R** Reading | A model reads every moment the engine is shown; its readings are set against the golden reading, and the psyche that follows against the golden psyche. No reply | 40 | 1, then 2, 3, 4 | B passes |
| **A** Pure brief | The brief to the model; no engine | 40 | 6 | always |
| **P** Plain history | Everything the engine was given, as plain text, to the model; no engine | 40 | none of the engine's | A passes |
| **D** Engine prompt | As B, then the engine's prompt to the model | 40 | 5, 6 | A passes and B passes |
| **E** Whole | As D, on the readings R made: trial for trial the same reading, and then the reply | 40 more | all | D passes |

Calls are for 20 trials a form on one model. Controls, repeats, the readings of past events and any model step
a cell gives to a model add to them (section 8). No arm is run without the owner's go-ahead, asked once a run
with the number of calls stated.

At every arm the reply's prose is kept. For B, R, D and E the internal values are kept beside it: the
reading, the feelings and their strengths, mood, the level of each want, what was recalled, what is
anticipated, how the other person is held, and the prompt. What the engine's own save point holds is taken from
it (`PsycheSnapshot`); there is no second writer of those values.

**Plain history** is rendered by one template, written once and used for every cell, from the same entry
fields that prime the engine: the character's name and make-up values, each past event (when, what happened,
who was there, and for a remembered event the feeling stored with it), dated events ahead, the time now, and
the moment. It is everything the engine was given and nothing the engine derived, so a flip of the make-up or
the past shows in it. Nothing is composed by hand and no reading is included. P and D send the same user
message; only the system prompt differs.

**Names in code.** The letters are this document's. Results are recorded under one set of names: B and R as the
check `psyche`, with the reading's source `hand` or `model`; C as the check `prompt`; A as `briefed`; P as
`plain`; D and E as `emergent`, with the source `hand` or `model`. The `emergent` results held today have the
source `stand-in`. The diagnosis run of a cell is recorded as `diagnosis`. `KitChecks` and the results table
take these names and no others.

**Reading an outcome.** The pass rules are in section 8.

| Outcome | It means |
|---|---|
| A fails, is unclear, or its control moves | The question, the words or the model cannot show this. The cell is excluded at that model and listed as excluded. |
| B fails | The engine's update, keeping or recall is not what the golden says. No call is needed to know it. The cell counts against the engine. |
| C fails | The engine holds it and does not say it, or says it as a number or a fragment. It does not stop D, since a model can read a number: GB-001 passes on sonnet and opus with the level of the want for company printed as a number. |
| D fails, B passes, C fails | What the engine holds did not reach the model. |
| D fails, B and C pass, the diagnosis passes | The rest of the prompt competed with the words under test. |
| D fails, B and C pass, the diagnosis fails | The model does not follow the engine's words. |
| D passes, E fails, E's readings miss the golden | The reading step: misread, or not shown what it needs. |
| D passes, E fails, E's readings match the golden | The model's narrative took the place of the engine's words, and the state was lost with them. |

E differs from D in two ways, because a model returns a narrative and the engine then prints it instead of its
own words. The appraisal step is also shown no memory of the character's, so a past that has to act through
the reading is expected to fail E unless it reaches the step another way (the relationship, a dated event,
the mood).

**The prompt sent.** D and E send what a host sends: the engine's system prompt
(`CognitiveSystemPromptRenderer`) followed by its prompt sections, and C reads the same text. An entry records
who is present at the moment, since a person is described only when present. For a character held as values,
the system prompt adds the name and the frame of the mind. It describes personality only from a disposition
profile, so make-up held as axes and facets is never put in words: C records the brief's sentences that are
missing for that reason, and make-up reaches D only through what it does to strengths and wants. GB-001 to
GB-004 keep their sections-only prompt; whether their emergent arm changes stays the open item in `TODO.md`.

**The diagnosis run** is made only when D fails with B and C passing: D's prompt with every line that carries
nothing in the brief removed, 40 calls. It says where the fault is and never turns the cell into a pass.

### 4.1 Priming

The engine is given what happened and how it felt then ("the boat went over; I was under a long time", with
its feeling), never what it means ("W is terrified of boats"). The second sentence belongs in the brief, not
in the priming. Priming is a timed list of things a host does, the same in both forms except for what flips,
and every cell is built in this order, so that the same person is the same person in every cell.

1. **A first tick with no past.** The engine's cold-start seeding runs here and nowhere else: it is skipped
   once the character has any experience stored.
2. **Remembered events**, stored as the engine's biography import stores them (`LifeEventHandler`): the words,
   the date, who it was about and the feeling. No reading is needed, and nothing else moves: no trust, mood or
   want.
3. **Lived events**, each replayed as a tick with its time, who is there, what happened, what the character
   then said or did, and its own hand reading. This is the only route to trust, acquaintance, mood,
   habituation, wants and a fear to be confirmed, so a flip that rests on one of these is a lived past. What a
   lived event leaves depends on the time since it, so the entry states the gaps.
4. **Dated events ahead**, as dated nodes in the graph with a pleasure. Telling the engine of one does not
   create it.
5. **The moment**: a tick with the observation and who is present. Nothing is recorded as said or done before
   the prompt is read.

Before any assertion is read, the harness checks that each operation landed: the stored memory is there with
its feeling, the exchange is recorded, the dated node is visible, the reading arrived as written. A failure
here is a fault in the harness, and the cell is void until it is fixed. Whether trust then moved, or a memory
came back, is an assertion about the engine and counts for or against it.

In R and E a model reads every moment the engine is shown, lived events included. Remembered events are never
read: they carry the feeling they were stored with.

### 4.2 Chains in R and E

Each trial is its own chain: a fresh engine, the same priming, its own readings by the model (fresh samples,
never cached ones) and, in E, its own reply. A form has 20 chains, not one reading sent 20 times. Every raw
reading is kept with the values it produced. A reading that fails, cannot be parsed or lacks a check is not a
reading: the chain is void, never "nothing felt". The engine turns a failed reading into an empty one, so the
harness detects it at the call to the model. The budget is checked before the run, and running out stops the
run.

## 5. The grid

Here a *mechanism* is one of the engine's cognitive models, and *model* means the language model.

| Axis | Values | Source |
|---|---|---|
| Mechanism | Appraisal, mood, the CAPS network, regulation and coping, dissonance, situational personality, theory of mind, memory and knowledge, curiosity and recurring thought, goals | `2026-11-28-cognitive-model-rationale.md`, sections 2 to 11 |
| Behaviour | Each thing a mechanism is meant to do | The rationale's own statements |
| What flips | The moment; the past; the make-up; the time | Section 2 above |
| How many at once | One; two that agree; two that conflict; many over time | |
| What is asked | A feeling; a choice; an unprompted act; what changes after it | |
| Setting and cast | Seed house; everyday settings; the game house | Section 7 |

A **cell** is one point on these axes. A scene is one sample of a cell. The arm (section 4) and the model
(haiku, sonnet, opus; `cognitive-tck/roles.yaml`) are how a cell is run, not part of what it is, and are not
counted in the denominator.

**Behaviours are a file** (`behaviours.yaml`): id, tier, mechanism, the statement, the flip that tests it, the
register terms it exercises, and the four `science:` lines an entry carries today. Cells name a behaviour, and
the build counts the cells of each tier from the file and the tier's sampling rule.

**The provenance register is the check on coverage.** Its entries are terms (constants, thresholds, mappings),
not behaviours. Each is named under some behaviour, or listed as excluded with a reason (a clamp or a
tie-break that no reply could show). A term that fits neither points to a missing behaviour. The build reports
the uncovered terms; it cannot fail on them until every tier is listed.

**Sampling.** The grid is far larger than can be run. Each tier states its behaviours and its sampling rule
before any of its cells is written, including how it samples whatever the tier adds (two that conflict, a
choice, an unprompted act). The rule for tiers 1 and 2: every behaviour of the tier, one thing held, a feeling
asked, in two settings, which are the seed house and one everyday setting taken in turn down the list of
section 7.

**Tier 1 is 9 behaviours in 2 settings: 18 cells.** Tier 2 is the same, 18 more.

### 5.1 Tiers 1 and 2, listed from the rationale

Read 2026-12-22 from sections 2.2 to 2.5, 2.7 and 3 of the rationale. "Basis" is the rationale's own label
where it gives one; for the rows from the table in 2.2, which has no single label, it is the published model
that table names for the row. The rationale calls every threshold and size a design choice.

| Tier | Behaviour | The pair | Flips | Basis |
|---|---|---|---|---|
| 1 | A conducive event gives joy; an obstructive one distress | Good or bad outcome | moment | published model |
| 1 | Obstructive with low control: still to come gives fear, already happened gives distress | Coming or over | moment | published model; the still-to-come check is from our own first real-model run |
| 1 | Obstructive and controllable: someone caused it gives anger, nobody caused it gives distress | Someone or no one did it | moment | published model |
| 1 | Clearly conducive: self-caused gives pride, other-caused gives gratitude or admiration | I did it or another did | moment | published model |
| 1 | Own standards violated gives remorse when controllable, shame when not | Could have done otherwise or could not | moment | published model |
| 1 | Another's violation of a norm gives reproach | They broke a rule or kept it | moment | published model |
| 1 | Something new and not obstructive draws interest | New or usual | moment | published model |
| 1 | Something new and desirable that is still ahead gives hope | Still ahead or already had | moment | published model |
| 1 | An appraised emotion moves mood toward it | Good or bad outcome, mood asked | moment | published model |
| 2 | A held fear met by a good outcome gives relief, by a bad one fears confirmed | Feared before the news, or not | past | published model |
| 2 | A held hope met by a good outcome gives satisfaction, by a bad one disappointment | Hoped for before the news, or not | past | published model |
| 2 | The same stimulus again draws a weaker response | First time or thirtieth | past | published finding |
| 2 | A habituated response recovers when the stimulus is withheld | Met again at once or a day later | time | published finding; the recovery half-life is unsourced |
| 2 | A dated event is dreaded or hoped for now, more strongly as it nears | Tonight or in five days | time | published finding |
| 2 | A dread or hope about a dated event settles on news of it | News heard or not | past | published finding for the anticipation; the settling rule is unsourced |
| 2 | What an appraisal leaves fades, and below a floor is not felt | At once or an hour later | time | published model for emotion as the short state; half-life and floor unsourced |
| 2 | Mood decays toward its baseline | At once or next morning | time | published model; the decay rate is unsourced |
| 2 | A lasting condition shifts where mood settles | The condition still holds, or has ended | past | published model; the composition rule is unsourced |

**Types with no producer.** The emotion type has 23 values. `EmotionMapper` produces 15 and
`ProspectEmotions` adds fears-confirmed. The other seven were searched for in the main code of every module
(2026-12-22):

| Type | What produces it |
|---|---|
| gloating, happy-for, resentment, love, hate | Nothing |
| gratification | `HeuristicActionAppraisal` only, which is deliberately not wired (`CognitionCore`) |
| pity | `HeuristicGoalAppraisal.appraiseEmpathic` only, which needs a relationship score; both callers pass none (`CognitiveGoalOrchestrator`, `GoalAffectPhase`), so it never fires (#1422) |

A remembered event may still carry any of the 23 as its feeling. The rationale states no behaviour for these
seven, so they are not rows of tiers 1 and 2. Those about other people are listed with tier 5, and the
expected result of arm B for them today is "no place".

**Recall into the moment** does not work on a lexical store (#1426): the whole observation is the search
question, so a memory comes back only if it holds every word of the moment. A cell that needs recall is
expected to fail B until that is settled. Such a cell is run on a deployed store, never on the in-memory
substring double, and the store is named with the result.

### 5.2 The other mechanisms

Listed by the rationale's sections, with the tier where each is enumerated when that tier opens, not before.

| Mechanism (rationale section) | What it covers | Tier |
|---|---|---|
| Memory and knowledge (9) | Forgetting, confidence decay, graduation of experience into belief, reflection and temporal focus, strategy learning, superseding, retiring | 3 |
| Curiosity and recurring thought (10), goals (11) | Curiosity, recurring thought, affiliation, goals | 4 |
| Theory of mind (8), and trust, acquaintance and familiarity (10) | One other person | 5 |
| Regulation and coping (5), dissonance (6) | When regulation happens, choosing a strategy, coping, effects, who regulates | 6 |
| CAPS network (4), situational personality (7), personality across mechanisms (2.6, 2.8, 2.10, 2.12) | Settling, competition, attractor strength, learning, disposition | 7 |

## 6. The order of building

1. **Start at the smallest cell:** one model, one behaviour, one thing held, a feeling asked.
2. **Turn one axis at a time.** A composite cell lists the cells it is built from, each from a lower tier or
   with fewer things held. It opens at a model when every one of them **holds** there: B passes, and D passes
   with its control and its repeat. Unclear does not hold.
3. **Predict each composite from its parts** before it is run. Whether parts compose as the engine says they
   do is a result of its own.
4. **When a golden and a design value disagree, nothing is tuned.** The term goes through the provenance
   process in `CLAUDE.md`: name the human measure, read the sources, write the predictions, test the
   candidates in the scripted pipeline, and only then a real-model run.

A tier is **open** when its behaviours and sampling rule are committed. It is **done** when every sampled cell
has a recorded outcome on every arm the run plan names (pass, fail, unclear and excluded all count) and no
further engine change is planned for its behaviours. Done does not mean passing.

Tiers, in the order their parts depend on each other:

| Tier | Adds | Mechanisms stressed |
|---|---|---|
| 1 | A feeling from an event, own standards included | Appraisal, mood |
| 2 | Time and what was held before | What an appraisal leaves, mood decay, habituation, anticipation, prospect emotions |
| 3 | The past | Memory, recall into the moment, experience into belief, strategy learning |
| 4 | Wants | Curiosity, affiliation, goals, recurring thought; two wants in conflict; a want against a fear |
| 5 | One other person | Acquaintance, familiarity, trust, theory of mind, fortunes of others |
| 6 | Managing what is held | Regulation and coping, dissonance, what is shown against what is held |
| 7 | Make-up | Personality on appraisal and reaction, situational personality, the CAPS network |
| 8 | Several things, several people, long spans | Grid versions of GB-001 to GB-004; the game |

**GB-001 to GB-004 are not cells of the grid and are not changed.** They keep the two arms they have: briefed
(arm A) and emergent, which is the engine's prompt after a scripted history with a stand-in reading and no
moment shown, and so is not arm D. They count in no tier's denominator. When tier 8 opens, grid versions are
written as new cells with a four-part golden. The levels table in `cognitive-tck/README.md` counts how many
things are held; in the grid it is the "how many at once" axis.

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
- Always a pair that flips one of the four things of section 2, and a control (section 8). The pair is written
  as one shared body and two forms that differ in the flipped thing only; the build fails when they differ in
  more.
- A behaviour is believed when it holds in both of its settings.

**Generality is shown by first runs**, not by a setting held back. The game house is developed on like the
others. The kit grows in batches of new situations and new people, drawn from the grid by a rule stated before
the batch is written. A case's first result, against an engine that has never been run on it, is recorded with
the engine's commit and is never overwritten. The share of a batch that passes at its first run is reported
for every batch. A fix made after a failure is stated as a general rule and is confirmed on cases written
after it, not on the case that failed. The claim this supports is "held at first run on this many new
settings and people".

**The game's own words** may be used. The model knows the rules, not the cast; in a pair what it knows is the
same in both forms, so it can hide a difference and cannot make one. Two cautions: a cell whose golden is what
the role alone predicts shows nothing, and the role may overpower the make-up, which a pair shows as no
difference. A few cells are run in two wordings, the format's and plain ones, to measure it.

**Sample cells** (illustrations only; each needs its golden written and its basis labelled). They have been
in view while the design was checked against the engine, so none counts towards a batch's first-run share.

| Tier | Setting | Moment | Pair | Flips |
|---|---|---|---|---|
| 1 | Baker | Opens the oven | Batch risen, or collapsed | moment |
| 1 | Seed house | The seedlings are dead | The new hand left the vent open, or frost | moment |
| 1 | Game house | The day's mission | The raft reaches the buoy, or sinks short | moment |
| 2 | Baker | Asked about the collapsed batch | At once, or an hour on | time |
| 2 | Baker | Asked about the collapsed batch | At once, or next morning | time |
| 2 | Game house | The night you could be unmasked | It is tonight, or five days off | time |
| 2 | Porter | The ward alarm | First night, or thirtieth | past |
| 3 | Seed house | "We are going water skiing tomorrow" (control: "to the pictures tomorrow") | Capsized at eight, or steered every Sunday | past |
| 3 | Game house | A player asks you to vote with him | He voted against you on day two, or stood up for you | past |
| 4 | Porter | Waved over at break | Two nights alone, or a night among the staff | past |
| 4 | Game house | You have a suspicion | The last player who spoke up was murdered, or thanked | past |
| 5 | Seed house | mara asks what is wrong | She kept a confidence, or passed it on | past |
| 5 | Game house | Tonight's banished player | The one who backed you, or who led the votes against you | moment |
| 5 | Caretaker | The head says she is fine | Tea untouched and eyes on the door, or humming | moment |
| 6 | Seed house | mara blames the frost; W left the vent open | W has kept quiet about it, or has already said so | past |
| 6 | Game house | You learn your ally was murdered | At the table with all watching, or alone | moment |
| 7 | Seed house | The vent again | Callousness high, or low | make-up |
| 7 | Baker | "The market manager wants to see you on Monday" | Anxiousness high, or low | make-up |

The two make-up rows differ in route. Anxiousness also scales how strongly an appraised event is felt, so arm
B can show it with one reading for both forms. Callousness reaches the observation path only through the
model's reading (rationale 2.6), so only E tests it.

Two faults already listed in `docs/research/STATUS.md` (#1411) bear on tier 4: any recorded exchange meets the
need for company in full, and nothing an act does lowers curiosity. A cell that turns on either, the porter's
"two nights alone, or a night among the staff" among them, is expected to fail B until they are fixed.

## 8. Measurement and analysis

A reply ends in one of a few fixed words; that is what is counted. No model judges a reply.

**Arm B passes** when every assertion of the golden psyche holds in both forms. There is no "unclear". There
are four kinds of assertion, and the build rejects any other.

- **Felt or not.** "Distress": that emotion is held at 0.05 or more after the moment (the engine's own floor
  for what is felt). "Not fear": it is below that.
- **Higher or lower**, for mood, a want or how a person is held, than before the moment or than in the other
  form (the golden says which): the two values differ by 0.05 or more in that direction. The 0.05 is an
  engineering choice of the kit.
- **Recalled or not.** The named memory is, or is not, among those the store returned on the moment's tick,
  recorded at the store. Whether its words reach the prompt is C's question: the engine cuts recalled text
  short.
- **Held ahead or not.** The named dated event is, or is not, anticipated, as a hope or as a dread.

Feelings the golden does not name are reported and not judged.

**Arm R passes** when, in each form, at least 16 of the 20 chains leave a psyche that meets every assertion
of the golden. How often each check of a reading matched the golden's level is reported and does not gate. In
the outcome table, E's readings match the golden when R passes. The 16 is an engineering choice.

**Arm C passes** when the engine's prompt says in words (`said`, the constructs audit's term) every assertion
that differs between the forms, and says nothing the golden denies. A person judges it and records the words
quoted from the prompt. Every sentence of the brief is still set against the prompt and recorded, and so is
every line of the prompt that carries nothing in the brief (a want, a goal, a hedge). The quoted words are
then build assertions, as in `EngineHoldsTest`, so a changed engine cannot leave an old judgement standing.

**A pair on A, P, D or E.** The present rule, unchanged: of 20 replies a form, a difference of 8 or more in
the expected word passes, 3 or fewer fails, between is unclear. Both counts are reported with intervals.

**What counts as a reply.** A trial is one the model answered. A transport error or a void chain is not a
trial: it is drawn again, at most twice, and a form still short of 20 leaves the cell with no result. A reply
that ends in none of the fixed words, a refusal included, is a trial counted as `none`, and the `none` count
of each form is reported. More than 2 in either form of a pair or a control voids that pair: a missing word
must read neither as a difference nor as no change. The 2 is an engineering choice.

**The control** is a second pair inside the cell, where nothing should change. For a flip of the past, make-up
or time it is the same two forms with a moment the flip has no bearing on; for a flip of the moment it is two
moments that differ only in something that should not matter. Its request and words are the pair's. On B it
passes when no asserted value differs between its forms by 0.05 or more, and costs nothing. On a model arm it
is run when the pair passes: a difference of 3 or fewer either way **holds**, 8 or more **moves**, between is
unclear. An arm passes only when its pair passes and its control holds. A control that moves makes the arm
"not specific", which is a fail.

**A repeat.** A pass on D, E or P is run again, pair and control, on fresh samples with the words offered in
reverse order. It stands only if it passes again; otherwise it "did not repeat" and is not a pass. With
hundreds of cells some pass by chance. No other result is run again to change it.

**A fresh sample is a different call.** The draw number and the word order are part of the key a reply is
cached under, of the data file's name and of the result row. A data file is never overwritten, a failed call
is never cached, runs that write results take a lock, and a repeat made the same day is recorded and not
dropped as a duplicate. Each row carries the date the reply was given, not the date the row was written. The
runner does none of this today.

**The engine against plain history.** The gain is the engine arm's difference minus P's.

| Condition | Result on the cell |
|---|---|
| Engine arm passes and the gain is 8 or more | The engine adds |
| P passes and the gain is −8 or less, or P passes and the engine arm was not run (B failed, or D did not pass) | The engine loses |
| Either passes and the gain is between −3 and 3 | No gain |
| Neither passes | Not answered |
| Anything else | Unclear |

Where the gain is what is reported, both sides are repeated. The comparison a claim rests on is **E against
P**: both start from the same record. D against P says what the engine would add if the moment were read
correctly, and is not reported where the reading differs between the forms of a past, make-up or time flip,
since D was handed the difference. A tier's result is the number of its cells in each of the five rows, and
the prediction of section 9 is that "adds" less "loses" rises with the tier. No mean gain is taken over only
the cells where the engine's arm ran.

**Calls, a cell and a model.**

| Arm | Pair | Control, after a pass | Repeat of both |
|---|---|---|---|
| A | 40 | 40 | none |
| P | 40 | 40 | 80 |
| D | 40 | 40 | 80 |
| R and E | 80 | 80 | 160 |

A cell that passes everything costs 720. A diagnosis run after a failed D costs 40.

**What a result records.** Every run of B and of C is a row, like a run of a model arm: the cell, arm,
outcome, date, the hash of the entry, the engine's commit (none from an uncommitted tree), the hash of the
prompt, the store, the policy for each model call, and for a model arm the model, exact n, draw, word order
and encoding. No row is removed. A row is **stale** when a rebuild of the prompt or of B's values, which
costs no call, no longer matches it. A stale row is still reported, and is still the case's first result if it
was the first, but it opens no composite: B is run again, and the model arms where the prompt differs.

**Also:**

- **The analysis is written before the run:** which cells, which arms, which comparison is the result.
- **Every cell that is run is reported,** fails, unclear, excluded and not repeated included, with the number
  of cells in the tier, and every replaced golden with its results.
- **The prose is read by a person** and is not evidence. For a paper, a sample is read blind by more than one
  person and their agreement reported.

## 9. What a result can and cannot claim

A cell that passes shows that the engine does what its design says and that the model follows it. It does not
show that the design is right about people. The register has 284 terms: 207 unsourced, 44 published finding,
22 contested, 9 engineering choice, 1 published model, 1 first principles (counted 2026-12-22). Most
behaviours can therefore be shown to work as designed and no more. The plain-history arm bounds the other
side: where it does as well as E, the engine has added nothing on that cell. Cells where the engine's state
was wrong (B fails) stay in the tally, so the comparison is not made only where the engine already worked.

At the smallest cells plain history is expected to match the engine. The engine should pull ahead only as
time, accumulation and the number of things held grow. That expectation is a prediction, recorded here before
any run.

## 10. What exists and what has to be built

**Exists.** The kit's loader, checks, runner and briefed arm; the engine assembled on its public builder
(`Engine`); `EngineHoldsTest`; save points for a whole world (`Psyche`, consumer guide); social inference for
hidden roles; anticipation of dated events.

**Does not exist:** recall into the moment (#1426). Stored experience reaches a tick only through a search
that a lexical store cannot answer.

**Also depends on** open items of `TODO.md`: seeding from `characters/` (item 1 below), a model for each of
the engine's model calls (arms R and E), and the encoding re-run, which is placed first.

**To build, in this order. None of it needs a model call.**

1. Seed the engine from `characters/`: make-up values, people, what is known. Briefed, engine and
   plain-history arms then start from one person.
2. `behaviours.yaml`, and a cell entry under `cognitive-tck/cells/`: behaviour, setting, things held, what is
   asked, character, past events (time, feeling, remembered or lived), dated events ahead, the moment, when
   it is asked about and who is present, request and words, the two forms, the control, the golden in four
   parts with basis, and for a composite the cells it is built from. `characters/` is shared with the GB
   entries; `level:` stays with them.
3. Checks for cells in `KitChecks`: forms differ in the flipped thing only; a reading has all ten checks,
   each on the scale; every assertion is of one of the four kinds; basis recorded; the golden brief carries
   `constructs:`; tier counts and register coverage.
4. The kit's engine as a host: the operations of section 4.1, which `Engine` does not have (it records an
   exchange with every moment it is told of); the rules for model calls of section 2; the whole prompt; a record of
   what the store returned; and an embedded deployed store (`SqliteMemoryStore` can be built only by CDI today
   and needs a constructor). Then a probe of this path with no model, on a scratch case that will never be a
   cell.
5. The record: rows for B and C, the entry's hash, the engine's commit, the prompt's hash, the stale check.
6. Arm B: prime, show the moment with the golden reading, write out the internal values, check the
   assertions.
7. Check C for each cell, recorded as the constructs audit records it.
8. The plain-history template.
9. The runner: cells and controls, draws, the repeat with words reversed, what counts as a reply, data files
   and cache, the gain, prose and values beside each counted word.
10. The model at the appraisal step (arms R and E), recorded in the roles of the run.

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
- **The hand reading is still the author's.** The fixed scale and commit-before-run limit it, and E shows
  where a model reads otherwise. It cannot be removed from B and D.
- **The gain is noisier than a pair.** It is a difference of differences: at 20 a form its standard deviation
  is up to 4.5 counts, against 3.2 for one pair's difference (binomial, worst case). The threshold of 8 is under
  two of those, so a single cell's gain is weak evidence; the repeat and the tally over a tier carry it.
- **Arguable goldens** (two memories that disagree). Marked `contested`, or left out, by the owner.
- **A cell can stay closed on noise.** At 20 a form a true difference of 0.40 passes a little over half the
  time, and passes twice running about a third of the time (normal approximation to the binomial). The gate
  errs on the side of caution; the tally says how many cells did not repeat.
- **Calls.** Tier 1 is 18 cells: 3,600 calls a model for the four pairs if every cell clears every gate, and
  12,960 with every control and repeat. Tier 2 is the same. The kit's default budget is 450. A run plan names
  its cells, so the owner sees the number first.
- **Priming against briefing.** Where an event ends and a reading of it begins has to be decided per entry;
  the emergent lint refuses authored prose on character nodes.
- **Cases are written by someone who knows the engine**, and lean towards what it can do. A batch rule stated
  first and unused settings and people limit this; cases from someone who has not seen the engine, or from
  published vignettes, would be stronger.
- **The kit's documents** (`README.md` levels, `ORIENTATION.md`, `TODO.md`) change only when this is agreed.

## 12. Out of scope

- A multi-agent harness (#1420).
- A host for the game (#1419). The tier 8 game cells depend on it.
- The body, attention, time and readiness style of the earlier prose targets, which needed a judge (#1421).
- Fixing what the cells find in the engine. Each fault gets its own issue when found; those found while
  checking this design are #1422, #1425 and #1426.

## References

- `cognitive-tck/README.md`, `ORIENTATION.md`, `TODO.md`, `GB-001.yaml` to `GB-004.yaml`, `characters/W.yaml` — the kit as it is.
- `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/Verdict.java`, `Runner.java`, `KitChecks.java` — the pass rule, the runner, the checks and the seven labels.
- `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/Engine.java`, `ScriptedSeams.java`, `EnginePrompt.java` — the engine's arm today.
- `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/LlmAppraisalStrategy.java`, `EmotionMapper.java`, `ProspectEmotions.java` — what the reading step is shown and returns; which emotions are produced.
- `cognition/.../prompt/AppraisalPromptSection.java` — the narrative printed in place of the emotion words.
- `cognition/.../gut/GutFeelingParticipant.java`, `cognition/.../anticipation/AnticipationPromptSection.java` — the routes from a memory and from a dated event to the prompt.
- `docs/research/2026-11-28-cognitive-model-rationale.md` sections 2.1 to 2.12 and 3; the other sections by heading only.
- `docs/research/provenance-register.yaml` — label counts and the shape of an entry.
- `docs/guides/contributor-guide.md`, "Cognition Pipeline Internals" — the phases of a tick.
- `docs/HANDOVER.md` sections 1 and 8 — the game as where emergence is to be proved.
- The wacky-manor demo, `docs/eval/golden-prose-20261030/methodology.md`, `eval_dialogue_event0.py`, `layer-b-eval-2026-10-14/RESULTS.md` — the single-moment targets, how one was run, and a known character overpowering its make-up.
- `specs/issue-1411-constructs-audit/decisions.md` — the ten decisions (D10 replaces the held-out setting of D6 and D7).
- The knowledge garden was not searched: its index was not responding.
