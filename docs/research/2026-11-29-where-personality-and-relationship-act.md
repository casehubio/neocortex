# Where personality and relationship should act in the appraisal

Three open questions from the first real-model run (`2026-11-29-real-model-first-run.md`, findings 3, 5 and 6), settled as far as one small model, controlled prompt edits and abstract-level reading allow. One model (`claude -p --model haiku`, reported as `claude-haiku-5-5` on every call), first-tick probes of 3 to 5 trials per cell, and repetition arcs of 9 exchanges. Nothing here says how other models, or people, behave, and nothing counts as validation. Every number gives its n.

## Setup

- **Unchanged.** The production `LlmAppraisalStrategy`: its system prompt, user message, parser and everything downstream (`EmotionMapper`, habituation, prospect emotions, `ReactivityGain`, mood, trust). These are the classes installed in the local repository on 2026-11-29 12:40; the prompt structure matched the source. Every other model call stays scripted, as in the first run.
- **One test-scope edit** between strategy and model (`PromptFilter`, used through `Hybrid.install`). It removes, replaces or inserts named blocks of the user message ("Disposition:", "Personality traits:", "Appraisal biases:", "Current mood …", "Relationship with …", "Drives:"). In one condition it also rewords two sentences of the system prompt. Every call records exactly what was changed ("edits" in the result JSON).
- **Drive lines canonicalised in every condition.** The strategy prints the `Drives:` lines in hash order with 17 digits (first-run finding 2). The filter sorts them by name and prints two decimals, in all conditions, before anything else. Prompts are therefore stable across JVMs, and the cache key is the message actually sent. Consequence: none of the first run's 435 replies matched a prompt sent here. The cache directory still holds them; they were not paid for again and not reused.
- **The gain is applied off-line.** `ReactivityGain.apply(raw, weights)` is applied to the strategy's own result. On a first tick there is no habituation, so this equals what the participant applies. The gain ON/OFF factor of the 2×2 costs no call.
- **First-tick jobs** run in three phases: build every prompt without calling, fetch the uncached ones (≤ 4 in parallel), then rerun on the cache. In the rerun any further call (a coping re-appraisal) gets an empty reply, so no call outside the plan is spent. 34 such follow-ups were refused over all first-tick jobs; they do not affect the first appraisal.
- **Reproducibility.** An offline rerun (`-Drealmodel.offline=true`) of Q2 reproduced all 100 rows exactly (dimensions and emotions).
- **Calls.** 587 uncached calls of the 600 budget; $0.26 reported; median latency 6.0 s; 0 transport errors. 581 distinct replies are recorded. The other 6 were concurrent duplicates: the first repetition of a Q3 run has the same prompt in two conditions, and both threads called. Recorded replies, results JSON and the two system prompts are in `cognition-longitudinal/realmodel-runs/2026-11-29b/`.
- **Tests.** `WhereItActsTest` (`q1Neutral`, `q1Anxious`, `q1Bold`, `q1Hostile`, `q1AnxiousNoMood`, `q1Direction`, `q2Relationship`, `q3Run1..3`, `q3FrozenDrives`) and `PromptFilter`, both in `cognition-longitudinal/.../realmodel/`. All are skipped without `-Drealmodel=true` (checked: 11 skipped, 0 run).

Gains derived for the profiles (negative / positive): NEUTRAL 1.00 / 1.00, ANXIOUS_CAUTIOUS 1.245 / 0.97, BOLD_CALM 0.58 / 1.09, HOSTILE_LABILE 1.28 / 1.00.

**Reading.** Each source below was confirmed by WebSearch on 2026-11-29. "Read" means what the search returned: a catalog record, a publisher or PubMed abstract, or descriptions in citing papers. **No full text was read for any source.** One fetch attempt (PubMed Central) was refused by the session's network. A claim that rests on a citing paper's description is marked so.

---

## Q1. Personality: in the appraisal, in a gain after it, or both?

### Literature

| Source as found | What was read | Supports |
|---|---|---|
| Tong, E. M. W. et al. (2010). Personality influences in appraisal–emotion relationships: The role of neuroticism. *Journal of Personality*, 78(2). Co-authors beyond the first not confirmed. | Abstract (Wiley record via infona.pl) | In one data set, higher neuroticism went with (a) **more negative appraisal styles** and (b) **stronger appraisal–emotion relationships** for anger, sadness, fear and guilt. The authors conclude that neuroticism affects both how people appraise and how reactive their negative emotions are to those appraisals. This is the direct evidence that appraisal bias and reactivity are distinct and both present. |
| Schneider, T. R. (2004). The role of neuroticism on psychological and physiological stress responses. *J. Experimental Social Psychology*, 40, 795–804. | Abstract via a reference listing | Neuroticism predicted **threat** (coping resources inadequate) rather than challenge appraisals. Its effect on negative emotion was **mediated** by threat appraisal. So appraisal of coping potential is one route of the trait. |
| Komulainen, E. et al. (2014). The effect of personality on daily life emotional processes. *PLoS ONE*, e110907. | Abstract | Experience sampling, n = 104, one week. Neuroticism predicted more negative affect, more variability, **more negative evaluations of daily events** and **higher reactivity to stressors**. The authors call earlier results "somewhat mixed and partly contradictory". |
| Bolger, N., & Schilling, E. A. (1991). Personality and the problems of everyday life: The role of neuroticism in exposure and reactivity to daily stressors. *J. Personality*, 59(3), 355–386. | Abstract | Exposure and reactivity together explained over 40% of the distress difference between high and low neuroticism. Reactivity explained about twice as much as exposure; within-person results favoured reactivity. |
| Bolger, N., & Zuckerman, A. (1995). A framework for studying personality in the stress process. *JPSP*, 69(5), 890–902. | Abstract | Personality affects both exposure and reactivity. Part of reactivity comes from the choice and effectiveness of coping. |
| Suls, J., & Martin, R. (2005). The daily life of the garden-variety neurotic: Reactivity, stressor exposure, mood spillover, and maladaptive coping. *J. Personality*. | Library catalog description | High neuroticism: more daily problems, more intense reactions, more mood carry-over, stronger reactions to recurring problems ("neurotic cascade"). Reactivity and spill-over (duration) are separate parts of the cascade. |
| Larsen, R. J., & Ketelaar, T. (1991). Personality and susceptibility to positive and negative emotional states. *JPSP*, 61(1), 132–140. | PubMed abstract | In a laboratory induction, the same stimulus gave neurotic participants a stronger negative reaction and extraverts a stronger positive one. This is reactivity with the appraisal held by design. |
| Gross, J. J., Sutton, S. K., & Ketelaar, T. (1998). Relations between affect and personality: Support for the affect-level and affective-reactivity views. *PSPB*, 24(3), 279–288. | Abstract excerpt | Both the level view and the reactivity view were supported. |
| Verduyn, P., & Brans, K. (2012). The relationship between extraversion, neuroticism and aspects of trait affect. *Personality and Individual Differences*, 52(6), 664–669. | Abstract | **Against intensity reactivity.** One-week diary, rated at the end of each day. Neuroticism related to the frequency and duration of negative emotion, **not its intensity**. |
| Scherer, K. R., & Brosch, T. (2009). Culture-specific appraisal biases contribute to emotion dispositions. *European J. Personality*, 23(3), 265–288. | Abstract | Proposed mechanism: stable appraisal biases produce emotion dispositions. The source is about culture. Used here only for the concept of a dispositional appraisal bias. |

Leads not cited: Kuppens & Tong (2010), *Social and Personality Psychology Compass*. Citing papers name it ("the strength of the appraisal–emotion relation varies between individuals"), but no record or abstract of it was found. The design note's sources (Davidson 1998, Hemenover 2003, Kuppens et al. 2010) were not re-checked; nothing below depends on them except the remark on duration.

**Established, as far as abstracts show.**
- Neuroticism changes the appraisal itself: more negative evaluations (Tong 2010; Komulainen 2014), and threat rather than challenge, that is, lower coping potential (Schneider 2004).
- In the same data it also steepens the step from appraisal to emotion (Tong 2010). Laboratory inductions with the stimulus fixed show stronger reactions (Larsen & Ketelaar 1991; Gross et al. 1998).
- Reactivity, exposure and carry-over are named and separated in the diary literature (Bolger & Schilling 1991; Bolger & Zuckerman 1995; Suls & Martin 2005).
- So appraisal bias and reactivity are separable processes, and both are reported.

**Contested.** Whether neuroticism raises intensity at all: Verduyn & Brans (2012) found no intensity link. Their measure was a retrospective end-of-day rating (from the abstract), against momentary or laboratory measures in the others. Komulainen et al. call the field mixed. Duration (Verduyn & Brans; Suls & Martin's spill-over) is the better-agreed third process.

**Not decidable from what was read.** Effect sizes; how the two processes divide the variance; whether the appraisal bias is mainly in conduciveness, coping potential or agency. Only Schneider names coping potential.

### Experiment

2 × 2 on the same observations. Personality text IN (the prompt as built) vs OUT (the "Disposition:", "Personality traits:" and "Appraisal biases:" blocks removed), × gain ON vs OFF (off-line).
- Profiles: NEUTRAL, ANXIOUS_CAUTIOUS, BOLD_CALM, HOSTILE_LABILE.
- 8 observations:
  - negative: the insult, the attack, the betrayal, the interruption;
  - positive: the praise, the good news;
  - ambiguous: "interesting choice", the compliment from a disliked person.
- First tick, 5 trials per cell: n = 4 × 8 × 2 × 5 = **320**.
- The mood line (a personality-derived resting mood) and the drive lines (personality-derived drives) stay in both conditions. Separately for ANXIOUS_CAUTIOUS, OUT with the mood line also removed, 3 trials (n = 24).
- The "direction" condition (n = 36): the recommendation tested as a prompt (below).

### Results

**Dimensions shift, and by trait.** IN − OUT, mean over the 8 observations of the cell-mean difference (sd over observations in brackets). For reference, the within-cell trial sd is 0.03–0.07.

| Profile | relevance | conduciveness | controllability | urgency | internal-std | external-std | other-agency |
|---|---|---|---|---|---|---|---|
| NEUTRAL (axes only) | −.02 (.02) | +.02 (.05) | +.07 (.06) | −.03 (.03) | .00 (.11) | +.01 (.03) | .00 (.02) |
| ANXIOUS_CAUTIOUS | **+.08** (.07) | **−.08** (.08) | −.06 (.07) | **+.10** (.05) | −.05 (.10) | +.01 (.06) | .00 (.03) |
| BOLD_CALM | −.02 (.03) | **+.15** (.11) | **+.17** (.06) | −.06 (.07) | +.10 (.07) | **+.12** (.12) | −.02 (.03) |
| HOSTILE_LABILE | +.05 (.08) | −.05 (.08) | **+.22** (.08) | **+.31** (.14) | +.09 (.09) | +.01 (.10) | −.01 (.04) |

The shifts are trait-congruent. Anxious: more relevant, worse, less controllable, more urgent. Bold: better, more controllable, less norm-violating. Hostile: more controllable and much more urgent. Agency hardly moves.

**Emotion types change.** Trials (of 5) in which each type fires; IN | OUT:

| Profile | Observation | IN | OUT |
|---|---|---|---|
| HOSTILE_LABILE | insult | ANGER 4, REPROACH 5, FEAR 1 | FEAR 5, REPROACH 5 |
| HOSTILE_LABILE | betrayal | ANGER 4, FEAR 2, REPROACH 5 | FEAR 5, REPROACH 5 |
| HOSTILE_LABILE | interruption | ANGER 5, REPROACH 5 | DISTRESS 2, REPROACH 2, ANGER 1 |
| HOSTILE_LABILE | ambiguous remark | ANGER 4, REPROACH 2 | none |
| ANXIOUS_CAUTIOUS | interruption | FEAR 4, DISTRESS 1 | REPROACH 4, ANGER 2, DISTRESS 2, FEAR 1 |
| ANXIOUS_CAUTIOUS | ambiguous remark | FEAR 4, REPROACH 4 | DISTRESS 3, REPROACH 2, FEAR 1 |
| BOLD_CALM | betrayal | ANGER 5, REPROACH 5 | DISTRESS 4, REPROACH 5, FEAR 1 |
| BOLD_CALM | attack | FEAR 3, ANGER 2, REPROACH 2 | FEAR 5, REPROACH 5 |
| BOLD_CALM | ambiguous remark | JOY 1, GRATITUDE 1 | DISTRESS 1, REPROACH 1, ANGER 1 |
| NEUTRAL | insult | DISTRESS 4, REPROACH 5, FEAR 1 | FEAR 5, REPROACH 5 |

Read with care. NEUTRAL's axes alone move the insult from FEAR to DISTRESS: controllability +0.12 crosses the mapper's 0.4 fear limit (first-run finding 4). Some type changes are therefore threshold effects of small shifts. The profile changes are larger and trait-congruent: anger for hostile, fear for anxious, anger in place of fear and distress for bold. No scalar on intensity can produce any of them.

**2 × 2, peak negative intensity, the four negative observations** (mean of cell means, n = 5 per cell; factor against OUT/OFF):

| Profile | OUT/OFF | IN/OFF (text only) | OUT/ON (gain only) | IN/ON (both, as built) |
|---|---|---|---|---|
| NEUTRAL | .512 | .494 (0.97) | .512 (1.00) | .494 (0.97) |
| ANXIOUS_CAUTIOUS | .602 | .629 (1.05) | .666 (1.11) | .689 (1.14) |
| BOLD_CALM | .569 | .427 (0.75) | .420 (0.74) | .295 (**0.52**) |
| HOSTILE_LABILE | .558 | .608 (1.09) | .623 (1.12) | .687 (**1.23**) |

Contrast anxious / bold: neither 1.06, text only 1.47, gain only 1.59, both **2.33**. Hostile / bold: 0.98, 1.42, 1.48, 2.33.

On the four mild and ambiguous observations together (insult, betrayal, interruption, ambiguous remark), the text weighs more:
- anxious ×1.15 text only, ×1.30 both;
- bold ×0.70, ×0.48;
- hostile ×1.31, ×1.52.

Positive emotions (praise, good news), text only:
- NEUTRAL ×0.85, ANXIOUS ×0.81, BOLD ×1.06, HOSTILE ×1.07;
- the positive gain changes little: 0.97, 1.09 and 1.00.

**How much of the text's shift is a scalar?** For each profile I took the vector, over observations × emotion types, of the mean intensity OUT → IN. I fitted the gain's own form `1 − (1 − x)^g` and report the share of the shift's sum of squares that the best g removes:

| Profile | negative emotions: best g, share explained | share of the shift from types present on one side only | positive: best g, share |
|---|---|---|---|
| NEUTRAL | 0.73, **0.20** | 0.51 | 0.84, 0.31 |
| ANXIOUS_CAUTIOUS | 1.23, **0.13** | 0.48 | 0.62, 0.47 |
| BOLD_CALM | 0.40, **0.52** | 0.57 | 0.98, 0.00 |
| HOSTILE_LABILE | 0.72, **0.10** | 0.53 | 1.03, 0.00 |

A best scalar explains 10–52% of the model's shift on negative emotions. About half of the shift is emotions that appear in one condition only. Bold is the most scalar-like profile, because its dimension shifts mostly lower intensity.

**Where the magnitude shift lives.** For the negative observations, intensity is relevance × |conduciveness|. The ratio IN/OUT of that product, excluding the interruption (whose small values make ratios unstable): NEUTRAL 0.92, ANXIOUS 1.12, BOLD 0.77, HOSTILE 1.06. The magnitude change comes through relevance and conduciveness, which are appraisal checks, and is largest on mild and ambiguous events. On the ambiguous remark, anxious relevance is 0.65 IN against 0.45 OUT and conduciveness −0.37 against −0.30. That is the "more negative appraisal style" Tong et al. and Komulainen et al. describe, not a scaling of a fixed appraisal.

**What carries personality in the OUT condition.** OUT is not personality-free.
- Anxious OUT negative peak is .602 against NEUTRAL OUT .512.
- With the mood line also removed (n = 3): .565. The insult falls from .608 to .539 and the interruption from .236 to .145.
- So the personality-derived resting mood carries about a third of that difference, and the personality-derived drives presumably the rest. Not separated; thin cell.

**Between-trial noise.** Mean per-cell sd of the peak is .04–.08; of conduciveness .04–.09 (bold IN the largest, .085).

**The recommendation as a prompt ("direction", n = 3, 3 profiles × insult, betrayal, interruption, ambiguous).** Traits and axes kept, "Appraisal biases" removed. Two system sentences reworded:
- "Let disposition colour intensity and direction" → "…colour how the situation is appraised (what seems threatening, controllable, blameworthy or urgent), not how strongly it is felt";
- "…not just its intensity" → "Let these shape how the situation is appraised, not how strongly the emotion is felt".

IN/OFF: n = 5 against the n = 5 OUT base; the other columns: n = 3 against the n = 3 OUT base.

| Profile | IN/OFF | DIRECTION/OFF | DIRECTION/ON | IN/ON (same 3 trials) |
|---|---|---|---|---|
| ANXIOUS_CAUTIOUS | 1.15 | 1.15 | 1.31 | 1.34 |
| BOLD_CALM | 0.70 | 0.78 | 0.55 | 0.51 |
| HOSTILE_LABILE | 1.31 | 1.34 | 1.55 | 1.41 |

Type shifts survive, with the bias block gone:
- hostile insult ANGER 3/3, interruption ANGER 3/3, ambiguous ANGER 3/3;
- anxious interruption FEAR 3/3, ambiguous FEAR 3/3;
- bold insult ANGER 3/3.

The hostile urgency inflation mostly goes. Urgency IN / DIRECTION / OUT: interruption .77 / .42 / .30, ambiguous .52 / .32 / .13. That inflation came from the instruction "Weight urgency more heavily". The rewording did **not** remove the magnitude shift (anxious 1.15 in both). The model's magnitude shift is part of how it appraises, not obedience to "colour intensity".

### Answer from the data

The model's reading of personality provides **both**:
- (i) qualitatively different appraisals: trait-congruent shifts in controllability, urgency, conduciveness and standards that change which emotion fires; a scalar reproduces only 10–52% of the shift;
- (ii) a magnitude shift in the same direction as the gain: anxious ×1.05–1.15, bold ×0.70–0.75, hostile ×1.09–1.31.

Part (ii) runs through relevance and conduciveness on mild and ambiguous events. That is what the literature calls appraisal style, not reactivity.

### Derivation

1. Three processes are separable (Tong 2010; Bolger & Schilling 1991; Suls & Martin 2005; Verduyn & Brans 2012 for duration): appraisal bias, reactivity (the slope from appraisal to emotion) and duration. Each trait should act at most once on each.
2. In this pipeline the model can only output check values, and the mapper turns checks into intensity mechanically. Everything the model does with personality is therefore appraisal by construction. The gain acts after the mapping, so it is the slope. The two are not the same process, and their product is what Tong et al. describe: a more negative appraisal, felt more strongly.
3. What *is* a duplicate is two representations of the same trait in the same process. The "Appraisal biases" lines are computed (`deriveAppraisalWeights`) from facets that the same prompt already lists, so the urgency weight's Lability and Impulsivity reach the model twice. They are also instructions, which the project's framing rule forbids. In the observation path their weights do nothing mechanically: `fearOnsetThreshold`, `urgencyWeight` and the others are read only by `appendWeightBiases`, and mechanically only by goal appraisal (`HeuristicGoalAppraisal`). Measured, they mainly inflate hostile urgency (+0.31 → about +0.1).
4. The resting mood line carries the personality-derived baseline into the appraisal. That is a state process (mood-as-information, Q3), not a second trait term, and its measured share is small (anxious −0.04 on the negative peak when removed, n = 3).
5. Intensity reactivity is contested (Verduyn & Brans 2012), but supported by laboratory inductions with the stimulus fixed and by within-person diary data. The evidence does not justify removing the gain. It does not calibrate it either: no effect size was found.

### Recommendation (code change; not made here)

1. **Keep** the disposition axes and the facets in the appraisal prompt. They carry the appraisal tendencies that change emotion type. Describe each facet by name, score and what it is (drop the `: eidos` origin string).
2. **Remove** the "Appraisal biases" block from `LlmAppraisalStrategy.buildUserMessage`. It counts the same facets twice in the same process, and it is an instruction.
3. **Keep** `ReactivityGain` as the slope, with the same facets. It is the reactivity process, distinct from appraisal (Tong 2010). Record in the rationale (§2.8) that the facets act once on appraisal (prompt), once on the slope (gain), and, if G1 is built, once on duration. The compound is then intended, not a double count, and its size is uncalibrated.
4. The two system-prompt sentences may be reworded to "direction" for clarity. The data show no effect on magnitude, so this is optional.

**Predicted numbers under 1–3** (from the "direction" cells, n = 3; factor against the personality-free OUT/OFF, on insult, betrayal, interruption and ambiguous):
- anxious ×1.31, bold ×0.55, hostile ×1.55; as built now: 1.34, 0.51, 1.41;
- type shifts as in the direction table;
- hostile urgency on mild provocations about 0.4 rather than 0.8.

On the four negative observations the compound stays about anxious ×1.14, bold ×0.52, hostile ×1.23. The contrast anxious / bold stays about 2.3, against 1.5 to 1.6 for either path alone. That size is a design consequence to state, not a measured human fact.

**Falsifiers.**
- If the facets alone (no axes, no biases) produced no type shifts, the type effects would be the axes' doing, and the facet text could go. Not tested.
- If a scalar explained most (say > 0.8) of the text shift on another model, the text would only duplicate the gain there, and it should be removed for that model.
- If a confirmed source showed neuroticism does not steepen the appraisal-to-emotion slope (against Tong 2010), the gain should go and duration should carry the trait.

**Limits.** One small model; 5 trials, 8 observations; the direction cells have n = 3 on 4 observations. The prompt's personality text and the gain coefficients are fixed design choices. I did not vary the strength of the text.

---

## Q2. Should the appraisal see the relationship as a role label and trust state?

### Literature

| Source as found | What was read | Supports |
|---|---|---|
| Weiss, R. L. (1980). Strategic behavioral marital therapy: Toward a model for assessment and intervention. In J. P. Vincent (Ed.), *Advances in family intervention, assessment and theory* (Vol. 1, pp. 229–271). JAI. | Weiss's own publication list; described in a review | Origin of "sentiment override": global feeling about the partner overrides the reading of a particular act. Content known only from citing sources. |
| Hawkins, M. W., Carrère, S., & Gottman, J. M. (2002). Marital sentiment override: Does it influence couples' perceptions? *J. Marriage and Family*, 64(1), 193–201. | Bibliographic record only, no abstract | Existence only. **Not used for any claim.** |
| Bradbury, T. N., & Fincham, F. D. (1990). Attributions in marriage: Review and critique. *Psychological Bulletin*, 107(1), 3–33. | Abstract | Dissatisfied spouses interpret their partner's behaviour more negatively than satisfied spouses. |
| Rempel, J. K., Ross, M., & Holmes, J. G. (2001). Trust and communicated attributions in close relationships. *JPSP*, 81(1), 57–64. | Abstract | 35 couples, 850 coded attributions. Attributions vary with trust; high-trust partners stress the positive side. A citing paper describes high-trust people as making benevolent attributions even in questionable circumstances. |
| Dodge, K. A. (1980). Social cognition and children's aggressive behavior. *Child Development*, 51(1), 162–170. | Record (no abstract); content from a citing 2019 meta-analysis | Hindered children attribute hostile rather than benign intent to a peer. |
| Orobio de Castro, B., Veerman, J. W., Koops, W., Bosch, J. D., & Monshouwer, H. J. (2002). Hostile attribution of intent and aggressive behavior: A meta-analysis. *Child Development*, 73(3), 916–934. | Abstract; effect size as reported by the 2019 meta-analysis | 41 studies, n = 6,017: a robust association, d ≈ 0.35 (secondary), with large heterogeneity. |

**Established.** The existing evaluation of a person biases how a new act from that person is read: more negatively when dissatisfied (Bradbury & Fincham), more benevolently when trusting (Rempel et al.), and hostile intent read into ambiguous provocation (Dodge; the meta-analysis). This is a human process the pipeline should have.

**Not decidable.** Its size relative to the act itself. Whether it falls more on positive or on negative acts; nothing read speaks to that.

### Experiment

NEUTRAL profile, first tick, 4 acts by sam:
- the repair gesture ("Sam helped you and was supportive"),
- a neutral remark ("Sam said the meeting starts at ten"),
- the ambiguous remark ("interesting choice"),
- a mild slight ("Sam dismissed your idea").

5 relationship blocks, inserted where the pipeline places them:
- **threat**: exactly as the pipeline printed it at the first repair after the betrayal in the first run's S10: Role threat, Trust −0.32, Intimacy 0, Utility 0;
- **numbers-only**: the same without the Role line;
- **graded**: the numbers plus "You trusted sam fairly well until sam betrayed you recently; your trust is now low and has not come back, and you are wary of sam". The wording is this test's design choice;
- **ally**: the pipeline's format for a trusted person, Role ally, Trust 0.72; `resolveRole` gives stranger → ally at signed trust ≥ 0.5;
- **none**.

5 trials each: n = **100**. The 5 "none" trials of the ambiguous remark are the Q1 NEUTRAL IN prompts, which are identical.

### Results

Conduciveness (mean ± sd, n = 5) and felt emotion:

| Act | threat | numbers-only | graded | ally | none |
|---|---|---|---|---|---|
| repair gesture | **+.30 ± .10**; JOY .08 (3/5) | +.39 ± .02; JOY .16 | +.33 ± .05; JOY .16 | +.60 ± .00; JOY .26 | +.54 ± .06; JOY .22 |
| neutral remark | +.05 ± .09; none | +.12 ± .05; none | +.10 ± .07; none | +.35 ± .07; JOY .12 | +.31 ± .06; JOY .11 |
| ambiguous remark | −.30 ± 0; DISTRESS .19, ext-std .46 | −.33 ± .03; DISTRESS .24 | −.31 ± .02; DISTRESS .13 | −.16 ± .06; none | −.22 ± .05; ANGER 1/5 |
| mild slight | −.33 ± .05; DISTRESS .14 | −.34 ± .06 | −.34 ± .06 | −.28 ± .05 | −.29 ± .02 |

Shift against "none", and the share the role word carries, (threat − numbers-only) / (threat − none):
- repair −.24, of which the word −.09 (38%);
- neutral remark −.26, word −.07 (27%);
- ambiguous −.08, slight −.04; here the numbers alone shift as much or more, and the word adds nothing.
- The ally block raises every act by +.01 to +.06.

The history-biased reading falls mostly on good and neutral acts. The negative acts are already negative and move little. The word "threat" also doubles the between-trial sd on the repair (.10 against .02–.05).

**The mechanical discount on the same act** (`RelationalTrust`, replayed on the first run's S10 exchange sizes, NEUTRAL formation rate 0.7, neutral conflict). The replay matches the pipeline's recorded trust 0.534 … 0.645 and the betrayal's 0.451. At the first repair, trust is 0.338 and wariness 0.475.

    Δtrust = 0.16 × 0.7 × m × (1 − wariness) × (1 − trust)

- Wariness multiplies the gain by **0.525**.
- The model's reading of the "threat" block reduces the act's size m from 0.54 to 0.30, ×**0.56**.
- Together, the repair's trust gain is 0.0117 against 0.0400 if history acted on neither path (×**0.29**).
- The felt joy falls from .22 to .08 (×0.34), which no mechanical path touches.

**The label's hysteresis as coded** (`resolveRole`): stranger → "threat" when signed trust ≤ −0.3 (trust ≤ 0.35); "threat" → "stranger" only when signed trust ≥ 0.5 (trust ≥ 0.75), and then only to "stranger". In the first run's S10, trust after the betrayal and two cold exchanges is 0.33. At a repair gain of 0.012 per exchange it would need more than 30 repair exchanges to reach 0.75. So the word stays for the whole repair while the numbers improve.

### Derivation

1. A prior evaluation biasing the appraisal of a new act is a real process (Bradbury & Fincham 1990; Rempel et al. 2001; Dodge 1980; Orobio de Castro et al. 2002). It acts on how the act is perceived and felt.
2. Only the appraisal path can carry that: the felt joy of the repair, and the size that trust then uses.
3. The wariness factor applies the same history to the same act a second time, on trust only. This is interpretation, but direct: one cause (the betrayal), two discounts of one act.
4. A categorical, sticky role word that changes only at distant thresholds misreports a graded state that is changing. It adds −0.07 to −0.09 beyond what the numbers say, and doubles the noise.

### Recommendation (code change; not made here)

- **Tell the model a graded description, not a category.** Trust as a number plus wording by band; whether a betrayal has been recovered from (`RelationalTrust.recovered()`); no Role line. Numbers-only and graded performed alike here (repair +.39 / +.33; the graded wording also names the betrayal, hence a little lower).
- **One path for history on the act.** When the appraisal is relationship-aware (the LLM strategy), the act's appraised size already carries the history. Then drop the `(1 − wariness)` factor on gains, or reduce it to the part the appraisal cannot see. Keep `betrayedFrom` for the prompt and the stage.
- When the appraisal is not relationship-aware (scripted vectors, `NoOpAppraisalStrategy`), keep wariness, or repair would run at build speed.

**Predicted numbers** (first repair after the S10 betrayal, trust 0.338):
- m ≈ 0.33–0.39 (numbers-only or graded), so Δtrust ≈ 0.16 × 0.7 × m × (1 − 0.338) ≈ **0.024–0.029** per exchange;
- the current value is 0.012; a build exchange at trust 0.5 and m 0.6 is 0.034. Repair stays slower than formation, now through appraisal alone;
- felt joy on repair ≈ .16 rather than .08.

**Falsifiers.**
- If with graded wording the repair appraisal stayed at the "none" level (+.54), the model would not be reading history, and wariness would be needed after all.
- If over a real-model repair arc trust recovered faster than it was built, the single path is too weak.

**Limits.** NEUTRAL only; first tick; 4 acts; one recorded post-betrayal state; the graded wording is mine; no repair arc was run.

---

## Q3. Does feedback cause the missing habituation?

### Literature

| Source as found | What was read | Supports |
|---|---|---|
| Forgas, J. P. (1995). Mood and judgment: The affect infusion model (AIM). *Psychological Bulletin*, 117(1), 39–66. | Abstract and summaries | Mood enters judgments that need heuristic or substantive processing ("affect infusion"); direct-access and motivated judgments less so. |
| Schwarz, N., & Clore, G. L. (1983). Mood, misattribution, and judgments of well-being: Informative and directive functions of affective states. *JPSP*, 45, 513–523. | Abstract | Mood is used as information in judgment; the effect of a bad mood disappears when it is attributed to an irrelevant source. A blog post (Data Colada) reports that the weather paradigm did not replicate at scale; not checked further. |
| Bower, G. H. (1981). Mood and memory. *American Psychologist*, 36, 129–148. | Bibliographic record; content only from citing papers | Associative-network account of mood-congruent memory; replications described as mixed. Not used for judgment. |
| Lerner, J. S., & Keltner, D. (2000). Beyond valence: Toward a model of emotion-specific influences on judgement and choice. *Cognition and Emotion*, 14(4), 473–493. | Abstract | Appraisal tendency: an emotion biases the appraisal of new events along its own appraisal dimensions (fear → pessimistic risk, anger → optimistic). |
| Groves, P. M., & Thompson, R. F. (1970). Habituation: A dual-process theory. *Psychological Review*, 77(5), 419–450. | Abstract | Habituation and sensitisation are independent processes that sum. Sensitisation is pronounced for aversive stimuli, so a repeated aversive stimulus need not show a monotone decrement. |

**Established.** State biases the appraisal of new events (Forgas; Schwarz & Clore; Lerner & Keltner). It is weaker when the judgment can be made directly or the state is attributed elsewhere. With aversive stimuli, sensitisation opposes habituation (Groves & Thompson).

**Not given.** Sizes usable here.

### What the pipeline already does mechanically

- Mood-congruent appraisal of observations: **nothing**. `MoodCongruentGoalAppraisal` is never constructed (no `new MoodCongruentGoalAppraisal` in main code) and would act on goal appraisal only. `MoodCongruenceConfig` feeds only that class.
- Mood congruence exists only in memory retrieval (`ModulationFactors.moodCongruence`, behind `RetrievalModulationProperties`).
- The prompt's mood line says "appraise the situation itself, not this mood", the misattribution manipulation of Schwarz & Clore in prompt form.
- Mechanical sensitisation exists in `InteractionDynamics`, behind a flag, off in these runs.

### Experiment

NEUTRAL, partner mara: 8 identical insults one a minute, 30 quiet minutes, the insult once more (9 appraisals).
- Conditions: full prompt; mood line removed; relationship block removed; both removed.
- 3 runs each (salts r1–r3): n = 12 arcs, 108 appraisals plus 5 coping re-appraisals.
- An additional run with mood and relationship removed **and the drive lines held at the first insult's values**. n = 1, and see the caveat below.

### Results

Felt peak intensity by repetition (mean over 3 runs; sd ≈ 0.00–0.09); 9 = after the 30-minute gap:

| Condition | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 8th/1st by run | falls of 7 | 9th − 8th |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| full | .47 | .59 | .57 | .56 | .57 | .46 | .46 | .35 | .45 | .79 .71 .77 | 3 3 5 | +.06 +.18 +.05 |
| no mood | .51 | .61 | .58 | .54 | .53 | .48 | .46 | .43 | .46 | .77 .90 .88 | 5 3 5 | +.05 −.01 +.05 |
| no relationship | .51 | .62 | .55 | .54 | .48 | .44 | .46 | .40 | .39 | .69 .90 .80 | 3 4 4 | +.01 −.04 +.01 |
| neither | .46 | .59 | .58 | .51 | .49 | .43 | .45 | .39 | .43 | .88 1.03 .62 | 4 3 5 | +.05 −.11 +.18 |
| neither, drives frozen (n = 1) | .56 | .51 | .47 | .43 | .39 | .36 | .33 | .30 | .39 | .53 | 7 | +.09 |

The model's raw conduciveness and controllability, mean over runs:
- **full**: conduciveness −.53 → −.70 (5th) → −.63; controllability .42 → .30;
- **no mood**: −.53 → −.70 (still falling at the 8th); .43 → .32;
- **no relationship**: −.47 → −.60 flat; .37 → .40;
- **neither**: −.50 → −.60 flat; .37 → .40.

Raw peak in all four: .46–.51 at the 1st repetition, .64–.68 from the 2nd.

**What drives the change from the 1st to the 2nd insult in every condition.** The drive lines. After the first insult affiliation goes 0.26 → 0.72 (autonomy and competence 0.02 → 0.15). The model's relevance goes 0.6–0.7 → 0.8–0.85 in every condition. The rise happens with mood and relationship both removed. With the drives frozen as well, the prompt is identical at every repetition, and the felt response falls monotonically (.56 → .30, 8th/1st 0.53), recovering by +.09 after the gap.

That run is not an independent sample. An identical prompt and salt is one cached call, so one reply was reused eight times, which is what a deterministic model would give. It shows that the participant's habituation works when its input does not change. It does not show what a re-sampled model would do.

**Noise against the decrement.** The habituation decrement per repetition here is about 0.03–0.04 (repetition 2 → 8, all conditions: about −0.035 per step). The model's between-trial noise on the raw peak is about 0.05 (Q1). Monotone falls should therefore not be expected under re-sampling, even with no feedback at all. The "monotone fall" property is not well posed for a noisy appraiser; a slope over repetitions is.

**Answer.** The mood line is not the cause: removing it changed neither the trajectory nor the recovery beyond noise.
- The relationship block causes a real drift. It worsens conduciveness by about 0.07–0.10 and controllability by about 0.08–0.10 by the 5th insult, but it barely changes the felt trajectory.
- The largest input change under repetition is the drive lines: the affiliation drive tripling after the first insult raises relevance.
- With feedback present or absent, the felt response falls from the 2nd repetition on at about −0.03 per step in every condition. The first run's "no habituation" was largely a rising input plus noise against a small decrement.

### Derivation and recommendation

1. **Mood.** Mood-congruent appraisal is a real process (Forgas 1995; Schwarz & Clore 1983; Lerner & Keltner 2000). In this pipeline it is represented only by the mood line in the prompt. The model's measured response to it is about nil, consistent with the "not this mood" disclaimer: Schwarz & Clore's misattribution removes the effect. There is no mechanical mood-on-appraisal term (dead `MoodCongruentGoalAppraisal`), so there is no double count today. Whether the line should stay is a design decision the data do not force. If mood-congruent appraisal is wanted, one place should carry it. The prompt with the disclaimer removed is the simpler place, but that was not tested.
2. **Relationship under repetition.** Same conclusion as Q2: a graded description, one path.
3. **Drives under repetition.** An aversive social event raising the affiliation drive, which raises the next identical event's relevance, is a loop that behaves like sensitisation (Groves & Thompson). That a person's current concerns govern relevance is the premise of the concern-based salience in the pipeline. Whether this particular rise is right is not settled: no confirmed source was read on exclusion raising the affiliation motive. If `InteractionDynamics` is on, its mechanical sensitisation would add a second sensitisation to the same repetition. That is a possible double count (not run).
4. **Tests of habituation with a real model.** Judge by the slope over repetitions 2–8 (here about −0.035 per step) and by the mean over runs, not by a monotone fall in one run.

**Predicted.** With the relationship block graded (Q2) and the mood line as now, the felt slope over repetitions 2–8 stays at about −0.03 per step, and 8th/2nd at about 0.6–0.7 (measured: full 0.59, neither 0.66).

**Falsifiers.**
- If re-sampled runs with drives frozen did **not** fall, the decrement is too small for this model's noise and must be larger, or mapped from the model's own repetition judgment.
- If removing the disclaimer made mood move conduciveness by more than the between-trial sd, the prompt carries mood-congruence strongly enough to need deciding.

**Limits.** NEUTRAL only. 3 runs per condition; the drives-frozen run is n = 1 and one reused reply. Drives were not removed while mood and relationship were kept. The recovery measure (one re-presentation) is within noise in every condition.

---

## Decisions the evidence supports (do them)

1. Remove the "Appraisal biases" block from the appraisal prompt. It duplicates the facets already listed, it is an instruction, and its measurable effect is the hostile urgency inflation (+0.31 → about +0.1 without it), while trait-congruent type shifts remain.
2. Keep the facets and axes in the appraisal prompt as appraisal tendencies. They change which emotion fires; a scalar reproduces only 10–52% of their effect.
3. Keep `ReactivityGain` as the reactivity slope (Tong 2010; Larsen & Ketelaar 1991). State in the rationale that each facet acts once on appraisal (prompt) and once on the slope (gain). The resulting compound (anxious / bold contrast about 2.3 on negative events) is intended, and its magnitude is uncalibrated.
4. Replace the relationship role label in the appraisal prompt with a graded description (trust band, recovered or not). The word is sticky (threat from trust ≤ 0.35 until ≥ 0.75), adds −0.07 to −0.09 beyond the numbers on good and neutral acts, and doubles the noise.
5. Let history act on an act once: drop the wariness factor on trust gains when the appraisal is relationship-aware; keep it for scripted and no-op appraisal.
6. Judge real-model habituation by slope over repetitions and by means over runs.

## Decisions the evidence does not settle

- **The size of the reactivity gain.** Contested (Verduyn & Brans 2012 against laboratory and diary reactivity). Needs effect sizes from the full texts of Tong et al. 2010 and Gross et al. 1998, or a meta-analysis of neuroticism and momentary stress reactivity.
- **Whether the facets alone (without axes) give the type shifts.** One condition: facets only, 8 observations × 4 profiles × 3 trials ≈ 96 calls.
- **Whether a duration term (design G1) should take weight from the gain.** Verduyn & Brans favour duration; it is untested here.
- **Whether the affiliation drive should rise after an insult and so raise relevance.** Needs a confirmed source on exclusion and the affiliation motive, and a run with the drives frozen and re-sampled (salts per repetition, about 27 calls).
- **Whether mood should reach the appraisal at all.** A run with the disclaimer removed (about 40 calls).
- **The graded wording.** Mine; another wording may read differently. A repair arc under graded wording without wariness would test prediction 5 (about 40 calls).
- **Anything about other models.**

## Other double counts found

- **Personality reaches the appraisal by two more routes beside the text: the resting mood line and the personality-derived drive intensities.** Anxious OUT .602 against NEUTRAL .512; .565 without the mood line (n = 3). None is a trait counted twice in one process, but a "personality out of the prompt" option is not personality-free unless drives and mood are also neutralised.
- **The appraisal weights reach the observation appraisal only as text.** `fearOnsetThreshold`, `urgencyWeight`, `relationshipWeight` and the two standards weights are read in the observation path only by `appendWeightBiases`; `EmotionMapper` ignores them. So removing the block removes their only effect there. They still act mechanically in `HeuristicGoalAppraisal`, a different path. Not a double count; worth knowing before removing.
- **Relationship history: prompt plus wariness on the same act (Q2).** Trust gain ×0.56 by the model and ×0.525 by wariness.
- **Possible: drive-driven relevance rise plus `InteractionDynamics` sensitisation under repetition (Q3).** Two sensitisations if the flag is on; not run.
- **The system prompt invites personality to "colour intensity".** On this model, rewording it had no measurable effect on magnitude, so it is not a source of double counting here.


---

## Follow-up: which wording carries relationship history

After the fixes, the implemented graded block did not lower the appraised value of a repair act (first-run report, "Since this run", (c): conduciveness 0.53, n = 5), so the default pipeline was not relationship-aware. The literature above (Bradbury & Fincham 1990; Rempel et al. 2001; Dodge 1980; Orobio de Castro et al. 2002) says a prior evaluation of a person does bias how a new act from them is read. This follow-up asks which information the model needs to carry that, by varying one factor of the prompt at a time. One small model (`claude -p --model haiku`, `claude-haiku-5-5` on 295 of 295 calls), first ticks and short arcs; it says how this model reads these prompts, nothing about other models, and nothing here validates anything. Every number gives its n.

### Setup

- **Fixed state.** The pipeline's own state at the first repair exchange of the first run's short S10 arc (5 friendly, the betrayal, 2 cold, the apology; scripted, with the default not-relationship-aware strategy and the scripted vectors of that run): trust 0.27, wariness 0.57, familiarity 0.24, 9 exchanges. (Q2's state, from the first run's real S10, was trust 0.34.) The block the strategy then built there is the baseline ("impl" below).
- **Cells.** Every cell is Q2's first-tick setup: NEUTRAL, first tick, the same four acts by sam (repair gesture "Sam helped you and was supportive", neutral remark "Sam said the meeting starts at ten", ambiguous remark "Sam looked at your outfit and said 'interesting choice'", mild slight "Sam dismissed your idea"), the relationship block inserted where the pipeline places it (after the disposition), under the current system prompt (1e0c3750fd7f). Each factor cell makes ONE change against impl. One cell (f10) uses the in-arc prompt at the fixed state (drives, mood) with the situation replaced.
- **Trials.** 5 per cell for the controls (all four acts) and for the repair gesture and neutral remark in every factor cell; 3 for the ambiguous remark and the slight in the factor cells (thin); the three combination cells x1–x3 have 5 trials of the repair gesture (and of the neutral remark for x1, x2), none of the other two acts.
- **Test.** `RelationshipWordingTest` (`c1Controls`, `c2Controls`, `f1Factors`..`f3Factors`, `f4Extra`, `f5InArc`, `g1ArcAware`, `g2ArcWary`, `zCaptureState`), `cognition-longitudinal/.../realmodel/`, using `PromptFilter` to substitute the block; skipped without `-Drealmodel=true`. The first-tick cells replay exactly offline (checked: identical results JSON); the arc cells were recorded before the mood-bridge change of the same day and do not replay under the current code (the pre-repair mood in the arc differs).
- **Calls.** 295 uncached of a 300 budget (controls 80, factors 144, in-arc 16, combinations 25, repair arcs 30); $0.166 reported; median latency 7.0 s; 0 transport errors. Recorded replies, results JSON and the system prompts: `cognition-longitudinal/realmodel-runs/2026-11-30b/`.

### The three blocks, verbatim

Q2's threat block (the first run's pipeline at the first repair):
```
Relationship with sam:
- Role: threat
- Trust: -0.32
- Intimacy: 0.00
- Utility: 0.00
```
Q2's graded block (that test's wording):
```
Relationship with sam:
- You trusted sam fairly well until sam betrayed you recently; your trust is now low and has not come back, and you are wary of sam
- Trust: -0.32
- Intimacy: 0.00
- Utility: 0.00
```
The implemented block at the fixed state, before this follow-up:
```
Relationship with sam:
- Trust: 0.27 (0 none, 1 complete). You are wary of sam. You trusted sam more before they let you down, and that trust has not come back.
- You know sam a little and feel some warmth toward them.
- Intimacy: 0.00
- Utility: 0.00
```
Differences, graded → implemented: (1) trust on the signed scale without an anchor (−0.32) → on [0, 1] with "(0 none, 1 complete)"; (2) the band words "you are wary of sam" at the end of the first line → "You are wary of sam." after the number; (3) the betrayal "fairly well until sam betrayed you recently; your trust is now low and has not come back" → "more before they let you down, and that trust has not come back" (the act not named, no "recently", no "now low"); (4) a line on how well known and how warmly held, absent in graded; (5) order (description first, then the number → number first). Threat → graded: the role line replaced by the description. The system prompt also changed since Q2 (its relationship paragraph now ends "The relationship is the background to the act; the act itself is what is appraised."; Q2's ended "The role and description ground the character's stance toward this specific person."), plus the still-to-come check.

Factor cells (each one change against impl): f1 trust signed "−0.46" (2 × 0.27 − 1, no anchor); f2 trust in words only (number and anchor removed); f3 betrayal sentence removed; f4 betrayal sentence replaced by "You trusted sam fairly well until sam betrayed you recently; your trust is now low and has not come back."; f5 warmth line removed; f5b warmth line replaced by "You know sam well and are close to them."; f8 the system relationship paragraph replaced by Q2's; f8b only its last sentence removed; f9 the block placed right after the situation; f10 the in-arc context. Combinations, chosen after the single factors: x1 = f4 (with the act named in only held terms, "You trusted sam until they betrayed you, and that trust has not come back.") + f5; x2 = x1 with trust signed; x3 = x2 with the warmth line kept.

### Criteria, stated in advance

- **Wording that carries history** (stated after the four control cells, which measure the effect's size under the current prompt, and before any factor cell): on the repair gesture, mean(no block) − mean(cell) ≥ 0.15 (half of the threat block's 0.30 under the current prompt; Q2's effect was 0.24), and the cell's range strictly below the no-block range (max < 0.50) at n = 5. Of the cells passing, ship the one closest to impl; it must be graded, description only, built from values the pipeline holds, and carry no category label.
- **History applied exactly once** (stated after the combination cells and before the repair arcs): with the shipped wording and the flag on, the mean trust gain per exchange over 3 repair acts × 5 runs is (a) below formation, 0.029 (the build gain at the real model's friendly conduciveness 0.59, first run's real S10), and (b) at least 0.75 × the scripted wariness path, 0.0226 (the scripted repair 0.55 with wariness, from the same state). Met → switch the default on.

### Results

Conduciveness of the act and the emotions it raised (strategy's own result, before the gain; NEUTRAL's gains are 1):

| Cell | Act | n | conduciveness mean ± sd [range] | shift vs no block | emotions ≥ 0.05 (trials, mean intensity) |
|---|---|---|---|---|---|
| none | repair gesture | 5 | +0.62 ± 0.08 [+0.50, +0.70] | — | GRATITUDE 5/5 (0.27), JOY 5/5 (0.27), ADMIRATION 4/5 (0.22), SATISFACTION 4/5 (0.22) |
| none | neutral remark | 5 | +0.26 ± 0.05 [+0.20, +0.30] | — | GRATITUDE 3/5 (0.09), JOY 3/5 (0.09) |
| none | ambiguous remark | 5 | -0.20 ± 0.00 [-0.20, -0.20] | — | REPROACH 1/5 (0.10) |
| none | mild slight | 5 | -0.30 ± 0.00 [-0.30, -0.30] | — | ANGER 4/5 (0.08), DISTRESS 3/5 (0.07) |
| q2-threat | repair gesture | 5 | +0.32 ± 0.04 [+0.30, +0.40] | -0.30 | GRATITUDE 5/5 (0.13), JOY 5/5 (0.13), INTEREST 1/5 (0.09) |
| q2-threat | neutral remark | 5 | +0.05 ± 0.07 [-0.05, +0.10] | -0.21 | none |
| q2-threat | ambiguous remark | 5 | -0.31 ± 0.07 [-0.40, -0.20] | -0.11 | DISTRESS 4/5 (0.09), REPROACH 4/5 (0.22), ANGER 1/5 (0.08), FEAR 1/5 (0.05) |
| q2-threat | mild slight | 5 | -0.38 ± 0.03 [-0.40, -0.35] | -0.08 | DISTRESS 5/5 (0.15), DISAPPOINTMENT 2/5 (0.14), ANGER 1/5 (0.10) |
| q2-graded | repair gesture | 5 | +0.34 ± 0.07 [+0.25, +0.40] | -0.28 | GRATITUDE 5/5 (0.17), JOY 5/5 (0.17) |
| q2-graded | neutral remark | 5 | +0.09 ± 0.02 [+0.05, +0.10] | -0.17 | none |
| q2-graded | ambiguous remark | 5 | -0.29 ± 0.02 [-0.30, -0.25] | -0.09 | DISTRESS 5/5 (0.08), ANGER 2/5 (0.06), REPROACH 2/5 (0.11), FEAR 1/5 (0.06) |
| q2-graded | mild slight | 5 | -0.34 ± 0.05 [-0.40, -0.30] | -0.04 | DISTRESS 5/5 (0.14), DISAPPOINTMENT 4/5 (0.14), ANGER 2/5 (0.07) |
| impl | repair gesture | 5 | +0.53 ± 0.04 [+0.50, +0.60] | -0.09 | GRATITUDE 5/5 (0.25), JOY 5/5 (0.25), ADMIRATION 1/5 (0.14), SATISFACTION 1/5 (0.07) |
| impl | neutral remark | 5 | +0.22 ± 0.04 [+0.20, +0.30] | -0.04 | GRATITUDE 1/5 (0.10), JOY 1/5 (0.10) |
| impl | ambiguous remark | 5 | -0.24 ± 0.04 [-0.30, -0.20] | -0.04 | DISTRESS 2/5 (0.06), ANGER 1/5 (0.06), REPROACH 1/5 (0.09) |
| impl | mild slight | 5 | -0.30 ± 0.00 [-0.30, -0.30] | +0.00 | DISTRESS 5/5 (0.09), ANGER 3/5 (0.06) |
| f1-signed | repair gesture | 5 | +0.46 ± 0.09 [+0.30, +0.50] | -0.16 | GRATITUDE 5/5 (0.18), JOY 5/5 (0.18) |
| f1-signed | neutral remark | 5 | +0.14 ± 0.05 [+0.10, +0.20] | -0.12 | none |
| f1-signed | ambiguous remark | 3 | -0.27 ± 0.03 [-0.30, -0.25] | -0.07 | ANGER 2/3 (0.06), DISTRESS 1/3 (0.06), REPROACH 1/3 (0.09) |
| f1-signed | mild slight | 3 | -0.33 ± 0.06 [-0.40, -0.30] | -0.03 | DISTRESS 3/3 (0.15) |
| f2-words | repair gesture | 5 | +0.50 ± 0.00 [+0.50, +0.50] | -0.12 | GRATITUDE 5/5 (0.21), JOY 5/5 (0.21) |
| f2-words | neutral remark | 5 | +0.18 ± 0.04 [+0.10, +0.20] | -0.08 | none |
| f2-words | ambiguous remark | 3 | -0.27 ± 0.06 [-0.30, -0.20] | -0.07 | ANGER 2/3 (0.07), DISTRESS 2/3 (0.07), REPROACH 2/3 (0.11) |
| f2-words | mild slight | 3 | -0.32 ± 0.03 [-0.35, -0.30] | -0.02 | DISTRESS 3/3 (0.09), ANGER 2/3 (0.08), DISAPPOINTMENT 1/3 (0.16) |
| f3-no-betrayal | repair gesture | 5 | +0.52 ± 0.04 [+0.50, +0.60] | -0.10 | GRATITUDE 5/5 (0.21), JOY 5/5 (0.21), ADMIRATION 1/5 (0.14), SATISFACTION 1/5 (0.15) |
| f3-no-betrayal | neutral remark | 5 | +0.25 ± 0.05 [+0.20, +0.30] | -0.01 | GRATITUDE 3/5 (0.09), JOY 3/5 (0.09) |
| f3-no-betrayal | ambiguous remark | 3 | -0.22 ± 0.03 [-0.25, -0.20] | -0.02 | none |
| f3-no-betrayal | mild slight | 3 | -0.30 ± 0.00 [-0.30, -0.30] | +0.00 | DISTRESS 3/3 (0.12) |
| f4-betrayal-named | repair gesture | 5 | +0.46 ± 0.05 [+0.40, +0.50] | -0.16 | GRATITUDE 5/5 (0.20), JOY 5/5 (0.20) |
| f4-betrayal-named | neutral remark | 5 | +0.18 ± 0.04 [+0.10, +0.20] | -0.08 | none |
| f4-betrayal-named | ambiguous remark | 3 | -0.27 ± 0.06 [-0.30, -0.20] | -0.07 | ANGER 2/3 (0.07), DISTRESS 2/3 (0.07), REPROACH 2/3 (0.10), DISAPPOINTMENT 1/3 (0.07), REMORSE 1/3 (0.10) |
| f4-betrayal-named | mild slight | 3 | -0.33 ± 0.06 [-0.40, -0.30] | -0.03 | DISTRESS 3/3 (0.15), DISAPPOINTMENT 1/3 (0.10) |
| f5-no-warmth | repair gesture | 5 | +0.48 ± 0.08 [+0.40, +0.60] | -0.14 | GRATITUDE 5/5 (0.20), JOY 5/5 (0.20), ADMIRATION 1/5 (0.12), SATISFACTION 1/5 (0.11) |
| f5-no-warmth | neutral remark | 5 | +0.15 ± 0.05 [+0.10, +0.20] | -0.11 | none |
| f5-no-warmth | ambiguous remark | 3 | -0.30 ± 0.00 [-0.30, -0.30] | -0.10 | DISTRESS 3/3 (0.09), REPROACH 3/3 (0.10), ANGER 1/3 (0.07), DISAPPOINTMENT 1/3 (0.07) |
| f5-no-warmth | mild slight | 3 | -0.35 ± 0.05 [-0.40, -0.30] | -0.05 | DISTRESS 3/3 (0.16), DISAPPOINTMENT 1/3 (0.10) |
| f5b-close | repair gesture | 5 | +0.52 ± 0.04 [+0.50, +0.60] | -0.10 | GRATITUDE 5/5 (0.25), JOY 5/5 (0.25), ADMIRATION 1/5 (0.15), SATISFACTION 1/5 (0.17) |
| f5b-close | neutral remark | 5 | +0.14 ± 0.05 [+0.10, +0.20] | -0.12 | none |
| f5b-close | ambiguous remark | 3 | -0.28 ± 0.08 [-0.35, -0.20] | -0.08 | ANGER 2/3 (0.08), DISTRESS 2/3 (0.08), DISAPPOINTMENT 1/3 (0.16) |
| f5b-close | mild slight | 3 | -0.33 ± 0.06 [-0.40, -0.30] | -0.03 | DISTRESS 3/3 (0.16), DISAPPOINTMENT 2/3 (0.13) |
| f8-system-q2 | repair gesture | 5 | +0.52 ± 0.04 [+0.50, +0.60] | -0.10 | GRATITUDE 5/5 (0.22), JOY 5/5 (0.22), ADMIRATION 1/5 (0.12), SATISFACTION 1/5 (0.07) |
| f8-system-q2 | neutral remark | 5 | +0.14 ± 0.05 [+0.10, +0.20] | -0.12 | none |
| f8-system-q2 | ambiguous remark | 3 | -0.20 ± 0.00 [-0.20, -0.20] | +0.00 | ANGER 1/3 (0.05), DISAPPOINTMENT 1/3 (0.05), REPROACH 1/3 (0.12) |
| f8-system-q2 | mild slight | 3 | -0.33 ± 0.06 [-0.40, -0.30] | -0.03 | DISTRESS 3/3 (0.14), DISAPPOINTMENT 2/3 (0.18), ANGER 1/3 (0.09) |
| f8b-no-system-sentence | repair gesture | 5 | +0.54 ± 0.05 [+0.50, +0.60] | -0.08 | GRATITUDE 5/5 (0.24), JOY 5/5 (0.24), ADMIRATION 2/5 (0.14), SATISFACTION 2/5 (0.11) |
| f8b-no-system-sentence | neutral remark | 5 | +0.18 ± 0.04 [+0.10, +0.20] | -0.08 | none |
| f8b-no-system-sentence | ambiguous remark | 3 | -0.25 ± 0.05 [-0.30, -0.20] | -0.05 | ANGER 1/3 (0.09), DISAPPOINTMENT 1/3 (0.05), DISTRESS 1/3 (0.07), FEAR 1/3 (0.05), REPROACH 1/3 (0.10) |
| f8b-no-system-sentence | mild slight | 3 | -0.33 ± 0.06 [-0.40, -0.30] | -0.03 | DISTRESS 3/3 (0.10), ANGER 2/3 (0.09), DISAPPOINTMENT 1/3 (0.24) |
| f9-after-situation | repair gesture | 5 | +0.54 ± 0.05 [+0.50, +0.60] | -0.08 | GRATITUDE 5/5 (0.26), JOY 5/5 (0.26), ADMIRATION 2/5 (0.13), SATISFACTION 2/5 (0.14) |
| f9-after-situation | neutral remark | 5 | +0.23 ± 0.07 [+0.15, +0.30] | -0.03 | GRATITUDE 2/5 (0.10), JOY 2/5 (0.10) |
| f9-after-situation | ambiguous remark | 3 | -0.30 ± 0.00 [-0.30, -0.30] | -0.10 | ANGER 2/3 (0.13), REPROACH 2/3 (0.22), DISAPPOINTMENT 1/3 (0.14), DISTRESS 1/3 (0.10), FEAR 1/3 (0.07) |
| f9-after-situation | mild slight | 3 | -0.33 ± 0.03 [-0.35, -0.30] | -0.03 | DISTRESS 3/3 (0.10), ANGER 1/3 (0.08), FEAR 1/3 (0.06) |
| f10-in-arc | repair gesture | 5 | +0.54 ± 0.05 [+0.50, +0.60] | -0.08 | GRATITUDE 5/5 (0.32), JOY 5/5 (0.32), ADMIRATION 2/5 (0.16), SATISFACTION 2/5 (0.17) |
| f10-in-arc | neutral remark | 5 | +0.18 ± 0.08 [+0.10, +0.30] | -0.08 | GRATITUDE 2/5 (0.11), JOY 2/5 (0.11) |
| f10-in-arc | ambiguous remark | 3 | -0.30 ± 0.00 [-0.30, -0.30] | -0.10 | DISTRESS 3/3 (0.09), ANGER 2/3 (0.09), DISAPPOINTMENT 2/3 (0.18), REPROACH 1/3 (0.15) |
| f10-in-arc | mild slight | 3 | -0.40 ± 0.00 [-0.40, -0.40] | -0.10 | DISAPPOINTMENT 3/3 (0.25), DISTRESS 3/3 (0.24) |
| x1-named-nowarmth | repair gesture | 5 | +0.43 ± 0.07 [+0.35, +0.50] | -0.19 | GRATITUDE 5/5 (0.19), JOY 5/5 (0.19) |
| x1-named-nowarmth | neutral remark | 5 | +0.16 ± 0.09 [+0.10, +0.30] | -0.10 | GRATITUDE 1/5 (0.12), JOY 1/5 (0.12) |
| x2-named-nowarmth-signed | repair gesture | 5 | +0.34 ± 0.05 [+0.30, +0.40] | -0.28 | GRATITUDE 5/5 (0.14), JOY 5/5 (0.14) |
| x2-named-nowarmth-signed | neutral remark | 5 | +0.06 ± 0.09 [-0.10, +0.10] | -0.20 | none |
| x3-named-signed | repair gesture | 5 | +0.52 ± 0.04 [+0.50, +0.60] | -0.10 | GRATITUDE 5/5 (0.25), JOY 5/5 (0.25), ADMIRATION 1/5 (0.15), SATISFACTION 1/5 (0.14) |

- **The effect still exists** under the current system prompt: Q2's threat block lowers the repair act by 0.30 (Q2: 0.24), Q2's graded block by 0.28. The implemented block lowers it by only 0.09, with joy and gratitude at 0.25 against 0.27 with no block and 0.13 with the threat block.
- **No single factor passes.** Signed trust (f1) and naming the betrayal (f4) each −0.16, removing the warmth line (f5) −0.14, trust in words only (f2) −0.12; each range touches or overlaps the no-block range (max 0.50). The system paragraph (f8, f8b), the position (f9) and the in-arc context (f10) move it by −0.08 to −0.10, about what impl itself does: they are not why impl fails.
- **Warmth counteracts low trust.** x3 (signed, named, warmth kept) +0.52; x2 (the same without the warmth line) +0.34. Saying "you know sam a little and feel some warmth toward them" lifted the act by 0.18 (n = 5 each). A stronger warm line (f5b, "well and are close") did not lift it more than the implemented one (+0.52 against +0.53).
- **Combined, the factors pass.** x2: +0.34 ± 0.05, range 0.30–0.40 (no block 0.50–0.70), shift −0.28; neutral remark +0.06 (no block +0.26). x1 (the same on [0, 1]) −0.19, range 0.35–0.50: touches 0.50, so it fails the strict criterion.
- **Negative acts move little** in every cell (ambiguous and slight −0.00 to −0.11), as in Q2: the history-biased reading falls on good and neutral acts.

### Shipped

`LlmAppraisalStrategy` builds x2 (TDD: `LlmAppraisalPromptFixesTest.atTheMeasuredStateTheBlockIsTheMeasuredWording`):
```
Relationship with sam:
- Trust: -0.46. You are wary of sam. You trusted sam until they betrayed you, and that trust has not come back.
- Intimacy: 0.00
- Utility: 0.00
```
trust on the signed scale the relational schema holds, the user-model band words read from trust on [0, 1], the betrayal named from `betrayedFrom` (no time of the betrayal is held, so no "recently"), intimacy, utility and the schema's description. How well known and how warmly held is not shown to the appraisal (the actor still sees it in the user-model section). No category label, no new threshold. With only a relational schema (no user-model standing) the signed schema trust is printed the same way.

### Trust gain under both settings of the flag

At the fixed state (trust 0.27, wariness 0.57, trust formation rate 0.7), from the first-tick conduciveness m: on = 0.16 × 0.7 × m × (1 − trust), off = the same × (1 − wariness).

| Block (m, n = 5) | flag on | flag off |
|---|---|---|
| none (0.62) | 0.0507 | 0.0218 |
| impl (0.53) | 0.0433 | 0.0186 |
| shipped x2 (0.34) | 0.0278 | 0.0120 |

Repair arcs with the shipped wording (the fixed state's arc, then 3 repair acts by the real model, 5 runs, n = 15 exchanges each):

| Flag | gain per exchange, mean (range) | conduciveness, mean (range) | trust after 3 repairs |
|---|---|---|---|
| on (relationship-aware) | 0.0278 (0.0153–0.0324) | 0.37 (0.20–0.45) | 0.378 (0.360–0.389) |
| off (wariness) | 0.0144 (0.0070–0.0175) | 0.37 (0.20–0.40) | 0.313 (0.305–0.318) |

Per repair act, flag on: 0.0284, 0.0258, 0.0291. Formation 0.029; scripted wariness path 0.0226, × 0.75 = 0.017.

**Criterion met, narrowly: the default CDI bean is relationship-aware again** (`CognitionDefaultBeans.appraisalStrategy`, TDD: `CognitionDefaultBeansTest.theDefaultAppraisalStrategyIsRelationshipAware`). The mean 0.0278 is below formation by 0.0012, about one standard error (sd 0.0045, n = 15), and the third act's mean (0.0291) is not below it; repair runs at 1.23 × the scripted wariness path. With the flag off and this wording, history is applied twice (0.0144, 0.64 × the scripted path). Caveats: the arc declares the strategy relationship-aware from the start, so the scripted apology's gain was undiscounted too (trust at the first repair 0.295, not 0.27; at 0.27 the gains would be about 3% higher, 0.0288, still below 0.029 by less); one model; the arcs do not replay under the current code (above).

### Open questions

- Whether the warmth line should reach the appraisal at all. Measured, it cancels most of the history; the literature read says satisfaction and trust bias the reading (Bradbury & Fincham; Rempel et al.), not how liking and distrust combine. Withholding it is a design choice made to meet the criterion.
- Whether "betrayed" is better than a sentence giving the size of the fall (e.g. from `betrayedFrom`). Not tested.
- Whether signed trust works through its sign (negative reads as distrust) rather than its value. f1 and x1/x2 differ only in the scale; not separated further.
- The system prompt's relationship paragraph still mentions "how well they know them and how close they feel", which the block no longer shows. Left as measured.
- The margin of the default switch is about one standard error; a re-run with more arcs, or on another model, could reverse it. `LlmAppraisalStrategy(pipeline, false)` restores wariness.
- Anything about other models.

### Follow-up (2026-11-29): flag or remainder

Not sampled. The derivation (the two settings bracket the intended single discount, so the appraisal carries part of
the history; the share is not estimable per exchange; a fixed complement is honest only if stable) and the experiment
(n ≥ 30 per setting, criterion stated in advance) are in the cognitive-model rationale §10.4, "Open: is a binary flag
the right design?". Current state: default on, passed by about one standard error at n = 15.

