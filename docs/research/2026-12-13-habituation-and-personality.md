# Habituation and personality: what the model's variable is, what the literature measures, and which candidate models the findings allow

Date: 2026-12-13

This note covers steps 1 to 3 of "How a term gets resolved" (CLAUDE.md, Provenance of Cognitive Rules and
Constants) for habituation: name the model variable and the human measure it corresponds to (Part A), list the
benchmark findings for habituation itself (Part B), and list the published findings on individual differences
(Part C). Part D sets out what follows for the candidate models. No code was changed. No coefficient value is
recommended anywhere in this note; it states directions and what was seen.

## How to read this note

**What "seen" means.** Every source was searched for and read in this session. For each one the note says what
was seen:

- `full text` — the sections named were read;
- `abstract` — only the abstract was read;
- `record only` — only title, authors, year and DOI were seen.

Quotes are verbatim. A sample size or effect size is given only where it was seen; otherwise the note says
"not seen".

**How sources were reached.** PubMed and PMC through the NCBI E-utilities service, Europe PMC search, OpenAlex,
Crossref and Semantic Scholar records, and a browser for publisher pages. Most full texts came from the PMC XML
service. One (Avery & Blackford 2016) was read on the PMC web page before that site began to show a challenge
page. A few abstracts (marked "copy") were read from copies saved earlier in this session by a parallel
literature search.

**What could not be read.** ScienceDirect returned a block page (HTTP 403). Wiley Online Library, Oxford
Academic, Taylor & Francis and CORE showed a browser challenge. APA PsycNet returned an empty page. SpringerLink
redirected to a host the session could not reach. Later in the session the PMC web pages showed a reCAPTCHA
challenge and Europe PMC web pages showed a challenge; the Europe PMC full-text service returned an error for
NIH author manuscripts. None of these was worked around. As a result several important papers are known from the
abstract only, and two classics (Thompson & Spencer 1966; Groves & Thompson 1970) are known only as quoted in
later papers that were read in full. Section D4 lists every item that is not confirmed.

**A source about a different measure counts neither for nor against a claim.** Each finding below says what was
measured. This matters more than usual here, because "habituation" is used for at least five different
measures, and Part A argues that only one of them is close to what the model computes.

**The provenance register.** CLAUDE.md names `docs/research/provenance-register.yaml`. That file did not exist
when this note was written (checked three times during the session), so no register entry is quoted here.

## Summary

1. **What the variable is.** `habituationRate` has one reader. It sets how much of the intensity of a felt
   emotion is lost each time the same event, in the same words from the same source, comes again. Novelty is
   not reduced; action tendencies are not reduced. `noveltyThreshold` and `repetitionTolerance` have one reader
   each, in the search-budget code. `domainModulation` has none (A1, A2).
2. **Which human measure it is.** The closest is affective habituation: the fall in rated feeling when the same
   emotional stimulus is shown again and again. It is not startle or skin-conductance habituation, and it is not
   amygdala habituation. Boredom and annoyance at repetition are carried by other model variables (the boredom
   and irritation stores), not by this rate (A4, A5).
3. **Benchmarks for habituation itself.** Of the ten published characteristics the model has four by design
   (decrement, spontaneous recovery, intensity dependence, stimulus specificity), three as side effects, and
   lacks dishabituation, generalisation, frequency-dependent recovery and long-term habituation. A second,
   rising process exists only for a partner's provoking act (Part B).
4. **What was seen on the model's own measure.** Rated emotion falls with repetition, and positive emotion falls
   faster than negative. Anxiety and neuroticism did not slow the fall of negative emotion in three sources (two
   read in full; one abstract points the other way for social speeches). More anxious people lost positive
   emotion faster. To the same aversive clip, arousal fell while irritation rose (C1).
5. **Anxiousness.** The term in the code cites two brain-imaging studies of neutral faces. Read in full, both
   say the effect may be a delay rather than a slower rate and may be specific to faces; neither measured
   feeling. Startle studies are null for general trait anxiety, reversed for neuroticism in one abstract, and show
   slowing only for narrower traits (C2, C10).
6. **Risk taking and sensation seeking.** For "faster": one startle abstract, whose replication is stated for
   extraversion only. Against: four nulls on rate and one reversal. Nothing on felt emotion in either
   direction. The more often repeated finding is a larger first response, not a different rate (C3).
7. **Boredom.** Boredom susceptibility is defined (secondary quotation) as aversion to repetition; boredom
   proneness is a different construct. No study was found in which either predicts a faster measured fall of
   interest or enjoyment (C4, C5).
8. **Repeated stress and recurrence.** Only about half of people habituate to a repeated stressor. Who does not
   is weakly established. In one diary study more neurotic people were more distressed by recurring, but not
   new, problems (C6, C7).
9. **Mapping to PID-5.** Moderate at best for trait anxiety → Anxiousness and sensation seeking → Risk Taking.
   No published link was seen for inhibited temperament, for any boredom scale, or for the risk-appetite axis
   (D2).
10. **Candidates.** Part D1 sets twelve candidate models against twenty-three numbered findings; D3 gives the
    paradigms for a scripted test; D4 lists what is not confirmed and which hosts were blocked.

---

## Part A — What the model's habituation variable is

### A1. The code, as read on 2026-12-13

(The derivation code changed during the session; the description below is of the files as they stood when this
note was written.)

**State.** `HabituationState`
(`cognition-api/src/main/java/io/casehub/neocortex/cognition/appraisal/HabituationState.java`) holds two maps
per agent: `observationCounts` (stimulus key → how many times it has been met) and `noveltyScores` (stimulus
key → the novelty value the last appraisal gave it).

**Configuration.** `HabituationConfig`
(`cognitive-api/src/main/java/io/casehub/neocortex/cognitive/HabituationConfig.java`, lines 23–35) has four
fields: `habituationRate`, `noveltyThreshold`, `repetitionTolerance`, `domainModulation`. Defaults are
0.2, 0.3, 5.0 and an empty map.

**What counts as "the same stimulus".** `AppraisalTickParticipant`
(`cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/AppraisalTickParticipant.java`, lines
384–412) takes the situation narrative (or the raw observation text) and passes it to
`LlmAppraisalStrategy.normalizedHash`. That function lower-cases the text, splits it into words, drops 18 stop
words, sorts the words and hashes them. So a stimulus is an exact bag of words: the same words in a different
order are the same stimulus; one changed content word makes a new stimulus with a count of zero. When
interaction dynamics are on, the partner's identity is put in front of the text, so (in the words of the code
comment) "the same words from a second person are not a repetition of the first person's act". There is no
similarity-based generalisation from one stimulus to a similar one.

**What the rate multiplies.** `HabituationResponse`
(`cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/HabituationResponse.java`):

- line 46–50: `remainingFraction(intensity, repetitions, rate) = (1 − rate × (1 − intensity)) ^ repetitions`,
  with rate and intensity clamped to [0, 1];
- line 54: `apply(result, repetitions, rate)` scales each emotion's intensity, and its pleasure–arousal–dominance
  projection, by that emotion's own remaining fraction.

So the rate is a per-repetition proportional loss of **felt emotion intensity**, and the loss is smaller the
stronger the emotion: an emotion at intensity 1 never fades, a weak one fades fastest. The appraisal's action
tendencies, its narrative and its appraisal dimensions (including novelty) are not changed by habituation.
Positive and negative emotions are treated alike. One rate per agent applies to every stimulus.

**What recovers it.** `effectiveRepetitions(priorCount, sinceLastSeen) = priorCount × 0.5 ^ (elapsed / 30 min)`
(lines 25, 32–36). The 30-minute half-life is described in the Javadoc as "a design value; the literature gives
the phenomenon, not a constant". The stored integer count is never reduced; only the count used for the present
response is discounted by the time since the stimulus was last met. `boundHabituation` (line 517) drops a
stimulus once its recovered repetitions fall below 0.01 and keeps at most 512 stimuli per agent.

**What weakens it.** When interaction dynamics are on and the partner's act is assessed as a provocation, line
404 multiplies the repetitions by `1 − sensitisingWeight`. The weight comes from
`cognition/src/main/java/io/casehub/neocortex/cognition/interaction/InteractionDynamics.java`; it grows with
how provoking the act is and with how much similar provocation has gone before. The code comment at lines
384–387 gives the reason: "A provoking act from another agent recruits sensitisation instead (Groves & Thompson
1970): the decrement is weakened in proportion to how provoking the act is."

**Order within one tick.** Appraisal → prospect emotions → interaction shift of the appraisal → habituation →
reactivity gain (line 428) → interaction amplification (line 445) → commit. Habituation therefore acts on the
emotion before personality-based reactivity gain is applied.

**What changes downstream.** The habituated emotions are what the rest of the pipeline receives: mood, drives,
theory of mind, CAPS settlement, regulation, the journal and the trace
(`cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java`). The appraisal prompt sent to
the language model does not show repetition counts or habituation state, so the language model's own appraisal
of the tenth identical event is as fresh as its appraisal of the first; habituation is the only thing in the
appraisal path that makes the tenth weaker.

**What the tests show.** `HabituationResponseTest` covers the three formal properties. The longitudinal
scenario `cognition-longitudinal/src/test/java/io/casehub/neocortex/cognition/longitudinal/S05RepetitionTest.java`
presents the same insult from the same partner 50 times, one a minute, to a neutral profile; it asserts a first
peak intensity close to 0.48 and a fiftieth below 0.02 (lines 64–65).

### A2. Which code reads each `HabituationConfig` field

| Field | Reader(s) in main code | What the reader does with it |
|---|---|---|
| `habituationRate` | One: `AppraisalTickParticipant` line 401, passed to `HabituationResponse.apply` at line 406 | Per-repetition loss of emotion intensity, as above |
| `noveltyThreshold` | One: `SearchBudgetTickParticipant.computeConvergence` (`cognition/src/main/java/io/casehub/neocortex/cognition/search/SearchBudgetTickParticipant.java`, line 285) | Part of a "failure to habituate" test: a stimulus met more than `repetitionTolerance` times whose stored novelty is still above `noveltyThreshold`. If that is true and arousal is high enough, search convergence is set to zero |
| `repetitionTolerance` | One: the same method, line 281 | As above |
| `domainModulation` | None | Derived from goal keywords; nothing reads it (the Javadoc says so) |

Two other calls named `noveltyThreshold()` (in `InnerLifeOrchestrator` and `NarrativeEmissionPolicy`) read
different configuration records (a content quality gate and a narrative synthesis gate), not `HabituationConfig`.

`HabituationState.observationCounts` is read by `AppraisalTickParticipant` (to compute repetitions) and by
`SearchBudgetTickParticipant`; `noveltyScores` only by the latter. `RecurringThoughtScorer.scoreHabituationFailure`
(`mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/RecurringThoughtScorer.java`,
line 140) has its own fixed test (count above 5 and novelty above 0.3) and does not read `HabituationConfig`;
the production consolidation phase does not pass it a habituation state.

So "habituated novelty" does not exist as a quantity in the model: novelty itself is never reduced by
repetition. What is reduced is emotion intensity. `noveltyThreshold` and `repetitionTolerance` only decide when
the search-budget code treats a stimulus as one the agent has failed to get used to.

### A3. How personality reaches these fields today

`CognitiveDerivationEngine.deriveHabituationConfig`
(`cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/CognitiveDerivationEngine.java`, constants
at lines 125–166, method at lines 1151–1222). This is a description of the present code, not a recommendation.

| Output | Base | Facet terms (each multiplied by facet score minus 0.5) | Label in the code comment |
|---|---|---|---|
| `habituationRate` | By risk appetite: conservative lowest, measured middle, bold highest | plus Impulsivity; minus Perseveration; minus Rigid Perfectionism; minus Anxiousness | Risk base: `contested` (restored 2026-12-13). Impulsivity, Perseveration, Rigid Perfectionism: "design choice". Anxiousness: cites Blackford et al. 2013 and Avery & Blackford 2016 |
| `noveltyThreshold` | By risk appetite: conservative lowest, bold highest | plus Risk Taking; minus Anxiousness | "design choice" |
| `repetitionTolerance` | By rule following (flexible lowest, strict highest), adjusted by autonomy | minus Impulsivity; plus Perseveration; plus Rigid Perfectionism | "design heuristic" |

### A4. Other mechanisms that carry "tired of repetition"

These matter for the argument in A5, because the owner's concern (people get bored and irritated by repetition)
is only partly carried by the habituation rate.

- `InteractionDynamics` keeps, per partner, an irritation store, a patience store, a boredom store and a
  reluctance to repeat oneself. Irritation grows with each provoking act and leaks away over time. Personality
  enters only through the irritation gain and leak, which read Hostility, Emotional Lability and reappraisal
  capacity (lines 73, 906–908). **Boredom has no personality term**: it is a running average of
  (1 − novelty) × (1 − relevance) with a fixed rate (line 388).
- `InteractionModulation` uses those stores to shift the appraisal (impatience, boredom), to amplify anger-family
  emotions, and to damp interest and joy when bored.
- `InteractionDynamicsPromptSection` tells the language model about the state in words (for example that this is
  the Nth time the partner has asked, or that the exchange has gone flat).
- `EmotionMapper` gives an interruption tendency (attention wanders, wants something new) when appraised novelty
  is low.

### A5. Which human measure does the habituation rate correspond to?

The brief offers three families: (a) reflex or physiological habituation (startle blink, skin-conductance
orienting response); (b) neural salience (amygdala or hippocampus response to repeated faces, the novelty P3);
(c) experiential repetition effects (boredom, satiation, hedonic adaptation, annoyance, tolerance of
repetition in conversation).

**The habituated quantity is felt emotion intensity to an exactly repeated event from the same source, over
minutes.** That description fits none of (a), (b) or (c) exactly. The closest published measure is what
Yartsev, John & Ayduk (2026; full text read, see C1) call affective habituation: "the process by which emotional
reactions lose their intensity when an eliciting stimulus is repeatedly presented (Averill et al., 1972)"
(Introduction). In that paradigm the same emotional picture is shown ten times and the person rates how they
feel after each showing. This is a member of family (c), but it is narrower than (c): it is the decline of
emotion to the same stimulus, not boredom and not annoyance.

The argument, measure by measure:

- **(a) Reflex and physiological habituation.** The model borrows its form from this literature (the Javadoc
  cites Thompson & Spencer 1966 and Rankin et al. 2009), and Part B shows the formal properties can be checked
  against it. Rankin et al. (2009, "Our Perspective on Habituation") accept that the concept reaches beyond
  reflexes: "many types of response properties in diverse preparations have been quantified under the rubric of
  habituation including responses that are not reflexes." But the response system is different. An eye blink to
  a 100 dB noise burst is not a felt emotion, and the studies in C2 and C3 that use startle or skin conductance
  did not collect ratings of feeling. Their individual-difference findings are about a different measure.
- **(b) Neural salience.** Closer in content (how long a repeated stimulus stays salient), and the two papers the
  code cites for the Anxiousness term are of this kind. But the measured quantity is a blood-oxygen or EEG
  response over one to five minutes of passive viewing, and none of the amygdala studies read in full collected
  a subjective measure. They are also about neutral faces, a narrow stimulus class.
- **(c) Experiential effects.** The affective-habituation paradigm is the direct match. Boredom, satiation and
  annoyance are related but are different responses with different courses: in the one study read in full that
  rated several feelings to the same repeated clip (Mutschler et al. 2016, C1), rated arousal fell while rated
  irritation rose over the same 30 repetitions. In the model those other responses are carried by the boredom
  and irritation stores of `InteractionDynamics` (A4), not by `habituationRate`.

**Conclusion for step 1.** The model variable `habituationRate` corresponds to the rate at which the subjective
intensity of an emotion falls when the same eliciting event is repeated (affective habituation). Findings on
reflex habituation and on neural habituation are about different measures: they can suggest hypotheses and they
supply the formal benchmark properties, but under the project's rule they count neither for nor against a
personality term on this variable. Findings on boredom proneness, satiation and annoyance bear on the boredom
and irritation stores, not on `habituationRate`.

Three mismatches between the model variable and even the best-matched human measure should be kept in view:

1. The model uses one rate for positive and negative emotions. The best-matched study found positive emotion
   fades faster than negative (C1).
2. The model's rate is per agent and applies to every stimulus. The neural findings for inhibited temperament
   are for faces only, and the authors say they do not know whether they hold for other stimuli (C2).
3. Laboratory affective habituation is measured over ten presentations in under a minute; the model's recovery
   half-life (30 minutes) and its typical use (turns in a conversation) are on a longer time scale.

### Sources for Part A

| Source | What was seen |
|---|---|
| Model code named above | Read in the repository on 2026-12-13 |
| Yartsev, John & Ayduk 2026, *Pers Soc Psychol Bull* 52(9):2966–2980, doi 10.1177/01461672251348486 | Full text (see C1) |
| Rankin et al. 2009, *Neurobiol Learn Mem* 92(2):135–138, doi 10.1016/j.nlm.2008.09.012 | Full text (see Part B) |
| Mutschler et al. 2016, *PLoS ONE* 11(8), doi 10.1371/journal.pone.0161181 | Full text (see C1) |

---

## Part B — Benchmark findings for habituation itself

### B1. Definition

Rankin et al. (2009, "Definition of Habituation"): "Habituation is defined as a behavioral response decrement
that results from repeated stimulation and that does not involve sensory adaptation/sensory fatigue or motor
fatigue."

The same section says how to tell habituation from fatigue: "by the process of dishabituation; however this
distinction can also be made by demonstrating stimulus specificity (the response still occurs to other stimuli)
and/or frequency-dependent spontaneous recovery (more rapid recovery following stimulation delivered at a high
frequency than to stimulation delivered at a lower frequency)."

### B2. The ten characteristics

"Original" is Thompson & Spencer (1966) as quoted by Rankin et al. (2009); the 1966 paper itself was not read.
"Revised" is Rankin et al. (2009). All quotes are from the section "Common characteristics of habituation".

| # | Verbatim definition | Does the model have it? | Where |
|---|---|---|---|
| 1 | Original: "Given that a particular stimulus elicits a response, repeated applications of the stimulus result in decreased response (habituation). The decrease is usually a negative exponential function of the number of stimulus presentations." Revised: "Repeated application of a stimulus results in a progressive decrease in some parameter of a response to an asymptotic level. This change may include decreases in frequency and/or magnitude of the response. In many cases, the decrement is exponential, but it may also be linear; in addition, a response may show facilitation prior to decrementing because of (or presumably derived from) a simultaneous process of sensitization." | **Yes** for the exponential decrement in magnitude. The asymptote is always zero for an emotion below intensity 1. **No** facilitation before the decrement on this path | `HabituationResponse.remainingFraction`, lines 46–50 |
| 2 | Original: "If the stimulus is withheld, the response tends to recover over time (spontaneous recovery)." Revised: "If the stimulus is withheld after response decrement, the response recovers at least partially over the observation time (“spontaneous recovery”)." | **Yes** | `HabituationResponse.effectiveRepetitions`, lines 32–36 (half-life 30 min, a design value) |
| 3 | Original: "If repeated series of habituation training and spontaneous recovery are given, habituation becomes successively more rapid (this phenomenon might be called potentiation of habituation)." Revised: "After multiple series of stimulus repetitions and spontaneous recoveries, the response decrement becomes successively more rapid and/or more pronounced (this phenomenon can be called potentiation of habituation)." | **Partly, as a side effect.** The stored count is never reduced. After a gap the first response is recovered, but the next presentation is computed from the whole stored count plus one, so the second series falls faster than the first. This was not designed and is not tested | `AppraisalTickParticipant` lines 395–400; `HabituationState.observationCounts` |
| 4 | Original: "Other things being equal, the more rapid the frequency of stimulation, the more rapid and/or more pronounced is habituation." Revised: "Other things being equal, more frequent stimulation results in more rapid and/or more pronounced response decrement, and more rapid spontaneous recovery (if the decrement has reached asymptotic levels)." | **Partly.** Closer spacing leaves less time for recovery, so the decrement is more pronounced. The second half (faster recovery after high-frequency stimulation) is **absent**: the recovery half-life is fixed | `effectiveRepetitions`; `RECOVERY_HALF_LIFE` line 25 |
| 5 | Original: "The weaker the stimulus, the more rapid and/or more pronounced is habituation. Strong stimuli may yield no significant habituation." Revised: "Within a stimulus modality, the less intense the stimulus, the more rapid and/or more pronounced the behavioral response decrement. Very intense stimuli may yield no significant observable response decrement." | **Yes, with a difference.** The model uses the intensity of the emotion (the response), not of the stimulus: the per-repetition loss is `rate × (1 − intensity)`, and intensity 1 gives no loss | `remainingFraction`, line 50 |
| 6 | Original: "The effects of habituation training may proceed beyond the zero or asymptotic response level." Revised: "The effects of repeated stimulation may continue to accumulate even after the response has reached an asymptotic level (which may or may not be zero, or no response). This effect of stimulation beyond asymptotic levels can alter subsequent behavior, for example, by delaying the onset of spontaneous recovery." | **Yes, by the form of the equations; untested.** The count keeps growing after the response is near zero, and a larger count takes longer to recover to a given level | `observationCounts`; `effectiveRepetitions` |
| 7 | Original: "Habituation of response to a given stimulus exhibits stimulus generalization to other stimuli." Revised: "Within the same stimulus modality, the response decrement shows some stimulus specificity. To test for stimulus specificity/stimulus generalization, a second, novel stimulus is presented and a comparison is made between the changes in the responses to the habituated stimulus and the novel stimulus." | **Specificity: yes, total. Generalisation: no.** A stimulus is an exact bag of words (plus the partner); any other wording starts from zero. Only the sensitising weight uses similarity to earlier provocations | `LlmAppraisalStrategy.normalizedHash`; `AppraisalTickParticipant` lines 393–394 |
| 8 | Original: "Presentation of another (usually strong) stimulus results in recovery of the habituated response (dishabituation)." Revised: "Presentation of a different stimulus results in an increase of the decremented response to the original stimulus. This phenomenon is termed “dishabituation.” It is important to note that the proper test for dishabituation is an increase in response to the original stimulus and not an increase in response to the dishabituating stimulus (see point #7 above)." | **No.** A different stimulus does not restore the response to the habituated one | — |
| 9 | Original: "Upon repeated application of the dishabituatory stimulus, the amount of dishabituation produced habituates (this phenomenon might be called habituation of dishabituation)." Revised: "Upon repeated application of the dishabituating stimulus, the amount of dishabituation produced decreases (this phenomenon can be called habituation of dishabituation)." | **No** (there is no dishabituation) | — |
| 10 | Additional (2009): "Some stimulus repetition protocols may result in properties of the response decrement (e.g. more rapid rehabituation than baseline, smaller initial responses than baseline, smaller mean responses than baseline, less frequent responses than baseline) that last hours, days or weeks. This persistence of aspects of habituation is termed long-term habituation." | **No designed form.** The stored count gives faster re-habituation for some hours (item 3), but the entry is dropped once the recovered repetitions fall below 0.01, and the first response after a long gap is at full strength | `boundHabituation`, line 517 |

### B3. Dual-process theory

Groves & Thompson (1970) was not read (record only). Its content as described in two papers read in full:

- Thompson (2009, section on the dual-process theory): "The basic assumption is that any effective stimulus will
  result in two independent processes in the central nervous system, one decremental (habituation) and one
  incremental (sensitization) that interact". And: "It is further assumed that habituation develops in the
  stimulus-response (S-R) pathway for whatever stimulus-evoked response is being habituated and that
  sensitization develops in a separate state system which then acts on the S-R pathway to yield the final
  behavioral outcome".
- Thompson (2009): "Perhaps their most important discovery was the fact that dishabituation was not a disruption
  of habituation but rather an independent superimposed process of sensitization."
- Rankin et al. (2009, under Characteristic #1): "There are examples in Groves and Thompson (1970), where animals
  first show an increase in responsiveness (sensitization) and then later a decrease in responsiveness
  (habituation) to repeated stimulation. This type of curve reflects both a sensitizing and a habituation
  process, and would require more than a simple negative exponential to describe it".
- Thompson (2009) also notes the scope of the theory: "much of the focus in the Dual-Process theory is on
  short-term or within session habituation" and it "emphasizes discrete muscle responses".

**Does the model have it? Partly.** There is a second, incremental process, but only for one class of stimulus:
a provoking act from an interaction partner. It works in two places: it weakens the decrement
(`AppraisalTickParticipant` line 404) and it builds an irritation store that amplifies anger-family emotions
(`InteractionDynamics`, `InteractionModulation`). There is no general state sensitisation for strong non-social
stimuli, and the habituation path itself can never produce a rise before the fall.

Rankin et al. (2009, opening section) state a limit that applies to this whole part: the 2007 meeting
"restricted ourselves to an analysis of habituation; there was insufficient time for detailed discussions of the
other form of non-associative learning “sensitization.”" So the 2009 list is a benchmark for the decrement, not
for sensitisation.

### B4. Summary of Part B

The model has the decrement (1), recovery (2), intensity dependence (5) and specificity (7). It has side-effect
versions of potentiation (3), the frequency effect (4, first half) and below-zero accumulation (6). It lacks
generalisation (7, original wording), dishabituation (8, 9), frequency-dependent recovery (4, second half) and
long-term habituation (10). Sensitisation exists only for provoking partner turns.

### Sources for Part B

| Source | What was seen |
|---|---|
| Rankin CH, Abrams T, Barry RJ, et al. 2009. Habituation revisited: an updated and revised description of the behavioral characteristics of habituation. *Neurobiol Learn Mem* 92(2):135–138. doi 10.1016/j.nlm.2008.09.012. PMC2754195 | Full text: all sections (introduction, definition, ten characteristics, "Our Perspective on Habituation") |
| Thompson RF. 2009. Habituation: a history. *Neurobiol Learn Mem* 92(2):127–134. doi 10.1016/j.nlm.2008.07.011. PMC2714193 | Full text: sections on Thompson & Spencer 1966 and on the dual-process theory |
| Thompson RF, Spencer WA. 1966. *Psychol Rev* 73:16–43. doi 10.1037/h0022681 | Record only. The nine characteristics are seen only as quoted in Rankin et al. 2009 |
| Groves PM, Thompson RF. 1970. Habituation: a dual-process theory. *Psychol Rev* 77:419–450. doi 10.1037/h0029810 | Record only. Content seen only as described in Thompson 2009 and Rankin et al. 2009 |

---

## Part C — Individual differences, measure by measure

Each finding is tagged with what was measured:

- **E** — felt emotion: a person's own rating of their feeling to the same stimulus shown again and again;
- **N** — neural response (fMRI or EEG) to repeated stimuli;
- **R** — reflex or autonomic response (startle blink, skin conductance, heart rate);
- **S** — stress response (cortisol, blood pressure, rated stress) to a repeated stressful task;
- **D** — dynamics of feeling in daily life (diary or experience sampling).

By the argument in A5, only **E** is the model's measure. The others are reported in full because the brief
asks for them and because the term now in the code cites **N** studies; but under the project's rule they count
neither for nor against a term on `habituationRate`.

Null results and reversals are set out at the same length as positive ones.

### C1. Felt emotion to the same stimulus, repeated (E) — the closest match to the model variable

#### C1.1 Yartsev, John & Ayduk (2026)

- **Citation.** Yartsev E, John OP, Ayduk ÖN. Letting go of the negative, holding on to the positive?
  Within-person trajectories of affective habituation to negative and positive [stimuli]. *Pers Soc Psychol
  Bull* 52(9):2966–2980. doi 10.1177/01461672251348486. PMC13392163. (Published online 2025.)
- **Seen.** Full text: Abstract, Introduction, Study 1 Method and Results, Study 2 overview, participants and
  Results, General Discussion, Limitations.
- **Sample.** The abstract gives "N1 = 104, N2 = 211". The method sections give final samples of 105 (Study 1)
  and 239 (Study 2). Both are reported as seen; the difference was not resolved. Unselected students, plus a few
  employees.
- **Paradigm, Study 1.** For each person, their two most negative and two most positive pictures from a
  standard picture set (IAPS). Each picture shown 10 times for 5 s, in its own block. Feeling rated after every
  showing on a slider from −3 to +3. Anxiety: a composite of past-week symptom scales (Burns Anxiety Inventory;
  DASS-21 anxiety and stress).
- **Paradigm, Study 2** (pre-registered, online). Four negative pictures (fear, sadness) and four positive
  (love, excitement), each 10 × 5 s. Interest rated after the tenth showing of each picture, to control for
  boredom. A state-anxiety manipulation, which failed its manipulation check.
- **Result: emotion falls with repetition.** Study 1: "t(4,041) = 5.84, β = −.45, p < .001" (Results).
  Study 2: β = −.25.
- **Result: positive emotion falls faster than negative.** Study 1: β = −.63 against −.45; "Repetition×Valence
  interaction was significant, t(4,041) = 2.22, β = −.19, p = .03". Study 2: −.37 against −.25, interaction
  "t(18,878) = 1.99, β = −.12, p = .047", still significant with interest controlled.
- **Result: anxiety does not slow habituation of negative emotion (null), and speeds habituation of positive
  emotion.** Study 1 (Results): "This interaction was not significant for negative images (t(1,964) = 0.55,
  β = .05, p = .58), indicating that people high versus low in anxiety habituated at similar rates to negative
  stimuli. In contrast, the Repetition×Anxiety interaction was significant for positive stimuli, t(1,972) = 1.96,
  β = −.19, p = .05, demonstrating that highly anxious individuals habituated significantly faster than
  individuals with low anxiety levels (βs = −.80 and −.47, respectively)." Study 2, using state anxiety measured
  after the manipulation: "Repetition× Anxiety interaction was not significant for negative images,
  t(18,875) = 0.13, β = .003, p = .90"; significant for positive images (β = −.09, p = .004). For symptom-level
  anxiety in the Study 2 control group the three-way interaction was only "marginal ... t(8,526) = 1.87,
  b = −0.18, p = .06".
- **Limits the authors state.** Anxiety was short-term symptoms in unselected students, not a trait scale or a
  clinical group; "As with all research using self-report measures, affect ratings used as the main outcome
  might be subject to people misreporting their experiences" (Limitations).
- **What the paper says about earlier work** (Introduction; secondary, the earlier papers were not read):
  "Mantua and Ready (2019) found neither positive nor negative habituation to be significantly related to anxiety
  symptomatology."

#### C1.2 Mutschler et al. (2016)

- **Citation.** Mutschler I, Ball T, Kirmse U, Wieckhorst B, Pluess M, Klarhöfer M, Meyer AH, Wilhelm FH,
  Seifritz E. The role of the subgenual anterior cingulate cortex and amygdala in environmental sensitivity to
  infant crying. *PLoS ONE* 11(8). doi 10.1371/journal.pone.0161181. PMC4999060.
- **Seen.** Full text: Abstract, Method, psychological and physiological Results, parts of the Discussion.
- **Sample.** N = 102 healthy women (mean age 23.64).
- **Paradigm.** The same video clip of a crying infant shown 30 times (one per 60-s run: video, 18-s rating,
  15-s baseline; analysed in six blocks), with five laughing-infant clips before and after. After every clip:
  ratings of valence, arousal and irritation, each from −3 to 3. Neuroticism by NEO-FFI. Skin conductance and
  fMRI were also recorded.
- **Result: different feelings take different courses.** "Across the six blocks showing the video clip with
  crying infants, arousal decreased (b = –0.083, SE = 0.020, p<0.001), and irritation increased (b = 0.089,
  SE = 0.035, p = 0.012), whereas no significant trend was observed for valence (b = –0.003, SE = 0.018,
  p = 0.868)." (Results). Skin conductance "first strongly decreased from the first to the second block but then
  remained more or less at the same level".
- **Result: neuroticism changes the level, not the course (null on habituation).** More neurotic women were more
  irritated (b = 0.460, SE = 0.218, p = 0.038) and found the clip more unpleasant (b = –.281, p = 0.022), but
  "We did not detect any interaction effects between time and neuroticism (p>.05 for all three outcome
  measures)." Discussion: "In contrast to our prediction we found no evidence that neuroticism impacts
  habituation on the neuronal, peripheral-physiological or affective-behavioral level."

#### C1.3 Koenigsberg et al. (2014)

- **Citation.** Koenigsberg HW, Denny BT, Fan J, et al. The neural correlates of anomalous habituation to
  negative emotional pictures in borderline and avoidant personality disorder patients. *Am J Psychiatry*
  171(1):82–90. doi 10.1176/appi.ajp.2013.13070852. PMC3947284.
- **Seen.** Full text: Abstract, Participants, Task, Behavioural Results.
- **Sample.** Analysed 19 borderline, 23 avoidant, 25 healthy participants.
- **Paradigm.** 48 negative and 48 neutral pictures; two thirds shown a second time; valence rated 1–5 at each
  showing.
- **Result.** The overall test of a group difference in the effect of repetition was null: "main effect of
  novelty (F(2,64) = 7.38, p = .008), but no group by novelty interaction (F92,64) = 0.314, n.s.)" (as printed).
  In planned within-group tests, healthy participants rated repeated negative pictures less negatively
  "(t(24)= 2.71, p < 0.01, one-tailed)", while the borderline and avoidant groups "did not (t(18)=0.84, ns and
  t(22)=1.52, ns, respectively)".
- **Caution.** The claimed group difference rests on a significant test in one group and non-significant tests
  in two others; the direct test of the difference was not significant. One repetition only. Clinical groups.

#### C1.4 Other E findings, abstract only

| Study | Sample and paradigm (as in abstract) | Result (verbatim, abstract) |
|---|---|---|
| Martin-Soelch, Stöcklin, Dammann, Opwis & Seifritz 2006. *Int J Psychophysiol*. doi 10.1016/j.ijpsycho.2005.07.009 | Affective sounds repeated one week later; heart rate, skin conductance, zygomatic muscle, ratings. n not seen | Null on adaptation: "the measure of personality trait anxiety influenced the orienting reaction to affective sounds, but not the adaptation processes related to the repeated presentation of these sounds." |
| Eckman & Shean 1997. *Behav Res Ther* 35(12):1113–21. PMID 9465444 | High and low socially anxious participants; three impromptu speeches with brief rests; self-rated nervousness, heart rate, skin conductance. n not seen | "Low anxious controls showed significant reduction of negative expectations and self-reported nervousness, heart rate, and sweat activity across the three trials... In contrast, high anxious subjects did not evidence significant decreases in any of the above measures of anxiety and stress across the three trials. Skin conductance measures increased across trials for both groups, but increased more for the high anxious group" |
| Bradley, Lang & Cuthbert 1993. *Behav Neurosci* 107(6):970–80. doi 10.1037//0735-7044.107.6.970 | The same emotional pictures repeated; several response systems. n not seen in abstract | No individual differences reported in abstract: "All systems showed initial differentiation among affective picture contents and general habituation over trials." |
| Dijksterhuis & Smith 2002. *Emotion* 2(3):203–14. doi 10.1037/1528-3542.2.3.203 | Four experiments; subliminal exposure to extreme positive and negative words | No individual differences: "these words were rated as less extreme than extreme words that had not been presented" |
| Mantua & Ready 2019. *Brain Inj* 33(11):1467–1475. doi 10.1080/02699052.2019.1646434 | Young adults with and without mild brain injury; the same negative and positive pictures shown repeatedly; arousal and valence rated | The abstract reports the injury comparison only ("individuals with mTBI habituated faster to emotional images than controls"). The anxiety null is seen only as reported by Yartsev et al. (C1.1) |
| Hemenover 2003. *J Pers Soc Psychol* 85(1):121–31. doi 10.1037/0022-3514.85.1.121 | Three studies; affect reported twice in 20 min after a film. **Different measure: decay over time, not over repetitions** | "Negative affect augmenters (introverts, neurotics, and participants with low negative mood regulation expectancies) showed slow rates of negative and rapid rates of positive affect decay." |
| Averill, Malmstrom, Koriat & Lazarus 1972. doi 10.1037/h0033309; Leventhal et al. 2007. doi 10.1007/s11031-007-9059-8 | — | Record only. Leventhal et al. is described in Yartsev et al.'s table as showing that affect to positive pictures decreased with repetition |

#### C1.5 What the E evidence says

- Felt emotion to the same stimulus falls with repetition (Yartsev 2026; Bradley 1993), and positive emotion
  falls faster than negative (Yartsev 2026, two studies; Mantua & Ready 2019 as described there).
- **For slower habituation of negative emotion in anxious or neurotic people, measured as E: one supporting
  study seen in abstract only (Eckman & Shean 1997, social speeches, group design) against three nulls (Yartsev
  2026 two studies, full text; Mutschler 2016, full text, N = 102; Martin-Soelch 2006, abstract).**
- One new, unpredicted finding: more anxious people lost positive emotion faster (Yartsev 2026, both studies,
  small effect, not replicated outside that paper).
- Arousal and irritation to the same repeated clip moved in opposite directions (Mutschler 2016).
- No E study was found that tested sensation seeking, impulsivity, extraversion or boredom susceptibility as a
  moderator of the decline. That is a gap, not a null.

### C2. Anxiety, neuroticism, behavioural inhibition, social anxiety — neural (N) and reflex (R) measures

#### C2.1 Neural response to repeated faces (N)

**Blackford, Allen, Cowan & Avery (2013)** — re-read in full; cited by the code's Anxiousness term.

- **Citation.** Amygdala and hippocampus fail to habituate to faces in individuals with an inhibited
  temperament. *Soc Cogn Affect Neurosci* 8(2):143–150. doi 10.1093/scan/nsr078. PMC3575717.
- **Seen.** Full text, Abstract to Discussion.
- **Sample.** n = 39 young adults (19 inhibited, 20 uninhibited), chosen as extreme groups on retrospective and
  current self-report of inhibited temperament; mean age 23.
- **Paradigm.** Six neutral faces, each shown eight times, in four 18-s blocks separated by 10 s of fixation;
  each face 1 s with a 0.5-s blank. Passive viewing. Habituation = first block minus last block. No rating of
  feeling was collected.
- **Result.** Right amygdala, group × habituation "F(1, 37) = 10.98, P = 0.002"; the uninhibited group
  habituated "F(1, 19) = 32.48, P < 0.0001", the inhibited group did not "F(1,18) = 0.85, P = 0.37". Left
  hippocampus "F(1, 37) = 23.04, P < 0.0001".
- **Limits the authors state** (Discussion). "we were not able to estimate the rate of habituation in the
  inhibited group; therefore, it remains unknown whether habituation in inhibited individuals is slowed, delayed
  or completely fails". And: "we only examined habituation to faces, therefore it remains unknown whether the
  failure to habituate is specific to social stimuli or reflects a general dysfunction".

**Avery & Blackford (2016)** — re-read in full; cited by the code's Anxiousness term.

- **Citation.** Slow to warm up: the role of habituation in social fear. *Soc Cogn Affect Neurosci*
  11(11):1832–1840. doi 10.1093/scan/nsw095. PMC5091686.
- **Seen.** Full text: Abstract, Introduction, Methods, Results, Discussion.
- **Sample.** n = 29 analysed (32 consented), ages 18–25. Social fearfulness measured as a continuous score on a
  self-report scale (SHY-SR); trait anxiety (STAI-T) was collected only as a description of the sample.
- **Paradigm.** 32 neutral face identities, each shown 1, 3, 5 or 7 times (128 presentations); face 1 s, black
  screen 2–4 s; two runs of about 4 min 50 s. Habituation = normalised slope across presentations.
- **Result.** "Higher social fearfulness scores were correlated with slower habituation" (Abstract). Over the
  whole first-to-seventh range the correlation was significant only in the hippocampus (r = 0.46). In the
  planned third-to-fifth window: amygdala r = 0.45, hippocampus 0.56, ventromedial prefrontal cortex 0.51, medial
  orbitofrontal cortex 0.44, primary visual cortex 0.52, extrastriate cortex 0.57. No differences from the fifth
  to the seventh presentation. None in the fusiform face area. Initial response was higher with social
  fearfulness in hippocampus (r = 0.49) and ventromedial prefrontal cortex (r = 0.48), not in the amygdala.
- **Limits the authors state** (Discussion). "we only examined habituation for one through seven presentations...
  it is unknown whether they would eventually habituate (delay) or whether they would fail to habituate
  (deficit)"; "in this study we only examined neutral faces"; and "habituation findings in patients social
  anxiety disorder are currently unclear (Campbell et al., 2007; Sladky et al., 2012)".

**Bas-Hoogendam et al. (2019)**

- **Citation.** Bas-Hoogendam JM, van Steenbergen H, Blackford JU, Tissier RLM, van der Wee NJA, Westenberg PM.
  Impaired neural habituation to neutral faces in families genetically enriched for social anxiety disorder.
  *Depress Anxiety* 36(12):1143–1153. doi 10.1002/da.22962. PMC6916167.
- **Seen.** Full text: Abstract, paradigm, Results, Limitations.
- **Sample.** n = 110 members of families selected for social anxiety disorder, ages 9.2–61.5.
- **Paradigm.** Three neutral faces; six 24-s blocks (two per face); within a block the face is shown 48 times
  for 200 ms with a 300-ms gap; 12 s of fixation between blocks. Habituation = first half minus last half.
- **Result.** "SA‐level was associated with reduced neural habituation in the right amygdala (cluster
  characteristics: 27 voxels, p = .013; max z‐value = 2.82) and right hippocampus (... 136 voxels, p = .04; max
  z‐value = 3.13)"; described as "a failed habituation response, and not a heightened novelty response".
  Standardised effect sizes 0.07 and 0.1.
- **Limits.** "These results did, however, not survive thresholding at the whole‐brain level ... and had small
  effect sizes". No association with social anxiety disorder treated as a diagnosis.

**Sladky et al. (2012) — a reversal**

- **Citation.** Sladky R, Höflich A, Atanelov J, et al. Increased neural habituation in the amygdala and
  orbitofrontal cortex in social anxiety disorder revealed by fMRI. *PLoS ONE* 7(11). doi
  10.1371/journal.pone.0050050. PMC3510234.
- **Seen.** Full text: Abstract, task, habituation Results, start of Discussion.
- **Sample.** 15 untreated patients with social anxiety disorder, 15 controls.
- **Paradigm.** Five blocks of an emotion discrimination task with faces, alternating with object discrimination. The face
  triplets were drawn from 100 combinations, so this is repetition of a kind of stimulus, not of the identical
  stimulus.
- **Result.** "In SAD patients we observed a significant linear decrease in bilateral amygdalae, orbitofrontal
  cortex, and pulvinar activation... No such effects were found for healthy controls." And "statistically
  significant activation differences are found only in the first and second blocks". That is, patients started
  higher and came down; controls stayed level. Most inline statistics were lost in the text as retrieved.

**Abstract only**

- Hare TA, Tottenham N, Galvan A, Voss HU, Glover GH, Casey BJ. 2008. *Biol Psychiatry* 63(10):927–34. doi
  10.1016/j.biopsych.2008.03.015. n = 60 children, adolescents and adults; emotional go/no-go task;
  amygdala (fMRI). "Individuals with higher trait anxiety showed less habituation over repeated exposures." Full text
  could not be reached; effect size not seen.
- Jeon, Kim, Hur & Kim 2026. *NeuroImage* 326:121691. doi 10.1016/j.neuroimage.2026.121691. n = 85; emotional
  face matching; amygdala. "Participants with lower IU showed steeper habituation slopes... whereas those with
  higher IU exhibited attenuated slopes... This effect remained significant after controlling for general trait
  anxiety." (IU = intolerance of uncertainty.) Note what this implies: the effect belonged to intolerance of
  uncertainty, not to general trait anxiety.

#### C2.2 Startle and autonomic responses (R)

**Faunce, Blumenthal & Waugh (2022) — a null on rate**

- **Citation.** Anxiety and initial value dependence in startle habituation. *Psychophysiology* 59(10). doi
  10.1111/psyp.14071. PMC9539862.
- **Seen.** Full text, all sections.
- **Sample.** n = 31 complete (39 recruited) undergraduates; trait anxiety by STAI (form Y).
- **Paradigm.** 100 dB broadband noise, 50 ms; two blocks of 20; 13–17 s between noises; eye-blink muscle
  response.
- **Result.** "Trait anxiety did not impact linear slope (β = −.02, t[284] = −.10, p = .320), but moderated IVD,
  in a direction suggesting attenuation of IVD effects as TA increased (β = .04, t[287] = 2.52, p < .05)."
  (IVD = initial value dependence: people who start higher fall further.) More anxious participants had a
  higher first response.
- **Authors' account of the field.** Earlier results are mixed: "others suggest no effect or even opposite
  effects, with more reactive participants habituating more dramatically (Lader, 1964; Lane et al., 2013)". Low
  power is acknowledged.

**Campbell et al. (2014)**

- **Citation.** Campbell ML, Gorka SM, McGowan SK, et al. Does anxiety sensitivity correlate with startle
  habituation? An examination in two independent samples. *Cogn Emot* 28(1):46–58. doi
  10.1080/02699931.2013.799062. PMC3778127.
- **Seen.** Full text: Abstract, Method, Results.
- **Sample.** Two undergraduate samples, 89 and 53 usable (108 and 69 recruited).
- **Paradigm.** Nine 40-ms white-noise bursts (103 dB in sample 1, 95 dB in sample 2) over 2.5 minutes,
  15–20 s apart; eye-blink response. Anxiety sensitivity (fear of the bodily sensations of anxiety) by ASI-3;
  negative temperament by a general temperament survey.
- **Result.** Blink size fell over the nine bursts ("b = −.606, t = −6.70, p < .0001"). Higher anxiety
  sensitivity went with a shallower fall in both samples: "subjects with lower AS showed steeper reductions in
  blink amplitude over the startle period than those with high AS". With a second definition of habituation the
  effect held in one sample only.
- **Null for general negative temperament.** "Results indicated that NT was not associated with startle
  reduction in either sample (both p’s > .24)."

**Abstract only**

- Blanch, Balada & Aluja 2014. *Int J Psychophysiol* 91(3):232–9. doi 10.1016/j.ijpsycho.2014.01.001. Nine
  white-noise startle trials, growth-curve analysis; n not seen. **A reversal for neuroticism:** "Higher levels
  of Neuroticism were related with faster habituation, whereas higher levels of Aggressiveness were related with
  slower habituation."
- Funkhouser et al. 2022. *Affect Sci* 3(3):616–627. doi 10.1007/s42761-022-00121-w. N = 86 community adults;
  acoustic startle; up to five sessions seven days apart. "RNT was associated with a higher “floor” (i.e.,
  asymptote) of startle responding as evidenced by reduced within-session startle habituation at later
  sessions." (RNT = repetitive negative thinking.)
- Neary & Zuckerman 1976 (full entry in C3): "There were no effects due to trait anxiety but state anxiety did
  yield significant differences."
- O'Gorman 1977 (review). *Biol Psychol*. doi 10.1016/0301-0511(77)90017-5. "anxiety as defined by the Manifest
  Anxiety Scale is related to habituation of the finger vasomotor response but probably not to habituation of
  the electrodermal response... For other scales and other dimensions... the available data are inconsistent or
  too meagre".
- Chattopadhyay, Cooke, Toone & Lader 1980. *Biol Psychiatry* 15(5):711–21. PMID 7417628. Anxiety associated with
  "impaired habituation of the alpha response". Patients; details not seen.

**Systematic review of clinical anxiety — Cancino et al. (2026), abstract only**

- *Psychophysiology* 63(5):e70315. doi 10.1111/psyp.70315. 33 studies, 84 patient–control comparisons of
  defensive responses.
- "The most frequent pattern (29 comparisons) was the absence of statistically reliable differences in either
  initial response magnitude or habituation rate". "in 52% of comparisons, patients showed higher initial
  responsiveness than controls, and in 64%, they showed slower habituation; both trends co-occurred in only 37%".
  Conclusion: "the predominant view that anxious individuals exhibit exaggerated responses and disrupted
  habituation is not fully supported by the current body of reliable evidence."

#### C2.3 What the anxiety evidence says

- **N, neutral faces:** three studies from overlapping research groups find less amygdala or hippocampus
  habituation with inhibited temperament or social fearfulness (Blackford 2013; Avery 2016; Bas-Hoogendam 2019).
  The effects are a difference between first and last blocks over one to five minutes, specific time windows, or
  small and not significant at whole-brain level. One study finds the reverse in patients (Sladky 2012, with
  varied rather than identical faces). The authors of the supporting studies say they do not know whether the
  effect holds beyond faces.
- **N, emotional faces:** less habituation with trait anxiety (Hare 2008, abstract) and with intolerance of
  uncertainty after controlling trait anxiety (Jeon 2026, abstract).
- **R:** mixed. Null for trait anxiety (Faunce 2022; Neary & Zuckerman 1976) and for negative temperament
  (Campbell 2014); slower for anxiety sensitivity (Campbell 2014) and repetitive negative thinking (Funkhouser
  2022); faster for neuroticism (Blanch 2014). A systematic review of clinical groups finds no reliable
  difference as the most frequent outcome (Cancino 2026).
- **E:** see C1.5 — mostly null for negative emotion.

### C3. Sensation seeking, extraversion, impulsivity, disinhibition, psychopathy

No study of this family measured felt emotion (E). All are R or N.

**Jiang, Lianekhammy, Lawson, Guo, Lynam, Joseph, Gold & Kelly (2009)** — found in this session; full text.

- **Citation.** Brain responses to repeated visual experience among low and high sensation seekers: role of
  boredom susceptibility. *Psychiatry Res* 173(2):100–106. doi 10.1016/j.pscychresns.2008.09.012. PMC2774088.
- **Seen.** Full text: Abstract, Methods, Results, Discussion.
- **Sample.** 40 accepted from the top and bottom quartiles of a brief sensation seeking scale; 6 dropped for
  EEG artefact, so 34 analysed. Ages 18–25. All also completed the four subscales of the Sensation Seeking
  Scale, form V.
- **Paradigm.** 140 line drawings of common objects (70 studied beforehand, 70 new), each repeated immediately
  one to three times; each shown for 1000 ms with 1100–1900 ms between; the task was to classify each as
  man-made or not. Measure: a late positive EEG component at frontal sites (N).
- **Result.** In low sensation seekers the frontal response changed across the three presentations; in high
  sensation seekers it did not: "LPC responses did not vary across the three presentations for high sensation
  seekers or across the object type... That is, low sensation seekers are more sensitive to repetition of
  previously seen objects." (Results 3.2.2.) Reaction times fell with repetition in everyone.
- **Boredom susceptibility.** The subscale correlated with the *latency* of the frontal component pooled over
  repetitions, not with any decline: "The overall LPC mean amplitudes, however, did not correlate with any of
  the subscales." For the Fz site, "BS accounted for an additional 17% of the variance above and beyond the other
  three subscales (semi-partial r = 0.488)". "Individuals who scored high on boredom susceptibility (easily
  bored) showed delayed frontal LPC responses during repeated visual exposure." Thrill and adventure seeking
  "did not correlate with visual adaptation".
- **How the authors read it** (Discussion): "ERPs of high sensation seekers were less sensitive to repetition
  than those of low sensation seekers, perhaps reflecting more rapid adaptation to repeated images among high
  sensation seekers." The word "perhaps" matters: a faster decline in high sensation seekers was not measured.
  What was measured is no change across three presentations in that group.

**Abstract only**

| Study | Sample and paradigm (as in abstract) | Result (verbatim, abstract) | Direction for "sensation seeking → faster" |
|---|---|---|---|
| LaRowe, Patrick, Curtin & Kline 2006. *Biol Psychol* 72(3):257–64. doi 10.1016/j.biopsycho.2005.11.008 | Startle (R). n not seen | "Higher EPQ Extraversion and higher SSS scores were associated with faster, more rapid startle habituation. Moreover, the relationship between extraversion and faster startle habituation was replicated in a second, follow-up sample. Within the initial study sample, lower scores on the Constraint (CON) factor of the MPQ (reflecting greater impulsiveness, risk-taking, and nonconformity) were also associated with faster startle habituation." | **For** |
| Blanch, Balada & Aluja 2014. *Int J Psychophysiol* 91(3):232–9. doi 10.1016/j.ijpsycho.2014.01.001 | Nine white-noise startle trials (R). n not seen | "Contrary to expectations, Extraversion and Sensation Seeking did not relate with habituation in ASR" | **Null** |
| Neary & Zuckerman 1976. *Psychophysiology* 13(3):205–11. doi 10.1111/j.1469-8986.1976.tb00098.x | Skin-conductance orienting response to novel visual and auditory stimuli (R). n not seen | "high sensation seekers gave a greater initial OR In novel visual stimuli while not differing in habituation on subsequent trials... Again, high sensation seekers were found to be more arousable with respect to initial ORs while not differing in habituation rates" | **Null** on rate; larger first response |
| Ridgeway & Hare 1981. *Psychophysiology* 18(6):613–8. doi 10.1111/j.1469-8986.1981.tb01833.x | Ten 60 dB 1000 Hz tones; high (N = 16) and low (N = 15) sensation-seeking men; skin conductance, vasomotor, heart rate (R) | "There were no significant differences between groups in the SC or VM responses to the first (novel) tone or in the rate at which these responses habituated" | **Null** |
| Jiang, Mei, Yi & Zheng 2019. *Neuropsychologia* 129:133–140. doi 10.1016/j.neuropsychologia.2019.03.011 | 20 high and 20 low sensation seekers; auditory oddball; novelty P3 and theta power (N) | "both the novelty P3 and midfrontal theta power decreased from the first to the second half for LSS but not for HSS" | **Reversal** |
| Fjell et al. 2007. *Biol Psychol* 75(1):87–94. doi 10.1016/j.biopsycho.2006.12.004 | Men in extreme sports; men with very high and very low impulsive sensation seeking scores; visual P3a and P3b (N). n not seen | "P3a habituated significantly more in extreme sporters than in the other groups. The same was not found in comparison of the high and the low ZKPQ scorers." | **For** in extreme sporters; **null** for the questionnaire trait |
| Zuckerman 1990. *J Pers* 58(1):313–45. doi 10.1111/j.1467-6494.1990.tb00918.x (review) | — | "High sensation seekers tend to give stronger physiological orienting responses than lows to novel stimuli of moderate intensity... Lows tend to show defensive responses" | No claim about rate in the abstract |
| O'Gorman 1977. doi 10.1016/0301-0511(77)90017-5 (review) | — | "extraversion, as defined by Eysenck's scale, is related to habituation of the electrodermal response" | Direction not stated in the abstract |
| Lorber 2004. *Psychol Bull* 130(4):531–52. doi 10.1037/0033-2909.130.4.531 (meta-analysis, 95 studies) | Psychopathy, aggression, conduct problems; heart rate and skin conductance level and reactivity (R) | "Low resting EDA and low task EDA were associated with psychopathy/sociopathy... EDA reactivity was positively associated with aggression and negatively associated with psychopathy/sociopathy" | Reactivity, not habituation: counts neither way |
| Coles, Gale & Kline 1971. doi 10.1111/j.1469-8986.1971.tb00436.x | — | Record only | — |

**PID-5 facets and startle (reactivity, not habituation).** Buckels et al. 2023, *Sci Rep* 13, doi
10.1038/s41598-023-41043-2, PMC10469178, Table 2 read; N = 244. PID-5 Risk Taking correlated −0.13 (not
significant) with general startle and −0.14 with startle potentiated by aversive pictures; Anxiousness 0.12
(not significant) and 0.08. "The PID-5 facets of callousness, restricted affect, and risk-taking correlated
negatively with ASP... hostility, anxiousness, and emotional lability were uncorrelated with ASP". Risk Taking
was not significant after controlling for gender (β = −0.11, p = 0.10). This is the only study found that used
PID-5 facets with a startle measure, and it did not analyse habituation.

**What the sensation-seeking evidence says.** For "faster habituation": one startle study (LaRowe 2006; its
follow-up sample replicated the extraversion result, and no replication is stated for sensation seeking) and
extreme-sports participants on one EEG component (Fjell 2007). Null: Blanch 2014,
Neary & Zuckerman 1976, Ridgeway & Hare 1981, and the questionnaire groups in Fjell 2007. Reversed: Jiang et al.
2019. Ambiguous: Jiang et al. 2009. The most repeated positive finding is not about rate at all: high sensation
seekers give a larger *first* response to a novel stimulus (Neary & Zuckerman 1976; Zuckerman 1990). Every one
of these is a reflex or neural measure. No study was found for an impulsivity scale as such; the nearest is the
low-Constraint result in LaRowe 2006 (initial sample only).

### C4. Boredom proneness and boredom susceptibility

**Is "aversion to repetition and routine" in the published construct definition?**

- **Boredom Susceptibility (a subscale of Zuckerman's Sensation Seeking Scale): yes.** Seen as a secondary
  quotation in Gorelik & Eastwood 2024 (*Assessment* 31(2):321–334, doi 10.1177/10731911231161780, PMC10822068;
  the passage on existing scales was read): the scale "was designed to measure the “aversion for repetitive
  experiences of any kind, routine work, or dull and boring people and extreme restlessness under conditions
  when escape from constancy is impossible” (Zuckerman, 1979, p. 103)". Zuckerman 1979 itself was not seen. The
  same passage reports internal consistency of ".52 to .65" for this subscale, which is low.
- **Boredom Proneness Scale (Farmer & Sundberg 1986): no, it is defined differently.** Gorelik & Eastwood quote
  its authors: it captures "“one's connectedness with one's environment on many situational dimensions, as well
  as the ability to access adaptive resources and realize competences” (Farmer & Sundberg, 1986, p. 10)". The
  1986 abstract (doi 10.1207/s15327752jpa5001_2) lists correlates, none of them about repetition: "significant
  positive associations found with depression, hopelessness, perceived effort, loneliness, and amotivational
  orientation".
- **The two are not the same construct.** Mercer-Lynn, Flora, Fahlman & Eastwood 2013 (*Assessment*, doi
  10.1177/1073191111408229; abstract; N = 837, 233, 137): "results support the notion that the BPS and ZBS do not
  measure the same construct. Specifically, higher BPS scores were associated with higher levels of neuroticism,
  experiential avoidance, attentional and nonplanning impulsivity, anxiety, depression, dysphoria, and emotional
  eating. Conversely, higher ZBS scores were associated with higher levels of motor impulsivity, sensitivity to
  reward, gambling, and alcohol use and lower levels of neuroticism, experiential avoidance, and sensitivity to
  punishment."

**What do they predict about repetition?**

- The only study found that relates boredom susceptibility to a repeated-stimulus measure is Jiang et al. 2009
  (C3): a correlation with the latency of a frontal EEG component, not with a faster decline of anything.
- Bench & Lench 2019 (*Emotion*, doi 10.1037/emo0000433; abstract) propose a link between fading emotion and
  boredom as a state, not a trait: "as emotional responses fade, boredom motivates the pursuit of alternative
  experiences that differ from the experience that resulted in boredom".
- Tam et al. 2021 (*J Pers*, doi 10.1111/jopy.12618; abstract) concerns what boredom proneness scales measure;
  nothing about repetition was seen. Vodanovich & Watt 2016 (*J Psychol* 150(2):196–228, doi
  10.1080/00223980.2015.1074531): only the first line of the abstract was captured.
- **Not found:** any study showing that boredom susceptibility or boredom proneness predicts a faster measured
  fall of enjoyment, interest or emotion over repetitions of the same stimulus.

### C5. Satiation, hedonic decline, variety seeking, optimum stimulation level

| Study | What was seen | What it says | Individual differences? |
|---|---|---|---|
| Galak & Redden 2018. *Annu Rev Psychol*. doi 10.1146/annurev-psych-122216-011542 | Abstract | "repeated exposure to a stimulus typically reduces the hedonic response (e.g., enjoyment)"; three classes of cause: "physiological feedback, perceptual changes, and self-reflection" | None in the abstract |
| Montoya, Horton, Vevea, Citkowicz & Lauber 2017. *Psychol Bull*. doi 10.1037/bul0000085 (meta-analysis; 268 curves, 81 articles) | Abstract | Liking against number of exposures: "positive slope and negative quadratic effect consistent with an inverted-U shaped curve" | None seen |
| Bornstein, Kale & Cornell 1990. *J Pers Soc Psychol* 58(5):791–800. doi 10.1037/0022-3514.58.5.791 | Truncated abstract | "Results support the role of boredom as a limiting condition on the mere exposure effect and are consistent with a 2-factor learning-satiation model" | Whether boredom-prone people differed was **not seen** |
| Redden & Haws 2013. *J Consum Res*. doi 10.1086/667362 | Abstract | People with higher trait self-control "satiate faster on unhealthy foods than on healthy foods" | Self-control; a goal-driven effect, not a general rate |
| Steenkamp & Baumgartner 1992. *J Consum Res*. doi 10.1086/209313 | Abstract | Optimum stimulation level is "systematically related to curiosity-motivated consumer behaviors, variety seeking, and risk taking" | Variety seeking (a choice), not a rate of decline; an advertising-repetition result is not in the abstract |
| Epstein, Temple, Roemmich & Bouton 2009. *Psychol Rev* 116(2):384–407. doi 10.1037/a0015074. PMC2703585 | Full text searched for personality terms | Habituation of responses to food; "Individual differences in habituation as they related to obesity and eating disorders are reviewed" | Obesity, eating disorders, memory. No personality trait |
| Raju 1980 (doi 10.1086/208815); McAlister & Pessemier 1982 (doi 10.1086/208926); Hunter & Schellenberg 2011 (doi 10.1016/j.paid.2010.09.021) | Abstracts uninformative, or record only | — | Not seen |

**What this says.** Enjoyment of a repeated stimulus falls, often after an initial rise (inverted U). Variety
seeking is tied to optimum stimulation level and risk taking, but that is a preference for change measured by
choices. No study was seen that measured a faster fall of enjoyment in sensation seekers, the easily bored or
the impulsive.

### C6. A repeated psychosocial stressor (S)

**Gianferante et al. (2014)** — full text; the abstract-only reading needs a correction (see C10).

- **Citation.** Gianferante D, Thoma MV, Hanlin L, et al. Post-stress rumination predicts HPA axis responses to
  repeated acute stress. *Psychoneuroendocrinology* 49:244–252. doi 10.1016/j.psyneuen.2014.07.021.
- **Seen.** Full text: Abstract, Introduction, trait rumination measure, analysis, Results, Discussion.
- **Sample.** n = 27 (13 women).
- **Paradigm.** A public-speaking and mental-arithmetic stress test on two consecutive afternoons; salivary
  cortisol six times around each; a rumination questionnaire after each; trait rumination by a rehearsal
  subscale.
- **Result as stated in the abstract.** Rumination after the first test went "with increased cortisol responses
  to the second TSST (r=0.51, p<0.01), indicating non-habituation".
- **Results that qualify it** (Results section). Rumination after day 1 also predicted the day 1 response
  ("r = 0.45, p = 0.02"), so it tracked a larger response on both days. The direct measure of habituation was
  null: "an index of habituation computed by subtracting cortisol responses to the first TSST from cortisol
  responses to the second TSST was not related with state rumination on either of the days (both r's < 0.10,
  n.s.)." And the trait was null: "None of the trait measures were significantly related with cortisol responses
  to the first stress exposure (highest r = 0.30, lowest p = 0.14), or the second stress exposure (highest
  r = 0.33, lowest p = 0.10)." The authors call this "the missing relationship between trait rumination and
  cortisol response patterns" (Discussion).

**Abstract only**

| Study | Sample and paradigm | Result (verbatim, abstract) |
|---|---|---|
| Kirschbaum et al. 1995. *Psychosom Med*. doi 10.1097/00006842-199509000-00009 | 20 men; the same stress test on 5 days; cortisol | 13 "low responders" raised cortisol on day 1 only; 7 "high responders" "displayed large increases to each of the five experimental treatments". "a combination of five personality scales plus the scores on a symptoms checklist significantly discriminated" the groups. The scales are not named in the abstract. (Gianferante et al., Introduction, describe this study as finding "lower self-esteem and higher depressed mood" in the men who did not habituate) |
| Wüst et al. 2005. *Psychoneuroendocrinology*. doi 10.1016/j.psyneuen.2004.07.002 | 54 male twin pairs; three exposures a week apart; cortisol | "only 52% of the subjects showed this well-documented general decline and almost 16% of the participants even showed a response sensitization across sessions". No heritability of habituation found |
| Pruessner et al. 1997. doi 10.1016/s0306-4530(97)00072-3 | 20 healthy men; the same public-speaking and arithmetic stressor on five days; cortisol | Personality scales did not correlate with the day 1 response. "Correlations between the measure of social dominance and aggregated AUC cortisol stress responses rose from r = -.47 on day two of the experimental session to r = -.70 after aggregating days two to five." |
| Johnson et al. 2012. *Psychosom Med* 74(3):258–262. doi 10.1097/PSY.0b013e31824c3ef2 | 82 women; an emotional recall task twice | Higher trait rumination went with less adaptation of blood pressure and heart rate to the second task |
| Costello et al. 2025. *Stress Health*. doi 10.1002/smi.70028 | n = 146; the same task twice in one session | "lower levels of trait rumination were associated with greater systolic blood pressure adaptation... Rumination did not affect cardiovascular habituation for other parameters... individuals in this sample failed to habituate regardless of trait rumination" |
| Hughes et al. 2011. *Biol Psychol*. doi 10.1016/j.biopsycho.2010.03.015 | Repeated stress exposures; cardiovascular measures. n not seen | "neuroticism... is associated with reductions in HR, CO, and TPR responses across stress exposures. Comparisons of reactivity curves suggest blunted initial stress responses among persons with high neuroticism, and higher initial responses followed by greater decreases among persons with low neuroticism" |
| Maier et al. 2022. *Front Psychiatry* 13. doi 10.3389/fpsyt.2022.1011181. PMC9797525 | 91 soldiers; group stress test three times | "Soldiers showed mental habituation... None of the biological and physiological markers showed any adaptation" — rated stress fell while the body's response did not |
| Eckman & Shean 1997 (see C1.4) | Three speeches | Low-anxious speakers' rated nervousness fell; high-anxious speakers' did not |
| Grissom & Bhatnagar 2009. doi 10.1016/j.nlm.2008.07.001 (review) | — | Full text was saved but only searched; it notes individual differences in stress-hormone habituation |

**What this says.** Not everyone habituates to a repeated stressor (about half in Wüst 2005; 13 of 20 in
Kirschbaum 1995). Which people do not is weakly established: the personality scales in Kirschbaum 1995 are not
named in its abstract; trait rumination was related to less cardiovascular adaptation in one study (Johnson
2012), on one measure of several in another (Costello 2025), and not at all in a third (Gianferante 2014, full
text). For neuroticism, Hughes 2011 describes a blunted first response and a smaller fall, which is an
initial-value pattern more than a rate difference. Rated stress and bodily stress can part company (Maier 2022).

### C7. Emotional inertia and recurring problems in daily life (D)

Inertia is how strongly a feeling at one moment predicts the feeling at the next. It is not a decline over
repetitions of a stimulus, so it is a different measure from the habituation rate. In the model it corresponds
more closely to how slowly an emotion or mood fades than to `habituationRate`.

| Study | What was seen | Result (verbatim) |
|---|---|---|
| Suls, Green & Hillis 1998. *Pers Soc Psychol Bull*. doi 10.1177/0146167298242002 | Abstract (copy) | "persons scoring high in neuroticism were more reactive to stressors and were more distressed by recurrent problems than were persons scoring low in neuroticism. New problems affected everyone comparably... This lag effect tended to be stronger among more neurotic individuals." |
| Houben, Van Den Noortgate & Kuppens 2015. *Psychol Bull*. doi 10.1037/a0038822 (meta-analysis; 79 articles, N = 11,381) | Abstract (copy) | Low psychological well-being goes with "more inert (overall ρ̂ = -.151) emotions" |
| Dejonckheere et al. 2019. *Nat Hum Behav*. doi 10.1038/s41562-019-0555-0 (15 studies, n = 1,777) | Abstract (copy) | "dynamic measures have little added value over mean levels... and variance" — a caution against reading inertia as a separate trait |
| Bolger & Schilling 1991. *J Pers*. doi 10.1111/j.1467-6494.1991.tb00253.x | Abstract (copy) | Neuroticism and reactivity to daily stressors; no statement about repetition was captured |
| Hemenover 2003 (see C1.4) | Abstract | Neurotic and introverted people showed slow decay of negative affect and rapid decay of positive affect over 20 minutes |

**What this says.** Suls et al. 1998 is the one finding that is about *recurrence*: in daily life, more
neurotic people were more distressed by problems that came back, while new problems affected everyone alike.
That is the pattern a "less habituation to recurring negative events" term would produce. It is a diary study:
the recurring problems are not identical stimuli, and people high in neuroticism may also appraise the same
problem as worse each time. It stands against the laboratory nulls in C1.

### C8. Sensitisation to repeated provocation, criticism and annoyance

| Study | What was seen | Result (verbatim) | Measure |
|---|---|---|---|
| Mutschler et al. 2016 (C1.2) | Full text | "irritation increased (b = 0.089, SE = 0.035, p = 0.012)" over 30 repetitions of the same crying clip, while arousal fell; neuroticism raised the level of irritation but not its slope | E |
| Cunningham, Shamblen, Barbee & Ault 2005. *Pers Relatsh*. doi 10.1111/j.1350-4126.2005.00115.x | Abstract | "A social allergy is a reaction of hypersensitive annoyance or disgust to a repeated behavior... the more often that the partner performed an allergenic behavior, the stronger was the individual's negative emotional reaction." | Retrospective self-report in couples |
| Stansfeld 1992. *Psychol Med* monograph. PMID 1343357 | Abstract (truncated) | "Most physiological responses to noise habituate rapidly but in some people physiological responses persist"; "Noise sensitive people... react to, and adapt to noises more slowly than less noise sensitive people"; noise sensitivity goes with "a disposition to negative affectivity" | R and self-report |
| Suarez & Williams 1989. *Psychosom Med*. doi 10.1097/00006842-198907000-00004; Suarez et al. 1998. doi 10.1097/00006842-199801000-00017 (52 men) | Abstracts | Harassment during a task gave larger and longer cardiovascular and anger responses in men high in hostility. **One session of harassment, not a slope over repetitions** | R and E |
| Bettencourt, Talley, Benjamin & Valentine 2006. *Psychol Bull*. doi 10.1037/0033-2909.132.5.751 (meta-analysis) | Abstract | "trait aggressiveness and trait irritability influenced aggressive behavior under both provoking and neutral conditions but... trait anger, Type A personality, dissipation-rumination... only under provoking conditions." **Provoked against unprovoked, not repeated provocation** | Behaviour |
| Welch, Dirks, Shepherd & Ong 2022. *Noise Health* 24(114):158–165. doi 10.4103/nah.nah_56_21 | Full text searched | No content on habituation | — |

**What this says.** Annoyance at a repeated aversive act can grow rather than fade (Mutschler 2016, measured;
Cunningham 2005, reported). This supports having a separate rising process for provocation, as the model does.
On who sensitises faster, the evidence seen is thin: hostility and trait anger raise the response to
provocation (Suarez; Bettencourt), which is a level or gain effect, and no study was seen that measured the
slope of anger over repeated provocations as a function of a trait. Noise-sensitive people are said to adapt
more slowly (Stansfeld 1992, abstract of a monograph).

### C9. Meta-analyses and systematic reviews, 2015–2026

| Review | Scope | What it concluded (as seen) |
|---|---|---|
| Cancino et al. 2026 (C2.2) | 33 studies of defensive-response habituation in clinical anxiety | No reliable difference is the most frequent result |
| Houben et al. 2015 (C7) | 79 articles on emotion dynamics and well-being | Inertia is higher with lower well-being; small effect |
| Dejonckheere et al. 2019 (C7) | 15 experience-sampling studies | Dynamic measures add little beyond mean and variance |
| Montoya et al. 2017 (C5) | 268 exposure–liking curves | Inverted U; no trait moderators seen in the abstract |
| Galak & Redden 2018 (C5) | Narrative review of hedonic decline | No trait moderators seen in the abstract |

A PubMed search for reviews or meta-analyses of amygdala habituation (2015–2026) returned two records, neither
on anxiety or personality. No meta-analysis of sensation seeking and habituation was found. No meta-analysis of
personality and affective habituation was found.

### C10. Corrections to the earlier abstract-only reading

The earlier search (`docs/research/2026-12-13-decision-literature.md`, Q1 and Q2e) read nine sources as
abstracts. Three were reached in full text in this session; six could not be.

| Source | Reached in full? | What the full text changes |
|---|---|---|
| Blackford et al. 2013 | Yes | (1) The result is a difference between the first and last of four blocks over about two minutes, not a measured rate; the authors say they could not tell slowed from delayed from absent habituation. (2) Faces only; the authors say they do not know whether it holds for other stimuli. (3) The trait is inhibited temperament in extreme groups, not trait anxiety. (4) No rating of feeling was collected. The code comment's wording "habituates more slowly to repeated novel stimuli" goes beyond this: the stimuli were neutral faces and slowness was not established |
| Avery & Blackford 2016 | Yes | (1) The amygdala effect holds only in the planned third-to-fifth-presentation window; over the whole range only the hippocampus was significant. (2) The trait is social fearfulness (a shyness scale), not general anxiety. (3) Neutral faces only. (4) n = 29 |
| Gianferante et al. 2014 (abstract read in this session before the full text) | Yes | The abstract's "indicating non-habituation" is not borne out by the paper's own habituation index, which was unrelated to rumination, and trait rumination was unrelated to cortisol on either day |
| Hare et al. 2008 | No | Abstract confirmed as quoted in C2.1 |
| LaRowe et al. 2006 | No | Abstract re-read. **The replication in the follow-up sample is stated for extraversion only**, not for sensation seeking; the Constraint result is stated for the initial sample only. So the sensation-seeking result rests on one sample in the abstract as seen |
| Neary & Zuckerman 1976 | No | Abstract confirmed (via the publisher's deposited record; PubMed has none) |
| Ridgeway & Hare 1981 | No | Abstract confirmed. One detail the earlier reading may have missed: the low sensation-seeking group's heart rate showed "a short‐latency accelerative response that habituated rapidly" |
| Blanch et al. 2014 | No | Abstract confirmed. It also reports that neuroticism went with *faster* startle habituation, a reversal for the anxiety term |
| Jiang et al. 2019 | No | Abstract confirmed |
| Cancino et al. 2026 | No | Abstract confirmed |

Two sources not in the earlier search change the picture more than any correction: Yartsev et al. 2026 (the only
studies found that measure the model's own quantity against an anxiety measure) and Jiang et al. 2009 (the only
study found that relates boredom susceptibility to a repeated-stimulus measure).

### Sources for Part C

Full text read (sections named in the entries above): Yartsev et al. 2026; Mutschler et al. 2016; Koenigsberg
et al. 2014; Blackford et al. 2013; Avery & Blackford 2016; Bas-Hoogendam et al. 2019; Sladky et al. 2012;
Faunce et al. 2022; Campbell et al. 2014; Jiang et al. 2009; Gianferante et al. 2014; Buckels et al. 2023
(Table 2 and surrounding text); Gorelik & Eastwood 2024 (passage on existing scales); Epstein et al. 2009 and
Welch et al. 2022 (searched for relevant content only).

Abstract only: Hare 2008; Jeon 2026; LaRowe 2006; Blanch 2014; Jiang 2019; Cancino 2026; Neary & Zuckerman 1976;
Ridgeway & Hare 1981; Fjell 2007; Zuckerman 1990; O'Gorman 1977; Lorber 2004; Chattopadhyay 1980; Funkhouser
2022; Martin-Soelch 2006; Eckman & Shean 1997; Bradley 1993; Dijksterhuis & Smith 2002; Mantua & Ready 2019;
Hemenover 2003; Kirschbaum 1995; Wüst 2005; Pruessner 1997; Johnson 2012; Costello 2025; Hughes 2011; Maier
2022; Suls 1998; Houben 2015; Dejonckheere 2019; Bolger & Schilling 1991; Cunningham 2005; Stansfeld 1992;
Suarez & Williams 1989; Suarez 1998; Bettencourt 2006; Mercer-Lynn 2013; Farmer & Sundberg 1986; Tam 2021;
Bench & Lench 2019; Galak & Redden 2018; Montoya 2017; Redden & Haws 2013; Steenkamp & Baumgartner 1992;
Bornstein 1990 (truncated).

Record only: Averill et al. 1972; Leventhal et al. 2007; Coles et al. 1971; Raju 1980; McAlister & Pessemier
1982; Hunter & Schellenberg 2011; Zuckerman 1979 (seen only as quoted by Gorelik & Eastwood); Vodanovich & Watt
2016 (first line of abstract only).

DOIs are given at each entry.

---

## Part D — What follows

Nothing in this part recommends a value. It states which direction each finding points in, what was seen, and
what a candidate model would have to reproduce.

### D1. Candidate models against the findings

#### The findings, numbered

Measure tags as in Part C: E felt emotion; N neural; R reflex or autonomic; S stress response; D daily life.
"Full" and "abstract" say what was seen.

General patterns

- **G1** Felt emotion to the same stimulus falls with repetition (E; Yartsev 2026, full; Bradley 1993, abstract).
- **G2** Positive emotion falls faster than negative (E; Yartsev 2026, two studies, full).
- **G3** To the same repeated aversive clip, rated arousal falls while rated irritation rises (E; Mutschler 2016,
  full).
- **G4** Only about half of people habituate to a repeated stressor, and some sensitise (S; Wüst 2005 and
  Kirschbaum 1995, abstracts).

Anxiety family

- **A1** Anxiety does not change the rate for negative emotion (E; Yartsev 2026, Studies 1 and 2, full).
- **A2** More anxious people lose positive emotion faster (E; Yartsev 2026, Studies 1 and 2, full; small).
- **A3** Neuroticism raises the level of irritation and unpleasantness, not the slope (E; Mutschler 2016, full).
- **A4** Trait anxiety changes the first reaction to affective sounds, not adaptation to them (E and R;
  Martin-Soelch 2006, abstract).
- **A5** Socially anxious speakers' rated nervousness does not fall over three speeches; low-anxious speakers'
  does (E and R; Eckman & Shean 1997, abstract).
- **A6** Inhibited temperament and social fearfulness go with less amygdala and hippocampus habituation to
  neutral faces (N; Blackford 2013, Avery 2016, Bas-Hoogendam 2019, full) — with the reverse in patients (N;
  Sladky 2012, full).
- **A7** Trait anxiety, and intolerance of uncertainty, go with less amygdala habituation to emotional stimuli
  (N; Hare 2008, Jeon 2026, abstracts).
- **A8** Trait anxiety and negative temperament do not change the startle slope; trait anxiety raises the first
  response (R; Faunce 2022, Campbell 2014, full). Neuroticism went with faster startle habituation (R; Blanch
  2014, abstract). In clinical anxiety the most frequent result is no reliable difference (R; Cancino 2026,
  abstract).
- **A9** Two narrower traits, anxiety sensitivity and repetitive negative thinking, go with less startle
  habituation (R; Campbell 2014, full; Funkhouser 2022, abstract).
- **A10** More neurotic people are more distressed by recurring problems; new problems affect everyone alike
  (D; Suls 1998, abstract).

Sensation-seeking family

- **S1** Sensation seeking and extraversion go with faster startle habituation (R; LaRowe 2006, abstract; the
  follow-up sample replicated the extraversion result).
  Extreme-sports participants show more habituation of one EEG component (N; Fjell 2007, abstract).
- **S2** No difference in rate (R; Blanch 2014, Neary & Zuckerman 1976, Ridgeway & Hare 1981, abstracts. N; the
  questionnaire groups in Fjell 2007, abstract).
- **S3** High sensation seekers show *less* habituation of the novelty response (N; Jiang 2019, abstract).
- **S4** High sensation seekers give a larger first response to a novel stimulus (R; Neary & Zuckerman 1976,
  Zuckerman 1990, abstracts).
- **S5** High sensation seekers' frontal EEG response does not change across three repetitions; boredom
  susceptibility goes with a later frontal response (N; Jiang 2009, full).
- **S6** Boredom susceptibility is defined as aversion to repetition and routine (construct definition, seen as
  a secondary quotation); boredom proneness is defined differently and is a different construct (Mercer-Lynn
  2013, abstract).

Rumination and provocation

- **R1** Trait rumination goes with less cardiovascular adaptation to a repeated task (S; Johnson 2012,
  abstract), on one measure of several (Costello 2025, abstract), and not with cortisol (Gianferante 2014,
  full).
- **V1** Annoyance at a repeated aversive act grows (E; Mutschler 2016, full. Self-report; Cunningham 2005,
  abstract).
- **V2** Hostility and trait anger raise the response to provocation (Suarez 1989 and 1998, Bettencourt 2006,
  abstracts). This is a level, not a slope over repetitions.

#### The candidates

M0 to M5 are from the brief. M6 to M11 are suggested by the literature read.

| Model | What it says | Findings it reproduces | Findings it would contradict | Evidence on the model's own measure (E) |
|---|---|---|---|---|
| **M0** | No personality effect on the rate | A1, A3, A4, A8, S2 | A2, A5; and A6, A7, A9, S1, S3, A10 if other measures are admitted | Three nulls for negative emotion fit it (A1, A3, A4). A2 and A5 do not. A neutral value is also a claim |
| **M1** | Risk taking or sensation seeking → faster habituation of everything | S1 | S2 (four nulls), S3 (reversal) | None either way: no E study was found |
| **M2** | Anxiousness → slower habituation of everything | A5, A6, A7, A10 | A1, A3, A4 (nulls on E); A2 (opposite sign for positive emotion); A8 (null and a reversal on R) | One abstract for (A5), three sources against (A1, A3, A4) |
| **M3** | Anxiousness or inhibition → slower only to unfamiliar people or threat-relevant stimuli | A6 (faces), A5 (social speeches), A7 | A1 for the "threat-relevant" half: the negative pictures were fear and sadness pictures and no slowing was found. Sladky 2012 for patients | The "unfamiliar person" half is untested on E. The authors of A6 say they do not know whether the effect is specific to social stimuli |
| **M4** | No term on the rate; anxious characters keep appraising the stimulus as relevant, so the difference is in level or first response | A1, A3 (level, not slope), A4, A8 (higher first response, same slope), V2; can produce A10 and A5 if recurring or social events are appraised as worse each time | Does not by itself give A2. If A6 and A7 are true rate effects it does not give them | Fits the E nulls best of the anxiety models. See the note on intensity dependence below |
| **M5** | Sensation seeking or boredom susceptibility → lower tolerance of repetition as boredom, separate from the emotion rate | S6 (by definition), S5 in part | Nothing seen; S2 and S3 are about other measures | No measured evidence: no study found of a faster fall of interest or enjoyment by trait. In the model this would act on the boredom store, which has no personality term today |
| **M6** | Anxiety → faster loss of positive emotion; no effect on negative | A1, A2 | A5, A10 (if those are rate effects for negative emotion) | Two studies in one paper, full text; small effects; anxiety measured as symptoms or state, not trait |
| **M7** | For everyone, positive emotion habituates faster than negative | G2 | — | Two studies, full text. The model today uses one rate for both |
| **M8** | The course depends on the emotion: arousal-type responses fall, irritation at an aversive act rises; neuroticism raises the level | G3, A3, V1 | — | One full-text study (N = 102). The model has the rising process only for a partner's provoking act |
| **M9** | Perseverative thinking (rumination) → less habituation to a repeated stressor | R1 (Johnson 2012), A9 (repetitive negative thinking) | Gianferante 2014 (trait null, habituation index null); Costello 2025 (null on most measures) | None on E; all S or R |
| **M10** | Personality changes the first response, not the rate | S4, A4, A8 (first response), Hughes 2011 for neuroticism (blunted first response) | S1, A6, A9 if those are true rate effects | A4 fits. In the model the first response is set by appraisal and reactivity gain, not by the rate |
| **M11** | Narrow traits (anxiety sensitivity, intolerance of uncertainty, repetitive negative thinking), not general negative affectivity, slow habituation | A9, A7 (Jeon 2026: the effect "remained significant after controlling for general trait anxiety"), Campbell 2014's null for negative temperament | A6 is about temperament, which is broad | None on E; all R or N. No published link from any of the three to a PID-5 facet was seen |

#### What the table shows

- **On the model's own measure (E), no model that puts a personality term on the rate for negative emotion is
  supported by a source read in full.** The three direct tests are null (A1, A3, A4); the one supporting
  finding is an abstract about social speeches (A5).
- **The term now in the code for Anxiousness is M2.** The two papers it cites are N studies of neutral faces
  (A6). Both sets of authors say the result may be a delay rather than a slower rate and may be specific to
  faces. On E, the direction it asserts was tested with anxiety symptoms, neuroticism and trait anxiety (not
  with a PID-5 scale) and was not found.
- **The risk-axis base now in the code is M1.** Its support is one R abstract (S1); against it are four nulls
  (S2) and a reversal (S3), all R or N. Nothing was found on E in either direction.
- **For the Impulsivity term no direct study was found.** No study of an impulsivity scale and habituation
  was found. The nearest is LaRowe 2006: low Constraint, which that abstract glosses as "reflecting greater
  impulsiveness, risk-taking, and nonconformity", went with faster startle habituation in the initial sample only
  (R, abstract).
- **The Perseveration term (slower) points the same way as M9**, whose evidence is mixed and is about stress
  physiology, not felt emotion.
- **The Rigid Perfectionism term was not searched for in this session.**
- **Two patterns that are not about personality have the best evidence on E and are not in the model:** the
  valence asymmetry (M7) and, outside provoking partner acts, the rise of irritation with repetition (M8).
- **The one personality effect found on E is M6**, which none of the brief's candidates predicts.

**A note on intensity dependence, for step 4.** In the model a stronger emotion loses a smaller share per
repetition (Part B, characteristic 5). So any character who appraises an event as more intense will already
show a shallower proportional decline, without any personality term on the rate. Two findings bear on whether
that side effect is right, and the scripted test should record both: A3 (more neurotic participants had a
higher level of irritation but the same slope) and the initial-value pattern in Faunce 2022 (participants who
started higher fell further, and trait anxiety weakened that link without changing the slope).

### D2. How safely each finding maps to a PID-5 facet or to the risk-appetite axis

"Link seen" means a published empirical relation between the scale used in the study and the PID-5 facet (or
its domain) was seen in this session.

| Finding | Scale used in the study | Nearest model trait | Published link seen? | How safe |
|---|---|---|---|---|
| A6 Blackford 2013 | Retrospective and adult self-report of inhibited temperament (extreme groups) | Anxiousness or Withdrawal | **None seen** for these scales. Indirect: Denollet & Duijndam 2019 (*J Affect Disord*, doi 10.1016/j.jad.2018.11.035; abstract; N = 209 for this part): facets of adult social inhibition "differentially predicted related inhibition (Behavioral Inhibition Scale), rumination (Penn State Worry Questionnaire) and withdrawal (Personality Inventory for DSM-5) scores at 6 months follow-up" | Weak. It is not clear that Anxiousness, rather than Withdrawal, is the right facet |
| A6 Avery 2016; A5 Eckman & Shean 1997 | Shyness / social fearfulness; social anxiety groups | Anxiousness and Withdrawal | Domain level only. Vittengl et al. 2026 (*J Anxiety Disord* 117:103104, doi 10.1016/j.janxdis.2025.103104; abstract and method; N = 600): "Concurrently, social anxiety related to higher negative affectivity, detachment, self dysfunction, and interpersonal dysfunction." Hemmati et al. 2019 (doi 10.21315/mjms2019.26.5.7; abstract; n = 320): facets of negative affect explained 25%, and of detachment 26%, of the variance of social anxiety disorder | Moderate at domain level; facet-level figures not seen. Social anxiety draws on two domains, not on Anxiousness alone |
| A8 Faunce 2022; A7 Hare 2008; A4 Martin-Soelch 2006 | Trait anxiety (STAI) | Anxiousness | Indirect. Kawe, Shadli & McNaughton 2019 (*Sci Rep* 9, doi 10.1038/s41598-019-56229-w; passages read; about 99 participants): "STAI-T overlapped almost completely with anxiousness, but not vice-versa" — said of the variance each shares with an EEG measure; a direct correlation was not seen | Moderate |
| A1, A2 Yartsev 2026 | Past-week anxiety and stress symptoms; state anxiety | Anxiousness | None seen. Symptoms and state, not a trait | Weak as a trait mapping |
| A3 Mutschler 2016; A8 Blanch 2014; A10 Suls 1998 | Neuroticism (NEO-FFI and others) | Negative Affectivity domain (Anxiousness, Emotional Lability) | Domain level. Vittengl et al. 2026 (Introduction): the trait domains "roughly parallel the normal-range five-factor model personality dimensions of neuroticism, (low) extraversion, (low) agreeableness, (low) conscientiousness, and openness, respectively". Aluja et al. 2021 (*Personal Disord* 12(2):127–139, doi 10.1037/per0000460; abstract; N = 1,229): "the pathological traits of Negative Affectivity, Detachment, Disinhibition, and Antagonism/Dissociality are correlatively placed in the Neuroticism, Extraversion, Sensation Seeking, and Aggressiveness dimensional space" | Moderate for the domain; which facet carries it is not established |
| S1–S5 | Sensation Seeking Scale (form V and brief form); impulsive sensation seeking | Risk Taking facet; risk-appetite axis | For the facet: Moraleda-Barreno et al. 2018 (*Personal Disord* 9(5):490–495, doi 10.1037/per0000278; abstract; n = 110 patients with substance use disorders): "The risk-taking PID-5 facet explains 49% variability of the sensation-seeking dimension of UPPS-P". Aluja et al. 2021 place the Disinhibition domain in the sensation-seeking space (short forms). Wongpakaran et al. 2025 (doi 10.1038/s41598-025-85824-3): a conceptual table only. **For the risk-appetite axis: none.** It is the project's own axis, not a published scale | Moderate for the Risk Taking facet (one clinical sample, a different sensation-seeking scale). By analogy only for the axis |
| S1 LaRowe 2006 (Constraint) | Low Constraint (MPQ) | Impulsivity, Risk Taking | None seen with PID-5. The abstract itself describes low Constraint as "reflecting greater impulsiveness, risk-taking, and nonconformity" | Unknown |
| S5, S6 | Boredom Susceptibility subscale; Boredom Proneness Scale | Unclear: possibly Risk Taking or Impulsivity for the first; Negative Affectivity facets for the second | **None seen** (a title search for PID-5 with boredom returned nothing). Mercer-Lynn 2013: the first goes with motor impulsivity and lower neuroticism, the second with neuroticism and attentional impulsivity | Poor. "Easily bored" maps to different facets depending on which scale is meant |
| A9, R1 | Anxiety sensitivity; repetitive negative thinking; trait rumination; intolerance of uncertainty (A7) | Anxiousness or Perseveration | **None seen** | Unknown. In particular no link between the Perseveration facet and rumination scales was seen |
| V2 | Cook–Medley hostility; trait anger | Hostility | None seen | Unknown, though the names coincide |
| Koenigsberg 2014 | Diagnosis of avoidant personality disorder | Withdrawal, Anxiousness | Hemmati et al. 2019 (abstract): the five PID-5 domains explained 54% of the variance of avoidant personality disorder | A diagnosis, not a facet |
| PID-5 facets directly | PID-5 | Risk Taking, Anxiousness, Hostility, Emotional Lability | Buckels et al. 2023 (C3): startle reactivity only; habituation not analysed | The only direct use of PID-5 facets with a related measure, and it does not test habituation |

**In short.** The safest mapping seen is trait anxiety → Anxiousness and sensation seeking → Risk Taking, both
at "moderate" on indirect or single-sample evidence. Inhibited temperament → Anxiousness, on which the present
code term rests, has no published link seen. Nothing links the risk-appetite axis, or any boredom scale, to a
published measure.

### D3. Paradigm details for scripted re-creation

Enough detail to re-create each key study as a script (step 4 of the process). "Analogue" says what the
pipeline version would be; it is a description, not a result.

**Affective habituation, positive and negative (Yartsev 2026, Study 1).** Four stimuli per person: two strongly
negative, two strongly positive. Each shown 10 times in a row, 5 s each, in its own block. Feeling rated after
every showing (−3 to +3). Measure: slope of intensity on repetition number, within person; compared between
valences and against an anxiety score. Published pattern: fall with repetition; steeper for positive; no effect
of anxiety on the negative slope; steeper positive slope with higher anxiety. Study 2: eight stimuli (fear,
sadness, love, excitement), 10 × 5 s each, interest rated after the tenth. *Analogue:* the same event text 10
times at 5-s steps; one positive and one negative event; record each emotion's intensity per repetition;
profiles high and low on Anxiousness. At 5-s spacing the model's 30-minute recovery plays no part.

**One aversive stimulus, many repetitions, several feelings (Mutschler 2016).** The same crying-infant clip 30
times, one per minute; valence, arousal and irritation rated after each (−3 to 3); analysed in six blocks;
neuroticism as moderator. Published pattern: arousal falls, irritation rises, valence flat; neuroticism raises
irritation and unpleasantness with no interaction with time. *Analogue:* one aversive non-social event 30 times
at one-minute steps; record arousal and anger-family intensity separately; profiles high and low on the
Negative Affectivity facets.

**One repetition of negative pictures (Koenigsberg 2014).** 48 negative and 48 neutral pictures, two thirds
shown twice; valence rated 1–5 each time; avoidant, borderline and healthy groups. Published pattern: healthy
group rates repeats less negatively; the group difference itself was not significant.

**Three social performances (Eckman & Shean 1997; abstract only).** Three impromptu speeches with short rests;
self-rated nervousness after each; high and low socially anxious groups. Published pattern: fall in the low
group, none in the high group. Speech length and group sizes were not seen.

**Neutral faces, block design (Blackford 2013).** Six neutral faces, eight showings each, four 18-s blocks with
10-s gaps, face 1 s and blank 0.5 s. Measure: first block minus last block. Groups: inhibited and uninhibited
temperament (19 and 20). Published pattern: a fall in the uninhibited group, none in the inhibited group.

**Neutral faces, counted repetitions (Avery & Blackford 2016).** 32 face identities shown 1, 3, 5 or 7 times;
face 1 s, gap 2–4 s. Measure: slope across presentation number, and slopes within the windows 1–3, 3–5, 5–7.
Published pattern: shallower slope with higher social fearfulness, in the 3–5 window.

**Neutral faces, rapid repetition (Bas-Hoogendam 2019).** Three faces, two 24-s blocks each, 48 showings of
200 ms with 300-ms gaps per block. Measure: first half minus last half.

*Analogue for the three face studies:* the same "unfamiliar person looks at you" event repeated at 1.5- to
5-s steps; there is no neural measure in the pipeline, so the nearest quantity is the intensity of the
elicited emotion, which is not what these studies measured.

**Acoustic startle (Faunce 2022; Campbell 2014).** Faunce: 40 noise bursts (100 dB, 50 ms) in two blocks of 20,
13–17 s apart; slope and its dependence on the first response; trait anxiety. Campbell: nine bursts (40 ms, 103
or 95 dB) over 2.5 minutes, 15–20 s apart; anxiety sensitivity and negative temperament. Published pattern:
trait anxiety and negative temperament do not change the slope; anxiety sensitivity makes it shallower.

**Orienting to tones (Ridgeway & Hare 1981; abstract only).** Ten 60 dB 1000 Hz tones; skin conductance,
vasomotor and heart-rate responses; high and low sensation seekers (16 and 15 men). Published pattern: no
difference in first response or rate for skin conductance. Spacing of the tones was not seen.

**Immediate repetition of objects (Jiang 2009).** 140 line drawings, each repeated immediately one to three
times, 1000 ms each, 1100–1900 ms apart; high and low sensation seekers; frontal EEG component. Published
pattern: change across repetitions in the low group, none in the high group.

**Repeated stressor (Kirschbaum 1995; Wüst 2005; Gianferante 2014).** The same public-speaking and arithmetic
task five times with one session a day (Kirschbaum), three times a week apart (Wüst), or on two consecutive afternoons
(Gianferante); salivary cortisol around each. Published pattern: the response falls on average; about half
habituate; a minority sensitise; trait rumination unrelated to cortisol (Gianferante). *Analogue:* gaps of a
day or a week are far beyond the model's 30-minute recovery, so the model predicts no habituation at all
across such sessions (Part B, characteristic 10).

**Recurring and new problems in daily life (Suls 1998; abstract only).** Diary reports of problems, classed as
recurring or new, with mood; neuroticism as moderator. Published pattern: recurring problems distress more
neurotic people more; new problems do not differ. Number of days and of participants was not seen.

**What a scripted re-creation can and cannot show** (CLAUDE.md, Provenance). It can show which candidate
reproduces the published human pattern in the pipeline. It cannot show how people differ; only the human data
do that, and on the model's own measure those data are few.

### D4. Not confirmed, and hosts that would have helped

#### Not confirmed

Sources not read

- Thompson & Spencer 1966 and Groves & Thompson 1970: record only. The nine characteristics and the
  dual-process theory are quoted from later papers that quote or describe them.
- Zuckerman 1979 (definition of boredom susceptibility): seen only as quoted by Gorelik & Eastwood 2024.
- Full text not reached, so sample sizes, effect sizes and methods beyond the abstract are not seen: Hare 2008;
  LaRowe 2006; Neary & Zuckerman 1976; Ridgeway & Hare 1981; Blanch 2014; Jiang 2019; Cancino 2026; Jeon 2026;
  Fjell 2007; Martin-Soelch 2006; Eckman & Shean 1997; Kirschbaum 1995; Wüst 2005; Johnson 2012; Costello 2025;
  Hughes 2011; Suls 1998; Cunningham 2005; Stansfeld 1992; Funkhouser 2022; Bornstein 1990.
- Papers cited by sources read here and not themselves looked at: Lader 1964 and Lane et al. 2013 (said by
  Faunce et al. to show opposite effects); Campbell et al. 2007 (said by Avery & Blackford to leave social
  anxiety disorder findings unclear); Stahl et al. 2015 (cited in the code comment for Rigid Perfectionism).

Details not seen

- Sample size: LaRowe 2006, Blanch 2014, Neary & Zuckerman 1976, Fjell 2007, Martin-Soelch 2006, Eckman & Shean
  1997, Hughes 2011, Bradley 1993.
- Which personality scales separated the men who did not habituate in Kirschbaum 1995 (not named in the
  abstract; described second-hand as lower self-esteem and higher depressed mood).
- The direction of the extraversion effect in O'Gorman 1977.
- The sample sizes in Yartsev 2026 differ between the abstract (104, 211) and the method sections (105, 239).
- The anxiety null attributed to Mantua & Ready 2019 is seen only as reported by Yartsev et al.
- Whether boredom-prone people differ in the mere exposure effect (Bornstein 1990).

Searched for and not found (PubMed, Europe PMC, OpenAlex, Crossref, Semantic Scholar; 2026-12-13)

- Any study of felt-emotion habituation (E) with sensation seeking, impulsivity, extraversion, boredom
  susceptibility or boredom proneness as a moderator.
- Any study in which a boredom trait predicts a faster measured fall of enjoyment or interest over repetitions.
- Any study of the slope of anger or annoyance over repeated provocations as a function of a trait.
- Any study of impulsivity and habituation of any response.
- Any meta-analysis of personality and habituation of felt emotion, of sensation seeking and habituation, or of
  amygdala habituation and anxiety.
- Any published link between PID-5 facets and: inhibited-temperament scales; boredom proneness or boredom
  susceptibility; rumination scales (for Perseveration); anxiety sensitivity; intolerance of uncertainty. A
  direct correlation of PID-5 Anxiousness with trait anxiety was not seen either.
- Anything tying the risk-appetite axis to a published scale.

Not attempted

- Rigid Perfectionism and habituation; goal-domain modulation of habituation (`domainModulation`).
- Steps 4 to 6 of the resolution process (predictions, scripted test, real-model run, relabelling).

#### Blocked hosts that would have helped

Refused by the session's proxy (not retried):

- `idp.springer.com` — needed for SpringerLink pages (Leventhal et al. 2007; Funkhouser et al. 2022).
- `linkinghub.elsevier.com` and `sdfestaticassets-us-east-1.sciencedirectassets.com` — Elsevier article
  resolution and page assets.
- `challenges.cloudflare.com` — the challenge shown by Wiley, Oxford Academic, Taylor & Francis, CORE and Europe
  PMC pages cannot complete without it.
- `www.google.com` and `www.gstatic.com` — the reCAPTCHA shown by PMC pages.
- `idp.nature.com`; `files.osf.io` and `files.au-1.osf.io`; `cdn.ncbi.nlm.nih.gov`.

Reachable but unreadable in this session:

- `www.sciencedirect.com` (HTTP 403 block page) — LaRowe 2006; Blanch 2014; Jiang 2019; Jeon 2026 (open
  access); Hare 2008; Martin-Soelch 2006; Fjell 2007; Wüst 2005; Hughes 2011; O'Gorman 1977.
- `onlinelibrary.wiley.com` (challenge) — Neary & Zuckerman 1976; Ridgeway & Hare 1981; Cancino 2026;
  Cunningham 2005; Costello 2025.
- `psycnet.apa.org` (empty page) — Thompson & Spencer 1966; Groves & Thompson 1970; Bornstein 1990; Averill
  1972; Hemenover 2003; Bradley 1993.
- `www.tandfonline.com` (challenge) — Mantua & Ready 2019; Vodanovich & Watt 2016.
- `academic.oup.com` and `core.ac.uk` (challenge); `link.springer.com` (redirects to a blocked host);
  `osf.io` (failed).
- `pmc.ncbi.nlm.nih.gov` showed a reCAPTCHA later in the session and was not used after that; `europepmc.org`
  pages showed a challenge, and its full-text service returned an error for NIH author manuscripts (Hare 2008
  among them).

Some of these observations come from test fetches saved by a parallel search in the same session rather than
from this search's own attempts.

