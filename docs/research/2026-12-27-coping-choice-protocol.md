# Choosing how to cope: sources, candidates and predictions

Date: 2026-12-27. Issue: casehubio/neocortex#1471. Status: **protocol**. Committed before any candidate rule below
was written or run. Section 6 says what was already known. Results: section 10. One prediction failed; section 11 mends its
cause, and the rule C3 is adopted there.

## 1. The question

The character's personality picks a family of coping strategies (planful, reinterpretation, avoidance, support,
acceptance). Which member of the family should it be, given the situation and the person? Today it is always the first
in the list that the filters leave.

**What the term does:** it names the strategy, or the family, that the coping step is told to use.
**Matching human measure:** which way of coping a person reports using in one stressful event, as a function of how they
appraise that event. Not matching: whether a way of coping does the person good; how much support they receive.

## 2. What was read

| Source | Seen | What it gives |
|---|---|---|
| Marsella & Gratch 2009, EMA, *Cognitive Systems Research* 10, 70–90, section 2.3.5 | full text | When each of its strategies is preferred: the table in section 3. **A model, not a finding.** |
| Gratch & Marsella 2004, *A domain-independent framework for modeling emotion*, section 4.5 | full text of that section (author copy) | Denial: makes a factor behind a negative appraisal seem less likely. Acceptance: "recognition that a negative appraisal is unavoidable". Choice rests on "the ability to control a situation and the likelihood that it will get better on its own" |
| Marsella, Gratch, Wang & Stankovic 2009 (ACII) | method, results and most of the discussion | Test of three EMA strategies in a rigged game; 107 took part, 101 analysed (48 losing, 53 winning). Distancing: time by condition p = .003, as predicted. Resignation: p = .082, "partially supported". Wishful thinking when losing: **not supported** (r = -0.23, p = .11, the other way). EMA "makes no prediction about which of these strategies would be selected and one is selected and applied at random" |
| Hunter & Boyle 2004, *BJEP* (accepted copy) | abstract, method, coping results | 459 children aged 9–14; analyses on those bullied. Those with **no** control used more wishful thinking than those with control, F(2, 168) = 3.70, p < .05. Avoidance: **no** significant effect of control, threat or challenge |
| Dunkel-Schetter, Folkman & Lazarus 1987, *JPSP* | results tables 5 and 6 | 150 adults. Support *received*, not sought: a different measure, so it counts neither way |
| Connor-Smith & Flachsbart 2007 | abstract only (165 samples, N = 33,094) | Neuroticism goes with wishful thinking, withdrawal and support seeking; Extraversion and Conscientiousness with problem solving and cognitive restructuring. The open copy sits behind a browser check and was not read |
| Folkman et al. 1986; Carver, Scheier & Weintraub 1989 | abstracts only | Coping varied with what was at stake and the options for coping; no direction per strategy in the abstract |

**Not found:** a source on confrontation against planning, on hiding what one feels against the other avoidant ways, or
on emotional against practical support *sought*, by situation. Searched on 2026-12-27 by web search, PubMed, Europe PMC
and OpenAlex: a short search, not an exhaustive one.

## 3. EMA's conditions, and what the code does

The predictor cites EMA for its filter: control above 0.6 leaves only the enum's INTENTION strategies, control below 0.3
only BELIEF and DESIRE. The paper sorts strategies into those groups by *what they act on*, and gives the condition for
each strategy separately. The two do not agree.

| Strategy | EMA 2009 prefers it when | Today's filter |
|---|---|---|
| SEEK_INFORMATION | uncertain, changed unexpectedly, control **high** | removed when control is high: **reversed** |
| SUPPRESS_INFORMATION | unambiguous, or control **low** | removed when control is low: **reversed** |
| AVOIDANCE | threat appraised as **uncontrollable** | removed when control is low: **reversed** |
| RESIGNATION | **little** control | removed when control is low: **reversed** |
| PROCRASTINATION | control moderate or low, changeability high | removed when control is low: partly reversed |
| SHIFT_RESPONSIBILITY | control low, and the other had a causal part | agrees on control; the other's part is not read |
| WISHFUL_THINKING | control low; the outcome is pending | agrees on control; pending is not read |
| MENTAL_DISENGAGEMENT, POSITIVE_REINTERPRETATION | control low | agrees |
| PLANNING, SEEK_INSTRUMENTAL_SUPPORT | control medium or high | agrees |
| ACCEPTANCE, DENIAL | not in the 2009 list; described in 2004 | — |
| ACTIVE_CONFRONTATION, SUPPRESSION, SEEK_EMOTIONAL_SUPPORT | in neither | — |

Three further facts:

- Comments in the code speak of "the 16 EMA coping strategies". The 2009 paper describes 12. Eleven of ours are among
  them; five are not. Its twelfth, *make amends* (redress a wrong one has done), has no counterpart in the engine.
- EMA's *changeability* (may it change by itself?) has no input. Our `adjustability` is a different check, and the
  appraisal step never asks for it, so it always reads as 0.5.
- Family scores are held in a `Map.of`, whose order differs between runs of Java. Two families with the same score can
  therefore be resolved differently in two runs.

## 4. Candidates

All leave CAPS first, as today, and leave out a strategy already tried in this episode (#1489).

- **C0**: today's rule.
- **C1**: today's filter, then EMA's condition within the winning family.
- **C2**: no category filter. Each strategy is open when its own condition holds (section 5). Families with no open
  member drop out; the person's tendencies choose among the rest, ties in a fixed order. One open member is named; two or
  more are passed on as the family, with the open members listed, for the coping step to choose from.

EMA itself chooses among open strategies at random. Under C2 the coping step chooses, seeing the whole situation. No
number is invented to rank them.

## 5. The conditions C2 uses

"Low" is control below 0.3 and "high" above 0.6: the predictor's present boundaries. "Pending" is still-to-come at or
above 0.7 and "over" at or below 0.2: the anchors the appraisal step is given. No new numbers but one, marked †.

| Strategy | Open when | Label |
|---|---|---|
| PLANNING, SEEK_INSTRUMENTAL_SUPPORT | control not low | published model |
| POSITIVE_REINTERPRETATION, MENTAL_DISENGAGEMENT | control low | published model; for disengagement also a published finding (direction only) |
| RESIGNATION | control low | published model; the finding is marginal |
| WISHFUL_THINKING | control low, pending | **contested**: for, Hunter & Boyle; against, Marsella et al. |
| AVOIDANCE | control low, pending | **contested**: for, the model; against, no effect of control in Hunter & Boyle |
| SHIFT_RESPONSIBILITY | control low, other-agency at least 0.3 † | published model; the 0.3 is an engineering choice (the "low" boundary used again) |
| SUPPRESS_INFORMATION | over, or control low | published model; reading "unambiguous" as "over" is ours |
| SEEK_INFORMATION | control high, pending, novelty at least 0.7 (the appraisal step's anchor for a surprise) | published model; same reading |
| ACCEPTANCE | control low | published model (2004: "unavoidable") |
| DENIAL | control low, over | unsourced. The model gives no such condition. Ours: a thing over can only be denied, a thing pending can still be wished away |
| PROCRASTINATION | control not high, pending | unsourced stand-in: changeability has no input |
| ACTIVE_CONFRONTATION | control not low, and the confrontation tendency at least the planful one | unsourced |
| SUPPRESSION | the suppression tendency at least the avoidance one | unsourced |
| SEEK_EMOTIONAL_SUPPORT | control not high | unsourced |

HIGH cognitive load keeps its present list. The rule for shame and remorse keeps its present form, and is applied
wherever AVOIDANCE is not ruled out by load. The branch for mild distress (below 0.40) cannot act in a live episode,
because coping starts above 0.6; it is left alone.

## 6. What was known when this was written

- Known by measurement: C0 names 6 of 16, and neither route ever asks for 9 (`ReachabilityTest`).
- Known from the code: the whole of section 3. P1 and P2 are therefore close to deductions, and are worth little as
  evidence for the idea; they check that the rule is written as meant.
- Not computed: any share, for any candidate.

## 7. Predictions

Scripted, no model calls, fixed seed. People are random facets and axes put through the real derivation; situations are
random over every check. Shares are over episodes in which the predictor answers. "Asks for" counts a strategy named, or
listed in a family.

| # | Prediction | Fails if |
|---|---|---|
| P1 | C2 asks for all 16 strategies | any is never asked for |
| P2 | C1 never asks for RESIGNATION or SEEK_INFORMATION, so the filter has to go | either is asked for |
| P3 | **Benchmark** (Hunter & Boyle): C2 asks for WISHFUL_THINKING more often at low control than at high | not more often |
| P4 | **Benchmark** (Marsella et al.): the same for MENTAL_DISENGAGEMENT | not more often |
| P5 | **Benchmark** (Connor-Smith & Flachsbart): with the same situations and all else equal, anxiousness, emotional lability and depressivity raised from 0.2 to 0.8 make C2 ask for WISHFUL_THINKING more often, and for SEEK_INSTRUMENTAL_SUPPORT or SEEK_EMOTIONAL_SUPPORT more often | either is not more often. I expect the support half to **fail**: nothing in the support tendency reads those facets |
| P6 | **Benchmark** (same source): irresponsibility and distractibility lowered from 0.8 to 0.2 make C2 ask for PLANNING more often | not more often |
| P7 | More than half of C2's answers arrive as a family, not as one strategy | half or fewer |
| P8 | A cost: at control between 0.3 and 0.6, a person whose strongest tendency is avoidance is given a different family in more than a quarter of episodes | a quarter or fewer |
| P9 | Control case: shame in a person given to avoidance, at control of 0.3 or more and no load, gives AVOIDANCE under C0 and C2 alike | any difference |
| P10 | The same inputs give the same answer in two separate runs of Java under C2, and not always under C0 | C2 differs |

**Known conflict:** C2 makes avoidance depend on control, where Hunter & Boyle found no such effect in bullied children.
No candidate reproduces both that and EMA. It is recorded as contested, not settled by this test.

## 8. How it will be decided

- C2 is adopted if P1, P3, P4, P6, P9, P10 and the wishful half of P5 hold.
- If the support half of P5 fails, the gap is in how the support tendency is derived. It gets an issue of its own and is
  not mended here.
- P7 and P8 decide nothing. They tell the owner how firm the steer is, and what it costs.
- No boundary is moved to make a prediction hold.
- What a real model does with a family in place of one name is not tested here. That needs a run, and the owner's go-ahead.

## 9. Amendment: the conditions checked from first principles (2026-12-27, before any candidate was run)

The owner agreed to C2 and asked for everything to be checked from first principles first. The check asked two things of
each condition: *what does this strategy act on, and is that thing there?* and *does the check mean what the condition
needs it to mean?* C2 fails in six places.

1. **"Preferred" is not "possible".** EMA's conditions say when a strategy is preferred; C2 uses them to close
   strategies. Between 0.3 and 0.6 that shuts the whole reinterpretation and acceptance families and most of avoidance,
   so nearly everybody would plan or ask for help. Today nothing is closed there. EMA gives no numbers, so where "low"
   ends is ours; shutting a strategy in the middle would be a new claim with nothing behind it. A strategy should be
   closed only when what it acts on is missing, or a source sets it against high control. Preference is the person's part.
2. **Control does not always look forward.** The appraisal step is told that for a wrong the character has done, control
   says "whether they had a choice". For a thing that is over, high control does not mean that anything can still be
   changed, so it must not close the ways of living with it.
3. **AVOIDANCE does not depend on control.** One can stay away from a thing one could have dealt with; that is what makes
   a person avoidant. The only finding read (Hunter & Boyle) shows no effect of control. Under C2 an avoidant person
   would never avoid a problem that can be solved.
4. **DENIAL is not only for what is over.** The 2004 paper's example denies a *coming* effect, and gives no condition on
   control. "Over" was an invention.
5. **SHIFT_RESPONSIBILITY needs something to shift.** If the character had no part, blaming the other is a plain reading
   of events, not coping. It needs a part of one's own as well as the other's.
6. **RESIGNATION needs something to give up.** For a thing that is over, that is ACCEPTANCE.

Two smaller ones. EMA asks for an unknown *and* a surprise before SEEK_INFORMATION; either leaves something to find out.
And comparing a member's own tendency with its family's would deny confrontation to somebody at 0.85 because their
planful score is 0.90; 0.5, the neutral value of the derivation, is a sounder line, and it applies in the same way to all
three members that have a tendency of their own.

**C3**, which replaces C2 as the rule proposed. "Can surely be changed" is control above 0.6 and not over.

| Strategy | Closed when | Rests on |
|---|---|---|
| PLANNING, SEEK_INSTRUMENTAL_SUPPORT | control low | published model |
| ACTIVE_CONFRONTATION | control low; own tendency below 0.5 | first principles (an act on the source needs some hold on it); the tendency unsourced |
| SEEK_INFORMATION | control low; neither pending nor new (each at least 0.7) | published model for the direction; "either" is first principles |
| POSITIVE_REINTERPRETATION | can surely be changed | published model |
| MENTAL_DISENGAGEMENT | can surely be changed; own tendency below 0.5 | published model and finding (direction only); the tendency unsourced |
| WISHFUL_THINKING | can surely be changed; over | contested, as in section 5 |
| SUPPRESS_INFORMATION | can surely be changed | published model |
| PROCRASTINATION | can surely be changed; over | published model for control; changeability has no input |
| SHIFT_RESPONSIBILITY | can surely be changed; own part or the other's below 0.3 | published model; own part is first principles |
| AVOIDANCE | over | contested: the model ties it to low control, the finding does not |
| DENIAL | never | published model (2004): no condition given |
| RESIGNATION | control not low; over | published model; "over" is first principles |
| ACCEPTANCE | control not low, unless over | published model (2004: "unavoidable") |
| SEEK_EMOTIONAL_SUPPORT | never | first principles: it acts on the feeling, and coping starts only from a strong one |
| SUPPRESSION | own tendency below 0.5 | first principles, as above; the tendency unsourced |

A check that was not stated counts as in the middle, and an unstated part in the cause as none.

**Predictions for C3.** P1, P3 to P7, P9 and P10 stand for C3 as written for C2. P2 is about C1 and stands. In place of P8:

| # | Prediction | Fails if |
|---|---|---|
| P8a | C2's cost is real: P8 as written | as P8 |
| P8b | C3 removes it: a person led by avoidance keeps that family at every level of control | ever given another, with no load and nothing tried yet |
| P11 | C3 has a cost elsewhere: a person led by acceptance, at control from 0.3 up and with the thing not over, is always given another family | ever given ACCEPTANCE |
| P12 | Half of C3's answers list three strategies or fewer | the median is above three |
| P13 | WISHFUL_THINKING is never named alone, since DENIAL is always open beside it: it can be offered, not steered to | ever named alone on a first try |

C3 is adopted if P1, P3, P4, P6, P8b, P9, P10 and the wishful half of P5 hold.

P13 matters for reading P1. "Asked for" includes being one of several listed. It shows that a way of coping is open to
the character, not that the character will take it.

## 10. Results (2026-12-27)

200,000 episodes over 4,000 random people, seed 1471, the same people and situations for every candidate, no model calls.
Every share is of episodes that got an answer.

| # | Result | |
|---|---|---|
| P1 | C3 asks for 16 of 16 (C0 6, C1 14, C2 16) | held |
| P2 | C1 never asks for RESIGNATION or SEEK_INFORMATION | held |
| P3 | WISHFUL_THINKING under C3: 17.6% at low control, 14.9% in the middle, 0% at high | held |
| P4 | MENTAL_DISENGAGEMENT under C3: 30.6%, 30.4%, 8.1% | held |
| P5, wishful | 1 of 40,000 to 10,002 of 40,000 | held |
| P5, support | **runs backwards**: 12.5% to 2.0% under C3 (15.7% to 1.4% under C0) | failed, as expected |
| **P6** | PLANNING 4,873 of 40,000 in both groups under C3: no difference at all, and none under C0, C1 or C2 | **failed** |
| P7 | 56.6% of C3's answers arrive as a family (C2 28.6%) | held |
| P8a | C2 gives people led by avoidance another family in 33.0% of episodes | held |
| P8b | C3: 0 of 37,788 | held |
| P9 | 3,814 episodes, all AVOIDANCE under C0, C2 and C3 | held |
| P10 | C3 the same in 5 runs of Java; C0 gave two different answers | held |
| P11 | ACCEPTANCE kept in 0 of 18,349 (C0 35.7%) | held |
| P12 | the median lists two | held |
| P13 | never named alone on a first try. The same is true of DENIAL, SUPPRESS_INFORMATION, PROCRASTINATION, RESIGNATION and SHIFT_RESPONSIBILITY, which the CAPS network cannot name either | held |

Not predicted: C3 gives no answer in 1.9% of episodes (C0 never), because the load leaves only ways that the situation
closes. The coping step then chooses freely.

**Why P6 failed.** The planful tendency is the conscientiousness composite: rule-following and impulsivity. It reads
neither of the two facets P6 varied. P6 therefore tested the derivation, not the choice, and could not tell the
candidates apart. Checking the derivation before writing P6 would have shown that.

**Looked at afterwards, so not a prediction and no evidence for C3:** impulsivity lowered from 0.8 to 0.2 raises PLANNING
under every candidate (C0 3.3% to 21.9%, C1 7.0% to 33.4%, C2 6.3% to 31.3%, C3 2.4% to 20.1%; 40,000 episodes each).

**Why support runs backwards.** The support tendency reads agreeableness and extraversion only. Anxiety raises the
avoidance tendency, which then wins the family.

**Decision.** Section 9 adopts C3 only if P6 holds. It did not hold, so **C3 is not adopted by the rule set here.** The
code is on the branch, tested, for the owner to decide. For it: every other condition of adoption held, and P6 fails
in the same way under today's rule. Against it: the rule was written to be kept, and the benchmark it stood for is still
not reproduced by anything.

**Still open, each its own piece of work:** the planful tendency does not read irresponsibility or distractibility; the
support tendency runs against the finding; no check says whether a thing may change by itself; the model's *make amends*
has no counterpart. Whether a real model picks the ways it is now offered is not known.

## 11. Mending what P6 found (issue #1492; written before the code was changed)

The owner asked whether the miss can be mended. The coping rule and P6 stay as they are. What is mended is the planful
tendency.

**This is a second attempt, made with the answer known.** Once the two traits are read, P6 holds almost by construction.
Passing it then shows that the wiring works, and is no evidence for the coping rule. What carries the change is the
evidence below; the first part of it was in `2026-12-13-personality-terms-evidence-2.md` (2.1, and 2.5 item 2) two weeks
before P6 was written.

**Evidence.** The planful tendency stands for conscientiousness, which goes with problem solving (Connor-Smith &
Flachsbart 2007, abstract). How the three traits stand to conscientiousness:

| Trait | Barchi-Ferreira & Osório 2022 (N = 730) | Watson & Clark 2020, table 5 (N = 405) | Its closest part of conscientiousness, table 9 |
|---|---|---|---|
| Irresponsibility | -.61 | -.56 | dutifulness, -.53 to -.71 |
| Distractibility | -.58 | -.63 | self-discipline, -.62 to -.68 |
| Impulsivity | -.38 | -.50 | deliberation or cautiousness, -.65 to -.76 |

The second is *Personality Traits as an Organizing Framework for Personality Pathology*, Personality and Mental Health
14, 51-75, doi:10.1002/pmh.1458; abstract, methods passages and tables 2, 5, 9 and 12 read. Each trait covers another
part of conscientiousness. The score read only impulsivity.

**Against:** Distractibility goes as strongly with neuroticism (.64) as with conscientiousness, and the authors propose to
drop it from the domain for that reason. They also report that the domain follows conscientiousness better with it (-.70
against -.63 in one inventory, and the same way in the other three). The score here stands for conscientiousness, so it
stays in. **Not found:** a study of these traits and coping directly (Europe PMC and web search, 2026-12-27).

**The change.** `planful = (rule following + carefulness) / 2`, as now, where carefulness was `1 - impulsivity` and
becomes one minus the plain mean of whichever of the three traits the character states. No weight is chosen. A trait not
stated is left out of the mean and not counted as 0.5: absent is not a value. A character who states only impulsivity
keeps exactly the score it had.

**Left alone:** confrontation and disengagement use the narrower composite too, but no source ties either to
conscientiousness, and disengagement already reads irresponsibility in a term of its own, so it would act twice. The same
composite in four other stages of the engine is not touched.

| # | Prediction | Fails if |
|---|---|---|
| Q1 | P6 as written, on the same people and situations: planning rises under C3 | it does not rise |
| Q2 | Impulsivity still counts: 0.8 to 0.2 raises planning under C3, by less than before (2.4% to 20.1%) | no rise, or a larger one |
| Q3 | P1, P3, P4, the wishful half of P5, P8b, P9 and P10 hold again on the changed scores | any fails |
| Q4 | A character who states neither new trait gets exactly the coping scores it had | any difference |
| Q5 | The two traits move no other coping score than planful, apart from the term disengagement already has | another moves |
| Q6 | A cost: over all random people C3 asks for PLANNING less often than before, since a mean of three is less often extreme and the highest tendency wins | not less often |

Q6 decides nothing. If Q1 to Q5 hold, every condition of section 9 is met on the mended scores and C3 is adopted, with the
first miss kept on record.

**Results.** The people, situations and seed of section 10; no model calls.

| # | Result | |
|---|---|---|
| Q1 | careless to careful, PLANNING under C3: 1,769 to 6,620 of 40,000 (4.4% to 16.6%). It rises under C0, C1 and C2 too | held |
| Q2 | impulsivity 0.8 to 0.2: 7.2% to 13.2%, against 2.4% to 20.1% before | held |
| Q3 | P1 16 of 16; P3 17.6%, 15.6%, 0%; P4 30.6%, 30.7%, 8.2%; P5 wishful 1 to 10,284 of 40,000; P8b 0 of 40,052; P9 3,814 of 3,814; P10 the same in 5 runs | held |
| Q4 | 20,000 characters who state neither trait: no score differs | held, see below |
| Q5 | 40,000 characters: the other seven scores never differ | held |
| Q6 | PLANNING over all people: 12.5% to 10.7% | held |

Q4 failed on the first run: 3,281 of 20,000 differed, by at most 1e-16. The sum was written in another order and rounded
differently. It was put back in the old order; the prediction was not changed.

**Decision.** Every condition of section 9 is met on the mended scores, so C3 is adopted. As said above, that P6 now holds
shows only that the wiring works. The support half of P5 still runs backwards (13.1% to 2.1%; issue #1493).
