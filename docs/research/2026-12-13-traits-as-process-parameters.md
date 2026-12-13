# Traits as process parameters: what the literature supports, and how a correlation becomes a coefficient

Date: 2026-12-13

This note is about foundations. The cognitive pipeline turns personality facets (scores in [0,1], neutral 0.5)
into per-character process parameters with terms of the form `parameter = base x (1 + coefficient x (facet - 0.5))`.
Some terms have a confirmed source and many do not. The note asks six general questions about that practice and
answers each from sources read in this session: whether traits correspond to process parameters at all (Q1),
which published theories say they do (Q2), how big such effects usually are and how a published correlation
turns into a coefficient (Q3), whether leaving a term at zero is a neutral choice (Q4), what is assumed when a
between-person finding is used as a within-person mechanism (Q5), and how a model of this kind should be tested
(Q6). No code was changed. No coefficient value is recommended anywhere in this note; Q3 gives a formula, the
assumptions behind it and the list of things that would have to be known.

## How to read this note

**What "seen" means.** Every source was searched for and read in this session; nothing is cited from memory.
The `Seen` column says what was read:

- `FT` - full text; the sections read are named;
- `abs` - the abstract only (from OpenAlex, Europe PMC, PubMed or Semantic Scholar records);
- `rec` - the bibliographic record only (title, authors, year, DOI); no claim is taken from such a source;
- `restated in X` - the content was seen only as another paper, read in this session, reports it.

A sample size or an effect size is given only where it was seen; otherwise the table says "not seen". Quotes are
verbatim. `[...]` marks an omission, `[sic]` an error that is in the index record or the source, and `[-]` a
hyphen lost at a line break in a PDF. Where a source prints statistics in a mathematical font, the numbers are
given in plain letters outside the quotation marks.

**How sources were reached.** OpenAlex, Crossref, Semantic Scholar, Europe PMC and the NCBI E-utilities service
for records, abstracts and PMC full texts; arXiv for preprints; a browser for publisher and PMC pages. The
fetched texts are kept in the session scratchpad, not in the repository.

**What could not be read.** Most publisher sites showed a browser challenge or a block page and were left alone
(list at the end). The consequence is that several classics are known here only from their abstracts, and a few
only from the record or from a later paper that restates them. The section Not confirmed at the end lists every such item.

**Quote check.** After writing, every quoted fragment in this note was compared by script with the saved text of
its source (whitespace, quotation marks and dash characters normalised). The section Not confirmed says what the
check covered.

**A source about a different measure counts neither for nor against a claim.** Each row says what was measured.
This matters throughout: most published numbers are for Big Five neuroticism or extraversion measured by short
questionnaires, not for the PID-5 facets the engine uses.

**Labels.** Each implication for the project carries one of four labels: `published model`, `published finding
(direction only)`, `first-principles argument`, or `open`. Where a magnitude was seen, the text says for which
measure and sample; the label stays "direction only" unless the magnitude is for the quantity the engine uses.
Where published findings disagree, the text says so; in the register's terms such a term would be `contested`.

**What in the code was looked at (read only).** `CognitiveDerivationEngine.deriveAppraisalWeights` and its helper
`term(...)`, which adds `coefficient x (facet - 0.5)` to a base of 1.0, and `clampAppraisal`, which limits the
result to [0.5, 1.5]. For example, `negativeReactivity` is 1.0 plus Anxiousness 0.5, Emotional Lability 0.5,
Hostility 0.3 and Depressivity 0.2 (each times the centred facet), and `positiveReactivity` is 1.0 plus Anhedonia
-0.5 and Withdrawal -0.3. The same file also has centred-facet terms that are added to bipolar mood axes, to
thresholds and to quantities with units such as days; Q3 treats both kinds. The Javadoc there already says that
the cited works support directions only and that "every magnitude" is a design choice. The register file named in
CLAUDE.md (`docs/research/provenance-register.yaml`) is not in this checkout, so nothing here is taken from it.

## The six answers in brief

| Question | Short answer | Strongest caution |
|---|---|---|
| Q1. Do traits correspond to process parameters? | Yes in form: people differ reliably in resting level, in how strongly affect moves with events and in how fast it returns, and neuroticism goes with stronger negative reactions to daily stressors in every diary study seen. | Most of what dynamic measures say about a person is already in their mean level; personality explained 10 to 18 percent of between-person differences in a dynamic parameter where that was reported; for learning-rate-type parameters a flagship trait link was not reproduced. |
| Q2. Are there theories in which traits are parameters? | Yes, at least six families. The architecture choice is a published model form. | In every case seen the trait-to-parameter numbers were asserted or set by the modeller; the only fitted pieces are per-person dynamics estimated from diaries and one questionnaire-to-questionnaire regression. No table of fitted coefficients exists to copy. |
| Q3. How big, and how does r become a coefficient? | Typical correlations are about .2; the conversion is `c = rho x CV / sigma_F`. | The formula needs four quantities that are almost never reported together, and a deterministic term cannot reproduce both the trait slope and the human spread at once. |
| Q4. Is zero neutral? | No. Zero is a claim that characters do not differ on that pathway, and exact nulls are rare. | The same literature says an unsupported direction is close to a coin toss; a wrong-signed or over-large term is worse than none. |
| Q5. Between-person findings as within-person mechanisms | Not licensed in general. The project's weaker assumption (same process for everyone, different parameter values) is defensible for some designs and not for others. | A trait's correlation with a level or an outcome says nothing about which parameter carries it. |
| Q6. How to test | Against a fixed list of robust patterns the model must reproduce, with predictions written first, plus human-rated believability with ablations. | A good fit persuades nobody; LLM questionnaire answers are fragile; LLM samples compress variance and inflate effects. |

## Q1. Do stable personality traits correspond to differences in process parameters of emotion and cognition?

**Answer.** Yes in form, modestly in size, and unevenly across traits. People differ reliably in a small set of
affect-process parameters (a resting level, how strongly affect is moved by events, how quickly it returns);
those differences are fairly stable over years; and higher neuroticism went with a stronger negative-affect
response to daily stressors in every diary study seen (largest value seen: r = 0.325 between neuroticism and a
person's stressor slope). The cautions are as strong as the support: most of what dynamic measures tell us about
a person is already carried by their mean level, on bounded scales variability is mechanically tied to the mean,
personality explained a minority of the between-person differences in any dynamic parameter where that was
reported, and for cognitive-computational parameters the trait links seen are small, rest on unreliable task
measures, and one flagship result was not reproduced in eight experiments.

### Q1 sources A: formal models in which each person has their own process parameters

| Source | DOI | Seen | Sample | Verbatim quote (where) |
|---|---|---|---|---|
| Kuppens, Oravecz & Tuerlinckx (2010). Feelings change: Accounting for individual differences in the temporal dynamics of affect. J Pers Soc Psychol 99(6), 1042-1060 | 10.1037/a0020962 | abs | two experience-sampling studies; n not seen | "It is hypothesized that individuals are characterized by an affective home base, a baseline attractor state around which affect fluctuates." and "Individual differences in these 3 processes--affective home base, variability, and attractor strength--are proposed to underlie individual differences in affect dynamics." The model was "empirically evaluated by means of a diffusion modeling approach in 2 extensive experience-sampling studies" and the findings "illuminate how the key processes are related to personality and emotion dispositions" (abstract; no numbers there). |
| Oravecz, Tuerlinckx & Vandekerckhove (2011). A hierarchical latent stochastic differential equation model for affective dynamics. Psychol Methods 16(4), 468-490 | 10.1037/a0024375 | abs | not seen | "A particularly novel contribution is that in principle all parameters of the stochastic process (not only the mean but also its variance and the regulatory parameters) are allowed to differ between individuals." and "Both time-invariant and time-varying covariates can be included to investigate sources of individual differences." (abstract) |
| Sosnowska, Kuppens, De Fruyt & Hofmans (2019). A dynamic systems approach to personality: The Personality Dynamics (PersDyn) model. Pers Individ Dif 144, 11-18 | 10.1016/j.paid.2019.02.013 | abs | not seen | "three model parameters: baseline personality, reflecting the stable set point around which one's states fluctuate, personality variability, or the extent to which one's personality states fluctuate across time and situations, and personality attractor force, pertaining to the swiftness with which deviations of one's baseline are pulled back to the baseline." (abstract) |
| Sosnowska, De Fruyt & Hofmans (2019). Relating Neuroticism to Emotional Exhaustion: A Dynamic Approach to Personality. Front Psychol 10:2264 | 10.3389/fpsyg.2019.02264 | FT (model description, Method, Results) | 106 people, 3,207 observations (experience sampling); 163 undergraduates (laboratory) | The third parameter is "the swiftness with which they return to their baseline once they deviated from it"; among the three parameters "only baseline and variability were significantly correlated (r = 0.47, p < 0.01)" (Results). |
| Loossens, Mestdagh, Dejonckheere, Kuppens, Tuerlinckx & Verdonck (2020). The Affective Ising Model: A computational account of human affect dynamics. PLoS Comput Biol 16(5), e1007860 | 10.1371/journal.pcbi.1007860 | FT (Abstract, model description, Discussion) | two experience-sampling studies; one of "200 participants" | "each individual has her own affect distribution that is determined by his unique free energy function" (model description); "Controlled experiments which involve large and objectively quantifiable input are therefore a good way to validate affect models." (Discussion). The abstract says the model was compared with vector-autoregressive benchmarks and by leave-one-out cross-validation. |
| Wirth, Voß, Radev & Rothermund (2026). Modeling intraindividual variability in affect (MIVA): Formalized theoretical approach, computational model, and parameter recovery study. Behav Res Methods 58(9), 242 | 10.3758/s13428-026-03122-w | FT (Introduction, model); abs | simulation and parameter-recovery study; no human data fitted | "Affective reactivity encompasses individual differences in the extremity of short-term changes in affective experience caused by situational changes"; "Individuals with high affect regulation show a steep and fast decline of affective reactions." A third per-person parameter, called "anchoring", is the typical affect when nothing is happening (Introduction). |

### Q1 sources B: traits and dynamic parameters, findings that support a link

| Source | DOI | Seen | Sample | Verbatim quote (where) |
|---|---|---|---|---|
| Bolger & Schilling (1991). Personality and the Problems of Everyday Life: The Role of Neuroticism In Exposure and Reactivity to Daily Stressors. J Pers 59(3), 355-386 | 10.1111/j.1467-6494.1991.tb00253.x | abs | 339 people, daily reports for 6 weeks | "Subjects were 339 persons who provided daily reports of minor stressful events and mood for 6 weeks. Exposure and reactivity to these minor stressors explained over 40% of the distress difference between high- and low-neuroticism subjects. Reactivity to stressors accounted for twice as much of the distress difference as exposure to stressors." (abstract) |
| Suls, Green & Hillis (1998). Emotional Reactivity to Everyday Problems, Affective Inertia, and Neuroticism. Pers Soc Psychol Bull 24(2), 127-136 | 10.1177/0146167298242002 | abs | community men, several reports a day for 8 days; n not seen | "persons scoring high in neuroticism were more reactive to stressors and were more distressed by recurrent problems"; but "New problems affected everyone comparably."; on carry-over of bad mood, "This lag effect tended to be stronger among more neurotic individuals." (abstract) |
| Leger, Charles, Turiano & Almeida (2016). Personality and Stressor-Related Affect. J Pers Soc Psychol 111(6), 917-928 | 10.1037/pspp0000083 | FT (Method, Results, Tables 1-5, Discussion, limitations) | N=2022 enrolled; Study 1 analyses "based on the 1750 participants with complete data"; Study 2 used the 1,814 who reported a stressor; eight daily telephone interviews | "neuroticism accounting for 16% of the between-person variance"; "conscientiousness accounts for 11% of the between-person variance in stressor-related negative affect. Extraversion accounted for 8%, and openness to experience accounted for 5%"; traits entered together: "accounting for 18% of the between-person variance" (Results). Table 4 gives the correlation of each trait with the person's stressor slope for negative affect: neuroticism 0.325, conscientiousness -0.197, extraversion -0.159, openness -0.120, agreeableness -0.045 (significance marks were lost in the saved text). |
| Howland, Armeli, Feinn & Tennen (2017). Daily Emotional Stress Reactivity in Emerging Adulthood: Temporal Stability and its Predictors. Anxiety Stress Coping 30(2), 121-132 | 10.1080/10615806.2016.1228904 | FT (Method, Results, Tables 1, 3, 4, Discussion) | 540 undergraduates, 30-day diary each year for four years; "a total of 43,417 person days" | "Stability was fairly strong as evidenced by high correlations among the slopes from adjacent waves (r12 = .70, r23 =.70, r34 = .62)."; "These stress-negative affect slopes (i.e., stress-reactivity) were stronger in the positive direction for individuals high in mean levels of neuroticism and negative life events"; "yearly shifts in neuroticism were associated with shifts in stress-reactivity in the positive direction" (Results, Discussion). |
| Mader, Arslan, Schmukle & Rohrer (2023). Emotional (in)stability: Neuroticism is associated with increased variability in negative emotion after all. Proc Natl Acad Sci 120(23), e2212154120 | 10.1073/pnas.2212154120 | FT (Abstract, Results, Discussion, Methods) | 13 longitudinal data sets, 2,518 individuals | "in Bayesian censored location-scale models, we found a consistent positive association between neuroticism and negative emotional variability" with an "overall effect of b = 0.10 [0.07; 0.13]"; "an individual with low (−1 SD) neuroticism would exhibit an SD of 0.9, whereas an individual with high (+1 SD) neuroticism would exhibit an SD of 1.1." For the mean level the same models give "b = 0.25 [0.19; 0.30]" (Results). |
| Wenzel & Kubiak (2020). Neuroticism may reflect emotional variability when correcting for the confound with the mean. Proc Natl Acad Sci 117(52), 32857-32858 | 10.1073/pnas.2017910117 | FT (letter) | re-analysis of the Kalokerinos data below | "emotional variability provides unique information about neuroticism above and beyond mean emotion."; predicting neuroticism from both, the relative variability gave "β = 0.10, 95% [0.05, 0.15]" and the mean "β = 0.27, 95% [0.21, 0.33]". |
| Eid & Diener (1999). Intraindividual variability in affect: Reliability, validity, and personality correlates. J Pers Soc Psychol 76(4), 662-676 | 10.1037/0022-3514.76.4.662 | abs | not seen | "intraindividual variability in affect is a multidimensional construct that is sufficiently stable to he [sic] considered a psychological trait"; "Intraindividual variability showed convergent validity with mean level scores and neuroticism but was sufficiently distinct to be considered a unique trait." (abstract; see also the caution from the same abstract in table C) |
| Kuppens, Van Mechelen, Nezlek, Dossche & Timmermans (2007). Individual differences in core affect variability and their relationship to personality and psychological adjustment. Emotion 7(2), 262-274 | 10.1037/1528-3542.7.2.262 | abs | not seen | "core affect variability was negatively related to average valence, self-esteem, and agreeableness, and it was positively related to neuroticism and depression." (abstract) |
| Smillie, Cooper, Wilt & Revelle (2012). Do extraverts get more bang for the buck? Refining the affective-reactivity hypothesis of extraversion. J Pers Soc Psychol 103(2), 306-326 | 10.1037/a0028372 | abs | five experiments; n not seen | "Over 5 experiments, we demonstrate that extraverts show greater affective-reactivity only in response to clearly appetitive stimuli and situations (e.g., where rewards are being pursued). Conversely, after merely pleasant stimuli and situations (without any reward-approach element), extraverts and introverts respond similarly." (abstract; the caution in the same abstract is in table C) |
| Nguyen, Trinh, Phan, Pham & Nguyen (2026). Individual differences in emotional reactivity: A multidimensional systematic review across the big five. PLOS One 21(9), e0357470 | 10.1371/journal.pone.0357470 | FT (Abstract, Results for neuroticism and extraversion, Discussion, Limitations) | "thirty records, comprising 31 studies published between 1999 and 2024 and yielding 50 independent samples"; narrative synthesis, no pooled effect | Higher neuroticism "was associated with longer duration of negative emotions"; "Neuroticism was linked to stronger affective responses to stressors and hassles" (Results). |

Two further sources concern well-being and depression, not personality traits, so they count neither for nor
against a trait claim; they show that dynamic parameters are related to stable person characteristics at all.
Houben, Van Den Noortgate & Kuppens (2015; Psychol Bull 141(4), 901-930; DOI 10.1037/a0038822; abs): "A total of
793 effect sizes were identified from 79 articles (N = 11,381)" and "low psychological well-being co-occurs with
more variable (overall ρ̂ = -.178), unstable (overall ρ̂ = -.205), but also more inert (overall ρ̂ = -.151)
emotions." Kuppens, Allen & Sheeber (2010; Psychol Sci 21(7), 984-991; DOI 10.1177/0956797610372634; FT abstract)
report that people with low self-esteem (Study 1) and with depression (Study 2) "are indeed characterized by higher
levels of emotional inertia in both positive and negative emotions than those of their counterparts"; Koval, Sütterlin &
Kuppens (2016; Front Psychol 6:1997; DOI 10.3389/fpsyg.2015.01997; FT abstract; "two studies (Ns = 100 and 202)")
found that inertia's relation to well-being held when emotional context was controlled and that "these
relationships were independent of individual differences in mean level and variability of emotions".

### Q1 sources C: cautions and negative findings about traits and affect dynamics

| Source | DOI | Seen | Sample | Verbatim quote (where) |
|---|---|---|---|---|
| Dejonckheere, Mestdagh, Houben, Rutten, Sels, Kuppens & Tuerlinckx (2019). Complex affect dynamics add limited information to the prediction of psychological well-being. Nat Hum Behav 3(5), 478-491 | 10.1038/s41562-019-0555-0 | abs (PubMed) | 15 studies, n = 1,777 | "analysing affective time series data from 15 studies (n = 1,777)", they found that "considerable interdependencies between measures exist, suggesting that single dynamics often do not convey unique information" and that "dynamic measures have little added value over mean levels of positive and negative affect (and variance in these affective states) when predicting individual differences in three indicators of well-being" (abstract). The outcome is well-being, not traits. |
| Wendt, Wright, Pilkonis, Woods, Denissen, Kühnel & Zimmermann (2020). Indicators of Affect Dynamics: Structure, Reliability, and Personality Correlates. Eur J Pers 34(6), 1060-1072 | 10.1002/per.2277 | abs | "total N = 1192, total number of occasions = 51 278" | "Mean and variability of affects had high reliability and distinct nomological patterns to big five personality traits."; but "more complex IADs exhibited substantial redundancies with mean level and general variability of emotions" and "only a few of these showed incremental associations with big five personality traits" (abstract; IAD = indicator of affect dynamics). |
| Kalokerinos, Murphy, Koval and colleagues (2020). Neuroticism may not reflect emotional variability. Proc Natl Acad Sci 117(17), 9270-9276 | 10.1073/pnas.1919934117 | FT (Results, Discussion) | 11 studies, 1,205 participants, 83,411 observations | Neuroticism correlated r = 0.36 with mean negative emotion and r = 0.28 with its within-person SD, and mean and SD correlated r = 0.52; "when using the relative SD, the association between neuroticism and negative emotional variability was weak (r = 0.05) and had a 95% CI including zero"; controlling for the mean, the correlation went "dropping from r = 0.28 to r = 0.12" (Results). The authors' own limit: "We are not able to infer the exact nature of the relation between the mean and the SD using these data." and "the most common method of testing the neuroticism–variability relationship may not be a good test of theory, which is based in the idea that high neuroticism is associated with stronger emotional reactivity" (Discussion). |
| Hisler, Križan, DeHart & Wright (2020). Neuroticism as the intensity, reactivity, and variability in day-to-day affect. J Res Pers 87, 103964 | 10.1016/j.jrp.2020.103964 | abs (Semantic Scholar) | two daily-diary samples; n not seen | "neuroticism was associated with average levels and variability of positive and negative affect and reactivity of negative affect to stressors, but was only uniquely related to mean levels of positive and negative affect." (abstract) |
| Mestdagh, Pe, Pestman, Verdonck, Kuppens & Tuerlinckx (2018). Sidelining the mean: The relative variability index as a generic mean-corrected variability measure for bounded variables. Psychol Methods 23(4), 690-707 | 10.1037/met0000153 | abs | method paper | "variability is severely confounded with the mean, especially when measurements are bounded"; the higher variability of negative emotion reported for one patient group "may be an effect solely driven by the mean" of those emotions (abstract). Mader et al. (table B) later argued that this index "overcorrects". |
| Baird, Le & Lucas (2006). On the nature of intraindividual personality variability: Reliability, validity, and associations with well-being. J Pers Soc Psychol 90(3), 512-527 | 10.1037/0022-3514.90.3.512 | abs | not seen | "once mean-level variance is removed, intraindividual variability is no longer related to well-being." (abstract; variability of personality states, outcome well-being) |
| Eid & Diener (1999), as in table B | 10.1037/0022-3514.76.4.662 | abs | not seen | "only about 10% of t he [sic] variance could be accounted for by mean affect levels and the variables of the 5-factor model of personality" (abstract; the variance is that of affect variability). |
| Smillie, Cooper, Wilt & Revelle (2012), as in table B | 10.1037/a0028372 | abs | five experiments; n not seen | "This affective-reactivity hypothesis, which suggests that extraverts should be more susceptible to the induction of positive affect, has so far received very mixed empirical support." (abstract). The same abstract adds that the difference is in activated affect, not pleasant affect. |
| Leger et al. (2016), as in table B | 10.1037/pspp0000083 | FT | as above | For positive affect, "agreeableness was the only personality variable that was significantly associated with the relationship between stress and positive affect, accounting for 5%" (Results); in Table 4 no trait correlates more than 0.136 in size with the positive-affect slope, and the two slopes correlate -0.042 with each other. Authors' limits: "The current study examined daily negative affect and stressor occurrence in the same interview, and as such cannot make causal inference about their association."; traits were measured "with only 4 to 7 items used to assess each trait". |
| Nguyen et al. (2026), as in table B | 10.1371/journal.pone.0357470 | FT (Limitations) | as above | "Research addressing emotional sensitivity was especially scarce. Only one study examined this domain"; "Openness, Agreeableness, and Conscientiousness, as well as key dimensions such as sensitivity and persistence, remain comparatively understudied."; "reporting bias cannot be ruled out". |

### Q1 sources D: cognitive and computational parameters

| Source | DOI | Seen | Sample | Verbatim quote (where) |
|---|---|---|---|---|
| Browning, Behrens, Jocham, O'Reilly & Bishop (2015). Anxious individuals have difficulty learning the causal statistics of aversive environments. Nat Neurosci 18(4), 590-596 | 10.1038/nn.3961 | FT (author manuscript: Results, Methods) | "Thirty-one (22 female)" participants | "elevated trait anxiety was associated with a reduced change in learning rate between blocks, r(28)=−0.42, p= 0.02"; and "there was no significant relationship between anxiety and mean learning rate across blocks" (Results). |
| Gagne, Zika, Dayan & Bishop (2020). Impaired adaptation of learning to contingency volatility in internalizing psychopathology. eLife 9, e61387 | 10.7554/eLife.61387 | FT (Abstract, Methods) | "86 participants in total" in the first experiment; 147 in an online second experiment | "Elevated scores on the common internalizing factor" [...] "were linked to impoverished adjustment of learning to volatility"; "No such relationships were observed for anxiety- or depression-specific symptom factors." (abstract) |
| Satti, Wille, Nassar, Cichy, Schuck, Dayan & Bruckner (2025). Absence of Systematic Effects of Internalizing Psychopathology on Learning Under Uncertainty. bioRxiv preprint | 10.1101/2025.05.12.653409 | abs | "we conducted eight experiments (N = 820)" | "prior studies have produced inconsistent and sometimes contradictory findings"; "we found no convincing evidence of a systematic relationship between internalizing symptoms and either learning rates or task performance." (abstract) |
| McCoy & Lawson (2025). The relationship between anxious traits and learning about changes in stochasticity and volatility. PLOS Comput Biol 21(10), e1013646 | 10.1371/journal.pcbi.1013646 | FT (Abstract) | "(Experiment 1; N = 80) and a pre-registered replication attempt (Experiment 2; N = 160)" | "The impact of anxious traits presented differently across experiments" (abstract). |
| Cooper, Duke, Pickering & Smillie (2014). Individual differences in reward prediction error: contrasting relations between feedback-related negativity and trait measures of reward sensitivity, impulsivity and extraversion. Front Hum Neurosci 8:248 | 10.3389/fnhum.2014.00248 | FT (Abstract) | "A sample of healthy adults (N = 38)" | "Extraversion, but not measures of impulsivity, had a significant association with this difference wave." (abstract; an EEG marker of reward prediction error, not a fitted model parameter) |
| Smillie, Jach, Hughes, Wacker, Cooper & Pickering (2019). Extraversion and reward-processing: Consolidating evidence from an electroencephalographic index of reward-prediction-error. Biol Psychol 146, 107735 | 10.1016/j.biopsycho.2019.107735 | abs | "an adequately-powered sample (N = 100)" | The replication found the marker "was significantly associated with three measures of extraversion and unrelated to other basic traits from the Big Five personality model"; "Narrower sub-traits of extraversion showed similar, though weaker associations with the Reward Positivity." (abstract; effect size not seen) |
| Blain, Sassenberg, Xi, Zhao & DeYoung (2021). Extraversion but not depression predicts reward sensitivity: Revisiting the measurement of anhedonic phenotypes. J Pers Soc Psychol 121(2), e1-e18 | 10.1037/pspp0000371 | FT (Abstract, Method, Results, Tables 2, 3, A1, Discussion) | "Participants (N = 299)", community sample; probabilistic reward task | "No significant associations were found between reward sensitivity and depression, thus failing to replicate previous findings."; reward sensitivity "showed positive associations with Extraversion, but not Neuroticism." (abstract). In a latent-variable model extraversion predicted it "(β = .17, 95% CI [.01, .32]", while another specification "did not reach statistical significance (β = .13, 95% CI [−.01, .26]". For the two PID-5 scales: "There were no significant associations between these PID-5 scales and PRT performance (Table 3)."; Table 3 gives r = -.07 for PID-5 Anhedonia and r = -.05 for PID-5 Depressivity with response bias. Authors' limit: "the lack of association between PRT performance and questionnaire measures of anhedonia and depression does not speak to the question of whether these characteristics might be related to reward sensitivity assessed using different behavioral tasks." |
| Skatova, Chan & Daw (2013). Extraversion differentiates between model-based and model-free strategies in a reinforcement learning task. Front Hum Neurosci 7:525 | 10.3389/fnhum.2013.00525 | FT (Abstract, Method) | "This left 97 participants" | "extraversion predicted worse behavior across both sorts of learning. However, the hypothesis that extraverts would be selectively better at model-free reinforcement learning held up among a subset of the more engaged participants" (abstract). |
| Shamosh, DeYoung, Green and colleagues (2008). Individual Differences in Delay Discounting: Relation to Intelligence, Working Memory, and Anterior Prefrontal Cortex. Psychol Sci 19(9), 904-911 | 10.1111/j.1467-9280.2008.02175.x | abs | "103 healthy adults" | "Delay discounting was negatively correlated with g and WM. WM explained no variance in delay discounting beyond that explained by g" (abstract; effect sizes not in the abstract). |
| Franco-Watkins, Pashler & Rickard (2006). Does working memory load lead to greater impulsivity? Commentary on Hinson, Jameson, and Whitney (2003). J Exp Psychol Learn Mem Cogn 32(2), 443-447 | 10.1037/0278-7393.32.2.443 | abs | re-analysis; the original paper was not seen | "the secondary task increased random responding, which in turn can account for the increased mean estimates of k. Thus, the data do not support the claim that cognitive load affects impulsivity per se." (abstract) |
| Schaaf, Weidinger, Molleman & van den Bos (2023). Test-retest reliability of reinforcement learning parameters. Behav Res Methods 56(5), 4582-4599 | 10.3758/s13428-023-02203-4 | FT (Abstract) | "(N = 69 and N = 47)" | Reliability was high for questionnaire and cognitive measures, "with ICCs ranging from .67 to .93", but "it was generally poor for the parameter estimates of the reinforcement learning models (with ICCs ranging from .02 to .52 for the bandit task and from .01 to .71 for the reversal learning task)" (abstract). |
| Eckstein, Master, Xia, Dahl, Wilbrecht & Collins (2022). The interpretation of computational model parameters depends on the context. eLife 11, e75474 | 10.7554/eLife.75474 | FT (Abstract) | "291 participants aged 8–30", three tasks | "other parameters (learning rates, forgetting) did not show evidence of generalization, and sometimes even opposite developmental trajectories. Interpretability was low for all parameters." (abstract) |
| Hedge, Powell & Sumner (2018). The reliability paradox: Why robust cognitive tasks do not produce reliable individual differences. Behav Res Methods 50(3), 1166-1186 | 10.3758/s13428-017-0935-1 | FT (Abstract, Introduction) | several task data sets; n not recorded | "the very reason such tasks produce robust and easily replicable experimental effects – low between-participant variability – makes their use as correlational tools problematic." (abstract) |
| Enkavi, Eisenberg, Bissett, Mazza, MacKinnon, Marsch & Poldrack (2019). Large-scale analysis of test-retest reliabilities of self-regulation measures. Proc Natl Acad Sci 116(12), 5472-5477 | 10.1073/pnas.1818430116 | abs | not seen | "We find that dependent variables (DVs) from self-report surveys of self-regulation have high test-retest reliability, while DVs derived from behavioral tasks do not." (abstract) |
| Eisenberg, Bissett, Enkavi, Li, MacKinnon, Marsch & Poldrack (2019). Uncovering the structure of self-regulation through data-driven ontology discovery. Nat Commun 10, 2319 | 10.1038/s41467-019-10301-1 | abs; FT (Abstract) | 522 participants | "Though both tasks and surveys putatively measure self-regulation, they show little empirical relationship." (abstract) |
| Frey, Pedroni, Mata, Rieskamp & Hertwig (2017). Risk preference shares the psychometric structure of major psychological traits. Sci Adv 3(10), e1701381 | 10.1126/sciadv.1701381 | abs | 1,507 adults, 39 measures | "correlations between propensity and behavioral measures were weak" (abstract). |
| Dang, King & Inzlicht (2020). Why Are Self-Report and Behavioral Measures Weakly Correlated? Trends Cogn Sci 24(4), 267-269 | 10.1016/j.tics.2020.01.007 | FT | commentary | "the average correlation between self-report and behavioral measures of self-control" and of four other constructs "ranged from 0 to 0.20"; "the reliability of two measures limits the correlations that can be observed between them". |
| Karvelis, Paulus & Diaconescu (2023). Individual differences in computational psychiatry: A review of current challenges. Neurosci Biobehav Rev 148, 105137 | 10.1016/j.neubiorev.2023.105137 | abs | review | "We find that many computational measures suffer from poor psychometric properties, which poses a risk of invalidating previous findings" (abstract). |

Reading table D against the three examples the question named:

- **Learning rate and trait anxiety.** The original finding concerns the *adjustment* of learning rate to
  volatility, not the learning rate itself, in 31 people; a later study tied it to a general internalizing
  factor and not to anxiety specifically; a preprint with eight experiments and 820 people found no systematic
  relation; a preregistered replication attempt found the trait effect "presented differently across
  experiments". This is the failure to replicate the question asked for. In the register's terms it is
  `contested`, leaning to no dependable effect.
- **Reward sensitivity and extraversion.** A physiological marker of reward prediction error was related to
  extraversion in 38 people and again in an adequately powered replication with 100; a behavioural
  reward-sensitivity measure was weakly related to extraversion in 299 (β = .17 in one specification, not
  significant in another). This is the best-replicated example seen. In the same study two PID-5 facets the
  engine uses, Anhedonia and Depressivity, were unrelated to the behavioural measure (r = -.07 and -.05).
- **Working-memory capacity and impulsivity.** Delay discounting was related to working memory in 103 adults but
  not beyond general intelligence; the claim that loading working memory raises impulsivity was traced by a
  re-analysis to random responding. No meta-analysis was found in this session.

### What Q1 implies for the project

- `published model` - Giving each character their own resting level, reactivity and return rate is the form of
  a published model family (DynAffect, the hierarchical stochastic-differential-equation model, PersDyn, the
  Affective Ising Model, MIVA), most of which were fitted to experience-sampling data person by person. What
  these models do not supply is a rule from trait score to parameter value: trait links are estimated afterwards
  in each data set, and no numbers for them were seen in the abstracts.
- `published finding (direction only)` - Higher neuroticism goes with a stronger negative-affect response to
  daily stressors (four diary studies; samples of 339, 1,750 to 1,814, and 540 where seen). The magnitude was
  seen for Big Five neuroticism measured with short questionnaires: r = 0.325 with the person's slope, 16
  percent of between-person variance. For the PID-5 facets that carry `negativeReactivity` (Anxiousness,
  Emotional Lability, Hostility, Depressivity) no facet-level estimate was seen, so the label stays direction
  only. The bridge from neuroticism to those facets is itself a published finding: in two healthy-adult samples
  all four load on the neuroticism factors (see Q3.9).
- `published finding (direction only)`, and disputed - Neuroticism and the *variability* of negative emotion:
  one meta-analysis found it vanishes with a mean-corrected index (r = 0.05), a re-analysis and a 13-data-set
  study found a small positive link once the bounded scale is modelled (b = 0.10 per SD, against b = 0.25 for the
  mean). In the register's terms this is `contested`; the weight of what was read favours a small positive effect
  that is less than half the size of the mean-level effect.
- `published finding (direction only)`, and conditional - Extraversion and positive reactivity: the general
  hypothesis "has so far received very mixed empirical support"; it held only where rewards were being pursued
  and only for activated affect. The engine's `positiveReactivity` uses low Anhedonia and low Withdrawal to stand
  in for extraversion. The one facet-level test seen (PID-5 Anhedonia against a behavioural reward-sensitivity
  measure, n = 299) found r = -.07, not significant; that is a different measure from felt reactivity, so by the
  rule above it counts neither for nor against the term, and the authors say as much. A general gain on all
  positive events is therefore not what the sources read here describe. In the register's terms the general form
  is `contested`; a reward-pursuit-specific form has direction-only support.
- `open` - How much of a trait's effect belongs in a level and how much in a process parameter. The mean level is
  the dominant and best-replicated correlate of neuroticism (r = 0.36; b = 0.25; "only uniquely related to mean
  levels"), yet reactivity "accounted for twice as much of the distress difference as exposure" in the one
  decomposition seen, and the two together explained "over 40%" of the difference, which leaves a large part to
  other routes. A model that puts
  the whole trait effect into a reactivity gain, or the whole of it into a baseline, is making a choice the
  literature read here does not settle. Q5 returns to this.
- `open` - Traits other than neuroticism and extraversion. The systematic review found them "comparatively
  understudied", and the dimensions closest to the engine's decay and threshold parameters (sensitivity,
  persistence) had the least evidence.
- `published finding (direction only)` for the caution - Task-derived computational parameters (learning rates
  and similar) have poor retest reliability and do not generalise across tasks. Any term in the engine whose
  source is a trait correlation with a fitted task parameter rests on a weaker kind of evidence than one whose
  source is a diary-based slope, and should say so in the register.

## Q2. Are there published theories in which traits are parameters of mechanisms?

**Answer.** Yes. At least six lines of published theory say that a trait is a setting of a mechanism:
the cognitive-affective personality system, Cybernetic Big Five Theory, reinforcement sensitivity theory, Whole
Trait Theory, the cues-tendencies-actions model, and the neural-network "virtual personalities" models; on the
engineering side, MAMID, ALMA and their descendants do the same for artificial agents. In every case seen, the
trait-to-parameter mapping is either stated in words, or demonstrated by simulation with values the modeller
chose, or hand-tuned. The only pieces fitted to data are the per-person dynamic parameters of the
experience-sampling models in Q1 (whose trait links are estimated afterwards) and one regression between two
questionnaires that agent builders use for default mood. No source seen offers a fitted table of
trait-to-process-parameter coefficients.

### Q2 sources: what each theory parameterises, and whether the mapping was fitted or asserted

| Theory and source | DOI | Seen | What is parameterised by trait (verbatim) | Fitted to data, or asserted? |
|---|---|---|---|---|
| Cognitive-affective personality system (CAPS). Mischel & Shoda (1995). A cognitive-affective system theory of personality: Reconceptualizing situations, dispositions, dynamics, and invariance in personality structure. Psychol Rev 102(2), 246-268 | 10.1037/0033-295x.102.2.246 | abs | "individuals were assumed to differ in (a) the accessibility of cognitive-affective mediating units (such as encodings, expectancies and beliefs, affects, and goals) and (b) the organization of relationships through which these units interact with each other and with psychological features of situations." | Asserted as theory. The person-specific quantities are accessibilities and connection patterns, not trait scores; the abstract names no numeric mapping. |
| CAPS as a network. Shoda, LeeTiernan & Mischel (2002). Personality as a Dynamical System: Emergence of Stability and Distinctiveness from Intra and Interpersonal Interactions. Pers Soc Psychol Rev 6(4), 316-325 | 10.1207/s15327957pspr0604_06 | abs | "conceptualizing personality as a cognitive-affective processing system that functions as a parallel constraint satisfaction network" | Simulation: "Computer simulations show that" stable if-then patterns emerge. Not fitted to people (abstract). |
| Cybernetic Big Five Theory (CB5T). DeYoung (2015). Cybernetic Big Five Theory. J Res Pers 56, 33-58 | 10.1016/j.jrp.2014.07.004 | rec; restated in DeYoung, Carey, Krueger & Ross (2016). 10 Aspects of the Big Five in the Personality Inventory for DSM-5. Personal Disord 7(2), 113-123, DOI 10.1037/per0000170, FT (Introduction, Method, Tables 1-3, Discussion) | "CB5T applies these principles to understand personality traits as reflections of variation in the parameters of evolved cybernetic mechanisms within the mind and brain (viewing psychological processes as instantiated by neurobiological ones)."; "Extraversion is posited to reflect variation in sensitivity to reward generally"; "CB5T suggests that Volatility reflects variation in active defensive reactions in response to immediate threat, punishment, and frustration" | Asserted, as hypotheses to test: the 2016 paper says future work "may now directly test CB5T’s hypotheses". No numeric mapping. The 2016 paper itself is fitted, but what it fits is the joint factor structure of PID-5 facets and Big Five aspects (n = 321 and 549), not a process parameter. |
| The same line, neural level. DeYoung (2013). The neuromodulator of exploration: A unifying theory of the role of dopamine in personality. Front Hum Neurosci 7:762 | 10.3389/fnhum.2013.00762 | FT (Introduction, theory sections) | "The major goal of personality neuroscience is to identify the mechanisms that produce those states and the parameters of those mechanisms that vary to influence personality traits"; "Three broad dopaminergic parameters seem likely to be centrally important" | Asserted (theory paper). |
| Reinforcement sensitivity theory (RST). Corr (2008). The Reinforcement Sensitivity Theory of Personality. Cambridge University Press (book) | 10.1017/cbo9780511819384 | rec with publisher's description | The theory "is based upon individual differences in reactions to punishing and rewarding stimuli" (publisher's description). | Not assessed from the primary source. A chapter on formal models exists (Pickering 2008, DOI 10.1017/cbo9780511819384.017, rec). |
| RST measurement. Smillie, Pickering & Jackson (2006). The New Reinforcement Sensitivity Theory: Implications for Personality Measurement. Pers Soc Psychol Rev 10(4), 320-335 | 10.1207/s15327957pspr1004_3 | abs | Sensitivities of reward and punishment systems. | The authors' own caution: "more substantive work is required to define relevant constructs and behaviors in RST before we can be confident in our psychometric measures of them" (abstract). |
| Whole Trait Theory. Fleeson & Jayawickreme (2015). Whole Trait Theory. J Res Pers 56, 82-92 | 10.1016/j.jrp.2014.10.009 | FT (statement of the theory, conclusions) | "First, the descriptive side of traits should be conceptualized as density distributions of states."; "Fourth, Whole Trait Theory proposes that the explanatory side of traits consists of social-cognitive mechanisms." | The descriptive side rests on experience-sampling data (next row). The explanatory side is a programme: "There is a great deal of work to be done". No parameter mapping. |
| Density distributions. Fleeson (2001). Toward a structure- and process-integrated view of personality: Traits as density distributions of states. J Pers Soc Psychol 80(6), 1011-1027 | 10.1037/0022-3514.80.6.1011 | abs | "amount of within-person variability in extraversion was shown to reflect individual differences in reactivity to extraversion-relevant situational cues" | Fitted, descriptively: three experience-sampling studies (n not seen); "individual differences in central tendencies of behavioral distributions were almost perfectly stable". |
| Cues-tendencies-actions. Revelle & Condon (2015). A model for personality at three levels. J Res Pers 56, 70-81 | 10.1016/j.jrp.2014.12.006 | abs | "A dynamic model of personality is considered where traits are seen as rates of change in states in response to environmental cues." | Asserted and illustrated by examples (abstract). |
| Virtual personalities. Read & Miller (2002). Virtual Personalities: A Neural Network Model of Personality. Pers Soc Psychol Rev 6(4), 357-369 | 10.1207/s15327957pspr0604_10 | abs | "By tweaking the parameters of this system (e.g., chronic activation of goals, sensitivity of systems)" patterns of behaviour emerge that fit classic trait distinctions. | Simulation with modeller-set values. |
| Read, Monroe, Brownstein, Yang, Chopra & Miller (2010). A neural network model of the structure and dynamics of human personality. Psychol Rev 117(1), 61-92 | 10.1037/a0018131 | abs | "Traits are modeled in terms of differences in the sensitivities of the motivational systems, the baseline activation of specific motives, and inhibitory strength." | Simulation; not fitted to individual people (abstract). |
| Read, Smith, Droutman & Miller (2017). Virtual personalities: Using computational modeling to understand within-person variability. J Res Pers 69, 237-249 | 10.1016/j.jrp.2016.10.005 | FT (model, simulations, limitations) | "Individual differences arise in the parameters of components of the systems."; "Stable individual differences are captured in terms of differences in: (1) reward and punishment histories over time, which lead to different strengths of the weights between affordance cues and motives, (2) sensitivities to reward and punishment, represented by differences in gains for the Approach and Avoidance layers, and (3) baseline activations and/or gains for different motives." | Values set by the modellers: "we capture that greater sensitivity by increasing the gain on the multiplicative layer for Avoidance from 1 to 2". Their check, described from their earlier work, is structural: they "factor analyzed the resulting patterns of behavior and showed that something like the Big Five structure would arise". Stated limit: "we have simply not yet implemented learning". |
| Dynamics of Personality Approach. Quirin, Robinson, Rauthmann and colleagues (2020). The Dynamics of Personality Approach (DPA): 20 Tenets for Uncovering the Causal Mechanisms of Personality. Eur J Pers 34(6), 947-968 | 10.1002/per.2295 | abs | "we consider personality to be rooted in individual differences in various cognitive, emotional–motivational, and volitional functions" | Asserted, as a research programme. |
| Affect-dynamics models (DynAffect, PersDyn, Affective Ising Model, MIVA) | see Q1, table A | see Q1 | Per-person home base, variability, attractor strength; reactivity, regulation, anchoring. | The per-person parameters are fitted to experience-sampling data (not MIVA, which is simulation only). The trait links are estimated afterwards as covariates; none is built into the model. |
| MAMID. Hudlicka (2002). This time with feeling: Integrated model of trait and state effects on cognition and behavior. Appl Artif Intell 16(7-8), 611-641 | 10.1080/08339510290030417 | abs | "a methodology for modeling these effects in terms of a set of parameters that control processing within a symbolic cognitive architecture"; "The underlying thesis of the approach is that the combined effects of these individual differences can be modeled by varying the architecture parameters that control both processing and the structure of knowledge within the architecture modules" | Asserted; shown in a demonstration scenario (abstract). |
| ALMA. Gebhard (2005). ALMA: a layered model of affect. Adaptive Agents and Multi-Agents Systems (conference proceedings), 29-36 | 10.1145/1082473.1082478 | abs | "It integrates three major affective characteristics: emotions, moods and personality that cover short, medium, and long term affect"; "appraisal rules and personality profiles for characters must be specified" | The mapping from Big Five to default mood was not seen in the original. It is restated by later agent papers (next two rows). |
| The mapping ALMA-style agents use. Mehrabian (1996). Analysis of the big-five personality factors in terms of the pad temperament model. Aust J Psychol 48(2), 86-92 | 10.1080/00049539608259510 | abs | "Results showed that extraverts were primarily dominant and secondarily pleasant"; "The PAD scales explained approximately 75% of the reliable variance in three of the factors" | Fitted, but between two questionnaires: trait scales regressed on temperament scales (n not seen). It describes a resting disposition, not a reactivity or decay parameter. |
| Dong, Liu, Yu & Kang (2025). Simulating Human Behavior with the Psychological-mechanism Agent: Integrating Feeling, Thought, and Action. arXiv:2507.19495 | none | FT (feeling module, appendix on mappings, experiment, limitations) | Says Mehrabian "established the mapping relationships between the Big Five personality traits and the PAD dimensions as follows" and gives pleasure = 0.21 E + 0.59 A + 0.19 N, arousal = 0.30 A - 0.57 N + 0.15 O, dominance = 0.60 E - 0.32 A + 0.25 O + 0.17 C (weights as printed there). | Copied from the questionnaire regression. Evaluation used human annotators ("inter-annotator agreement of over 0.7") and ablations. Stated limit: "it still falls short in capturing the full range of human emotional experiences". |
| Egges, Kshirsagar & Magnenat-Thalmann (2004). Generic personality and emotion simulation for conversational agents. Comput Animat Virtual Worlds 15(1), 1-13 | 10.1002/cav.3 | abs | A generic model for updating emotional state with "a linear implementation of the generic update mechanisms". | Asserted (abstract). |
| FAtiMA with personality. Doce, Dias, Prada & Paiva (2010). Creating Individual Agents through Personality Traits. Lecture Notes in Computer Science, 257-264 | 10.1007/978-3-642-15892-6_27 | rec; restated in the next row | Restated as: "FAtiMA [36] sets OCC appraisal thresholds and decay by personality". | Not seen. |
| Molino, Chia, Bianchi, Chen & Szerlip (2026). GARP: Real-Time Generative Agents on Local Hardware in a Game Engine. arXiv:2611.11064 | none | FT (related work, limitations) | "Computational characters have long paired an emotion model with a personality layer that parameterizes it." | Hand-tuned by the authors' own account: "Need decay rates and memory consolidation parameters are hand-tuned."; "We did not test believability with human raters". |

**Two published counter-positions.** They do not deny that people differ in process parameters; they deny that
one trait must map to one parameter.

| Source | DOI | Seen | Verbatim quote (where) |
|---|---|---|---|
| Baumert, Schmitt, Perugini and colleagues (2017). Integrating Personality Structure, Personality Process, and Personality Development. Eur J Pers 31(5), 503-528 | 10.1002/per.2115 | abs | "It cannot be presupposed that processes are organized in ways that directly correspond to the observed structure." (abstract) |
| Cramer, van der Sluis, Noordhof and colleagues (2012). Dimensions of Normal Personality as Networks in Search of Equilibrium: You Can't like Parties if you Don't like People. Eur J Pers 26(4), 414-431 | 10.1002/per.1866 | abs | On the network view, "personality dimensions emerge out of the connectivity structure" among components, which hang together not because they measure one dimension but "because they depend on one another directly for causal, homeostatic or logical reasons" (abstract). |

**A sign to check before anyone copies the default-mood weights.** The abstract of the 1996 regression says
"Emotional stability involved almost equal degrees of pleasant and unarousable characteristics". The 2025
restatement attaches a positive pleasure weight and a negative arousal weight to a trait it lists as
Neuroticism. Those signs fit emotional stability, not neuroticism. Either the label or the sign is wrong in the
restatement; the original table was not seen, so this note cannot say which. The neocortex code was not checked
for this.

### What Q2 implies for the project

- `published model` - The architecture choice itself. Treating a trait as a setting of a mechanism (a
  sensitivity, a gain, a baseline activation, a threshold, a rate of change) is what CAPS, CB5T, RST, the
  virtual-personalities networks, the cues-tendencies-actions model and the agent architectures all do. A term
  of the form 'this facet raises that gain' has a published form.
- `open` - Every magnitude. None of these sources gives a fitted number for a trait-to-process-parameter
  link. Where numbers appear they were set by the modeller ("from 1 to 2"), hand-tuned, or taken from a
  questionnaire regression that describes resting mood. The engine's Javadoc already says that its magnitudes are
  design choices; the literature read here gives no reason to change that wording, and no published table that
  could replace them.
- `published finding (direction only)` - The directional content of CB5T and RST as read here: extraversion
  with sensitivity to reward; the volatility side of neuroticism with active defensive reactions to threat,
  punishment and frustration; the withdrawal side with passive avoidance, which the 2016 paper describes as "the
  underlying psychological mechanism that anxiety and depression have in common". These are theory statements;
  the supporting evidence is in Q1, and it is mixed for extraversion.
- `published model` - A default (resting) mood computed linearly from Big Five scores, as ALMA-style agents do.
  Its weights come from a regression between self-report scales, were seen only in a restatement, and carry the
  label problem described above.
- `first-principles argument` - Structure and process need not line up. Because several facets load on the same
  broad factor (Q3.9), one published trait effect can be claimed by several facet terms at once; and one facet
  can act through several parameters. The two counter-positions above say this is an empirical question, not
  something a trait model can presuppose. The repository's own rule against a term that "makes one trait act twice
  in one process" (CLAUDE.md) is the practical form of the same point.
- `open` - Whether a believable character needs the trait-to-parameter link to be right on average (the
  between-person regression line) or needs each character to be a coherent individual (the CAPS and network
  views). The theories disagree, and Q3.11 shows that a deterministic mapping cannot give both the average slope
  and the human spread.

## Q3. How big are individual-difference effects, and how does a correlation become a coefficient?

**Answer.** Across large collections of published correlations the typical value is about r = .2 (medians .19 to
.24 in the collections seen), about .16 where studies were preregistered, and values of .40 or more are rare. The
links between traits and affect-dynamics parameters seen for Q1 sit in the same band (roughly .10 to .33). A
correlation r becomes a coefficient through `c = r x CV / SD(facet)`, where CV is the between-person coefficient
of variation of the human parameter and r is corrected for measurement error; the correlation alone fixes nothing.
No value is recommended here: in the sources read, the CV of a process parameter was obtainable for one parameter
in one sample only.

### Q3 sources: how large effects usually are

| Source | DOI | Seen | Sample | Verbatim | Where |
|---|---|---|---|---|---|
| Gignac & Szodorai (2016), effect size guidelines for individual differences researchers | not seen | restated in Brydges 2019, Hedge 2018, Schäfer & Schwarz 2019 | 708 correlations (Hedge); 87 meta-analyses / 780 articles (Schäfer & Schwarz) | "Gignac and Szodorai (2016) reported small, medium, and large correlations of .11, .19, and .29 in individual differences research in psychology" (Brydges). "A recent meta-analysis of 708 correlations in personality and behavioral research observed that <3% of effects were large by Cohen’s (1988) commonly cited criteria of .5, and 75% of effects were .29 and below (Gignac & Szodorai, 2016)." (Hedge) | Brydges, Introduction; Hedge, Discussion |
| Brydges (2019), Innovation in Aging 3(4), igz036 | 10.1093/geroni/igz036 | FT (Abstract, Introduction, Results) | gerontology meta-analyses; count not noted | "Pearson's r = .12, .20, and .32 for individual differences research" | Abstract |
| Schäfer & Schwarz (2019), Frontiers in Psychology 10:813 | 10.3389/fpsyg.2019.00813 | FT (Abstract, Results, Discussion) | "900 effects were randomly drawn and compared with 93 effects from publications with pre-registration" | "Effects from the former (median r = 0.36) were much larger than effects from the latter (median r = 0.16)" | Abstract |
| Brysbaert (2019), Journal of Cognition 2(1), 16 | 10.5334/joc.72 | FT (Introduction) | review | "an effect size of d = .4 (r = .2) comes out as the average effect size in psychology" | Introduction |
| Richard, Bond & Stokes-Zoota (2003), Review of General Psychology 7(4), 331-363 | 10.1037/1089-2680.7.4.331 | abs | not seen in abstract | "Analyses reveal that social psychological effects typically yield a value of r equal to.21 [sic] and that, in the typical research literature, effects vary from study to study in ways that produce a standard deviation in r of.15 [sic]." | Abstract |
| Lovakov & Agadullina (2021), European Journal of Social Psychology 51(3), 485-504 | 10.1002/ejsp.2752 | abs | "12,170 correlation coefficients and 6,447 Cohen's d statistics extracted from studies included in 134 published meta‐analyses" | "revealed that the 25th, 50th, and 75th percentiles corresponded to correlation coefficient values of 0.12, 0.24, and 0.41" | Abstract |
| Bosco et al. (2015), Journal of Applied Psychology 100(2), 431-449 | 10.1037/a0038047 | abs | "We extracted 147,328 correlations" | "distributions of effect sizes exhibit tertile partitions at values approximately one-half to one-third those intuited by Cohen (1988)" | Abstract |
| Funder & Ozer (2019), Advances in Methods and Practices in Psychological Science 2(2), 156-168 | 10.1177/2515245919847202 | abs | not applicable (argument) | "an effect-size r of .20 indicates a medium effect that is of some explanatory and practical use even in the short run" and "an effect-size r of .30 indicates a large effect that is potentially powerful in both the short and the long run. A very large effect size ( r = .40 or greater) in the context of psychological research is likely to be a gross overestimate that will rarely be found in a large sample or in a replication." | Abstract |
| Soto (2019), Psychological Science 30(5), 711-727 | 10.1177/0956797619831612 | abs | median N = 1,504 | "preregistered, high-powered (median N = 1,504) replications of 78 previously published trait-outcome associations. Overall, 87% of the replication attempts were statistically significant in the expected direction. The replication effects were typically 77% as strong as the corresponding original effects" | Abstract |
| Roberts et al. (2007), Perspectives on Psychological Science 2(4), 313-345 | 10.1111/j.1745-6916.2007.00047.x | abs | not seen | "the magnitude of the effects of personality traits on mortality, divorce, and occupational attainment was indistinguishable from the effects of SES and cognitive ability on these outcomes" | Abstract |

### Q3 sources: small effects that accumulate, and the cautions

| Source | DOI | Seen | Verbatim | Where |
|---|---|---|---|---|
| Abelson (1985), Psychological Bulletin 97(1), 129-133 | 10.1037/0033-2909.97.1.129 | abs | "It is argued that percent variance explanation is a misleading index of the influence of systematic factors in cases where there are processes by which individually tiny influences cumulate to produce meaningful outcomes." | Abstract |
| Funder & Ozer (2019) | as above | abs | "an effect-size r of .05 indicates an effect that is very small for the explanation of single events but potentially consequential in the not-very-long run" | Abstract |
| Götz et al. (2022), Perspectives on Psychological Science 17(1), 205-215 | 10.1177/1745691620984483 | abs | "any individual cause is likely to have only a small effect" and "can have substantial consequences, especially when considered at scale and over time" | Abstract |
| Prentice & Miller (1992), Psychological Bulletin 112(1), 160-164 | 10.1037/0033-2909.112.1.160 | abs | "importance is a function of how minimal a manipulation of the independent variable or how difficult-to-influence a dependent variable will still produce an effect" | Abstract |
| **Caution.** Anvari et al. (2023), Perspectives on Psychological Science 18(2), 503-507 | 10.1177/17456916221091565 | abs | "the field is now in danger of heuristically accepting all effects as potentially important" and "the various mechanisms that may both amplify and counteract the importance of an observed effect size" | Abstract |
| **Crud.** Meehl (1990), Psychological Inquiry 1(2), 108-141 | 10.1207/s15327965pli0102_1 | abs | "In social science, everything is somewhat correlated with everything (“crud factor”), so whether H0 is refuted depends solely on statistical power." | Abstract |
| **Crud.** Meehl (1990), Psychological Reports 66(1), 195-244 | 10.2466/pr0.1990.66.1.195 | abs | "ten obfuscating factors whose effects are usually (1) sizeable, (2) opposed, (3) variable, and (4) unknown" | Abstract |
| **Crud.** Standing, Sproule & Khouzam (1991), Psychological Reports 69(1), 123-126 | 10.2466/pr0.1991.69.1.123 | abs; "educational/biographical data on 2,058 subjects" | "a given variable correlated significantly on average with 41% of the other variables, although the absolute magrutude [sic] of the correlations averaged only .07" | Abstract |
| **Crud.** Orben & Lakens (2020), Advances in Methods and Practices in Psychological Science 3(2), 238-247 | 10.1177/2515245920917961 | FT (whole paper) | Meehl "found an average correlation of about .3"; "Only 33 scholarly works in our review included a numerical crud estimate"; "there is no consensus about whether it is even possible to determine a crud estimate" | Body |
| **Crud.** Ferguson & Heene (2021), Professional Psychology: Research and Practice | 10.1037/pro0000386 | abs | "some effect sizes approached or exceeded r = .10, despite little theoretical relevance between the variables" and "It is recommended that effect sizes below r = .10 should not be interpreted as hypothesis supportive." | Abstract |
| **Limit on many effects.** Tosh, Greengard, Goodrich, Gelman, Vehtari & Hsu, "The piranha problem", Notices of the AMS 72(1), 15-25 | 10.1090/noti3044 | FT (Introduction, main results) | "We first show that it is impossible for a large number of explanatory variables to be correlated with some outcome variable unless they are highly correlated with each other." | Introduction |

Reading the two tables together: a reported trait-parameter correlation near .1 is inside the range that
unrelated variables reach in large data sets (Standing; Ferguson & Heene), so a single small correlation is weak
support for a term; a correlation of .2 to .3 is a typical-to-large finding in this field; and many separate
facets cannot each have a sizeable independent effect on one parameter (Tosh and colleagues; section 3.7).

### 3.1 Setting and assumptions

This derivation is ours (`first-principles argument`). It was checked numerically (closed forms against
simulation) in the session.

The model term is `P = B x (1 + c x (F - 0.5))`, with F the facet in [0,1]. Suppose a published human study
reports that a process parameter θ (for example a person's negative-affect reactivity slope) has mean μ and
between-person standard deviation σ_θ, so CV = σ_θ / μ, and correlates ρ with a trait T. Assumptions:

- **A1.** The model parameter P stands for the human parameter θ up to a constant factor (θ is on a ratio scale:
  zero means no effect, and doubling is meaningful). Without this, 'plus 20 percent' has no human counterpart.
- **A2.** A character's facet value F marks the same standing as a person's trait score T: the standardised
  scores correspond, z_F = z_T.
- **A3.** The facet has mean 0.5 across the population of characters, so the base B is the population mean.
- **A4.** The relation between trait and parameter is linear over the range used.
- **A5.** The term is meant to reproduce the human regression line, and no other term carries the same trait
  into the same parameter.
- **A6.** ρ is the correlation between true scores (corrected for measurement error; section 3.6).

The human regression line is `E[θ | T] = μ x (1 + ρ x CV x z_T)`. The model gives
`P = B x (1 + c x σ_F x z_F)` where σ_F is the standard deviation of the facet. Matching the two under A1 to A3:

    c x σ_F = ρ x CV        so        c = ρ x CV / σ_F

Write b_rel = ρ x CV: the proportional change in the parameter per one standard deviation of trait. Then
c = b_rel / σ_F. Three quantities are needed: ρ, CV and σ_F, and a fourth, the reliabilities behind ρ (3.6). A correlation by itself does not give c: with ρ = .3
the coefficient is anywhere from about 0.1 to 1 or more as CV goes from 0.1 to 1.

### 3.2 Facets uniform on [0,1]

σ_F = 1/√12 = 0.2887, so

    c = √12 x ρ x CV = 3.464 x ρ x CV

The multiplier at the ends of the range (F = 0 and F = 1) is `1 -/+ 1.732 x ρ x CV`. It stays inside the code's
clamp [0.5, 1.5] for every character only if |ρ| x CV ≤ 0.2887. Check: ρ = .3, CV = .4 gives c = 0.416, end
multipliers 0.792 and 1.208, and a between-character CV from this term of 0.12.

### 3.3 Facets normal around 0.5 and clipped to [0,1]

Let the unclipped facet be N(0.5, s²), with values outside [0,1] set to 0 or 1, and a = 0.5 / s. With φ and Φ
the standard normal density and distribution function, the clipped variable has mean 0.5 and

    σ_F² = s² x [ (2Φ(a) - 1) - 2aφ(a) + 2a²(1 - Φ(a)) ]

and c = ρ x CV / σ_F. If out-of-range values are redrawn instead of clipped (truncation),
σ_F² = s² x [ 1 - 2aφ(a) / (2Φ(a) - 1) ].

| s | σ_F clipped | 1/σ_F | share at 0 or 1 | σ_F truncated | 1/σ_F |
|---|---|---|---|---|---|
| 0.10 | 0.1000 | 10.000 | 0.0000 | 0.1000 | 10.000 |
| 0.15 | 0.1499 | 6.672 | 0.0009 | 0.1492 | 6.701 |
| 0.20 | 0.1977 | 5.057 | 0.0124 | 0.1909 | 5.238 |
| 0.25 | 0.2399 | 4.169 | 0.0455 | 0.2199 | 4.547 |
| 0.30 | 0.2747 | 3.641 | 0.0956 | 0.2388 | 4.188 |
| 0.40 | 0.3255 | 3.072 | 0.2113 | 0.2596 | 3.853 |
| 0.50 | 0.3592 | 2.784 | 0.3173 | 0.2698 | 3.707 |
| 1.00 | 0.4303 | 2.324 | 0.6171 | 0.2839 | 3.523 |

As s grows the clipped facet tends to a coin flip between 0 and 1 (σ_F to 0.5, c to 2 x ρ x CV). The practical
point: the same published finding implies a coefficient about three times larger if facets are drawn tightly
around 0.5 (s = 0.10) than if they are uniform. The facet distribution is a property of how hosts assign facets,
and the coefficient cannot be set without it.

### 3.4 Facet as a percentile

If F is the person's percentile on a normally distributed trait (F = Φ(z)), F is uniform but the model is linear
in F, not in z. The correlation between z and Φ(z) is √(3/π) = 0.977, and the best linear match is

    c = (6/√π) x ρ x CV = 3.385 x ρ x CV

The exact equivalent is to apply the term to Φ⁻¹(F) instead of F, which restores linearity in z.

### 3.5 Additive terms

For a term of the form `P = B + c_add x (F - 0.5)` (the helper in `CognitiveDerivationEngine` adds
`coefficient x (score - 0.5)` to a running value that starts at the base), the match is
c_add = ρ x σ_θ / σ_F, with σ_θ expressed in model units. When the base is 1.0, as for the appraisal weights,
σ_θ in model units is the CV and the two forms coincide.

### 3.6 Measurement error

A published correlation is lowered by unreliability in both measures. The cleanest input is not r but the
unstandardised slope: (change in parameter per trait SD) / (mean parameter), divided by the square root of the
trait's reliability. If only an observed r and a true-score CV are available, r must be divided by the square
root of the product of both reliabilities; person-level process parameters estimated from a week or two of diary
data can have low reliability, so the correction can be large (arithmetic examples: observed .10 with
reliabilities .8 and .3 gives .20; observed .20 with .8 and .5 gives .32). The reliability of the parameter
estimate was not reported in most of the sources read.

### 3.7 Several facets on one parameter

When several facets feed one parameter, each coefficient must come from the partial (unique) regression weight,
not from the zero-order correlation: `c_j x σ_Fj = CV x β_j`, with β = R⁻¹ρ (R the facet intercorrelation matrix,
ρ the vector of correlations with the parameter), and the variance explained Σ β_j ρ_j cannot exceed 1. Using
zero-order correlations for correlated facets counts the shared part several times.

Worked check from one source (our arithmetic from Leger and colleagues 2016, Table 4; Q1 table B): the
zero-order correlations of neuroticism, conscientiousness, openness, extraversion and agreeableness with the
negative-affect reactivity slope are .325, -.197, -.120, -.159 and -.045. Their squares sum to .186. With the
trait intercorrelations in the same table the partial weights are .288, -.140, .005, -.099 and .081 and the
variance explained is .132. Treating the five as independent overstates the explained variance by about 40
percent and gives openness a weight it does not have. (This arithmetic does not reproduce the paper's own
multilevel model, in which openness remained significant; the slopes in that table are model-based estimates.)

### 3.8 Log-link route

Where a source models the parameter on a log scale, or reports a cross-level interaction γ11 (change in a
within-person slope per unit of trait) with the average slope γ10, then b_rel = γ11 x SD_trait / γ10 and the
multiplier is exp(b_rel x z). For small effects c ≈ b_rel / σ_F as before. The exponential form never goes
negative and is the safer functional form where b_rel x z can be large.

### 3.9 What would have to be known before any coefficient is set

1. **Which human measure the parameter is**, and that it is on a ratio scale (A1). Step 1 of the project's own
   resolution process asks for this.
2. **b_rel**: either an unstandardised slope with the parameter's mean, or ρ together with the between-person CV.
   CV values for process parameters were almost never reported in what was read; one could be computed (3.10).
3. **Reliability** of the trait score, and of the parameter estimate if a standardised r is used.
4. **The facet distribution among characters** (σ_F, and whether the mean is 0.5), and **what a facet value means
   in human terms**. Facets are host-seeded; how hosts assign them was not determined. This matters more than it
   looks. DeYoung, Carey, Krueger & Ross (2016, Personality Disorders 7(2), 113-123; DOI 10.1037/per0000170;
   FT, Tables 1 to 3 and Discussion) give PID-5 facet means and SDs in two samples of healthy adults (N = 321 and
   N = 549). The items are evidently scored 1 to 4 (our inference from the lowest means; a second paper, Blain
   2021, Table 2, shows a range of 3.00). If a facet in [0,1] were the raw score rescaled, (x - 1)/3, the
   healthy-adult means would be (our arithmetic) about 0.37 and 0.44 for Anxiousness, 0.28 and 0.32 for Emotional
   Lability, 0.25 and 0.29 for Hostility, 0.14 and 0.22 for Depressivity, 0.22 and 0.31 for Anhedonia, 0.24 and
   0.37 for Withdrawal, 0.34 and 0.40 for Rigid Perfectionism, 0.15 and 0.17 for Irresponsibility, 0.27 and 0.34
   for Suspiciousness. For all 25 facets in both samples the rescaled means lie between 0.11 and 0.48 and the SDs
   between 0.13 and 0.28, and most distributions are skewed to the right. So 0.5 is "the average person" only if
   a facet is read as a percentile or a centred score. Read as a raw PID-5 level, 0.5 is between a fifth of a
   standard deviation and more than two standard deviations above the healthy-adult mean, depending on the facet.
   A3 fails under that reading and every term would be centred in the wrong place.
5. **Which PID-5 facets stand for the trait in the published finding**, and the facet intercorrelations for
   partial weights (3.7). Most findings in Q1 are about Big Five neuroticism or extraversion. Seen in DeYoung and
   colleagues' Tables 2 and 3 (structure coefficients, sample 1 / sample 2): Anxiousness on the Distress factor
   .81 / .81 and on Volatility .56 / .65; Emotional Lability .55 / .62 and .66 / .67; Hostility .44 / .54 and
   .73 / .74; Depressivity .86 / .88 and .48 / .51; Anhedonia on Distress .67 / .79 and on Enthusiasm -.67 / -.78;
   Withdrawal on Enthusiasm -.82 / -.97. Anhedonia therefore carries as much neuroticism-side content as
   extraversion-side content, which matters for the positive-reactivity term. The full facet intercorrelation
   matrix is in a supplement that was not seen; one value was seen (Anhedonia with Depressivity r = .73, Blain
   2021, N = 299).
6. **The functional form in the tails** (linear, exponential, or flat beyond some point) and what the clamp does
   to the implied spread.
7. For additive terms, **σ_θ in model units** (3.5).
8. **Whether the published association is about the parameter itself** or about a summary statistic that mixes
   several parameters (Q1 table C: the mean-variability dependency), and whether it is a between-person finding
   being used within a person (Q5).
9. **Whether a residual is wanted** (3.11).

### 3.10 Two worked illustrations of the method (not recommended values)

These show the arithmetic on numbers seen in two sources. They are not recommendations: each rests on one
study, on a Big Five domain score and not a PID-5 facet, and on assumptions A1 to A6 that have not been checked.

**(a) Neuroticism and negative-emotion variability.** Mader and colleagues (2023; Q1 table B) fit a model in
which the within-person standard deviation of negative emotion is on a log scale, and report an "overall effect
of b = 0.10 [0.07; 0.13]" per standard deviation of neuroticism, which they translate as "an individual with low
(−1 SD) neuroticism would exhibit an SD of 0.9, whereas an individual with high (+1 SD) neuroticism would exhibit
an SD of 1.1." That is b_rel ≈ 0.10 directly, by the log-link route of 3.8, with no CV needed. Then: uniform
facets c ≈ 0.35 (multipliers 0.83 to 1.17 across the range); clipped normal s = 0.15, c ≈ 0.67 (0.67 to 1.33);
s = 0.25, c ≈ 0.42 (0.79 to 1.21). The point of the example is how much the answer moves with the facet
distribution. It applies, if at all, to a parameter that is the size of moment-to-moment swings in negative
emotion, and the finding itself is contested (Q1 table C).

**(b) Neuroticism and the stress-to-negative-affect slope.** Howland, Armeli, Feinn & Tennen (2017, Anxiety,
Stress & Coping; DOI 10.1080/10615806.2016.1228904; FT, Method, Results, Tables 1 to 3) report a daily diary
study of students over four years: "a total of 43,417 person days"; the model "estimates parameters for all 540
individuals". Seen in the tables: average slope .078 (SE .002); coefficient of mean neuroticism on that slope
.001 (SE .000, printed to three decimals, so between .0005 and .0015); neuroticism mean 42.53, SD 12.51;
"Reliability coefficient α = .87 during all four years."; slope variance .004 (year 1) and a residual slope
variance "(U10 = .002, p < .001)". Then:

- b_rel = .001 x 12.51 / .078 = 0.160 (0.080 to 0.241 given the rounding of .001); corrected for trait
  reliability 0.172 (0.086 to 0.258).
- c for uniform facets 0.56 (0.28 to 0.83); clipped normal s = 0.15: 1.07 (0.53 to 1.60); s = 0.25: 0.67
  (0.33 to 1.00).
- CV of the slope: √.004 / .078 ≈ 0.81, or √.002 / .078 ≈ 0.57 from the residual variance; implied ρ ≈ 0.20
  (0.10 to 0.30), in line with the Q1 correlations.

Caveats that stop this being a value to adopt: the range is threefold from rounding alone; the .001 is a partial
coefficient (the model also holds sex, mean daily stress, mean life events and mean social support); negative
mood was rated 1 to 5 with a mean near 1.4, so slopes are compressed by the floor and correlate about .36 with a
person's mean level (our arithmetic from the year-1 variances and covariance); one United States student sample;
the paper's own summary is directional: "These stress-negative affect slopes (i.e., stress-reactivity) were
stronger in the positive direction for individuals high in mean levels of neuroticism and negative life events".

### 3.11 Reading the existing coefficients through the formula, and the missing residual

Arithmetic only, no judgement on the values. Under uniform facets a coefficient c moves the parameter by
c x 0.2887 per facet standard deviation: c = 0.5 is 14.4 percent per SD (plus or minus 25 percent across the
range); 0.3 is 8.7 percent; 0.2 is 5.8 percent. For `negativeReactivity` (Anxiousness 0.5, Emotional Lability
0.5, Hostility 0.3, Depressivity 0.2), four independent uniform facets give a between-character CV of 0.23 and
implied facet-parameter correlations of .63, .63, .38 and .25; with facet intercorrelations of .5 the CV is 0.35
and the implied correlations are .71 to .83. The implied correlations are high because of a structural fact:

**The model has no residual.** Each parameter is a deterministic function of the facets, so in the model the
facets explain all of the between-character variation in the parameter. In people, a trait explains ρ² of it
(about 4 percent at ρ = .2). Two things follow. (i) If c is sized by the formula, characters differ in the
parameter only by |ρ| x CV, a small fraction of the human spread (ρ = .2, CV = .8: 0.16 from the trait against
0.78 unexplained). (ii) If c is instead sized so that characters spread as widely as people do, the slope is
1/ρ times too steep and the trait predicts the parameter far better than it does in people. Reproducing both
the human slope and the human spread needs a per-character residual with CV √(1 - ρ²) x CV, drawn once per
character and kept. Whether the project wants that is a design question; the algebra only says the present form
cannot deliver both.

### 3.12 Small effects over many occasions

If one occasion's outcome correlates r_1 with a trait and occasions are otherwise independent, the correlation of
the trait with the average of n occasions is

    r_n = √( n x r_1² / (1 + (n - 1) x r_1²) )

| r_1 | n = 10 | n = 100 | n = 1000 |
|---|---|---|---|
| .05 | .16 | .45 | .85 |
| .10 | .30 | .71 | .95 |
| .20 | .54 | .90 | .99 |

This is Abelson's point in the form that applies here: a term too small to see in one exchange separates
characters clearly over a long run, provided the influence is consistent and nothing counteracts it. Anvari and
colleagues' caution applies in full: habituation, regulation and clamps in the same pipeline are exactly "the
various mechanisms that may both amplify and counteract the importance of an observed effect size". Whether a
small term accumulates or washes out in this pipeline is a question for the scripted harness, not for the
formula.

### What Q3 implies for the project

- `published finding (direction only)` - Typical individual-difference correlations are about .2, preregistered
  ones about .16, and .40 or more is rare (collections above). A term whose implied facet-parameter correlation
  is far above that is not wrong for that reason, but it is larger than the literature gives grounds for.
- `first-principles argument` - c = ρ x CV / σ_F (3.1 to 3.8), with partial weights for several facets. The
  register can record, for each term, which of the inputs is known: ρ (seen magnitude or direction only), CV,
  trait reliability, facet distribution.
- `first-principles argument` - The no-residual point (3.11) and the centring point (3.9, item 4) are properties
  of the model form and hold whatever the coefficients are.
- `open` - The between-person CV of every process parameter except the one computed in 3.10(b); the facet
  distribution and its human meaning; the facet-level (PID-5) size of any of these links. No coefficient can be
  derived from the literature until these are known, and none is proposed here.
- `open` - Crud: a single correlation near .1 from one large sample does not by itself justify a term's
  direction (Ferguson & Heene; Standing). Replication across samples, as for neuroticism and negative-affect
  reactivity in Q1, is what carries weight.

## Q4. Is "zero effect" a neutral default?

**Answer.** No. In the sources read, both sides of the long argument about null hypotheses agree on one thing:
the absence of a found effect is not evidence that the effect is zero, and an exactly-zero relation between two
psychological variables is rarely true. The other side is equally well supported: knowing only a direction is
weak knowledge, a noisy estimate can have the wrong sign or a grossly inflated size, and a simpler, knowingly
biased model can predict better than a fuller one whose parameters are poorly known. So zero is a claim, and a
confident non-zero value is also a claim; the size of the term should shrink with the doubt about its direction.

### Q4 sources

| Source | DOI | Seen | Verbatim | Where | Side |
|---|---|---|---|---|---|
| Dienes (2014). Using Bayes to get the most out of non-significant results. Frontiers in Psychology 5:781 | 10.3389/fpsyg.2014.00781 | FT (Abstract, Introduction) | "No scientific conclusion follows automatically from a statistically non-significant result"; "A non-significant result can mean one of two things: either that there is evidence for the null hypothesis and against a theory" [...] "or else that the data are insensitive in distinguishing the theory from the null hypothesis and nothing follows from the data at all" | Abstract; Introduction | absence of evidence is not evidence of zero |
| Meehl (1967). Theory-testing in psychology and physics: a methodological paradox. Philosophy of Science 34(2), 103-115 | 10.1086/288135 | abs | "In most psychological research, improved power of a statistical design leads to a prior probability approaching ½ of finding a significant difference in the theoretically predicted direction." | Abstract | zero is rarely true; and a direction alone is cheap |
| Meehl (1978). Theoretical risks and tabular asterisks. Journal of Consulting and Clinical Psychology 46(4), 806-834 | 10.1037/0022-006x.46.4.806 | abs | "Since the null hypothesis is quasi-always false, tables summarizing research in terms of patterns of “significant differences” are little more than complex, causally uninterpretable outcomes of statistical power functions." | Abstract | zero is rarely true |
| Lykken (1968). Statistical significance in psychological research. Psychological Bulletin 70(3), 151-159 | 10.1037/h0026141 | abs | "Most theories in the areas of personality, clinical, and social psychology predict no more than the direction of a correlation, group difference, or treatment effect."; "Since the null hypothesis is never strictly true, such predictions have about a SO-SO [sic] chance of being confirmed by experiment when the theory in question is false" | Abstract | zero is rarely true; a confirmed direction is weak support |
| Cohen (1994). The earth is round (p < .05). American Psychologist 49(12), 997-1003 | 10.1037/0003-066x.49.12.997 | abs | "the mistaken assumption that if one rejects Ho one thereby affirms the theory that led to the test" | Abstract | a non-zero effect does not confirm the theory behind it |
| Jones & Tukey (2000). A sensible formulation of the significance test. Psychological Methods 5(4), 411-414 | 10.1037/1082-989x.5.4.411 | abs | "A more reasonable alternative is proposed, one that not only avoids the unrealistic postulation of a null hypothesis" | Abstract | the real question is the direction, with 'not yet determined' as an outcome |
| Gallistel (2009). The importance of proving the null. Psychological Review 116(2), 439-453 | 10.1037/a0015251 | FT (Abstract, opening sections) | "Null hypotheses are simple, precise, and theoretically important. Conventional statistical analysis cannot support them; Bayesian analysis can." | Abstract | **other side:** a zero can be a real, supportable finding |
| Frick (1995). Accepting the null hypothesis. Memory & Cognition 23(1), 132-138 | 10.3758/bf03210562 | abs | "Appropriate criteria for accepting the null hypothesis are (1) that the null hypothesis is possible; (2) that the results are consistent with the null hypothesis; and (3) that the experiment was a good effort to find an effect." | Abstract | **other side:** zero can be accepted, on stated criteria |
| Lakens, Scheel & Isager (2018). Equivalence testing for psychological research: a tutorial. AMPPS 1(2), 259-269 | 10.1177/2515245918770963 | abs | "researchers can use the two one-sided tests (TOST) procedure to test for equivalence and reject the presence of a smallest effect size of interest (SESOI)" | Abstract | **other side:** how to show an effect is too small to matter |
| Gelman & Carlin (2014). Beyond power calculations: assessing Type S (sign) and Type M (magnitude) errors. Perspectives on Psychological Science 9(6), 641-651 | 10.1177/1745691614551642 | abs | "(a) the probability of an estimate being in the wrong direction (Type S [sign] error) and (b) the factor by which the magnitude of an effect might be overestimated (Type M [magnitude] error or exaggeration ratio) are estimated"; "In noisy, small-sample settings, statistically significant results can often be misleading." | Abstract | **other side:** a published direction or size can be wrong |
| Yarkoni & Westfall (2017). Choosing prediction over explanation in psychology. Perspectives on Psychological Science 12(6), 1100-1122 | 10.1177/1745691617693393 | FT (sections on bias and variance) | "a biased, psychologically implausible model can often systematically outperform a mechanistically more accurate, but also more complex, model"; "judicious use of a biased estimator will often reduce total prediction error" | Body | **other side:** leaving a term out can predict better |
| Shmueli (2010). To explain or to predict? Statistical Science 25(3), 289-310 | 10.1214/10-sts330 | FT (section on the underspecified model) | a "less true model can have a higher predictive validity"; among the stated conditions, "when the data are very noisy (large σ)" | Body | **other side:** same point, with the conditions |
| Clarke (2005). The phantom menace: omitted variable bias in econometric research. Conflict Management and Peace Science 22(4), 341-352 | 10.1080/07388940500339183 | abs | "The inclusion of additional control variables may increase or decrease the bias, and we cannot know for sure which is the case in any particular situation." | Abstract | **other side:** adding terms does not automatically reduce error |
| Wainer (1976). Estimating coefficients in linear models: it don't make no nevermind. Psychological Bulletin 83(2), 213-217 | 10.1037/0033-2909.83.2.213 | abs | "coefficients in multiple regression models can be replaced with equal weights with almost no loss in accuracy on the original data sample" | Abstract | direction matters more than exact size |
| Dawes (1979). The robust beauty of improper linear models in decision making. American Psychologist 34(7), 571-582 | 10.1037/0003-066x.34.7.571 | abs | "unit (i.e., equal) weighting is quite robust for making such predictions" | Abstract | direction matters more than exact size |
| Nickerson (2000). Null hypothesis significance testing: a review of an old and continuing controversy. Psychological Methods 5(2), 241-301 | 10.1037/1082-989x.5.2.241 | abs | "NHST is easily misunderstood and misused but that when applied with good judgment it can be an effective aid to the interpretation of experimental data" | Abstract | balanced review |

Wainer and Dawes concern prediction of an outcome from several predictors whose signs are known; they were not
about process parameters in a simulation. They support the reading that a right-signed term of rough size does most of the work,
not any particular size.

### A decision rule for including a term of uncertain sign (ours)

`first-principles argument`. Suppose the true proportional effect is +b or -b, the believed direction is right
with probability p, and the cost of error is the squared difference between the coefficient used (c, in the
believed direction) and the truth. Then

    expected loss if included = c² + b² - 2cb(2p - 1)        expected loss if omitted = b²

Including beats omitting exactly when c < 2b(2p - 1). The best coefficient is c* = b(2p - 1), with loss
4p(1 - p)b².

| p (direction right) | best c*/b | loss at c* | loss at full size c = b | loss if omitted | break-even c/b |
|---|---|---|---|---|---|
| .50 | 0 | 1.00 | 2.00 | 1.00 | 0 |
| .60 | .20 | .96 | 1.60 | 1.00 | .40 |
| .80 | .60 | .64 | .80 | 1.00 | 1.20 |
| .95 | .90 | .19 | .20 | 1.00 | 1.80 |

Readings: with no directional knowledge (p = .5) omission is optimal, which is Shmueli's and Yarkoni and
Westfall's point; with a well-replicated direction, omission is the worst of the three choices, which is the
project's position; in between, a full-size term can be worse than none (p = .6). Zero is the right value only
at exactly p = .5. The rule assumes squared-error loss on the parameter. If the cost that matters is believability,
sameness across characters may be penalised differently, and that is an empirical question (Q6).

### What Q4 implies for the project

- `first-principles argument` - A neutral value is the claim p = .5 or b = 0. The rule above gives the project's
  "a neutral value is also a claim" a quantitative form, and also says when a term should be small: when the
  direction is in doubt. The register could record, per term, the evidence for direction separately from the
  evidence for size.
- `published finding (direction only)` - The methodological literature read here supports two rules: do not
  read no evidence as zero (Dienes; Meehl; Lykken); and a direction from one noisy study may be wrong, and its
  size inflated (Gelman & Carlin; Funder & Ozer in Q3).
- `open` - To retire a term as shown to be about zero, Frick's criteria and the equivalence-test logic (Lakens
  and colleagues) say what is needed: a smallest effect of interest stated in advance and a test sensitive enough
  to exclude it. No such bound exists yet for any term.

## Q5. Between-person findings used as within-person mechanisms

**Answer.** A correlation across people does not, by itself, say how any one person works; the two can differ in
size and even in sign, and the conditions under which they must agree (ergodicity) are rarely met in psychology.
The project's use is narrower than the criticised one: it takes between-person findings about person-level
parameters and uses them to set differences between characters, which is the level those findings are about. The
assumption it does make is that every character runs the same mechanism and differs only in parameter values.
The sources read show that this, too, is an assumption that fails for some people.

### Q5 sources

| Source | DOI | Seen | Sample | Verbatim | Where |
|---|---|---|---|---|---|
| Molenaar (2004). A manifesto on psychology as idiographic science. Measurement 2(4), 201-218 | 10.1207/s15366359mea0204_1 | abs | argument | "only under very strict conditions-which are hardly obtained in real psychological processes-can a generalization be made from a structure of interindividual variation to the analogous structure of intraindividual variation." | Abstract |
| Molenaar & Campbell (2009). The new person-specific paradigm in psychology. Current Directions in Psychological Science 18(2), 112-117 | 10.1111/j.1467-8721.2009.01619.x | abs | argument | "such analyses do not provide information for, and cannot be applied at, the level of the individual, except on rare occasions when the processes of interest meet certain stringent conditions." | Abstract |
| Fisher, Medaglia & Jeronimus (2018). Lack of group-to-individual generalizability is a threat to human subjects research. PNAS 115(27), E6106-E6115 | 10.1073/pnas.1711978115 | abs | "six samples (with 87-94 participants and an equal number of assessments per participant)" | "the variance around the expected value was two to four times larger within individuals than within groups"; "Researchers should explicitly test for equivalence of processes at the individual and group level" | Abstract |
| **Qualification.** Adolf & Fried (2019). PNAS 116(14), 6540-6541 | 10.1073/pnas.1818675116 | abs (title and opening) | comment | "Ergodicity is sufficient but not necessary for group-to-individual generalizability" | Title |
| Medaglia, Jeronimus & Fisher (2019). Reply. PNAS 116(14), 6542-6543 | 10.1073/pnas.1820221116 | abs | reply | "We agree, in principle, that group-to-individual generalizability lies along a continuum." | Abstract |
| Borsboom, Mellenbergh & van Heerden (2003). The theoretical status of latent variables. Psychological Review 110(2), 203-219 | 10.1037/0033-295x.110.2.203 | abs | argument | "in measurement models for interindividual differences the relation does not apply to the level of the individual person. To substantiate intraindividual causal conclusions, one must explicitly represent individual level processes in the measurement model." | Abstract |
| Voelkle, Brose, Schmiedek & Lindenberger (2014). Toward a unified framework for the study of between-person and within-person structures. Multivariate Behavioral Research 49(3), 193-213 | 10.1080/00273171.2014.889593 | abs | not noted | "the mechanisms specified by psychological theories generally operate within, rather than across, individuals"; "we first introduce the concept of conditional equivalence" | Abstract |
| Kievit, Frankenhuis, Waldorp & Borsboom (2013). Simpson's paradox in psychological science: a practical guide. Frontiers in Psychology 4:513 | 10.3389/fpsyg.2013.00513 | FT (sections on levels of explanation and examples) | tutorial | "One can only be sure that a group-level finding generalizes to individuals when the data are ergodic, which is a very strict requirement"; "The dimensions that appear in a covariance structure analysis describe patterns of variation between people, not variation within individuals over time."; example: "within subjects there is an inverse relationship between speed and accuracy" | Body |
| Curran & Bauer (2011). The disaggregation of within-person and between-person effects in longitudinal models of change. Annual Review of Psychology 62, 583-619 | 10.1146/annurev.psych.093008.100356 | FT (Introduction) | tutorial | "an individual is more likely to experience a heart attack while exercising (i.e., the within-person effect), but at the same time people who exercise more tend to have a lower risk of heart attack (i.e., the between-person effect)"; "the relation at one level is neither necessary nor sufficient to imply the same relation at another level" | Introduction |
| Beck & Jackson (2020). Consistency and change in idiographic personality: a longitudinal ESM network study. Journal of Personality and Social Psychology 118(5), 1080-1100 | 10.1037/pspp0000249 | abs | not noted | "idiographic personality models were heterogeneous in structure" | Abstract |
| Wright & Woods (2020). Personalized models of psychopathology. Annual Review of Clinical Psychology 16, 49-74 | 10.1146/annurev-clinpsy-102419-125032 | abs | review | "nontrivially specific to each individual" | Abstract |

Seen as records only, no claim taken: Hamaker and colleagues (2007; 2012), Lamiell (1981), Borkenau & Ostendorf
(1998).

### How others handled it

- **Measure the within-person parameter first, then correlate it with the trait.** This is the design of the
  affect-dynamics studies in Q1 (multilevel models with person-specific slopes, inertia, variability; DynAffect;
  Mader's location-scale models; Howland's slopes). The trait then predicts a between-person difference in a
  within-person quantity. This design matches what the project's terms do.
- **Separate the two levels in the statistics** (Curran & Bauer; person-mean centring), so that a between-person
  association is not read as a within-person one.
- **Test equivalence explicitly** (Fisher and colleagues; Voelkle and colleagues' conditional equivalence).
- **Model each person separately** (Molenaar; Beck & Jackson; Wright & Woods) and accept that structures differ.
- **Represent individual-level processes in the model** (Borsboom and colleagues), which is what a generative
  simulation does by construction, provided the process is the right one.

### What the project is assuming

1. **Same mechanism, different parameters.** Every character runs one pipeline. Beck and Jackson and Wright and
   Woods report person-specific structures, so this is a simplification, of the kind Q2's CAPS and network views
   question.
2. **The parameter in the model is the parameter measured in people** (Q3, A1).
3. **A character's facet marks the same standing as a person's trait score** (Q3, A2 and 3.9 item 4).
4. **The parameter is stable within a character.** Howland and colleagues (2017; Abstract) followed
   stress-reactivity slopes over four years: "Findings suggest a relatively high degree of rank-order and
   mean-level stability in stress-reactivity across the four years, and within-person changes in neuroticism and
   overall stress predicted concurrent shifts in stress-reactivity." Stable, but not fixed.
5. **Where a term rests on a plain between-person correlation** between a trait and an average level (for example
   a trait and mean mood), using it to set how a character responds to an event is the unsupported step. That is
   the case the sources above warn about.

### What Q5 implies for the project

- `first-principles argument` - Terms fall into two kinds. Matched: the source measured a within-person
  parameter per person and related it to a trait (reactivity slopes, variability, inertia, learning rates). The
  between-to-within objection does not apply to these; only assumptions 1 to 4 do. Unmatched: the source related
  a trait to a between-person average or to another questionnaire. These need an extra argument, or a different
  source. The register could record which kind each term is.
- `published finding (direction only)` - Within-person variation is larger than between-person variation in the
  samples Fisher and colleagues examined (two to four times, abstract only). A character whose moment-to-moment
  variation is small next to the differences between characters would be unlike those data.
- `open` - Whether believability suffers from giving every character the same mechanism. Not searched beyond the
  sources above.

## Q6. How should a model of this kind be tested?

**Answer.** The modelling literature read here agrees on a procedure: write down in advance a short list of
well-replicated findings the model must reproduce (benchmarks), prefer qualitative patterns the model could have
failed to produce over closeness of fit, check what the model cannot produce, and register predictions before a
run. The literature on language models adds three warnings: questionnaire scores obtained from a model are
fragile and may not match its behaviour; simulated participants show too little variance, inflated effects and
knowledge of the published studies; and believability ratings measure what raters find plausible, not whether
the model is right about people. Each method below is listed with what could be borrowed and the limit its
authors stated.

### 6a. Benchmarks, fit and preregistration

| Source | DOI | Seen | Verbatim | What to borrow | Limit the authors state |
|---|---|---|---|---|---|
| Oberauer et al. (2018). Benchmarks for models of short-term and working memory. Psychological Bulletin 144(9), 885-958 | 10.1037/bul0000153 | abs | "Benchmarks should be reproducible, generalize across materials and methodological variations, and be theoretically informative"; "It is currently unrealistic to expect a theory to explain them all" | A rated list of findings every candidate must reproduce, fixed before modelling | "Selection and ratings of the benchmarks is based on consensus among the authors", though "supported by a survey among other experts" |
| Roberts & Pashler (2000). How persuasive is a good fit? Psychological Review 107(2), 358-367 | 10.1037/0033-295x.107.2.358 | abs | "Quantitative theories with free parameters often gain credence when they closely fit data. This is a mistake."; "A good fit reveals nothing about the flexibility of the theory (how much it cannot fit), the variability of the data" | For each term, show an outcome the model could not have produced; report how variable the data are | The remedy they give is itself the test: "determine if plausible alternative outcomes would have been inconsistent with the theory" |
| Meehl (1990). Appraising and amending theories. Psychological Inquiry 1(2), 108-141 | 10.1207/s15327965pli0102_1 | abs | "making successful or near-miss predictions of low prior probability (Salmon's “damn strange coincidences”)" | Prefer predictions that would be surprising if the model were wrong (a value or ordering, not only a sign) | Directional tests are weak because of the crud factor (Q3) |
| Wilson & Collins (2019). Ten simple rules for the computational modeling of behavioral data. eLife 8, e49547 | 10.7554/elife.49547 | FT (rules on simulation, parameter recovery, validation) | "Although not always possible, distinguishing between models on the basis of qualitative patterns in the data is always preferable to quantitative model comparison"; "it is possible to fit a model, get high fit measures, and nevertheless completely miss the essence of the behavior" | Simulate first; check that a planted parameter difference can be recovered from the output; compare models on qualitative patterns | "even successful parameter recovery represents a best-case scenario!"; "no model is perfect, and there is no rule of thumb to tell us when a model is good enough." |
| Crüwell & Evans (2021). Preregistration in diverse contexts: a preregistration template for the application of cognitive models. Royal Society Open Science 8(10), 210155 | 10.1098/rsos.210155 | FT (Introduction, template, Discussion) | "the goal of preregistration is not to prevent dishonesty or outright fraud, but to help researchers avoid fooling themselves"; models "can qualitatively capture certain trends in empirical data, with these trends often referred to as 'qualitative benchmarks'" | A written template for predictions before a model run; "registered modelling reports" | Model development "is often an iterative, exploratory process and thus not well suited to preregistration"; "our template only covers model application" |
| Ryan, Dablander & Haslbeck (2025). Toward a generative model for emotion dynamics. Psychological Review 132(2), 416-441 | 10.1037/rev0000513 | abs | "this incomplete model already reproduces nine empirical phenomena in emotion time series" | The closest published analogue: a generative emotion model judged against a list of time-series phenomena | The authors call the model "incomplete"; the nine phenomena were not seen (abstract only) |
| Haslbeck, Ryan, Robinaugh, Waldorp & Borsboom (2022). Modeling psychopathology: from data models to formal theories. Psychological Methods 27(6), 930-957 | 10.1037/met0000303 | FT (Introduction, section on theory-implied data models) | "From this initial formal theory, we simulate data which can then be used to obtain a theory-implied data model."; "comparing theory-implied data models and empirical data models" | Run the pipeline, compute from its output the same statistics the human studies report (slopes, variability, inertia), and compare | The route "though rare in psychology, is the most promising path forward" - little precedent to copy |
| Borsboom et al. (2021). Theory construction methodology. Perspectives on Psychological Science 16(4), 756-766 | 10.1177/1745691620969647 | abs | "assessing whether it indeed reproduces these phenomena" | Same loop: identify phenomena, build, check reproduction | Abstract only |
| Robinaugh et al. (2021). Invisible hands and fine calipers. Perspectives on Psychological Science 16(4), 725-743 | 10.1177/1745691620974697 | abs | "Meehl failed to provide researchers with the tools necessary to construct the kinds of rigorous theories his approach required" | Treat the formal model as a tool for finding what the theory leaves unsaid | Abstract only |
| Guest & Martin (2021). How computational modeling can force theory building in psychological science. Perspectives on Psychological Science 16(4), 789-802 | 10.1177/1745691620970585 | abs | "forcing us to conceptually analyze, specify, and formalize intuitions that otherwise remain unexamined" | Record which level each choice belongs to (theory, specification, implementation); the provenance labels already do this | Abstract only |
| Gratch, Marsella, Wang & Stankovic (2009). Assessing the validity of appraisal-based models of emotion. ACII 2009 | 10.1109/acii.2009.5349443 | abs | "comparing the accuracy of competing computational models of emotion in predicting human emotional responses in naturalistic emotion-eliciting situations" | Put competing rules (for example two candidate forms of one term) into the same situations and score them against human responses | Results and limits not seen (abstract only) |

Records only, no claim taken: Pitt & Myung (2002), Palminteri and colleagues (2017), Lee and colleagues (2019),
Navarro (2019), Gratch & Marsella (2005), Gebhard & Kipp.

### 6b. Psychometrics applied to language models

| Source | Id | Seen | Sample | Finding (verbatim) | What to borrow | Limit the authors state |
|---|---|---|---|---|---|---|
| Serapio-García et al. (2025). Nature Machine Intelligence 7(12), 1954-1968 (preprint arXiv:2307.00184) | 10.1038/s42256-025-01115-6 | FT (Abstract, Results, Discussion, Methods) | "Applying this method to 18 LLMs"; "responses are resampled 1,250 times across varied combinations of biographic descriptions and item instructions" | "personality measurements in the outputs of some LLMs under specific prompting configurations are reliable and valid"; evidence "is stronger for larger and instruction-fine-tuned models"; shaping "at 9 levels using 104 trait adjectives" | Treat a simulated population as a sample: reliability, convergent and discriminant validity, then a behavioural criterion; a graded manipulation with a dose-response check | "all items were presented and scored as independent events"; "This may have provided only a partial picture of external validity"; "this work may be biased by its selection of psychometric tests"; "Our downstream task relied on repeated, yet single-turn behavioural interactions" |
| Gupta, Song & Anumanchipalli. arXiv:2309.08163 | arXiv | FT (Abstract, Results) | several models; count not noted | "all three prompts lead to very different personality scores"; "self-assessment test scores are not robust to the order of the options" | Vary prompt wording and option order as a routine control | Self-report scores are not a dependable measure of a model |
| Sühr, Dorner, Samadi & Kelava. arXiv:2311.05297 | arXiv | FT (Abstract, Results) | not noted | reverse-coded items "are often both answered affirmatively"; the structure "does not follow the clear separation into five independent personality factors" | Check agreement bias and factor structure before using scale scores | Human tests may not measure the same thing in a model |
| Dominguez-Olmedo, Hardt & Mendler-Dünner. arXiv:2306.07951 | arXiv | FT (Abstract, Results) | "Evaluating 43 different language models" | "models' responses are governed by ordering and labeling biases"; after adjustment "models across the board trend towards uniformly random survey responses" | Randomise answer order and labels; compare with a random-responding baseline | Stated as the main finding; the authors caution against reading model survey responses as human-like (paraphrase) |
| Petrov, Serapio-García & Rentfrow. arXiv:2405.07248 | arXiv | FT (Abstract, Results) | not noted | persona-prompted responses "show poor psychometrics properties", most of all "when using specific demographic profiles"; "their responses are poor signals of potentially underlying latent traits" | Test psychometric properties on the simulated sample itself | Limited value of persona simulation for individual-level work |
| Tjuatja et al. arXiv:2311.04076 | arXiv | FT (Abstract, Results) | "nine models" | models "generally fail to reflect human-like behavior, particularly in models that have undergone RLHF"; they are "sensitive to perturbations that do not elicit significant changes in humans" | Use known human response biases as benchmarks and add control perturbations that should change nothing | Stated as the main finding |
| Jiang et al. PersonaLLM, arXiv:2305.02547 | arXiv | FT (Abstract, Results, Limitations) | "10 stories per personality type" | "humans can perceive some personality traits with an accuracy of up to 80%"; "the accuracy drops significantly when the annotators were informed of AI authorship" | Human raters infer the trait from free text written by the character; raters blind to authorship | The study "does not include more naturalistic settings" |
| Wang et al. InCharacter, arXiv:2310.17976 | arXiv | FT (Abstract, Method, Limitations) | "32 distinct characters on 14 widely used psychological scales" | questionnaires answered directly: "the selected options may conflict with the actual behaviors of RPAs"; interview method "accuracy up to 80.7%" | Assess a character by open interview scored afterwards, not by self-report items | The method "relies on the interviewer LLMs" |
| Xiao et al. SimulateBench, arXiv:2312.17115 | arXiv | FT (Abstract) | "65 character profiles and a total of 8,400 questions" | models "struggle to align their behaviors with assigned characters" | Consistency and robustness checks under perturbed profiles | Not noted |
| Jiang et al. MPI, arXiv:2206.07550; Huang et al. PsychoBench, arXiv:2310.01386; Pellert et al. (2024), Perspectives on Psychological Science 19(5), 808-826, 10.1177/17456916231214460 | as given | FT skimmed (first two); abs (Pellert) | not noted | no quotation taken | Inventories and batteries that exist for models | Not extracted |

### 6c. Language models as stand-ins for human participants

| Source | Id | Seen | Sample | Finding (verbatim) | What to borrow | Limit the authors state |
|---|---|---|---|---|---|---|
| Aher, Arriaga & Kalai. arXiv:2208.10264 | arXiv | FT (Abstract, experiments, Discussion) | four classic studies | a "hyper-accuracy distortion": "the majority of simulated participants gave perfectly correct estimates to obscure quantities such as the melting temperature of aluminum" | Replicate a known human effect as a check, with altered materials ("we created three artificial variations") so the answer cannot be recalled | "models have almost certainly been trained on data that includes descriptions of these experiments" |
| Argyle et al. arXiv:2209.06899 | arXiv | FT (Abstract) | not noted | the terms "algorithmic fidelity" and "silicon samples" | Criteria for when conditioned output matches a human subgroup | Not extracted |
| Binz & Schulz. arXiv:2206.14576 | arXiv | FT (Abstract) | one model (GPT-3) | "small perturbations to vignette-based tasks can lead GPT-3 vastly astray" | Vignette perturbation as a robustness test | Stated as the finding |
| Park, Schoenegger & Zhu. arXiv:2302.07267 | arXiv | FT (Abstract, Results) | "14 studies from the Many Labs 2" | the model "replicated 37.5%" of them; many items showed a "“correct answer” effect" with "zero or nearzero [sic] variation in responses" | Report the variance of simulated responses, not only means | Stated as the finding |
| Bisbee et al. (2024). Political Analysis 32(4), 401-416 | 10.1017/pan.2024.5 | abs | survey comparison | "there is less variation in responses than in the real surveys"; "the distribution of synthetic responses varies with minor changes in prompt wording"; "the same prompt yields significantly different results over a 3-month period" | Fix and record the model version; rerun later as a stability check | Stated as the findings |
| Cui, Li & Zhou. arXiv:2409.00128 | arXiv | FT (Abstract, Results) | "156 psychological experiments" | replication of "main effects (73-81%)" and "interaction effects (46-63%)"; "Fisher Z values approximately 2-3 times higher"; "When original studies reported null findings, LLMs produced significant results at remarkably high rates (68-83%)" | Include known human null effects as benchmarks: the simulation should also show nothing | Effect sizes are inflated and nulls are not reproduced |
| Hewitt, Ashokkumar, Ghezae & Willer. Code capsule record | 10.24433/co.6384242.v1 | record description only; paper not seen | 70 survey experiments (description) | prediction of effects was accurate "despite a systematic overestimation of effect sizes" | Predicting the direction and rank of effects is more defensible than predicting sizes | Paper itself not seen |
| Mei, Xie, Yuan & Jackson (2024). PNAS 121(9), e2313925121 | 10.1073/pnas.2313925121 | abs | behavioural games | chatbots "tend to behave on the more altruistic and cooperative end of the distribution" | Compare against the human distribution, not the human mean | Abstract only |
| Wang, Morgenstern & Dickerson. arXiv:2402.01908 | arXiv | FT (Abstract) | "3200 participants across 16 demographic identities" | models "misportray and flatten" group representations | Check for flattening of differences between simulated groups | Stated as the finding |
| Park et al. arXiv:2411.10109 | arXiv | FT (Abstract, Results summary) | 1,052 people, "two-hour interviews" | eight distortions: "biased averages, compressed variance, distorted response distributions, over-correlated items, attitudes collapsing onto one dimension, ideological sorting, amplified experimental effects, and hyper-rationality" | The list is a ready checklist of things to measure in any simulated population | Better models and data "reduced distortions without erasing them" |
| Hullman, Broska, Sun & Shaw. arXiv:2602.15785 | arXiv | FT (Abstract, sections on validation) | review | "multiple comparative studies have reported lower variance in LLM-produced response distributions compared to humans" | Separate exploratory use from confirmatory claims | "heuristic approaches lack the formal statistical guarantees typically required for confirmatory research"; "heuristic validation cannot, even under optimistic conditions, guarantee the absence of systematic biases" |
| Anthis et al. arXiv:2504.02234 | arXiv | FT (Abstract) | position paper | five challenges: "diversity, bias, sycophancy, alienness, and generalization" | A checklist of threats to name in any report | Position paper, not a test |
| Santurkar et al. arXiv:2303.17548; Horton, Filippas & Manning arXiv:2301.07543; Gao et al. arXiv:2410.19599; Lin arXiv:2402.04470; Abdurahman et al. (2024), PNAS Nexus 3(7), pgae245, 10.1093/pnasnexus/pgae245 | as given | FT skimmed; abs (Abdurahman) | not noted | no quotation taken | Further cautions of the same kind | Not extracted |

### 6d. Believability of generated characters

| Source | Id | Seen | Sample | Finding (verbatim) | What to borrow | Limit the authors state |
|---|---|---|---|---|---|---|
| Park et al. Generative Agents, arXiv:2304.03442 | arXiv | FT (Evaluation, Results, Limitations) | "within-subjects design, where 100 participants compared interview responses generated by four different agent architectures and a human-authored condition" | Ranked believability (TrueSkill means): full architecture 29.89, without reflection 26.88, without reflection or planning 25.64, human crowdworker 22.95, fully ablated 21.21; Kruskal-Wallis H(4) = 150.29, p < 0.001; the "full architecture produces a standardized effect size of" d = 8.16 against the fully ablated one | Ablation with human rank-judgements: remove one component (here, one term or one family of terms), keep everything else, have blind raters rank outputs for the same character | "any imperfections in the underlying large language models will be inherited by generative agents"; the evaluation was "limited to a relatively short timescale and a baseline human crowdworker condition"; the human condition "did not represent the maximal human performance" |
| Cross et al. "Concordia Island", arXiv:2612.16981 | arXiv | FT (Abstract, Results) | several models | "agents rate themselves as highly conscientious across all models"; factor congruence "consistently below the φ = 0.85 threshold for a fair factor match"; simulated populations are "compressing betweenagent [sic] spread" against "human norms of 0.65–0.85"; "unrealistic attractor basins in long-run simulations" | Measure between-agent spread against human norms; look for attractors in long runs | Stated as the findings |
| Dong, Liu, Yu & Kang. arXiv:2507.19495 | arXiv | FT (Method, Evaluation) | human annotation with "inter-annotator agreement of over 0.7" | personality-to-mood mapping taken from earlier work (Q2) | Report rater agreement | The mapping was adopted, not fitted (Q2) |
| Molino et al. GARP, arXiv:2611.11064 | arXiv | FT (Q2) | see Q2 | see Q2 | Ablations of personality components | See Q2 |

### Candidate benchmark findings for the scripted pipeline

Step 3 of the project's resolution process asks for a list of published findings the model must reproduce.
From what was read (Q1 tables), the candidates with replicated support are:

1. Higher neuroticism goes with higher average negative affect (Mader and colleagues: all 13 data sets).
2. Higher neuroticism goes with a steeper rise in negative affect on stressful days (Bolger & Schilling; Suls;
   Leger; Howland). Direction replicated; size roughly r = .2 to .3 where seen.
3. Higher neuroticism goes with slightly larger moment-to-moment variability of negative emotion once the mean
   is handled properly (Mader: b = 0.10). Contested: earlier mean-corrected analyses found none (Q1 table C).
4. A person's reactivity slope is fairly stable over years and moves with changes in their neuroticism (Howland).
5. On bounded scales the mean and the variability of affect are mechanically dependent (Mestdagh; Mader). A
   pipeline output that is bounded should show this, and analyses of it must correct for it.
6. Dynamic measures (inertia, instability and the like) add little to the prediction of well-being beyond mean
   and variance (Dejonckheere and colleagues, Q1 table C). A model in which a dynamic parameter carries a large
   independent effect on outcomes contradicts this.
7. Negative-affect and positive-affect reactivity are nearly unrelated across people (Leger: r = -0.042 between
   the two slopes), so the two should not be driven by one facet in mirror image.
8. Extraversion goes with more activated positive affect in rewarding situations specifically; the general
   "positive reactivity" finding is described by its own reviewers as mixed (Smillie, Q1).
9. Within-person variation exceeds between-person variation (Fisher and colleagues, abstract).

Negative benchmarks belong in the list too: findings the model should not produce (item 6; no link between a
trait and a parameter where a preregistered human study found none).

### What Q6 implies for the project

- `published model` - The test procedure (benchmarks fixed first; qualitative patterns; what the model cannot
  produce; simulated data and parameter recovery; registered predictions) is taken from Oberauer, Roberts &
  Pashler, Wilson & Collins, Crüwell & Evans and Haslbeck and colleagues. It matches steps 3 to 5 of the
  project's own process.
- `first-principles argument` - Parameter recovery applies directly: plant a known facet difference, run the
  scripted pipeline, and check that the corresponding statistic (a reactivity slope, a variability) differs in
  the output by the amount the term implies. If it cannot be recovered there, a real-model run cannot show it.
- `published finding (direction only)` - Real-model runs will show compressed variance, inflated effects and
  sensitivity to prompt wording (6b, 6c). Own runs can therefore show that a term has an effect in the pipeline
  and that judges prefer one variant; they cannot show how people differ. This is the project's stated rule and
  the literature supports it.
- `open` - No source read here tested, with human raters, whether per-character process parameters (as opposed
  to persona text) make characters more believable. The nearest designs are the Generative Agents ablation and
  the PersonaLLM blind trait-inference task. Not searched further.

## Not confirmed

Items a reader might expect to see cited, which were not read in this session or not read far enough to rely on.
'Not searched' means no search was made, as distinct from searched and not reached.

**Cited in the code, not read here**

- Larsen & Ketelaar (1991) and Carver & White (1994), which the Javadoc of `deriveAppraisalWeights` cites for the
  direction of the negative- and positive-reactivity terms. Neither was read in this session. What was read about
  the same claims (Q1) supports the neuroticism and negative-reactivity direction, and reports the extraversion
  and positive-reactivity direction as mixed and dependent on rewarding situations.
- `docs/research/provenance-register.yaml` is not in this checkout, so no register entry was compared with this
  note.

**Known only at second hand or from a record**

- Gignac & Szodorai (2016): the primary paper was not reached; its figures are given as three later papers
  restate them, and the restatements differ slightly (708 correlations in one, 87 meta-analyses and 780 articles
  in another).
- Cohen's (1988) conventions: only as other papers describe them.
- DeYoung (2015), Cybernetic Big Five Theory: the primary paper was not reached; described through DeYoung and
  colleagues (2016) and DeYoung (2013) (Q2).
- Pickering (2008), Corr (2008) beyond the description seen, Revelle & Wilt (2021), FAtiMA and its personality
  extension (Q2): records only.
- The numeric personality-to-default-mood mapping (Mehrabian 1996; ALMA): the Mehrabian abstract was seen; the
  coefficients were seen only as Dong and colleagues (2025) restate them, attached to a trait they list as
  Neuroticism where the abstract speaks of emotional stability. The sign of that term in any model that copies
  the mapping is not confirmed (Q2).
- Hamaker and colleagues (2007; 2012), Lamiell (1981), Borkenau & Ostendorf (1998) (Q5); Pitt & Myung (2002),
  Palminteri and colleagues (2017), Lee and colleagues (2019), Navarro (2019), Gratch & Marsella (2005), Gebhard
  & Kipp (Q6); Waller (2004) and Hemphill (2003) (Q3); Altman & Bland on absence of evidence (Q4): records or
  titles only, no claim taken.
- Hewitt, Ashokkumar, Ghezae & Willer: only the description on a code-capsule record was seen, not the paper.
- Fisher and colleagues (2018), Adolf & Fried (2019), Wendt and colleagues (2020): abstracts only; the full texts
  returned browser challenge pages.
- Ryan, Dablander & Haslbeck (2025): abstract only; the nine phenomena the model reproduces were not seen. This
  is the single most useful unread item for the benchmark list in Q6.
- Hinson and colleagues (2003) original and a Shamosh & Gray meta-analysis (Q1 table D): not found or not read.
- Dillion and colleagues (2023), Harding and colleagues (2024) on models as participants: not reached.

**Numbers not found**

- The between-person coefficient of variation of any process parameter, except the one computed in Q3.10(b) from
  Howland and colleagues' tables.
- Any PID-5 facet-level effect size for a felt-reactivity, urgency, threshold or strictness parameter. The one
  PID-5 behavioural result seen (Blain and colleagues 2021: PID-5 Anhedonia with a behavioural measure of reward
  sensitivity, r = -.07, N = 299) is close to zero.
- The PID-5 facet intercorrelation matrix (in a supplement not seen); one correlation seen.
- Mader and colleagues' between-person spread of variability; numeric trait correlations for the DynAffect
  parameters; the stressor main effect and the n behind Table 4 in Leger and colleagues.
- Year-to-year stability coefficients of the reactivity slope in Howland and colleagues were read earlier in the
  session but not re-checked when this note was written, so only the authors' summary sentence is quoted.
- How hosts assign facet values (percentile, rescaled raw score, or by hand). Not determined; it is a question
  about the consuming applications, not the literature.

**Not searched**

- Evidence at the level of each individual term in `CognitiveDerivationEngine` (which facet, which parameter).
  This note is about the general questions only.
- Human-rater studies of whether per-character process parameters, as opposed to persona text, raise
  believability (Q6, last bullet).
- Functional form in the tails (whether trait effects on process parameters are linear across the trait range).
- Reliability of person-level dynamic parameters estimated from diary data, beyond what the Q1 sources mention.

**What the quote check covered.** A script extracted every passage in straight double quotation marks from this
note, split it at `[...]`, removed `[sic]` and `[-]`, normalised whitespace, quotation marks and dashes, and
looked for it in the saved source texts, in the repository's CLAUDE.md and in `CognitiveDerivationEngine.java`.
Result: 355 fragments, 355 found. The check confirms that the words are in a source read in this session. It does not confirm
that the quote is attributed to the right row, nor any number given outside quotation marks; those were checked
by hand when written. Statistics printed in a mathematical font in the source are given outside quotation marks
for that reason. Arithmetic marked "ours" (Q3, Q4) was run by script in the session and is not from any source.

## Blocked hosts that would have helped

**Allowed hosts that returned a challenge, a block page or a refused redirect** (left alone; no attempt was made
to get past them):

- journals.sagepub.com, onlinelibrary.wiley.com, www.tandfonline.com, academic.oup.com, core.ac.uk,
  www.biorxiv.org - browser challenge pages;
- www.sciencedirect.com - 403 block page;
- link.springer.com and www.nature.com - redirect to a login host that the proxy refuses;
- psycnet.apa.org - blank page;
- scholar.google.com - redirect to a host the proxy refuses;
- osf.io - pages load, file downloads go to hosts the proxy refuses;
- pmc.ncbi.nlm.nih.gov by browser - a reCAPTCHA appeared twice; the site was then left alone and PMC full texts
  were taken through the Europe PMC and NCBI services instead;
- Europe PMC full-text service - server error for some items.

**Hosts the proxy refused** (not retried): challenges.cloudflare.com, idp.nature.com, idp.springer.com, the
files.osf.io family (including files.au-1.osf.io), psyarxiv.org, www.google.com, js.hcaptcha.com, www.gstatic.com,
sdfestaticassets-us-east-1.sciencedirectassets.com.

**Hosts outside the allowed list where a wanted full text was indicated** (not tried): lirias.kuleuven.be,
ecommons.luc.edu, gwern.net, dl.acm.org, research.gold.ac.uk and eprints-gro.gold.ac.uk, 2024.ccneuro.org,
elifesciences.org, escholarship.org, research-information.bris.ac.uk, pub.uni-bielefeld.de, www.cambridge.org,
www.pnas.org, projecteuclid.org, www.bmj.com.

The practical effect: psycnet.apa.org, the SAGE and Wiley sites and www.pnas.org between them hold most of the
classics listed under Not confirmed (Gignac & Szodorai, DeYoung 2015, Larsen & Ketelaar, Carver & White, Ryan
and colleagues, Fisher and colleagues).
