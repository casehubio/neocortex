# Personality in the time course: recovery, action tendencies, anticipation

Design for three gaps the reaction-size change (rationale §2.8) left unchanged. G1: recovery speed is the same for every personality. G2: action tendencies are not scaled by reactivity. G3: anticipation is not scaled by personality. Labels: **published model**, **published finding (direction only)**, **design choice**. Every number below is a design choice unless a row in §5 says otherwise. Read-only design; nothing in the repository was changed.

**Status (2026-11-29, after the sustained-provocation diagnosis; cognitive-model rationale §2.12).** None of G1, G2 or G3 is implemented. G1 (persistence) was considered for the convergence of profiles under sustained provocation and not implemented: that convergence was traced to the anger gain and floor (sensitisation, which carries no personality, filling a shared bound), fixed there without a personality term; the anger-specific literature for duration points to trait anger and rumination (Wilkowski & Robinson 2010; Bettencourt et al. 2006), which already act on irritation's leak, and the duration evidence for trait anger is contested (one laboratory study found trait variables largely unrelated to the time course); this note's persistence terms rest on neuroticism and mood inertia, a different question. G2 and G3 were out of scope.

## 0. Sources confirmed in this task

Each was confirmed by WebSearch on 2026-11-29 (bibliographic record or abstract; full texts were not read). "Supports" says what it is used for here, and nothing more.

| Source (as found) | Supports |
|---|---|
| Davidson, R. J. (1998). Affective style and affective disorders: Perspectives from affective neuroscience. *Cognition and Emotion*, 12(3), 307–330. | Published model: threshold, peak amplitude, rise time and recovery time are **separable** components of affective style ("affective chronometry"). The abstract names them; no numbers. |
| Hemenover, S. H. (2003). Individual differences in rate of affect change: Studies in affective chronometry. *JPSP*, 85(1), 121–131. | Published finding: rate of affect change emerged **independently of initial affect intensity**. Its link to neuroticism was NOT confirmed (a citing paper only proposes it). |
| Suls, J., Green, P., & Hillis, S. (1998). Emotional reactivity to everyday problems, affective inertia, and neuroticism. *PSPB*, 24(2), 127–136. | Published finding (direction): neuroticism goes with stronger reactivity to daily problems **and** with negative mood carrying over from one moment to the next (affective inertia). Read from later papers describing it. |
| Kuppens, P., Allen, N. B., & Sheeber, L. B. (2010). Emotional inertia and psychological maladjustment. *Psychological Science*. PMID 20501521. | Published finding (direction): low self-esteem and depression go with higher inertia of both positive and negative emotion. |
| Kuppens, P., Oravecz, Z., & Tuerlinckx, F. (2010). Feelings change: Accounting for individual differences in the temporal dynamics of affect. *JPSP*, 99(6). | Published model (DynAffect): home base, variability and **attractor strength** (pull back to home base) are separate individual differences. Its trait findings were not confirmed. |
| Verduyn, P., & Brans, K. (2012). The relationship between extraversion, neuroticism and aspects of trait affect. *Personality and Individual Differences*, 52(6), 664–669. | Published finding (direction): neuroticism relates to the frequency and **duration** of negative emotion, **not its intensity**; extraversion relates to frequency, intensity and duration of positive emotion (duration the strongest). |
| Verduyn, P., & Lavrijsen, S. (2015). Which emotions last longest and why: The role of event importance and rumination. *Motivation and Emotion*, 39(1). | Published finding (direction): rumination is the main determinant of why some emotions last longer. |
| Nolen-Hoeksema, S., Morrow, J., & Fredrickson, B. L. (1993). Response styles and the duration of depressed mood. *Journal of Abnormal Psychology*, 102, 20–28. | Published finding (direction): ruminative responding predicts longer episodes of depressed mood (30-day diary). Read from reference lists and reviews. |
| Sonnemans, J., & Frijda, N. H. (1994). The structure of subjective emotional intensity. *Cognition and Emotion*, 8(4), 329–350. | Published finding: "strength and drasticness of action tendency" is one factor of subjective intensity, and correlates moderately with overall felt intensity. Duration is a separate factor. |
| Carver, C. S., & White, T. L. (1994). Behavioral inhibition, behavioral activation, and affective responses to impending reward and punishment: The BIS/BAS scales. *JPSP*. | Published finding (direction): BIS and BAS predict reactions to aversive and appetitive stimuli respectively, including **impending** ones (the title). |
| Elliot, A. J., & Thrash, T. M. (2002). Approach–avoidance motivation in personality: Approach and avoidance temperaments and goals. (Venue not confirmed in the search; copy found.) | Published finding: approach and avoidance temperament form two independent factors. Used only for "scale approach and avoidance separately". |
| Grupe, D. W., & Nitschke, J. B. (2013). Uncertainty and anticipation in anxiety. *Nature Reviews Neuroscience*, 14(7), 488–501. | Published model (UAMA): anxiety is anticipatory response to uncertain future threat; at its core are inflated estimates of the probability and cost of future threat, plus heightened reactivity to uncertainty. Direction only. |
| Carleton, R. N. (2016). Into the unknown. *Journal of Anxiety Disorders*, 39, 30–43. | Context: fear of the unknown and intolerance of uncertainty sit alongside neuroticism. Used only in "Do not do". |
| Cyders, M. A., & Smith, G. T. (2008). Emotion-based dispositions to rash action: Positive and negative urgency. *Psychological Bulletin*, 134(6), 807–828. | Used only in "Do not do": urgency is about rash **action**, not tendency strength. |

Leads searched or named and **not** cited: Nolen-Hoeksema & Morrow 1993 *Cognition and Emotion* (journal and year not confirmable; one reference gives it as a 1991 manuscript); Scheier & Carver on optimism (not searched to confirmation; no use found for it); the neuroticism result in Hemenover 2003 and the trait results in Kuppens et al. 2010 JPSP (papers confirmed, those specific findings not). Larsen & Ketelaar 1991 is already cited in the code for reactivity and was not re-checked here; nothing below depends on it. Bryant (2003), *Savoring Beliefs Inventory*, *J. Mental Health* 12(2) exists (confirmed) and measures "anticipating" as a trait, but no link to PID-5 facets was found, so it is not used.

---

## G1. Recovery speed

**Literature.** Recovery time is a separable component of an emotional response (Davidson 1998), and the rate of change is independent of the initial intensity (Hemenover 2003). DynAffect models the pull back to the home base as an individual difference of its own, separate from the home base (Kuppens, Oravecz & Tuerlinckx 2010). Direction: neuroticism goes with negative mood carrying over (Suls et al. 1998) and with longer negative emotions but not more intense ones (Verduyn & Brans 2012). Depression goes with inertia (Kuppens, Allen & Sheeber 2010). Rumination prolongs depressed mood and emotions (Nolen-Hoeksema et al. 1993; Verduyn & Lavrijsen 2015). Extraversion goes with longer positive emotions (Verduyn & Brans 2012). No source gives a time constant or an effect size usable here.

**Root cause.** There are two clocks, and neither has a personality term.
- Mood: `MoodConfig.defaults()` sets `decayTimeConstant = 20 min` for the whole orchestrator. `MoodOrchestrator.doTick` passes `config.decayTimeConstant()` to `MoodDecay.decay`, where `factor = 1 − exp(−Δt/τ)`. The half-life is ln2·20 ≈ 13.9 min, which is the measured 14 minutes. The same τ also drives the early return `sinceLast < τ/10`. A per-agent `baselineSupplier` exists. A per-agent τ does not.
- Felt emotion: `AppraisalTickParticipant.DEFAULT_EMOTION_HALF_LIFE = 10 min` and `remaining() = 0.5^(Δt/H)`. These are applied equally to every emotion and agent in `faded()` and `currentInputActivations()`.

**Mechanism.** Reaction size and recovery are separable (Davidson; Hemenover; Verduyn & Brans: neuroticism relates to duration and not intensity), so the reactivity gains cannot be reused. They would make recovery collinear with reaction size. Add two derived quantities to `AppraisalWeights` (same carrier as reactivity; 7-arg constructor keeps 1.0) in `CognitiveDerivationEngine.deriveAppraisalWeights`, facets only, form `1 + Σ c·(facet − 0.5)`, clamped to [0.5, 1.5]:

    negativePersistence = 1 + 0.5·(Depressivity − 0.5) + 0.3·(Anxiousness − 0.5)
    positivePersistence = 1 − 0.4·(Anhedonia − 0.5) − 0.4·(Withdrawal − 0.5)

The persistence `p` multiplies time constants. It does not touch amplitudes:
- Mood: `τ_eff = τ · p`. `p` is `negativePersistence` when `current.pleasure < effectiveBaseline.pleasure` (recovering from a low), `positivePersistence` when above, and 1 at equality. One `τ_eff` applies to all three axes so the PAD point moves as one. Implement it as `MoodOrchestrator.setDecayScaleSupplier(BiFunction<agentId, tenantId, AppraisalWeights>)`, mirroring `setBaselineSupplier`. Use `τ_eff` in the `τ/10` early return too. The factory wires it from `CognitiveDefaultsRegistry.forAgentOrDefaults(...).appraisalWeights()`.
- Felt emotion: per emotion, `left_e = 0.5^(Δt / (H · p(e)))`, with `p(e)` chosen by the sign of the emotion's ALMA pleasure, the same classification as `ReactivityGain.gainFor`. Neutral-pleasure emotions use 1. Prospect outcomes (relief and the rest) take the persistence of their own valence, because persistence is not the reactivity gain and the double-count exclusion in `ReactivityGain` does not apply to it. The narrative cutoff (`left ≥ 0.5`) uses the `left` of the strongest emotion. `currentInputActivations` stays on the unscaled H, because the situation is not valenced.

Using the same `p` on both clocks keeps the ALMA layering (emotion shorter-lived than mood) for every profile, since 10·p < 13.9·p.

**Bounds.** `p ∈ [0.5, 1.5]` gives a mood half-life of 6.9 to 20.8 minutes and an emotion half-life of 5 to 15 minutes. With these coefficients the actual span is 0.6 to 1.4 (negative) and 0.6 to 1.4 (positive). Decay stays exponential with a finite τ, so mood always returns, and nothing can pin. A slower τ moves the settling point of a steady stream further out, but `push` still keeps it inside `room` and `maxDisplacement`, so nothing runs away. That has to be measured (§Tests).

**Neutral.** Midpoint or absent facets give exactly `1 + c·0.0 = 1.0`, and `τ·1.0` and `H·1.0` are the current values. Add a guard `if (p == 1.0) use τ` so the path is bit-for-bit identical, as `ReactivityGain` does.

**Double counting on the causal path** (reaction → mood push → decay → regulation onset; irritation; habituation):

| Quantity | Facets already on it | New term |
|---|---|---|
| Felt intensity | negativeReactivity: Anxiousness, Lability, Hostility, Depressivity; positiveReactivity: Anhedonia, Withdrawal | none (persistence never scales intensity) |
| Mood resting point (home base) | `deriveMoodBaseline`: Anxiousness, Depressivity, Anhedonia, Lability, … | none |
| Mood return rate (attractor strength) | none today | Depressivity, Anxiousness / Anhedonia, Withdrawal |
| Emotion fading rate | none today | same facets |
| Irritation decay | `InteractionDynamics.personality().leak`: Hostility (slower), Lability (faster), reappraisal | Hostility and Lability deliberately excluded |
| Habituation per-repetition decrement | Impulsivity, Perseveration, Rigid Perfectionism, Anxiousness | none. Habituation recovery (30 min) is left unscaled. |
| Regulation onset and coping window | none (functions of fresh intensity) | none. Onset reads `freshResult`, which persistence does not touch. |

Anxiousness and Depressivity therefore appear on three different quantities: amplitude, home base and return rate. DynAffect (home base vs attractor strength) and Davidson/Hemenover/Verduyn & Brans (amplitude vs duration) justify treating these as distinct processes. The consequence is intended and must be stated in the rationale: the total negative affect over time (amplitude × duration) of an anxious-depressive agent grows on two counts. Lability is left out on purpose. It describes instability, and inertia is a separate parameter in DynAffect, so adding it would guess at a sign.

**Regulation.** Regulation recovers mood as a discrete `RegulatedShift`. It is netted in the tick and is at most what the appraisal added (`EmotionCentre.shiftWhenRegulated`). Persistence scales only the passive return, which runs before the tick's signals. Two rules keep the same recovery from being counted twice: (1) persistence must not scale `RegulatedShift`, regulation effectiveness or strategy choice; (2) regulation must not shorten the half-life. It already removes its share as a mood step, and the passive decay acts on whatever remains. Total recovery = regulation step + `p`-scaled decay of the remainder. Regulation does not change the stored felt emotions, which fade on their own clock, so a persistent emotion keeps `EmotionRegulationTickParticipant.currentResult` visible for longer. That is consistent: something is still felt.

## G2. Action tendencies

**Literature.** The strength of an action tendency is a factor of subjective emotional intensity and moves with overall felt intensity (Sonnemans & Frijda 1994). BIS and BAS predict responses to aversive and appetitive stimuli respectively (Carver & White 1994), and approach and avoidance temperament are independent (Elliot & Thrash 2002). The last two support separate gains for approach-type and avoidance-type tendencies. No form or number is given.

**Root cause.** `EmotionMapper.mapTendencies` computes tendencies straight from the check vector (conduciveness, controllability, urgency, novelty, internal standards). Every later stage copies `result.actionTendencies()` through unchanged: `ReactivityGain.apply`, `HabituationResponse.apply`, `InteractionModulation`, `ProspectEmotions`, and `AppraisalTickParticipant.faded()`. So tendencies are neither scaled by personality nor faded with time. The consumers are `TopologyChannelWeighter` (CAPS channel weights, fresh result), `SearchBudgetTickParticipant.threatIntensity` (AVOIDANCE from `currentResult`, i.e. unfaded until every emotion drops below the floor), `TheoryOfMindBridge.behaviorDistribution` and `AppraisalPromptSection`.

**Mechanism.** In `ReactivityGain.apply`, scale tendencies in the same call and with the same form, `t' = 1 − (1 − t)^g`:
- g = `negativeReactivity`: AVOIDANCE, SUBMISSION, ANTAGONISM, DOMINANCE (all produced only under negative conduciveness in `mapTendencies`), REJECTION.
- g = `positiveReactivity`: APPROACH.
- g = 1: ATTENDING, INTERRUPTION, INDIFFERENCE. These come from novelty or urgency and are not valenced. Scaling them would need a different trait (see Do not do).

Second, related step (G2b, its own commit): fade tendencies in `faded()` using the persistence of their valence class (G1). A tendency below `FELT_FLOOR` is dropped. This makes "tendency follows felt intensity" true over time as well. Without it, an AVOIDANCE tendency keeps search in threat mode at full strength until the emotions disappear.

**Bounds and neutral.** The same form as reaction size: monotone, stays in [0, 1), and returns `t` itself at g = 1 (keep the `neg == 1 && pos == 1` early return covering tendencies). With g in [0.5, 1.5] a 0.5 tendency spans 0.29 to 0.65.

**Double counting.** Each tendency gets its valence gain once. The other places where tendencies could meet personality: CAPS settling applies `DispositionWeightMapper` threat sensitivity, but that comes from the risk **axis**, not facets, and acts on CAPS weights, not on the tendency. Search budget, ToM and the channel weighter carry no facet terms (checked by grep). Habituation decrements emotions, not tendencies, so there is no stacking. G2b fading uses persistence, which is a different quantity from amplitude, as in G1. The real-model risk is that the appraisal prompt already describes personality, so the sub-model may move the check numbers that tendencies are computed from. That risk already exists for emotions (rationale §2.8, "Limits") and gets no new mechanism here.

## G3. Anticipation

**Literature.** BIS/BAS predict affective responses to **impending** punishment and reward (Carver & White 1994, title and validation). Anxiety centres on inflated estimates of the probability and cost of future threat (Grupe & Nitschke 2013). Direction only; no form.

**Root cause.** `Anticipation.anticipate` computes `intensity = |valence| × certainty × proximity` with no personality input. `AnticipationConfig` (hope 7 d, dread 3.5 d) is global. `AnticipationTickParticipant` uses those intensities for the standing mood bias (`moodPull`, half share), the outcome prior given to `ProspectEmotions`, the prompt section and the anticipatory-affect history. There is also an inconsistency today: `ReactivityGain` leaves relief and fears-confirmed unscaled "because the prior already carries the gain". That is true for the previous-appraisal prior. It is false for the held anticipation prior.

**Mechanism.** Reuse the existing gains. They are BIS/BAS proxies, and Carver & White's construct covers impending events. Add an overload `Anticipation.anticipate(upcoming, now, config, negGain, posGain)` (the old signature passes 1, 1). After the product, apply `i' = 1 − (1 − i)^g` with g = `negativeReactivity` for FEAR prospects and `positiveReactivity` for HOPE, **then** apply the `minIntensity` filter and the sort. `Anticipation` stays free of personality types (it takes two doubles). `AnticipationTickParticipant` reads the agent's `AppraisalWeights` the way the appraisal participant does. Proximity, certainty and the scales are unchanged.

**Bounds and neutral.** The same form, so intensity stays in [0, 1) and `moodPull` (scaled by the peak) stays within its current range. At g = 1 the value is identical, and with a filter-after-scale the neutral output does not change because the scaled value equals the raw one.

**Double counting.** The prospect intensity gets one gain, once. With G3 in place, the held prior carries the gain, so the existing exclusion of prospect outcomes from `ReactivityGain` becomes correct instead of undercounting. The fresh appraisal of news about the event gets its own reactivity as a separate emotion: that is a reaction to the news, not to the prospect. The anxious home base (`deriveMoodBaseline`) is the resting point; the anticipation bias is an event-specific displacement of the settling point. These are distinct (DynAffect home base vs input). G1 persistence changes how fast mood approaches the bias, not the size of the bias. Note: a higher persistence also slows the rise toward a standing pull. Inertia is resistance to change in both directions. This is negligible against a build-up measured in days.

## Tests (scripted models, property style)

1. **Neutral unchanged:** midpoint and absent facets give persistence exactly 1.0 and byte-identical S01–S13 runs (same tolerance as the reactivity change: S02's 14th-decimal CAPS noise and S09's count order).
2. **Monotone:** the shock pleasure half-life increases strictly with Depressivity (and with Anxiousness), e.g. at 10/30/50/70/90, and is 13.9 min at 50. The emotion half-life does the same. Positive excursions are slower with lower Anhedonia. Tendency intensity increases with negativeReactivity for AVOIDANCE, and APPROACH with positiveReactivity. Dread intensity increases with negativeReactivity; hope with positiveReactivity.
3. **Separable:** two profiles with equal `negativeReactivity` (e.g. Lability 0.9 + Depressivity 0.5 vs Lability 0.5 + Depressivity 0.9, adjusted to equal gain) give equal first-insult intensity and different recovery half-lives. Conversely, Hostility 0.9 vs Hostility 0.5 gives different intensities and equal mood half-life.
4. **Bounded:** for the extreme profile (all persistence and reactivity at 1.5): 300 insults, 300 slights and an attack. Mood stays inside `maxDisplacement`, returns within 10·τ_eff of the last event to within 0.02 of the effective baseline, and peak tendency is < 1. Dread for an event 1 h away with certainty 1 is < 1.
5. **Ordering kept:** for every profile, emotion half-life < mood half-life.
6. **No double application:** the first insult's intensity is still exactly `1 − (1 − i)^g` (the S14 test unchanged); the RegulatedShift magnitude is independent of persistence; relief after a held dread uses the scaled dread prior and is not rescaled.
7. **Determinism and save/restore:** two runs replay identically; capture/restore mid-recovery and continue equals an uninterrupted run (`WorldSavePointTest`). No state is added: persistence and gains are derived on read.
8. **CBR key unchanged:** the `personality-key` for situation CBR is unchanged for existing profiles (see risks).

## Risks, and what a real-model run should check

- `PersonalityMetadataEnricher` writes `appraisal.*` into the situation-CBR cache key. Do **not** emit the two persistence fields, or every cached classification is invalidated. They do not affect classification.
- Do not add persistence to `LlmAppraisalStrategy.appendWeightBiases`. Telling the sub-model would let it apply the trait a second time.
- Verduyn & Brans (2012) found neuroticism unrelated to negative **intensity**, which sits uneasily with the current `negativeReactivity` basis. Consider moving weight from reactivity to persistence; that decision belongs in the rationale, not in this change.
- With a real model, check: whether the appraisal's check numbers already differ by personality (counting twice through the tendencies); whether the prompt's fading descriptions read sensibly at 15-minute and 5-minute half-lives; whether search stays in threat mode for a plausible time after G2b.
- A slower τ moves the settling point of a long negative stream further out (S03/S05). Measure the extreme profile before and after, and report it as in §2.8.

## Label table

| Rule / constant | Label | Source |
|---|---|---|
| Recovery is a separate parameter from amplitude and home base | published model | Davidson 1998; Kuppens, Oravecz & Tuerlinckx 2010; Hemenover 2003 (independence from intensity) |
| Depressivity, Anxiousness lengthen negative recovery | published finding (direction); facet proxies are a design choice | Suls et al. 1998; Verduyn & Brans 2012; Kuppens, Allen & Sheeber 2010; Nolen-Hoeksema et al. 1993; Verduyn & Lavrijsen 2015 |
| Low Anhedonia / Withdrawal lengthen positive recovery | published finding (direction, extraversion); low Detachment as proxy is a design choice | Verduyn & Brans 2012 |
| Coefficients 0.5, 0.3, 0.4, 0.4; clamp [0.5, 1.5]; τ·p and H·p | design choice | — |
| Choose p by sign of pleasure displacement; one τ for all axes | design choice | — |
| Same p for emotion and mood clocks | design choice (keeps the ALMA layering already in the code) | — |
| Lability and Hostility excluded from persistence | design choice (avoid a second application; sign unknown) | — |
| Tendency strength follows felt intensity | published finding | Sonnemans & Frijda 1994 |
| Separate gains for approach vs avoidance tendencies | published finding (direction) | Carver & White 1994; Elliot & Thrash 2002 |
| Tendency ↔ gain assignment; form `1 − (1 − t)^g`; ATTENDING unscaled; G2b fading | design choice | — |
| Dread/hope scaled by BIS/BAS-proxy gains | published finding (direction) | Carver & White 1994; Grupe & Nitschke 2013 |
| Filter after scaling | design choice | — |

## Do not do

- **Reuse `negativeReactivity` as the recovery factor.** This makes recovery collinear with amplitude, contrary to Davidson, Hemenover and Verduyn & Brans, and fails the separability test.
- **Slow irritation or habituation recovery with the new persistence.** Irritation already has its own personality leak (Hostility, Lability), so this would count twice. Habituation already takes Anxiousness.
- **Scale `RegulatedShift` or regulation effectiveness by persistence.** That counts recovery twice.
- **Lengthen the dread scale, or raise the certainty exponent, by Anxiousness.** Grupe & Nitschke and Carleton point that way (uncertainty, earlier worry). But on top of G3 this is a second Anxiousness term on the same dread intensity. If it is wanted later, it replaces the G3 gain for FEAR rather than adding to it.
- **Scale ATTENDING/DOMINANCE by Impulsivity.** Cyders & Smith (2008) is about rash *action* under intense emotion, which is behaviour selection, not tendency strength, and `urgencyWeight` already carries Impulsivity (as prompt text).
- **Slow mood further while the recurring-thought detector reports RUMINATION.** State rumination does prolong mood (Nolen-Hoeksema et al. 1993). But the detector's thresholds are derived from Anxiousness and related facets, and the trait term already stands in for ruminative style. Doing both counts it twice unless the trait term is removed for that state.
- **Add Lability to persistence with either sign.** DynAffect separates variability from attractor strength, and no confirmed source gives the sign.

## Recommendation: order

First G3. It is the smallest change: one overload, existing gains, no new derived fields. It also corrects a real undercount, since relief and fears-confirmed are currently settled from an unscaled held prior. Next G2 step 1: scale tendencies inside `ReactivityGain.apply`, a one-function change covered by the existing neutral test. Then G1, which needs the two new `AppraisalWeights` fields, the per-agent τ supplier in `MoodOrchestrator`, and per-emotion fading. Run the separability, bounded and save/restore tests and report before/after numbers as in §2.8. Last, G2b (fading tendencies with the G1 persistence). It depends on G1 and changes how long search stays in threat mode, so it needs its own measurement. In each step keep the `g == 1` / `p == 1` identity paths so the neutral runs stay byte-identical, and do not touch the CBR personality key or the appraisal prompt.
