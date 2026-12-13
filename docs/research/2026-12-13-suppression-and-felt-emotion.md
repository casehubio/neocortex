# Does expressive suppression reduce felt emotion?

Date: 2026-12-13. This note follows Q3 of `2026-12-13-decision-literature.md`, which rested on abstracts only.

**The term under review.** When a character regulates an emotion, the regulation step records a mood shift toward
baseline, whatever the strategy. The question is whether that shift is supported when the strategy is response
modulation (expressive suppression): holding the face and voice still while the emotion is there.

**What this note does.** It states what the code does for suppression, reports what the published record says
about felt emotion under instructed expressive suppression, and gives a verdict in the provenance labels. It
recommends no numbers.

**How to read "Seen".** *Full text*: the named sections were read in this session. *Abstract*: only the PubMed
abstract was read. *Secondary*: stated by another paper that was read; the original was not seen. Nothing is cited
from memory. Quotes are verbatim.

---

## 1. Direct answer

### (a) Instructed expressive suppression of a negative emotion

**Felt emotion mostly stays where it is.** Evidence level: **mixed** (several experiments on each side), with the
one outcome-specific pooled estimate seen close to zero.

- **No reliable change** against uninstructed viewing in ten reports. Six were read in full: Roberts et al. 2008
  (N = 160), Dan-Glauser & Gross 2011 (N = 37), Cai et al. 2016 (n = 68), Li et al. 2017 (n = 16), Yan et al. 2022
  (n = 28), Balzarotti et al. 2020 (N = 88). Four were read as abstracts: Gross & Levenson 1993 (N = 85), Kunzmann
  et al. 2005, Kalokerinos et al. 2015 (two experiments, over 1,300 participants), Labuschagne et al. 2020. In
  Gross 1998 (abstract, n = 120) the fall in felt disgust is reported for reappraisal only.
- **A fall** in six reports. Five were read in full: Goldin et al. 2008 (n = 17; the authors call it
  "unexpected"), Shiota & Levenson 2009 (N = 144; the authors attribute it to the film clip), Davis et al. 2009
  (142 recruited; covert facial inhibition), Yuan et al. 2014 (N = 64, Chinese sample), Vieillard et al. 2015
  (younger adults only, n = 31). One was read as an abstract: Jones et al. 2024 (two within-subject studies).
- **A rise** in conversation and conflict settings (abstracts: Butler et al. 2003 Study 2; Ben-Naim et al. 2013)
  and, briefly or slightly, in picture studies from one laboratory (full text: Dan-Glauser & Gross 2011, a
  transient increase under expressive suppression and under physiological suppression; Thuillard & Dan-Glauser
  2020 and Trentini & Dan-Glauser 2025b, where the instruction covers expression and bodily reactions together).
- **Pooled estimate seen** (Brady et al. 2018, full text; instructed suppression against a no-regulation control,
  subjective outcomes, positive and negative stimuli together): young adults g = 0.04, 95% CI [−0.12, 0.21];
  older adults g = 0.10, 95% CI [0.01, 0.21]. In the same analysis the effect on expressive behaviour was
  g = 0.58 [0.41, 0.74] and 0.52 [0.38, 0.66]. By my count of the paper's Table 1 the suppression estimate rests
  on 14 comparisons per age group from 8 sources, 7 of the comparisons from unpublished theses.
- The larger 2012 meta-analysis (Webb, Miles & Sheeran) reports effects by type of outcome measure. **That table
  was not seen.** Papers that cite it describe its result for felt emotion in opposite ways (section 4, table E).

### (b) Instructed expressive suppression of a positive emotion

**Mixed.** Evidence level: **mixed** (several experiments on each side). No pooled estimate for suppression alone
by valence was seen.

- **A fall** in four reports: Gross & Levenson 1997 (abstract, N = 180; amusement), Dan-Glauser & Gross 2011 (full
  text, N = 37; a lasting decrease), Ortner & de Koning 2013 (full text, N = 65; in one of two presentation orders
  only), Wang et al. 2017 (full text, N = 120; arousal ratings, not valence).
- **No change** in ten reports: Kalokerinos et al. 2015 (abstract, over 1,300 participants), Korb et al. 2012
  (abstract, n = 22), Labuschagne et al. 2020 (abstract), and in full text Lalot et al. 2014 (N = 45), Davis et
  al. 2009 (a non-significant trend), Balzarotti et al. 2020 (N = 88), Dan-Glauser & Gross 2013 Study 2 (N = 37),
  Thuillard & Dan-Glauser 2020 (n = 65), Trentini & Dan-Glauser 2025a (N = 102) and 2025b (N = 103).

### Relative to reappraisal

Seven studies seen compared both strategies with uninstructed viewing for a negative emotion.

- In five, reappraisal lowered felt negative emotion and suppression lowered it less or not at all: Goldin et al.
  2008 (the difference was tested directly), Yan et al. 2022 and Trentini & Dan-Glauser 2025a (full text);
  Kalokerinos et al. 2015 and Gross 1998 (abstracts; the 1998 abstract reports the fall for reappraisal and is
  silent on felt emotion under suppression).
- A sixth, Wang et al. 2017 (full text), shows the same for arousal ratings of negative pictures.
- One does not show it. In Shiota & Levenson 2009 (full text) the fall under suppression (5.24 to 4.57) was no
  smaller than the fall under reappraisal (5.08 to 4.59). The two were analysed separately, with no test between
  them, and the authors attribute the suppression result to the clip.
- Pooled (Brady et al. 2018, Table 2, both age groups together, subjective outcomes): reappraisal-type strategies
  g = 0.33, 95% CI [0.19, 0.47]; response modulation, which is suppression and enhancement together, g = 0.12,
  95% CI [0.03, 0.22].

No study seen tests the reverse.

### Habitual and daily-life use (a different measure)

People who habitually suppress, and moments in daily life when people report suppressing, go with **more**
negative and **less** positive affect. This is correlational, and it is about a different measure from the term.
Under the project rule it counts neither for nor against the term. It is listed in section 4, table F.

---

## 2. What the code does today

Files read, all under `cognition/src/main/java/io/casehub/neocortex/cognition/` unless a module is named:
`regulation/EmotionRegulationTickParticipant.java`, `regulation/EmotionRegulationGenerationPhase.java`,
`regulation/RegulationCapacityModulator.java`, `regulation/RegulationMonitor.java`, `mood/EmotionCentre.java`,
`mood/MoodOrchestrator.java`, `interaction/InteractionDynamicsConfig.java`, and `MoodSignal.java` in
`cognition-api`. Line numbers are those of the checkout read on 2026-12-13.

**What is shifted.** `handleRegulationResult` (line 621) records a `MoodSignal.RegulatedShift` on mood for every
strategy. The shift comes from `EmotionCentre.shiftWhenRegulated(appraisal.emotions(), dominantType,
result.regulatedIntensity())`. The strategy name is passed only as a label on the signal. Nothing reads it to size
the shift.

**By how much, relative to reappraisal.** One to one. The size depends only on `regulatedIntensity`, which the
generation phase defines the same way for every strategy: "effectiveness is 0.0-1.0 (how much the regulation
reduces emotional intensity)" and "regulatedIntensity = peakOriginalIntensity * (1 - effectiveness)". Suppression
and reappraisal that report the same effectiveness give the same mood shift. The prompt branch for a character
whose suppression capacity dominates says "You feel the emotion fully inside but your face stays steady... You
manage the display, not the feeling", but nothing in the code holds the reported effectiveness low for that
strategy.

**Negative emotion.** `shiftWhenRegulated` returns `(r·f − I)·pad / T`: opposite in sign to the regulated
emotion's own PAD on each axis, and no larger than what that emotion added. For a negative emotion mood pleasure
moves up, toward baseline.

**Positive emotion.** The same formula moves mood pleasure down. Positive emotions reach regulation rarely: an
emotion counts toward the discrepancy only when its pleasure is at or below zero or its intensity is above 0.75,
and above 0.75 the safety gate pins attentional deployment. A positive emotion is therefore suppressed only when
it is the strongest emotion in a mixed appraisal that also holds a discrepant non-positive emotion, or through the
coping path (`CopingStrategy.SUPPRESSION` maps to response modulation).

**When.** Ordinary regulation shifts mood on the same tick. Coping-routed regulation, including coping
suppression, shifts it from the next tick (`MoodOrchestrator.recordForNextTick`).

**What else the code already does for suppression.**

| Mechanism | Where | Specific to suppression? |
|---|---|---|
| Leak: with built-up irritation, effectiveness is multiplied by `1 − suppressionLeak·temper` and the regulated intensity is recomputed, so the mood shift shrinks. Default `suppressionLeak` 0.5. Applies only when interaction dynamics are wired and temper is above zero. | `leakThroughSuppression`, line 706 | Yes |
| The strategy predictor reads suppression capacity reduced by the same factor. | line 800 | Yes |
| Capacity falls after failed uses. A use counts as failed when effectiveness is below 0.4. | `RegulationCapacityModulator` | No. Applies to each strategy by its own outcomes |
| Resource-pool charge: `regulationEffort × 0.15`. | line 648 | **No.** The same charge for every strategy |
| A breakthrough signal when effectiveness is below 0.1, and a failure signal after consecutive declines. | `RegulationMonitor` | No |

Two points follow from the reading.

1. The resource-pool charge is not a cost of suppression. It is the same for every strategy. The leak is the only
   suppression-specific reduction, and it depends on irritation, not on the strategy as such.
2. The code's measure of whether suppression worked is the reduction in felt intensity. The published effect
   that is reliable for suppression is on expression (section 4). A suppression that held the face still and left
   the feeling unchanged would report effectiveness near zero. By the code's definitions that is a failed use
   (below 0.4) that lowers suppression capacity, and below 0.1 it raises a breakthrough signal.

**Citations in the code.** The Javadoc of `handleRegulationResult` gives "Gross 1998: regulation alters the
emotion itself" as the ground for shifting mood on every path. In the 1998 abstract the change in felt emotion is
reported for reappraisal only. The class Javadoc of `EmotionRegulationGenerationPhase` cites Webb, Miles & Sheeran
2012 for "suppressing its expression worked, d = 0.32". That figure pools experiential, behavioural and
physiological outcomes. It is not an effect on felt emotion.

---

## 3. The term, the human measure, and three separations

**What the term does in the model.** Under response modulation the regulated emotion's felt intensity falls by the
reported effectiveness, and mood moves by that fall.

**The human measure it corresponds to.** Self-reported felt emotion (intensity of the target emotion, or negative
or positive affect) during or just after an emotional stimulus, under an instruction to hide expression, compared
with uninstructed viewing, over seconds to minutes.

**Separations kept throughout.**

1. *Instructed laboratory suppression* (seconds to minutes) versus *habitual use* (trait questionnaires) versus
   *daily-life use* (experience sampling, diaries). Only the first is the measure the term corresponds to.
2. *Expressive suppression* (hide what shows) versus *multi-channel suppression* (hide expression and bodily
   reactions) versus *suppression of the experience* (try not to feel) versus *thought suppression*. Only the first
   is the code's response modulation. The 2012 meta-analysis abstract separates them: "suppressing the expression
   of emotion proved effective (d(+) = 0.32), but suppressing the experience of emotion or suppressing thoughts of
   the emotion-eliciting event did not (d(+) = -0.04 and -0.12, respectively)".
3. *Negative* versus *positive* target emotion.

---

## 4. Sources

### A. Negative emotion: instructed expressive suppression against uninstructed viewing

| # | Source | Seen | n and design | Felt-emotion measure | Result for suppression | Quote (where) |
|---|---|---|---|---|---|---|
| A1 | Gross & Levenson (1993). *J Pers Soc Psychol* 64(6), 970–986. DOI 10.1037//0022-3514.64.6.970. PMID 8326473 | Abstract | 43 men, 42 women; disgust film; suppression or no suppression | Self-report; scale not seen | No change | "Suppression had no impact on the subjective experience of emotion." (abstract) |
| A2 | Gross (1998). *J Pers Soc Psychol* 74(1), 224–237. DOI 10.1037//0022-3514.74.1.224. PMID 9457784 | Abstract | 120 participants; disgusting film; reappraisal, suppression or control | Disgust experience; scale not seen | Fall reported for reappraisal only | "reappraisal decreased disgust experience, whereas suppression increased sympathetic activation." (abstract) |
| A3 | Kunzmann, Kupperbusch & Levenson (2005). *Psychol Aging* 20(1), 144–158. DOI 10.1037/0882-7974.20.1.144. PMID 15769220 | Abstract | Young and old adults, n not in abstract; three medical-procedure films; half suppressed and amplified | Self-reported emotion | No change | "Neither suppression nor amplification had effects on self-reported emotion." (abstract) |
| A4 | Roberts, Levenson & Gross (2008). *Int J Psychophysiol* 70, 82–87. DOI 10.1016/j.ijpsycho.2008.06.003. PMID 18621086 | Full text (abstract, method, results, Table 1, discussion) | 160 students in the method section (the abstract says 168), four ethnic groups; between-subjects, suppression n = 81, no suppression n = 79; 62-s amputation film | Disgust, 0–8, after the film | No change. Means 5.3 (SD 2.8) without and 5.1 (SD 2.8) with suppression | "For self-reported disgust, there were no effects for condition, F(1,150) = 0.03, ns" (results) |
| A5 | Goldin, McRae, Ramel & Gross (2008). *Biol Psychiatry* 63(6), 577–586. DOI 10.1016/j.biopsych.2007.05.031. PMID 17888411 | Full text (methods, results, discussion, limitations) | 17 women; within-subject, 10 trials per condition; 15-s disgust films in the scanner; instruction cue "Keep face still" | "How negative do you feel?" 1–5, in the 3 s after each film | **Fall.** Smaller than under reappraisal. Means are in a figure only (not seen) | "Suppression (versus watch-negative) reduced negative emotion experience (t=3.30, p<.005, η2=.41)"; "Reappraisal (versus watch-negative) reduced negative emotion experience (t=4.70, p<.0005, η2=.58)"; "reappraisal produced greater down-regulation of negative emotion experience (t=3.29, p<.005, η2=.40)" (results). "The unexpected decrease in negative emotion may be due to the redirection of attention to control of facial behavior and away from the emotional experience of the negative films." (discussion) |
| A6 | Shiota & Levenson (2009). *Psychol Aging* 24(4), 890–900. DOI 10.1037/a0017896. PMID 20025404 | Full text (method, results, footnote 3) | 144 adults in three age cohorts; within-subject; one suppression trial, always the sixth trial and always the same clip | Disgust, 0–8, after each film | **Fall**, with the authors' own caveat. Reappraisal, analysed separately, gave a similar fall: "Just Watch = 5.08, Reappraise = 4.59; F[1,60] = 8.90, p = .004" | "participants reporting less Disgust in the Suppression condition than in the Just Watch condition (Just Watch = 5.24, Suppress = 4.57; F[1,100] = 10.64, p = .002)" (results). "Note that this effect contradicts the findings of several studies, in which instructed suppression had no effect on target emotion experience. Given that the same film clip was used in all Suppression trials, it is likely that this clip was simply less intense than the clips used in the Just Watch and Reappraise trials" (footnote 3) |
| A7 | Davis, Senghas & Ochsner (2009). *J Res Pers* 43(5), 822–829. DOI 10.1016/j.jrp.2009.06.005 | Full text (introduction, method, results) | 142 recruited; 134 with usable data in four groups (35, 34, 33, 32); then 3 who guessed the hypothesis and 8 who did not follow the instruction were excluded. Between-subjects; a cover story told the "no movement" group to keep facial muscles still, with no mention of emotion | Valence −4 to +4 after each clip | **Fall** for the negative clip: 2.20 (SE .35) with no instructions, 1.04 (SE .43) with no movement | "significantly weaker emotional experience for the no movement group for the negative video clip, F(1,56)=4.330, p=.040, d=.559"; "when including the eight participants who did not follow instructions, the difference ... was still significant, p=.050" (results) |
| A8 | Dan-Glauser & Gross (2011). *Psychophysiology* 48(9). DOI 10.1111/j.1469-8986.2011.01191.x. PMID 21361967 | Full text (abstract, method, results, discussion) | 37 women; within-subject; 8-s pictures; unregulated viewing, expressive suppression and physiological suppression; the expressive instruction includes "Remember that you don't show, but you can feel" | Continuous rating dial during the picture, −100 to +100 | No overall change: −45.51 (SE 1.75) unregulated, −47.14 (1.85) under expressive suppression, −47.58 (1.68) under physiological suppression. A short-lived increase under both | "both regulation strategies trigger a stronger negative feeling than unregulated viewing for a brief period of time, 3.5 s to 5 s after picture onset. The regulation effect was not significant (p=.14)." (results) |
| A9 | Yuan, Liu, Ding & Yang (2014). *PLoS One* 9(5), e97420. DOI 10.1371/journal.pone.0097420 | Full text | 64 Chinese students; between-subjects (control 20, acceptance 21, suppression 23); frustrating arithmetic task | Depressive feeling rated at rest, during the task and in recovery | **Fall**: a smaller rise from rest to task | "a significantly smaller D1 in suppression (M±S.E:0.22±0.22) compared to the control (M±S.E:1.70±0.39) groups (t(41) = 3.427, p = .013)" (results). "Expressive suppression is effective in reducing depressive experiences ... when Chinese people are involved." (abstract) |
| A10 | Vieillard, Harm & Bigand (2015). *Front Aging Neurosci* 7, 11. DOI 10.3389/fnagi.2015.00011 | Full text (method, results, discussion) | 31 younger, 30 older adults; within-subject; music; the free-listening condition always came first | Emotional intensity, 0–9, after each excerpt | **Fall** in younger adults only. The 2018 meta-analysis (table E) codes the same cell as an increase; the conflict is unresolved | "the differential score of emotional intensity was significantly lower from 0 in younger [t(30) = −4.74, p < 0.001] but not in older adults [t(29) = −0.93, p = 0.36]" (results) |
| A11 | Kalokerinos, Greenaway & Denson (2015). *Emotion* 15(3), 271–275. DOI 10.1037/emo0000025. PMID 25286074 | Abstract. Closed everywhere reachable | "Two experiments with over 1,300 participants"; reappraisal, suppression, control | Experience of negative and positive affect; scale not seen | No change | "Suppression did not reduce the experience of either positive or negative emotion relative to the control condition." (abstract) |
| A12 | Cai, Lou, Long & Yuan (2016). *Front Psychol* 7, 1011. DOI 10.3389/fpsyg.2016.01011 | Full text (method, results, discussion) | 68 Chinese students; within-subject blocks | Mood rating, 1–7, at the end of each block | No change | "The results showed no significant main effects or interaction effects (all ps > 0.06)." (results) |
| A13 | Li et al. (2017). *Sci Rep* 7, 13062. DOI 10.1038/s41598-017-12983-3 | Full text | 16 students; within-subject; 5-s pictures | Negative feeling, 1–9, after each picture | No reliable change (numerically lower) | "distraction (4.18 ± 0.53, p = 0.01) but not expressive suppression (4.98 ± 0.48, p = 0.18) was efficient in reducing negative experience compared with free viewing (5.47 ± 0.39)" (results) |
| A14 | Labuschagne, Pedder, Henry, Terrett & Rendell (2020). *Gerontology* 66(1), 74–84. DOI 10.1159/000501584. PMID 31390633 | Abstract | Young and older adults, n not in abstract; amusing and sad films | Self-rated emotional experience | No change | "Expressive suppression did not affect young or older adults' subjective feelings or memory for the stimuli." (abstract) |
| A15 | Balzarotti, Cesana, Biassoni & Ciceri (2020). *Eur J Psychol* 16(4). DOI 10.5964/ejop.v16i4.1947 | Full text (method, results) | 88 participants in 44 same-gender dyads, four conditions (suppression or not; power disparity or equal power); in suppression dyads one member was told to conceal the outward display of emotion during two problem-solving tasks | Emotions felt during the interaction, reported afterwards | No change against uninstructed participants. Against their own partners, instructed participants reported more negative emotion in the power-disparity condition only (Mdiff = 0.61, SE = 0.19, p = .003) | "no difference in negative emotions emerged between instructed and uninstructed participants in either the power disparity, Mdiff = 0.12, SE = 0.22, p = .414, or the equal power condition, Mdiff = 0.18, SE = 0.24, p = .442" (results) |
| A16 | Yan et al. (2022). *Front Psychol* 13, 935007. DOI 10.3389/fpsyg.2022.935007 | Full text | 28 Chinese students; within-subject; 4-s sad pictures | Sadness, 1–9, after each picture | No change: view 4.70 ± 1.60, suppression 4.57 ± 1.50, reappraisal 3.71 ± 1.50 | "there were no significant differences between the expression suppression and view-sad conditions (p = 1.000, p = 1.000). In summary, down-regulation significantly reduced subjective feelings of sadness and arousal, but expressive suppression did not." (results) |
| A17 | Jones, Isaacowitz & Ayduk (online 2024; *Pers Soc Psychol Bull* 52(3), 723–738). DOI 10.1177/01461672241290397. PMID 39503344 | Abstract. The open copy is on a host that is not allowed | Two "high-powered, within-subject" studies; n not in abstract | Negative emotion; scale not seen | **Fall**, against general attempts to down-regulate (Study 1) and against responding naturally (Study 2) | "expressive suppression induces significant decreases in negative emotion relative to one's general attempts to downregulate negative emotion (Study 1) and respond naturally (Study 2)" (abstract) |
| A18 | Butler et al. (2003). *Emotion* 3(1), 48–67. DOI 10.1037/1528-3542.3.1.48. PMID 12899316 | Abstract | Unacquainted pairs of women discussing an upsetting topic; n not in abstract | Regulators' emotional experience; measure not seen | **Worse** (Study 2) | "In Study 2, suppression had a negative impact on the regulators' emotional experience and increased blood pressure in both regulators and their partners." (abstract) |
| A19 | Ben-Naim, Hirschberger, Ein-Dor & Mikulincer (2013). *Emotion* 13(3), 506–519. DOI 10.1037/a0031473. PMID 23398585 | Abstract | 127 couples; conflict discussion; one partner told "to refrain from expressing emotions" | Negative affect; scale not seen | **Rise** | "suppression increased, and positive mindset decreased cardiovascular arousal and negative affect." (abstract) |

### B. Positive emotion: instructed expressive suppression against uninstructed viewing

| # | Source | Seen | n and design | Felt-emotion measure | Result for suppression | Quote (where) |
|---|---|---|---|---|---|---|
| B1 | Gross & Levenson (1997). *J Abnorm Psychol* 106(1), 95–103. DOI 10.1037//0021-843x.106.1.95. PMID 9103721 | Abstract | 180 women; between-subjects, 90 and 90; sad, neutral and amusing films | Self-reports; scale not seen | **Fall** in amusement. The abstract says nothing about sadness reports | "Suppression diminished expressive behavior in all 3 films and decreased amusement self-reports in sad and amusing films." (abstract) |
| B2 | Dan-Glauser & Gross (2011), as A8 | Full text | 37 women; within-subject; 8-s pictures | Continuous rating dial | **Fall**: 38.49 (SE 2.24) unregulated, 35.65 (2.37) under expressive suppression, 33.92 (2.16) under physiological suppression | "regulation, F(2,72)=7.95, p<.01, ηp2=.18"; "from 1 s after stimulus onset (and until the end of the recorded period) positive feelings are less intense in the regulated conditions" (results) |
| B3 | Korb, Grandjean, Samson, Delplanque & Scherer (2012). *Soc Neurosci* 7(5), 510–524. DOI 10.1080/17470919.2012.667573. PMID 22369232 | Abstract | 22 women; humorous and non-humorous pictures | Funniness ratings of the pictures | No change | "An ES condition, in which participants suppressed their facial reactions, resulted in reduced smiling, without affecting subjective ratings." (abstract) |
| B4 | Ortner & de Koning (2013). *PLoS One* 8(4), e62750. DOI 10.1371/journal.pone.0062750 | Full text (method, results, Tables 1–2, discussion) | 65 students; between-subjects; mildly positive and neutral pictures, 10 s each | Positive affect (happiness, enthusiastic, interested), 0–6, after each run | **Fall in one presentation order only.** Positive pictures: view 3.79 and suppress 2.13 when neutral pictures came first; view 3.15 and suppress 3.39 when positive pictures came first | "Only the difference between suppress and view was significant, when neutral images were presented first, t(18.76) = 3.21, p = .002, participants giving lower positive affect ratings for suppress than view." (results) |
| B5 | Lalot, Delplanque & Sander (2014). *Front Psychol* 5, 243. DOI 10.3389/fpsyg.2014.00243 | Full text | 45 participants; within-subject; positive film clips | Valence judgments on a 600-point axis (300 = neutral) | No change: suppression M = 476.3 (SD 94.18), control M = 461.5 (SD 81.3) | "Orthogonal contrasts found no difference between ... suppression and control condition, t <1, n.s." (results) |
| B6 | Kalokerinos et al. (2015), as A11 | Abstract | Over 1,300 participants | Experience of positive affect | No change | "This finding provides evidence against the assumption that expressive suppression reduces the experience of positive emotion." (abstract) |
| B7 | Davis et al. (2009), as A7 | Full text | As A7 | Valence −4 to +4 | No reliable change: 2.34 (SE .27) and 2.22 (SE .33) | "a non-significant trend in the same direction for the positive video clip" (results) |
| B8 | Wang, Chen & Han (2017). *Front Psychol* 8, 1921. DOI 10.3389/fpsyg.2017.01921 | Full text (method, ratings, discussion). The reported degrees of freedom look odd for N = 120 | 120 Chinese students; strategy between-subjects | Arousal and valence ratings of each picture | **Fall in arousal ratings** for positive and neutral pictures; none for negative pictures | "Arousal ratings in the passive viewing condition (4.37 ± 1.35) were significantly higher than in the expressive suppression condition (3.65 ± 1.05, p < 0.001) in the trials featuring positive and neutral pictures. However, for negative pictures, there was no difference in arousal ratings between the passive viewing (6.26 ± 0.44) and expressive suppression (6.52 ± 0.48) conditions." (results) |
| B9 | Labuschagne et al. (2020), as A14 | Abstract | Young and older adults; amusing films | Self-rated experience | No change | As A14 |
| B10 | Balzarotti et al. (2020), as A15 | Full text | 88 in 44 dyads | Positive emotions felt during the interaction | No change against uninstructed participants. Against their own partners, instructed participants reported less positive emotion in the equal-power condition only (Mdiff = 0.70, SE = 0.24, p = .006) | "no significant differences emerged in positive emotional experience between instructed and uninstructed participants (H2a) in either the power disparity, Mdiff = 0.03, SE = 0.29, p = .907, or the equal power conditions, Mdiff = 0.32, SE = 0.29, p = .278" (results) |

### C. Multi-channel suppression (expression and bodily reactions), 8-s pictures, one laboratory

These use an instruction such as "do not let the emotion affect your face and physiological reactions". It is
close to, but wider than, the code's response modulation.

| # | Source | Seen | n and design | Result for felt emotion | Quote (where) |
|---|---|---|---|---|---|
| C1 | Dan-Glauser & Gross (2013). *Emotion* 13(5), 832–842. DOI 10.1037/a0032672 | Full text (abstract, methods, Tables 1 and 3, discussion). Study 1 is the same data as A8 | Study 2: 37 women; within-subject | Negative: no change, −33.96 (SE 2.51) unregulated, −35.27 (2.92) suppressed, F(2,66) = 0.65, p = .51. Positive: 24.68 (1.95) unregulated, 22.67 (2.03) suppressed, not marked as different | "people generally succeed in reducing their emotional expressivity ... but the negative experience is often not affected" (discussion) |
| C2 | Thuillard & Dan-Glauser (2020). *BMC Psychol*. DOI 10.1186/s40359-020-00495-1 | Full text | 65 participants; within-subject | Negative: **small rise**, main effect F(1,64) = 4.09, p = .047. Positive: no main effect, F(1,64) = 0.70, p = .41; briefly higher at 1–2 s | "Not using Suppression triggered a negative feeling of 40.76 points (Standard Error of Mean = SEM = 2.2), while attempting it increased the negative experience to 42.26 points (SEM =2.2)." (results) |
| C3 | Trentini & Dan-Glauser (2025a). *J Pers* 93(2), 463–488. DOI 10.1111/jopy.12948 | Full text (method, Table 3, results, discussion) | 102 participants; within-subject | Negative: no change, difference index −0.002 for suppression and 8.28 for reappraisal. Positive: −0.61 for suppression and −5.27 for reappraisal. In one personality cluster (n = 30) suppression strengthened negative feeling, t(29) = 2.57, p = 0.016 | "suppression had no influence in decreasing experience in front of negative pictures"; "Suppression behaved similarly to what observed for negative viewing, without triggering either an increase or a decrease in the positive experience." (discussion) |
| C4 | Trentini & Dan-Glauser (2025b). *BMC Psychol*. DOI 10.1186/s40359-025-02873-z | Full text | 103 analysed of 152 tested | Negative: **small rise**. Positive: no change | "Suppression resulted significantly counterproductive by triggering more negative experience, t(102) = -2.98, p = .004, d = 0.13"; positive: "nor suppression, t(102) = 1.60, p = .113, d = 0.16 were significantly impacting positive experience" (results) |

### D. Different manipulations, or no uninstructed control (count neither for nor against)

| # | Source | Seen | What it measured | Result |
|---|---|---|---|---|
| D1 | Dunn, Billotti, Murphy & Dalgleish (2009). *Behav Res Ther*. DOI 10.1016/j.brat.2009.05.007 | Full text | 89 participants; suppression "of both felt and expressed affect" against acceptance and a control | Fear during the film 33.35 (control) and 18.25 (suppress). The authors note "there may be different consequences associated with suppression of expression alone versus suppression of both felt and expressed affect" |
| D2 | Hofmann, Heering, Sawyer & Asnaani (2009). *Behav Res Ther*. DOI 10.1016/j.brat.2009.02.010 | Full text | 202 volunteers; speech task; reappraisal, suppression or acceptance; no uninstructed group | "the Suppression group reported more anxiety than the Reappraisal group" |
| D3 | Campbell-Sills, Barlow, Brown & Hofmann (2006). *Behav Res Ther* 44(9), 1251–1263. DOI 10.1016/j.brat.2005.10.001. PMID 16300723 | Abstract | 60 patients with anxiety and mood disorders; a rationale to suppress emotions or to accept them; no uninstructed group | "both groups reported similar levels of subjective distress during the film"; the suppression group "showed increased heart rate" |
| D4 | Szasz, Szentagotai & Hofmann (2011). *Behav Res Ther* 49(2), 114–119. DOI 10.1016/j.brat.2010.11.011. PMID 21185551 | Abstract | 73 students with at least moderate state anger; reappraise (24), suppress (24) or accept (25); no uninstructed group | "Reappraisal was more effective at reducing anger than attempts to suppress or accept it." |
| D5 | Olatunji, Berg & Zhao (2017). *Cogn Emot* 31(2), 403–410. DOI 10.1080/02699931.2015.1110117. PMID 26563997 | Abstract | 95 participants; fear or disgust video; reappraisal or suppression; no uninstructed group | Disgust: "significantly less emotional distress ... for those that reappraised compared to those that suppressed". Fear: no difference |
| D6 | Murakami et al. (2015). *PLoS One*. DOI 10.1371/journal.pone.0128005 | Full text | Suppression of the experience ("remain calm and to diminish any subjective feelings") | Not expressive suppression; set aside |
| D7 | Peters, Overall & Jamieson (2014). *Int J Psychophysiol* 94(1), 100–107. DOI 10.1016/j.ijpsycho.2014.07.015. PMID 25109434 | Abstract | Dyads; suppress against express; no uninstructed group | "Emotional suppressors found the task more uncomfortable and intense" |
| D8 | Anderson, Li, Han & Losin (2021). *Cogn Affect Behav Neurosci* 21(2), 292–310. DOI 10.3758/s13415-021-00873-1. PMID 33759062 | Abstract | 60 participants; a brain-activity signature of negative emotion, not a report of feeling | Suppression "reduced neural representations of negative emotion only" |
| D9 | Coles, Larsen & Lench (2019). *Psychol Bull* 145, 610–651. DOI 10.1037/bul0000194 | Abstract | Facial-feedback meta-analysis, 286 effect sizes from 138 studies; a neighbouring manipulation | "the overall effect of facial feedback was significant but small" |

### E. Meta-analyses and reviews

| # | Source | Seen | What it pooled | Result |
|---|---|---|---|---|
| E1 | Webb, Miles & Sheeran (2012). *Psychol Bull* 138(4), 775–808. DOI 10.1037/a0027600. PMID 22582737 | **Abstract only.** The table by type of outcome measure was not seen | 306 experimental comparisons; experiential, behavioural and physiological outcomes together | Response modulation d+ = 0.16. "suppressing the expression of emotion proved effective (d(+) = 0.32), but suppressing the experience of emotion or suppressing thoughts of the emotion-eliciting event did not (d(+) = -0.04 and -0.12, respectively)". **k, n, effect size and CI for experiential outcomes of expressive suppression: not seen** |
| E2 | Brady, Kneebone, Denson & Bailey (2018). *PeerJ* 6, e6051. DOI 10.7717/peerj.6051 | Full text (abstract, methods, Table 1, results, discussion) | Instructed regulation against a "no regulation" or "just watch" control in young and older adults; 156 comparisons from 11 studies; positive g means reactivity fell | Subjective outcomes of expression suppression: young "(g = 0.04, 95% CI [−0.12–0.21])", older "(g = 0.10, 95% CI [0.01–0.21])". Behavioural outcomes: young g = 0.58 [0.41–0.74], older 0.52 [0.38–0.66]. Table 2, both age groups together: response modulation (suppression and enhancement), subjective, 34 effect sizes, g = 0.12 [0.03–0.22]; behavioural, 30, g = 0.57 [0.47–0.67]; physiological, 30, g = 0.05 [−0.04–0.14]; cognitive change (reappraisal-type strategies), subjective, 24 effect sizes, g = 0.33 [0.19–0.47]. The number of suppression comparisons is not stated; Table 1 lists 14 suppression and 3 enhancement rows per age group (my count), which matches the 34 in Table 2. Per-comparison values for young adults in Table 1: negative stimuli 0.18, −0.49, 0.42, 0.19, 0.21, −0.21, −0.01, −0.22, −0.03; positive stimuli 0.92, 0.25, 0.15, −0.23, −0.16. Valence was tested only for response modulation as a whole (suppression and enhancement together): young, positive g = 0.15 [−0.18–0.48], negative g = 0.11 [−0.11–0.34]. Stimulus type, same pooling: young, pictures g = 0.41 [0.11–0.71], films g = 0.01 [−0.17–0.20]. "young adults used expressive enhancement successfully (g = 0.48), but not expressive suppression (g = 0.04)" (abstract) |
| E3 | Zaehringer, Jennen-Steinmetz, Schmahl, Ende & Paret (2020). *Front Psychol* 11, 470. DOI 10.3389/fpsyg.2020.00470 | Full text (methods, Tables, discussion) | Psychophysiology of down-regulating negative emotion; all kinds of suppression pooled | See section 7 |
| E4 | Tyra, Fergus & Ginty (2024). *Health Psychol Rev* 18(2), 396–420. DOI 10.1080/17437199.2023.2251559. PMID 37648224 | Abstract | Suppression and physiological responses to laboratory stress tasks; 24 studies | See section 7 |
| E5 | Gross (2002). *Psychophysiology* 39, 281–291. DOI 10.1017/s0048577201393198 | Abstract (review) | Narrative review | "suppression decreases behavioral expression, but fails to decrease emotion experience, and actually impairs memory. Suppression also increases physiological responding for suppressors and their social partners." |
| E6 | Troy, Willroth, Shallcross, Giuliani, Gross & Mauss (2023). *Annu Rev Psychol*. DOI 10.1146/annurev-psych-020122-041854 | Full text (section "Response Modulation") | Narrative review | "A meta-analysis of experimental studies reveals a large effect size of expressive suppression on expressive behavior but no consistent effect on the experience of negative affect (Webb et al. 2012)." |
| E7 | Peña-Sarrionandia, Mikolajczak & Gross (2015). *Front Psychol* 6, 160. DOI 10.3389/fpsyg.2015.00160 | Full text (the paragraph on suppression) | Narrative passage in a meta-analysis on another topic | "While it does decrease the observable emotion, suppression rarely changes the negative emotion experience (although it may decrease positive emotion)." |
| E8 | Dörfel, Gärtner & Scheffel (2020). *Front Behav Neurosci* 14, 128. DOI 10.3389/fnbeh.2020.00128 | Full text (introduction) | Secondary description of E1 | "Expressive suppression proved to be effective in the regulation of emotional experiences and behavioral, but not physiological responses (Webb et al., 2012)." **This contradicts E6's description of the same source.** |

Two further secondary descriptions of E1, both seen in full text of the citing paper: Brady et al. 2018, "The
subjective and behavioral data closely align with Webb, Miles & Sheeran's (2012) analysis of a primarily younger
cohort. However, unlike the current study, Webb et al. found that response modulation strategies had a small
negative effect on physiological outcomes"; Wilms, Lanwehr & Kastenmüller 2020 (DOI 10.3389/fpsyg.2020.00877),
"distraction and expressive suppression effectively decrease the experience and the expression of emotions,
respectively (Webb et al., 2012)".

### F. Habitual and daily-life use (a different measure from the term)

| # | Source | Seen | Design | Result |
|---|---|---|---|---|
| F1 | Gross & John (2003). *J Pers Soc Psychol* 85(2), 348–362. DOI 10.1037/0022-3514.85.2.348 | Abstract | Habitual use, questionnaire | "suppressors experience and express lesser positive emotion, yet experience greater negative emotion" |
| F2 | Brans, Koval, Verduyn, Lim & Kuppens (2013). *Emotion* 13(5), 926–939. DOI 10.1037/a0032400. PMID 23731436 | Abstract | Two experience-sampling studies, Ns = 46 and 95 | "Suppression and rumination were associated with increases in NA and decreases in PA" |
| F3 | Pauw et al. (2022). *Affect Sci*. DOI 10.1007/s42761-022-00123-8 | Full text | Two experience-sampling studies | Study 1 (N = 179): suppression predicted positive affect b = −0.81 (SE 0.19) [−1.19, −0.43] and negative affect b = 1.28 (0.17) [0.96, 1.61]. Study 2 (N = 123): "suppression and social sharing were not associated with changes in momentary valence." |
| F4 | Nezlek & Kuppens (2008). *J Pers* 76(3), 561–580. DOI 10.1111/j.1467-6494.2008.00496.x. PMID 18399953 | Abstract | Daily diary, about three weeks | "suppressing positive emotions was associated with decreased positive emotion, self-esteem, and psychological adjustment, and increased negative emotions" |
| F5 | Cameron & Overall (2018). *Emotion* 18(4), 465–480. DOI 10.1037/emo0000334. PMID 28569538 | Abstract | Daily and interaction-level reports | Suppression went with "greater depressed mood, greater fatigue, lower self-esteem, and lower life satisfaction ... \|r's\| = .12-.33" |
| F6 | Boemo, Nieto, Vazquez & Sanchez-Lopez (2022). *Neurosci Biobehav Rev* 139, 104747. DOI 10.1016/j.neubiorev.2022.104747. PMID 35716875 | Abstract. Effect sizes, k and CI not seen | Meta-analysis of experience-sampling and diary studies | "significant large effect sizes in contemporaneous relations between negative affect (NA) and rumination, suppression, and worry"; "a small effect size in the prospective relation between NA and suppression" |
| F7 | Fernandes & Tone (2021). *Clin Psychol Rev* 88, 102068. DOI 10.1016/j.cpr.2021.102068. PMID 34325115 | Abstract | Meta-analysis, k = 41, n = 11,010 | "a significant, negative association between ES and PA (r = -0.158)"; "sample culture-Western: r = -0.16; Eastern: r = 0.003; type of emotion suppressed-Negative: r = 0.18; Positive: r = -0.12" |
| F8 | Soto, Perez, Kim, Lee & Minnick (2011). *Emotion* 11(6), 1450–1455. DOI 10.1037/a0023340. PMID 21707152 | Abstract | 71 European American and 100 Hong Kong Chinese students | "expressive suppression was associated with adverse psychological functioning for European Americans, but not for Chinese participants" |
| F9 | Srivastava, Tamir, McGonigal, John & Gross (2009). *J Pers Soc Psychol* 96(4), 883–897. DOI 10.1037/a0014755 | Full text (abstract, method, discussion) | 278 students across the move to college | "Both components of suppression predicted lower social support, less closeness to others, and lower social satisfaction" |

---

## 5. The evidence against the term, and the evidence for it

The term says: suppressing a negative emotion lowers how strongly it is felt, so mood moves back toward baseline.

### Against

- **Most direct tests find no fall in felt negative emotion.** A1, A3, A4, A8, A11, A12, A13, A14, A15, A16, and
  C1 and C3 for the wider instruction. A4 (N = 160, F = 0.03) and A11 (over 1,300 participants, abstract) are the
  largest.
- **The outcome-specific pooled estimate seen is near zero in young adults** (E2: g = 0.04 [−0.12, 0.21]) beside
  a clear effect on behaviour (g = 0.58).
- **Some tests find a rise**: a transient one in A8, small ones in C2 and C4, and worse experience in
  conversation and conflict (A18, A19, both abstracts).
- **Reappraisal lowers felt negative emotion more than suppression does** in five of the six studies seen that
  compared both with uninstructed viewing on felt negative emotion (A2, A5, A11, A16, C3; the exception is A6),
  in arousal ratings of negative pictures (B8), and in the pooled subjective estimates of E2 (g = 0.33 for
  reappraisal-type strategies, 0.12 for response modulation as a whole). The code treats the two alike.
- **Reviews written or co-written by the author of the process model say the same**: E5 (abstract), E6 and E7
  (full text).
- **Three of the five full-text reports of a fall carry a caveat.** In A5 the authors call the fall "unexpected"
  and suggest attention moved to the face. In A6 the authors attribute it to a weaker clip. In A10 the comparison
  condition always came first, and the 2018 meta-analysis codes the same result in the opposite direction.

### For

- **Six reports of a fall**: A5, A6, A7, A9, A10 (full text) and A17 (abstract; two within-subject studies
  described as high-powered, one of them against responding naturally).
- **Older adults**: a small pooled fall, g = 0.10 [0.01, 0.21] (E2).
- **The 2012 meta-analysis may support a small fall.** Its table by outcome type was not seen, and two papers
  that cite it describe it in opposite ways (E6 against E8). Until it is read this cannot be counted on either
  side.
- **Possible conditions for a fall**, each resting on a single study or on my reading of the set, not on a test:
  a rating made straight after each short clip in a within-subject design (A5, A6, A17; the abstract of A17 itself
  points to the lack of within-subject controls in earlier work); covert inhibition of the face with no emotion
  instruction (A7); a long frustrating task in a Chinese sample (A9), although three other Chinese samples show no
  change (A12, A13, A16).

### Positive emotion

- **For a fall**: B1 (abstract), B2 (full text), B4 (one presentation order only), B8 (arousal ratings).
- **Against**: B3, B5, B6, B7, B9, B10, and C1 to C4. B6 states that its result "provides evidence against the
  assumption that expressive suppression reduces the experience of positive emotion".
- Dan-Glauser & Gross 2011 wrote that "In positive emotion contexts, expressive suppression leads to decreased
  positive emotion reports in all studies". The studies in table B dated 2012 and later do not bear that out.

---

## 6. Verdict in the project's labels

| Claim | Label | Basis |
|---|---|---|
| Suppression of a **negative** emotion shifts mood toward baseline (felt negative emotion falls) | **`contested`** | Findings point both ways. No reliable fall: A4, A8, A12, A13, A15, A16 (full text), A1, A3, A11, A14 (abstracts), pooled g = 0.04 in young adults (E2, full text). A fall: A5, A6, A7, A9, A10 (full text), A17 (abstract). A rise: C2, C4 (full text), A18, A19 (abstracts). The weight is on no reliable fall |
| Suppression of a **positive** emotion shifts mood toward baseline (felt positive emotion falls) | **`contested`** | A fall: B2, B4 in part, B8 for arousal (full text), B1 (abstract). No change: B5, B7, B10, C1 to C4 (full text), B3, B6, B9 (abstracts) |
| Suppression lowers **expression** | `published finding`, magnitude seen | E2 (full text): behavioural g = 0.58 [0.41, 0.74] in young adults and 0.52 [0.38, 0.66] in older adults. Every experiment above reports reduced expression where it measured it |
| Suppression lowers felt negative emotion **less than reappraisal does** | `published finding`, direction only | A5 (tested directly), A16, C3 (full text); A2, A11 (abstracts); pooled subjective outcomes in E2 (full text). One study does not show it: A6, where the two falls were similar and were not tested against each other |
| Habitual or daily-life suppression goes with more negative and less positive affect | `published finding`, correlational, about a different measure | Table F. It counts neither for nor against the term |

**Why `contested` and not contradicted.** The project rule removes or reverses a term only on published evidence
against it, read in full, with nothing published for it. Five experiments read in full report a fall in felt
negative emotion, and one abstract reports two more. So the negative-emotion term is `contested` and stays, with
the weight of evidence recorded as against it. The earlier note's "contradicted" for negative emotion and
"published finding (direction only)" for positive emotion were both drawn from fewer sources; on this fuller
reading both are `contested`.

**What would settle it** (process steps 3 to 5 in CLAUDE.md): read the outcome table of the 2012 meta-analysis and
the full texts of A11 and A17; then test, in the scripted pipeline, candidates against the benchmark findings in
section 7.

---

## 7. Candidate findings the model might need to reproduce

These are what the sources report. They are not recommendations.

### Expression and experience

1. Suppression lowers expression by a medium amount (E2).
2. It changes felt negative emotion little or not at all on average, and less than reappraisal does in most
   comparisons (section 5).
3. It can lower coherence between response channels (C1, full text).

### Physiology

| Finding | Source | Seen |
|---|---|---|
| During films, more sympathetic activation of the cardiovascular system with less body movement and slower heart rate | Gross & Levenson 1993: "decreased somatic activity and decreased heart rate, along with increased blinking and indications of increased sympathetic nervous system activity (in other cardiovascular measures and in electrodermal responding)". Gross & Levenson 1997: "increased sympathetic activation of the cardiovascular system" in sad and amusing films, none in the neutral film. Gross 1998 | Abstracts |
| The same in a larger sample: sympathetic composite F(1,150) = 17.25, ηp2 = .10; systolic blood pressure F(1,148) = 4.62; diastolic F(1,148) = 5.93; no effect on skin conductance, respiratory sinus arrhythmia or respiration | Roberts et al. 2008 (A4): "participants in the suppression condition showed greater increases in cardiac interbeat interval, greater increases in sympathetic activation, systolic, and diastolic blood pressure, and greater decreases in general somatic activity" | Full text |
| Shorter cardiac pre-ejection period (more cardiac sympathetic control) under suppression or exaggeration of disgust; no extra electrodermal response | Demaree et al. 2006. *Biol Psychol* 71(1), 90–99. DOI 10.1016/j.biopsycho.2005.02.006 | Abstract |
| Higher blood pressure during embarrassment and recovery; heart rate unchanged | Harris 2001. *J Pers Soc Psychol* 81(5), 886–897. DOI 10.1037//0022-3514.81.5.886 | Abstract |
| Suppressing a startle response also raised sympathetic activation; inhibiting the face in a neutral state did not | Hagemann, Levenson & Gross 2006. *Psychophysiology* 43(1), 104–112. DOI 10.1111/j.1469-8986.2006.00382.x | Abstract |
| With 8-s pictures: lower heart rate, no sympathetic increase, or no physiological effect at all | A8, C2 (heart rate lower, skin conductance unchanged), C3 (no physiological effects) | Full text |
| Pooled, all kinds of suppression of negative emotion: finger temperature k = 10, d = −0.327 [−0.586, −0.067]; mean arterial pressure k = 6, d = −0.338 [−0.554, −0.123]; respiration amplitude k = 9, d = −0.285 [−0.558, −0.012]; heart rate k = 29, d = −0.093 [−0.231, 0.045]; skin conductance level k = 31, d = 0.106 [−0.025, 0.236]; systolic and diastolic pressure k = 8 each, not significant. Negative d means lower under regulation | Zaehringer et al. 2020 (E3), Table 4: "Suppression lowered finger temperature (indicative of increased sympathetic activity), yet also decreased mean arterial pressure and respiration amplitude (indicative of lower sympathetic activity)"; "effects of reappraisal and suppression on autonomic measures were highly inconsistent across studies with rather small mean effect sizes" | Full text |
| Pooled, stress tasks: manipulated suppression, k = 12, "greater physiological stress reactivity compared to controls (Hg = 0.20, 95% CI [0.08, 0.33]), primarily driven by cardiac, hemodynamic, and neuroendocrine parameters"; trait suppression, k = 14, no overall association | Tyra et al. 2024 (E4) | Abstract |
| Pooled, suppression and enhancement together: physiological g = 0.05 [−0.04, 0.14] | Brady et al. 2018 (E2) | Full text |

The physiological cost is clearest for films and social tasks lasting a minute or more. It is absent or reversed
for pictures lasting seconds, and the pooled autonomic effects are small.

### Memory

| Finding | Source | Seen |
|---|---|---|
| Poorer memory for what was seen or heard while suppressing | Richards & Gross 2000. *J Pers Soc Psychol* 79(3), 410–424. DOI 10.1037//0022-3514.79.3.410: "suppression led to poorer memory for the details of the film ... Only suppression led to poorer slide memory." | Abstract |
| Poorer recognition of sad pictures: 0.61 under suppression, 0.68 under viewing | Yan et al. 2022 (A16) | Full text |
| Worse memory when showing the opposite of what is felt | Robinson & Demaree 2007. *Brain Cogn* 63(1), 70–78. DOI 10.1016/j.bandc.2006.08.003 | Abstract |
| **No memory cost** | Ortner & de Koning 2013 (B4): "We found no effect of suppression on either verbal or non-verbal memory, although there was a trend towards reduced verbal memory." Wang et al. 2017 (B8): "No significant differences were reported in the two kinds of memory scores between the expressive suppression and passive viewing groups." | Full text |
| **No memory cost** | Pedder et al. 2016. *Psychol Aging* 31(1), 114–125. DOI 10.1037/a0039985: "Recall of pictures following regulation was similar to the watch condition". Labuschagne et al. 2020 (A14) | Abstracts |

The memory cost appears in the early studies and not in several later ones.

### The social partner

| Finding | Source | Seen |
|---|---|---|
| Disrupted communication, higher blood pressure in the partner, less rapport | Butler et al. 2003 (A18): "Suppression alone disrupted communication and magnified blood pressure responses in the suppressors' partners"; "Suppression also reduced rapport and inhibited relationship formation." | Abstract |
| Less responsiveness, negative partner perceptions and hostile behaviour; weaker for people holding more Asian values | Butler, Lee & Gross 2007. *Emotion* 7(1), 30–48. DOI 10.1037/1528-3542.7.1.30 | Abstract |
| Partners of suppressors showed more threat responses and rated them poor communicators | Peters et al. 2014 (D7) | Abstract |
| More cardiovascular arousal and negative affect in both the suppressor and the unaware partner | Ben-Naim et al. 2013 (A19) | Abstract |
| A higher-power partner working with a suppressing subordinate felt less positive emotion and showed less positive behaviour | Balzarotti et al. 2020 (A15): "managers who interacted with instructed subordinates experienced fewer positive emotions than did managers who interacted with uninstructed subordinates, Mdiff = 0.80, SE = 0.28, p = .005, 95% CI [0.25, 1.35]" | Full text |
| Habitual suppression: less social support, closeness and social satisfaction | Srivastava et al. 2009 (F9) | Full text |
| Pooled: "greater suppression of emotion was significantly associated with poorer social wellbeing, including more negative first impressions, lower social support, lower social satisfaction and quality, and poorer romantic relationship quality" | Chervonsky & Hunt 2017. *Emotion* 17(4), 669–683. DOI 10.1037/emo0000270. 43 papers, 105 effect sizes | Abstract |

### Culture

Three sources report that the costs of suppression are weaker or absent in East Asian samples or for people
holding Asian values: Fernandes & Tone 2021 (F7), Soto et al. 2011 (F8), Butler et al. 2007 (all abstracts). One
experiment in a Chinese sample reports a fall in felt negative emotion (A9); three do not (A12, A13, A16).

---

## 8. Not confirmed

- **The 2012 meta-analysis by outcome type.** k, n, effect size and CI for the effect of expressive suppression on
  experiential outcomes, and any split by valence, were not seen. Papers citing it disagree on what it shows (E6
  against E8).
- **Full texts not obtained**: Gross & Levenson 1993 and 1997, Gross 1998 and 2002, Gross & John 2003, Kunzmann
  et al. 2005, Demaree et al. 2006, Korb et al. 2012, Kalokerinos et al. 2015, Jones et al. 2024, Butler et al.
  2003 and 2007, Brans et al. 2013, Labuschagne et al. 2020, Fernandes & Tone 2021, Boemo et al. 2022, Tyra et
  al. 2024. For these, sample details, scales, means and effect sizes beyond the abstract are not seen.
- **Whether sadness reports changed in Gross & Levenson 1997.** The abstract reports amusement only. Dan-Glauser
  & Gross 2011 and Davis et al. 2009 describe the study as showing no effect on negative experience (secondary).
- **The sizes of the falls in A17** (Jones et al.), its sample sizes, and whether Study 2's control was
  uninstructed viewing in the same sense as the other studies.
- **The means in Goldin et al. 2008.** They are in a figure. Only the test statistics were seen.
- **The direction of the Vieillard et al. 2015 result for younger adults.** The paper's text reports a fall; the
  2018 meta-analysis codes the same cell as g = −0.49, an increase.
- **Demaree et al. 2006, own self-report result.** The abstract's sentence that people "report a similar
  subjective emotional experience" describes earlier research.
- **Lohani & Isaacowitz 2014** (*Cogn Emot* 28(4), 678–697, DOI 10.1080/02699931.2013.853648) and **Phillips et
  al. 2008** (*J Gerontol B* 63(3), P138–145, DOI 10.1093/geronb/63.3.p138): the abstracts give no suppression
  result for felt emotion. The 2018 meta-analysis codes them at g = 0.21 and 0.19 for young adults (secondary).
- **Older studies known only from other papers' reference lists**: Bush et al. 1989, Duclos & Laird 2001, McCanne
  & Anderson 1987, Magai et al. 2006, Zuckerman et al. 1981, Richards & Gross 1999 and 2006, Reynaud et al. 2012.
  No record or abstract was retrieved for these.
- **Boemo et al. 2022**: effect sizes, k and confidence intervals for suppression. The abstract gives verbal size
  labels only.
- **Any pooled estimate of felt emotion under suppression split by negative and positive target emotion.** None
  was found.
- The file `docs/research/provenance-register.yaml` named in CLAUDE.md is absent from this checkout, so the
  term's current register entry was not read.

---

## 9. Blocked hosts that would have helped

| Host | What happened | What it would have given |
|---|---|---|
| `pmc.ncbi.nlm.nih.gov` | Nine article pages loaded, then a reCAPTCHA page. Not used further | Author manuscripts of Tyra et al. 2024, Lohani & Isaacowitz 2014, Anderson et al. 2021 |
| `www.sciencedirect.com` | 403, "There was a problem providing the content you requested". One attempt | The open-access text of Boemo et al. 2022 |
| `journals.sagepub.com` | Cloudflare challenge | The publisher page of Jones et al. 2024 (OpenAlex lists its only open copy on another host) |
| `onlinelibrary.wiley.com` | Cloudflare challenge | Publisher pages of the Wiley journals cited here (*Psychophysiology*, *Journal of Personality*) |
| `core.ac.uk` | Cloudflare challenge | A search for repository copies of the 2012 meta-analysis |
| `europepmc.org` (web pages) | Cloudflare challenge. The REST service at `www.ebi.ac.uk` worked and supplied all open-access full texts | Author manuscripts outside the open-access subset |
| `api.semanticscholar.org` (snippet search) | HTTP 429 on three attempts | Sentences quoting the 2012 outcome table |
| Not on the allowed list, not requested: `sro.sussex.ac.uk`, `figshare.com`, `researchgate.net` | Listed as holding copies of the 2012 meta-analysis | The outcome table |
| Not on the allowed list, not requested: `escholarship.org` | Listed as holding the open copy of Jones et al. 2024 | Full text of A17 |

---

## 10. How the search was done

- Date: 2026-12-13. Queries held bibliographic terms only.
- Discovery: web search; PubMed (eutils); Europe PMC REST search, including full-text search of the open-access
  subset; OpenAlex records and open-access locations.
- Reading: nine PMC article pages through the browser helper (A4, A5, A6, A7, A8, C1, D1, D2, F9); open-access
  full-text XML from Europe PMC for the rest of the full texts; PubMed abstracts for everything marked "Abstract".
- Copies of what was read are kept in the session scratchpad, not in the repository.
