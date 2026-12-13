# Decision literature check (2026-12-13)

Read-only research for six open design questions in neocortex. No repo file was edited.

## Method and what "seen" means

- Records were fetched in this session with curl from api.openalex.org (abstract from `abstract_inverted_index`), eutils.ncbi.nlm.nih.gov (PubMed `efetch` abstract), api.crossref.org and api.semanticscholar.org. Queries held bibliographic terms only.
- **abs** = the abstract was read in this session and the quote is copied from it. **bib** = bibliographic record only, no abstract returned. **No full text was read for any source.**
- A quote in the tables is verbatim from the abstract unless marked "paraphrase".
- Memory was used only to choose what to search for. Anything not seen is marked "not confirmed".
- Effect sizes: almost none of the abstracts give one. Where a number is quoted it was in the abstract.
- Code read: `CognitiveDerivationEngine.java` (CDE), `EmotionRegulationTickParticipant.java`, `EmotionRegulationGenerationPhase.java`, `MoodOrchestrator.java`, `MoodCongruentGoalAppraisal.java`, `HabitReliabilityComputer.java`, `HabituationConfig`, `ChannelModulationConfig`, and the audit documents named in the task. The task's `temporal-dynamics-rationale.md` is `docs/research/2026-11-28-temporal-dynamics-rationale.md`.

---

## Q1. Does a personality trait change the RATE of habituation?

**Answer.** Not settled. The abstracts disagree by trait, measure and stimulus. The only pattern with three agreeing abstracts is: anxious / inhibited / socially fearful people show slower **amygdala** habituation to **faces**. For startle and skin conductance, findings for anxiety, neuroticism, extraversion and sensation seeking conflict or are null.

| Citation | DOI / PMID | Seen | Supporting quote |
|---|---|---|---|
| Blackford, Allen, Cowan & Avery (2013). *Soc. Cogn. Affect. Neurosci.* 8(2), 143–150 | 10.1093/scan/nsr078; PMID 22260816 | abs | "in individuals with an inhibited temperament, the amygdala and hippocampus failed to habituate across repeated presentations of faces" (n = 39, extreme groups, neutral faces) |
| Avery & Blackford (2016). *Soc. Cogn. Affect. Neurosci.* 11(11), 1832–1840 | 10.1093/scan/nsw095; PMID 27445209 | abs | "Higher social fearfulness was associated with slower habituation across regions of the social brain, including the hippocampus, amygdala…" |
| Hare, Tottenham, Galvan, Voss, Glover & Casey (2008). *Biol. Psychiatry* 63(10), 927–934 | 10.1016/j.biopsych.2008.03.015; PMID 18452757 | abs | "Individuals with higher trait anxiety showed less habituation over repeated exposures." (amygdala, emotional go/no-go, n = 60, children to adults) |
| Jeon, Kim, Hur & Kim (2026). *NeuroImage* 326, 121691 | 10.1016/j.neuroimage.2026.121691; PMID 41494574 | abs | "Participants with lower IU showed steeper habituation slopes… those with higher IU exhibited attenuated slopes… This effect remained significant after controlling for general trait anxiety." (n = 85; intolerance of uncertainty, not trait anxiety, carried the effect) |
| Faunce, Blumenthal & Waugh (2022). *Psychophysiology* 59(10), e14071 | 10.1111/psyp.14071; PMID 35415921 | abs | "Trait anxiety did not predict habituation slope" (startle eyeblink, n = 31) |
| Martin-Soelch et al. (2006). *Int. J. Psychophysiol.* 61(2), 87–97 | 10.1016/j.ijpsycho.2005.07.009; PMID 16135389 | abs | "personality trait anxiety influenced the orienting reaction to affective sounds, but not the adaptation processes related to the repeated presentation of these sounds" |
| Blanch, Balada & Aluja (2014). *Int. J. Psychophysiol.* 91(3), 232–239 | 10.1016/j.ijpsycho.2014.01.001; PMID 24412342 | abs | "Extraversion and Sensation Seeking did not relate with habituation in ASR… Higher levels of Neuroticism were related with faster habituation, whereas higher levels of Aggressiveness were related with slower habituation." (acoustic startle) |
| LaRowe, Patrick, Curtin & Kline (2006). *Biol. Psychol.* 72(3), 257–264 | 10.1016/j.biopsycho.2005.11.008; PMID 16406215 | abs | "Higher EPQ Extraversion and higher SSS scores were associated with faster, more rapid startle habituation… lower scores on the Constraint (CON) factor of the MPQ (reflecting greater impulsiveness, risk-taking, and nonconformity) were also associated with faster startle habituation." Extraversion replicated in a second sample; the Constraint result is "within the initial study sample" only |
| Akdag et al. (2003). *Schizophr. Res.* 64, 165–173 | 10.1016/s0920-9964(03)00059-8; PMID 14613681 | abs | "no correlation between habituation rate and neuroticism emerged" |
| Neary & Zuckerman (1976). *Psychophysiology* 13(3), 205–211 | 10.1111/j.1469-8986.1976.tb00098.x | abs | "high sensation seekers gave a greater initial OR [to] novel visual stimuli while not differing in habituation on subsequent trials"; "There were no effects due to trait anxiety" |
| Ridgeway & Hare (1981). *Psychophysiology* 18(6), 613–618 | 10.1111/j.1469-8986.1981.tb01833.x | abs | "no significant differences between groups in the SC or VM responses to the first (novel) tone or in the rate at which these responses habituated" (n = 16, 15) |
| Jiang, Mei, Yi & Zheng (2019). *Neuropsychologia* 129, 133–140 | 10.1016/j.neuropsychologia.2019.03.011; PMID 30922831 | abs | "the novelty P3 and midfrontal theta power decreased from the first to the second half for LSS but not for HSS" (n = 20 + 20; high sensation seekers habituated LESS to novelty) |
| O'Gorman (1977). *Biol. Psychol.* 5(4), 257–318 (review) | 10.1016/0301-0511(77)90017-5; PMID 338041 | abs | "anxiety as defined by the Manifest Anxiety Scale is related to habituation of the finger vasomotor response but probably not to habituation of the electrodermal response, while extraversion, as defined by Eysenck's scale, is related to habituation of the electrodermal response. For other scales and other dimensions… the available data are inconsistent or too meagre". The abstract does not state the direction |
| Cancino et al. (2026). *Psychophysiology* 63(5), e70315 (systematic review, 33 studies, 84 patient–control comparisons) | 10.1111/psyp.70315; PMID 42144811 | abs | "The most frequent pattern (29 comparisons) was the absence of statistically reliable differences in either initial response magnitude or habituation rate… in 64%, they showed slower habituation… the predominant view that anxious individuals exhibit exaggerated responses and disrupted habituation is not fully supported by the current body of reliable evidence." |

**Effect size.** None visible in any abstract. Not confirmed.

**PID-5 mapping and how safe it is.**

| Trait in the literature | Nearest PID-5 facet | Direction seen | Safety |
|---|---|---|---|
| Inhibited temperament, social fearfulness, trait anxiety (amygdala, faces) | Anxiousness (also Withdrawal for the social part) | slower | Moderate for social/novel-face stimuli only. Contradicted or null for startle and skin conductance (Faunce 2022, Martin-Soelch 2006, Neary & Zuckerman 1976, Blanch 2014 reversed for neuroticism). Construct step: none of these studies used the PID-5 |
| Extraversion, sensation seeking, low Constraint (startle) | Risk Taking, Impulsivity | faster in LaRowe 2006; null in Blanch 2014, Neary & Zuckerman 1976, Ridgeway & Hare 1981; slower for novelty P3 in Jiang 2019 | Unsafe. One positive study against three nulls and one reversal |
| Aggressiveness (startle) | Hostility | slower (Blanch 2014, one study) | Weak, single study |

**Implication for the code** (`deriveHabituationConfig`, and the open question in rationale §9b A1):

- Anxiousness −0.1 on habituationRate: **published finding (direction only)**, and only for amygdala response to faces. The comment's sources (Blackford 2013; Avery & Blackford 2016) say what the code says. It should not be read as a general rate: for startle and skin conductance the direction is not supported. The current single per-agent rate applied to every stimulus goes beyond the source.
- Impulsivity +0.2 on habituationRate: **design choice (no settled source)**. LaRowe 2006 supports the direction for startle in one sample (low Constraint); it is not replicated in the abstracts seen. The code's label "design choice (no source)" can stay, or become "one unreplicated finding, LaRowe et al. 2006".
- Removal of the risk-axis term (B9) is consistent with what was seen: three nulls, one positive, one reversal.
  *Update, later on 2026-12-13: the term was restored and labelled `contested`. None of the five studies measured felt
  emotion to a repeated event (the model's variable), so none is proof the term is wrong; see
  `2026-12-13-habituation-and-personality.md` and CLAUDE.md, Provenance.*
- No abstract concerns habituation to provocation or insult. Rationale §9b experiment 3 still has no source for a provocation-specific rate.

---

## Q2. Direction of existing design-choice terms

| Term | Verdict | Basis |
|---|---|---|
| (a) Rigid Perfectionism → lower reappraisal (CDE `deriveRegulationDefaults`, −0.1) | **No source found for this direction; the cited source points elsewhere.** Audit finding confirmed on recheck | Vois, Damian & Negru-Subtirica 2026 (abs): strivings ↔ reappraisal, concerns ↔ suppression, nothing within person. Castro et al. 2017 (abs) gives weak, indirect support for maladaptive perfectionism going with low adaptive cognitive regulation |
| (b) Impulsivity → smaller working-memory span (−0.2) | **Supported, association only (direction of cause not established)** | Gunn & Finn 2013 (abs), N = 474. Kofler 2024 remains the wrong citation for this |
| (c) Cognitive Perceptual Dysregulation → lower affect sensitivity (−0.1) | **Supported, direction only, by a different source than the one cited** | Larøi et al. 2008 (abs): delusion-proneness with difficulty identifying emotions, n = 107. Ozdemir 2025 is schizophrenia samples and non-significant (audit; not re-read here) |
| (d) Attention Seeking → higher arousal (+0.1) | **No source found** | PubMed searches for histrionic traits and arousal / psychophysiology, and PID-5 Attention Seeking and extraversion, returned nothing usable |
| (e) Impulsivity and Risk Taking → habituation | Impulsivity → faster rate: **one unreplicated finding**. Risk Taking → novelty threshold: **no source; direction arguably contradicted** | See Q1 and (i) |
| (f) Perseveration | Mixed: see the sub-table | — |
| (g) `deriveHabitDefaults` | Impulsivity → lower habit threshold: **supported, direction only**. Anxiousness → higher arousal onset: **no source**. The gate's base direction is in tension with a published finding | Hogarth et al. 2012 (abs); Schwabe & Wolf 2009 (abs) |
| (h) `deriveChannelModulationDefaults` | **No source found** | Litman & Jimerson 2004 (abs) reports "minimal correlations" of deprivation curiosity with anxiety, which does not support an Anxiousness term on the deprivation channel |
| (i) Novelty threshold by risk axis (conservative 0.2, measured 0.3, bold 0.4) | **No source; direction arguably contradicted** | Neary & Zuckerman 1976 (abs): high sensation seekers respond MORE to novel stimuli |
| (j) beliefResistance clamp [0.1, 0.6] | **Design choice. No source could settle a clamp** | Directions of two of its three terms have a source (below) |

### Sources for Q2

| Citation | DOI / PMID | Seen | Supporting quote |
|---|---|---|---|
| Vois, Damian & Negru-Subtirica (2026). *J. Personality* (three waves, N = 454 adolescents) | 10.1111/jopy.70077; PMID 42015374 | abs | "cross-lagged panel analyses showed a unidirectional longitudinal relation between perfectionistic strivings and reappraisal and bidirectional longitudinal relations between perfectionistic concerns and suppression. Conversely, at the within-person level, random-intercept cross-lagged panel analyses showed non-significant longitudinal relations." The sign of each relation is not stated in the abstract |
| Castro, Soares, Pereira & Macedo (2017). *Trends Psychiatry Psychother.* 39(2), 77–87 | 10.1590/2237-6089-2016-0042; PMID 28700037 | abs | "The association between maladaptive perfectionism and NA was mediated by maladaptive CER/low adaptive CER" (n = 344 students; CERQ "positive reappraisal and planning", not the ERQ) |
| Hayatbini, Knauft & Kalia (2021). *J. Clin. Psychol.* 77(7), 1685–1699 | 10.1002/jclp.23124; PMID 33608882 | abs | "Perfectionism negatively correlated with one of the two aspects of cognitive flexibility assessed. Reappraisal, but not suppression, moderated the relationship" (N = 486). Reappraisal is a moderator here; no perfectionism → reappraisal correlation is reported in the abstract |
| Malivoire, Kuo & Antony (2019). *Clin. Psychol. Rev.* 71, 39–50 (review) | 10.1016/j.cpr.2019.04.006; PMID 31078057 | abs | "there is preliminary evidence that maladaptive perfectionism is also related to emotion dysregulation. However, the nature of emotion dysregulation in perfectionism has not been characterized." Reappraisal is not named in the abstract |
| Gunn & Finn (2013). *Alcohol* 47(1), 3–8 | 10.1016/j.alcohol.2012.10.003; PMID 23200800 | abs | "WMC, impulsive personality traits, and alcohol problems were all significantly related… Although directionality cannot be determined from these cross-sectional data, the results suggest that reduced WMC may promote impulsivity" (N = 474, 57 % alcohol dependent) |
| Hinson, Jameson & Whitney (2003). *JEP:LMC* 29(2), 298–306 | 10.1037/0278-7393.29.2.298; PMID 12696817 | abs | "higher WM load led to greater discounting of delayed monetary rewards… limits on WM function, either intrinsic or extrinsic, are predictive of a more impulsive decision-making style" (cause runs WM → impulsive choice) |
| Franco-Watkins, Pashler & Rickard (2006). *JEP:LMC* 32(2), 443–447 (commentary on the above) | 10.1037/0278-7393.32.2.443 | abs | "the secondary task increased random responding… the data do not support the claim that cognitive load affects impulsivity per se" |
| Larøi, Van der Linden & Aleman (2008). *J. Nerv. Ment. Dis.* 196(12), 927–930 | 10.1097/NMD.0b013e31818eeca4; PMID 19077862 | abs | "delusion-proneness was associated with difficulties identifying emotions, and with higher levels of fantasizing and emotionalizing… interpersonal schizotypy is related to difficulty verbalizing and identifying emotions" (n = 107, non-clinical). Note "emotionalizing" (being aroused by emotional events) was HIGHER, which cuts against a blanket lower affect sensitivity |
| Seghers, McCleery & Docherty (2011). *J. Nerv. Ment. Dis.* 199(2), 117–121 | 10.1097/NMD.0b013e3182083bc4; PMID 21278541 | abs | "both schizotypy and alexithymia are associated with relatively poor socioemotional functioning" (n = 72). The abstract does not report the schizotypy–alexithymia correlation itself |
| Hogarth, Chase & Baess (2012). *QJEP* 65(2), 305–316 | 10.1080/17470218.2010.518242; PMID 21077008 | abs | "Reduced goal-directed control was selectively associated with the Motor Impulsivity factor of Barrett's Impulsivity Scale… The predominance of habit learning may play a role in psychopathological conditions that are associated with trait impulsivity." (smokers; outcome devaluation) |
| Schwabe & Wolf (2009). *J. Neurosci.* 29(22), 7191–7198 | 10.1523/JNEUROSCI.0979-09.2009; PMID 19494141 | abs | "stress promotes habits at the expense of goal-directed performance in humans" |
| Litman & Jimerson (2004). *J. Pers. Assess.* 82(2), 147–157 | 10.1207/s15327752jpa8202_3; PMID 15041521 | abs | "divergent validity was demonstrated by minimal correlations of the CFD scales with the other personality traits" (anxiety, anger, depression; n = 321) |
| Litman & Silvia (2006). *J. Pers. Assess.* 86(3), 318–328 | 10.1207/s15327752jpa8603_07 | abs | "I and D curiosity are related but differentiated curiosity dimensions" (no Big Five result in the abstract) |
| Fischer et al. (2026), *BMC Psychol.* 14; Davis & Nolen-Hoeksema (2000); Chamberlain et al. (2006); Akkuş Çutuk (2020) | as in audit 2 | **not re-fetched in this session**; statuses are the audits' | — |
| Bronstein, Everaert, Castro, Joormann & Cannon (2019; OpenAlex dates it 2018). *Behav. Res. Ther.* 113, 18–24 | 10.1016/j.brat.2018.12.006 | bib (OpenAlex returned no abstract this session; audit 2 saw it via Semantic Scholar) | not confirmed in this session |
| Freeland et al. (2026). *Comput. Psychiatry* 10(1), 104–120 | 10.5334/cpsy.136; PMID 42369666 | abs | "Both obsessions and paranoia are characterized by cognitive inflexibility… Obsessions and paranoia have been linked to excessive switching behaviors during reversal learning; other reports have found perseveration in both OCD and schizophrenia." (general population sample) |

### (f) Perseveration: what it modulates and the status of each

Found in CDE: associative reach −0.1 (`deriveCapacity`); habituationRate −0.1 and repetitionTolerance +1.0 (`deriveHabituationConfig`); fixation threshold −0.15 (`deriveRecurringThoughtConfig`); laterality midpoint +0.15 and convergence −0.1 (`deriveSearchBudgetDefaults`); beliefResistance +0.3 (`deriveBeliefResistanceFactor`). (masterySatisfaction +0.2 went with `deriveRewardProfile`: removed 2026-12-12, restored 2026-12-13, labelled `unsourced`.)

| Target | Status |
|---|---|
| associative reach | published finding (direction only), Fischer et al. 2026 per audit 2 (not re-read here) |
| fixation threshold | published finding (direction only), Davis & Nolen-Hoeksema 2000 per audit (ruminators make more perseverative errors; note the direction there is rumination → perseveration, the code uses perseveration → fixation) |
| search-budget laterality / convergence | published finding (direction only) for set-shifting failure in OCD, Chamberlain et al. 2006 per audit; mapping to search parameters is a design choice |
| habituationRate, repetitionTolerance | design choice (no source found; none searched for turned up) |
| beliefResistance | design choice. Freeland 2026 (abs) says inflexibility and belief-updating deficits co-occur in obsessions and paranoia, but reports "excessive switching", not resistance, so it does not support the direction cleanly |

### Notes on (g), (i), (j)

- **(g) Habit gate.** `HabitReliabilityComputer`: `arousalGate = 1 − smoothstep((arousal.delta − onset)/width)`, so arousal above the onset lowers habit reliability. Schwabe & Wolf 2009 found the opposite for stress: it shifts control toward habit. If `arousal.delta` is meant as stress, the base gate contradicts a published finding; if it means "something surprising happened, deliberate", it is a design choice and should say so. This is outside the list of terms asked about but bears on the Anxiousness → arousalOnset term, which has no source either way.
- **(i) Novelty threshold.** `SearchBudgetTickParticipant` treats a novelty score above the threshold (after repetition tolerance is exceeded) as a failure to habituate. A higher threshold for bold agents makes them register less as still-novel. Neary & Zuckerman 1976 found a larger initial response to novelty in high sensation seekers, and Jiang 2019 less habituation of the novelty P3. Both point to bold = more novelty response, the opposite of the map's sense. The code comment already says the finding "does not by itself determine a novelty threshold"; the stronger statement is that the direction is not supported.
- **(j) Clamp.** No literature gives a range for a belief-resistance factor. Directions: Suspiciousness: Bronstein et al. (bib this session; abstract seen in audit 2). Rigid Perfectionism: Hayatbini 2021 (abs, above) adds a second record for perfectionism with lower cognitive flexibility. Perseveration: design choice.

---

## Q3. Does expressive suppression reduce felt emotion?

**Answer.** Negative emotion: mostly no. The laboratory abstracts say suppression cuts expression but not negative experience, and raises sympathetic activation; one fMRI study reports reduced negative experience. Positive emotion: yes, one laboratory study found reduced amusement, and habitual and daily-life suppression go with less positive and more negative affect.

| Citation | DOI / PMID | Seen | What the abstract says |
|---|---|---|---|
| Gross & Levenson (1993). *JPSP* 64(6), 970–986 | 10.1037/0022-3514.64.6.970; PMID 8326473 | abs (PubMed; OpenAlex has none) | "Suppression reduced expressive behavior and produced a mixed physiological state… Suppression had no impact on the subjective experience of emotion." (disgust film, 85 Ss) |
| Gross & Levenson (1997). *J. Abnorm. Psychol.* 106(1), 95–103 | 10.1037/0021-843X.106.1.95 | abs | "Suppression diminished expressive behavior in all 3 films and decreased amusement self-reports in sad and amusing films… increased sympathetic activation of the cardiovascular system." No decrease in sadness self-report is stated (180 women) |
| Gross (1998). *JPSP* 74(1), 224–237 | 10.1037/0022-3514.74.1.224 | abs | "both reappraisal and suppression were effective in reducing emotion-expressive behavior. However, reappraisal decreased disgust experience, whereas suppression increased sympathetic activation." (120 participants) |
| Gross (2002). *Psychophysiology* 39(3), 281–291 (review) | 10.1017/S0048577201393198 | abs | "suppression decreases behavioral expression, but fails to decrease emotion experience, and actually impairs memory. Suppression also increases physiological responding" |
| Gross & John (2003). *JPSP* 85(2), 348–362 | 10.1037/0022-3514.85.2.348 | abs | "reappraisers experience and express greater positive emotion and lesser negative emotion, whereas suppressors experience and express lesser positive emotion, yet experience greater negative emotion" (habitual use, correlational) |
| Webb, Miles & Sheeran (2012). *Psychol. Bull.* 138(4), 775–808 | 10.1037/a0027600 | abs | "suppressing the expression of emotion proved effective (d(+) = 0.32), but suppressing the experience of emotion or suppressing thoughts of the emotion-eliciting event did not (d(+) = -0.04 and -0.12, respectively)". Outcomes are "experiential, behavioral, and physiological measures" pooled; the abstract does not give the experiential effect of expressive suppression alone, so 0.32 is not evidence that felt emotion falls |
| Goldin, McRae, Ramel & Gross (2008). *Biol. Psychiatry* 63(6), 577–586 | 10.1016/j.biopsych.2007.05.031; PMID 17888411 | abs | "Suppression produced late (10.5-15 sec) PFC responses, decreased negative emotion behavior and experience, but increased amygdala and insular responses." (17 women; the exception) |
| Brans, Koval, Verduyn, Lim & Kuppens (2013). *Emotion* 13(5), 926–939 | 10.1037/a0032400; PMID 23731436 | abs | "Suppression and rumination were associated with increases in NA and decreases in PA" (two experience-sampling studies, n = 46, 95) |
| Fernandes & Tone (2021). *Clin. Psychol. Rev.* 88, 102068 (meta-analysis, k = 41, n = 11,010) | 10.1016/j.cpr.2021.102068; PMID 34325115 | abs | "a significant, negative association between ES and PA (r = -0.158)… type of emotion suppressed-Negative: r = 0.18; Positive: r = -0.12" |
| Cameron & Overall (2018). *Emotion* 18(4), 465–480 | 10.1037/emo0000334; PMID 28569538 | abs | "When individuals suppressed their emotions, they experienced more intrapersonal costs such as greater depressed mood, greater fatigue, lower self-esteem… \|r's\| = .12-.33" |

**Implication for the code.** `handleRegulationResult` records a `RegulatedShift` on mood for every strategy, sized by `result.regulatedIntensity()`, on the ground that "regulation alters the emotion itself" (Gross 1998).

- For reappraisal (cognitive change): **published finding (direction only)**. Gross 1998 abstract.
- For expressive suppression of a **negative** emotion: the mood shift toward baseline is **contradicted** by Gross & Levenson 1993, Gross 1998 and the Gross 2002 review (experience unchanged), and daily-life work points the other way (more negative affect). Goldin 2008 is the one abstract seen that reports reduced negative experience. The supported effect is on expression, plus a physiological cost; the code's leak and resource-pool charge already model the cost.
- For suppression of a **positive** emotion: a reduction in felt positive emotion is a **published finding (direction only)** (Gross & Levenson 1997; Fernandes & Tone 2021).
- The javadoc sentence citing Gross 1998 for "mood must follow whichever path produced it" overstates the source for response modulation.
- Magnitudes: design choices. The only numbers seen are Webb's pooled d values and the correlations above; none is an experiential effect of suppression.

**Superseded on 2026-12-13 (later the same day)** by `2026-12-13-suppression-and-felt-emotion.md`, which read 29
papers in full where this section had abstracts only. On that fuller reading:

- Suppressing a **negative** emotion shifts mood toward baseline: `contested`, not "contradicted". Ten reports find
  no reliable change in felt emotion, six find a fall (five read in full), and the one outcome-specific pooled
  estimate seen is close to zero.
- Suppressing a **positive** emotion: `contested`, not "published finding (direction only)". Four reports find a
  fall, ten find no change.
- The sentence above that "the code's leak and resource-pool charge already model the cost" is wrong about the
  code. The pool charge is the same for every strategy. The leak applies to suppression only, and only when
  interaction dynamics are wired and irritation is above zero; it models suppression working less well when
  irritated, not a cost of suppressing.

The term stays as it is, labelled `contested`, until it goes through the process in `CLAUDE.md`.

---

## Q4. Timing of reappraisal, suppression and coping

**Answer.** The process model places reappraisal early (before the response is fully under way) and suppression late (acting on the response). This is a published model, with one imaging study and one behavioural study supporting the ordering. That coping changes emotion across the stages of an encounter is a published finding. Whether coping's effect on mood is delayed relative to the felt emotion is not settled: two diary studies show next-day effects, one shows same-day association, and one hour-level study found no effect of coping on mood change at all.

| Citation | DOI / PMID | Seen | Supporting quote |
|---|---|---|---|
| Gross (1998). *Rev. Gen. Psychol.* 2(3), 271–299 | 10.1037/1089-2680.2.3.271 | abs | "emotion may be regulated at five points in the emotion generative process: (a) selection of the situation, (b) modification of the situation, (c) deployment of attention, (d) change of cognitions, and (e) modulation of responses" |
| Gross (2002) (as Q3) | — | abs | "reappraisal, comes early in the emotion-generative process… suppression, comes later in the emotion-generative process" |
| Goldin et al. (2008) (as Q3) | — | abs | "Reappraisal resulted in early (0-4.5 sec) prefrontal cortex (PFC) responses… Suppression produced late (10.5-15 sec) PFC responses" (15-s films) |
| Sheppes & Meiran (2007). *PSPB* 33(11), 1518–1532 | 10.1177/0146167207305537; PMID 17933748 | abs | "Distraction was effective even when initiated late… By contrast, reappraisal was less effective when initiated late, suggesting a possible point of no return for this strategy" |
| Sheppes & Gross (2011). *PSPR* 15(4), 319–331 | 10.1177/1088868310395778; PMID 21233326 | abs | "The process model… suggesting that down-regulating emotions before they are 'up and running' is always easier than down-regulating emotions once they have gathered force… regulation strategies that target later processing stages require effort that is proportional to the intensity of the emotional response" (theory paper) |
| Gross (2015). *Psychol. Inquiry* 26(1), 1–26 | 10.1080/1047840X.2014.940781 | abs | "the extended process model… distinguishes three emotion regulation stages (identification, selection, implementation)" |
| Folkman & Lazarus (1985). *JPSP* 48(1), 150–170 | 10.1037/0022-3514.48.1.150 | abs | "a stressful encounter should be viewed as a dynamic, unfolding process… Emotion and coping… were assessed at three stages of a midterm examination… there were significant changes in emotions and coping… across the three stages" |
| Folkman & Lazarus (1988). *JPSP* 54(3), 466–475 | PMID 3361419 | abs | "Coping was associated with changes in all four sets of emotions, with some forms of coping associated with increases in positive emotions and other forms associated with increases in negative emotions" (emotions at two stages of an encounter) |
| Stone, Kennedy-Moore & Neale (1995). *Health Psychol.* 14(4), 341–349 | 10.1037/0278-6133.14.4.341; PMID 7556038 | abs | "Within-subject analyses indicated that catharsis and social supports were associated with increased negative affect, whereas use of acceptance was associated with less negative affect" (same-day, n = 79) |
| Keefe, Affleck, Lefebvre, Starr, Caldwell & Tennen (1997). *Pain* 69, 35–42 | 10.1016/s0304-3959(96)03246-0; PMID 9060010 | abs | "Time-lagged effects of coping and coping efficacy were also found… The daily use of pain reduction efforts and relaxation strategies also contributed to an improvement in next-day pain and an enhancement of positive mood." (30 days, n = 53, arthritis patients) |
| Weiss, Risi, Sullivan, Armeli & Tennen (2019). *J. Affect. Disord.* 259, 73–81 | 10.1016/j.jad.2019.08.015; PMID 31442882 | abs | "Levels of daytime negative affect were ass[o]ciated with use of evening avoidant coping. Use of evening avoidant coping were associated with levels of next-day daytime negative affect." (n = 1,188, 30 days) |
| Marco, Neale, Schwartz, Shiffman & Stone (1999). *J. Consult. Clin. Psychol.* 67(5), 755–764 | 10.1037/0022-006x.67.5.755; PMID 10535242 | abs | "Coping failed to predict any pre- to poststressor mood changes." (hourly electronic diary, 2 days) |
| Lazarus & Folkman (1984), *Stress, Appraisal, and Coping* | — | **not confirmed in this session** (audit 2 saw a review record only) | The appraisal–coping–reappraisal cycle is attributed to the book; no text of it was seen |

**Implication for the code.**

- Reappraisal acting on the appraisal and suppression acting on the response: **published model** (Gross 1998 *RGP*, Gross 2002), with **published finding (direction only)** for the time order (Goldin 2008; Sheppes & Meiran 2007).
- Ordinary (non-coping) regulation shifting mood on the same tick as the felt response: for reappraisal this is consistent with the model (it acts early, so the felt emotion that reaches mood is already the regulated one). For suppression the question is moot under Q3, because the supported finding is that negative experience does not fall.
- Coping's mood shift deferred to the next tick (`MoodOrchestrator.recordForNextTick`): **published finding (direction only)** that coping goes with emotion change between stages (Folkman & Lazarus 1985, 1988) and that some coping predicts next-day affect (Keefe 1997; Weiss 2019). The delay itself is **not established**: Stone 1995 finds same-day association and Marco 1999 finds no effect at the hour scale. "One tick per stage" stays a design choice, as the rationale already says.
- A caution for the sign: Folkman & Lazarus 1988, Stone 1995 and Weiss 2019 all report that some coping forms go with MORE negative emotion. A coping episode always shifting mood toward relief is not what these abstracts say.

---

## Q5. Bereczkei 2014 / 2015 / 2017

**Answer.** Three real works are in play. The claim in the code ("Machiavellian cognitive flexibility") is best supported by **Bereczkei & Birkás 2014** for the cognitive-skill part and by **Bereczkei 2015** or the **2017 book chapter "Flexibility"** for the flexibility part. "Bereczkei 2014" as a sole-author paper does not exist in the records returned.

**Where cited and with what claim.**

| Location | Text | Claim attached |
|---|---|---|
| `CognitiveDerivationEngine.java:1363` | `// Deceitfulness — Bereczkei 2014/2017 (Machiavellian cognitive flexibility)` | Deceitfulness −0.1 on lateralityMidpoint and −0.1 on depthMidpoint (`deriveSearchBudgetDefaults`) |
| `docs/specs/issue-1076-…/2026-11-26-pid5-facet-extension-design.md:49, 154, 321` | "Bereczkei 2014/2015 (Machiavellian cognitive flexibility)" | laterality ↑ |
| same file `:155` | "Bereczkei 2015/2017 (strategic planning)" | depth ↑ |
| same file `:213`; `explorations/D2-situational-modulation-literature.md:68` | "Bereczkei 2015 (Machiavellian strategy)"; "Competition = primary trigger for Machiavellian strategy (Bereczkei 2015)" | situational modulation under competition, +12, "STRONG" |
| `decisions.md:35` | "Backfill (Bereczkei 2014/2015, …)" | — |
| `2026-11-29-citation-audit.md:42` | resolves 2014 to Bereczkei & Birkás, "The insightful manipulator" | — |
| `2026-12-12-citation-audit-2.md:205, 299`; `citation-fixes-for-java.md` B7; `2026-11-28-temporal-dynamics-rationale.md:405`; `HANDOVER.md:230` | 2017 book confirmed, 2014 "no single match", left to the owner | — |

No other Java file cites Bereczkei.

**Records (OpenAlex author search 2013–2019, this session).**

| Work | DOI | Seen | Quote |
|---|---|---|---|
| Bereczkei & Birkás (2014). The insightful manipulator: Machiavellians' interpersonal tactics may be linked to their superior information processing skills. *Int. J. Psychol. Stud.* 6(4) | 10.5539/ijps.v6n4p65 | abs | "We observed a significant positive association between Machiavellianism and information processing and information manipulation skills, which suggests that Machiavellians preferentially use a 'rational' thinking style, which is associated with flexible processing." (N = 114, four cognitive tasks) |
| Bereczkei (2015). The manipulative skill: cognitive devices and their neural correlates underlying Machiavellian's decision making. *Brain and Cognition* 99, 24–31 (review) | 10.1016/j.bandc.2015.06.007; PMID 26189112 | abs (PubMed) | "they can efficiently exploit others which is likely to come from their flexible problem solving processes in changing environmental circumstances. The author proposed that Machiavellians have specialized cognitive domains of decision making, such as monitoring others' behavior, task orientation, reward seeking, inhibition of cooperative feelings, and choosing victims." |
| Bereczkei (2017). *Machiavellianism: The Psychology of Manipulation*. Routledge | 10.4324/9781315106922 | abs (publisher blurb) | "demonstrates how Machiavellianism is related to strategic thinking and flexible long-term decisions rather than to a short-term perspective" |
| Bereczkei (2017). Flexibility. Chapter in the above, pp. 105–115 | 10.4324/9781315106922-10 | abs | "the uniqueness of the Machiavellian character lies in tactical skills and flexible decision-making… Machiavellians seem to be actually able to shift from one strategy to the other when their interests so require." |
| Bereczkei & Czibor (2014). Personality and situational factors differently influence high Mach and low Mach persons' decisions in a social dilemma game. *PAID* 64, 168–173 | 10.1016/j.paid.2014.02.035 | bib | no abstract returned; not confirmed for any claim |
| Bereczkei (2018). Machiavellian intelligence hypothesis revisited. *Evol. Behav. Sci.* 12(1), 32–51 | 10.1037/ebs0000096 | bib | no abstract returned |
| Other 2014 items listed in audit 2 (Szíjjártó & Bereczkei; Czibor, Vincze & Bereczkei; Paál & Bereczkei; Birkás et al.) | — | bib | on emotion expression, narrative reports, punishment, reward sensitivity; titles do not concern flexibility |

**Which supports which claim.**

- "Machiavellian cognitive flexibility" → laterality: Bereczkei & Birkás 2014 (the only empirical one; it measured information-processing skill and infers flexibility) and Bereczkei 2015 / 2017 ch. "Flexibility" (reviews). Direction only.
- "Strategic planning" → depth: the 2017 book blurb ("strategic thinking and flexible long-term decisions"). Direction only; book-level statement.
- "Competition = primary trigger for Machiavellian strategy (Bereczkei 2015)", rated STRONG in the spec: **not confirmed**. The 2015 abstract speaks of "changing environmental circumstances" and does not mention competition. The 2017 chapter abstract says decisions "are largely influenced by the presence and number of altruists in the group", which is a situational trigger but not competition.
- All of this is Machiavellianism, not PID-5 Deceitfulness: the mapping is a design choice.

**Implication for the code.** Suggested comment: `// Deceitfulness — published finding (direction only) for Machiavellianism: better information-processing skill (Bereczkei & Birkás 2014, Int. J. Psychol. Stud. 6(4), abstract) and flexible strategy shifting (Bereczkei 2015, Brain Cogn. 99; Bereczkei 2017, Machiavellianism, ch. "Flexibility"). Mapping to this facet and to search laterality/depth, and the sizes, are design choices.` Drop the bare "2014/2017". The spec's "Bereczkei 2015" competition row should be tagged unconfirmed.

---

## Q6. Does mood bias the appraisal of new events?

**Answer.** Yes, direction only: mood-congruent judgement is a published model with several findings behind it, and one experience-sampling study shows it for appraisals specifically. None of the sources says where in a pipeline mood must act, so "one place only" is a design rule the literature does not contradict.

| Citation | DOI / PMID | Seen | Supporting quote |
|---|---|---|---|
| Schwarz & Clore (1983). *JPSP* 45(3), 513–523 | 10.1037/0022-3514.45.3.513 | bib, plus a one-sentence French summary in OpenAlex; the English abstract was withheld by Semantic Scholar and absent from Crossref | Summary seen (French; my translation): the authors ask whether the mood a person is in when asked to judge their life satisfaction influences those judgements. The misattribution result is **not confirmed** from this record |
| Clore & Huntsinger (2007). *Trends Cogn. Sci.* 11(9), 393–399 (review of affect-as-information) | 10.1016/j.tics.2007.08.005; PMID 17698405 | abs | "affect serves as information about the value of whatever comes to mind… Tests of the hypothesis find that affective influences can be made to disappear by changing the source to which the affect is attributed." |
| Forgas (1995). *Psychol. Bull.* 117(1), 39–66 | 10.1037/0033-2909.117.1.39 | abs | "judgments requiring heuristic or substantive processing are more likely to be infused by affect than are direct access or motivated judgments" |
| Bower (1981). *Am. Psychol.* 36(2), 129–148 | 10.1037/0003-066X.36.2.129 | abs | "emotion powerfully influenced such cognitive processes as free associations, imaginative fantasies, social perceptions, and snap judgments about others' personalities (e.g., angry subjects generated angry associates, told hostile stories, and were prone to find fault with others)" |
| Mayer, Gaschke, Braverman & Evans (1992). *JPSP* 63(1), 119–132 | 10.1037/0022-3514.63.1.119 | abs | "attributes will be judged more characteristic, and events more likely, under conditions of mood congruence" (three studies, N = 202, 1,065, 524) |
| Johnson & Tversky (1983). *JPSP* 45(1), 20–31 | 10.1037/0022-3514.45.1.20 | abs | "affect induced by a brief newspaper report of a tragic event produced a pervasive increase in subjects' estimates of the frequency of many risks… independent of the similarity between the report and the estimated risk" |
| Lerner & Keltner (2001). *JPSP* 81(1), 146–159 | 10.1037/0022-3514.81.1.146 | abs | "fearful people expressed pessimistic risk estimates and risk-averse choices, angry people expressed optimistic risk estimates and risk-seeking choices… Appraisals of certainty and control moderated and (in the case of control) mediated the emotion effects" |
| Kuppens, Champagne & Tuerlinckx (2012). *Front. Psychol.* 3, 380 | 10.3389/fpsyg.2012.00380 | abs | "the same appraisals that were associated with a change in pleasure-displeasure (motivational congruency, other-agency, coping potential, and future expectancy), changed themselves as a function of pleasure-displeasure… arousal, which itself is followed by changes in the future appraised relevance of events" |
| Neumann, Seibt & Strack (2001). *Cogn. Emot.* 15(6), 725–747 | 10.1080/02699930143000266 | abs | "pre-existing mood increases the intensity of affectively congruent emotions while dampening the intensity of incongruent emotions independent of attributional knowledge… the feeling and knowledge component are partly independent bases of emotional responses" |

**Implication for the code.**

- Mood acting on appraisal of a new event, in the congruent direction: **published model** (Forgas 1995; Bower 1981; affect-as-information via Clore & Huntsinger 2007) and **published finding (direction only)** for appraisal dimensions (Kuppens et al. 2012: pleasure → conduciveness-type appraisals, other-agency, coping potential; arousal → relevance).
- Valence alone is not the whole published picture. Lerner & Keltner 2001: fear and anger, both negative, move risk judgement in opposite directions through certainty and control appraisals. A mechanical rule driven by pleasure and arousal only (as in the unwired `MoodCongruentGoalAppraisal`: arousal lowers the fear threshold, pleasure raises it) is a **design choice**; the nearest support is Kuppens 2012 for arousal → relevance.
- **One place only.** No source addresses it. Two findings bear on it:
  - Neumann et al. 2001 separates two routes: mood changes the intensity of the felt response, and (separately) the judgement. That is an argument that mood on the appraisal judgement and mood on reaction intensity are different processes, not the same one counted twice. It does not license two routes into the same appraisal value.
  - Forgas 1995 and Clore & Huntsinger 2007: infusion is conditional (processing strategy; it disappears when the mood is attributed to its source). An unconditional mood term is stronger than the model.
- So keeping mood on appraisal in a single place (the appraisal prompt's mood line), with `MoodCongruentGoalAppraisal` left unwired, is consistent with the literature seen. The decision itself is a **design choice (no source)**.
- Kuppens 2012 also bears on rationale §9b A2: appraisals worsening as mood falls across repeated insults is the published congruence loop, so the neutral profile's worsening conduciveness is expected in direction.

---

## Not confirmed (summary)

- Any effect size for a trait on habituation rate.
- Direction of the extraversion–electrodermal habituation relation in O'Gorman 1977 (abstract does not state it).
- Schwarz & Clore 1983: English abstract and the misattribution finding.
- Lazarus & Folkman 1984: no text seen.
- Gross & Levenson 1997: whether sadness experience changed (abstract names only amusement).
- Webb et al. 2012: the experiential effect of expressive suppression alone.
- Bereczkei & Czibor 2014 and Bereczkei 2018: abstracts; "competition = primary trigger" (Bereczkei 2015).
- Bronstein et al. 2019 abstract (not returned this session), Akkuş Çutuk 2020, Fischer 2026, Davis & Nolen-Hoeksema 2000, Chamberlain 2006, Ozdemir 2025: not re-fetched; statuses are the earlier audits'.
- Any source for: Attention Seeking → arousal; Perseveration → habituation or belief resistance; Anxiousness → habit arousal onset; the channel-modulation terms; the novelty-threshold map; the belief-resistance clamp; a provocation-specific habituation rate; where in a pipeline mood should act.
- Searches that returned nothing: PID-5 facets with the Emotion Regulation Questionnaire; Big Five with diversive/specific or deprivation curiosity; a meta-analysis of trait impulsivity and working-memory capacity; Kalokerinos et al. on suppression of positive emotion.
