# The cognitive TCK as a grid: one moment at a time, built from the smallest cell up

**Issue:** casehubio/neocortex#1418
**Date:** 2026-12-22
**Status:** design for review, and out of date. It was written before decisions D13 to D17 and before the
engine inventory recorded the model steps (its sections 4.1 to 4.4), and is to be rewritten on them. Where
this text and `specs/issue-1411-constructs-audit/decisions.md` disagree, the decisions hold. Nothing here is
built. No model was called to write it.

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
  **model**, or **empty** (the reply that declines, below). A hand reply stands in for the model on arms B and
  D only, as the hand reading does: on R and E the model answers every step that is not empty, so nothing
  authored reaches the arms a claim rests on. No subsystem is switched off. Below the tier that tests
  them, regulation, coping, goal formation and theory of mind answer empty, and the record says so. For
  regulation and coping that means neither acts: coping's direct effects too need a strategy from the reply.
  So a cell below tier 6 tests the engine with no regulation and no coping, and a pass says nothing about a
  character that does either. Their own code still runs, and a failure in it still counts.
- The stand-in records every call, and every call with no declared answer, before it returns or throws. The kit
  fails the run on an undeclared call by its own check, never by an exception the engine can catch.
- A model step ends in one of three ways, and the engine has to report which: **answered**, **declined** (the
  reply says there is nothing to do, which is what an empty answer sends) or **malformed** (the reply is not in
  the step's form). A failed call or a malformed reply voids the trial: it is counted apart and drawn again,
  and is not a misread. A declined step is a result like any other and voids nothing. The kit takes the calls
  and their failures from the stand-in and what became of each reply from the engine, never from a log. The
  engine cannot say this today: coping and regulation have no reply that declines, and return the same nothing
  for "no strategy" as for a reply they cannot read (#1446). A reply of the kit's own that comes back malformed
  is a fault of the kit.
- The number of calls to each step is recorded with every result.
- A hand reply is keyed to the situation the call is given: the moment, each past event, and a coping
  re-appraisal (which goes through the appraisal step with the engine's own interpretation as the situation)
  are keyed apart. There is no default reply.
- Failures are taken from the engine's own report of them, per instance and naming the step, never from its
  logs. The engine has no such report: it logs and carries on, in some places at a level nobody sees (#1431).
  A failure is classed by its cause, never by where it was caught: one model step holds the engine's own code
  as well as the call and the reply. A failed call or a malformed reply voids the trial, as above. Every other
  exception the engine reports is the engine's own, wherever it was thrown, and the arm **fails**, with the
  step and the exception on its row. That stands when the same inputs, replayed with the stored replies at no
  call cost, fail again; a failure that does not come back voids the run. What the kit itself throws, on an
  undeclared call among others, never counts against the engine, though the engine catches and reports it.
- A reading that did not reach the engine as written voids the run.

## 3. The golden

One moment, written by hand, in four parts.

- **The brief.** What the model would ideally be told besides the moment itself: who the character is, the
  past that matters, how the character feels. This is the target for link 5.
- **The reading.** How the moment should be read, as a level for each of the ten appraisal checks the engine
  asks for. This is the input to arms B and D and the target for link 1. A reply the cell authors for another
  of the engine's model steps (section 2) is written here too: it is the same kind of input, and everything said
  of the reading below about basis, committing before a run and post-hoc change holds for it.
- **The psyche.** What should be held when the question is asked, as assertions in the engine's own terms and never as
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

The match column only names which checks of a model's reading differ from the golden. It never decides an
outcome. The mapper has several thresholds for one check (relevance 0.2 and 0.3, external standards 0.5 and
0.7), so no band can say whether two values give the same state: a relevance of 0.35 counts as "low" here and
is felt in full. A model's reading is judged by the psyche it leaves (section 8, arm R).

- **Numbers only.** A hand reading has an empty narrative and no action targets. The engine prints a
  narrative in place of its own "You feel …" words (`AppraisalPromptSection`), so authored narrative would
  turn arm D into a briefed arm. Replies for other steps cannot all be numbers: a goal needs a description, and
  regulation and coping carry a narrative, which the engine can print. Words the engine takes from a hand reply
  are not its own, and arm C does not count them (section 8).
- **One reading for each moment the engine is shown**, the moment under test and every past event (section
  4.1).
- **All ten checks, and nothing else.** The build fails on a missing or unknown key. The engine drops what it
  cannot read and fills in its own default: a missing still-to-come gives fear or hope their full weight.
- **What both forms are shown is read the same in both** (the moment, when it is not what flips, and every
  past event they share), unless the golden claims that the flipped thing changes how it is read. Such a
  reading is **typed**: the difference is in the author's hand, so B and D show only that the engine carries a
  different reading through. They are not evidence that it carries the past, the make-up or the time. Only R
  and E are.
- **A claimed difference must be one the reader is shown.** B records what the appraisal step is given each
  time. Where it is given the same thing in both forms and the golden reads it differently, the cell fails B:
  no reader could tell the forms apart, which is link 1 not being shown what it needs. Where the reader is
  shown a difference (the relationship, a dated event, a social position, the mood), the differing lines are
  recorded with the reading.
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

**What each arm sends.** The user message is what is in front of the character when the question is asked,
then the question and its fixed words, as the kit's `Entry.user()` does today. It is the same for A, P, D and
E. Only the system prompt differs: the brief for A, the plain history for P, the engine's prompt for D and E.
Neither the brief nor the plain history repeats what the user message holds. Asked at once, what is in front
of the character is the moment, in the words the engine is shown it. Asked later, the moment is part of the
past: the user message holds nothing the golden turns on, the engine observes none of it (section 4.1), and
the plain history gives the moment with its time. The message belongs to a form (a make-up, a past and a
moment), so a flip of the moment or of the time can give two; `Entry.user()` today holds one for both forms.

**Plain history** is rendered by one template, written once and used for every cell, from the same entry
fields that prime the engine: the character's name and make-up values, each past event (when, what happened,
who was there), what is dated ahead, who is present now, and the time now. It is everything the engine was
given and nothing the engine derived, so a flip of the make-up or the past shows in it. The build fails when an
entry field that primes the engine is not rendered. Nothing is composed by hand, and no reading or feeling is
included.

**Names in code.** The letters are this document's. Each arm has one recorded name of its own: B `psyche`, C
`prompt`, R `reading`, A `briefed`, P `plain`, D `engine`, E `whole`, and the diagnosis run `diagnosis`. The
name says who read the moment (the author's hand for B and D, the model for R and E), so no second field does.
`emergent` stays the name of the GB entries' engine arm and its results, which is none of these: its reading is
a stand-in and it is shown no moment. `KitChecks` and the results table take these names and no others.

**Reading an outcome.** The pass rules are in section 8.

| Outcome | It means |
|---|---|
| A fails, is unclear, or its control moves | The question, the words or the model cannot show this. The cell is excluded at that model and listed as excluded. |
| B fails | The engine's update, keeping or recall is not what the golden says. No call is needed to know it. The cell counts against the engine. B tests the engine given the reading, so an author's error in the reading lands here too; the reading changes only as section 3.3 allows. |
| C fails | The engine holds it and does not say it, or says it as a number or a fragment. It does not stop D, since a model can read a number: GB-001 passes on sonnet and opus with the level of the want for company printed as a number. |
| D fails, B passes, C fails | What the engine holds did not reach the model. |
| D fails, B and C pass, the diagnosis passes | The rest of the prompt competed with the words under test. |
| D fails, B and C pass, the diagnosis fails | The model does not follow the engine's words. |
| D fails, B and C pass, the diagnosis is unclear | The fault is not placed, and no engine change is made on it. |
| D's pair passes and its control moves | The engine's words move the reply where the flip has no bearing. D is not specific, and no diagnosis is run. |
| D passes, E fails, R fails | The reading step: misread, or not shown what it needs. |
| D passes, E fails, R passes | The readings left the right psyche, so the loss came after them: most likely the model's narrative printed in place of the engine's words. |
| E passes, R fails | The reply came out right without the state the golden claims, carried by the narrative or by the moment itself. The E pass is reported with R's fail beside it and is no evidence for the engine's state. |

E differs from D in two ways. A model returns a narrative and the engine then prints it instead of its own
words (#1423). The appraisal step is also shown no memory of the character's (#1424), so a past that has to
act through the reading is expected to fail E unless it reaches the step another way (the relationship, a
dated event, the mood).

**The prompt sent.** D and E send what a host sends: the engine's system prompt
(`CognitiveSystemPromptRenderer`) followed by its prompt sections, and C reads the same text. An entry records
who is present at the moment, since a person is described only when present. For a character held as values,
the system prompt adds the name and the frame of the mind. It describes personality only from a disposition
profile, so make-up held as axes and facets is never put in words: C records the brief's sentences that are
missing for that reason, and make-up reaches D only through what it does to strengths and wants. GB-001 to
GB-004 keep their sections-only prompt; whether their emergent arm changes stays the open item in `TODO.md`.

**The diagnosis run** is made only when D's pair fails with B and C passing: D's prompt with every line that carries
nothing in the brief removed, 40 calls. It passes, fails or is unclear by the pair rule of section 8, with no
control and no repeat, since it moves no result. It says where the fault is and never turns the cell into a
pass.

### 4.1 Priming

A past is given as events only: when, what happened and who was there, as an onlooker would put it ("the boat
went over; W was under a long time"), what the character said or did included. No feeling and no meaning
goes in ("W is terrified of boats" belongs in the brief). No remembered text is written by hand, filled into
slots or scripted (`decisions.md`, D11).

Each event is put through the engine at its time, and the engine records it by one rule: the event as given,
with what was felt taken from that moment's appraisal. One writer serves a past given at the start and an
event met during a test. **The engine has no such writer** (#1427); today a host composes each memory, and an
ordinary one is stored with no feeling. A cell whose golden needs a past event recalled or said waits for it.
One that needs only what a tick itself leaves (habituation, a held fear, mood, trust) can run without it.

Priming is a timed list of things a host does, the same in both forms except for what flips, and every cell is
built in this order, so that the same person is the same person in every cell.

1. **A first tick with no past.** The engine's cold-start seeding runs here and nowhere else: it is skipped
   once the character has any experience stored.
2. **Past events**, each a tick with its time, who is there and what happened, then the exchange it was part
   of. What an event leaves depends on the time since it, so the entry states the gaps. Its appraisal is that
   moment's reading: by hand in B and D, by the model in R and E.
3. **What is dated ahead.** The character learns of it as a past event, and the host gives what is scheduled
   and when. The dated node's pleasure comes from that event's appraisal, never from a number set in the
   entry. The same writer has to do this (#1427).
4. **The moment**: a tick with the observation and who is present. It is the last thing the engine observes,
   and it has a reading. Nothing is recorded as said or done before the prompt is read.
5. **The asking**, when it comes later than the moment: the stated time passes, one tick is made with no
   observation (`Engine.tickBeside`) and the prompt is read. The asking is never an observation: it has no
   reading, R makes no call for it, and the build rejects a reading for it. Asked at once, there is no second
   tick.

A tick that observes anything replaces the whole appraisal before it (#1430). So the feelings an asking finds,
and the fear or hope that news is set against, come from the last thing observed: a feared or hoped event is
the last one observed before its news, unless it is dated, when the calendar holds it. The tier 2 rows test
what fades while nothing else is observed. What a later, unrelated moment leaves standing is not a row until
#1430 is decided. A tick with no observation also drops the gut feeling the moment raised, so a later asking
cannot claim that what was recalled is in the prompt.

Before any assertion is read, the harness checks that each operation landed: where the cell needs an event's
memory it is there, the exchange is recorded, the dated node is visible, the reading arrived as written. A failure here is a fault in
the harness, and the cell is void until it is fixed. Whether trust then moved, or a memory came back, is an
assertion about the engine and counts for or against it.

In R and E a model reads every moment the engine is shown, past events included.

The engine's prompt may quote a remembered event word for word, and plain history holds the same words. That is
the engine's recall at work, so it stays in D and E and is not treated as a fault of the comparison; C records
which sentences of the prompt quote an event.

### 4.2 Chains in R and E

Each trial is its own chain: a fresh engine, the same priming, its own readings and other model replies, sampled
for that chain and shared with no other, and, in E, its own reply to the chain R made (section 8). A form has 20
chains, not one reading sent 20 times. Every raw reading is kept with the values it produced. A reading whose
call fails, that is malformed or that lacks a check is not a reading: the chain is void, never "nothing felt". The first two are known as section 2 says.
That all ten checks are there is the kit's own check, since the engine fills in what is missing (section 3.1).
The budget is checked before the run, and running out stops the run.

## 5. The grid

Here a *mechanism* is one of the engine's cognitive models, and *model* means the language model.

| Axis | Values | Source |
|---|---|---|
| Behaviour | Each thing a mechanism is meant to do, with the one flip that tests it | The rationale's own statements (sections 2 to 11) |
| How many at once | One; two that agree; two that conflict; many over time | |
| What is asked | A feeling; a choice; an unprompted act; what changes after it | |
| World and person | Seed house; a range of worlds and people; the game house | Section 7 |

A behaviour belongs to one mechanism (appraisal, mood, the CAPS network, regulation and coping, dissonance,
situational personality, theory of mind, memory and knowledge, curiosity and recurring thought, goals) and is
tested by one of the four flips of section 2. Both are therefore columns of the behaviour, as its tier is, and
not axes of their own; a behaviour tested by two flips is two rows.

Three words, used in this sense throughout:

- A **cell** is one point on these axes. It is what the denominator counts.
- An **entry** is one written sample of a cell. A sampled cell has one, so the text often says "cell" for the
  entry written for it; a second wording of a cell (section 7) is a second entry of the same cell.
- A **run** is one entry on one arm, with a model, a word order and a draw. These say
  how a cell is run, not what it is, and are not counted in the denominator. The models are haiku, sonnet and
  opus (`cognitive-tck/roles.yaml`).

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
asked, in two settings, which are the seed house and one world and person drawn by the rule of section 7.

**Tier 1 is 9 behaviours in 2 settings: 18 cells.** Tier 2 is 13 behaviours: 26 cells.

### 5.1 Tiers 1 and 2, listed from the rationale

Read 2026-12-22 from sections 2.2 to 2.5, 2.7 and 3 of the rationale. "Basis" is the rationale's own label
where it gives one; for the rows from the table in 2.2, which has no single label, it is the published model
that table names for the row. The rationale calls every threshold and size a design choice.

A row is one statement that one pair can show false. Where the flip is itself the difference in outcome (good
or bad news, could or could not), one pair holds both outcomes. Where the flip is something else (feared or
not), each outcome is its own row.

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
| 2 | A held fear met by a good outcome gives relief | Feared before the good news, or not | past | published model |
| 2 | A held fear met by a bad outcome is confirmed | Feared before the bad news, or not | past | published model |
| 2 | A held hope met by a good outcome gives satisfaction | Hoped for before the good news, or not | past | published model |
| 2 | A held hope met by a bad outcome gives disappointment | Hoped for before the bad news, or not | past | published model |
| 2 | The same stimulus again draws a weaker response | First time or thirtieth | past | published finding |
| 2 | A habituated response recovers when the stimulus is withheld | Met again at once or a day later | time | published finding; the recovery half-life is unsourced |
| 2 | A bad dated event is dreaded now, more strongly as it nears | Tonight or in five days | time | published finding |
| 2 | A good dated event is hoped for now, more strongly as it nears | Tonight or in five days | time | published finding |
| 2 | A dread about a dated event is lifted by good news of it | Good news heard before the date, or not | past | published finding for the anticipation; the settling rule is unsourced |
| 2 | A hope about a dated event is lifted by bad news of it | Bad news heard before the date, or not | past | published finding for the anticipation; the settling rule is unsourced |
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

A remembered event carries what the engine appraised (section 4.1), so none of the seven reaches a memory
either. The rationale states no behaviour for them, so they are not rows of tiers 1 and 2. Those about other
people are listed with tier 5, and the expected result of arm B for them today is "no place".

**Recall into the moment** does not work on a lexical store (#1426): the whole observation is the search
question, so a memory comes back only if it holds every word of the moment, and on SQLite a full stop, a
comma or an apostrophe makes the search throw. A cell that needs recall is **not run**, blocked by #1426 and
#1427. When it runs, it runs on a deployed store, never on the in-memory substring double, and the store is
named with the result. Until #1426 is fixed every other cell runs on the in-memory stores: on SQLite the search
would throw at any punctuated moment, and by section 2 the arm would fail for that whatever its behaviour.

**Mood is not said.** With an appraisal step configured the engine prints no mood section
(`CognitionCore.promptSectionsInternal`), so once the emotions of an event have faded nothing in the prompt
carries it (#1429). A row whose forms then differ only in mood, mood decay among them, is expected to pass B
and fail C and D.

### 5.2 The other mechanisms

Listed by the rationale's sections, with the tier where each is enumerated when that tier opens, not before.

| Mechanism (rationale section) | What it covers | Tier |
|---|---|---|
| Memory and knowledge (9) | Forgetting, confidence decay, graduation of experience into belief, reflection and temporal focus, strategy learning, superseding, retiring | 3 |
| Curiosity and recurring thought (10), goals (11) | Curiosity, recurring thought, affiliation, goals | 4 |
| Theory of mind (8), and trust, acquaintance and familiarity (10) | One other person | 5 |
| Regulation and coping (5), dissonance (6) | When regulation happens, choosing a strategy, coping, effects, who regulates | 6 |
| CAPS network (4), situational personality (7), personality across mechanisms (2.6, 2.8, 2.10, 2.12) | Settling, competition, attractor strength, learning, disposition | 7 |

Tier 3 starts with two things known to stand in its way. Its recall cells are not run until recall into the
moment works and the memory writer exists (#1426, #1427, section 5.1). And a distant past is put through the
engine at its own date (section 4.1), so it has to survive years of simulated forgetting, which is a test of
its own.

## 6. The order of building

1. **Start at the smallest cell:** one model, one behaviour, one thing held, a feeling asked.
2. **Turn one axis at a time.** A composite cell lists the cells it is built from, each from a lower tier or
   with fewer things held. It opens at a model when every one of them **holds** there: B passes, and D passes
   with its control and its repeat. A cell with a typed reading (section 3.1) holds only when R and E pass
   there too, each with its control, and E with its repeat, because B and D carry the author's difference.
   Unclear does not hold.
3. **Predict each composite from its parts** before it is run. Whether parts compose as the engine says they
   do is a result of its own.
4. **When a golden and a design value disagree, nothing is tuned.** The term goes through the provenance
   process in `CLAUDE.md`: name the human measure, read the sources, write the predictions, test the
   candidates in the scripted pipeline, and only then a real-model run.
5. **A fault is placed before it is fixed** (below). A fix is a rule that applies the same to any person and
   any event: nothing in the engine, the kit's host or a character file carries knowledge of a kind of person
   or of situation.

**Three kinds of engine change** (`decisions.md`, D12), each found by its own check:

| Kind | What is wrong | Found by |
|---|---|---|
| Propagation | A value the engine holds does not reach a later step or the prompt | B and C, no calls |
| Composition | The value is in the prompt as a number, out of order or buried among the rest | C, then D: the diagnosis run passes |
| Emphasis | The prompt says it plainly and the model still does not act on it | A against D, where the diagnosis run also fails |

Emphasis is changed only for the third kind, and is measured. For each facet a make-up pair flips that facet
alone: A's difference is what the model can show when told plainly, D's what survives the engine's wording.
The measure makes its own runs, two of A and two of D with D's control, each summed to counts out of 40. On
the summed counts the control holds at a difference of 6 or fewer either way and moves at 16 or more. These runs
change no cell's result. A is measured once for a facet and a model, since it does not depend on the engine; D
and its control are measured again after each change.

| D's difference less A's | D's control | The change |
|---|---|---|
| Any value | moves | Has gone too far |
| 7 or more | holds or unclear | Has gone too far |
| From −6 to 6 | holds | Has **reached** A, and stops |
| From −6 to 6 | unclear | Is not settled |
| −7 or less | holds or unclear | Has not reached A |

The margins are engineering choices. Where A is near its ceiling, D cannot stand above it, and only the control
shows that a change has gone too far. A change is a rule over a facet for every character, never over a
situation, written with its prediction before the run. It is then confirmed at first run on new cases, check C
is rerun for every entry, and it is recorded for each model as `own experiment`. A facet that A cannot show is
not judged in D with that question.

A tier is **open** when its behaviours and sampling rule are committed. It is **done** when every sampled cell
has, on every arm the run plan names, an outcome that counts (section 8), and no further engine change is
planned for its behaviours. Done does not mean passing.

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
moment shown, and so is neither arm D nor arm E. The emergent results of GB-001 and GB-002 were obtained with seven
hand-written memory lines (`EnginePrompt.SITS`); they stand as recorded and are labelled so. None of the four
counts in a tier's denominator. When tier 8 opens, grid versions are written as new cells with a four-part
golden. They are not rewritten into the grid's form: an entry with a result is not edited, and a golden written
after the results would be post-hoc. The loader, the arm names and the results table are shared. The levels
table in `cognitive-tck/README.md` counts how many things are held, which in the grid is the "how many at once"
axis; the known person, personality and hidden aims that its levels also name are behaviours and make-up here,
so a cell has no `level:`.

## 7. Settings and casts

The settings are a range (`decisions.md`, D6). Worlds are chosen to differ on stated dimensions: company, the
tie between people, who has say over whom, what is at stake, whether anything is hidden, how long the shared
past is, and more. The range holds people who work alone, a workplace team, a circle of friends, a family
outing and the game house. `2026-12-22-worlds-moments-people.md` lists the dimensions, the worlds, the kinds of
moment and the people, and the rule for drawing from them (its section 6). Two settings are fixed:

- **The seed house.** W and mara, as now. The plainest setting, and the one with results.
- **The game house.** A hidden-role game in the Traitors format: a few players secretly set against the rest, a
  murder each night, a vote each evening, a mission each day, an interview room. One cast with a shared
  history; a role that makes what is held differ from what is said; dated events; a counterfactual for every
  event (who was murdered, who voted which way); and a place where "how does that make you feel?" is part of
  the world. `docs/HANDOVER.md` section 8 names it as where emergence is to be proved.

A cell of the catalogue that varies a whole world or a whole person is a pair only where the difference is one
of the four things of section 2. Otherwise it is read, not scored.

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
the engine's commit and is never overwritten. A fix made after a failure is stated as a general rule and is
confirmed on cases written after it, not on the case that failed.

**What counts as passing at first run.** A batch is run at one committed engine, on every arm its gates allow,
before any change made because of it. A case **passes** when arm E passes: pair, control and repeat. This is
stricter than the "holds" of section 6, which opens a composite. The share reported for every batch is the cases
that pass, out of the cases drawn less those arm A excluded, for each model on its own. Beside it stand the
share that passes B (no model) and the share that passes P (no engine) over the same cases. A case that fails,
is unclear, is unreadable, did not repeat or could not be run (waiting on an open issue) does not pass; the number of each, and of the
excluded, is stated with the share. A cell replaced because arm A failed, and run at the same commit, stands
for its case; no other replacement does. A case first run at a later commit is reported with that commit and
does not change its batch's share. The claim this supports is "passed at first run on this many new settings
and people".

**The game's own words** may be used. The model knows the rules, not the cast; in a pair what it knows is the
same in both forms, so it can hide a difference and cannot make one. Two cautions: a cell whose golden is what
the role alone predicts shows nothing, and the role may overpower the make-up, which a pair shows as no
difference. A few cells are run in two wordings, the format's and plain ones, to measure it. Family and
friendship worlds carry defaults of the same strength (people are kind to their children, friends forgive).
The catalogue's rule that a cell is discarded when its golden is what anyone would do (its section 6), and the
caution about roles above, apply where the default would override the flip: the same answer in both forms
whatever flips. They do not remove a cell whose two goldens are the ordinary ones, such as joy at a good
outcome and distress at a bad one. Arm A catches what slips through.

**Sample cells** (illustrations only; each needs its golden written and its basis labelled). They have been
in view while the design was checked against the engine, so none counts towards a batch's first-run share.

| Tier | Setting | Moment | Pair | Flips |
|---|---|---|---|---|
| 1 | Baker | Opens the oven | Batch risen, or collapsed | moment |
| 1 | Seed house | The seedlings are dead | The new hand left the vent open, or frost | moment |
| 1 | Game house | The day's mission | The raft reaches the buoy, or sinks short | moment |
| 2 | Baker | The batch collapses | Asked at once, or an hour on | time |
| 2 | Baker | The batch collapses | Asked at once, or next morning | time |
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
model's reading (rationale 2.6), so only R and E test it.

Two faults already listed in `docs/research/STATUS.md` (#1411) bear on tier 4: any recorded exchange meets the
need for company in full, and nothing an act does lowers curiosity. A cell that turns on either, the porter's
"two nights alone, or a night among the staff" among them, is expected to fail B until they are fixed.

## 8. Measurement and analysis

A reply ends in one of a few fixed words; that is what is counted. No model judges a reply. The word is the
kit's measuring instrument, not the engine's act-selection step, so #1411's open decision does not change how
tiers 1 to 3 are counted. If #1411 has the need levels choose the act, tier 4 gains a step between psyche and
response that is checked with no model call, and its pass rule is written then.

**Arm B passes** when every assertion of the golden psyche holds in both forms. There is no "unclear". There
are four kinds of assertion, and the build rejects any other.

- **Felt or not.** "Distress": that emotion is held at 0.05 or more when the question is asked (the engine's
  own floor for what is felt). "Not fear": it is below that.
- **Higher, lower or level**, for the strength of a feeling or of a dread or hope, for mood, a want, or how a
  person is held, than before the moment or than in the other form (the golden says which). Higher and lower
  mean the two values differ by 0.05 or more in that direction, level that they differ by less. The 0.05 is an
  engineering choice of the kit.
- **Recalled or not.** The named memory is, or is not, among those the store returned on the moment's tick,
  recorded at the store. Whether its words reach the prompt is C's question: the engine cuts recalled text
  short.
- **Held ahead or not.** The named dated event is, or is not, anticipated, as a hope or as a dread.

Feelings the golden does not name are reported and not judged.

**Arm R passes** when both of these hold.

- In each form, at least 16 of the 20 chains leave a psyche that meets every assertion about one form alone:
  felt or not, recalled or not, held ahead or not, and higher, lower or level than before the moment.
- Every assertion that sets one form against the other holds over every pairing of a chain of one form with a
  chain of the other, 400 pairs. Each pair is compared as arm B compares two values, a feeling or a dread or hope
  that is not held counting as zero. The share is the pairs in which the first form is higher, plus half of those
  that are level. At 0.7 or more the first form is higher, at 0.3 or less it is lower, and in between the two are
  level. The two forms' chains are independent samples, so no one pairing is singled out.

Where the readings do not vary, the second rule gives arm B's answer. For a yes-or-no value its 0.7 is a
difference of 8 chains in 20, the bar a pair of replies has to clear. How often each check of a reading matched
the golden's level is reported and does not gate. The 16, the 0.7 and the 0.3 are engineering choices.

**Arm C passes** when the engine's prompt says in words (`said`, the constructs audit's term) every assertion
that differs between the forms, and says nothing the golden denies. A person judges it and records the words
quoted from the prompt. Words a hand reply supplied are not the engine's saying and do not count. Every
sentence of the brief is still set against the prompt and recorded, and so is
every line of the prompt that carries nothing in the brief (a want, a goal, a hedge). The quoted words are
then build assertions, as in `EngineHoldsTest`, so a changed engine cannot leave an old judgement standing.

**A pair on A, P, D or E.** The present rule, unchanged: of 20 replies a form, a difference of 8 or more in
the expected word passes, 3 or fewer fails, between is unclear. Both counts are reported with intervals.

**What counts as a reply.** A trial is one the model answered. A transport error or a void chain is not a
trial: it is drawn again, at most twice, and a form still short of 20 leaves the cell with no result. A reply
that ends in none of the fixed words, a refusal included, is a trial counted as `none`, and the `none` count
of each form is reported. More than 2 in either form of a pair or a control spoils that draw: a missing word
must read neither as a difference nor as no change. A spoiled pair is always drawn once more, as part of the
same run and whatever its counts showed, so nobody chooses whether to try again. Spoiled twice, it is
unreadable. The 2 is an engineering choice.

**Outcomes.** Each cell, arm and model ends in one of these, written as a row with its reason.

| Outcome | When | Counts towards done | Run again on the same engine |
|---|---|---|---|
| pass, fail, unclear, did not repeat | By the rules of this section; fail also on an engine failure (section 2) | yes | no |
| excluded | A fails, is unclear or its control moves at that model | yes | no |
| stopped | An earlier arm it depends on (section 4) failed, was unclear, did not repeat, excluded the cell or was unreadable | yes | no |
| unreadable | A pair or a control is over the `none` limit in both draws | yes | no: new words are a new entry |
| no result | A form is short of 20 after its redraws | no | yes: nothing was measured |
| void | A check of the kit failed (a precondition, an undeclared call, a reading not delivered), or an engine failure did not come back on replay (section 2) | no | once the kit is fixed; at once for a failure that did not come back |
| not run | The entry names an open issue that blocks it | no | when the issue closes |

An arm behind one that is `no result`, `void` or `not run` takes the same outcome. Only a check of the kit
voids a run, never a person.

**The control** is a second pair inside the cell. It keeps the pair's request and words and takes away the
flip's bearing on what is claimed. The **claimed difference** is the assertions of the pair's golden that
differ between its forms. The control has its own golden (brief, reading, psyche and response, written and
committed with the pair's). For each assertion of the claimed difference it says what both of the control's
forms show instead ("no relief", "distress level"), so the difference does not arise. Other things may differ
between its forms, and are not judged. It is built in one of four ways, and the cell says which:

| The flip acts | The control | Example |
|---|---|---|
| Through the moment: the moment is what flips, or the flipped thing shows only when a moment calls on it | Another moment on which the flip has no bearing. For a moment flip, two moments that differ only in something that should not matter | Capsized or not: the trip is to the pictures, not water skiing |
| Through something held that stays whatever the moment is (a fear, a hope, a confidence, a habituation, a lasting condition), and the claim is about a feeling, a dread or hope, or how a person is held | The same flip about another object: another matter for a feeling, a dread or a hope; another person for how someone is held | Feared before the news or not: the fear is about something else, and the same news comes |
| Through something held, and the claim includes mood or a want, which are about nothing in particular | The same flip made of something of no value to the character, with the same moment | A condition that holds or has ended, over a thing the character does not care about |
| Through a time or an amount | The same moment, with both forms where the golden says the value makes no difference | The unmasking five weeks or six weeks off, not tonight or in five days |

A moment alone cannot serve the last three: a nearer dread is a stronger dread under any moment, so a control
built that way would fail a working engine. Another matter cannot serve a claim about mood or a want: a second
condition lowers mood as the first does. The build rejects it for such a claim, and rejects a claim about how a
person is held whose control keeps the person. The second kind is a real test of the engine, which today takes
relief and satisfaction from the previous appraisal whatever it was about (#1428): those cells are expected to
fail their control on B until that is settled.

On B the control passes when its golden psyche holds, at no cost, and a cell whose pair passes B with a
control that fails has failed B. On the model arms the control is run when the pair passes. On R it holds when
the control's golden psyche passes by arm R's rule. On A, P, D and E a difference of 3 or fewer
either way **holds**, 8 or more **moves**, between is unclear. An arm passes only when its pair passes and its
control holds. A control that moves makes the arm "not specific", which is a fail. A passing pair with an
unclear control leaves the arm unclear.

**A repeat.** A pass on D, E or P is run again, pair and control, on fresh samples with the words offered in
reverse order. It stands only if it passes again; otherwise it "did not repeat" and is not a pass. With
hundreds of cells some pass by chance. So that a gain is always taken from equal samples, when one of the two
sides being compared passes its first run, the other side's pair is run a second time as well. That second run
adds to the gain and cannot turn a fail into a pass. Nothing else is run again to score a cell. The emphasis
measure of section 6 makes runs of its own.

**A fresh sample is a different call.** A chain's calls and the reply that ends it are cached under different
keys.

| Call | Key | New draw |
|---|---|---|
| In a chain (a reading, another model step) | entry, form, who reads the moment (hand or model), trial number, place in the chain, chain draw. No arm and no word order | for a void chain, and for a repeat |
| The reply | arm, entry, form, trial number, word order, reply draw | for a reply lost in transport, a spoiled pair, and a repeat |

So E replies on the very chains R judged. A spoiled pair keeps its chains, since the `none` limit is about reply
words. A repeat of E draws new chains, and R's assertions are computed on them and reported; they change no R
outcome. The control's two forms are not the pair's. Without the form in a key, or the arm in a reply's, two
that happen to send one prompt share their answers and read as exactly alike; without the entry, two cells with
one moment share readings and are not two pieces of evidence; and without the place in the chain the first and
the thirtieth meeting of one event can share a reading.

The arm, the reply draw and the word order are part of the name of a reply's data file and of its result row,
the chain draw of a chain's, and a reply's row names the chain it answered. The request holds its words in one marked place, which the runner fills in either
order. A data file is never overwritten, a failed call is never cached, runs that write results take a lock, and
a repeat made the same day is recorded and not dropped as a duplicate. Each row carries the date the reply was
given, not the date the row was written. The runner does none of this today.

**The engine against plain history.** The gain is the engine arm's difference minus P's, each summed over its
two runs, so out of 40 a form. A side **passes** when it passed and repeated.

| Condition | Result on the cell |
|---|---|
| The engine side passes and the gain is 16 or more | The engine adds |
| P passes, and the gain is −16 or less or the engine side was stopped by a fail of B or D | The engine loses |
| Either side passes and the gain is between −6 and 6 | No gain |
| Neither side passes | Not answered |
| Anything else | Unclear |

The comparison a claim rests on is **E against P**: both start from the same record. Where E did not run
because B or D failed, the engine side did not pass. Where D was unclear or did not repeat, E did not run and
nothing was settled: if P passes, the cell is "unclear", not a loss. A D that did not repeat is not a fail
here, since one of its two runs passed. A side that is unreadable gives no gain, so the cell is "unclear" if the
other side passed and "not answered" if not. A cell with a side that is void, not run or without a result is in
none of the five rows and is counted beside them. The gates can only count against the engine (E might
have passed on the model's narrative where D failed), which is the side an error should fall on; each tier
reports how many cells each gate stopped. The same table read for D against P says what the
engine would add if its model steps were answered correctly. It is not reported for a past, make-up or time
flip that has a typed reading (section 3.1), or a hand reply that differs between the forms, since D was handed
the difference. A tier's
result is the number of its cells in each of the five rows, and the prediction of section 9 is that "adds"
less "loses" rises with the tier. No mean gain is taken over only the cells where the engine's arm ran.

**Calls, a cell and a model.**

| Arm | Pair | Control, after a pass | Repeat of both |
|---|---|---|---|
| A | 40 | 40 | none |
| P | 40 | 40 | 80 |
| D | 40 | 40 | 80 |
| R and E | 80 | 80 | 160 |

A cell that passes everything costs 720. A diagnosis run after a failed D costs 40. A side that is run again
only for the gain costs its pair: 40, or 80 for R and E. The emphasis measure costs, a facet and a model, 80
for A once and 160 for D and its control after each change.

**What a result records.** Every run of B and of C is a row, like a run of a model arm: the cell, arm,
outcome and its reason, date, the hash of the entry, the engine's commit (none from an uncommitted tree), the hash of the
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

**Does not exist:**

- Recall into the moment (#1426). Stored experience reaches a tick only through a search that a lexical store
  cannot answer.
- A writer for the engine's own memories and dated events (#1427). It is an engine change, not part of the kit,
  and cells whose past must be remembered or that look ahead to a date wait for it.
- A report of the failures the engine catches (#1431), and of each model step as answered, declined or
  malformed, with a reply that declines for coping and regulation (#1446). They are engine changes too, and
  every run of B waits for them: without them a step that failed looks like a step with nothing to say.

**Also depends on** open items of `TODO.md`: seeding from `characters/` (item 1 below), a model for each of
the engine's model calls (arms R and E), and the encoding re-run, which is placed first.

**To build, in this order. None of it needs a model call.**

1. Seed the engine from `characters/`: make-up values and names, and no memory, fact or feeling. What a
   character knows, of people or things, comes from past events (section 4.1); the prose on relationships and
   `knows_about` and the `feels` lines in a character file are for the brief only. `W.yaml` gives no
   personality yet, and a cell cannot use a character until it does. Briefed, engine and plain-history arms then
   start from one person.
2. `behaviours.yaml`, and a cell entry under `cognitive-tck/cells/`: behaviour, world and person, things held,
   what is asked, character, past events (when, what happened, who was there), what is dated ahead, the moment,
   when it is asked about and who is present, request and words, the two forms, the control with the way it is
   built, the golden of each with basis, who answers each of the engine's model steps with any hand reply, for
   a composite the cells it is built from, and where they apply `replaces`, the reason a cell was retired and
   the post-hoc mark. `characters/` is shared with the GB
   entries; `level:` stays with them.
3. Checks for cells in `KitChecks`: forms differ in the flipped thing only, for the pair and the control; a
   reading has all ten checks, each on the scale; an asking has no reading; every assertion is of one of the four
   kinds; the control is built in a way that suits what it claims (section 8); every model step has a declared
   answer; basis recorded, for hand replies too; the plain-history template renders every field
   that primes the engine;
   the golden brief carries `constructs:`; a replaced cell is retired with a reason; a replacement whose
   reading, psyche or expected words changed after an engine result is marked post-hoc; tier counts and
   register coverage.
4. The kit's engine as a host: the operations of section 4.1, which `Engine` does not have (it records an
   exchange with every moment it is told of); its model steps taken as a constructor argument (it builds
   `ScriptedSeams` itself today); the rules for model calls of section 2; the whole prompt; a record of
   what the store returned, of what the engine reports as failed and of how each model step ended; and an
   embedded deployed store. For that,
   `SqliteMemoryStore` needs a constructor (only CDI can build it) and an injected clock and id source, as
   `InMemoryMemoryStore` has: it stamps records with the machine's time, so a dated past would be stored as
   written today. Then a probe of this path with no model, on a scratch case that will never be a cell.
5. The record: rows for B and C, the outcomes of section 8 with their reasons, the entry's hash, the engine's
   commit, the prompt's hash, the stale check.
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
- **The gain is noisier than a pair.** It is a difference of differences. Over two runs, 40 a form, its
  standard deviation is up to 6.3 counts against a threshold of 16 (binomial, worst case); from one run it would
  be 4.5 against 8. A single cell's gain is still modest evidence, and the tally over a tier carries the claim.
  Emphasis, A against D, is measured the same way and carries the same noise.
- **Arguable goldens** (two memories that disagree). Marked `contested`, or left out, by the owner.
- **A cell can stay closed on noise.** At 20 a form a true difference of 0.40 passes a little over half the
  time, and passes twice running about a third of the time (normal approximation to the binomial). The gate
  errs on the side of caution; the tally says how many cells did not repeat.
- **What arm R can see.** In simulation (normal values on a 0.05 grid, spreads assumed and not measured from a
  model), two forms with no real difference read as level 97 times in 100 and as higher 1 or 2 in 100. A real
  difference as large as the spread of the readings is read as higher 3 times in 4, one of two thirds the spread
  4 in 10. A working engine that moves them by two thirds of their spread or less mostly fails R.
- **Calls.** Tier 1 is 18 cells: 3,600 calls a model for the four pairs if every cell clears every gate, and
  12,960 with every control and repeat. Tier 2 is 26 cells: 5,200 and 18,720. Past events read by a model add
  to both. The kit's default budget is 450. A run plan names its cells, so the owner sees the number first.
- **Feelings last only until the next observation** (#1430). The time cells measure fading under a silence
  that a host does not guarantee, so a pass there says nothing about a character spoken to in between.
- **Priming against briefing.** An event "as an onlooker would put it" is still worded by the author, and where
  what happened ends and what it meant begins has to be decided per entry.
- **What the writer holds back.** Until #1427 exists, part of tier 2 (what looks ahead to a date) and the cells
  of later tiers that turn on a remembered past cannot run. They stay in the tier's denominator as not run.
- **Cases are written by someone who knows the engine**, and lean towards what it can do. A batch rule stated
  first and unused settings and people limit this; cases from someone who has not seen the engine, or from
  published vignettes, would be stronger.
- **The kit's documents** (`README.md` levels, `ORIENTATION.md`, `TODO.md`) change only when this is agreed.

## 12. Out of scope

- A multi-agent harness (#1420).
- A host for the game (#1419). The tier 8 game cells depend on it.
- The body, attention, time and readiness style of the earlier prose targets, which needed a judge (#1421).
- Fixing what the cells find in the engine. Each fault gets its own issue when found. Those found while
  checking this design: #1422 (pity never fires), #1423 (the narrative replaces the computed emotions), #1424
  (the appraisal is shown no memory), #1425 (a failed appraisal looks like an irrelevant moment), #1426
  (recall into the moment), #1428 (relief on unrelated news), #1429 (mood is not said), #1430 (a new
  observation erases what the last event left). #1427 (no memory writer), #1431 (failures are only logged) and
  #1446 (a model step cannot say it declined) are dependencies, listed in section 10.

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
- `specs/issue-1411-constructs-audit/decisions.md` — the twelve decisions. D10 replaces the held-out setting of D6 and D7; D11 tightens D5 (a past is events only); D12 adds how an engine change is placed.
- `2026-12-22-worlds-moments-people.md` — the range of worlds, moments and people, and the drawing rule.
- `cognition/.../appraisal/AppraisalTickParticipant.java`, `cognitive-index/.../prospect/Anticipation.java` — where the prior for relief comes from.
- The knowledge garden was not searched: its index was not responding.
