# Choosing how to cope: sources, candidates and predictions

Date: 2026-12-27. Issue: casehubio/neocortex#1471. Status: **protocol**. Committed before any candidate rule below
was written or run. Section 6 says what was already known.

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
