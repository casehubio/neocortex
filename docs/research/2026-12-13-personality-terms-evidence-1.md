# Personality terms: evidence review 1 (terms a–l)

Date: 2026-12-13. Scope: steps 1–3 of "How a term gets resolved" (name the term and its human measure;
search and read; list what was found) for twelve groups of terms in
`cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/CognitiveDerivationEngine.java`
(called "the derivation engine" below), `HabitReliabilityComputer`, and the planning node of
`caps-engine/src/main/resources/caps-topology.yaml`. No code was changed. No coefficient values are
recommended anywhere in this document.

Line numbers are those of the derivation engine as it stood when this review was finished (1,928 lines;
the file was being edited the same day). The method names are the stable reference. Every term was
re-read in that version before this document was written: trait, sign and coefficient are as stated.

This review follows an earlier one (`2026-12-13-decision-literature.md`) that used metadata and abstracts
only. This time full text was read wherever an open copy could be reached.

## How to read this document

**What "seen" means.** Every source is marked with what was read in this session:

- `full text` — the article body was fetched and the named sections were read.
- `abstract` — only the abstract was read. Numbers come from the abstract.
- `record only` — title, authors, year and DOI were seen; no abstract was available.

Nothing is cited from memory. Where something is remembered but was not seen, it is listed under
"Not confirmed" at the end and is not used as evidence.

**How full text was reached.** Open-access articles and US author manuscripts were fetched as XML through
the NCBI and Europe PMC programming interfaces. Two articles were read in the browser before the PubMed
Central website started showing a browser check. Paywalled publisher sites could not be read (see
"Blocked hosts that would have helped"). So "full text" here nearly always means "an open copy existed".

**Verdict labels.** One of: `published finding` (direction only, or with a magnitude that was seen),
`contested` (published results on both sides), `contradicted` (a finding against and none for),
`unsourced` (with a statement of how hard the search was), `engineering choice`.

**Two separate questions per term.** Almost none of the studies used the PID-5. So each term has two
links: (1) does the study's trait measure go with the process measure, and (2) is there a published link
between the study's trait measure and the PID-5 facet in the code. The verdict is about link 1 on the
nearest human measure. Link 2 is reported separately under "Mapping" and in its own column of the summary
table. A `published finding` with "mapping: not seen" is weaker than one with a published mapping, and the
register should record both.

**The main mapping source.** Watson & Clark (2020), "Aligning the 'alternative' DSM-5 model with the
five-factor model", *Personality and Mental Health* 14(1), doi:10.1002/pmh.1458, PMC6960378. Seen:
`full text` (text and Tables 5, 7, 9, 10, 12). Community adults, N = 405 (some facet tables N = 3,517).
It gives correlations between each PID-5 facet and Five-Factor scores. It is cited below as "W&C 2020".

---

## (a) Rigid Perfectionism lowers reappraisal

### 1. What the term does

`deriveRegulationDefaults` (derivation engine, about lines 1235–1286; the term is at about line 1266):
`reappraisal -= (rigidPerfectionism − 0.5) × 0.1`, then clamped to [0, 1]. A character high on Rigid
Perfectionism gets a lower `reappraisalCapacity`.

Downstream, `reappraisalCapacity` is read by `RegulationStrategyPredictor` (it pins the "cognitive change"
strategy when reappraisal is high and dominant), by `RegulationCapacityModulator`, by
`EmotionRegulationGenerationPhase` (a prompt line and a staging rule at 0.40) and by
`InteractionDynamics` (lower reappraisal raises the escalation gain). So the term makes perfectionistic
characters reframe less often and escalate a little more.

**Human measure.** Habitual use of, or success at, cognitive reappraisal (Emotion Regulation
Questionnaire reappraisal scale; Cognitive Emotion Regulation Questionnaire "positive reappraisal";
laboratory reappraisal tasks) in people who differ on rigid perfectionism or
obsessive-compulsive personality traits.

**Near misses that do not count.** Expressive suppression; general "difficulties in emotion regulation"
scores; perfectionism and distress; self-rated cognitive flexibility.

### 2. Search log

- PubMed: "perfectionism emotion regulation meta-analysis" (1, irrelevant); "perfectionism cognitive
  reappraisal expressive suppression" (1); "rigid perfectionism PID-5 emotion regulation" (0);
  "obsessive-compulsive personality disorder emotion regulation reappraisal" (2); "perfectionistic
  strivings reappraisal suppression longitudinal" (1).
- Europe PMC: title perfectionis* with abstract "reappraisal" (11); the same with "meta-analysis" (0);
  "rigid perfectionism" with reappraisal (0); obsessive-compulsive personality with reappraisal or
  emotion regulation (4); PID-5 with reappraisal or the Emotion Regulation Questionnaire (5).
- OpenAlex, Semantic Scholar, Crossref: abstracts for papers without a PubMed abstract.

### 3. Sources

No meta-analysis of perfectionism and reappraisal was found.

**Crişan, Miu & Szentágotai-Tătar (2026).** *Frontiers in Psychology* 17:1893753.
doi:10.3389/fpsyg.2026.1893753. Seen: `full text` (Methods, Results, Table 3, Discussion).
141 Romanian community adults. Obsessive-compulsive personality disorder symptoms (SNAP-2) against
habitual reappraisal: r = 0.110, not significant, and the sign is positive. Against suppression:
r = 0.010. Quote (Results): "In terms of emotion regulation, a significant association was found solely
between OCPD and situation selection (r = 0.20, p = 0.017)." In the same table avoidant personality
symptoms correlated −0.224 with reappraisal and dependent symptoms −0.219. **This is a null for the
term, on the closest clinical trait.**

**Minichiello, Reasonover & Fuglestad (2024).** *Frontiers in Psychology*.
doi:10.3389/fpsyg.2024.1373461. Seen: `full text` (Table 2). 253 undergraduate athletes.
Self-oriented perfectionism against positive reappraisal: r = −0.09, not significant.
Socially prescribed perfectionism against positive reappraisal: r = −0.15, significant.
**Null for self-imposed standards; small negative for perceived outside demands.**

**Zheng, Sheng, Wang & Xu (2025).** *Frontiers in Psychiatry* 16:1631792. PMC12230016.
Seen: `full text`. 362 young employees. A path from cognitive reappraisal to perfectionism of
β = −0.201 (t = 2.919). The perfectionism items are of the "if I fail I am a failure as a person" kind,
that is, perfectionistic concerns. The model runs from reappraisal to perfectionism, the reverse of the
code's reading; as an association it agrees in sign.

**Vois, Damian & Negru-Subtirica (2026).** *Journal of Personality*. doi:10.1111/jopy.70077.
Seen: `abstract` (the publisher page showed a browser check). 454 adolescents, three waves.
Quote (abstract): "At the group-level, cross-lagged panel analyses showed a unidirectional longitudinal
relation between perfectionistic strivings and reappraisal and bidirectional longitudinal relations
between perfectionistic concerns and suppression. Conversely, at the within-person level,
random-intercept cross-lagged panel analyses showed non-significant longitudinal relations."
The sign of the strivings–reappraisal relation is not in the abstract: not seen. This is the paper the
code comment cites, and the comment describes it correctly.

**Other abstracts read (none gives a perfectionism–reappraisal correlation).**
Hayatbini, Knauft & Kalia (2021), *J. Clinical Psychology* 77(7), doi:10.1002/jclp.23124, N = 486:
reappraisal moderated the link between perfectionism and cognitive flexibility. Woodrum & Kahn (2022),
*J. Counseling Psychology* 69(2), doi:10.1037/cou0000580, N = 165: reappraisal used on the spot after
induced failure went with *more* negative affect at high perfectionistic concerns. Castro et al. (2017),
doi:10.1590/2237-6089-2016-0042, 344 students: emotion-regulation strategies mediate perfectionism and
affect. Rukmini, Sudhir & Math (2014), doi:10.4103/0253-7176.135370, 30 patients and 30 controls.
Steenkamp et al. (2015), doi:10.1521/pedi_2014_28_174: women with obsessive-compulsive personality
disorder, a general emotion-regulation-difficulties scale (a near miss). Rogier, Beomonte Zobel &
Velotti (2019/2020), doi:10.1111/sjop.12579: PID-5 and the Emotion Regulation Questionnaire in 79
gamblers and 101 controls; facet-level reappraisal results are not in the abstract.

### 4. Mapping to the PID-5 facet

No study used PID-5 Rigid Perfectionism against a reappraisal measure (Rogier may have; not seen).
W&C 2020, Table 5: Rigid Perfectionism correlates .31 with Neuroticism and .00 with Conscientiousness.
So the facet behaves more like perfectionistic *concerns* than like conscientious striving, which
favours reading the "concerns" results as the relevant ones; but no published link between the facet and
the strivings/concerns split was seen. Stoeber (2014), "Multidimensional perfectionism and the DSM-5
personality traits", *Personality and Individual Differences*, doi:10.1016/j.paid.2014.02.031:
`record only`.

### 5. Verdict

`unsourced` for the facet as coded. On neighbouring measures the picture is weak and mixed: a small
negative association for socially prescribed perfectionism (r = −0.15) and for a concerns-type scale;
nulls for self-oriented perfectionism (r = −0.09) and for obsessive-compulsive personality symptoms
(r = +0.11). It is not `contradicted`: no significant reversal was seen. Searched: three databases,
about ten queries, three full texts.

---

## (b) Impulsivity lowers working-memory span

### 1. What the term does

`deriveCapacity` (about lines 368–425; the term is at about line 393):
`wmSpan -= (impulsivity − 0.5) × 0.2`, clamped to [0, 1].
`workingMemorySpan` is the ceiling on search *breadth* (`SearchBudgetTickParticipant`:
`breadth = min(wm, breadth)`); it also feeds a learning rate in `BehavioralSynthesisPhase` and
`StrategyLearningOrchestrator`. So impulsive characters consider fewer items at once.

**Human measure.** Working-memory capacity on span tasks (operation span, consonant trigrams, digit
span) in people who differ on self-reported impulsivity.

**Near misses.** Laboratory "impulsivity" tasks (stop-signal, delay discounting); attention-deficit
diagnoses in children; working-memory *load* experiments.

### 2. Search log

- Europe PMC: title impulsiv* with title "working memory" and "meta-analysis" (0); title impulsiv* with
  title "working memory capacity" (3); author search for Gunn and Finn (8); author searches for the two
  papers named in the code comment (found both).
- PubMed abstracts for the two meta-analyses on self-report versus task impulsivity.
- Web search for the PID-5 mapping.

### 3. Sources

**Meta-analyses (about self-report versus task measures in general, not about span).**
Cyders & Coskunpinar (2011), *Clinical Psychology Review* 31(6), doi:10.1016/j.cpr.2011.06.001.
Seen: `abstract`. 27 studies. Quote: "although there is a statistically significant relationship between
multidimensional self-report and lab task impulsivity (r = 0.097), practically, the relationship is
small". Sharma, Markon & Clark (2014), *Psychological Bulletin* 140(2), doi:10.1037/a0034418.
Seen: `abstract`: "relations between these 2 measurement models are consistently low to very low".
These are about laboratory impulsivity tasks, not working-memory span, so they count neither for nor
against; they are a warning about how little questionnaires and tasks share.

**Gunn & Finn (2013).** *Alcohol* 47(1), 3–8. doi:10.1016/j.alcohol.2012.10.003. PMC3545083.
Seen: `full text` (Methods, Table 2, Discussion). 474 young adults, 57% alcohol dependent.
Eysenck impulsivity against consonant-trigram span r = −.26 and against operation-word span r = −.21
(both p < .01). Quote (Discussion): "Working memory capacity was also inversely associated with impulsive
personality." The authors also write: "there are no reports in the literature of an association between
impulsive personality and low working memory capacity", and read the causation the other way:
"Although directionality cannot be determined from these cross-sectional data, the results suggest that
reduced WMC may promote impulsivity".

**Gunn & Finn (2015).** *Personality and Individual Differences*. doi:10.1016/j.paid.2014.11.033.
PMC4269241. Seen: `full text` (Results 3.2.1, Table 2). n = 86. Executive working-memory capacity
against negative urgency (UPPS-P). Quote (Results, printed this way): "E-WMC was negatively associated
with and NU (r = −.258, p < .05)". Same laboratory as the 2013 paper.

**Eisenberg et al. (2019).** *Nature Communications*. doi:10.1038/s41467-019-10301-1. PMC6534563.
Seen: `full text` (abstract, Methods). 522 adults, 37 tasks (including digit span, spatial span,
keep-track) and 22 questionnaires (including impulsivity scales). Quote (Methods): "Task and survey DVs
had weak to no relationship with each other". The specific span-by-impulsivity correlation was not
extracted: not seen. This is a general caution, close to a null.

**Kofler et al. (2024).** *Frontiers in Psychiatry* 15:1277583. doi:10.3389/fpsyt.2024.1277583.
Seen: `abstract`. 110 children with attention-deficit or anxiety disorders. Loading working memory
reduced inhibition (d = 0.67–1.53), and there was "strong evidence against models that view working
memory deficits as secondary outcomes of underlying inhibition deficits". Children, a diagnosis, and a
load manipulation: a near miss. It bears only on the causal reading ("impulsivity lowers span"), and it
is against that reading. The code comment already says this.

**Heydarloo, Issazadeghan & Soleymani (2025).** *Memory* 33(2), 223–232.
doi:10.1080/09658211.2024.2431249. Seen: `abstract`. 201 students. Working memory here is a
*self-report* executive-function inventory, not a span task; the abstract reports a mediation path, not
the correlation. A near miss.

MacKillop et al. (2016), n = 1,252 (`abstract`): impulsive choice, impulsive action and impulsive
personality "largely unrelated to each other"; no working-memory measure. van den Bosch et al. (2023),
*eLife*, n = 94 (`full text`): no span-by-impulsivity correlation in the main text. Neither counts.

### 4. Mapping to the PID-5 facet

Partly published. Moraleda-Barreno et al. (2018), *Personality Disorders* 9(5), doi:10.1037/per0000278,
`abstract`, 110 patients: "the impulsivity facet was significant on regression models computed with lack
of premeditation, positive urgency, and negative urgency dimensions". W&C 2020: PID-5 Impulsivity
correlates −.50 with Conscientiousness and −.65 to −.76 with deliberation/cautiousness facets.
No published link between PID-5 Impulsivity and the Eysenck scale used by Gunn & Finn (2013) was seen.

### 5. Verdict

`published finding` — direction, with a small magnitude seen (r about −.2 to −.26) in two samples from
one laboratory, one of them a sample selected for alcohol dependence. Caveats that belong in the
register: the wider literature finds questionnaires and tasks barely related; the association is
cross-sectional; and both the authors and an experiment in children argue that low capacity produces
impulsive behaviour, not the reverse. No independent replication was found.

---

## (c) Cognitive-perceptual dysregulation lowers affect sensitivity

### 1. What the term does

`deriveExtractionBias` (about lines 932–975; the term is at about line 968):
`affectSensitivity -= (cpd − 0.5) × 0.1`.
Downstream (`MindMapExtractor`, about line 416): `affectSensitivity` multiplies the starting confidence
of newly extracted *inferred or speculated* nodes of kind "fear" or "desire" (stated ones are untouched;
capped at 1). So the term makes a character with odd perceptual and cognitive experiences hold its
inferences about fears and desires *less confidently*.

**Human measure.** This matters, because two different measures give opposite answers:

- *Accuracy* at reading emotions and mental states (emotion recognition, theory-of-mind tasks) and
  *clarity* about one's own feelings (difficulty identifying feelings).
- *Confidence and readiness* to attribute feelings and intentions (over-attribution, sometimes called
  hypermentalizing; attention to emotion; emotional reactivity).

The code parameter is a confidence, so the second is the closer measure.

**Near misses.** Patients with schizophrenia; negative schizotypy (flat affect, withdrawal), which is a
different PID-5 domain.

### 2. Search log

- Europe PMC: title schizotyp* with title alexithymi* (7); schizotypy emotion-recognition review (1);
  schizotypy with emotional clarity or attention to emotion (6); schizotypy theory-of-mind meta-analysis
  (2); hypermentalization with schizotypy (1); PID-5 psychoticism with schizotypy (4).
- PubMed abstracts for each hit; three open full texts fetched.

### 3. Sources

**Meta-analysis: Bora (2020).** *Schizophrenia Research* 222, 97–103.
doi:10.1016/j.schres.2020.04.024. Seen: `abstract`. 24 studies, 4,162 healthy people.
Quote: "a significant but a small negative relationship between ToM and schizotypy"; the abstract gives
d = −0.23 overall and d = −0.21 for decoding mental states, and adds "ToM abnormalities were
significantly related to both positive and negative schizotypy." Supports lower *accuracy*.

**Systematic review: Zouraraki, Karamaouna & Giakoumaki (2023).** *Early Intervention in Psychiatry*
17(2), doi:10.1111/eip.13328. Seen: `abstract`. 23 papers. Quote: "positive schizotypy was associated
with worse accuracy for positive, negative and neutral emotions and more biases." Supports lower
accuracy; "more biases" points to confident errors.

**Ozdemir, MacBeth & Griffiths (2025).** *Clinical Psychology & Psychotherapy*. doi:10.1002/cpp.70156.
PMC12447372. Seen: `full text` (Introduction, Results, Discussion). N = 420 (232 in treatment).
A network analysis: difficulty identifying feelings "served as a bridge linking positive and disorganized
schizotypy dimensions to anxiety and stress". The Introduction reports the meta-analysis the code comment
cites: "Meta-analytic evidence reports moderate positive associations between disorganized schizotypy and
both DIF and DDF, though these effects did not reach statistical significance due to the limited number of
studies (k = 3)". The authors caution that difficulty identifying feelings may reflect general distress.
The meta-analysis itself (Ozdemir, Xiao, Griffiths & MacBeth 2025) was seen only as this citation.

**Kerns (2005).** *Journal of Abnormal Psychology* 114(3), doi:10.1037/0021-843X.114.3.392.
Seen: `abstract`. 34 people high in positive schizotypy, 56 controls. Quote: they "reported greater
attention to emotions but less emotional clarity than controls". **Cuts both ways.**

**Larøi, Van der Linden & Aleman (2008).** *J. Nervous and Mental Disease* 196(12),
doi:10.1097/NMD.0b013e31818eeca4. Seen: `abstract`. n = 107. Quote: "delusion-proneness was associated
with difficulties identifying emotions, and with higher levels of fantasizing and emotionalizing".
More emotional arousability: **against** a plain "less sensitive to affect" reading.

**Wastler & Lenzenweger (2019).** *Personality Disorders* 10(6), doi:10.1037/per0000344.
Seen: `abstract`. Quote: "the schizotypy group made significantly greater self-referential
hypermentalization errors than both control groups". Over-attribution of mental states:
**against** "infers less confidently".

Also read as abstracts, adding nothing decisive: Seghers et al. (2011, n = 72), Aaron et al. (2015),
Giakoumaki (2016, review), Yang et al. (2020, n = 552), Bagby et al. (2026: difficulty identifying and
describing feelings go mainly with PID-5 Negative Affectivity and Detachment).

### 4. Mapping to the PID-5 facet

Published at domain level. Kemp et al. (2022), *J. Personality Disorders* 36(6),
doi:10.1521/pedi.2022.36.6.680, `abstract`, 1,342 young adults: "positive schizotypy was associated with
the PID-5 psychoticism domain and facets". W&C 2020: Perceptual Dysregulation correlates .53 with
Neuroticism, so some of any effect may be general distress.

### 5. Verdict

`contested`. If "affect sensitivity" means how accurately feelings are read, there is a small published
deficit (d about −0.2, from an abstract). If it means how readily and confidently feelings and intentions
are inferred — which is what the code parameter does — published results point the other way (more
attention to emotion, more emotional reactivity, more over-attribution). The term therefore depends on a
definition the code does not state.

---

## (d) Attention Seeking raises baseline arousal

### 1. What the term does

`deriveMoodBaseline` (about lines 473–534; the term is at about line 515):
`arousal += (attentionSeeking − 0.5) × 0.1`, clamped to [−1, 1]. Baseline arousal is the resting point that mood decays toward, the centre of the mood
displacement clamp, and the reference for the habit gate in (k). Mood arousal reaches the prompt as
labels such as "alert and keyed up" or "calm and unhurried", and it scales drive expression
(`DriveComposer`).

**Human measure.** Typical *felt* activation (energetic or tense arousal in mood ratings, averaged over
time) in people high on attention seeking or histrionic traits.

**Near misses.** Heart rate or skin conductance; pleasant mood without an activation component;
sensation seeking.

### 2. Search log

- Europe PMC: attention seeking with PID-5 and extraversion (0); title extraversion with arousal terms
  (8); title histrionic with arousal, heart rate, activity level or physiology (0); author searches for
  work on extraversion and activated affect (7 and 11).
- OpenAlex: a published link between the three-dimensional mood model and the Five-Factor traits (not
  found by search).
- Web search for the facet's Five-Factor correlates (found W&C 2020).

### 3. Sources

No study of attention seeking or histrionic traits against felt arousal was found. The evidence is a
two-step chain through extraversion.

**Step 1, the facet and extraversion: W&C 2020** (`full text`). Attention Seeking correlates .42 with
Extraversion, −.43 with Agreeableness, .30 with Openness, .15 with Neuroticism (Table 5). Within
extraversion (Table 7): .56 with ascendance, .31/.49 with assertiveness, .36/.52 with
excitement-seeking, but only .26 (N = 405) and .06 (N = 3,517) with activity level, .16 with positive
emotions, .05 with liveliness. **The facet tracks the dominant, excitement-seeking side of extraversion
and hardly at all the energetic side.**

**Step 2, extraversion and activated mood.**
Smillie, DeYoung & Hall (2015), *Journal of Personality* 83(5), doi:10.1111/jopy.12138.
Seen: `abstract`. N = 437 and N = 262. Quote: "extraversion was most clearly associated with positive
affect as conceptualized within a major factor model of affect-specifically, as positive activation ...
This was also the case for the assertiveness and enthusiasm aspects of extraversion." Supports the
direction for trait ratings of mood. Magnitude: not seen.

Wilt & Revelle (2019), *Personality and Individual Differences*, doi:10.1016/j.paid.2017.12.032,
PMC6168084. Seen: `full text` (Methods, Table 3, Discussion). 78 people rated momentary mood for a week;
the extraversion scale included "Demand to be the center of interest". Extraversion predicting average
energetic arousal: b = −.08, not significant; tense arousal: −.25, not significant. Quote (Results):
"All traits except for extraversion showed positive, bivariate associations with EA." **A null, on the
measure closest to the code's variable.**

Lucas & Fujita (2000), *JPSP* 79(6), `abstract`: a meta-analysis of extraversion and pleasant affect,
"moderate to strong correlations", weaker for momentary mood reports. Pleasant affect is not arousal:
near miss.

The code comment's own source: King, Bayon, Clark & Taylor (1988), *Psychiatry Research* 25(1), 65–72.
doi:10.1016/0165-1781(88)90159-X. Seen: `abstract`. 48 patients with panic disorder (35 interviewed for
personality-disorder traits) wore a monitor recording heart rate and movement. Quote: "There was a
significant positive correlation between histrionic traits and activity level and a significant negative
correlation between sociability and heart rate." Size of the correlation: not seen. This is how much
people moved, in patients; it is not how activated they felt. A near miss, and the code comment already
says so.

### 4. Mapping to the PID-5 facet

Published (W&C 2020), and it weakens the chain: the facet's correlation with the activity side of
extraversion is .06 to .26.

### 5. Verdict

`unsourced` for the direct claim. The indirect route through extraversion has one supporting abstract
(trait-rated positive activation) and one full-text null (momentary energetic arousal, n = 78), and the
facet is only weakly tied to the part of extraversion that carries activation. Searched: two databases
and the web, about eight queries, two full texts.

---

## (e) The Perseveration terms

Perseveration appears in seven places. They are taken together because they draw on the same small
literature, then given separate verdicts.

### 1. What the terms do

| # | Method (derivation engine) | Code | Effect on the character |
|---|---|---|---|
| e1 | `deriveCapacity` (about line 413) | `associative -= (pv − 0.5) × 0.1` | Lower ceiling on how far search may move from the starting topic |
| e2 | `deriveRecurringThoughtConfig` (about line 1414) | `fixation -= (pv − 0.5) × 0.15` | A recurring thought is classed as a fixation at a lower score |
| e3 | `deriveSearchBudgetDefaults` (about line 1715) | `lateralityMidpoint += (pv − 0.5) × 0.15` | Less lateral movement in search |
| e4 | same (about line 1717) | `convergenceMidpoint -= (pv − 0.5) × 0.1` | More pressure to converge on a synthesis |
| e5 | `deriveHabituationConfig` (about line 1179) | `habRate -= (pv − 0.5) × 0.1` | Emotional response to a repeated event fades more slowly |
| e6 | same (about line 1181) | `repTol += (pv − 0.5) × 1.0` | More repetitions are tolerated before "failure to habituate" can be flagged |
| e7 | `deriveBeliefResistanceFactor` (about line 1895) | `+0.3 × (pv − 0.5)` | Beliefs already revised once resist further revision more (see (i)) |

What the code comments say today: e1 cites Fischer et al. (2026); e2 cites Davis & Nolen-Hoeksema (2000);
e3 and e4 cite Chamberlain (2006); e5, e6 and e7 are marked "design choice".

Downstream: `associativeReach` caps laterality and also feeds a base rate in the personality network and
the drive adaptation rate. The habituation rate enters
`remainingFraction = (1 − rate × (1 − intensity))^repetitions` in `AppraisalTickParticipant`.
Repetition tolerance and the novelty threshold together decide "failure to habituate", which can set
convergence to zero in `SearchBudgetTickParticipant`.

One thing to note from the code alone: the `SearchBudget` documentation says convergence 0 means
"fixation/rumination". Term e4 moves perseverative characters *away* from that pole while term e2 moves
them *toward* being classed as fixated. No literature bears on which is intended.

**Human measures.** For e1 and e3: originality and remoteness of ideas (divergent thinking, remote
associates). For e2: repetitive thinking (rumination, worry). For e4: early closure in idea generation.
For e5: how fast an emotional or bodily response fades when the same stressor is repeated. For e6:
tolerance of sameness. In each case the trait side should be trait perseveration.

**The trait side is the weak point.** Studies measure perseveration either as errors on a rule-shifting
task (Wisconsin Card Sorting) or as trait rumination. Neither is the PID-5 Perseveration questionnaire
facet.

### 2. Search log

- Europe PMC: PID-5 with perseveration and set-shifting, card sorting, cognitive flexibility or task
  switching (5, none relevant); PID-5 with perseveration and rumination, repetitive negative thinking or
  worry in abstracts (0); PID-5 with executive function and facets (0); rumination with executive
  function meta-analysis in titles (0); cognitive flexibility in obsessive-compulsive disorder (2);
  executive functions with divergent thinking or creativity meta-analysis in titles (0); title rumination
  with habituation or repeated stress (4); obsessive, rumination or worry with habituation of startle,
  skin conductance or amygdala in titles (0).
- PubMed: "rumination core executive functions meta-analysis" (1); "perseverative cognition
  physiological meta-analysis" (3); "rumination attentional scope narrowing" (6); rumination,
  perseverative thinking or worry with attentional breadth or scope (10); "need for closure" with
  rumination, perseveration or obsessive (5); perseveration or rumination in titles with boredom,
  sameness, repetition or monotony (8, none relevant).
- OpenAlex: three searches for a link between the PID-5 Perseveration facet and rumination, cognitive
  flexibility or card sorting (nothing relevant); executive functions and divergent thinking (found one
  open full text).
- Web search: PID-5 "Perseveration" facet with rumination, cognitive flexibility, set-shifting or card
  sorting (no study found).

### 3. Sources

**Set-shifting and originality (e1, e3).**

Fischer et al. (2026), "Set-shifting and task-switching make differential contributions to divergent
thinking in adolescence", *BMC Psychology* 14. doi:10.1186/s40359-026-04584-5. PMC13185229.
Seen: `full text` (abstract, Methods for the card-sorting score, Results, Limitations). 344 adolescents.
The card-sorting score is the reversed count of perseverative errors. In the final regression step it
predicted fluency (β = 0.16, p = .01) and originality (β = 0.19, p = .001). In the same step a
task-switching score predicted *lower* originality (β = −0.15, p = .003); two other flexibility tasks
were not significant. Quote (abstract): "set-shifting, as indexed by Wisconsin Card Sorting Task
performance, was a positive predictor of both fluency ... and originality ... In contrast, task-switching
performance predicted lower originality". The authors' own conclusion: "cognitive flexibility is not a
unitary construct; rather, its distinct components exert separable and, at times, opposing influences on
divergent thinking." This is the paper the code comment cites; the comment is accurate but leaves out the
opposite-signed result.

Zabelina, Friedman & Andrews-Hanna (2019), "Unity and diversity of executive functions in creativity",
*Consciousness and Cognition*. doi:10.1016/j.concog.2018.12.005. PMC6594373. Seen: `full text`
(abstract, Methods, Results 3 and 3.1, Discussion). 47 adults. Quote (Results): "Based on the standard
p-value statistical significance, fluency and originality of divergent thinking were not associated with
any of the EFs". **A null for shifting and originality**, in a small sample.

**Rumination and breadth of attention (e1, e3).** All `abstract`.

Whitmer & Gotlib (2013), "An attentional scope model of rumination", *Psychological Bulletin* 139(5),
1036–61. doi:10.1037/a0030923. A review and a model. Quote: the model "posits that a constricted array
of thoughts, percepts, and actions that are activated in WM or available for selection from long-term
memory affects the control functioning of trait ruminators." The same abstract reports that trait
rumination goes with "an enhanced ability to ignore distracting information".

Fang, Sanchez & Koster (2017), *Biological Psychology* 123, 278–285.
doi:10.1016/j.biopsycho.2016.10.011. Sample size: not seen. Reading through a moving window while eye
movements were recorded. Quote: "people with high levels of trait rumination are characterized by a
narrower attentional scope when processing information."

Fang, Sanchez-Lopez & Koster (2019), *Emotion* 19(7), 1259–1267. doi:10.1037/emo0000516. n = 56.
Quote: "individuals with higher levels of trait rumination showed a narrower attentional scope in
general." Same laboratory and task as the 2017 study.

Ben Zaken Linn, Cohen & Weinbach (2025), *Emotion* 25(7), 1668–1676. doi:10.1037/emo0001540.
72 participants; rumination was induced, not measured as a trait. It shifted processing toward detail.
The authors also say that "empirical data that support the theoretical link between rumination,
acceptance, and the attentional scope are scarce."

These support a narrower scope in trait ruminators. The measure is how much text is taken in at a
glance, not how remote a person's ideas are, so it is a near miss for e1 and e3 in the supporting
direction.

**Need for closure (e4).** Mancini, D'Olimpio, Del Genio, Didonna & Prunetti (2002), *Journal of Anxiety
Disorders* 16(4), 401–11. doi:10.1016/s0887-6185(02)00133-0. Seen: `abstract`. Non-clinical sample; size
not seen. Quote: "the need for cognitive closure cannot be considered as a strong predictor of
obsessions and compulsions." **A null** on the nearest measure found (obsessive symptoms, not trait
perseveration).

**Rumination and set-shifting (e2).**

Meta-analysis: Yang, Cao, Shields, Teng & Liu (2017), *Depression and Anxiety* 34(1), 37–50.
doi:10.1002/da.22539. Seen: `abstract`. 34 studies, 3,066 participants. Quote: "Analysis revealed
significant negative associations between rumination and both inhibition (r = -.23) and set-shifting
(r = -.19). There was no significant association between rumination and working memory."

Davis & Nolen-Hoeksema (2000), "Cognitive inflexibility among ruminators and nonruminators",
*Cognitive Therapy and Research* 24(6). doi:10.1023/A:1005591412406. `record only` (no abstract in
OpenAlex or Semantic Scholar; the open copy is on a host this session could not reach). This is the
source named in the code comment; its content was not seen.

**Rule-shifting in obsessive-compulsive disorder (e3, e4).**

Chamberlain, Fineberg, Blackwell, Robbins & Sahakian (2006), *American Journal of Psychiatry* 163(7),
1282–4. doi:10.1176/ajp.2006.163.7.1282. Seen: `abstract`. 20 patients with obsessive-compulsive
disorder, 17 with trichotillomania, 20 controls. Quote: "Only patients with OCD showed deficits in
cognitive flexibility." A patient group and a rule-shifting task; it says nothing about breadth of search
or pressure to converge. A near miss for e3 and e4.

**Rumination and habituation to a repeated stressor (e5).**

Meta-analysis (prolonged activation, not habituation as such): Ottaviani et al. (2016),
*Psychological Bulletin* 142(3), 231–259. doi:10.1037/bul0000036. Seen: `abstract`. 60 studies.
Perseverative thinking went with higher blood pressure (g = .45 and .51 in experiments), heart rate
(g = .28 and .20) and cortisol (g = .36 and .32).

Johnson, Lavoie, Bacon, Carlson & Campbell (2012), *Psychosomatic Medicine* 74(3), 258–62.
doi:10.1097/PSY.0b013e31824c3ef2. Seen: `abstract`. 82 undergraduate women, the same emotional-recall
task on two occasions. Quote: "participants who displayed higher levels of trait rumination showed less
SBP ..., diastolic blood pressure ..., and heart rate ... adaptation to the laboratory mental stress
task at the second exposure". Supports the direction, for a trait measure, on a bodily response.

Gianferante et al. (2014), *Psychoneuroendocrinology* 49, 244–52. doi:10.1016/j.psyneuen.2014.07.021.
PMC4165793. Seen: `full text` (abstract, Results, Discussion). 27 adults, the same social stress test on
two days. Rumination reported after the first test predicted the cortisol response to the second
(r = 0.51, p = .006). But this was rumination in the moment, and it held "independently of ... trait
rumination"; the Discussion says "we were unable to replicate previously described relationships between
trait rumination and HPA axis stress responses". **Supports the direction for state rumination; a null
for the trait.**

Janson-Schmitt, Haessner, Moeller & Rohleder (2026), *Biopsychosocial Science and Medicine* 88(3).
doi:10.1097/PSY.0000000000001458. Seen: `abstract`. 47 people randomised to guided rumination or a
neutral topic between two stress tasks. Reduced cortisol habituation in the rumination group
(t(45) = −2.01, p = .025). But: "No significant group differences were observed in self-reported affect
or state rumination." **The bodily response habituated less; the felt response, which is what the code
models, did not differ.**

**Tolerance of repetition (e6).** One PubMed query (above); nothing relevant. No source.

### 4. Mapping to the PID-5 facet

Not seen. No study linking PID-5 Perseveration to card-sorting errors, set-shifting, rumination or
habituation was found in seven targeted searches. W&C 2020, Table 5: Perseveration correlates .54 with
Neuroticism, −.39 with Conscientiousness, −.35 with Agreeableness and −.01 with Openness — it behaves as
a negative-emotion facet. Whether it measures what the tasks measure is unknown.

### 5. Verdicts

- **e1 associative reach, e3 laterality:** `contested`. One study of 344 adolescents supports the
  direction for card-sorting perseveration; the same study finds the opposite sign for task-switching;
  a study of 47 adults finds nothing. Two small studies from one laboratory (abstracts) find a narrower
  attentional scope in trait ruminators, which is a near miss in the supporting direction.
- **e2 fixation threshold:** `published finding (direction; r = −.19 seen in an abstract)` for
  rumination going with poorer set-shifting. The named source in the code was not seen.
- **e4 convergence:** `unsourced`. The set-shifting literature and one query on need for closure were
  searched. Nothing measured pressure to converge in perseverative people; the one nearby result (need
  for closure and obsessive symptoms) is a null.
- **e5 habituation rate:** `published finding (direction only)` for rumination and slower *bodily*
  habituation to a repeated stressor (one trait study, one state study, one experiment), with a trait
  null in one study and no difference in *felt* affect in the experiment.
- **e6 repetition tolerance:** `unsourced`. One targeted query, nothing relevant.
- **e7 belief resistance:** see (i); `unsourced`.

For all seven, mapping from the PID-5 facet to the studied measure: not seen.

---

## (f) `deriveHabitDefaults`

### 1. What the terms do

`deriveHabitDefaults` (about lines 679–713) starts from `habitThreshold = 10`, `arousalOnset = 0.3`,
`arousalWidth = 0.3`. The code comment says: "All terms in this stage are design choices (no source)."

- **Impulsivity:** `habitThreshold = round(habitThreshold − (impulsivity − 0.5) × 10)`, clamped to
  [3, 20]. In `HabitReliabilityComputer`, `experienceDepth = min(1, sourceCount / habitThreshold)`.
  So an impulsive character needs fewer past episodes before a habit counts as fully formed.
- **Anxiousness:** `arousalOnset += (anxiousness − 0.5) × 0.4`, clamped to [0.1, 0.7]. The arousal gate
  (see (k)) starts closing at a higher arousal for anxious characters, so their habits stay available
  at higher arousal.
- `arousalWidth` is a constant.

**Human measures.** For Impulsivity: how quickly behaviour becomes habitual with repetition. The
available studies measure something nearby — how much behaviour is under goal-directed rather than
habitual control at one time point. For Anxiousness: whether arousal disrupts habits less in anxious
people. No study measures that; the nearest is whether trait or state anxiety changes the balance of
control at all.

### 2. Search log

- Europe PMC: title impulsiv* with goal-directed, habit* or model-based (28); anxiety or worry with
  goal-directed, model-based, habit formation or habitual in titles (67, mostly irrelevant); one
  author's goal-directed work (11); "trait anxiety" with outcome devaluation, slips of action, two-step
  task, habitual control or habit learning in abstracts (1); anxiety or neuroticism with habit strength,
  habit formation or automaticity in titles (63, none relevant).
- Four full texts fetched.

### 3. Sources

**Impulsivity.**

Hogarth, Chase & Baess (2012), *Quarterly Journal of Experimental Psychology* 65(2), 305–16.
doi:10.1080/17470218.2010.518242. PMC3471322. Seen: `full text` (Method, Results, Table 2).
64 student smokers, an outcome-devaluation test. Motor impulsivity (Barratt scale) against the
devaluation effect: r = −.26, p < .05. Non-planning: r = −.14, not significant. Attention: r = −.07,
not significant. Quote (abstract): "Reduced goal-directed control was selectively associated with the
Motor Impulsivity factor of Barrett's Impulsivity Scale (BIS), which reflects propensity for action
without thought."

Gillan, Kosinski, Whelan, Phelps & Daw (2016), *eLife* 5:e11305. doi:10.7554/eLife.11305. PMC4786435.
Seen: `full text` (Results, Table 1, factor analysis, Discussion). Online sample, N = 1,413, a two-step
decision task. Total impulsivity score predicting model-based (goal-directed) learning: β = −0.034,
SE = 0.01, p = .007 (Table 1). The paper's main point is that the deficit belongs to a
"compulsive behaviour and intrusive thought" factor, on which impulsivity items load only weakly.

Deserno et al. (2015), *Translational Psychiatry* 5, e659. doi:10.1038/tp.2015.139. Seen: `abstract`.
50 people from the top and bottom of 452 on the Barratt scale. Quote: "Both groups did not differ
regarding the balance of model-free and model-based control, but high-impulsive individuals showed a
subtle but significant accentuation of model-free control alone." **A partial null.**

**Anxiousness.**

Gillan et al. (2016), same paper. Trait anxiety predicting model-based learning: β = −0.006, SE = 0.02,
p = .78 (Experiment 1, N = 548) and β = −0.008, SE = 0.01, p = .50 (Experiment 2, N = 1,413).
Quote (Discussion): "We found no association between 'Anxious-Depression' and deficits in goal-directed
control". **Null.**

Gillan et al. (2021), "Experimentally induced and real-world anxiety have no demonstrable effect on
goal-directed behaviour", *Psychological Medicine* 51(9), 1467–78. doi:10.1017/S0033291720000203.
PMC8311820. Seen: `full text` (Methods, Results of Experiments 1–2, Discussion). Anxiety was induced by
breathing air with 7.5% carbon dioxide. Experiment 1 (N = 88, between groups): self-reported anxiety and
heart rate rose (both p < .001); sensitivity to instrumental contingency did not differ (F(1, 86) = 0.22,
p = .64; Bayes factor for the null 16.81). Experiment 2 (N = 50, within person): "CO2 had no effect on
model-based planning (β = −0.03, s.e. = 0.04, p = 0.44)", Bayes factor for the null 3.5.
Quote (Discussion): "trait (Gillan et al., 2016), and now state, anxiety do not have a clear detrimental
effect on goal-directed planning in human subjects." **Null**, and directly relevant to (k) as well.

No study was found that tests whether trait anxiety changes how arousal affects habits.

### 4. Mapping to the PID-5 facets

Impulsivity: W&C 2020 gives PID-5 Impulsivity −.50 with Conscientiousness and −.65 to −.76 with
deliberation and cautiousness. A published link to the Barratt scale used in all three studies: not seen.
Anxiousness: W&C 2020 gives .69 with Neuroticism; the studies used a standard trait-anxiety inventory.

### 5. Verdicts

- **Impulsivity lowers the habit threshold:** `published finding (direction only)` — impulsive people
  show somewhat weaker goal-directed control (r = −.26 in 64 smokers; a small significant effect in
  1,413 online adults), with one partial null. The studies do not show that habits form after fewer
  repetitions; that step is an inference.
- **Anxiousness raises the arousal onset:** `unsourced`. The interaction has not been tested anywhere
  that was found, and the simpler questions (does trait anxiety, or induced anxiety, change the balance
  of control) both came back null in large or well-controlled studies.
- **Base values, the constant width, and the clamps:** `engineering choice` (model units; not claims
  about people).

---

## (g) `deriveChannelModulationDefaults`

### 1. What the terms do

`deriveChannelModulationDefaults` (about lines 1854–1879; marked in the code as "Design choice (no
source): facet composites standing in for openness/conscientiousness") builds two composites:

- "openness" = mean of (1 − Withdrawal), (1 − Intimacy Avoidance), (1 − Suspiciousness);
- "conscientiousness" = mean of a rule-following number (strict 0.8, principled 0.5, flexible 0.2) and
  (1 − Impulsivity).

It then shifts eight settings (O and C are the composites, each term is `setting += (x − 0.5) × k`):

| Setting | Driver | k | What the setting does in `SearchBudgetTickParticipant` |
|---|---|---|---|
| specific depth boost | C | 0.08 | Specific curiosity adds depth |
| specific breadth penalty | C | 0.06 | Specific curiosity removes breadth |
| high-comprehension convergence boost | C | 0.08 | Good understanding adds convergence |
| diversive breadth boost | O | 0.10 | Diversive curiosity adds breadth |
| diversive laterality boost | O | 0.08 | Diversive curiosity adds lateral movement |
| diversive convergence penalty | O | 0.06 | Diversive curiosity removes convergence |
| low-comprehension laterality boost | O | 0.08 | Poor understanding adds lateral movement |
| deprivation convergence boost | Anxiousness | 0.08 | "Need to know" curiosity adds convergence |

**Human measures.** Whether open people explore more widely when curious; whether conscientious people
dig deeper and close sooner; whether anxious people push harder for closure when they feel a gap in
knowledge. The nearest published measures are amounts and styles of information seeking in choice tasks.

### 2. Search log

- OpenAlex: interest and deprivation types of curiosity with the Five-Factor traits (67, none direct);
  the five-dimensional curiosity scale with the Five-Factor traits; curiosity types with ambiguity
  tolerance and need for closure.
- Europe PMC: curiosity with deprivation sensitivity and Five-Factor terms (7); title openness with
  information seeking, exploration or curiosity (11); title conscientiousness with curiosity,
  information seeking, exploration or persistence (0); conscientiousness with explore–exploit or
  information sampling in abstracts (0); anxiety or intolerance of uncertainty with information seeking
  or exploration in titles (23).
- One full text fetched; six abstracts read.

### 3. Sources

**Jach et al. (2024)**, "Individual differences in information demand have a low dimensional structure
predicted by some curiosity traits", *PNAS* 121. doi:10.1073/pnas.2415236121. PMC11551435.
Seen: `full text` (abstract, Results, Discussion). 820 people, 9 information-seeking tasks, 15 traits
including all five Five-Factor traits and five curiosity dimensions. Quote (Results): "A striking aspect
of these findings is that the core measures of trait curiosity—joyous exploration, deprivation
sensitivity, and openness to experience—did not emerge as significant predictors in our analyses."
What did predict: people with "more uncertainty-focused information demand tended to have higher scores
on need for cognition, stress tolerance, and behavioral inhibition, and lower scores on thrill seeking
and extraversion." Conscientiousness and neuroticism were in the model and are not among the predictors
the authors report. **Null for openness; nothing for conscientiousness.**

**Jach & Smillie (2020/2021)**, "Testing the information-seeking theory of openness/intellect",
*European Journal of Personality*. doi:10.1002/per.2271. Seen: `abstract`. n = 151 and n = 301.
Quote: "openness/intellect did not predict information seeking." Also: "trait curiosity ... predicted
information seeking in both studies, and uncertainty intolerance (inversely related to
openness/intellect) predicted information seeking in Study 2." **Null for openness; support for an
anxiety-like route to information seeking.**

**Smillie et al. (2021)**, *Cognitive, Affective & Behavioral Neuroscience* 21(5), 993–1009.
doi:10.3758/s13415-021-00900-1. Seen: `abstract`. N = 139 and N = 164. Quote: "most measures of
openness/intellect were unrelated to costly information preference in both experiments, and some
predicted a decreased willingness to incur a cost for information." **Null, partly reversed.**

**Jach & Smillie (2019)**, *Journal of Research in Personality*. doi:10.1016/j.jrp.2019.02.003.
Seen: `abstract`. Self-rated tolerance of ambiguity went with openness (positively) and neuroticism
(negatively), but "behavioral choice measures of ambiguity tolerance demonstrated poor reliability and
were unrelated to self-reported ambiguity tolerance and basic personality traits."

**Anxiety and information seeking.**
Bartoszek et al. (2022), *Behaviour Research and Therapy* 154. doi:10.1016/j.brat.2022.104125.
Seen: `abstract`. N = 174. People high in intolerance of uncertainty sought more information than those
low in it when the threat was of low relevance; no difference when relevance was high.
Fan, Gershman & Phelps (2023), *Nature Human Behaviour* 7(1), 102–113. doi:10.1038/s41562-022-01455-y.
Seen: `abstract`. Two studies, total N = 985. Quote: "Trait somatic anxiety ... was inversely correlated
with directed exploration and undirected exploration". **Against** "anxious people seek more".

Three papers that probably report curiosity-type correlations with anxiety, closure and
self-regulation could not be read: Litman (2010), doi:10.1016/j.paid.2009.11.005; Lauriola et al.
(2015), doi:10.1016/j.paid.2015.04.017; Kashdan et al. (2018), doi:10.1016/j.jrp.2017.11.011.
All `record only`.

### 4. Mapping to the PID-5 facets

This is where the stage has its clearest problem. W&C 2020, Table 5 (`full text`):

| PID-5 facet | with Openness | with Extraversion | with Agreeableness | with Neuroticism |
|---|---|---|---|---|
| Withdrawal | −.23 | −.52 | −.30 | .52 |
| Intimacy Avoidance | −.09 | −.28 | −.26 | .35 |
| Suspiciousness | −.13 | −.17 | −.53 | .51 |

The "openness" composite is built from facets that barely correlate with Openness. What it measures is
closer to extraversion, agreeableness and low neuroticism. In the same paper (Table 10) even the
Psychoticism facets, the PID-5 content nearest to Openness, mostly correlate below .30 with Openness
facets. For the "conscientiousness" composite, Impulsivity correlates −.50 with
Conscientiousness, so half of it is defensible; the rule-following axis has no published mapping.

One incidental point: if the composite is read as extraversion, Jach et al. (2024) found extraversion
going with the random, less uncertainty-directed style of exploration. That is loosely the same direction
as "more diversive breadth", but it is a different trait name and a different measure, so it counts
neither way.

### 5. Verdicts

- **The four "openness" terms:** `unsourced` as coded — the composite has no published link to Openness.
  For Openness proper, behavioural evidence is null in three papers (one full text, two abstracts) and
  positive only for self-rated tolerance of ambiguity; that would be `contested`, leaning null.
- **The three "conscientiousness" terms:** `unsourced`. No study of conscientiousness and depth or
  closure of exploration was found; in the one large study that included it, it was not a reported
  predictor.
- **Anxiousness and the deprivation convergence boost:** `contested`. Intolerance of uncertainty and
  behavioural inhibition go with more information seeking (three sources); somatic trait anxiety goes
  with less directed exploration (N = 985). None of these measures pressure to converge.

---

## (h) Novelty threshold by risk appetite

### 1. What the term does

`RISK_NOVELTY_THRESHOLD` (about lines 153–158): conservative 0.2, measured 0.3, bold 0.4. In
`deriveHabituationConfig` (about lines 1172 and 1196): `novelty += (riskTaking − 0.5) × 0.2` and
`novelty -= (anxiousness − 0.5) × 0.1`.

What the code comments say today: the map is a "design choice" (with a note that a larger first orienting
response in sensation seekers "does not by itself determine a novelty threshold"); the Risk Taking term
is a "design choice (no source)"; the Anxiousness term cites Blackford et al. (2013) and Avery &
Blackford (2016). The neighbouring map for the habituation *rate* by risk appetite carries its own
`contested` entry with five sources; they bear on this term too and all five are covered below.

Downstream (`SearchBudgetTickParticipant.computeConvergence`): a topic counts as "failure to habituate"
when it has recurred more often than the repetition tolerance **and** its novelty score is still above
the novelty threshold; that flag can set convergence to zero. So a higher threshold means a repeated
topic must still look more novel before it is treated as unhabituated. Bold characters are flagged less
often; conservative and anxious characters more often.

**Human measure.** There are two candidate readings, and they do not agree:

- *Reading A — the novelty response itself.* Does a novelty or orienting response keep firing in
  risk-takers (sensation seekers) as stimuli repeat? If it does, a faithful model would show bold
  characters as unhabituated *more* often, not less — the opposite of what a higher threshold for bold
  characters produces.
- *Reading B — a failure of habituation as a sign of distress.* Do anxious or cautious people fail to
  settle when a stimulus repeats? That would support flagging conservative and anxious characters more.

### 2. Search log

- Europe PMC: sensation seeking or novelty seeking with habituation, orienting, repeated, repetition,
  boredom susceptibility or novelty in titles (8); one author's psychophysiology papers (2); trait
  anxiety, anxiety or neuroticism with habituation and skin conductance, electrodermal, amygdala, startle
  or orienting in titles (15).
- PubMed, by author and title: the sources named in the code comments for the two neighbouring terms
  (the startle-habituation papers and the inhibited-temperament papers).
- Five full texts fetched; twelve abstracts read (five of them for the papers also read in full);
  three more records had no abstract.

### 3. Sources

**Sensation seeking (Reading A).**

Zuckerman (1990), "The psychophysiology of sensation seeking", *Journal of Personality* 58(1), 313–45.
doi:10.1111/j.1467-6494.1990.tb00918.x. Seen: `abstract` (a review). Quote: "High sensation seekers tend
to give stronger physiological orienting responses than lows to novel stimuli of moderate intensity ...
Lows tend to show defensive responses as defined by heart-rate acceleration."

Neary & Zuckerman (1976), *Psychophysiology* 13(3), 205–11. doi:10.1111/j.1469-8986.1976.tb00098.x.
`record only` — PubMed holds no abstract for it. The code comment describes this paper from an abstract
seen in an earlier audit; it could not be re-checked here.

Zheng et al. (2010), *International Journal of Psychophysiology* 76(2), 57–63.
doi:10.1016/j.ijpsycho.2010.02.003. Seen: `abstract`. Group sizes: not seen. Quote: "the Pd3 component
reflecting purely novelty processing was enhanced and less habituated in the high sensation seeking
participants. The current findings implicated that low sensation seekers showed sensitivity to novelty
detection, whereas high sensation seekers displayed stronger and more sustained novelty appraisal."

Jiang, Mei, Yi & Zheng (2019), "Effects of sensation seeking on habituation to novelty: An EEG study",
*Neuropsychologia* 129, 133–140. doi:10.1016/j.neuropsychologia.2019.03.011. Seen: `abstract`.
20 high and 20 low sensation seekers. Quote: "both the novelty P3 and midfrontal theta power decreased
from the first to the second half for LSS but not for HSS."

Jiang et al. (2009), *Psychiatry Research: Neuroimaging* 173(2), 100–6.
doi:10.1016/j.pscychresns.2008.09.012. PMC2774088. Seen: `full text` (Introduction, Discussion, figure
captions, Table 1). n = 34 (top and bottom quartiles on a brief sensation-seeking scale); pictures
repeated one to three times. Figure caption: the brain response "reduced with repetition of a stimulus
among the low sensation seekers, i.e. a clear adaptation process in LSS, but remained constant or no
adaptation among the high sensation seeking group." The authors read this the other way round
(Discussion): "ERPs of high sensation seekers were less sensitive to repetition than those of low
sensation seekers, perhaps reflecting more rapid adaptation to repeated images among high sensation
seekers." Response timing correlated with boredom susceptibility (r = 0.61, p < .01).

A different response, the startle reflex (a defensive reflex, not a response to novelty):

LaRowe, Patrick, Curtin & Kline (2006), *Biological Psychology* 72(3), 257–64.
doi:10.1016/j.biopsycho.2005.11.008. Seen: `abstract`. Sample size: not seen. Quote: "Higher EPQ
Extraversion and higher SSS scores were associated with faster, more rapid startle habituation."
Also, in the first sample only: "lower scores on the Constraint (CON) factor of the MPQ (reflecting
greater impulsiveness, risk-taking, and nonconformity) were also associated with faster startle
habituation." The extraversion result was repeated in a second sample; the abstract does not say the
sensation-seeking result was. **With the direction of the map.**

Blanch, Balada & Aluja (2014), *International Journal of Psychophysiology* 91(3), 232–9.
doi:10.1016/j.ijpsycho.2014.01.001. Seen: `abstract`. Sample size: not seen. Quote: "Contrary to
expectations, Extraversion and Sensation Seeking did not relate with habituation in ASR." **Null.**

Ridgeway & Hare (1981), *Psychophysiology* 18(6), 613–8. doi:10.1111/j.1469-8986.1981.tb01833.x.
`record only` (PubMed holds no abstract).

Taken together: on brain responses to repeated pictures and sounds, three small studies agree that the
response changes *less* with repetition in high sensation seekers. Two papers (which share an author)
call that sustained novelty processing (Reading A, against the direction of the map); the third calls it
adaptation so fast it is already complete (with the map). On the startle reflex, one study finds faster
habituation in sensation seekers (with the map) and one finds no relation.

**Anxiety (Reading B, and the Anxiousness sub-term).**

Blackford, Allen, Cowan & Avery (2013), *Social Cognitive and Affective Neuroscience* 8(2), 143–50.
doi:10.1093/scan/nsr078. PMC3575717. Seen: `full text` (Methods, Results, Discussion). 19 adults with an
extremely inhibited temperament and 20 with an extremely uninhibited one (top and bottom 15% on two
self-report scales); brain response to repeated neutral faces. Quote (Results): "habituation differed
by temperament group, F(1, 37) = 10.98, P = 0.002" (right amygdala). Quote (abstract): "in individuals
with an inhibited temperament, the amygdala and hippocampus failed to habituate across repeated
presentations of faces." The authors' own limit: "it remains unknown whether habituation in inhibited
individuals is slowed, delayed or completely fails." Six of the 19 had an anxiety or depressive
disorder; the paper reports that the group difference "remained significant in the healthy subsample".
Supports the direction. This is the first source named in the code comment.

Avery & Blackford (2016), *Social Cognitive and Affective Neuroscience* 11(11), 1832–40.
doi:10.1093/scan/nsw095. Seen: `abstract` (the open copy is not released through the programming
interface). Sample size: not seen. Quote: "Higher social fearfulness was associated with slower
habituation across regions of the social brain". Supports the direction; same laboratory.

Bas-Hoogendam et al. (2019), *Depression and Anxiety* 36(12), 1143–53. doi:10.1002/da.22962.
PMC6916167. Seen: `full text` (Methods, Results, Limitations). 110 members of families with social
anxiety disorder, aged 9 to 61; 105 after quality control. Social anxiety was a questionnaire score,
standardised across the adult and adolescent scales. Quote (Results): "SA-level was associated with
reduced neural habituation in the right amygdala (cluster characteristics: 27 voxels, p = .013; max
z-value = 2.82) and right hippocampus (cluster characteristics: 136 voxels, p = .04; max z-value =
3.13". Follow-up analyses "indicated that family members with higher SA-levels showed a failed
habituation response, and not a heightened novelty response". The authors' own limit (Limitations):
"These results did, however, not survive thresholding at the whole-brain level ... and had small effect
sizes, emphasizing the need for replication studies". Supports the direction, weakly; a co-author is
shared with the two papers above.

All three are about social fear and faces, measured in the brain, not about felt novelty.

Campbell et al. (2014), *Cognition and Emotion* 28(1), 46–58. doi:10.1080/02699931.2013.799062.
PMC3778127. Seen: `full text` (abstract, Methods, Results, Table 2). Two student samples, total N = 178.
Quote (abstract): "individuals with higher levels of AS evidenced deficits in startle habituation, but
the strength of this relationship was somewhat dependent on the definition of startle habituation".
Regression weights for anxiety sensitivity on raw habituation: β = −.234 and −.328 in the two samples.
The study also measured the broad trait (negative temperament, which the authors describe as closely
related to neuroticism). Quote (Results): "NT was not associated with startle reduction in either
sample (both p's > .24)." **So: support for the narrow fear of anxiety symptoms, and a null in two
samples for the broad trait, which is the one nearer to the Anxiousness facet.**

Faunce, Blumenthal & Waugh (2022), *Psychophysiology* 59(10). doi:10.1111/psyp.14071. Seen: `abstract`.
n = 31. Quote: "Trait anxiety did not predict habituation slope, but it did predict a weaker IVD
relationship, meaning that high initial startle magnitude was less predictive of a steep response
decline in trait-anxious subjects." **Null** for the rate of habituation itself, in a small sample.

Sladky et al. (2012), *PLoS One* 7(11), e50050. doi:10.1371/journal.pone.0050050. PMC3510234.
Seen: `full text` (abstract, Discussion). 15 patients with social anxiety disorder, 15 controls. Quote: "Statistically significant habituation
effects were found in the amygdalae, OFC, and pulvinar thalamus of SAD patients. No such habituation was
found in healthy controls." **A reversal**, in patients.

Blanch, Balada & Aluja (2014), cited above for sensation seeking. Seen: `abstract`. Quote: "Higher
levels of Neuroticism were related with faster habituation, whereas higher levels of Aggressiveness
were related with slower habituation." **A reversal** for a trait close to Anxiousness, on the startle
reflex.

Watts (1975), *Psychophysiology* 12(5), doi:10.1111/j.1469-8986.1975.tb00053.x: `record only`.

### 4. Mapping to the PID-5 facet and the risk axis

PID-5 Risk Taking and sensation seeking: published. W&C 2020 (`full text`): "Risk Taking correlated .73
with IPIP-NEO Excitement-Seeking, .56 with FI-FFM Venturesomeness, and .56 with NEO-PI-3
Excitement-Seeking." The three-level risk appetite axis is the project's own; no published mapping.

PID-5 Anxiousness: W&C 2020 gives .69 with Neuroticism. The supporting studies measured something
narrower: inhibited temperament, social fearfulness, social anxiety level and anxiety sensitivity. A
published link from any of those scales to PID-5 Anxiousness was not seen. The null measured trait
anxiety, and the startle reversal measured a Neuroticism scale from a different five-factor
questionnaire. By content these are closer to the facet than the supporting studies' scales, but a
published link to the PID-5 facet was not seen for them either.

### 5. Verdict

Two verdicts, both `contested`.

**The map and the Risk Taking term: `contested`.** The earlier suspicion that the direction is
backwards is supported under Reading A by two small brain-response studies seen as abstracts (Zheng et
al. 2010; Jiang et al. 2019), with a third (Jiang et al. 2009, full text) showing the same data pattern
but read by its authors in the map's direction. On a different response, the startle reflex, one study
goes with the map (LaRowe et al. 2006) and one finds no relation (Blanch et al. 2014). No study seen
measured a threshold of felt novelty.

**The Anxiousness term: `contested`.** For the direction: four studies (Blackford et al. 2013 and
Bas-Hoogendam et al. 2019, both full text; Avery & Blackford 2016; Campbell et al. 2014). Three of the
four are brain responses to faces in socially fearful or inhibited people and share an author; the
largest of them reports small effects that did not survive the stricter whole-brain threshold. The
fourth (full text) is about anxiety sensitivity and the startle reflex. Against: a null for trait
anxiety (Faunce et al. 2022, n = 31); a null for negative temperament in both samples of the Campbell
study (full text); a reversal in patients (Sladky et al. 2012, full text); and a reversal for
neuroticism on the startle reflex (Blanch et al. 2014). The pattern is that narrow social or bodily
fears go with slower habituation and the broad anxious trait does not.

Which reading applies depends on what the novelty score in the code is meant to be; the code does not
say.

---

## (i) `deriveBeliefResistanceFactor`

### 1. What the terms do

`deriveBeliefResistanceFactor` (about lines 1885–1898): start at 0.3; add 0.4 × (Rigid Perfectionism −
0.5), 0.3 × (Perseveration − 0.5) and 0.2 × (Suspiciousness − 0.5); clamp to [0.1, 0.6].

What the code comments say today: Rigid Perfectionism is a "published finding (direction only) for
lower cognitive flexibility (Akkuş Çutuk 2020, abstract); mapping that to belief resistance is a design
choice"; Perseveration is a "design choice"; Suspiciousness is a "published finding (direction only)"
citing Bronstein et al. (2019, abstract).

Downstream (`BeliefRevisionPhase`, about lines 238–253):
`effectiveDecay = decayPerContradiction × contradictionStrength / (1 + revisionCount × resistanceFactor)`.
So the factor only matters for a belief that has already been revised at least once; after that, a higher
factor means each new contradiction lowers confidence less.

**Human measure.** How much a person lowers confidence in a belief when shown evidence against it.
The standard task presents a scenario, an appealing first explanation, and then disconfirming statements
(the "bias against disconfirmatory evidence" task). A second family of tasks measures belief updating in
reward learning when the rules change.

**Near misses.** Self-rated cognitive flexibility; dichotomous thinking; jumping to conclusions (how
little evidence is gathered, not how beliefs are revised).

### 2. Search log

- Europe PMC: titles with bias against disconfirmatory evidence, evidence integration, belief
  flexibility or belief updating, together with delusion, paranoia, psychosis or schizotypy (46); one
  author's delusion and belief papers (4); title perfectionis* with cognitive flexibility or
  inflexibility, dogmatism, need for closure, rigidity or belief (11).
- PubMed: "jumping to conclusions evidence integration biases delusions psychosis meta-analysis" (2);
  "paranoia deficit non-social belief updating" (1).
- Crossref and OpenAlex: the perfectionism paper named in the code comment (found, abstract read).
- Web search for the wording of the two facet definitions (not found; see "Not confirmed").
- Three full texts fetched through the PubMed Central interface (Zhao 2024, Reed 2020, Freeland 2026).
  The delusion meta-analysis has a PubMed Central copy that the interface does not release.

### 3. Sources

**Suspiciousness — for.**

Meta-analysis: McLean, Mattiske & Balzan (2017), *Schizophrenia Bulletin* 43(2), 344–354.
doi:10.1093/schbul/sbw056. Seen: `abstract`. 8 studies of the disconfirmatory-evidence bias.
Quote: "Groups with schizophrenia who were currently experiencing delusions demonstrated greater JTC,
BADE, BACE, and LA than groups with schizophrenia who were not currently experiencing delusions".
Patients, not a trait in the general population; effect size not seen. Note that the delusional groups
also showed more bias against *confirming* evidence: they integrated evidence less in both directions.

Bronstein, Everaert, Castro, Joormann & Cannon (2019), *Behaviour Research and Therapy* 113, 18–24.
doi:10.1016/j.brat.2018.12.006. Seen: `abstract`. 231 people from the general population with a wide
range of paranoid ideation. Quote: "impaired belief revision ability was found to partially mediate the
relationship between reduced engagement in analytic reasoning and persecutory ideation." This is the
paper the code comment cites; the comment is fair.

Zhao, Deng & Cannon (2024), *PLOS Mental Health* 1(4), e0000017. doi:10.1371/journal.pmen.0000017.
PMC12798597. Seen: `full text` (abstract, Methods, Results, Limitations). 196 recruited online, 175
analysed. Scenario task with pictures; the trait is positive schizotypy on a brief schizotypy scale,
not paranoia alone. Quote (Results): "a main effect of positive schizotypy on overall rating differences
with a medium effect size, t = 5.01, p < 0.001, ß = -0.32, 95% CI [-0.42, -0.23]"; people higher in
positive schizotypy "continued to rate the lures and true explanations as equally plausible even in
later stages", although they looked at just as much evidence. Not preregistered (Limitations).

**Suspiciousness — against, on a different kind of task.**

Reed et al. (2020), "Paranoia as a deficit in non-social belief updating", *eLife* 9:e56345.
doi:10.7554/eLife.56345. PMC7326495. Seen: `full text` (abstract, Results, Discussion). A reward-learning
task in which the best option changes. In the laboratory, 21 low-paranoia and 11 high-paranoia people
(four or more items on a paranoid-personality screening scale); online, 234 low and 73 high. The paper
points both ways:

- Behaviour: "choice switching after positive feedback (win-switch behavior) was elevated in high
  paranoia (block 1: F(1, 299)=7.117, p=0.008, ηp2=0.023; block 2: F(1, 299)=9.918, p=0.002,
  ηp2=0.032". Sticking with a choice after a loss "did not significantly differ by paranoia group". The
  journal's summary says people with paranoia "change their minds often".
- Fitted model, one parameter: "Lower ω2 indicates that subjects are slower to adjust beliefs about the
  value of each option; they maintain rigid beliefs about the underlying probabilities", and high
  paranoia went with lower values (online: F(1, 70)=8.7, p=0.004, ηp2=0.111). That is in the code's
  direction.
- Fitted model, the authors' headline: "We conclude that elevated κ - belief updating tethered to
  unexpected volatility - is the parameter change most robustly associated with paranoia." That is
  against it.

Freeland et al. (2026), *Computational Psychiatry* 10(1), 104–120. doi:10.5334/cpsy.136. PMC13308528.
Seen: `full text` (abstract, Methods, Results). 403 online participants, 154 above a clinical cut-off
on a paranoia scale. Quote (abstract): "win-switch behavior arises in paranoia from deficits in updating
beliefs about uncertainty (i.e., volatility) in the global task structure, whereas excessive switching
in OCD arises from diminished belief updating about choice-outcome associations." Quote (Results):
"updating of beliefs about choice contingencies (ω2) and their volatility (ω3) was significantly
diminished in participants with high paranoia and high OCD, compared to those with low paranoia of any
OCD status." So again: more switching in what people do, slower updating in the fitted beliefs.

Review: Gibbs-Dean et al. (2023), *Neuroscience & Biobehavioral Reviews* 147, 105087.
doi:10.1016/j.neubiorev.2023.105087. Seen: `abstract`. Psychosis studies showed both "an inflexibility
and/or insensitivity to environmental volatility" and "increased updating to irrelevant information".

**Rigid Perfectionism.**

Ferrari & Mautz (1997), *Journal of Clinical Psychology* 53(1), 1–6. Seen: `abstract`. 108 adult
students. Quote: "Attitudinal flexibility was negatively related to all three forms of perfectionism".

Akkuş Çutuk (2020), *Journal of Human Sciences* 17(4). doi:10.14687/jhs.v17i4.6090. Seen: `abstract`.
375 students. Quote: "as multidimensional perfectionism increases, the level of cognitive flexibility
decreases." This is the paper the code comment cites.

Hayatbini, Knauft & Kalia (2021), doi:10.1002/jclp.23124. Seen: `abstract`. N = 486. Quote:
"Perfectionism negatively correlated with one of the two aspects of cognitive flexibility assessed."
One of two: **a partial null.**

Egan, Piek, Dyck & Rees (2007), *Behaviour Research and Therapy* 45(8), 1813–22.
doi:10.1016/j.brat.2007.02.002. Seen: `abstract`. 40 clinical participants, 111 athletes, 101 students.
Dichotomous thinking, not rigidity, was "the variable most predictive of negative perfectionism".

All four use self-rated flexibility. No study of perfectionism with a belief-revision task was found.

**Perseveration.** No source. The nearest is Freeland et al. (2026) above (full text): obsessive
symptoms went with *excessive switching* in behaviour and with weaker updating of choice–outcome beliefs
in the fitted model. The second half is in the code's direction, the first is not, and obsessive
symptoms are not the Perseveration facet.

### 4. Mapping to the PID-5 facets

Suspiciousness and paranoid ideation share content, but a published correlation was not seen; W&C 2020
gives Suspiciousness −.53 with Agreeableness and .51 with Neuroticism. Rigid Perfectionism and the
perfectionism scales used above: not seen. Perseveration: not seen.

### 5. Verdicts

- **Suspiciousness:** `contested`, between two kinds of task. On the scenario task that most resembles
  the code (plausibility of an explanation after contradicting information) deluded, paranoid and
  schizotypal people revise less (three sources, one in full text with ß = −0.32). On reward-learning
  tasks paranoid people switch choices *more* (two full texts), and the authors' models split: slower
  updating of what each option is worth, but stronger updating when change is suspected. If only the
  scenario task is taken as the matching measure, the code comment's own label, `published finding
  (direction only)`, is fair.
- **Rigid Perfectionism:** `published finding (direction only)` for lower *self-rated* flexibility of
  attitudes, with one partial null. Nothing was found on actual belief revision.
- **Perseveration:** `unsourced`. Two targeted searches; the one nearby result does not point clearly
  either way.
- **Start value and clamp:** `engineering choice`.

---

## (j) Three single terms

### j1. Depressivity lowers working-memory span

**Code.** `deriveCapacity`: `wmSpan -= (depressivity − 0.5) × 0.1`. Same downstream as (b).

**Human measure.** Working-memory capacity in people who differ on depressive traits. Near miss:
slowed responding.

**Search log.** PubMed: n-back and depression meta-analysis (1). Europe PMC: author and title search
for the executive-function meta-analysis (1).

**Sources.**
Nikolin et al. (2021), *Journal of Affective Disorders* 284, 1–8. doi:10.1016/j.jad.2021.01.084.
Seen: `abstract`. 31 studies, 1,666 participants, depressed patients against matched controls.
Quote: "Depressed individuals had significantly reduced accuracy compared to controls for 1-, 2-, and
3-back tasks, but not the attentional 0-back task." Effect sizes are not in the abstract: not seen.
Snyder (2013), *Psychological Bulletin* 139(1), 81–132. doi:10.1037/a0028727. PMC3436964.
Seen: `full text` (abstract; Results for updating, verbal and visuospatial working memory; moderators;
publication bias). 113 studies of patients with major depression against healthy controls. Quote
(abstract): major depression "is reliably associated with impaired performance on neuropsychological
measures of EF, with effect sizes ranging from 0.32 to 0.97." On span itself (Results): "Patients had
significantly shorter forward (d = 0.39, k = 27) and backward (d = 0.55, k = 23) digit spans than
healthy control participants". Also n-back d = 0.63 (k = 7) and spatial span forward d = 0.36 (k = 17).
Some effects grew with symptom severity. The author reports that the trim-and-fill checks for
publication bias "were highly robust".
Evidence against: none found, but nulls in non-clinical samples were not specifically searched for.

**Mapping.** W&C 2020: Depressivity correlates .68 with Neuroticism. The studies compare diagnosed
patients with controls; they do not show that span falls steadily with trait depressivity in people
without a diagnosis. The n-back task measures updating, which is not the same as span.

**Verdict.** `published finding` — direction, with magnitude seen for span itself (digit span d = 0.39
forward and 0.55 backward; one meta-analysis read in full, one as an abstract), in diagnosed patients
against controls. Whether span falls with depressive traits short of a diagnosis was not seen.

### j2. Anxiousness lowers associative reach

**Code.** `deriveCapacity`: `associative -= (anxiousness − 0.5) × 0.2`. Associative reach caps how far
search moves from the starting topic.

**Human measure.** Remoteness and flexibility of ideas (remote associates, divergent thinking
flexibility) in anxious people. Near miss: working-memory capacity.

**Search log.** Europe PMC: author and title search for the anxiety–creativity meta-analysis (1);
anxiety with creativity, divergent thinking or remote associates meta-analysis in titles (0); anxiety
or worry with remote associates, attentional breadth or narrowing in titles (27, one relevant title,
not read). PubMed: the mood–creativity meta-analysis (1); the anxiety–working-memory meta-analysis (1).

**Sources.**
Byron & Khazanchi (2011), *Personality and Social Psychology Bulletin* 37(2), 269–83.
doi:10.1177/0146167210392788. Seen: `abstract`. 59 independent samples. Quote: "anxiety is significantly
and negatively related to creative performance." Moderated by task complexity, task type and state versus
trait anxiety. Effect size: not seen.
Baas, De Dreu & Nijstad (2008), *Psychological Bulletin* 134(6), 779–806. doi:10.1037/a0012815.
Seen: `abstract`. 102 effect sizes. Quote: "negative, activating moods with an avoidance motivation and a
prevention focus (fear, anxiety) were associated with lower creativity, especially when assessed as
cognitive flexibility." The overall contrast of negative moods with neutral was null (r = −.03).
Moran (2016), *Psychological Bulletin* 142(8), 831–864. doi:10.1037/bul0000051. Seen: `abstract`.
177 samples, N = 22,061: anxiety and working-memory capacity, g = −.334. A near miss (capacity, not
reach).
Evidence against: none found in these searches. One preprint title suggests anxiety can *raise* one kind
of divergent thinking (imagining what could go wrong); it was not read.
The two sources named in the code comment were read as abstracts: Gore & Widiger (2013), *Journal of
Abnormal Psychology* 122(3), 816–21, doi:10.1037/a0032822 (445 undergraduates), and McCrae & Costa
(1989), *Journal of Personality* 57(1), 17–40, doi:10.1111/j.1467-6494.1989.tb00759.x. Both are about
how questionnaires line up with the five factors. Neither is about narrowing of attention or
association, so they support the facet-to-neuroticism mapping at most, not the term.

**Mapping.** W&C 2020: Anxiousness correlates .69 with Neuroticism. The meta-analyses pool state and
trait anxiety measures.

**Verdict.** `published finding (direction only)` — anxiety goes with lower creative performance and
flexibility (two meta-analyses, abstracts only). Neither isolates remoteness of association.

### j3. Separation Insecurity raises baseline arousal

**Code.** `deriveMoodBaseline`: `arousal += (separationInsecurity − 0.5) × 0.15`. Same downstream as (d).

**Human measure.** Typical felt activation in people high in fear of abandonment (attachment anxiety).
Near miss: cortisol or heart-rate reactivity to a stress test.

**Search log.** Europe PMC: open-access studies with attachment and daily life, experience sampling or
momentary assessment in the title (3); attachment anxiety or style with arousal, affect, resting or
baseline in titles (3). Three full texts fetched.
PubMed: attachment and physiological reactivity meta-analysis (0). Europe PMC: attachment
with cortisol, physiological, autonomic or arousal, meta-analysis or systematic review in titles (1);
attachment style with cortisol, skin conductance, heart rate or autonomic in titles (24); attachment
with daily-life or experience-sampling in titles (11, none with arousal in the title); "separation insecurity" with
attachment in abstracts (2, neither relevant); PID-5 or DSM-5 with attachment in titles (12).

**Sources — felt state.**
Sheinbaum et al. (2015), "Attachment style predicts affect, cognitive appraisals, and social functioning
in daily life", *Frontiers in Psychology* 6:296. doi:10.3389/fpsyg.2015.00296. PMC4364085.
Seen: `full text` (abstract, Methods, Results table, Results text). 206 students, attachment style from
an interview, eight prompts a day for a week. Anxious against secure (Table of direct effects): "Right
now I feel relaxed" −0.483 (SE = 0.150), p < .01; the negative-affect index (sad, anxious, angry) 0.341
(SE = 0.089), p < .001. Quote (abstract): "Individuals with an anxious attachment, as compared with
securely attached individuals, endorsed experiences that were congruent with hyperactivating tendencies,
such as higher negative affect, stress, and perceived social rejection." **Supports the direction**, for
typical momentary states.
Kidd, Hamer & Steptoe (2011), *Psychoneuroendocrinology* 36(6), 771–9.
doi:10.1016/j.psyneuen.2010.10.014. PMC3114075. Seen: `full text` (Methods, Results 3.2 and 3.3,
Discussion 4.1). 498 adults; stress rated from 1 to 7 at rest, after two tasks and in recovery. Quote
(Results): "the average stress rating was lower for participants in the secure group (mean 1.91 ± (SD)
0.66, adjusted for covariates) than in the fearful (2.11 ± 0.72, p = 0.02) or preoccupied (2.19 ± 0.65,
p = 0.03) groups". Quote (Discussion): "effects were present across the complete session including
baseline and recovery, and not in response to tasks themselves." **Supports the direction** for a
resting level, which is what a baseline term claims. The difference is small.

**Sources — hormones (a near miss).**
The same Kidd et al. paper (abstract): "Cortisol output was lowest in the fearful group, followed by the
preoccupied group, with both secure and dismissive groups having higher levels." **A reversal** for the
anxious styles on the hormone.
Smyth et al. (2015), *Stress* 18(2), 143–8. doi:10.3109/10253890.2015.1021676. Seen: `abstract`.
78 young women, a group stress test. Anxious attachment "showed greater cortisol reactivity than
participants with secure attachment style." The same abstract says: "data on stress reactivity in
relation to attachment style is contradictory."
Migalova et al. (2025), *BMC Psychology*, PMC12392568. Seen: `full text`. 63 patients; PID-5 analysed at
domain level only, so it gives no result for the Separation Insecurity facet.
The source named in the code comment (Mikulincer & Shaver 2003) is a theory chapter and was not seen.

**Mapping.** Not seen. No published correlation between PID-5 Separation Insecurity and an
attachment-anxiety measure was found. Both studies classify people into attachment styles; neither uses
a facet score.

**Verdict.** `published finding (direction only)`: anxiously attached people report feeling less
relaxed and more anxious and stressed in daily life (one full text, n = 206) and at rest in the
laboratory (one full text, n = 498). Two limits. What was measured is unpleasant tension, and the code
raises arousal without lowering pleasure. And hormone results are contradictory, by their own authors'
account.

---

## (k) `HabitReliabilityComputer`: habit reliability falls as arousal rises

### 1. What the code does, and what "arousal" means in it

```
effectiveOnset = arousalOnset − (1 − contextOutcomeEma) × maxOnsetReduction
arousalGate    = 1 − smoothstep((arousal.delta() − effectiveOnset) / arousalWidth)
reliability    = contextMatch × experienceDepth × strength × arousalGate
```

`arousal.delta()` is current mood arousal minus the character's own baseline mood arousal
(`ArousalContext`, built in `CognitionCore` from the mood model and the derived mood baseline). So:

- "Arousal" here is **felt activation in mood, relative to the character's own resting level**. It is not
  a stress variable, not a hormone level, and not task pressure.
- The gate only ever closes. It is 1 at and below the onset and falls smoothly to 0 (with defaults, at
  0.6 above baseline). There is no rising limb, so this is not an inverted-U.
- Reliability decides whether a habit is offered to the character at all, as "a familiar pull" or as
  "without thinking, you find yourself ...". A closed gate means the habit is not mentioned.

So the claim being made is: **the more activated a person feels compared with their usual state, the
less their habits come forward.**

The repository attributes the gate to Wood & Neal (2007) in three places:

- the design note
  `docs/specs/issue-597-habit-deliberation-dual-process/2026-11-30-habit-deliberation-dual-process-design.md`
  (§4.2: "Wood & Neal: arousal disrupts habits"; §6.2: "High arousal: Gate suppresses habits (Wood & Neal
  2007)");
- the blog post `docs/blog/2026-11-30-the-query-knows-what-it-wants.md` ("The arousal gate is Wood and
  Neal's finding that elevated arousal breaks habits");
- the comment above the habit settings in
  `cognition/src/main/resources/cognitive-pipeline-defaults.properties` ("Wood & Neal (2007),
  context-dependent triggering, arousal override").

**Human measure.** Expression of trained habits (responding to a devalued outcome, slips of action)
as felt arousal changes. Near misses: stress hormones; performance of skills under an audience.

### 2. Search log

- PubMed: "stress habit goal-directed humans meta-analysis" (0); "acute stress goal-directed habitual
  control outcome devaluation humans" (6); "social facilitation meta-analysis dominant response arousal"
  (0); "choking under pressure skilled performance explicit monitoring automaticity" (2); "emotional
  arousal habitual responding goal-directed humans" (2, irrelevant); "arousal dominant response drive
  theory well-learned" (0).
- Web search: meta-analysis of acute stress and the shift from goal-directed to habitual control; the
  social-facilitation meta-analysis; "emotional arousal disrupts habit performance" (returned only the
  stress literature).
- Europe PMC: open-access papers with Yerkes–Dodson or inverted-U in the title (9; one review read).
- Full texts: seven (two in the browser, five through the programming interfaces).
- PubMed abstracts fetched by identifier for the habit papers the repository names (four) and for the
  stress studies found above (seven).
- Not searched beyond that one review: the inverted-U literature and cue-utilisation theory. Not
  searched at all: noradrenergic theories of exploration. See "Not confirmed".

### 3. Sources

**Schwabe & Wolf (2009), read in full as asked.** "Stress prompts habit behavior in humans",
*Journal of Neuroscience* 29(22), 7191–7198. doi:10.1523/JNEUROSCI.0979-09.2009. PMC6666491.
Seen: `full text`, all sections. 80 recruited, 60 analysed (31 control, 29 stressed). A cold-water
stressor with social evaluation was given *before* training; one food outcome was then devalued by
eating to satiety. Controls reduced responding for the devalued food (F(1,30) = 24.9, p < .001); the
stressed group did not (F(1,28) = 0.29, p = .59); interaction F(1,56) = 13.7, p < .001.
Quote (abstract): "These results demonstrate for the first time that stress promotes habits at the
expense of goal-directed performance in humans." The authors' own limits (Discussion): "it cannot be
decided whether stress affected the instrumental processes involved in either task acquisition (e.g.,
attention or initial encoding) or performance (e.g., retrieval processes or response inhibition)", and
"it could be argued that the stress-induced facilitation of habit performance we found in the present
study is primarily attributable to impaired goal-directed learning."
**Direction: stress makes behaviour more habitual — the opposite of the code's gate.**

**Meta-analysis (it pools habit measures with other learning measures): Schettino et al. (2024).**
"Effects of acute stress on reward processing: A comprehensive meta-analysis of rodent and human
studies", *Neurobiology of Stress* 31, 100647. doi:10.1016/j.ynstr.2024.100647. PMC11219954.
Seen: `full text` (abstract, Methods 2.4, Results 3.3). In the human analysis "reward learning" was
scored so that more "habitual response style" under stress counts as a positive effect, together with
reward bias and learning rate. Quote (Results 3.3.2): "In humans, analysis of 20 studies (911
individuals) showed no significant effect of acute stress on reward learning (g = 0.02, 95% CI [−0.18,
0.22], p = 0.87), in a heterogeneous set of studies". Publication bias was detected. In rodents the
effect was large (g = 1.17). **Pooled, no reliable effect in people in either direction.** It is not a
meta-analysis of habit expression alone; none was found.

**Exact replications: Smeets, Ashton, Roelands & Quaedflieg (2023).** *Neurobiology of Stress* 23,
100528. doi:10.1016/j.ynstr.2023.100528. PMC9969070. Seen: `full text` (abstract, Methods, Results,
Discussion). Two preregistered exact replications: Study 1 (n = 80) of Schwabe & Wolf (2009), Study 2
(n = 95) of the same authors' 2010 follow-up, in which stress came after training. Quote (Study 1
Results): "strong evidence against a 3-way interaction (BFexcl = 37.00), or main effect of stress
(BFexcl = 4.64)". Quote (Discussion): "the results of both experiments failed to provide evidence that
acute stress prompts habitual behavior, with additional Bayesian analyses providing substantial evidence
for the null hypotheses." A limit the authors state in the abstract: "non-stressed participants failed
to demonstrate goal-directed behavioral control, thereby rendering the critical test of a shift from
goal-directed to habitual control in the stress group inapt."

**Zwosta et al. (2025).** *PLOS One* 20(9), e0327807. doi:10.1371/journal.pone.0327807. PMC12416671.
Seen: `full text`. n = 129, two stress procedures. The mood questionnaire is described by the authors
as measuring "arousal (scale calmness: calm – nervous)". Stress raised cortisol and lowered felt
calmness (group by time: F(5, 600) = 23.66, p < .001, η2 = .17). Habit strength did not change: "the
null hypothesis that there is no difference between the groups was five times more likely than the
alternative hypothesis", and (Discussion) "We did not find evidence for acute stress to promote habitual
behavior." **This is the study closest to the code's variable: self-rated arousal went up and habit
expression moved in neither direction.**

**Gillan et al. (2021).** Details under (f). Seen: `full text`. Breathing carbon-dioxide-enriched air
raised self-reported anxiety and heart rate in 88 and 50 people and left goal-directed control unchanged
(Bayes factors for the null 16.81 and 3.5). **A direct manipulation of anxious arousal, with no effect
either way.**

**Review: Arnsten (2009).** *Nature Reviews Neuroscience* 10(6), 410–22. doi:10.1038/nrn2648.
PMC2907136. Seen: `full text`. Quote: "stress exposure impaired the performance of tasks that required
complex, flexible thinking, but that it could actually improve the performance of simpler and/or
well-rehearsed tasks", and "engrained habits that rely on basal ganglia circuits were spared or
enhanced". **Opposite to the code's direction.**

**Other stress studies, seen as `abstract`.**
Schwabe, Tegenthoff, Höffken & Wolf (2010), *J. Neuroscience* 30(24), doi:10.1523/JNEUROSCI.0734-10.2010:
a stress hormone or an arousal-raising drug alone left behaviour goal-directed; "The combined
administration of hydrocortisone and yohimbine, however, rendered participants' behavior insensitive to
changes in the value of the goal (i.e., habitual)."
Schwabe et al. (2011), doi:10.1523/JNEUROSCI.3304-11.2011: a drug that blocks noradrenergic arousal
removed the effect of stress; "the shift from goal-directed to habitual control of instrumental action
under stress necessitates noradrenergic activation". So in this line of work arousal is needed for
*more* habit.
Fournier et al. (2017), doi:10.1016/j.psyneuen.2016.12.008, N = 72: stress "leads to habitual
performance", traced to "an impairment in the capacity of the goal-directed system rather than a
reinforcement in habit learning."
Hartogsveld et al. (2020), doi:10.1027/1618-3169/a000485: "Stress led participants to commit more
slips-of-action".
Otto et al. (2013), doi:10.1073/pnas.1312011110: "stress response attenuates the contribution of
model-based, but not model-free, contributions to behavior."
Smeets et al. (2019), doi:10.1016/j.bandc.2018.05.005: "Both studies failed to replicate that stress
overall ... shifted behavior from goal-directed to habitual control", except in people with a cortisol
response.
Buabang et al. (2023), doi:10.1037/bne0000439: "We did not replicate the pattern of findings by Schwabe
and Wolf (2010)."

**The sources the repository names, and two more from the same group, seen as `abstract` only.**
Wood & Neal (2007), "A new look at habits and the habit-goal interface", *Psychological Review* 114(4),
843–63, doi:10.1037/0033-295X.114.4.843, and Wood & Rünger (2016), "Psychology of habit", *Annual Review
of Psychology* 67, 289–314, doi:10.1146/annurev-psych-122414-033417: neither abstract mentions arousal.
The second says the review applies habit research "to understand stress and addiction"; that part was
not seen. Wood, Quinn & Kashy (2002), *JPSP* 83(6), 1281–97: "the lesser feelings of stress associated
with habitual than nonhabitual behavior" — about how people feel while acting from habit, not about
arousal switching habits off. Neal, Wood & Drolet (2013), *JPSP* 104(6), 959–75, doi:10.1037/a0032626:
when self-control resources are low people "become locked into repeating their habits. Thus, depletion
increases habit performance." That is a different manipulation (low willpower, not arousal), and it
brought habits *forward*. The full texts could not be reached, so a passage inside them supporting the
repository's attribution cannot be ruled out; nothing seen supports it.

**The arousal–performance and automaticity literature.**
Beilock & Carr (2001), *Journal of Experimental Psychology: General* 130(4), 701–25. Seen: `abstract`.
Pressure harmed a skill that runs without step-by-step attention (golf putting) but not one that still
needs it ("a nonproceduralized alphabet arithmetic skill"): "Choking occurred in putting but not
alphabet arithmetic". **This is the one finding seen that runs in the code's direction.** The authors'
explanation is "that attending to proceduralized skills hurts performance". That is performance
pressure and self-monitoring, not felt arousal as such, and it concerns the quality of execution, not
whether a habit is selected.
Beilock et al. (2004), doi:10.1037/0096-3445.133.4.584. Seen: `abstract`. In mental arithmetic the
pattern reversed: pressure hurt only unpractised problems that load working memory; heavily practised
ones were protected.
Bond & Titus (1983), the meta-analysis of performing in front of others, *Psychological Bulletin* 94(2),
265–92, doi:10.1037/0033-2909.94.2.265: `record only` (no abstract in PubMed or Europe PMC).
Diamond, Campbell, Park, Halonen & Zoladz (2007), a review, *Neural Plasticity* 2007:60803.
doi:10.1155/2007/60803. PMC1906714. Seen: `full text` (the sections on the Yerkes–Dodson law and on cue
utilisation). On the original law: it "essentially stated that a high level of motivation can enhance
learning on an easy task and impair learning on a difficult task"; in the original data the relation
"was linear (increased shock intensity produced increased performance) for the simple discrimination
and nonlinear (an intermediate intensity of shock produced optimal performance) for the complex
discrimination." On cue utilisation, the review reports Easterbrook as holding that only "the most
demanding and complex tasks" fall apart under strong emotion. This is animal learning under shock and a
secondary account of an older theory, so it is about a different thing. As far as it bears on the gate,
it points the other way: strong arousal spares or helps the simple and hurts the complex.

### 4. Mapping

Not a trait term; no PID-5 mapping is involved. The mapping problem is between "felt mood arousal above
baseline" and what the studies manipulated (a stressor, a hormone, an audience).

### 5. Verdict

The code's direction is **not supported**. In detail:

- Most of the literature is **about a different thing**: a stressor, with its hormone response, changing
  the balance between goal-directed and habitual control.
- Where that literature finds an effect, it runs **the other way** (stress and noradrenergic arousal
  make behaviour more habitual).
- That effect is itself shaky: the original 2009 study and its 2010 follow-up each failed a preregistered
  exact replication (though the replications' control groups did not behave as expected), and a pooled
  analysis of 20 human studies found no effect on learning measures that include habitual responding.
- The two studies closest to the code's variable — one that lowered self-rated calmness, one that
  induced anxiety with carbon dioxide — found no change in either direction.
- One abstract (choking under pressure in a motor skill) runs in the code's direction but concerns
  self-monitoring of skilled execution.
- The one review read on the arousal–performance law says high arousal helps easy tasks and hurts hard
  ones, which again is not the code's direction.
- The repository's attribution to Wood & Neal is not supported by anything seen.

Label: `unsourced` for the gate as coded. It is not labelled `contradicted` because the opposing studies
manipulate stress, not felt arousal, and the best-powered ones are null. Searched: six PubMed queries,
one Europe PMC query, three web searches, seven full texts, thirteen abstracts.

---

## (l) Planning coping and its situational cue

### 1. The question, and what the model has now

The personality network has an output node `planning` ("planning what to do"). Only two connections
feed it, both from mediating nodes: `self_efficacy → planning` (0.40) and `BAS_activation → planning`
(0.25). No situation (input) node feeds it directly. The file's own source note for the first connection
is a meta-analysis of personality traits and coping (Connor-Smith & Flachsbart 2007, below): a statement
about what kind of person plans, not about which situations call for planning.

Separately, the cognition layer already uses an appraisal of control. `CopingStrategyPredictor` reads
`SecDimensions.CONTROLLABILITY`; above 0.6 it keeps only intention-type strategies (which include
planning and active confrontation), below 0.3 it keeps only belief- and desire-type strategies, unless
distress is mild. So the model has the appraisal, but not as an input to the personality network.

**Human measure.** Use of problem-focused coping (including planning) rather than emotion-focused coping
as a function of how controllable or changeable the person judges the situation to be.

**Near misses.** Whether matching coping to controllability leads to better *outcomes* (the "goodness of
fit" question); beliefs about illness; general self-efficacy.

### 2. Search log

- PubMed title and author look-ups for seventeen named studies; "perceived controllability
  problem-focused coping emotion-focused coping meta-analysis" (2).
- Europe PMC: titles with controllability or goodness of fit, with problem-focused coping (13).
- OpenAlex: abstracts for four papers with no PubMed abstract (one had none there either).
- Web search for a meta-analysis of control appraisal predicting problem-focused coping (none found).
- Europe PMC, open-access only: controllability or control appraisal with problem-focused, active or
  planning coping in abstracts (two queries; 1 and 3 hits).
- Four full texts fetched. The open preprint of the illness-perception meta-analysis sits on a blocked
  host.

### 3. Sources

**Meta-analysis.** No meta-analysis of the selection claim itself was found. The nearest is Hagger, Koch,
Chatzisarantis & Orbell (2017), *Psychological Bulletin* 143(11), 1117–54. doi:10.1037/bul0000118.
Seen: `abstract`. 254 studies of chronic illness. Quote: "Emotional representations and perceived control
were consistently related to illness-related and functional outcomes via, respectively, lower and greater
employment of coping strategies". This is about beliefs about an illness, not the appraisal of one
stressful encounter; coefficients not seen. A near miss in the supporting direction.

**The meta-analysis the topology file cites for the planning node.** Connor-Smith & Flachsbart (2007),
"Relations between personality and coping: a meta-analysis", *JPSP* 93(6), 1080–107.
doi:10.1037/0022-3514.93.6.1080. Seen: `abstract`. 165 samples, 33,094 participants. It is about traits:
"Extraversion and Conscientiousness predicted more problem-solving and cognitive restructuring,
Neuroticism less." One of its moderator results bears on the present question: "Personality more
strongly predicted coping in young samples, stressed samples, and samples reporting dispositional rather
than situation-specific coping." Traits explain less of what people do in a particular situation, which
is where a situational cue would have to do the work. It does not test controllability. The correlation
quoted in the topology file (r = .26) is not in the abstract: not seen.

**Primary studies — for.**

Folkman & Lazarus (1980), *Journal of Health and Social Behavior* 21(3), 219–39. doi:10.2307/2136617.
Seen: `abstract`. 100 community adults aged 45–64, 1,332 coping episodes. Quote: "Situations in which the
person thinks something constructive can be done or that are appraised as requiring more information
favor problem-focused coping, whereas those having to be accepted favor emotion-focused coping."
Also: "Work contexts favor problem-focused coping, and health contexts favor emotion-focused coping."

Folkman, Lazarus, Dunkel-Schetter, DeLongis & Gruen (1986), *JPSP* 50(5), 992–1003.
doi:10.1037/0022-3514.50.5.992. Seen: `abstract`. Quote: "Coping was strongly related to cognitive
appraisal; the forms of coping that were used varied depending on what was at stake and the options for
coping." The specific result for planful problem solving is not in the abstract: not seen.

Zakowski, Hall, Klein & Baum (2001), *Annals of Behavioral Medicine* 23(3), 158–65.
doi:10.1207/S15324796ABM2303_3. Seen: `abstract`. 72 adults, two occasions two months apart. The authors
name the claim ("coping strategies used tend to match the level of appraised controllability of the
stressor (matching hypothesis)") and say of the theory that "some of the existing research has yielded
contradictory findings" (the database copy prints "hasyielded"). Result: "Appraised control
significantly predicted type of coping such that greater control was associated with more
problem-focused and less emotion-focused coping."

Park, Armeli & Tennen (2004), *Personality and Social Psychology Bulletin* 30(5), 558–69.
doi:10.1177/0146167203262855. Seen: `abstract`. 190 undergraduates, 28 daily reports. Quote: "control
appraisals associated positively with problem-focused coping and negatively with emotional approach
coping and avoidance coping." A within-person daily design, which is the strongest design seen.

David & Suls (1999), *Journal of Personality* 67(2), 265–94. doi:10.1111/1467-6494.00056.
Seen: `abstract`. Community men, 8 daily reports. Quote: "lower perceived control over events was
associated with greater reliance on distraction, catharsis, acceptance, seeking emotional social support,
but less use of direct action."

Aldwin (1991), *Journal of Gerontology* 46(4), P174–80. doi:10.1093/geronj/46.4.p174. Seen: `abstract`.
n = 228. "appraisals and attributions do affect the use of coping strategies such as instrumental action
and escapism in the expected directions".

Terry (1994), *JPSP* 66(5), 895–910. doi:10.1037/0022-3514.66.5.895. Seen: `abstract`. 243 students.
"situational factors (situation type and situational appraisals) influenced the type of coping used."

Carver, Scheier & Weintraub (1989), *JPSP* 56(2), 267–83. doi:10.1037/0022-3514.56.2.267.
Seen: `abstract`. This is the inventory with separate planning and active-coping scales. Whether its
situational study reports a controllability result is not in the abstract: not seen.

Socastro et al. (2022a), "The mediating role of controllability appraisals and coping strategies on
adaptive functioning after job loss: a path model", *Scientific Reports* 12. doi:10.1038/s41598-022-19186-5.
PMC9436725. Seen: `full text` (abstract, Methods, Results, Table 3). 668 working-age adults, two waves a
month apart. The appraisal at wave 1 correlated .19 (p < .01) with active coping at wave 2, and −.03
with distraction. Quote (Results): "Controllability in wave 1 was also related to higher uses of active
coping and reappraisal across the follow-up, but not to the use of distraction." Supports the
direction, with the only effect size seen. But the "controllability" measure is one item, "I feel
capable of solving most of my day-to-day problems", which is closer to general confidence in coping than
to a judgement about one situation.

Effect sizes: not seen for any of the others.

**Primary studies — against, or null.**

Socastro et al. (2022b), "Moment-to-moment interplay among stress appraisals and emotion regulation
flexibility in daily life", *Affective Science*. doi:10.1007/s42761-022-00122-9. PMC9537410.
Seen: `full text` (abstract, Introduction, Results table and text, Discussion). 97 participants, three
prompts a day for five days; each prompt rated how intense and how controllable the current stress was
and which strategies were used. For active coping the estimate for controllability was 0.004 (SE .029,
p = 0.888). Quote (Results): "Higher momentary stress intensity levels were related to subsequent higher
use of active coping. No other main effects of stress control, depression, or anxiety were statistically
significant." Quote (Discussion): "The null finding for active coping is particularly relevant based on
contemporary conceptualizations of its functionality to cope with stressors that are appraised as
controllable". The authors' suggested reason is that "the item used to assess active coping was too
broad". **A null, in the only study read in full that measured the appraisal and the coping at the same
moment.**

Vitaliano, DeWolfe, Maiuro, Russo & Katon (1990), *JPSP* 59(3), 582–92.
doi:10.1037/0022-3514.59.3.582. Seen: `abstract`. N = 746. Quote: "It was expected that problem-focused
coping ... would be used more ... in situations appraised as changeable ... Although few relationships
existed between appraisal and coping, tests of fit between coping and depressed mood (maladaption) were
much stronger." **A large null for the selection claim.**

Mah et al. (2008), *Psychology, Health & Medicine* 13(3), 337–45. doi:10.1080/13548500701513724.
Seen: `abstract`. 17 patients awaiting transplant, qualitative. Quote: "Contrary to hypotheses, fewer
stressor-coping pairs that involved controllable stressors matched with problem-focused or mixed coping.
Rather, these pairs were more likely to link controllable stressors with emotion-focused coping".
**A small reversal.**

**Direction of cause.** Leslie-Miller, Joormann & Quinn (2025), *Affective Science*,
doi:10.1007/s42761-024-00275-9, PMC11903985. Seen: `full text`. 75 students, 409 diaries; it tests
outcomes, not selection, but notes (Limitations): "In addition to perceived controllability shaping
coping strategy choices, coping strategies can influence perceptions of controllability". Dijkstra &
Homan (2016), *Frontiers in Psychology* 7:1415, doi:10.3389/fpsyg.2016.01415, PMC5030286.
Seen: `full text`. N = 543; it models active coping as *producing* a sense of control. All the
supporting studies are correlational, so the arrow could run either way.

**Read, but about outcomes and not selection (count neither way).** These test whether matching coping
to controllability goes with better adjustment. Park, Folkman & Bostrom (2001), *J. Consulting and
Clinical Psychology* 69(3), 481–8, 305 men: fit "was supported for problem-focused coping and, to a
lesser extent, for emotion-focused coping". Conway & Terry (1992), *Australian Journal of Psychology*,
doi:10.1080/00049539208260155, n = 101: "some support". Roubinov, Turner & Williams (2015),
doi:10.1037/rep0000032, N = 90: "largely supported". Kendall & Terry (2008),
doi:10.1016/j.socscimed.2008.05.033, 90 people with brain injury: "No support was found for the
Goodness-of-Fit model". Finkelstein-Fox, Park & Riley (2019), doi:10.1037/emo0000495, 157 students.
All `abstract`. Folkman (1984), *JPSP* 46(4), 839–52, is the theory paper (`abstract`). Forsythe &
Compas (1987), doi:10.1007/BF01175357: `record only`.

### 4. Which existing situation features correspond to the appraisal

Read from `caps-topology.yaml` (the autonomy group of input nodes):

| Input node | Its description in the file | Relation to appraised controllability |
|---|---|---|
| `powerlessness` | "Feeling trapped, helpless, or unable to affect the outcome" | The closest match, at the low-control end. "Unable to affect the outcome" is the appraisal itself. |
| `choice_available` | "Having options open — alternatives exist and decisions are possible" | The closest match at the high-control end: it is Folkman and Lazarus's "something constructive can be done" in other words. |
| `agency_granted` | "Having freedom to act independently — empowered, autonomous, self-directed" | A near miss. It is about autonomy given by others, not about whether the problem can be changed. |
| `controlled` | "Being constrained, directed, or micromanaged with no choice" | A near miss, for the same reason. |
| `mastery` (achievement group) | demonstrated competence | A near miss: a source of self-efficacy, not a judgement about this situation. |

Where these go now: `choice_available` feeds `escape_assessment` (0.30) and `BAS_activation` (0.25);
`powerlessness` feeds `escape_assessment` (−0.40), `future_outlook` (−0.35), `freeze` (0.40) and `fawn`
(0.35); `agency_granted` feeds `self_efficacy` (0.35); `controlled` feeds `escape_assessment` (−0.20) and
`comply` (0.40). None reaches `planning` directly. The only existing paths are indirect:
`choice_available → BAS_activation → planning` and `agency_granted → self_efficacy → planning`.

So two existing situation features, `choice_available` and `powerlessness`, correspond to the published
appraisal, as its two ends. No new feature would be needed to represent it. Whether and how strongly to
connect them is a design decision this review does not make.

### 5. Verdict

`published finding (direction only)`: judging a situation as controllable or changeable goes with more
problem-focused coping and less emotion-focused coping. Five primary studies state that direction in
their abstracts, two of them daily-diary designs; two more say appraisal shaped the type of coping
without giving the direction in the abstract; one full text gives r = .19 on a one-item measure that is
nearer to confidence in coping. Against: two nulls (one of N = 746 seen as an abstract; one momentary
study of 97 people read in full) and one small qualitative reversal (17 patients). Cause is not
established. If the register counts published nulls as "the other side", the label would be
`contested`: the supporting studies outnumber the nulls, but all five that state the direction were
seen only as abstracts, and the best-designed study read in full is a null. The evidence is for
problem-focused coping as a family. No study seen isolates the planning scale.

---

## Summary table

"Mapping" asks whether a published link from the study's trait measure to the PID-5 facet was seen.

| Term | What the code does | Best evidence seen | Mapping seen? | Verdict |
|---|---|---|---|---|
| (a) Rigid Perfectionism → reappraisal | lowers it | Small negative for socially prescribed perfectionism; nulls for self-oriented perfectionism and for obsessive-compulsive personality symptoms (3 full texts) | No | `unsourced` |
| (b) Impulsivity → working-memory span | lowers it | r ≈ −.2 to −.26 in two samples from one laboratory (full text); questionnaires and tasks generally barely related | Partly | `published finding` (direction; small magnitude seen) |
| (c) Cognitive-perceptual dysregulation → affect sensitivity | lowers confidence in inferred fears and desires | Lower accuracy (meta-analysis d ≈ −0.2, abstract) but more attention to emotion, more reactivity, more over-attribution (abstracts) | Yes, domain level | `contested` |
| (d) Attention Seeking → baseline arousal | raises it | No direct study; extraversion route has one supporting abstract and one full-text null | Yes, and it is weak for the energetic side | `unsourced` |
| (e1, e3) Perseveration → associative reach, laterality | lowers them | One study for (card sorting), opposite sign for task switching in the same study, one null; narrower attentional scope in trait ruminators (2 abstracts, a near miss) | No | `contested` |
| (e2) Perseveration → fixation threshold | lowers it | Rumination and poorer set-shifting, r = −.19 (meta-analysis, abstract) | No | `published finding` (direction; magnitude from abstract) |
| (e4) Perseveration → convergence | raises it | None; need for closure and obsessive symptoms null (1 abstract) | No | `unsourced` |
| (e5) Perseveration → habituation rate | lowers it | Rumination and slower bodily habituation (3 studies); trait null in one; no difference in felt affect in the experiment | No | `published finding` (direction only) |
| (e6) Perseveration → repetition tolerance | raises it | None; one targeted query | No | `unsourced` |
| (e7, i) Perseveration → belief resistance | raises it | None clear; obsessive symptoms go with more switching but slower fitted updating (1 full text) | No | `unsourced` |
| (f) Impulsivity → habit threshold | lowers it | Weaker goal-directed control in impulsive people (2 full texts), one partial null; not habit formation speed | Not for the scale used | `published finding` (direction only) |
| (f) Anxiousness → arousal onset | raises it | Interaction untested; trait and induced anxiety both null for the balance of control (2 full texts) | Yes | `unsourced` |
| (f) base values, width, clamps | fixed | — | — | `engineering choice` |
| (g) "openness" composite → 4 diversive and low-comprehension settings | raises them | Composite facets correlate −.09 to −.23 with Openness; Openness itself null in 3 behavioural papers | No (shown not to be Openness) | `unsourced` |
| (g) "conscientiousness" composite → 3 specific and convergence settings | raises them | None | Half | `unsourced` |
| (g) Anxiousness → deprivation convergence boost | raises it | Intolerance of uncertainty → more information seeking; somatic anxiety → less directed exploration | Yes | `contested` |
| (h) Risk appetite and Risk Taking → novelty threshold | bold higher | High sensation seekers' brain responses change less with repetition (3 small studies, authors disagree on the meaning); startle reflex: one study with the map, one null | Yes for Risk Taking | `contested` |
| (h) Anxiousness → novelty threshold | lowers it | Four for, all on narrow social or bodily fears (3 full texts); nulls for trait anxiety and negative temperament; two reversals | Only to Neuroticism | `contested` |
| (i) Rigid Perfectionism → belief resistance | raises it | Lower self-rated flexibility (4 abstracts, one partial null); no belief-revision task | No | `published finding` (direction only) |
| (i) Suspiciousness → belief resistance | raises it | Less revision on scenario tasks (ß = −0.32 in one full text); more choice switching on learning tasks, with fitted models split (2 full texts) | Not seen | `contested` (between task types) |
| (i) start value and clamp | fixed | — | — | `engineering choice` |
| (j1) Depressivity → working-memory span | lowers it | Two meta-analyses of patients against controls (one full text: digit span d = 0.39 forward, 0.55 backward) | Yes, to Neuroticism | `published finding` (direction; magnitude seen, in patients) |
| (j2) Anxiousness → associative reach | lowers it | Two meta-analyses on creativity and flexibility (abstracts) | Yes | `published finding` (direction only) |
| (j3) Separation Insecurity → baseline arousal | raises it | Anxious attachment: less relaxed and more stressed in daily life (n = 206) and at rest (n = 498), both full text; cortisol results contradictory | No | `published finding` (direction only) |
| (k) Habit gate: more felt arousal → less habit | closes the gate | Stress literature runs the other way, fails replication or pools to null (7 full texts); one pressure-on-skill abstract runs with the code | not applicable | `unsourced` (direction not supported) |
| (l) Appraised controllability → planning coping | no input feeds `planning` | Five abstracts state the direction (two diary studies), one full text r = .19 on a looser measure; two nulls (one momentary study in full text), one small reversal | not applicable; `choice_available` and `powerlessness` correspond | `published finding` (direction only); `contested` if nulls count |

Nothing here is settled by this table. Most rows marked `published finding` rest partly on abstracts,
and for most rows the step from the study's measure to the PID-5 facet has not been published.

## Things found along the way that the register should know

- The code comment for (e1) cites Fischer et al. (2026) accurately but omits that the same paper found
  the opposite sign for a second flexibility measure.
- The source named for (e2), Davis & Nolen-Hoeksema (2000), and the source named for (h),
  Neary & Zuckerman (1976), could not be read here; neither has an abstract in the databases reached.
- The "openness" composite in (g) is built from facets that a published table shows are not Openness.
  The same three-facet composite also drives several settings in `deriveSearchBudgetDefaults`, and a
  variant of it (with Risk Taking) is used in `deriveCopingDefaults`. Those uses were outside this
  review's list.
- The repository attributes the habit gate to Wood & Neal in three places (a design note, a blog post
  and a comment in `cognition/src/main/resources/cognitive-pipeline-defaults.properties`). Nothing seen
  supports that, and the Schwabe & Wolf (2009) finding points the other way.
- The two sources named in the code comment for (j2) are questionnaire-mapping papers. They do not bear
  on narrowing of association.
- The code comment for (j3) cites a theory chapter. Two empirical studies read here in full support the
  direction for felt tension; the code moves arousal only, not pleasure.
- In (h), the Anxiousness term's cited sources are about inhibited temperament and social fear. The
  broad anxious trait was null or reversed in the studies seen.
- In (i), the code comment's label for Suspiciousness holds on the scenario task it cites; the
  reward-learning studies behave differently and were read in full here.
- The topology file's source note for `self_efficacy → planning` is a meta-analysis of traits and
  coping. It says who plans, not which situations call for planning.
- Two terms depend on a definition the code does not state: what "affect sensitivity" measures in (c)
  and what the novelty score measures in (h). The literature gives opposite answers depending on the
  choice.
- In (e), the convergence term and the fixation-threshold term move a perseverative character in
  opposite directions along the scale the code's own documentation describes.
- The register file named in the project instructions (`docs/research/provenance-register.yaml`) was
  not present in the repository when this review finished, so terms are named here by method, not by
  register id.
- The derivation engine was edited by someone else while this review was under way. Every term was
  re-read afterwards; traits, signs and coefficients had not changed.

## Not confirmed

These were not seen in this session and are not used as evidence above.

- The wording of the DSM-5 definitions of the Rigid Perfectionism and Perseveration facets. A web search
  for the remembered wording did not return it.
- The content of Davis & Nolen-Hoeksema (2000), Neary & Zuckerman (1976), Ridgeway & Hare (1981),
  Bond & Titus (1983), Watts (1975), Forsythe & Compas (1987), Stoeber (2014), Litman (2010), Lauriola
  et al. (2015) and Kashdan et al. (2018): records only.
- The full texts of Wood & Neal (2007), Wood & Rünger (2016), Neal, Wood & Drolet (2013), Vois et al.
  (2026), Hagger et al. (2017), Folkman & Lazarus (1980), Folkman et al. (1986), Carver et al. (1989),
  Park, Armeli & Tennen (2004), David & Suls (1999), Vitaliano et al. (1990), Connor-Smith & Flachsbart
  (2007), McLean et al. (2017), Bronstein et al. (2019), Bora (2020), Yang et al. (2017), Nikolin et al.
  (2021), Byron & Khazanchi (2011), Baas et al. (2008), Avery & Blackford (2016) and every other source
  marked `abstract`. In particular: the sign of the strivings–reappraisal relation in Vois et al.; the
  effect sizes in Nikolin et al., Byron & Khazanchi and McLean et al.; whether Carver et al. report a
  controllability result; the correlation of .26 that the topology file quotes from Connor-Smith &
  Flachsbart; effect sizes in every supporting coping study; any passage in the Wood papers about
  arousal, including the "stress and addiction" part of Wood & Rünger.
- Sample sizes in LaRowe et al. (2006), Blanch et al. (2014), Avery & Blackford (2016), Fang et al.
  (2017), Mancini et al. (2002) and Zheng et al. (2010).
- The meta-analysis behind the code comment in (c) (Ozdemir, Xiao, Griffiths & MacBeth 2025) was seen
  only as a citation inside another paper by the same group.
- Mikulincer & Shaver (2003), cited in the code for (j3): not seen.
- Studies cited inside papers read here but not themselves read: those in Wilt & Revelle (2019) on
  extraversion and energetic arousal; Haines et al. (2016), which Socastro et al. cite as another null
  for active coping; the earlier attachment studies Kidd et al. cite for felt distress; the earlier
  nulls Campbell et al. cite for anxiety and habituation; Easterbrook's original paper.
- The specific correlation between impulsivity questionnaires and span tasks in Eisenberg et al. (2019).
- For (k): the inverted-U literature beyond one review, cue-utilisation theory at first hand, and
  noradrenergic theories of exploration were not searched. They could bear on the *shape* of the gate.
- For (j1): nulls in non-clinical samples were not searched for. For (e6): one query only.
- Published correlations between the PID-5 facets and the following were looked for and not found:
  Perseveration with card-sorting errors or rumination; Rigid Perfectionism with reappraisal or with
  perfectionism scales; Separation Insecurity with attachment anxiety; Suspiciousness with paranoia
  scales; Impulsivity with the Barratt or Eysenck scales. Not looked for: Anxiousness with inhibited
  temperament, social fearfulness or anxiety sensitivity.
- No citation audit file was re-read in this session, so nothing here relies on what earlier audits
  recorded as seen.

## Blocked hosts that would have helped

**Refused by the session's network settings (not retried):**

- `files.osf.io` — holds the PDFs of OSF and PsyArXiv preprints, including the open copy of the Hagger
  et al. (2017) meta-analysis and several preprints listed above.

**Hosts not on the allowed list that an open-access index or a search result listed as holding open
copies of papers needed here (not tried):**

- `www.annualreviews.org` (Wood & Rünger 2016); `citeseerx.ist.psu.edu` (Wood & Neal 2007; Carver et al.
  1989); `deepblue.lib.umich.edu` (Davis & Nolen-Hoeksema 2000); `kar.kent.ac.uk` (Stoeber 2014);
  `repository.essex.ac.uk` (Hagger et al. 2017); `biblio.ugent.be` and `lirias.kuleuven.be` (Buabang et
  al. 2023); `univ-cotedazur.hal.science` (Fournier et al. 2017); `cris.maastrichtuniversity.nl` and
  `research.tilburguniversity.edu` (Smeets et al. 2019); `ray.yorksj.ac.uk` (a perfectionism and
  emotion-regulation paper); `www.jstor.org` (Folkman & Lazarus 1980).

**Allowed hosts that showed a browser check or refused the page (stopped using them, no attempt to get
round the check):**

- `pmc.ncbi.nlm.nih.gov` — a "checking your browser" page after two articles. Full texts were then
  taken from the NCBI and Europe PMC programming interfaces, which do not release every article. Four
  wanted papers are in PubMed Central but not released in that form: Otto et al. (2013), Schwabe et al.
  (2010), Avery & Blackford (2016) and McLean et al. (2017).
- `europepmc.org` (website), `core.ac.uk`, `onlinelibrary.wiley.com` — browser checks.
- `www.sciencedirect.com` — refused the page. Many of the personality papers wanted here (Litman 2010,
  Lauriola 2015, Kashdan 2018, Stoeber 2014, and the full texts of several abstracts above) are
  published there.

**Allowed but not tried:** `psycnet.apa.org`, `journals.sagepub.com`, `www.tandfonline.com`,
`academic.oup.com`, `link.springer.com`, `www.nature.com`, `scholar.google.com`. The paywalled papers
on these would in most cases not have opened without a subscription. Two exceptions are worth a try by
whoever continues: Avery & Blackford (2016) has a PubMed Central copy and may open on
`academic.oup.com`, and the abstract of Forsythe & Compas (1987) may be shown on `link.springer.com`.

**Other notes:** the PubMed interface returned "too many requests" four times; searches were slowed and
repeated, or moved to Europe PMC. Refusals for sign-in and asset hosts were seen in passing and ignored.
