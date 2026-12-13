# Habituation and personality: experiment protocol

Date: 2026-12-13. Status: **protocol**. It was committed before any pipeline run on this question and before the
closed-form results in section 9 were computed. Section 5 lists, without softening, what was already known and
already computed when the rules below were written.

Companion note (the literature this rests on): `2026-12-13-habituation-and-personality.md`.

## 1. The question

The owner's question: how do we settle what personality does to habituation without guessing — can literature and
our own tests decide it together?

Three things have to be decided, in this order, because each depends on the one before:

1. **The law.** How much of its force does an emotion lose each time the very same event comes again?
2. **Personality.** Which traits change that, in which direction, and by how much?
3. **Recovery.** How fast does the force come back when the event stops?

The process is the six steps in `CLAUDE.md` (Provenance of Cognitive Rules and Constants).

## 2. What the model does today

Code read on 2026-12-13 (`cognition/.../appraisal/HabituationResponse.java`,
`AppraisalTickParticipant.java` lines 384–416, `cognitive-index/.../CognitiveDerivationEngine.deriveHabituationConfig`).

- **Stimulus.** The same wording again (an order-free hash of the words; with interaction dynamics on, the same
  wording from the same partner).
- **Law.** Each emotion keeps the fraction `(1 − rate × (1 − intensity))^repetitions` of its fresh intensity.
  So the share lost per repetition is `rate × (1 − intensity)`: a strong emotion loses less, and an emotion at
  intensity 1 loses nothing. Its pleasure, arousal and dominance values are scaled by the same fraction.
- **Rate.** One number per character, the same for every emotion. Neutral value 0.2.
  `rate = base(risk appetite: conservative 0.1, measured 0.2, bold 0.3) + 0.2 × (Impulsivity − 0.5)
  − 0.1 × (Perseveration − 0.5) − 0.1 × (Rigid Perfectionism − 0.5) − 0.1 × (Anxiousness − 0.5)`, kept in [0.01, 1].
- **Recovery.** `repetitions = earlier count × 0.5^(time since last seen / 30 minutes)`. The 30 minutes is a design
  value. Only the time since the last presentation counts; the stored count is never reduced.
- **Provoking acts.** For a provoking act from a partner the repetitions are multiplied by `1 − sensitising weight`,
  and a separate irritation store grows. Nothing of that kind exists for a repeated unpleasant event that is not a
  partner's act.
- **After habituation** the personality reactivity gain is applied (how strongly this character feels events at all).

## 3. The human measure that matches

Step 1 of the process: name what the term does and which human measure it corresponds to.

- **Model variable:** the intensity of the emotion a character feels when exactly the same event happens again.
- **Matching human measure:** the rated feeling to the same stimulus shown repeatedly ("affective habituation").
- **Not matching, so counting neither for nor against:** startle blink, skin conductance, orienting responses,
  amygdala or EEG responses, boredom-proneness questionnaires, adaptation to life events over months.

Linking assumptions. They are assumptions, not findings, and each result below says which of them it depends on.

| # | Assumption |
|---|---|
| LA1 | One presentation of a picture is one observation of the same stimulus by a character |
| LA2 | The rating on the 0–30 scale divided by 30 is the model's emotion intensity (0–1). A law with no intensity term does not depend on this. A law with an intensity term is also evaluated with the top of the scale at 0.75, 0.5 and 0.3 of the model's range |
| LA3 | Ten seconds pass between presentations (5 s of picture, up to 5 s for the rating). Also evaluated at 5 s and 15 s |
| LA4 | In Study 1 each picture had been seen once, minutes earlier, when it was selected. Laws with an intensity term are evaluated with and without counting that viewing |
| LA5 | The published slope is compared with the least-squares slope of the predicted ratings over presentations 1–10, at the published mean first rating. For laws with an intensity term the comparison is repeated over a spread of first ratings with the published mean and standard deviation |
| LA6 | An emotion is negative or positive by the sign of its pleasure value in the model's emotion table, the classification the reactivity gain already uses |

## 4. Benchmark findings

Step 3 of the process. Everything here was seen in this session: full text, and for Yartsev et al. also the
supplementary file. Slopes are changes in the rating per presentation; SE is |slope| / t.

**Y — Yartsev, John & Ayduk (2026).** *Pers Soc Psychol Bull* 52(9):2966–2980. doi 10.1177/01461672251348486.
PMC13392163. The same picture ten times in a row, 5 s each, a rating after each ("how this image makes you feel
right now"), slider recorded from −30 to +30; ratings of negative pictures were multiplied by −1, so 0–30 is
strength of feeling for both.

| # | Finding | Numbers seen |
|---|---|---|
| B1 | Study 1, negative pictures | first rating M 24.8 (SD 6.09); slope −.45 (t 5.84; SE .077) |
| B2 | Study 1, positive pictures | first rating M 19.98 (SD 7.49); slope −.63 (t 7.43; SE .085) |
| B3 | Study 2, negative pictures | first rating M 18.42 (SD 7.77); slope −.25 (t 5.11; SE .049) |
| B4 | Study 2, positive pictures | first rating M 10.21 (SD 8.46); slope −.37 (t 7.19; SE .051) |
| B5 | Positive falls faster than negative | Study 1: difference −.19, p .03, and −.14, p .03 with the first rating controlled. Study 2: −.12, p .047; unchanged with interest controlled |
| B6 | No such difference at low anxiety | −1 SD: Study 1 negative −.49, difference +.02 (p .87). Study 2 negative −.26, difference +.05 (p .55) |
| B7 | Anxiety and the slope | Negative: Study 1 +.05 (p .58); Study 2 +.003 (p .90). Positive: Study 1 −.19 (p .05), slopes −.80 at +1 SD and −.47 at −1 SD; Study 2 −.09 (p .004), slopes −.52 and −.21 |
| B8 | Strength of the first reaction (Study 1, supplement, exploratory, one outlier removed) | +1 SD first rating: positive −1.33 (t 12.42), negative −.54 (t 6.32). −1 SD: −.28 (t 2.73) for both, no difference (p .96). Study 2 supplement: the first rating does not change the positive–negative difference (p .60) |
| B9 | Kind of emotion (Study 2, supplement) | fear against sadness: no difference in slope (p .22); love against excitement: none (p .52) |
| B10 | Shape | A straight line was fitted ("declined linearly"). No test against another shape was seen |

Study 1: 105 recruited, one excluded, 104 analysed; each person's own two most negative and two most positive
pictures out of 20. Study 2: pre-registered, online, 239 analysed (the abstract says 211; the Method section says
239); the same four negative and four positive pictures for everyone.

In B7 "anxiety" is a composite of anxiety and stress symptoms over the past week (Study 1) and a rating of
momentary anxiety after a stress task (Study 2). The authors call it symptomatology, as opposed to a personality
trait. In Study 2 the experimental condition itself made no difference (p .66); the result is for people's rated
anxiety, with anxiety at the start of the session controlled.

**M — Mutschler et al. (2016).** *PLoS ONE* 11(8):e0161181. doi 10.1371/journal.pone.0161181. 102 women, in a
scanner. The same video clip of a crying infant, 30 analysed presentations, one per minute (clip, 18 s of ratings,
15 s rest). Ratings from −3 to 3, averaged in six blocks of five.

| # | Finding | Numbers seen |
|---|---|---|
| B11 | Unpleasantness does not fall | valence b −0.003 per block (SE 0.018, p .868) |
| B12 | Arousal falls slowly | b −0.083 per block (SE 0.020) |
| B13 | Irritation rises | b +0.089 per block (SE 0.035, p .012) |
| B14 | Neuroticism changes the level, not the slope | more irritation (b 0.460, SE 0.218) and more unpleasant (b −0.281, SE 0.121); "We did not detect any interaction effects between time and neuroticism" |

**Not available as benchmarks.** No study on the matching measure was found for sensation seeking, risk taking,
impulsivity, extraversion, perseveration or perfectionism (habituation note, Part C). Two earlier studies of
repeated pictures (Leventhal et al. 2007; Mantua & Ready 2019) are known only from records and abstracts; their
publishers' pages could not be read from this environment. They would be genuinely held-out tests (section 11).

## 5. What was already known when these rules were written

So that nobody mistakes this for a blind test:

1. B1–B14 had all been read.
2. Arithmetic had been done on B1–B4 (plain formulas, no pipeline run). It showed:
   - the current law at its neutral rate predicts slopes of −0.75, −1.02, −1.05 and −0.80 for B1–B4. The human
     slopes are −.45, −.63, −.25 and −.37. The predictions are 3.9 to 16 standard errors too steep;
   - calibrating a law on one study and predicting the other, in both directions: the current law with one rate,
     the current law with a rate for each valence, a fixed share lost per repetition with one rate, and a fixed
     amount lost per repetition all miss; **a fixed share lost per repetition with one rate for negative and one
     for positive emotion falls inside the ±2 SE band in all four cases** (shares 2.0% and 3.7% from Study 1,
     1.4% and 4.3% from Study 2);
   - with the current Anxiousness term, a more anxious character's slope is 0.83–0.90 of a less anxious one's,
     for both valences (assuming one standard deviation is 0.22 on the facet's 0–1 range, which is itself an
     assumption). For negative emotion that lies inside both published bands. For positive emotion the published
     ratios are 1.7 and 2.5, the other direction;
   - at one presentation a minute the current law leaves 1–17% of the emotion after 30 presentations, where B11
     found no fall.
3. Not yet computed when the rules were written: any candidate's prediction for B8; the effect of LA2–LA5; the
   calibrated constants; every pipeline run.

The rules below therefore do not test whether the current law fits B1–B4 — that is already known. They fix, in
advance, what follows from it, which further checks can still overturn it, and what may not be concluded.

## 6. Candidates

**Law** (the share of an emotion lost at each repetition):

| | Share lost per repetition | Free numbers |
|---|---|---|
| F0 | `rate × (1 − intensity)`, one rate — the current law | 1 |
| F1 | `rate`, one rate, no intensity term | 1 |
| F2 | one rate for negative emotions, one for positive, no intensity term | 2 |
| F3 | `rate × (1 − intensity)` with a rate for each valence | 2 |
| F4 | a fixed amount (not share) lost per repetition, for each valence | 2 |

**Personality.** P0: the current terms. No alternative is proposed without human data on the matching measure
(rule D3). For Anxiousness, the only term with nearby data, see rule D4.

**Recovery.** R0: the current rule. Not varied here (rule D5).

## 7. Decision rules

Fixed before the runs.

**D1 — the law.** A candidate reproduces a slope when its prediction lies within ±2 SE of the published slope.
Each candidate is calibrated on one study's two slopes and must predict the other study's two, in both directions.
It passes when all four predictions are inside. Among passing candidates the one with the fewest free numbers is
taken; if two tie, the one closest to the current code. If none passes, nothing changes and the mismatch is
recorded as an open finding. (Known when written: F2 alone passes.)

Two checks that can still overturn that outcome:

- **Direction check on B8.** The candidate must not predict that pictures with a strong first reaction lose less
  per presentation than pictures with a weak one, for either valence. B8 is used for direction only: it is
  exploratory, and the first rating is both the grouping variable and the first point of the slope, which steepens
  the slope of the high group. That artefact is bounded: to produce −.54 from nothing it would need an error of
  about 10 points in the first rating, more than the spread between pictures (SD 7.9).
- **Robustness to the linking assumptions.** The outcome must be the same under every variant of LA2–LA5 listed in
  section 3. If it is not, nothing changes and the dependence is reported.

**D2 — the constants.** For each valence: the share that makes the law's slope equal the published slope at the
published mean first rating, computed for each study; the constant is the geometric mean of the two, rounded to
two significant figures. Both study values are recorded beside it as its range. No other route to a constant is
allowed. Label: `published finding`, with LA1–LA3 named.

**D3 — traits with no data on the matching measure** (risk appetite, Impulsivity, Perseveration, Rigid
Perfectionism). They stay, with their present direction and their present size relative to the neutral rate: the
derived rate keeps its derivation and is read as a multiple of its neutral value 0.2. Labels: `contested` for risk
appetite (findings both ways, all on other measures), `unsourced` for the three facets, each with "no study on the
matching measure found; searched with a browser, 2026-12-13". A model run of ours cannot relabel them: it cannot
show how people differ.

**D4 — Anxiousness.** A study counts for or against a trait term only when its moderator is a trait measure whose
link to the facet is rated moderate or better in the mapping table of the habituation note (section D2 there).
The moderator in B7 is recent symptoms and momentary state; that table rates it weak as a trait mapping. So B7
does not decide the trait term, and the term is not changed by this experiment. What is recorded with it:

- negative emotion: no effect detected in two studies; the term's own effect is inside both bands;
- positive emotion: the published direction is the opposite one, in both studies;
- label `contested`; what would settle it is a trait measure on the matching outcome (section 11).

B7 does support something the model does not have: a character who is anxious at the moment loses positive emotion
faster. That is a state effect, not a trait term. It is recorded as an open mechanism. It is not built here,
because it needs a link between the model's mood and a rating of momentary anxiety, and none has been found.

**D5 — recovery, and one presentation a minute.** Not decided here: no study of recovery on the matching measure
has been read. Each candidate's prediction for the Mutschler design is reported against B11–B13. A miss is recorded
against the recovery rule and against the missing rise of annoyance at a repeated unpleasant event, not against the
per-repetition law, because the two studies differ in spacing, stimulus and duration at once and cannot separate
them.

**D6 — numbers.** No number is adjusted to make a test pass. If a pinned number in a long-run scenario moves, it
is re-pinned only with a comment at the assertion giving the old value, the new value and this protocol as the
cause.

## 8. Predictions for the scripted pipeline stage

Written before any pipeline run. The stage runs the real appraisal step with a scripted appraisal (no model
calls) that returns the same single emotion at the published first-rating intensity on every presentation, a
neutral personality, a clock advanced by hand, and reads the felt intensity from the signal trace.

| # | Prediction |
|---|---|
| S1 | **Current code** reproduces the closed-form slopes of F0 (section 9, table R1) to within 0.01 rating points per presentation. If not, some other stage is changing the felt emotion; the trace hop where the difference enters is reported and nothing is changed to make it agree |
| S2 | The same with the event coming from an interaction partner whose act is not provoking: the slopes are unchanged to within 0.01 |
| S3 | **F2 at the D2 constants**: all four mean slopes (B1–B4) inside their ±2 SE bands; positive falls faster than negative (B5) |
| S4 | Under F2 each personality term changes the share lost by the same factor by which it changes the derived rate today (bold against conservative: 3 to 1) |
| S5 | **One a minute, 30 times** (a negative emotion at intensity 0.5): the current code leaves under 10% of the emotion; F2 leaves between 55% and 70%. Humans: no fall (B11). Neither shows rising irritation (B13), because the event is not a partner's act. Both miss; recorded under D5 |
| S6 | Long-run scenarios that pin a habituated intensity move upward under F2 (repeated events keep more of their force); the list of moved numbers is reported, not predicted |

## 9. Closed-form results

*Added after this protocol was committed. See the dated section at the end of this file.*

## 10. What these stages cannot show

- **How people differ.** Only human data can. Rule D3 follows from that.
- **Whether a character driven by a language model behaves differently.** The law changes numbers the model reads.
  Whether its words and choices then show a reaction fading, the way a person's would, is a separate question and
  needs a real-model run.
- **The shape beyond ten repetitions.** The human data cover ten presentations seconds apart and thirty a minute
  apart. Whether the fall levels off above zero is not known from them.

## 11. What would add real evidence

1. **The paper's own data.** Yartsev et al. state that materials, data and analysis code are available at a link;
   the link is missing from the open-access record, and the journal page could not be opened from this environment.
   The supplement lists what was collected with the ratings: the Big Five (BFI-44 in Study 1, BFI-2 in Study 2),
   the behavioural inhibition and activation scales, emotion-regulation habits, and attachment. With those data,
   trait × repetition × valence can be tested on exactly the matching measure for Neuroticism, Extraversion,
   Conscientiousness and reward sensitivity — the nearest published scales to the facets in D3 and D4. That would
   be an analysis of human data, which can show how people differ. Predictions would be written before it.
2. **The two earlier picture studies** (Leventhal et al. 2007; Mantua & Ready 2019) as held-out tests of F2's
   constants.
3. **Spacing and recovery of rated emotion**, to settle D5: a focused literature search.
4. **A real-model run** (needs the owner's go-ahead; small, exact n, blind judging, predictions first): the picture
   paradigm re-created for a character, with a judge rating the strength of feeling in what the character says
   after each repetition, blind to the law in use and to the repetition number. It would show whether the fading in
   the numbers reaches the words, under the current law and under F2.

## 12. What changes in the code, by outcome

| Outcome | Change |
|---|---|
| D1 selects F2 and both checks hold | The law becomes a fixed share per repetition with one constant per valence (D2). The intensity term is removed as shown wrong on the matching measure (B1–B4 held-out, B8 direction), with the proof kept in the register; its published basis concerns the strength of a stimulus in reflex habituation, a different measure. Personality terms are untouched (D3, D4) |
| D1 selects F2 but a check fails | No change. The failure is recorded |
| S1 or S2 fails | No change to the law until the other stage that alters the felt emotion is understood |
| S5 misses as predicted | Recorded as an open benchmark; follow-up 3 |

## 13. Closed-form results

Added 2026-12-13, after sections 1–12 were committed (`9cff36c`). Arithmetic only: each candidate's formula
evaluated on the published numbers. No pipeline run, no model call. The script is
`2026-12-13-habituation-closed-form.py`, beside this file; every number below is its output. Base settings:
LA2 top of scale = intensity 1, LA3 gap 10 s, LA4 earlier viewing not counted, LA5 at the mean first rating.

### R1 — the current law against the four mean slopes

| | Current law, rate 0.2 | Human | Distance |
|---|---|---|---|
| Study 1 negative | −0.746 | −.45 | 3.8 SE |
| Study 1 positive | −1.021 | −.63 | 4.6 SE |
| Study 2 negative | −1.045 | −.25 | 16.2 SE |
| Study 2 positive | −0.801 | −.37 | 8.4 SE |

Under the variants: a gap of 5 s or 15 s changes the third decimal only. With the top of the scale at intensity
0.75, 0.5 or 0.3 the predicted slopes are steeper still (Study 1 negative −1.39, −1.83, −2.07). With the earlier
viewing counted, Study 1 gives −0.662 and −0.935 (2.8 and 3.6 SE).

One variant matters. Over a spread of first ratings with the published mean and SD (a Beta distribution; its
shape is an assumption, the paper gives none) the current law gives −0.501 and −0.705 for Study 1 — 0.7 and 0.9 SE
from the human slopes — and −0.731 and −0.564 for Study 2, still 9.8 and 3.8 SE away. It comes close in Study 1
because that spread puts many first ratings at the top of the scale, where the current law predicts no fading at
all. B8 estimated the opposite for exactly those reactions: the strongest first reactions faded most. So the near
match in Study 1 comes from the part of the law that B8 contradicts, and it does not carry to Study 2.

### R2 — calibrate on one study, predict the other

Pass = all four predictions within ±2 SE of the published slope.

| Candidate | Study 1 → Study 2 negative (−.25) | → positive (−.37) | Study 2 → Study 1 negative (−.45) | → positive (−.63) | Result |
|---|---|---|---|---|---|
| F0 current law | −0.663 | −0.557 | −0.201 | −0.302 | fail, 0 of 4 |
| F1 one fixed share | −0.430 | −0.238 | −0.466 | −0.376 | fail, 1 of 4 |
| **F2 fixed share per valence** | −0.334 | −0.322 | −0.337 | −0.724 | **pass, 4 of 4** |
| F3 current form per valence | −0.676 | −0.553 | −0.156 | −0.399 | fail, 0 of 4 |
| F4 fixed amount per valence | −0.450 | −0.630 | −0.250 | −0.370 | fail, 0 of 4 |

F2's four predictions lie 1.7, 0.9, 1.5 and 1.1 SE from the human slopes. The pass is not a wide one on the
negative rows: the first is 0.014 rating points (0.3 SE) inside its band. The calibrated shares are 0.0197 and
0.0366 from Study 1 and 0.0144 and 0.0432 from Study 2: the two studies disagree by a factor of 1.37 for negative
emotion and 1.18 for positive.

F1's misses are 3.7, 2.6 and 3.0 SE. F1 also gets a published direction wrong: with one share for both, the
pictures with the lower first rating (the positive ones) must fall more slowly in rating points; B5 found them
falling faster, in both studies, and still with the first rating controlled.

### R3 — the same test under each variant of the linking assumptions

How many of the four predictions fall inside:

| Variant | F0 | F1 | F2 | F3 | F4 |
|---|---|---|---|---|---|
| gap 5 s | 0 | 1 | **4** | 0 | 0 |
| gap 15 s | 0 | 1 | **4** | 0 | 0 |
| earlier viewing counted (Study 1) | 0 | 1 | **4** | 0 | 0 |
| top of scale at intensity 0.75 | 2 | 1 | **4** | 2 | – |
| top of scale at intensity 0.5 | 2 | 1 | **4** | 2 | – |
| top of scale at intensity 0.3 | 2 | 1 | **4** | 3 | – |
| spread of first ratings, Beta with the published mean and SD | 0 | not run | **4** | 0 | not run |
| spread of first ratings, normal curve cut to 1–30 (first computation) | 0 | 2 | 3 | 0 | 0 |

The last row is reported because it was computed first and showed a miss. It did not do what LA5 says. A normal
curve cut off at the ends of the scale no longer has the published mean: 22.72 instead of 24.80 for Study 1
negative, 18.77 for 19.98, 17.59 for 18.42, and 12.13 for 10.21. With those shifted means F2's Study 1 → Study 2
negative prediction is −0.3484 against a band edge of −0.3478: outside by 0.0006. For a law with no intensity term
the mean slope over any spread equals the slope at the mean first rating, so a spread that keeps the published
mean cannot change F2's result; the Beta row confirms it (−0.337, −0.324, −0.334, −0.720). What the first
computation does show is how close that one row sits to its band: assuming a mean first rating two points lower in
Study 1 is enough to push it over.

### R4 — direction check on B8

Study 1, first rating one SD above the mean (30.3, capped at the top of the scale, 30) and one SD below (14.47).

| | Negative: strong / weak | Positive: strong / weak | Direction |
|---|---|---|---|
| Human (B8) | −.54 / −.28 | −1.33 / −.28 | strong falls more |
| F0, F3 | 0.000 / −0.66 | 0.000 / −0.66 | strong falls **less** — against B8 |
| F1 | −0.700 / −0.338 | −0.700 / −0.338 | strong falls more |
| F2 | −0.544 / −0.263 | −0.946 / −0.456 | strong falls more |
| F4 | equal | equal | no difference |

With the top of the scale at intensity 0.75 the current form still has strong falling slightly less (−0.44 against
−0.49); at 0.5 and 0.3 it turns to the human direction (−0.58 against −0.41; −0.65 against −0.37). So the current
form contradicts B8 unless the whole 0–30 scale covers only the lower half of the model's range.

Rule D1 uses B8 for direction only. For the record: F2's negative values, which were not fitted to B8, are close to
the published ones; for positive pictures people's strong reactions fell more than in proportion (−1.33 against
F2's −0.95). Nothing is built on that.

### R5 — the constants (rule D2)

| | Study 1 | Study 2 | Geometric mean | Constant |
|---|---|---|---|---|
| Negative emotion: share lost per repetition | 0.0197 | 0.0144 | 0.0169 | **0.017** |
| Positive emotion | 0.0366 | 0.0432 | 0.0397 | **0.04** |

At gaps of 5 s and 15 s the geometric means are the same to three decimals. F2 at these two constants gives
−0.393, −0.679, −0.292 and −0.347 for B1–B4: 0.75, 0.58, 0.85 and 0.44 SE from the human slopes.

What that means for a character: a negative emotion at its tenth identical occurrence in quick succession keeps
86% of its force and a positive one 69%. Under the current law an emotion of intensity 0.5 keeps 39% and one of
intensity 0.3 keeps 26%. The two laws give the same share for strong emotions — the current law's share equals 0.04
at intensity 0.8 and 0.017 at intensity 0.915 — and part company for moderate and weak ones, where the current law
is 2.5 to 8 times faster.

### R6 — one presentation a minute, thirty times

| | Left at the 30th presentation | Block means (six blocks of five), share of the first response |
|---|---|---|
| Human (B11) | no fall in rated unpleasantness | flat; irritation rises (B13) |
| Current law, intensity 0.3 / 0.5 / 0.7 | 1.4% / 5.1% / 17.3% | 0.82, 0.49, 0.29, 0.18, 0.10, 0.06 (at 0.5) |
| F2, negative | 61.5% | 0.97, 0.89, 0.82, 0.75, 0.69, 0.64 |

Both miss, F2 by much less. Recorded under D5: it is evidence about spacing, recovery and the missing rise of
annoyance, which this experiment does not decide.

### Outcome under the rules

- **D1.** F2 is the only candidate that passes. The B8 direction check holds for it. The outcome is the same under
  every variant of LA2–LA5 as the protocol states them; the one computation that showed a miss did not keep the
  published mean (R3). By section 12 the law becomes a fixed share per repetition with one constant per valence —
  after the scripted pipeline stage has confirmed that the running code computes what these formulas say (S1, S2).
- **D2.** Negative 0.017 (studies: 0.0144, 0.0197). Positive 0.04 (studies: 0.0366, 0.0432).
- **D3, D4.** No personality term changes. Read as multiples of the neutral rate, the present terms give a
  conservative character 0.0085 and 0.02, and a bold one 0.0255 and 0.06.
- **D5.** Open, as predicted.

### What this does not establish

- Two studies from one laboratory, one picture paradigm, ten presentations seconds apart. The constants are those
  studies' numbers under LA1–LA3, not a law of human emotion.
- The two studies differ by a factor of 1.37 on the negative share. A third study on the same measure could move
  the constant by that much, or show that the share depends on something neither study varied.
- Nothing here says a character driven by a language model will show the fading in what it says and does.

## 14. Scripted pipeline, stage 1: the current code

Added 2026-12-13. The real appraisal step inside the real pipeline, a scripted appraisal, no model calls, no
production change. Test: `cognition/src/test/.../flow/HabituationBenchmarkTest.java`, on both assembly paths
(factory and builder; the numbers are identical). To reproduce the stage as it ran, check out the commit that adds
that test and run it.

**S1 holds.** The pipeline computes what the formula says.

| Condition | Pipeline slope | Closed form (R1) |
|---|---|---|
| Study 1 negative (DISTRESS, first rating 24.8) | −0.7464 | −0.746 |
| Study 1 positive (JOY, 19.98) | −1.0211 | −1.021 |
| Study 2 negative (DISTRESS, 18.42) | −1.0445 | −1.045 |
| Study 2 positive (JOY, 10.21) | −0.8008 | −0.801 |

On every presentation the felt intensity equals the closed form to nine decimals and equals the output of the
habituation stage. FEAR gives exactly the numbers of DISTRESS and LOVE exactly those of JOY.

**S2 does not hold for joy. The prediction was wrong.** With interaction dynamics on and the event coming from a
partner whose act is not provoking, the negative slopes are unchanged (−0.7464, −1.0445) and the JOY slopes are
steeper: −1.3200 against −1.0211, and −0.8768 against −0.8008.

The stage that changes the felt emotion is `appraisal.interaction-amplify` (`InteractionModulation.amplify`).
It lowers INTEREST and JOY by half of the character's boredom with the partner, and boredom grows when the partner
says the same thing again. The habituation stage's own output is still the closed form to nine decimals, so this
is the only departure. Boredom is 0 at the first two presentations and 0.46 at the tenth, where joy is at 0.77 of
its habituated value. LOVE is not touched by it, so under interaction dynamics the two pleasant emotions differ.

What follows from it:

- The cause is identified and lies outside the law, so by section 12 the law change may proceed.
- With interaction dynamics on, one repetition of a pleasant act by a partner lowers joy twice: once through
  habituation and once through boredom. The human benchmark already contains whatever boredom contributes: the
  ratings fell by the published slopes in total, and the positive–negative difference was unchanged with interest
  controlled (B5). A positive constant calibrated on those slopes, with boredom damping on top, will therefore make
  joy at a partner's repeated act fade faster than the benchmark. That is recorded as an open finding against the
  boredom damping (a design value in interaction dynamics), not against the law. No human data on a partner's
  repeated act were found, so nothing is changed.
- A picture is not a partner. The benchmark conditions are the ones without a partner (S1, S3).

Other things the stage showed, recorded as found:

- A script that returns only an emotion skips two stages (prospect emotions and the interaction shift return early
  when the appraisal carries no check values). With an aversive check vector, repeated FEAR adds a
  fears-confirmed emotion from the second presentation on (0.21 falling to 0.04 over ten presentations in the
  Study 1 condition); FEAR's own ratings are unchanged.
- An unpleasant event from a partner with no information on who caused it is read as fully caused by the partner:
  provocation 1.0 and 0.80 in the two negative conditions. Sensitisation then cancels habituation (slopes +0.0075
  and −0.0397) and anger appears from the second presentation. S2 was therefore run with the appraisal stating
  that the partner did not cause the event.
- The host's side counts too: a character that gives the same reply every time adds to its own boredom (JOY slopes
  −1.4335 and −0.9014).

## 15. Stage 2: the law change in the pipeline

Added 2026-12-13. The law in `HabituationResponse` is now `remaining = (1 − share)^repetitions`, with
`share = constant × rate / 0.2`: 0.017 for an emotion whose pleasure is negative and 0.04 for one whose pleasure
is positive, at the neutral rate 0.2. The recovery rule and its half-life, the provocation rule, the reactivity
gain and the personality derivation are unchanged. Scripted appraisal, no model calls, both assembly paths (the
numbers are identical). Test: `HabituationBenchmarkTest`. The stage-1 numbers of section 14 are kept in that test
as a record.

### Predictions

Neutral agent, 10 presentations 10 s apart, rating = felt × 30, unless stated.

| | Prediction | Outcome |
|---|---|---|
| S3 | All four slopes inside the published ±2 SE bands | Holds. −0.3925 (band −0.6041 .. −0.2959), −0.6794 (−0.7996 .. −0.4604), −0.2915 (−0.3478 .. −0.1522), −0.3472 (−0.4729 .. −0.2671). Felt equals the closed form to 1e-9 on every presentation |
| B5 | Pleasant falls faster than unpleasant | Holds. −0.6794 against −0.3925; −0.3472 against −0.2915 |
| B8 | A stronger first reaction falls by more rating points | Holds. DISTRESS −0.4748 (first rating 30) against −0.2290 (14.47); JOY −1.0201 against −0.4920 |
| B9 | Same kind, same slope (no partner) | Holds. FEAR equals DISTRESS and LOVE equals JOY to 1e-9 |
| S4 | Bold against conservative: share lost 3 to 1 | Holds. DISTRESS 0.0255 against 0.0085, JOY 0.06 against 0.02; ratio 3.000000 |
| S5 | One a minute, 30 times, intensity 0.5: 55–70% left | Holds as predicted: 61.52% left at the 30th. Humans show no fall (B11), so this is still a miss against the benchmark |
| S2 | From a partner who did not cause the event, the slopes are those without a partner | Holds for the unpleasant conditions (−0.3925, −0.2915; difference 0.0000). **Fails for joy**, kept as a known failure: −1.0668 and −0.5452, both steeper than the bands |

The S2 joy failure is the one found in stage 1: boredom with a partner who repeats himself lowers joy a second
time (felt = habituated × (1 − 0.5 × boredom), boredom 0.46 at the tenth presentation). The habituation stage's
own output is the closed form to 1e-9. Boredom damping was not changed.

### Tests that asserted the old law's own output

Three tests claimed a size that only the old law produced ("under half by the 10th repetition", "under 0.02 by
the 50th"). Nothing published supports near zero by the 50th, and the old law missed all four bands (section 13).
They now assert a fall at every repetition and the law's closed form, computed in the test from
`HabituationResponse`.

| Test | Before | Now |
|---|---|---|
| `InteractionDynamicsSequenceTest.anIdenticalNeutralBackgroundStimulusStillHabituates` | 10th under half of the 1st | 10th = 1st × what the law leaves after 9 repetitions 30 s apart |
| `S05RepetitionTest.theRepeatedResponseHabituates` | 50th under 0.02 | 50th = 1st × what the law leaves after 49 repetitions a minute apart (0.48 → 0.2112) |
| `S05b…unwiredBaselineFallsWithEveryRepetitionAsTheLawGives` (was `…StillHabituatesToNearZero`) and its host-path twin | 50th under 0.02 | the same closed form |

**Who acts on a repeated insult (`S05RepetitionHostPathTest`).** With the response no longer fading to nothing,
every one of the 50 insults is now strong enough to be acted on. On the host path ordinary regulation takes
insults 1–3 (felt 0.48, 0.52, 0.57) and a coping episode takes insults 4–50 (felt 0.61 and above). Each insult is
handled exactly once, none by both and none by neither; the neutral remarks are handled by nothing. The test
asserted a count of regulation calls; it now asserts exactly that one-handler property.

**Irritation under sustained provocation (`S07bSustainedProvocationTest`).** Two agents that react alike to one
insult; one builds more irritation. Insult 10:

| | Provocation p | Irritation met E | Reproach after habituation | Anger gain | Amplified | Floor p·E | Felt |
|---|---|---|---|---|---|---|---|
| Neutral, old law | 0.552 | 0.754 | 0.377 | 1.755 | 0.565 | 0.416 | 0.565 |
| Irritable, old law | 0.568 | 0.800 | 0.383 | 1.800 | 0.581 | 0.454 | 0.581 |
| Neutral, new law | 0.552 | 0.754 | 0.462 | 1.755 | 0.663 | 0.416 | 0.663 |
| Irritable, new law | 0.568 | 0.800 | 0.463 | 1.800 | 0.674 | 0.454 | 0.674 |

(The old-law rows are recomputed from the same p, E and gain, which do not depend on the habituation law; they
give the felt values the old runs recorded.)

- Under the old law the reproach fell below the floor from about insult 20 (neutral agent at insult 30: felt
  0.493, equal to its floor). There the felt response was the floor, and the whole irritation difference showed:
  felt differences 0.016, 0.018, 0.029, 0.027 at insults 10, 20, 30, 50.
- Under the new law the reproach stays above the floor for the whole run (neutral agent at insult 30: felt 0.651,
  floor 0.493). Irritation reaches the felt response as gain only: differences 0.0105, 0.009, 0.009, 0.010.
- At insult 10 the floor binds under neither law. The old difference there had a second part: the more irritated
  agent habituated a little less, worth 0.007 when a repetition cost 10% of the reproach and 0.001 when it costs
  1.7%.

The test claimed "at least half of the irritation difference, voiced at the provocation" at all four insults.
That size belongs to the floor regime. The test now asserts: the irritable agent feels more at each of the four
insults; each agent feels at least its floor; and the half-size claim at an insult where the neutral agent's
felt response equals its floor. In this run that is 0 of the 4 insults, so the size claim is not exercised.

### What this stage does not establish

- No real model was called. The scripted appraisal returns the same emotion at the same strength every time;
  whether a model's own appraisals of a repeated event add or remove fading is not measured.
- One a minute for 30 minutes still fades the response to 61.5%; people in that design showed no fall (B11).
- The 30-minute recovery half-life has no source and was not touched.
- The personality terms that set the rate were not touched; S4 shows only that they scale the share as they
  scaled the rate.
- With the floor regime not entered in the 50-insult run, nothing here tests the size of the floor's effect.

### Test counts

`cognition`: 2255 tests, 0 failures, 0 errors, 5 skipped (the 4 known joy cases of S2 and one unrelated test).
`cognition-longitudinal`: 270 tests, 0 failures, 0 errors, 40 skipped. No test was re-run.
