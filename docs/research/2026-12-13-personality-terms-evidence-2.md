# Personality terms in the derivation engine: census and evidence, part 2

Date: 2026-12-13. Research note only: no code, register or test was changed.

Subject: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/CognitiveDerivationEngine.java`
as it stood on disk on 2026-12-13 (1,928 lines, with the derivations removed by commit 07b914e restored and
carrying 27 `PROVENANCE(...)` comments).

This note has two parts.

- **Part 1** is a census of every personality term in the engine: each place where a facet score, a
  disposition axis or a Jungian function weight changes an output.
- **Part 2** reports what the published literature says about the terms that the two companion notes do not
  cover. It gives a verdict for each term. It does **not** recommend coefficient values.

Sections 3 to 6 are the register feed (one row per census term), the list of terms that were not searched,
the list of things that could not be confirmed, and the hosts that were blocked.

## 0. Method and conventions

### 0.1 What "seen" means

Nothing here is cited from memory. For every source the note says what was read in this session
(2026-12-13):

- **full text**: the article text was fetched and the named sections were read;
- **abstract**: only the abstract was read (PubMed, Europe PMC, OpenAlex or Semantic Scholar);
- **record only**: title, authors, year and DOI were confirmed, nothing else.

Sample sizes and effect sizes are given only where they were seen. "Not seen" means exactly that.
Quotations are verbatim and say where they come from. A source about a different measure or a different
population is reported as a near-miss and counts neither for nor against a term (step 1 of the project's
resolution process).

How the texts were obtained: open-access full texts came from the Europe PMC full-text service (REST);
abstracts came from PubMed, Europe PMC, OpenAlex, Semantic Scholar and Crossref. Almost every publisher page
was unreachable from this session (section 6), so paywalled papers were read as abstracts at most. Statuses
quoted from the earlier audit (`docs/research/2026-12-12-citation-audit-2.md`) use its codes: CA = abstract
seen, CB = bibliographic record only, COR = corrected, ID = identified by the audit, UNC = unconfirmed,
CNS = claim not supported by what was seen. "none" means the code gives no citation; "design" means the
comment itself calls the term a design choice or heuristic.

### 0.2 Labels and how they were assigned

The labels are the project's (`CLAUDE.md`, "Provenance of Cognitive Rules and Constants"). The brief for this
note adds the verdict `contradicted`. The rules used here:

| Label | Rule used in this note |
|---|---|
| `published finding (direction only)` | A result in the term's direction was seen (abstract or full text) for the outcome the term stands for, measured on (a) the PID-5 facet itself, (b) a scale of the same named construct (for example trait anxiety for Anxiousness), or (c) a Big Five trait whose correlation with the facet was seen (section 2.1). The note column says which: "facet", "same construct", "by proxy" (Big Five), or "clinical group" (patients compared with controls). Nothing was seen against it. |
| `published finding (with magnitude)` | As above, and the effect size was seen for that trait measure. No term reaches this for the facet itself; where a magnitude was seen for the neighbouring construct it is quoted. |
| `contested` | Results pointing both ways were seen for the right measure, or a result in the term's direction and a well-powered null. |
| `contradicted` | The only evidence seen for the right measure points the other way. Under the project rules this alone does not justify removing a term: that needs the evidence read in full, with nothing published for it. |
| `unsourced` | Nothing was seen for the right measure. Near-miss evidence is listed but does not change the label. The entry says how hard the search was. |
| `engineering choice` | The term is not a claim about minds (a cut point on an existing score, a clamp). |

Two consequences of these rules should be kept in mind when the register is built.

- A `published finding (direction only)` label here never covers the coefficient. Every coefficient in the
  engine is a design choice; the code says so itself in most places.
- The engine's disposition axes (risk appetite, rule following, social orientation, autonomy, conflict mode)
  correspond to no published instrument. An axis term gets a `published finding` label only where the code
  itself names the trait the axis stands for (rule following as conscientiousness; risk appetite as low harm
  avoidance or sensation seeking) **and** evidence for that trait was seen. The reading of the axis is then
  the code's own assumption and the note says so.

### 0.3 Term ids

Ids follow the convention already used in the engine's `PROVENANCE` comments:
`<stage>.<output>.<trait>`, where the stage is the method name. Axis terms use the axis name
(`riskAppetite`, `ruleFollowing`, `socialOrient`, `autonomy`, `conflictMode`). Terms that take the Jungian
function profile as input use `.functions`. Terms that take a composite built from several facets use the
composite's name in the code plus `Composite` (for example `.conscientiousnessComposite`). Cut points that
turn a score into a category use `.score`. Rules that need several facets at once join them with `+`. Where
several ids share one row, braces list the alternatives: `deriveCuriosity.{STRUCTURAL,QUALITY}.x` stands
for two ids.

### 0.4 What this note does not cover

Other notes cover these terms; they appear in the census and in the register feed, marked "covered
elsewhere", and were not searched here:

- Rigid Perfectionism to reappraisal; Impulsivity to working-memory span; Cognitive-Perceptual Dysregulation
  to affect sensitivity; Attention Seeking to arousal; every Perseveration term; everything in
  `deriveHabitDefaults`, `deriveChannelModulationDefaults` and `deriveBeliefResistanceFactor`; the
  risk-appetite map for the novelty threshold; Depressivity to working-memory span; Anxiousness to
  associative reach; Separation Insecurity to arousal. (Companion note:
  `docs/research/2026-12-13-personality-terms-evidence-1.md`, which was not read for this note.)
- Habituation rate (all terms): `docs/research/2026-12-13-habituation-and-personality.md`.

The register file named in `CLAUDE.md` (`docs/research/provenance-register.yaml`) did not exist on disk when
this note was written.

---

## 1. Part 1: census

### 1.1 Inputs

- **Facets.** 25 PID-5-style facets, each a score in [0, 1] with 0.5 as neutral. Almost every facet term
  has the form `output += coefficient x (facet - 0.5)`, so a coefficient of 0.4 moves the output by at most
  0.2 in either direction. Two facets (Submissiveness, Unusual Beliefs) are used by no term.
- **Disposition axes.** Five categorical axes: risk appetite (conservative, measured, bold), rule following
  (strict, principled, flexible), social orientation (collaborative, independent, facilitative), autonomy
  (directed, semi-autonomous, autonomous), conflict mode (competing, collaborating, compromising, avoiding,
  accommodating). Where a number is needed, rule following becomes strict 0.8, principled 0.5, flexible 0.2;
  the code comment says "Rule-following axis is the eidos conscientiousness axis".
- **Jungian function profile.** Weights for the eight functions (Ni, Ne, Si, Se, Ti, Te, Fi, Fe).
- **Composites.** Several stages build Big Five stand-ins from facets and the rule-following number:
  - conscientiousness = (rule-following number + 1 - Impulsivity) / 2 (coping, recurring thought, search
    budget, pool);
  - neuroticism = (Anxiousness + Emotional Lability) / 2 (coping);
  - agreeableness = (1 - Callousness + 1 - Hostility + 1 - Manipulativeness) / 3 (coping);
  - extraversion = (1 - Withdrawal + 1 - Intimacy Avoidance) / 2 (coping);
  - isolation = (Withdrawal + Intimacy Avoidance) / 2 (recurring thought);
  - "openness" has two different definitions: (1 - Withdrawal + 1 - Suspiciousness + Risk Taking) / 3 in
    coping and recurring thought, and (1 - Withdrawal + 1 - Intimacy Avoidance + 1 - Suspiciousness) / 3 in
    the search budget and channel modulation.

### 1.2 Outputs and what reads them

| Output | What reads it, and what it does there |
|---|---|
| Capacity: `relationalComplexity` | `DefaultGraduationScorer`; ceiling on search depth in `SearchBudgetTickParticipant`; shown by `SearchBudgetPromptSection`. |
| Capacity: `associativeReach` | `BehavioralSynthesisPhase` (how strongly dispositions pull behaviour); ceiling on search laterality. |
| Capacity: `workingMemorySpan` | `BehavioralSynthesisPhase` (how fast the case-based average updates); ceiling on search breadth. |
| Personality domain weights | `CognitionCore`, into `ModulationContext`: how much reflection, experience, relationship, engagement and mood content counts. |
| `MoodBaseline` pleasure, arousal, dominance | The resting point that mood returns to (`MoodDecay`, `MoodConfig`). |
| Curiosity weights `STRUCTURAL`, `QUALITY`, `CENTRALITY` | `CuriositySignalGenerator`: multiply the score of curiosity questions about, in turn, unconnected or sparse knowledge, contradictory or low-confidence knowledge, and highly connected items. |
| CBR `temporalDecayDays` | `StrategyLearningOrchestrator`: how far back past cases still count (three times this many days). |
| CBR `minSimilarity`, `retrievalMode` | No reader found for the derived values. |
| `trustFormationRate` | `UserModelOrchestrator`, `RelationalSchemaEvolutionPhase`, `RelationshipStagePhase`: how fast trust in another party builds. |
| `conflictInterpretation` | Same readers: whether a conflict is read as something to repair, as information, neutrally, or as a reason to disengage. |
| Habit `habitThreshold`, `arousalOnset` | `HabitConfig`, `HabitReliabilityComputer` (covered elsewhere). |
| Reward profile `feedbackSpeed`, `noveltyDemand`, `masterySatisfaction` | Carried in `AffinityProfile`. Nothing reads them. |
| Graph `connectiveBias` | `EdgeInferencePhase` (how readily new links are inferred) and the breadth curve of the search budget. |
| Graph `inferenceStyle` | Nothing reads it. |
| Extraction `relationshipBias`, `affectSensitivity` | `MindMapExtractor`: confidence bias on extracted relationship links, and on extracted affective items. |
| Appraisal `fearOnsetThreshold` | `HeuristicGoalAppraisal`: fear about an active goal starts when its urgency exceeds 0.3 times this value (lower means fear sooner). |
| Appraisal `urgencyWeight` | `HeuristicGoalAppraisal`: scales fear and distress with a goal's urgency and damps hope. |
| Appraisal `relationshipWeight` | `HeuristicGoalAppraisal`: scales pity for a liked party whose prospects are bad. |
| Appraisal `selfStandardsStrictness`, `otherStandardsStrictness` | `HeuristicActionAppraisal`, which is not wired: a stricter standard makes pride (self) or admiration (other) harder to earn and weaker, and shame or reproach easier and stronger. Both values are also printed into the classifier prompt by `PersonalityMetadataEnricher`. |
| Appraisal `negativeReactivity`, `positiveReactivity` | `ReactivityGain` in `AppraisalTickParticipant`: gain on negative and on positive felt emotion after an event is appraised. |
| Habituation `habituationRate` | `AppraisalTickParticipant` (covered elsewhere). |
| Habituation `noveltyThreshold`, `repetitionTolerance` | `SearchBudgetTickParticipant` only: a stimulus met more often than the tolerance while still above the novelty threshold counts as a failure to habituate. |
| Habituation `domainModulation` | Nothing reads it. |
| Regulation `reappraisalCapacity`, `suppressionCapacity`, `redirectTendency`, `socialRegulationTendency` | `EmotionRegulationTickParticipant`, `RegulationCapacityModulator`, `RegulationStrategyPredictor`, `ProactiveRegulationParticipant`, `InteractionDynamics`: which way of regulating an emotion is chosen and how well it works. |
| Coping `planful`, `reinterpretation`, `avoidance`, `supportSeeking`, `acceptance` tendencies | `CopingGenerationPhase`, `CopingStrategyPredictor`, `DispositionWeightMapper`. |
| Coping `confrontation`, `disengagement`, `suppression` tendencies | `DispositionWeightMapper` only (resting level of three behaviour nodes). |
| Recurring thought thresholds, window, symptom weights | `RecurringThoughtScorer`: when a recurring thought counts as fixation, obsession or rumination. |
| Expression styles | Nothing reads them. |
| Search budget curves, `pathologicalThreshold`, `extremePeak`, interaction and fatigue terms | `SearchBudgetTickParticipant`, `SearchBudgetDescriptionGenerationPhase`: how arousal sets the depth, breadth, laterality and convergence of memory search. Convergence collapses to zero when arousal plus a failure-to-habituate flag exceeds `pathologicalThreshold`. |
| Pool `maxEffort`, `recoveryRate` | `DefaultCognitiveResourcePool`: size of the effort budget and how fast it refills. |
| `beliefResistanceFactor` | `BeliefRevisionPhase` (covered elsewhere). |

### 1.3 Census tables

Reading the tables: the id gives stage, output and trait. "Size" is the coefficient per unit of facet score
centred at 0.5, or the map values for an axis. "Where" points to the section of Part 2, or says "elsewhere"
for terms covered by the companion notes.

#### deriveCapacity

Each output starts at 0.55 + 0.4 x the mean of two function weights and is clamped to [0, 1].

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveCapacity.relationalComplexity.functions` | base rises with the Ti and Te weights | none | none | 2.4.18 |
| `deriveCapacity.associativeReach.functions` | base rises with the Ne and Ni weights | none | none | 2.4.18 |
| `deriveCapacity.workingMemorySpan.functions` | base rises with the Te and Si weights | none | none | 2.4.18 |
| `deriveCapacity.workingMemorySpan.impulsivity` | -0.2 | "design choice"; Kofler 2024 and Heydarloo 2024 named as not supporting it | CB + CNS; ID | elsewhere |
| `deriveCapacity.associativeReach.anxiousness` | -0.2 | attentional narrowing; McCrae & Costa 1989, Gore & Widiger 2013 | CB | elsewhere |
| `deriveCapacity.workingMemorySpan.depressivity` | -0.1 | Nikolin 2021 | CA | elsewhere |
| `deriveCapacity.workingMemorySpan.distractibility` | -0.2 | Martinussen 2005 (meta-analysis, children with ADHD); the step to the facet is called a design choice | CB | 2.4.11 |
| `deriveCapacity.workingMemorySpan.cognitivePerceptualDysregulation` | -0.1 | Siddi 2017 | CB | 2.4.11 |
| `deriveCapacity.associativeReach.perseveration` | -0.1 | Fischer 2026 | COR | elsewhere |

#### derivePersonality

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `derivePersonality.domainWeights.functions` | table: Ni reflection 1.5, experience 0.8; Te experience 1.3, reflection 1.0; Fi reflection 1.2, relationship 1.1; Fe relationship 1.4, engagement 1.3; Se experience 1.5, mood 0.7; Si experience 1.2, reflection 0.9; Ne reflection 1.3, experience 1.1; Ti reflection 1.4, experience 0.9 | none | none | 2.4.18 |

#### deriveMoodBaseline

Header comment: "Design heuristic, loosely after Mehrabian (1996) PAD temperament (extraversion -> +P +A +D;
sense of control -> +D). Magnitudes are not empirical." Outputs are clamped to [-1, 1].

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveMoodBaseline.pleasure.riskAppetite` | conservative -0.1, bold +0.1 | header comment | design; Mehrabian 1996 CB | 2.4.7 |
| `deriveMoodBaseline.arousal.socialOrient` | independent -0.1, collaborative +0.1, facilitative +0.05 | header comment | design; CB | 2.4.7 |
| `deriveMoodBaseline.dominance.autonomy` | directed -0.2, autonomous +0.2 | header comment | design; CB | 2.4.7 |
| `deriveMoodBaseline.pleasure.riskTaking` | +0.4 | none | none | 2.4.7 |
| `deriveMoodBaseline.arousal.emotionalLability` | +0.4 | none | none | 2.4.7 |
| `deriveMoodBaseline.dominance.withdrawal` | -0.4 | none | none | 2.4.7 |
| `deriveMoodBaseline.pleasure.anhedonia` | -0.4 | Meehl 1975; Germans & Kring 2000 | CB | 2.4.7 |
| `deriveMoodBaseline.arousal.anhedonia` | -0.3 | same | CB | 2.4.7 |
| `deriveMoodBaseline.pleasure.depressivity` | -0.4 | Mehrabian 1996; Seligman 1975 | CB | 2.4.7 |
| `deriveMoodBaseline.dominance.depressivity` | -0.4 | same | CB | 2.4.7 |
| `deriveMoodBaseline.arousal.separationInsecurity` | +0.15 | Mikulincer & Shaver 2003 | CB | elsewhere |
| `deriveMoodBaseline.arousal.attentionSeeking` | +0.1 | "design choice"; King 1988 | UNC | elsewhere |
| `deriveMoodBaseline.pleasure.anxiousness` | -0.3 | "Mehrabian (1996): trait anxiety = -P +A -D" | CB | 2.4.7 |
| `deriveMoodBaseline.arousal.anxiousness` | +0.3 | same | CB | 2.4.7 |
| `deriveMoodBaseline.dominance.anxiousness` | -0.3 | same | CB | 2.4.7 |

#### deriveCuriosity

Comment: "design heuristic". Each weight starts at 1.0. (A goal whose text contains "strategic" adds 0.2;
that is not a personality term.)

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveCuriosity.STRUCTURAL.autonomy` | directed 0.8, semi-autonomous 1.0, autonomous 1.2 | "design heuristic" | design | 2.4.12 |
| `deriveCuriosity.QUALITY.ruleFollowing` | flexible 0.8, principled 1.0, strict 1.2 | "design heuristic" | design | 2.4.12 |
| `deriveCuriosity.CENTRALITY.socialOrient` | independent 0.8, collaborative 1.2, facilitative 1.2 | "design heuristic" | design | 2.4.12 |
| `deriveCuriosity.STRUCTURAL.withdrawal` | -0.2 | none | none | 2.4.12 |
| `deriveCuriosity.QUALITY.impulsivity` | -0.2 | none | none | 2.4.12 |
| `deriveCuriosity.CENTRALITY.riskTaking` | +0.2 | none | none | 2.4.12 |
| `deriveCuriosity.{STRUCTURAL,QUALITY,CENTRALITY}.anhedonia` | -0.15 each | Silvia 2006 | CB | 2.4.12 |

#### deriveCbrStrategy

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveCbrStrategy.minSimilarity.ruleFollowing` | flexible 0.35, principled 0.5, strict 0.65 | none | none | 2.4.13 |
| `deriveCbrStrategy.temporalDecayDays.riskAppetite` | conservative 60, measured 90, bold 120 days | "Design heuristic: bolder agents keep older, less certain cases in play" | design | 2.4.13 |
| `deriveCbrStrategy.retrievalMode.ruleFollowing` | flexible SEMANTIC_ONLY, principled HYBRID, strict FEATURE_ONLY | none | none | 2.4.13 |
| `deriveCbrStrategy.minSimilarity.impulsivity` | -0.2 (clamped to 0.1 to 0.9) | none | none | 2.4.13 |
| `deriveCbrStrategy.temporalDecayDays.riskTaking` | +60 days per unit | "design heuristic" | design | 2.4.13 |
| `deriveCbrStrategy.temporalDecayDays.anhedonia` | -30 days per unit | Pulcu 2014; the step to the output is called a design choice | CB | 2.4.13 |
| `deriveCbrStrategy.temporalDecayDays.irresponsibility` | -20 days per unit (floor 30 days) | Manning 2014 | CB | 2.4.13 |

#### deriveSocialCognition

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveSocialCognition.trustFormationRate.socialOrient` | independent 0.3, collaborative 0.7, facilitative 0.7 | "Trust propensity is an Agreeableness facet (Costa & McCrae 1992); magnitudes heuristic" | CB | 2.4.8 |
| `deriveSocialCognition.trustFormationRate.suspiciousness` | -0.4 (clamped to 0.05 to 0.95) | none | none | 2.4.8 |
| `deriveSocialCognition.conflictInterpretation.conflictMode` | collaborating REPAIR, accommodating REPAIR, competing INFORMATION, compromising NEUTRAL, avoiding DISENGAGE | Thomas 1992 | not in the audit table | 2.4.8 |

#### deriveHabitDefaults

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveHabitDefaults.habitThreshold.impulsivity` | -10 per unit | design choice | none | elsewhere |
| `deriveHabitDefaults.arousalOnset.anxiousness` | +0.4 | design choice | none | elsewhere |

#### deriveRewardProfile (restored)

Every term carries `PROVENANCE(...): unsourced ... not yet searched with a browser (2026-12-13)` in the code.
The design document (`docs/specs/issue-543-affinity-profile-yaml/2026-12-07-affinity-profile-design.md`)
gives these rationales: "Impulsivity predicts inability to delay gratification (Whiteside & Lynam 2001,
direction). Risk appetite predicts comfort with acting on incomplete information. Rigid perfectionism predicts
tolerance for slow, thorough feedback loops."; "Risk taking and impulsivity are facets of sensation seeking
(Zuckerman 1994, direction). Withdrawal and anxiousness predict avoidance of novel situations (direction from
PID-5 trait descriptions)."; "Rigid perfectionism predicts valuing competence and correctness (direction from
PID-5 trait descriptions). Perseveration predicts sustained effort toward goals. Impulsivity predicts
impatience with mastery processes." It ends each with "Coefficients are design choices." The design document
states a facet coefficient as the largest shift at a facet score of 1.0 (for example +0.15); that is the same
thing as the code's value per unit of facet score (0.3). Each score is clamped to [0, 1] and then cut into
three categories.

| Term id | Size | Claim or citation | Audit | Where |
|---|---|---|---|---|
| `deriveRewardProfile.feedbackSpeed.riskAppetite` | base: conservative 0.2, measured 0.5, bold 0.8 | design document (above) | none | 2.3.1 |
| `deriveRewardProfile.feedbackSpeed.ruleFollowing` | flexible +0.15, strict -0.15 | none | none | 2.3.1 |
| `deriveRewardProfile.feedbackSpeed.impulsivity` | +0.3 | Whiteside & Lynam 2001 (design document) | CB | 2.3.1 |
| `deriveRewardProfile.feedbackSpeed.rigidPerfectionism` | -0.2 | design document, no source | none | 2.3.1 |
| `deriveRewardProfile.feedbackSpeed.riskTaking` | +0.2 | design document, no source | none | 2.3.1 |
| `deriveRewardProfile.feedbackSpeed.score` | FAST above 0.67, SLOW below 0.33, otherwise MODERATE | none | none | 2.3.1 |
| `deriveRewardProfile.noveltyDemand.riskAppetite` | base: conservative 0.2, measured 0.5, bold 0.8 | none | none | 2.3.2 |
| `deriveRewardProfile.noveltyDemand.riskTaking` | +0.3 | Zuckerman 1994 (design document) | CB | 2.3.2 |
| `deriveRewardProfile.noveltyDemand.impulsivity` | +0.2 | Zuckerman 1994 (design document) | CB | 2.3.2 |
| `deriveRewardProfile.noveltyDemand.withdrawal` | -0.3 | "direction from PID-5 trait descriptions" | none | 2.3.2 |
| `deriveRewardProfile.noveltyDemand.anxiousness` | -0.2 | same | none | 2.3.2 |
| `deriveRewardProfile.noveltyDemand.score` | HIGH above 0.67, LOW below 0.33, otherwise MODERATE | none | none | 2.3.2 |
| `deriveRewardProfile.masterySatisfaction.ruleFollowing` | base: flexible 0.35, principled 0.6, strict 0.8 (the code comment records that the design gives 0.3 for flexible) | none | none | 2.3.3 |
| `deriveRewardProfile.masterySatisfaction.rigidPerfectionism` | +0.3 | "direction from PID-5 trait descriptions" | none | 2.3.3 |
| `deriveRewardProfile.masterySatisfaction.perseveration` | +0.2 | design document, no source | none | elsewhere |
| `deriveRewardProfile.masterySatisfaction.impulsivity` | -0.2 | design document, no source | none | 2.3.3 |
| `deriveRewardProfile.masterySatisfaction.score` | HIGH above 0.67, LOW below 0.33, otherwise MODERATE | none | none | 2.3.3 |

#### deriveGraphStructure

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveGraphStructure.connectiveBias.functions` | the share of the function weight held by Ni, Fe, Ne and Fi | none | none | 2.3.5 |
| `deriveGraphStructure.connectiveBias.withdrawal` | -0.2 | "Detachment -> reduced social node connectivity (McCrae & Costa 1989, Gore & Widiger 2013)" | CB | 2.3.5 |
| `deriveGraphStructure.inferenceStyle.connectiveBias` (restored) | CONNECTIVE above 0.6, CATEGORICAL below 0.4, otherwise BALANCED | `PROVENANCE`: unsourced | none | 2.3.5 |

#### deriveExtractionBias

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveExtractionBias.relationshipBias.functions` | 0.8 + 0.6 x the share held by Ni, Te, Ti, Si | none | none | 2.4.18 |
| `deriveExtractionBias.affectSensitivity.functions` | 0.8 + 0.6 x the share held by Fe, Fi | none | none | 2.4.18 |
| `deriveExtractionBias.relationshipBias.callousness` | -0.2 | Blair 2005 | CB | 2.4.14 |
| `deriveExtractionBias.affectSensitivity.emotionalLability` | +0.2 | McCrae & Costa 1989; Gore & Widiger 2013 | CB | 2.4.14 |
| `deriveExtractionBias.relationshipBias.separationInsecurity` | +0.15 | Mikulincer & Shaver 2003 | CB | 2.4.14 |
| `deriveExtractionBias.affectSensitivity.restrictedAffectivity` | -0.2 | Trevisan 2019 (meta-analysis, 66 samples, r = -.162); the step to the facet is called a design choice | CA | 2.4.14 |
| `deriveExtractionBias.affectSensitivity.cognitivePerceptualDysregulation` | -0.1 | Ozdemir 2025 | CA + CNS | elsewhere |

#### deriveAppraisalWeights

Each weight is 1 + the sum of its terms, clamped to [0.5, 1.5]. Javadoc: "The cited works support the
direction of each term; none gives an effect size for these weights, so the coefficients and their order are
design choices." Audit 2 has all ten cited sources as CB with the note "Directions not checked against the
text".

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveAppraisalWeights.fearOnsetThreshold.functions` | 0.05 x (Ni -1, Ne -0.747, Si +0.747, Se +1), weighted | none | none | 2.4.18 |
| `deriveAppraisalWeights.urgencyWeight.functions` | 0.05 x (Te +1, Fe +1, Ne -1, Se -1), weighted | none | none | 2.4.18 |
| `deriveAppraisalWeights.relationshipWeight.functions` | 0.075 x (Fe +1, Fi +0.665, Ti -1, Te -0.665), weighted | "T/F correlates with Agreeableness (McCrae & Costa 1989, r ~ .3, not checked)" | CB | 2.4.18 |
| `deriveAppraisalWeights.fearOnsetThreshold.riskAppetite` | conservative -0.075, bold +0.075 | Cloninger 1987 | CB | 2.4.2 |
| `deriveAppraisalWeights.selfStandardsStrictness.ruleFollowing` | strict +0.15, flexible -0.15 | none | none | 2.4.5 |
| `deriveAppraisalWeights.otherStandardsStrictness.ruleFollowing` | strict +0.10, flexible -0.10 | none | none | 2.4.5 |
| `deriveAppraisalWeights.relationshipWeight.socialOrient` | collaborative +0.05, facilitative +0.075, independent -0.05 | none | none | 2.4.4 |
| `deriveAppraisalWeights.otherStandardsStrictness.socialOrient` | collaborative -0.05, facilitative -0.075, independent +0.05 | none | none | 2.4.5 |
| `deriveAppraisalWeights.fearOnsetThreshold.anxiousness` | -0.5 | "threat bias, Bar-Haim et al. 2007; BIS, Gray & McNaughton 2000" | CB | 2.4.2 |
| `deriveAppraisalWeights.fearOnsetThreshold.emotionalLability` | -0.15 | "Negative Affectivity" | none | 2.4.2 |
| `deriveAppraisalWeights.fearOnsetThreshold.depressivity` | -0.15 | "Negative Affectivity" | none | 2.4.2 |
| `deriveAppraisalWeights.fearOnsetThreshold.riskTaking` | +0.2 | "low harm avoidance, Cloninger 1987; Zuckerman 1994" | CB | 2.4.2 |
| `deriveAppraisalWeights.urgencyWeight.emotionalLability` | +0.4 | "negative urgency, Whiteside & Lynam 2001; Cyders & Smith 2008" | CB | 2.4.6 |
| `deriveAppraisalWeights.urgencyWeight.impulsivity` | +0.3 | same | CB | 2.4.6 |
| `deriveAppraisalWeights.urgencyWeight.anxiousness` | +0.2 | none | none | 2.4.6 |
| `deriveAppraisalWeights.relationshipWeight.callousness` | -0.5 | "low empathic concern, Blair 2005" | CB | 2.4.4 |
| `deriveAppraisalWeights.relationshipWeight.separationInsecurity` | +0.2 | Downey & Feldman 1996 | CB | 2.4.4 |
| `deriveAppraisalWeights.relationshipWeight.withdrawal` | -0.1 | "Detachment" | none | 2.4.4 |
| `deriveAppraisalWeights.selfStandardsStrictness.rigidPerfectionism` | +0.5 | "self-oriented perfectionism, Hewitt & Flett 1991" | CB | 2.4.5 |
| `deriveAppraisalWeights.selfStandardsStrictness.irresponsibility` | -0.2 | "low Conscientiousness" | none | 2.4.5 |
| `deriveAppraisalWeights.otherStandardsStrictness.hostility` | +0.4 | "trait anger and other-blame appraisal, Kuppens et al. 2007" | CB | 2.4.5 |
| `deriveAppraisalWeights.otherStandardsStrictness.rigidPerfectionism` | +0.2 | "other-oriented perfectionism, Hewitt & Flett 1991" | CB | 2.4.5 |
| `deriveAppraisalWeights.otherStandardsStrictness.suspiciousness` | +0.1 | "hostile attribution, Crick & Dodge 1994" | CB | 2.4.5 |
| `deriveAppraisalWeights.negativeReactivity.anxiousness` | +0.5 | Larsen & Ketelaar 1991; Carver & White 1994; "Which PID-5 facets stand in for neuroticism / BIS, and every magnitude, are design choices." | CB | 2.4.3 |
| `deriveAppraisalWeights.negativeReactivity.emotionalLability` | +0.5 | same | CB | 2.4.3 |
| `deriveAppraisalWeights.negativeReactivity.hostility` | +0.3 | same | CB | 2.4.3 |
| `deriveAppraisalWeights.negativeReactivity.depressivity` | +0.2 | same | CB | 2.4.3 |
| `deriveAppraisalWeights.positiveReactivity.anhedonia` | -0.5 | Larsen & Ketelaar 1991; Carver & White 1994; "Low Detachment (low Anhedonia, low Withdrawal) standing in for extraversion / BAS, and every magnitude, are design choices." | CB | 2.4.3 |
| `deriveAppraisalWeights.positiveReactivity.withdrawal` | -0.3 | same | CB | 2.4.3 |

#### deriveHabituationConfig

Repetition tolerance has a floor of 2.0.

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveHabituationConfig.habituationRate.riskAppetite` | conservative 0.1, measured 0.2, bold 0.3 | `PROVENANCE`: contested | see the habituation note | elsewhere |
| `deriveHabituationConfig.noveltyThreshold.riskAppetite` | conservative 0.2, measured 0.3, bold 0.4 | design choice | design | elsewhere |
| `deriveHabituationConfig.repetitionTolerance.ruleFollowing` | flexible 3, principled 5, strict 7 | "Design heuristic" | design | 2.4.15 |
| `deriveHabituationConfig.repetitionTolerance.autonomy` | directed +1, autonomous -1 | "Design heuristic" | design | 2.4.15 |
| `deriveHabituationConfig.habituationRate.impulsivity` | +0.2 | see the habituation note | | elsewhere |
| `deriveHabituationConfig.noveltyThreshold.riskTaking` | +0.2 | design choice | design | 2.4.15 |
| `deriveHabituationConfig.repetitionTolerance.impulsivity` | -2.0 | none | none | 2.4.15 |
| `deriveHabituationConfig.habituationRate.perseveration` | -0.1 | covered elsewhere | | elsewhere |
| `deriveHabituationConfig.repetitionTolerance.perseveration` | +1.0 | covered elsewhere | | elsewhere |
| `deriveHabituationConfig.habituationRate.rigidPerfectionism` | -0.1 | see the habituation note | | elsewhere |
| `deriveHabituationConfig.repetitionTolerance.rigidPerfectionism` | +1.0 | Stahl 2015; the link is called a design choice | CB | 2.4.15 |
| `deriveHabituationConfig.habituationRate.anxiousness` | -0.1 | Blackford 2013; Avery & Blackford 2016 | CB | elsewhere |
| `deriveHabituationConfig.noveltyThreshold.anxiousness` | -0.1 | same comment | CB | 2.4.15 |
| `deriveHabituationConfig.domainModulation.goals` (restored) | 0.5 for each subgraph type that a goal's text names | `PROVENANCE`: unsourced | none | 2.3.6 |

#### deriveRegulationDefaults

Header comment: "Directions follow Gross & John (2003) ... social regulation with affiliation (Rime 2009).
All magnitudes are design heuristics." (Both sources CB.) Starting values: reappraisal 0.5, suppression 0.5,
redirect 0.3, social regulation 0.5. Axis values not listed are 0.

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveRegulationDefaults.reappraisalCapacity.conflictMode` | collaborating +0.10, accommodating -0.05, competing -0.05, avoiding -0.15 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.autonomy` | autonomous +0.10, directed -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.ruleFollowing` | flexible +0.10, strict -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.riskAppetite` | bold +0.05, conservative -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.socialOrient` | collaborative +0.05, facilitative +0.05, independent -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.conflictMode` | avoiding +0.10, accommodating +0.10, collaborating -0.05, competing -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.socialOrient` | independent +0.05, collaborative -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.riskAppetite` | conservative +0.10, bold -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.autonomy` | directed +0.05, autonomous -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.ruleFollowing` | strict +0.05, flexible -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.redirectTendency.conflictMode` | avoiding +0.15, accommodating +0.05, collaborating -0.05, competing -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.redirectTendency.riskAppetite` | conservative +0.10, bold -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.redirectTendency.autonomy` | directed +0.05, autonomous -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.redirectTendency.socialOrient` | independent +0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.redirectTendency.ruleFollowing` | flexible -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.socialRegulationTendency.socialOrient` | collaborative +0.10, facilitative +0.10, independent -0.10 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.socialRegulationTendency.conflictMode` | accommodating +0.10, collaborating +0.05, avoiding -0.10, competing -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.socialRegulationTendency.autonomy` | directed +0.05, autonomous -0.05 | header comment | design; CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.emotionalLability` | -0.2 | none | none | 2.4.9 |
| `deriveRegulationDefaults.socialRegulationTendency.callousness` | -0.3 | none | none | 2.4.9 |
| `deriveRegulationDefaults.socialRegulationTendency.withdrawal` | -0.2 | none | none | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.depressivity` | -0.1 | Joormann & Gotlib 2010 | CB | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.rigidPerfectionism` | -0.1 | Vois 2026 | ID + CNS | elsewhere |
| `deriveRegulationDefaults.reappraisalCapacity.separationInsecurity` | -0.1 | Read 2018 | CB (read in full here) | 2.4.9 |
| `deriveRegulationDefaults.reappraisalCapacity.restrictedAffectivity` | -0.15 | Preece 2023 | CB | 2.4.9 |
| `deriveRegulationDefaults.suppressionCapacity.restrictedAffectivity` | +0.2 | Gross & John 2003 | CB | 2.4.9 |

#### deriveCopingDefaults

Cited source for the whole stage: Connor-Smith & Flachsbart 2007 (CB). Composites are defined in 1.1.

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveCopingDefaults.planfulTendency.conscientiousnessComposite` | equals the composite | Connor-Smith & Flachsbart 2007 | CB | 2.4.16 |
| `deriveCopingDefaults.reinterpretationTendency.opennessComposite` | equals the composite | same | CB | 2.4.16 |
| `deriveCopingDefaults.avoidanceTendency.neuroticismComposite` | equals the composite | same | CB | 2.4.16 |
| `deriveCopingDefaults.supportSeekingTendency.agreeablenessComposite+extraversionComposite` | mean of the two | same | CB | 2.4.16 |
| `deriveCopingDefaults.acceptanceTendency.neuroticismComposite` | 1 minus the composite | same | CB | 2.4.16 |
| `deriveCopingDefaults.confrontationTendency.extraversionComposite+conscientiousnessComposite` | mean of the two | same | CB | 2.4.16 |
| `deriveCopingDefaults.disengagementTendency.neuroticismComposite+conscientiousnessComposite` | (neuroticism + 1 - conscientiousness) / 2 | same | CB | 2.4.16 |
| `deriveCopingDefaults.disengagementTendency.irresponsibility` | +0.2 | "Connor-Smith 2007 meta (N=33,094): low C -> disengagement coping" | CB | 2.4.16 |
| `deriveCopingDefaults.suppressionTendency.neuroticismComposite+ruleFollowing` | mean of neuroticism and the rule-following number | same | CB | 2.4.16 |

#### deriveRecurringThoughtConfig

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveRecurringThoughtConfig.fixationThreshold.anxiousness` | -0.2 | Eysenck 1967 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.fixationThreshold.emotionalLability` | -0.1 | Eysenck 1967 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.obsessionThreshold.conscientiousnessComposite` | +0.15 | Roberts 2014 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.ruminationThreshold.isolationComposite` | -0.15 | Nolen-Hoeksema 1991 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.ruminationThreshold.depressivity` | -0.1 | Nolen-Hoeksema 1991 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.fixationThreshold.perseveration` | -0.15 | covered elsewhere | | elsewhere |
| `deriveRecurringThoughtConfig.fixationThreshold.rigidPerfectionism` | -0.1 | Xie 2019 (meta-analysis) | CA (number of studies not visible) | 2.4.1 |
| `deriveRecurringThoughtConfig.fixationThreshold.separationInsecurity` | -0.1 | design choice | design | 2.4.1 |
| `deriveRecurringThoughtConfig.recurrenceWindow.opennessComposite` | days = round(7 + (composite - 0.5) x 4), minimum 3 | DeYoung 2015 | CB | 2.4.1 |
| `deriveRecurringThoughtConfig.symptomWeights.arousalTrajectory.anxiousness` | when Anxiousness is above 0.6: 1 + (Anxiousness - 0.5) | none | none | 2.4.1 |
| `deriveRecurringThoughtConfig.symptomWeights.valence.emotionalLability` | same condition: 1 + (Emotional Lability - 0.5) | none | none | 2.4.1 |
| `deriveRecurringThoughtConfig.symptomWeights.attentionalCapture.conscientiousnessComposite` | when the composite is above 0.6: 1 - (composite - 0.5) x 0.5 | none | none | 2.4.1 |

#### deriveExpressionStyles (restored)

Each rule picks one of four fixed phrases for a character drive from two or three facets, using "high" (score
at or above 0.7) and "low" (at or below 0.3). Every rule carries `PROVENANCE(...): unsourced`. The sources
cited before the removal are all CB in audit 2.

| Term id | Rule | Cited before removal | Audit | Where |
|---|---|---|---|---|
| `deriveExpressionStyles.triumph.grandiosity+callousness` | high Grandiosity and high Callousness: "public, theatrical, needs audience to witness"; high Grandiosity and low Callousness: "expansive, generous, wants to share the glory"; low Grandiosity: "private, quiet satisfaction, deflects credit" | McAdams 2001 | CB | 2.3.4 |
| `deriveExpressionStyles.gloating.grandiosity+callousness+manipulativeness` | all three high: "savoring, deliberate, wants the other to know"; high Callousness without high Grandiosity: "cold satisfaction, indifferent rather than triumphant"; low Callousness: "uncomfortable with others' misfortune, suppresses it" | Paulhus & Williams 2002 | CB | 2.3.4 |
| `deriveExpressionStyles.scheming.manipulativeness+suspiciousness` | high Manipulativeness and high Suspiciousness: "elaborate, multi-step, assumes others are doing the same"; high and low: "opportunistic, charm-based, reads openings not threats"; low Manipulativeness: "transparent, prefers direct negotiation" | Mischel & Shoda 1995 | CB | 2.3.4 |
| `deriveExpressionStyles.proving-worth.grandiosity+hostility` | high Grandiosity and high Hostility: "combative, proving through dominance and comparison"; high and low: "demonstrative, seeking admiration through competence display"; low Grandiosity: "quiet competence, lets work speak, uncomfortable with praise" | Krueger 2012 | CB | 2.3.4 |
| `deriveExpressionStyles.gallantry.callousness+suspiciousness` | low Callousness and low Suspiciousness: "genuine, protective, feels others' vulnerability"; low Callousness and high Suspiciousness: "cautious protectiveness, helps but watches for betrayal"; high Callousness: "instrumental, helps when it serves a purpose" | Costa & McCrae 1992 | CB | 2.3.4 |
| `deriveExpressionStyles.distrust.suspiciousness+hostility` | high Suspiciousness and high Hostility: "aggressive vigilance, reads threats into neutral behavior"; high and low: "watchful withdrawal, avoids rather than confronts"; low Suspiciousness: "trusts by default, slow to suspect" | Krueger 2012 | CB | 2.3.4 |
| `deriveExpressionStyles.territorial.hostility+riskTaking` | high Hostility and high Risk Taking: "aggressive, preemptive, expands boundaries"; high and low: "defensive, reactive, guards existing ground"; low Hostility: "shares space easily, low boundary sensitivity" | Patrick, Fowles & Krueger 2009 | CB | 2.3.4 |

#### deriveSearchBudgetDefaults

Header comment: "Directions follow the cited findings; every number is a design choice". Defaults before the
terms: steepness 6.0 (breadth), 6.0 (laterality), 3.0 (depth), 6.0 (convergence); midpoints 0.5;
`pathologicalThreshold` 1.4; `extremePeak` 0.85. "Openness" here is the second composite in 1.1.

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveSearchBudgetDefaults.breadthSteepness.connectiveBias` | +4.0 | DeYoung 2015; Grajzel, Acar & Singer 2023 | CB (r not visible) | 2.4.10 |
| `deriveSearchBudgetDefaults.breadthSteepness.riskTaking` | +2.0 | same; use for Risk Taking called a design choice | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.breadthMidpoint.connectiveBias` | -0.2 | same | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityMidpoint.opennessComposite` | -0.3 | DeYoung 2015 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.depthMidpoint.conscientiousnessComposite` | -0.3 | Krueger 2012 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.convergenceMidpoint.conscientiousnessComposite` | -0.2 | Krueger 2012 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.pathologicalThreshold.anxiousness` | -0.6 (floor 0.5) | Davis & Nolen-Hoeksema 2000 | CB | 2.4.1 |
| `deriveSearchBudgetDefaults.pathologicalThreshold.emotionalLability` | -0.4 | same | CB | 2.4.1 |
| `deriveSearchBudgetDefaults.depthMidpoint.anhedonia` | +0.15 | Pillny 2026 (g = -0.28 for major depression) | CA | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityMidpoint.perseveration` | +0.15 | Chamberlain 2006 | | elsewhere |
| `deriveSearchBudgetDefaults.convergenceMidpoint.perseveration` | -0.1 | Chamberlain 2006 | | elsewhere |
| `deriveSearchBudgetDefaults.convergenceMidpoint.rigidPerfectionism` | -0.1 | design choice | design | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityMidpoint.rigidPerfectionism` | +0.1 | design choice | design | 2.4.10 |
| `deriveSearchBudgetDefaults.depthMidpoint.distractibility` | +0.15 | Esterman 2014 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.breadthSteepness.distractibility` | +0.1 | Esterman 2014 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityMidpoint.eccentricity` | -0.1 | Carson 2003; Wang 2018 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.breadthSteepness.eccentricity` | +0.1 | same | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityMidpoint.deceitfulness` | -0.1 | Bereczkei 2014, 2017 | UNC (2014), CB (2017) | 2.4.10 |
| `deriveSearchBudgetDefaults.depthMidpoint.deceitfulness` | -0.1 | same | same | 2.4.10 |
| `deriveSearchBudgetDefaults.depthMidpoint.cognitivePerceptualDysregulation` | +0.1 | Guralnik 2000 | CB | 2.4.10 |
| `deriveSearchBudgetDefaults.extremePeak.anxiousness` | -0.3 (clamped to 0.5 to 0.95) | none ("after the Yerkes-Dodson inverted U" for the default) | none | 2.4.10 |
| `deriveSearchBudgetDefaults.extremePeak.emotionalLability` | -0.2 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{depthPeak,convergencePeak}.conscientiousnessComposite` | + composite x 0.1 and x 0.08 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{breadthPeak,lateralityPeak}.opennessComposite` | + composite x 0.05 and x 0.08 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.amplificationThreshold.conscientiousnessComposite` | - composite x 0.1 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{depthDecay,convergenceDecay}.anxiousness` | + (Anxiousness - 0.3) x 2.0; + Anxiousness x 1.5 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{depthDecay,convergenceDecay}.conscientiousnessComposite` | - composite x 1.5; - composite x 1.0 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{breadthDecay,lateralityDecay}.opennessComposite` | + (1 - composite) x 2.0; + (1 - composite) x 1.5 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.lateralityDecay.impulsivity` | + Impulsivity x 1.0 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.depthAmplification.conscientiousnessComposite` | + composite x 1.0 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.depthAmplification.anxiousness` | - Anxiousness x 0.5 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.{breadthAmplification,lateralityAmplification}.opennessComposite` | - (1 - composite) x 1.5; - (1 - composite) x 1.2 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.convergenceAmplification.anxiousness` | - Anxiousness x 2.0 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.convergenceAmplification.conscientiousnessComposite` | + composite x 0.8 | none | none | 2.4.10 |
| `deriveSearchBudgetDefaults.fatigueDepth.conscientiousnessComposite` | - 0.08 x (1 - composite) | "motivated by Hockey 1997" (config class) | not checked here | 2.4.10 |
| `deriveSearchBudgetDefaults.{fatigueBreadth,fatigueLat}.opennessComposite` | - (0.15 + (1 - composite) x 0.15); - (0.1 + (1 - composite) x 0.1) | same | not checked here | 2.4.10 |
| `deriveSearchBudgetDefaults.fatigueLat.impulsivity` | + Impulsivity x 0.15 | same | not checked here | 2.4.10 |
| `deriveSearchBudgetDefaults.fatigueConv.conscientiousnessComposite` | + composite x 0.2 | same | not checked here | 2.4.10 |
| `deriveSearchBudgetDefaults.fatigueConv.anxiousness` | - Anxiousness x 0.15 | same | not checked here | 2.4.10 |
| `deriveChannelModulationDefaults.*` (eight terms: conscientiousness composite x 0.08, 0.06, 0.08; "openness" composite x 0.10, 0.08, 0.06, 0.08; Anxiousness x 0.08) | as listed | covered elsewhere | | elsewhere |

#### derivePoolConfig

`maxEffort` has a floor of 3.

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `derivePoolConfig.maxEffort.conscientiousnessComposite` | whole part of 6 + composite x 8 | none | none | 2.4.17 |
| `derivePoolConfig.recoveryRate.conscientiousnessComposite` | 0.3 + composite x 0.4 | none | none | 2.4.17 |
| `derivePoolConfig.maxEffort.anhedonia` | -3 per unit | Wen 2024 | CB | 2.4.17 |
| `derivePoolConfig.maxEffort.depressivity` | -2 per unit | Pillny 2026 | CA | 2.4.17 |
| `derivePoolConfig.maxEffort.rigidPerfectionism` | +3 per unit | Philp 2012 | CB | 2.4.17 |
| `derivePoolConfig.maxEffort.distractibility` | -2 per unit | Esterman & Rothlein 2019 | CB | 2.4.17 |
| `derivePoolConfig.maxEffort.irresponsibility` | -3 per unit | Credé 2017 (N = 66,807 seen in the PubMed abstract by audit 2) | CB | 2.4.17 |

#### deriveBeliefResistanceFactor

| Term id | Size | Claim or citation in the code | Audit | Where |
|---|---|---|---|---|
| `deriveBeliefResistanceFactor.beliefResistanceFactor.rigidPerfectionism` | +0.4 | covered elsewhere | | elsewhere |
| `deriveBeliefResistanceFactor.beliefResistanceFactor.perseveration` | +0.3 | covered elsewhere | | elsewhere |
| `deriveBeliefResistanceFactor.beliefResistanceFactor.suspiciousness` | +0.2 | covered elsewhere | | elsewhere |

`deriveTemporalFocus` (input: goal text) and `derivePersonalityDominance` (input: a summary of mood during
formation) take no facet, axis or function weight, so they contain no term of the kind counted here.

---

## 2. Part 2: evidence

Order: first how the facets relate to other trait scales (2.1), because most terms rest on a step from a
facet to some better-studied trait; then one entry per source (2.2); then the restored derivations (2.3);
then the remaining terms, grouped by output and ordered by the largest coefficient in each group (2.4);
then things noticed along the way (2.5). Each group gives the human measure the terms stand for and the
near-misses that do not count, the search log, the sources (by the key used in 2.2), how safely the trait
scale in the study maps onto the facet or axis, and a verdict per term.

### 2.1 How the facets relate to other trait scales

**Facet by Big Five correlations (full text read).** Barchi-Ferreira & Osório 2022 give a table of
correlations between every PID-5 facet and the five NEO-FFI-R domains (N = 730 Brazilian community adults,
paper-and-pencil PID-5; table "convergent validity indicators using NEO-FFI as reference"). This is the only
facet-level table against the Big Five that could be read in this session. Caveats from the paper: the
sample is one country and mostly women (67.8%), and "a floor effect was verified in 97.7% of the items"
(abstract). The values below are copied from that table (N = Neuroticism, E = Extraversion, O = Openness,
A = Agreeableness, C = Conscientiousness).

| Facet | N | E | O | A | C |
|---|---|---|---|---|---|
| Emotional Lability | .51 | -.05 | .13 | -.09 | -.22 |
| Anxiousness | .70 | -.26 | .04 | -.19 | -.24 |
| Separation Insecurity | .44 | -.06 | -.09 | -.19 | -.23 |
| Submissiveness | .41 | -.09 | .08 | -.11 | -.30 |
| Hostility | .46 | -.23 | -.13 | -.60 | -.29 |
| Perseveration | .50 | -.22 | -.02 | -.33 | -.34 |
| Withdrawal | .38 | -.67 | -.16 | -.38 | -.31 |
| Intimacy Avoidance | .12 | -.30 | -.14 | -.17 | -.13 |
| Anhedonia | .58 | -.59 | -.19 | -.30 | -.48 |
| Depressivity | .65 | -.42 | .02 | -.29 | -.51 |
| Restricted Affectivity | .15 | -.34 | -.22 | -.36 | -.25 |
| Suspiciousness | .42 | -.19 | -.08 | -.36 | -.24 |
| Manipulativeness | .20 | -.02 | .10 | -.52 | -.33 |
| Deceitfulness | .27 | -.13 | .03 | -.57 | -.48 |
| Grandiosity | .07 | -.03 | -.00 | -.41 | -.09 |
| Attention Seeking | .27 | .11 | .15 | -.35 | -.27 |
| Callousness | .20 | -.28 | -.20 | -.63 | -.37 |
| Irresponsibility | .30 | -.17 | -.04 | -.39 | -.61 |
| Impulsivity | .38 | -.02 | -.06 | -.30 | -.38 |
| Distractibility | .49 | -.22 | -.06 | -.26 | -.58 |
| Risk Taking | -.04 | .09 | .01 | -.24 | -.20 |
| Rigid Perfectionism | .19 | -.13 | .03 | -.06 | .22 |
| Unusual Beliefs | .22 | -.12 | .11 | -.22 | -.16 |
| Eccentricity | .38 | -.30 | .16 | -.38 | -.39 |
| Perceptual Dysregulation | .47 | -.21 | .05 | -.32 | -.39 |

Domain level in the same table: Negative Affect with Neuroticism .70; Detachment with Extraversion -.59;
Antagonism with Agreeableness -.64; Disinhibition with Conscientiousness -.44; Psychoticism with Openness
.14. Thimm 2016 (full text, N = 503 Norwegian students, Big Five Inventory) agrees at domain level:
Negative Affectivity with Neuroticism .77; Detachment with Extraversion -.69; Antagonism with Agreeableness
-.48; Disinhibition with Conscientiousness -.72; Psychoticism with Openness .26; Detachment with Openness
-.10.

What this means for the engine's proxies and composites:

- **Safe-looking proxies** (|r| of about .5 or more): Anxiousness, Depressivity and Anhedonia for
  Neuroticism; Withdrawal and Anhedonia for low Extraversion; Callousness, Hostility, Deceitfulness and
  Manipulativeness for low Agreeableness; Irresponsibility and Distractibility for low Conscientiousness.
- **Weak proxies**: Emotional Lability for Neuroticism (.51, the low end); Impulsivity for low
  Conscientiousness (-.38); Rigid Perfectionism for Conscientiousness (.22); Intimacy Avoidance for low
  Extraversion (-.30).
- **Not a proxy at all in this table**: Risk Taking for Extraversion (.09) or Openness (.01); every facet
  for Openness (largest value .16, for Eccentricity).
- **The engine's "openness" composites are not openness.** They are built from low Withdrawal, low
  Suspiciousness, low Intimacy Avoidance and Risk Taking, whose correlations with Openness here are -.16,
  -.08, -.14 and .01. The same facets correlate -.67, -.19, -.30 and .09 with Extraversion and -.38, -.36,
  -.17 and -.24 with Agreeableness. A finding about Openness is therefore a finding about a different
  measure for every term that uses these composites (coping reinterpretation, recurrence window,
  search-budget laterality and breadth terms).
- **The "conscientiousness" composite** is half the rule-following axis (the code's own reading of that
  axis) and half low Impulsivity (-.38 with Conscientiousness).

**Other mapping evidence seen.**

- Interpersonal style (Wright 2012, full text, N = 2,461, PID-5 scales projected onto the circumplex of
  interpersonal problems). The paper places facets in octants: "Domineering (90°; Manipulativeness,
  Grandiosity, Impulsivity, Risk Taking), Self-Serving – Vindictive (135°; Deceitfulness, Hostility,
  Callousness, Irresponsibility), Cold-Hearted (180°; Restricted Affect, Withdrawal, Intimacy Avoidance,
  Anhedonia), Exploitable (315°; Submissiveness), Intrusive (45°; Attention Seeking)". Angles and
  amplitudes read from its table: Withdrawal 198° (amplitude .29), Depressivity 194° (.11), Anxiousness
  297° (.04, with a poor fit to the circle, R² = .36), Risk Taking 96° (.20), Suspiciousness 144° (.14),
  Callousness 137° (.34), Hostility 123° (.27). This is dominance in the sense of interpersonal problems,
  which is a near-miss for the mood model's dominance dimension (felt control): Withdrawal is mainly cold
  and only slightly on the submissive side; Anxiousness has almost no interpersonal direction.
- Risk Taking and sensation seeking (Moraleda-Barreno 2018, abstract, n = 110 patients with substance use
  disorder): "The risk-taking PID-5 facet explains 49% variability of the sensation-seeking dimension of
  UPPS-P, whereas the impulsivity facet was significant on regression models computed with lack of
  premeditation, positive urgency, and negative urgency dimensions." This is the only link seen between a
  PID-5 facet and the sensation-seeking and urgency scales; it is a clinical sample and an abstract.
- Dark-triad traits and the PID-5 (Somma 2020, abstract, N = 279): "all Dark Triad trait dimensions could be
  substantially described in terms of AMPD maladaptive trait profile". No facet-level numbers in the
  abstract.
- Attachment and the PID-5 (Migalova 2025, full text, n = 63 patients): "Attachment anxiety showed
  significant positive correlations with several PID-5 domains: Negative Affectivity (ρ = 0.52, p < 0.001),
  Antagonism (ρ = 0.31, p = 0.013), and Disinhibition (ρ = 0.51, p < 0.001). Attachment avoidance was
  significantly associated with Detachment (ρ = 0.48, p < 0.001)". Domain level only; no link between
  attachment anxiety and the Separation Insecurity facet was seen.
- Structure (abstracts only): Griffin & Samuel 2014 ("PID-5's domain-level structure closely resembled the
  FFM"); Wright & Simms 2014 (n = 628 outpatients, "A five-factor solution provided conceptually coherent
  alignment among the CAT-PD-SF, PID-5, and NEO-PI-3FH scales"); Watters 2019 (N = 492 and 388; recommends
  "moving Restricted Affectivity to Detachment from Negative Affectivity, moving Hostility to Antagonism from
  Negative Affectivity, moving Suspiciousness to Negative Affectivity from Detachment", and in
  undergraduates "Openness facets did not load on any factor"); Watters & Bagby 2018 (14 samples,
  N = 14,743; some facets sit between domains and move from sample to sample).
- Not seen: any published link between PID-5 Rigid Perfectionism and the multidimensional perfectionism
  scales (Stoeber 2014 is the obvious source; record only); between Distractibility and ADHD; between
  Cognitive-Perceptual Dysregulation and schizotypy scales; between Emotional Lability and borderline
  diagnosis; between Restricted Affectivity and alexithymia (Duijndam 2026, full text, N = 635, relates
  Detachment and Negative Affect facets to alexithymia but did not include Restricted Affectivity:
  "Intimacy avoidance was the most consistent predictor of alexithymia").

### 2.2 Source register

One entry per source. "Seen" is what was read on 2026-12-13. Sources read in full first, then abstracts,
then records.

#### Read in full text

- **Barchi-Ferreira & Osório 2022.** Frontiers in Psychiatry. doi:10.3389/fpsyt.2022.976831. Seen: abstract,
  Instruments, Results, convergent-validity table. N = 730 community adults; PID-5 and NEO-FFI-R. Result: the
  facet table in 2.1.
- **Bellucci, Keramati, Hanssen & Fett 2025.** Communications Psychology. doi:10.1038/s44271-025-00384-6.
  Seen: Methods, Results. N = 54 (29 with non-affective psychosis, 25 controls); repeated investment (trust)
  game; paranoia from experience sampling. Results: "individuals with lower levels of paranoia were more
  likely to increase their trust in response to a partner's positive reciprocity had they manifested lower
  levels of trust in the previous trial (β = 0.03, 90% CI = [0.01, 0.06], pd = 0.98), indicating that
  suspiciousness might have played a role in why participants shared low investment and were less responsive
  to positive reciprocity"; "lonelier and more paranoid participants trusted highly-reciprocating partners
  less (β = −1.25, 90% CI = [−2.60, −0.10], pd = 0.97; Fig. 3A)". Against the simple reading, from the fitted learning
  model: "more paranoid individuals were more willing to trust after positive (τp: β = 0.10, 90% CI =
  [0.02, 0.15], pd = 0.97) but not after negative reciprocity".
- **Duijndam 2026.** Duijndam et al., Scandinavian Journal of Psychology. doi:10.1111/sjop.70084. Seen:
  abstract, Methods, Results. N = 635 students; Detachment and Negative Affect facets against the TAS-20. Restricted
  Affectivity was not included. "Intimacy avoidance was the most consistent predictor of alexithymia."
- **Gómez-Bujedo 2020.** Gómez-Bujedo et al., Frontiers in Psychiatry. doi:10.3389/fpsyt.2020.566240. Seen:
  Methods, Table 1. n = 121 patients with substance use disorder; PID-5 short-form domains against a delay
  discounting test. Table 1 correlations with the discounting score: Negative Affect -.153 (p = .095),
  Detachment -.315 (p = .001), Antagonism -.294 (p = .001), Disinhibition -.216 (p = .019), Psychoticism
  -.134 (p = .149). The abstract gives the Disinhibition value as "r = .215", a different sign from the
  table; the direction of scoring could not be settled from what was read. After correction for multiple
  comparisons only Detachment and Antagonism remained.
- **Jach 2024.** Jach et al., PNAS. doi:10.1073/pnas.2415236121. Seen: abstract, Results. N = 820; 15 trait
  scales and 9 information-seeking tasks; the tasks share one dimension running from random to
  uncertainty-driven exploration. "Significant positive predictors of PC scores were need for cognition
  (the preference for deep thinking), stress tolerance (the tendency to be comfortable with uncertainty), and
  behavioral inhibition, while significant negative predictors were extraversion and thrill seeking."
  Predicted and observed scores correlated r = 0.44 in the test set (n = 279). Openness, joyous exploration
  and deprivation sensitivity were not among the predictors.
- **Kazinka 2025.** Kazinka et al., Cognitive, Affective & Behavioral Neuroscience.
  doi:10.3758/s13415-025-01324-x. Seen: abstract, Methods, Results. 69 participants (23 identical twin pairs
  and 23 unpaired twins); Minnesota Trust Game; persecutory ideation measured with a personality scale (alienation).
  "those with higher persecutory ideation were less trusting in the SUS15 condition (β = 0.141, SE = 0.034,
  Z = 4.20, p < 0.001). There was a main effect of persecutory ideation as well (β = − 0.92, SE = 0.054,
  Z = 16.8, p < 0.001)".
- **Keidel 2021.** Keidel, Rramani, Weber, Murawski & Ettinger, Frontiers in Psychology.
  doi:10.3389/fpsyg.2021.643670. Narrative review. Seen: abstract, Table 1, Personality Traits section,
  conclusions. Table 1 gives the association with steeper delay discounting as: Openness negative, low;
  Extraversion positive, low; Conscientiousness negative, low; Neuroticism positive, low; Agreeableness none;
  trait impulsivity positive, low to moderate. "large-scale studies have found steeper temporal discounting
  to be associated with higher levels of self-reported impulsivity and extraversion; however, effect sizes
  are small"; "correlations with temporal discounting are of small magnitude, often approximately r = 0.10
  (Mahalingam et al., 2014; MacKillop et al., 2016)". It reports Mahalingam 2014 as: "In a study of N = 5,888
  participants, Mahalingam et al. (2014) found a correlation of r = 0.10. Their results also revealed small
  effects of openness (r = −0.05), conscientiousness (r = −0.09), and neuroticism (r = 0.09)". On novelty
  seeking, harm avoidance and sensation seeking it says the associations "remain unclear".
- **Kührt 2021.** Kührt, Pannasch, Kiebel & Strobel, BMC Psychology. doi:10.1186/s40359-021-00512-x. Seen:
  Results. N = 613 and N = 244; questionnaires on both sides (need for cognition, intellect, self-control,
  effortful control; short Big Five). "Second-order cognitive effort investment was substantially related
  with conscientiousness, r = 0.65, p < 0.001, mainly due to a strong relation of the latter with
  first-order effortful self-control, r = 0.68" (Study 1); r = 0.56 in Study 2.
- **Lloyd 2024.** Lloyd et al., Cognitive, Affective & Behavioral Neuroscience.
  doi:10.3758/s13415-024-01186-9. Systematic review. Seen: abstract, Results, Discussion. 29 studies, 4,945
  participants. "Six studies investigated the association between anxiety and explore/exploit choices. Three
  studies (50%) found that anxiety was positively associated with exploration, whereas a further three
  studies (50%) found a negative association". The positive results came from bandit tasks, the negative
  from horizon and foraging tasks.
- **MacKillop 2016.** MacKillop et al., Psychopharmacology. doi:10.1007/s00213-016-4372-0. Seen: abstract,
  Methods, Results, Discussion (Table 2 is an image and was not read). N = 1,252 young adults; impulsive
  choice (delay discounting), impulsive action, impulsive personality traits. "The three latent factors were
  largely unrelated to each other"; traits with choice ϕ = 0.047. "The personality dimension of sensation
  seeking did not cohere within the IPTs factor as predicted, and did not exhibit meaningful associations
  with impulsive action or impulsive choice."
- **Mader 2023.** Mader, Arslan, Schmukle & Rohrer, PNAS. doi:10.1073/pnas.2212154120. Seen: abstract,
  Results. 13 longitudinal data sets, 2,518 people, 11,170 measurements. "our models confirmed a robust
  relationship between neuroticism and higher mean negative emotion scores in all the 13 studies, with
  coefficients ranging from b = 0.13 to b = 0.41, meta-analytic estimate: b = 0.25 [0.19; 0.30]"; for
  variability "overall effect of b = 0.10 [0.07; 0.13]"; for mean positive emotion "b = −0.24 (−0.29;
  −0.19)".
- **Migalova 2025.** Migalova et al., BMC Psychology. doi:10.1186/s40359-025-03331-6. Seen: Results. n = 63
  patients. Quoted in 2.1.
- **Raihani & Bell 2017.** Scientific Reports. doi:10.1038/s41598-017-04805-3. Seen: Results. N = 3,229
  online; modified Dictator Game. "High paranoid ideation was associated with greater attributions of harmful
  intent to dictators (estimate: 0.83; CI: 0.66, 1.00; Table S1; Table 1; Fig. 1a)."
- **Raihani & Bell 2018.** Psychological Medicine (online 2017). doi:10.1017/s0033291717003075. Seen:
  abstract, Results. N = 2,132, preregistered. "Paranoia had a negative effect on dictator donations
  (estimate: −0.29, CI −0.49 to −0.10"; "Paranoid participants made lower Ultimatum Game offers (estimate:
  −0.32, CI −0.53 to −0.11"; "These findings suggest that distrust is not the best explanation for reduced
  cooperation in paranoia"; "Paranoia positively predicted punitive responses."
- **Read 2018.** Read, Clark, Rock & Coventry, PLoS One. doi:10.1371/journal.pone.0207514. Seen: Methods,
  Results. N = 253; attachment (ECR-R) and the Emotion Regulation Questionnaire. "Cognitive reappraisal was
  found to be negatively associated with both attachment anxiety (r = -.321, r2 = 10.3%, p < .001) and
  attachment avoidance (r = -.153, r2 = 2.3%, p = .015)". Attachment avoidance shared 23% of variance with
  suppression, attachment anxiety 4%.
- **Sharafi Zadegan 2024.** Sharafi Zadegan et al., Frontiers in Psychology.
  doi:10.3389/fpsyg.2024.1361094. Seen: Methods, Results. Iranian students, 748 questionnaires received and
  55 excluded. Trait schadenfreude correlated with Machiavellianism r = .357, narcissism r = .371,
  psychopathy r = .392 (all p < .01).
- **Sica 2021.** Sica et al., Personality and Individual Differences. doi:10.1016/j.paid.2021.110833. Seen:
  Table 1 and the path results. N = 633 Italian adults during a lockdown; PID-5 domains and COPE factors.
  Correlations, in the order Antagonism, Detachment, Disinhibition, Negative Affect, Psychoticism: avoidance
  strategies .30, .33, .37, .29, .27; positive strategies -.05, -.10, -.17, -.17, -.06; problem-focused
  -.04, -.22, -.23, -.12, -.07; social support .05 (not significant), -.26, -.03, .23, .02.
- **Thimm 2016.** Thimm, Jordan & Bach, BMC Psychology. doi:10.1186/s40359-016-0169-5. Seen: Table 2.
  N = 503. Quoted in 2.1.
- **Wright 2012.** Wright et al., Assessment. doi:10.1177/1073191112446657. Seen: Table 2, octant
  correlation table, Results. N = 2,461. Quoted in 2.1.
- **Yeh 2021.** Yeh, Myerson & Green, Psychonomic Bulletin & Review. doi:10.3758/s13423-020-01777-w. Seen:
  abstract, Results, Table 2, Discussion. N = 1,206 (Human Connectome Project); NEO-FFI; delay discounting
  of $200 and $40,000 as area under the curve (higher = less discounting). Table 2: Neuroticism -.06 and
  -.05; Extraversion .02 and .02; Openness .17 and .11; Agreeableness .06 and .13; Conscientiousness -.03
  and -.03. "Discounting was not correlated with Neuroticism or Conscientiousness, traits related to
  psychometric impulsiveness and self-control." (abstract); "the correlations between delay discounting and
  self-report measures of impulsiveness in the literature are inconsistent and at best weak" (Discussion).
- Fetched and read but of little use here (domain or profile level only): Weires 2025
  (doi:10.1007/s10862-025-10243-7); Trentini & Dan-Glauser 2025; Wissing & Reinhard 2017.

#### Abstract only

Each entry: what the abstract says, verbatim where quoted. Sample sizes are those in the abstract.

- **Acar, Chen & Cayirdag 2018.** doi:10.1016/j.schres.2017.08.036. Schizophrenia and creativity, r = -0.324.
- **Aldao 2010.** Aldao et al., Clinical Psychology Review. doi:10.1016/j.cpr.2009.11.004. 114 studies; effect
  sizes "small to medium for reappraisal and acceptance" (sign not in the abstract).
- **Alderson 2013.** doi:10.1037/a0032371. 38 studies; adults with ADHD show "moderate-magnitude"
  working-memory deficits.
- **Andaroon 2026.** doi:10.1186/s40479-026-00360-4. 317 adults; conscientiousness related positively to
  dimensions of interpersonal emotion regulation.
- **Bar-Haim 2007.** Bar-Haim et al., Psychological Bulletin. doi:10.1037/0033-2909.133.1.1. "This
  meta-analysis of 172 studies (N = 2,263 anxious,N = 1,768 nonanxious)… it is only an effect size of
  d = 0.45… The bias is of comparable magnitude across different types of anxious populations (individuals
  with different clinical disorders, high-anxious nonclinical individuals, anxious children and adults) and
  is not observed in nonanxious individuals."
- **Barańczuk 2019.** Personality and Individual Differences. doi:10.1016/j.paid.2018.11.025. 132 studies,
  156 samples, N = 46,345. "Lower level of neuroticism and higher levels of extraversion, openness to
  experience, agreeableness, and conscientiousness were associated with greater typically adaptive emotion
  regulation strategies (reappraisal, problem solving and mindfulness) and lower typically maladaptive
  emotion regulation strategies (avoidance and suppression)."
- **Bettencourt 2006.** Bettencourt, Talley, Benjamin & Valentine, Psychological Bulletin.
  doi:10.1037/0033-2909.132.5.751. Meta-analysis. "trait aggressiveness and trait irritability influenced
  aggressive behavior under both provoking and neutral conditions but that other personality variables
  (e.g., trait anger, Type A personality, dissipation-rumination) influenced aggressive behavior only under
  provoking conditions."
- **Buecker 2020.** Buecker et al., European Journal of Personality. doi:10.1002/per.2229. 113 studies,
  n = 93,668. Loneliness with extraversion r = -.370, agreeableness -.243, conscientiousness -.202,
  openness -.107, neuroticism .358.
- **Burgkart 2021.** doi:10.3389/fpsyt.2021.786045. N = 299; attachment "Close" β = -0.38 and "Depend"
  β = -0.18 with suppression; "Depend" β = 0.26 with reappraisal.
- **Bylsma 2008.** Bylsma, Morris & Rottenberg, Clinical Psychology Review. doi:10.1016/j.cpr.2007.10.001.
  "In omnibus analyses of 19 laboratory studies… MDD was characterized by reduced emotional reactivity to
  both positively and negatively valenced stimuli, with the reduction larger for positive stimuli (d=-.53)
  than for negative stimuli (d=-.25)."
- **Byron & Khazanchi 2011.** doi:10.1177/0146167210392788. 59 samples; "anxiety is significantly and
  negatively related to creative performance".
- **Chou, Wilson & Smith 2024.** doi:10.1016/j.neubiorev.2024.105940. Review. "directed (but not random)
  forms of exploration may be elevated by trait and/or cognitive anxiety, but reduced by state and/or
  somatic anxiety. Anxiety is also consistently associated with less exploration in foraging tasks."
- **Christensen 2018.** Christensen et al., European Journal of Personality. doi:10.1002/per.2157. N = 516;
  the semantic network of people high in openness "was more interconnected, flexible, and had better local
  organization of associations".
- **Connor-Smith & Flachsbart 2007.** Journal of Personality and Social Psychology.
  doi:10.1037/0022-3514.93.6.1080. 165 samples, N = 33,094. "Extraversion and Conscientiousness predicted
  more problem-solving and cognitive restructuring, Neuroticism less. Neuroticism predicted problematic
  strategies like wishful thinking, withdrawal, and emotion-focused coping but, like Extraversion, also
  predicted support seeking." The abstract says nothing about Openness, acceptance, confrontation,
  suppression or disengagement.
- **Cyders & Coskunpinar 2011.** Clinical Psychology Review. doi:10.1016/j.cpr.2011.06.001. "a meta-analysis
  of 27 published research studies… multidimensional self-report and lab task impulsivity (r = 0.097)…
  between lack of planning and prepotent response inhibition (r = 0.106), delay response (r = 0.134)… and
  between sensation seeking and delay response (r = 0.131)."
- **Daros 2013.** Daros, Zakzanis & Ruocco, Psychological Medicine. doi:10.1017/S0033291712002607.
  Meta-analysis, 10 studies, 266 patients with borderline personality disorder and 255 controls. "Patients
  with BPD were less accurate than controls in recognizing facial displays of anger and disgust, although
  their most pronounced deficit was in correctly identifying neutral (no emotion) facial expressions."
  "may misattribute emotions to faces depicting neutral expressions".
- **Dawel 2012.** doi:10.1016/j.neubiorev.2012.08.006. 26 studies, N = 1,376; emotion-recognition
  impairments in psychopathy.
- **Derks 2017.** Derks, Westerhof & Bohlmeijer, Journal of Personality Disorders.
  doi:10.1521/pedi_2016_30_257. 39 studies; borderline pathology with low emotional awareness, r = 0.359
  (95% CI [0.283, 0.431]); "the mono-method self-report used in almost all studies is found problematic".
- **Fan, Gershman & Phelps 2023.** Nature Human Behaviour. doi:10.1038/s41562-022-01455-y. Total N = 985.
  "Trait somatic anxiety… was inversely correlated with directed exploration and undirected exploration".
- **Fayard 2012.** Fayard et al., Journal of Personality. doi:10.1111/j.1467-6494.2011.00720.x.
  "Conscientiousness was negatively related to guilt experience but positively related to guilt proneness."
- **Fenerdjian & Gagnon 2026.** Journal of Personality. doi:10.1111/jopy.70092. Meta-analysis. "Thirty-five
  studies (N = 10,451) met the inclusion criteria. A random-effects meta-analysis yielded a significant
  moderate effect (r = 0.32) with substantial relative heterogeneity (I2 = 80.3%)" between trait anger and
  hostile attribution bias. "Pairwise comparisons revealed no significant differences associated with
  exposure to provocation."
- **Frey 2017.** Frey et al., Science Advances. doi:10.1126/sciadv.1701381. N = 1,507; "correlations between
  propensity and behavioral measures were weak" (risk preference).
- **García 2020.** doi:10.1027/1015-5759/a000601. The Big Five, Zuckerman and Cloninger models each predict
  PID-5 domains; no facet values in the abstract.
- **Gärtner, Jebram & Harendza 2024.** doi:10.1186/s12909-024-06283-4. N = 373; need for cognitive closure
  related negatively to Openness and Extraversion and positively to Conscientiousness.
- **Gocłowska 2018.** Gocłowska et al., Journal of Personality. doi:10.1111/jopy.12387. N = 230 and 421;
  "trait novelty seeking is associated with openness and extraversion".
- **Grajzel 2024 (conference abstract).** doi:10.3102/2102778. 63 studies, N = 24,298; divergent thinking
  with openness r = .20 [.18, .22], with extraversion r = .09 [.06, .12].
- **Greenburgh, Bell & Raihani 2019.** PeerJ. doi:10.7717/peerj.7403. N > 1,000; "Highly paranoid
  participants attributed harmful intent more strongly overall".
- **Griffin & Samuel 2014.** doi:10.1037/per0000074. Quoted in 2.1.
- **Harper, Eddington & Silvia 2016.** PLoS One. doi:10.1371/journal.pone.0160340. n = 111; "Contrary to
  predictions, individual differences in perfectionism did not moderate cardiac reactivity" (a physiological
  index of effort).
- **Hill 2018.** Hill, Mallinson-Howard & Jowett, Sport, Exercise, and Performance Psychology.
  doi:10.1037/spy0000125. Meta-analysis of perfectionism in sport, 52 studies and 697 effect sizes.
  "perfectionistic strivings displayed small-to-medium relationships with a mix of maladaptive and adaptive
  motivation and emotion/well-being, and a small-to-medium relationship with better performance. By
  contrast, perfectionistic concerns displayed a small-to-medium relationship with maladaptive motivation and
  emotion/well-being and were unrelated to performance."
- **Kim, Madigan & Hill 2025.** International Review of Sport and Exercise Psychology.
  doi:10.1080/1750984x.2025.2541342. 31 studies, 46 samples (N = 6,102). "perfectionistic strivings were
  positively related to sport performance (r+ = .21; CI = .15, .26), while perfectionistic concerns were
  unrelated (r+ = .03; CI = –.02, .08)".
- **Howard, Heiland & Cheavens 2025.** doi:10.1037/per0000668. N = 95; "detachment was associated with a
  smaller network of IER partners, while negative affect was associated with greater frequency of IER"
  (IER = interpersonal emotion regulation).
- **Kalokerinos 2020.** Kalokerinos et al., PNAS. doi:10.1073/pnas.1919934117. 11 studies, N = 1,205;
  "neuroticism was associated with experiencing more intense, but not more variable, negative emotions."
- **Kerns, Docherty & Martin 2008.** Journal of Abnormal Psychology. doi:10.1037/a0013601. People high in
  social anhedonia (n = 40) "reported less intensity of positive affect than both controls (n = 30)…";
  "social anhedonia was not associated with a decrease specifically in high-arousal emotions"; in Study 2
  (n = 339) social and physical anhedonia were "associated with decreased self-reported positive affect" and
  also with "increased frequency of negative affect".
- **Kjærvik & Bushman 2021.** Psychological Bulletin. doi:10.1037/bul0000323. "437 independent studies…
  123,043 participants. Narcissism was related to both aggression (r = .26, [.24, .28]) and violence
  (r = .23, [.18, .27])… stronger under provocation conditions (r = .29, [.23, .36]) than under no
  provocation conditions (r = .12, [.05, .18])".
- **Kural & Kovács 2022.** Acta Psychologica. doi:10.1016/j.actpsy.2022.103695. Study 2, 1,000 Hungarian
  adults. "Attachment avoidance was associated with lower empathic concern, whereas there was no significant
  association with personal distress. Attachment anxiety was positively related to empathic concern and
  personal distress."
- **Lissek 2005.** Lissek et al., Emotion. doi:10.1037/1528-3542.5.4.396. "Low sensation seekers displayed
  greater fear-potentiated startle (FPS) to predictable aversive stimuli, and only those low on SS showed FPS
  and skin conductance response effects during experimental contexts in which aversive stimuli were
  delivered unpredictably." Sample size not in the abstract.
- **Lucas & Baird 2004.** Journal of Personality and Social Psychology. doi:10.1037/0022-3514.86.3.473.
  "extraverts failed to exhibit greater emotional reactivity when pleasantness items were analyzed… only a
  slight reactivity effect overall, and this effect emerges only in activated positive affect items".
- **Lyon 2021.** Lyon et al., International Journal of Psychology. doi:10.1002/ijop.12734. N = 3,043; the
  effects of neuroticism, extraversion, conscientiousness and openness on depressive symptoms were
  "statistically mediated by brooding". Signs not stated in the abstract.
- **Mahalingam 2014.** Mahalingam et al. doi:10.1177/1948550613515007. "in a large sample ( N = 5,888), we
  found that greater DD was predicted by low openness and conscientiousness and higher extraversion and
  neuroticism." (DD = delay discounting.)
- **McCrae & Costa 1989.** Journal of Personality. doi:10.1111/j.1467-6494.1989.tb00759.x. 267 men and 201
  women. "there was no support for the view that the MBTI measures truly dichotomous preferences or
  qualitatively distinct types… The data suggest that Jung's theory is either incorrect or inadequately
  operationalized by the MBTI… the four MBTI indices did measure aspects of four of the five major dimensions
  of normal personality." The abstract gives no correlations and says nothing about attentional narrowing,
  affect sensitivity or social connectivity, for which the engine cites it.
- **Mehrabian 1996 (Australian Journal of Psychology).** doi:10.1080/00049539608259510. "extraverts were
  primarily dominant and secondarily pleasant… Emotional stability involved almost equal degrees of pleasant
  and unarousable characteristics, lacking the important dominant feature in this trait."
- **Mehrhof & Nord 2025.** eLife. doi:10.7554/eLife.96803. N = 994; impaired effort-based decision-making
  related to apathy and anhedonia.
- **Mitchell 2014.** Mitchell, Dickens & Picchioni, Neuropsychology Review. doi:10.1007/s11065-014-9254-9.
  25 studies of facial emotion processing in borderline personality disorder. "there is consistent evidence
  supporting a negative response bias to neutral and ambiguous facial expressions in patients. Findings for
  negative emotions are mixed with evidence from individual studies of an enhanced sensitivity to fearful
  expressions and impaired facial emotion recognition of disgust, while meta-analysis revealed no significant
  recognition impairments between BPD and healthy controls for any negative emotion."
- **Monin 2010.** Monin, Schulz, Feeney & Cook, Journal of Experimental Social Psychology.
  doi:10.1016/j.jesp.2010.05.009. 53 spouses; "attachment anxiety was associated with greater personal
  distress in reaction to the partner's suffering".
- **Moraleda-Barreno 2018.** Moraleda-Barreno et al., Personality Disorders. doi:10.1037/per0000278. Quoted
  in 2.1.
- **Pan, Liang & Shek 2022.** doi:10.3390/ijerph191610371. 1,005 Chinese adolescents; "higher attachment
  anxiety predicted more empathic concern and personal distress".
- **Patrichi 2025.** Patrichi et al., Emotion. doi:10.1037/emo0001438. "61 articles (total N = 40,641)…
  consistent positive relations between loneliness and rumination (r = 0.38), suppression (r = 0.31), and ER
  difficulties (r = 0.49). Loneliness was also negatively associated with reappraisal (r = -0.23),
  distraction (r = -0.21), and ER abilities (r = -0.28)… evidence of publication bias in all analyses".
- **Payne, Youngcourt & Beaubien 2007.** doi:10.1037/0021-9010.92.1.128. Meta-analysis of goal orientation;
  no trait-specific value in the abstract.
- **Ravert 2013.** Ravert et al., Journal of College Student Development. doi:10.1353/csd.2013.0004.
  "(N = 8,020), scores on the Arnett Inventory of Sensation Seeking were positively associated with risk
  behavior, psychological well-being, and eudaimonic well-being… well-being was found to be associated with
  high novelty seeking but with low intensity seeking."
- **Schriber 2017.** Schriber, Chung, Sorensen & Robins, Journal of Personality and Social Psychology.
  doi:10.1037/pspp0000101. Six studies (Ns = 165 to 1,368). Dispositional contempt, "the tendency to look
  down on, distance, and derogate others who violate our standards", was associated "with narcissism,
  other-oriented perfectionism, and various antisocial tendencies".
- **Sep, Steenmeijer & Kennis 2019.** Neuroscience & Biobehavioral Reviews.
  doi:10.1016/j.neubiorev.2019.09.029. "19 studies (1348 participants) were included… (meta-analysis: 18
  studies, 1310 participants). The meta-analysis showed a significant, small, positive relationship between
  anxious personality and fear generalization (r = .19, 95%CI [.126, .260], p <.001)."
- **Sharma, Markon & Clark 2014.** Psychological Bulletin. doi:10.1037/a0034418. Impulsivity trait scales
  form three factors; "relations between these 2 measurement models are consistently low to very low"
  (trait scales against behavioural tasks).
- **Smith 2021.** Smith et al., Frontiers in Psychiatry. doi:10.3389/fpsyt.2021.782136. Community sample of
  416; negative relations between directed exploration and symptoms of anxiety and depression.
- **Somma 2020.** Somma et al. doi:10.1037/per0000388. Quoted in 2.1.
- **Ståhlberg 2020.** Ståhlberg, Tuominen, Pulkka & Niemivirta, Psychology in the Schools.
  doi:10.1002/pits.22444. Upper-secondary students (number not in the abstract). "Students with high
  strivings and low concerns had their focus mainly on mastery, while students with an opposite profile
  emphasized performance‐avoidance and work‐avoidance orientations. Students with high strivings and concerns
  favored both performance‐ and mastery‐related goals".
- **Steel, Schmidt & Shultz 2008.** Psychological Bulletin. doi:10.1037/0033-2909.134.1.138. Meta-analysis of
  personality and subjective well-being; "Total SWB variance accounted for by personality can reach as high
  as 39% or 63% disattenuated". No trait-specific values in the abstract.
- **Steffens 2018.** Steffens et al., Schizophrenia Bulletin. doi:10.1093/schbul/sby030. Meta-analysis.
  Negative schizotypy with poorer shifting (g = 0.32) and updating (g = 0.11); positive schizotypy with
  shifting only (g = 0.18); "no significant associations between schizotypy and inhibition".
- **Stoeber, Kempe & Keogh 2008.** Personality and Individual Differences. doi:10.1016/j.paid.2008.01.007.
  N = 67 students given success or failure feedback. "perfectionistic striving was associated with more
  pride following success, whereas all facets were associated with more shame and guilt following failure,
  particularly conditional acceptance. Furthermore, conditional acceptance was associated with less pride
  regardless of success or failure."
- **Suls & Wan 1993.** Psychophysiology. doi:10.1111/j.1469-8986.1993.tb02087.x. "Results of a series of
  meta-analyses indicated that high and low scorers on most trait hostility measures do not consistently
  differ in blood pressure or heart rate reactivity to traditional laboratory stressors. The few significant
  effects were modest in size, and instances of hyporeactivity were found." With provoking stressors, two
  hostility measures predicted larger blood-pressure responses.
- **Tertikas 2026.** Tertikas et al., Journal of Neuroscience. doi:10.1523/JNEUROSCI.2256-25.2026. n = 47;
  induced anxiety increased random exploration.
- **Thielmann, Spadaro & Balliet 2020.** Psychological Bulletin. doi:10.1037/bul0000217. 770 studies of
  personality and prosocial behaviour in games; correlations "ranged between -.18 ≤ ρ̂ ≤ .26". No trait is
  named in the abstract.
- **Visvalingam 2024.** Visvalingam, Magson, Newins & Norberg, Journal of Personality.
  doi:10.1111/jopy.12868. 877 students, three monthly surveys. "the random intercept of other-oriented
  perfectionism showed positive associations with hostility but not rejection sensitivity or loneliness."
- **Wainwright, Romanowich & Bibriescas 2020.** doi:10.1002/ijop.12667. n = 206. "the behavioural measure
  was not associated with perfectionism. Maladaptive perfectionism was associated with decreasing
  impulsivity, whereas adaptive perfectionism was associated with increasing impulsivity." (The behavioural
  measure is delay discounting.)
- **Waller 2020.** Waller et al., Clinical Psychology Review. doi:10.1016/j.cpr.2019.101809. Meta-analysis.
  "statistically significant and moderate-to-large negative associations between measures of CU traits and
  empathy (ρ = -.57), guilt (ρ = -.40), and prosociality (ρ = -.66)". Samples are children and adolescents
  (CU = callous-unemotional).
- **Watt & Vodanovich 1992.** doi:10.2466/pr0.1992.70.3.688. 381 undergraduates; boredom proneness with
  impulsivity r = .56.
- **Watters 2019; Watters & Bagby 2018; Wright & Simms 2014.** doi:10.1037/per0000327;
  doi:10.1037/pas0000605; doi:10.1037/per0000037. Quoted in 2.1.
- **Wenzel 2026.** Wenzel et al., Journal of Personality and Social Psychology. doi:10.1037/pspp0000584. Five
  data sets, N = 1,118; neuroticism went with "increased negative affect reactivity to negative events, and
  with decreased recovery"; people high in neuroticism also "responded more strongly to [positive events]".
- **Wetherall, Robb & O'Connor 2019.** Journal of Affective Disorders. doi:10.1016/j.jad.2018.12.045.
  Systematic review, 70 studies; "as perceptions of social rank decreased, depressive symptoms… increased";
  "89% of studies were cross-sectional".
- **Wilson & Scarpa 2011.** Aggressive Behavior. doi:10.1002/ab.20369. "43 independent effect sizes… 32,217
  participants… A significant overall effect size was found (d = .1935, P<.001)" (sensation seeking and
  aggression).
- **Wrzus 2021.** Wrzus et al. doi:10.1037/pspp0000308. N = 581; neuroticism and affect in daily life
  (nothing quoted here).
- **Xu, Liu, Gong & Wu 2022.** International Journal of Environmental Research and Public Health.
  doi:10.3390/ijerph19031391. "Based on 212 effect sizes from 59 samples in 50 studies with a total of 24,572
  participants, random effect model analyses showed that empathy was insignificantly correlated with anxious
  attachment, significantly negatively correlated with avoidant attachment, and significantly positively
  correlated with secure attachment." Children and adolescents.
- **Zheng 2019.** Zheng et al. doi:10.1016/j.drugalcdep.2018.09.027. 56 high and 57 low sensation seekers;
  "both groups exhibited comparable discounting rates for gains".
- Habituation and stimulus significance: **Kenemans 1988** (doi:10.1016/0167-8760(88)90034-7; 48 subjects;
  "Habituation of N1 and SCR was delayed by task instructions"); **Barry 2004** (doi:10.1007/BF02734437;
  "Marked group differences" between significant and indifferent stimuli); **Bradley 2009**
  (doi:10.1111/j.1469-8986.2008.00702.x; components of the orienting response "habituate at different
  rates").

#### Record only (title, authors, year, DOI confirmed; nothing read)

Stoeber 2014 (perfectionism and DSM-5 traits; Personality and Individual Differences,
doi:10.1016/j.paid.2014.02.031); Mehrabian 1996 (Current Psychology, doi:10.1007/BF02686918); Mehrabian 1997
(doi:10.1007/bf02229025); Ravert & Donnellan 2020 (doi:10.1007/s11482-020-09829-y); Aluja, García & García
2003; Acar & Sen 2013 (doi:10.1037/a0031975); Kashdan 2018 (five-dimensional curiosity scale,
doi:10.1016/j.jrp.2017.11.011); Grajzel, Acar & Singer 2023 (doi:10.1016/j.paid.2023.112338); Bagby 2026
(doi:10.1521/pedi.2026.40.5.452); Manning 2014 (the page showed a captcha; not read).

### 2.3 The restored derivations

None of the outputs in this section has a reader yet, so none of these terms can be tested in the scripted
pipeline until something reads them (step 4 of the project's process).

#### 2.3.1 Reward profile: feedback speed

**What the output is.** A score in [0, 1], cut into SLOW, MODERATE and FAST. The design document calls it "How
quickly the agent needs reward signals"; the extraction guide puts "Tolerates long feedback cycles" at one
end and "Needs immediate feedback" at the other.

**Human measure.** Preference for a sooner outcome over a later, larger one: delay discounting tasks and
delay of gratification. Near-misses that do not count: stopping a response (stop-signal, go/no-go); "urgency"
questionnaires (acting rashly when upset); how often people ask for feedback at work; sensitivity to the size
of a reward.

**Search log.** Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND "delay discounting"`;
`("PID-5" OR "Personality Inventory for DSM-5") AND ("UPPS" OR "sensation seeking") AND TITLE:(impulsiv* OR
"risk taking" OR disinhibition)`; `TITLE:"perfectionism" AND ("delay discounting" OR "delay of gratification"
OR "temporal discounting")` (one hit); `TITLE:("sensation seeking") AND TITLE:("delay discounting" OR
"temporal discounting")`; title look-ups for six known papers on impulsivity structure and discounting.
Full texts read: Keidel 2021, Yeh 2021, MacKillop 2016, Gómez-Bujedo 2020.

**Sources.**

- Meta-analyses. Cyders & Coskunpinar 2011 (abstract): questionnaire impulsivity against laboratory tasks
  r = 0.097 overall; lack of planning against delay tasks r = 0.134; sensation seeking against delay tasks
  r = 0.131. Sharma 2014 (abstract): relations between trait scales and tasks "consistently low to very
  low".
- Large samples. Mahalingam 2014 (abstract, N = 5,888): more discounting with lower openness and
  conscientiousness and higher extraversion and neuroticism; the sizes, as reported by Keidel 2021, are
  between r = -.05 and r = .10. Yeh 2021 (full text, N = 1,206): Conscientiousness -.03 and -.03, a null;
  "Discounting was not correlated with Neuroticism or Conscientiousness, traits related to psychometric
  impulsiveness and self-control." MacKillop 2016 (full text, N = 1,252): impulsive traits and impulsive
  choice "largely unrelated" (ϕ = 0.047); sensation seeking "did not exhibit meaningful associations with
  impulsive action or impulsive choice".
- Review. Keidel 2021 (full text): trait impulsivity positive, "low to moderate"; Conscientiousness negative,
  "low"; "effect sizes are small".
- The PID-5 itself. Gómez-Bujedo 2020 (full text, n = 121 patients): the Disinhibition domain correlated
  .216 in absolute size with discounting, with a sign that differs between the table and the abstract, and it
  did not survive correction for multiple tests. No facet-level result was found.
- Perfectionism. Wainwright 2020 (abstract, n = 206): "the behavioural measure was not associated with
  perfectionism"; on questionnaires, "Maladaptive perfectionism was associated with decreasing impulsivity,
  whereas adaptive perfectionism was associated with increasing impulsivity."
- Sensation seeking. Zheng 2019 (abstract, 56 high and 57 low sensation seekers): "both groups exhibited
  comparable discounting rates for gains". Frey 2017 (abstract, N = 1,507): self-reported risk propensity and
  behavioural measures only weakly related.

**Mapping.** The Impulsivity facet is the same named construct as the impulsivity questionnaires; the only
facet-level link seen is Moraleda-Barreno 2018 (abstract). Rule following as conscientiousness is the code's
own reading. Risk Taking as sensation seeking rests on the same abstract. No link from Rigid Perfectionism to
the perfectionism scales was seen.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveRewardProfile.feedbackSpeed.impulsivity` | published finding (direction only) | Same construct. Every source that gives a size puts it near r = .10, and two full texts call the link "at best weak" and "largely unrelated". |
| `deriveRewardProfile.feedbackSpeed.ruleFollowing` | contested | Conscientiousness and discounting: r = -.09 in N = 5,888 (as reported in Keidel 2021) against a null of -.03 in N = 1,206 (Yeh 2021). The axis reading is the code's own. |
| `deriveRewardProfile.feedbackSpeed.riskTaking` | contested | Sensation seeking and delay tasks: r = 0.131 in one meta-analysis (abstract) against "no meaningful associations" (MacKillop 2016, full text) and no group difference (Zheng 2019, abstract). |
| `deriveRewardProfile.feedbackSpeed.riskAppetite` | contested | Same evidence as Risk Taking, plus the code's own reading of the axis. |
| `deriveRewardProfile.feedbackSpeed.rigidPerfectionism` | unsourced | One abstract-level null on the right measure (n = 206). Questionnaire results point both ways depending on the kind of perfectionism. |
| `deriveRewardProfile.feedbackSpeed.score` | engineering choice | Equal thirds of an existing score. |

#### 2.3.2 Reward profile: novelty demand

**What the output is.** A score cut into LOW, MODERATE and HIGH: "How much the agent seeks novel stimuli";
"Comfortable with routine" against "Craves novel stimulation".

**Human measure.** Sensation-seeking and novelty-seeking questionnaires; boredom with routine. The nearest
behavioural measure is how much people explore in explore-or-exploit tasks; results there depend on the task,
and they are reported below because nothing closer was found for anxiety. Near-misses that do not count:
openness to ideas or art; the physiological orienting response.

**Search log.** Europe PMC: `TITLE:("sensation seeking") AND TITLE:(extraversion OR "Big Five" OR
"five-factor" OR "five factor" OR openness)`; `TITLE:(anxiety OR anxious) AND TITLE:(exploration OR
"explore-exploit" OR "exploration-exploitation") AND (bandit OR "directed exploration" OR "information
seeking")`; `TITLE:("boredom proneness") AND (impulsivity OR "sensation seeking") AND TITLE:(impulsiv* OR
"sensation seeking" OR personality OR "Big Five" OR meta-analy*)`; `TITLE:("novelty seeking") AND
TITLE:("harm avoidance") AND (correlation OR meta-analysis) AND TITLE:(meta-analy* OR psychometric OR
structure)`; three PID-5 queries with UPPS, sensation seeking and BIS/BAS; three queries on boredom proneness
and the Big Five (nothing usable). Full texts read: Lloyd 2024, MacKillop 2016, Jach 2024.

**Sources.**

- Risk Taking. Moraleda-Barreno 2018 (abstract, n = 110 patients): the Risk Taking facet "explains 49%
  variability of the sensation-seeking dimension of UPPS-P". Ravert 2013 (abstract, N = 8,020) is a reminder
  that sensation seeking has a novelty part and an intensity part with different correlates.
- Impulsivity. For, on a near-measure only: Watt & Vodanovich 1992 (abstract, 381 students), boredom
  proneness with impulsivity r = .56. Against treating impulsivity as part of sensation seeking: MacKillop
  2016 (full text), sensation seeking "did not cohere" with the impulsive traits; Sharma 2014 (abstract),
  three separate trait factors; Moraleda-Barreno 2018, where the Impulsivity facet goes with premeditation
  and urgency and the Risk Taking facet with sensation seeking.
- Withdrawal. Gocłowska 2018 (abstract, N = 230 and 421): "trait novelty seeking is associated with openness
  and extraversion". Withdrawal correlates -.67 with Extraversion (2.1). A caution from a different measure:
  in Jach 2024 (full text, N = 820) extraversion and thrill seeking predicted less uncertainty-driven and
  more random information seeking, which is about how people explore, not how much novelty they want.
- Anxiousness. Lloyd 2024 (full text, systematic review): "Three studies (50%) found that anxiety was
  positively associated with exploration, whereas a further three studies (50%) found a negative
  association", split by task type. Fan 2023 (abstract, N = 985): "Trait somatic anxiety… was inversely
  correlated with directed exploration and undirected exploration". Chou 2024 (abstract, review): directed
  exploration "may be elevated by trait and/or cognitive anxiety, but reduced by state and/or somatic
  anxiety". Smith 2021 (abstract, 416): less directed exploration with more anxiety symptoms. Tertikas 2026
  (abstract, n = 47): induced anxiety increased random exploration. Jach 2024: behavioural inhibition
  predicted more uncertainty-driven information seeking. No source was found that relates the Anxiousness
  facet, or trait anxiety, to a sensation-seeking questionnaire.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveRewardProfile.noveltyDemand.riskTaking` | published finding (direction only) | Facet against a sensation-seeking scale; one abstract, clinical sample. |
| `deriveRewardProfile.noveltyDemand.riskAppetite` | published finding (direction only) | Only under the code's own reading of the axis as the same trait as Risk Taking; same single abstract. |
| `deriveRewardProfile.noveltyDemand.impulsivity` | unsourced | Near-measure in the term's direction (boredom proneness); three sources treat impulsivity and sensation seeking as separate traits, which is the opposite of the design rationale ("facets of sensation seeking"). |
| `deriveRewardProfile.noveltyDemand.withdrawal` | published finding (direction only) | By proxy, two steps: Withdrawal with low Extraversion (full text), novelty seeking with Extraversion (abstract). |
| `deriveRewardProfile.noveltyDemand.anxiousness` | contested | Exploration-task evidence points both ways, by task and by kind of anxiety. Nothing seen on the questionnaire measure. |
| `deriveRewardProfile.noveltyDemand.score` | engineering choice | Equal thirds of an existing score. |

#### 2.3.3 Reward profile: mastery satisfaction

**What the output is.** "How much reward the agent gets from competence gains"; "Low satisfaction from mastery"
against "Deep satisfaction from expertise".

**Human measure.** Mastery (learning) goal orientation; pride or satisfaction after succeeding. Near-misses
that do not count: how well people perform; how high their standards are; how long they persist.

**Search log.** Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND TITLE:(perfectionism)`.
OpenAlex: "perfectionism shame guilt meta-analysis" (found Stoeber, Kempe & Keogh 2008); look-ups for a
goal-orientation meta-analysis (Payne 2007), a perfectionism meta-analysis (Hill 2018) and a student profile
study (Ståhlberg 2020). Stoeber 2014, the one paper on perfectionism and the DSM-5 traits, could not be
opened.

**Sources.**

- Rigid Perfectionism. Stoeber, Kempe & Keogh 2008 (abstract, N = 67, success or failure feedback):
  "perfectionistic striving was associated with more pride following success… conditional acceptance was
  associated with less pride regardless of success or failure." Ståhlberg 2020 (abstract): "Students with
  high strivings and low concerns had their focus mainly on mastery, while students with an opposite profile
  emphasized performance‐avoidance and work‐avoidance orientations." Hill 2018 (abstract, 52 studies):
  strivings go with "a mix of maladaptive and adaptive motivation", concerns with maladaptive motivation.
- Rule following, read as conscientiousness. Payne 2007 (abstract) gives no trait-specific value. Nothing
  else was seen.
- Impulsivity. Nothing was found, and no query was run for it alone.

**Mapping.** Whether the Rigid Perfectionism facet carries the striving side, the concern side or both was not
seen. Its correlation with Conscientiousness in the one table read is only .22.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveRewardProfile.masterySatisfaction.rigidPerfectionism` | contested | The striving side of perfectionism goes with more pride after success and with mastery goals; the concern side with less pride and avoidance goals. The facet is not split. Abstracts only. |
| `deriveRewardProfile.masterySatisfaction.ruleFollowing` | unsourced | One meta-analysis abstract without trait values. |
| `deriveRewardProfile.masterySatisfaction.impulsivity` | unsourced | Not searched on its own. |
| `deriveRewardProfile.masterySatisfaction.perseveration` | covered elsewhere | |
| `deriveRewardProfile.masterySatisfaction.score` | engineering choice | Equal thirds of an existing score. |

#### 2.3.4 Expression styles

**What the output is.** For seven character drives, one of four fixed phrases describing how the character
shows that drive (the phrases are quoted in 1.3). Each rule makes two kinds of claim: a main effect (for
example, low Callousness makes a character "uncomfortable with others' misfortune") and an interaction (the
same main trait shows differently depending on a second trait).

**Human measure.** For each rule, the matching self-reported or observed behaviour named below. All the
evidence found is about main effects. No source was found for any of the interactions, and the wording of the
phrases is the code's own.

**Search log.** Europe PMC: `TITLE:(narcissism) AND TITLE:(aggression) AND TITLE:(meta-analy*)`;
`TITLE:(schadenfreude) AND TITLE:("dark triad" OR psychopathy OR narcissism OR machiavellianism OR "dark
tetrad")`; `TITLE:("sensation seeking") AND TITLE:(aggression) AND TITLE:(meta-analy*)`; `TITLE:("hostile
attribution") AND TITLE:(meta-analy* OR "systematic review")`; `TITLE:(narcissism) AND TITLE:("hubristic
pride" OR "authentic and hubristic" OR pride)`; `TITLE:("dark triad") AND ("PID-5" OR "Personality Inventory
for DSM-5") AND TITLE:("DSM-5" OR maladaptive OR "PID-5")`; `TITLE:(machiavellianism) AND TITLE:(trust OR
distrust OR cynicism)`. PubMed: a callous-unemotional traits meta-analysis; trait anger and provocation
meta-analyses; the paranoia queries in 2.4.8.

| Rule | Human measure | What was seen | Verdict |
|---|---|---|---|
| `gloating` (Grandiosity, Callousness, Manipulativeness) | Pleasure at another's misfortune (trait schadenfreude) | Sharafi Zadegan 2024 (full text): schadenfreude with narcissism r = .371, psychopathy r = .392, Machiavellianism r = .357. Somma 2020 (abstract): the three traits can be described by the DSM-5 trait model; no facet values. | published finding (direction only) for the three main effects. The three-way rule and the "cold satisfaction" branch are unsourced. |
| `proving-worth` (Grandiosity, Hostility) | Aggression and dominance by narcissistic people | Kjærvik & Bushman 2021 (abstract, 437 studies): narcissism with aggression r = .26, stronger under provocation (.29 against .12). Provocation is a situation, not the Hostility trait. | published finding (direction only) for "grandiose people prove themselves combatively". The split by Hostility is unsourced. |
| `distrust` (Suspiciousness, Hostility) | Reading harmful intent into ambiguous behaviour | Raihani & Bell 2017 (full text, N = 3,229): paranoid ideation with attribution of harmful intent, estimate 0.83. Greenburgh 2019 (abstract). Fenerdjian & Gagnon 2026 (abstract, 35 studies): trait anger with hostile attribution bias r = 0.32. | published finding (direction only) for both main effects ("reads threats into neutral behavior"). The "watchful withdrawal" branch is unsourced. |
| `gallantry` (Callousness, Suspiciousness) | Helping out of concern for the other (empathic concern, prosocial behaviour) | Waller 2020 (abstract, meta-analysis, children and adolescents): callous-unemotional traits with empathy ρ = -.57 and prosociality ρ = -.66. Callousness with Agreeableness -.63 (2.1). | published finding (direction only) for the Callousness main effect (same construct, young samples). The Suspiciousness part is unsourced. |
| `territorial` (Hostility, Risk Taking) | Pre-emptive against reactive aggression | Wilson & Scarpa 2011 (abstract): sensation seeking with aggression d = .19. Bettencourt 2006 (abstract): trait anger raised aggression "only under provoking conditions", trait aggressiveness and irritability under both. Neither is about the two traits together. | unsourced |
| `triumph` (Grandiosity, Callousness) | How success is displayed (kinds of pride) | The query on narcissism and kinds of pride returned nothing that was read. | unsourced |
| `scheming` (Manipulativeness, Suspiciousness) | Style of strategic manipulation | The query on Machiavellianism and trust or cynicism returned nothing that was read. | unsourced |

**Mapping.** Grandiosity, Callousness and Manipulativeness are the PID-5 counterparts of narcissism,
psychopathic callousness and Machiavellianism by name; the one mapping source seen (Somma 2020) is an abstract
without facet values. Suspiciousness and paranoid ideation are the same named construct; no facet-level link
was seen.

#### 2.3.5 Inference style and connective bias

**What the outputs are.** `connectiveBias` is read by edge inference (how readily new links are added) and by
the breadth curve of memory search. `inferenceStyle` names three bands of the same number (CATEGORICAL,
BALANCED, CONNECTIVE) and has no reader.

**Human measure.** How densely a person's knowledge is linked, or how readily a person relates one thing to
another: structure of semantic networks, associative against analytic thinking style. Near-misses that do not
count: scores on divergent-thinking tests; openness questionnaires by themselves; the size of a person's
social circle.

**Search log.** PubMed look-ups for semantic-network studies of personality (found Christensen 2018) and for
the two sources the code cites (McCrae & Costa 1989 abstract read; Gore & Widiger 2013 stays a record).

**Sources.**

- Christensen 2018 (abstract, N = 516): the semantic network of people high in openness "was more
  interconnected, flexible, and had better local organization of associations". This is about Openness.
- The step from function weights to Openness: McCrae & Costa 1989 (abstract) say the four MBTI indices
  "did measure aspects of four of the five major dimensions" and give no values; the same abstract says
  "there was no support for the view that the MBTI measures truly dichotomous preferences or qualitatively
  distinct types". Nothing was seen that ties the feeling functions (two of the four functions counted as
  connective) to linked knowledge.
- Withdrawal: the abstract of McCrae & Costa 1989 says nothing about social connectivity; Withdrawal
  correlates only -.16 with Openness (2.1), so the Openness finding does not carry over.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveGraphStructure.connectiveBias.functions` | unsourced | Near-measure: Openness and semantic-network structure (abstract). The step from the function profile to Openness was not seen. |
| `deriveGraphStructure.connectiveBias.withdrawal` | unsourced | The cited sources do not address it in what was seen. The comment's reasoning (a withdrawn person holds fewer social links) is an argument about social content, not a finding about linking in general. |
| `deriveGraphStructure.inferenceStyle.connectiveBias` | engineering choice | Cut points at 0.4 and 0.6 on an existing number. The three category names add no claim while nothing reads them. |

#### 2.3.6 Habituation: domain modulation

**What the output is.** A factor of 0.5 for every subgraph type that one of the character's goals names. The
design intent quoted in the code is "repetition within an active drive's domain habituates slower". The input
is goal text, not a trait, and nothing reads the output.

**Human measure.** Slower habituation of the orienting response to stimuli that matter for the current task
than to stimuli that do not.

**Search log.** Europe PMC: `TITLE:(habituation) AND TITLE:(significance OR "task relevance" OR
"task-relevant" OR motivational OR "goal-relevant" OR "goal relevance") AND (orienting OR "skin conductance"
OR "late positive potential")`; `TITLE:("Natural selective attention") AND AUTH:"Bradley"`;
`TITLE:(repetition) AND TITLE:("affective picture" OR "emotional pictures") AND (habituation) AND
AUTH:"Codispoti"`.

**Sources.** Kenemans 1988 (abstract, 48 subjects): "Habituation of N1 and SCR was delayed by task
instructions". Barry 2004 (abstract): "Marked group differences" between significant and indifferent stimuli.
Bradley 2009 (abstract): components of the orienting response "habituate at different rates". All three are
physiological measures in the laboratory.

**Mapping.** From physiological orienting to habituation of appraised emotion is a step the sources do not
make. Treating a keyword match between a goal and a subgraph type as task relevance is the code's own choice.

**Verdict.** `deriveHabituationConfig.domainModulation.goals`: published finding (direction only) for the
direction "what matters for the task habituates more slowly" (three abstracts); the keyword mapping and the
value 0.5 are engineering choices. It is not a personality term.

### 2.4 The remaining terms

Grouped by output. Inside each group the terms are listed from the largest coefficient down. Sources are
named by their key in 2.2; "CB" after a source means the earlier audit confirmed only its bibliographic
record and it was not read here. Every search was run on 2026-12-13 through the Europe PMC, PubMed, OpenAlex
or Semantic Scholar search services (titles and abstracts), not through a browser on publisher pages.

#### 2.4.1 Recurring-thought thresholds and the pathological threshold

**What the outputs do.** `pathologicalThreshold` is the level of arousal (plus a failure-to-habituate flag)
at which the convergence of memory search collapses to zero: a lower value means an anxious character locks
onto one line of thought sooner. The fixation, obsession and rumination thresholds set how readily a
recurring thought is classed as each of these.

**Human measure.** Trait rumination and worry questionnaires (brooding, repetitive negative thinking), and
their relation to trait anxiety, neuroticism, loneliness and depressed mood. Near-misses that do not count:
depression as an outcome of rumination; obsessive-compulsive diagnoses; conscientiousness as a predictor of
anything other than intrusive thought.

**Search log.** Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND TITLE:(rumination OR worry OR
"repetitive negative thinking")` (0 hits); `TITLE:(neuroticism OR personality OR "Big Five") AND
TITLE:(rumination OR worry OR "repetitive negative thinking") AND TITLE:(meta-analy*)` (0 hits);
`TITLE:(neuroticism) AND TITLE:(rumination OR worry OR "repetitive negative thinking") AND TITLE:(meta-analy*
OR review)` (0 hits); `ABSTRACT:(neuroticism AND rumination AND "meta-analysis")` (2 hits, neither on the
question); `TITLE:(rumination OR "repetitive negative thinking" OR worry) AND TITLE:("big five" OR
"five-factor" OR "personality traits") AND ABSTRACT:(neuroticism)` (4 hits; Lyon 2021 read);
`TITLE:(rumination) AND TITLE:(depress*) AND TITLE:(meta-analy*) AND ABSTRACT:(prospective OR longitudinal)`
(0 hits); `TITLE:(loneliness) AND TITLE:(rumination)` (26 hits). PubMed: "neuroticism rumination worry
repetitive negative thinking meta-analysis personality" (0 hits). OpenAlex: "neuroticism rumination worry
meta-analysis repetitive negative thinking personality"; "loneliness rumination meta-analysis" (found
Patrichi 2025).

**Sources.**

- Neuroticism and rumination. No meta-analysis was found. Lyon 2021 (abstract, N = 3,043) says the effects
  of four Big Five traits on depressive symptoms were "statistically mediated by brooding" but the abstract
  does not give the signs. The code's sources (Davis & Nolen-Hoeksema 2000; Eysenck 1967) are CB.
- Isolation. Patrichi 2025 (abstract, meta-analysis, 61 articles, N = 40,641): "consistent positive relations
  between loneliness and rumination (r = 0.38)", with "evidence of publication bias in all analyses".
  Loneliness is a feeling; the engine's isolation composite is Withdrawal plus Intimacy Avoidance, which are
  preferences. Buecker 2020 (abstract): loneliness with extraversion r = -.370. The step from the composite to
  loneliness was not seen.
- Rigid Perfectionism: audit 2 saw the abstract of Xie 2019 (meta-analysis of perfectionism and rumination).
  It was not read again here.
- Depressivity, the conscientiousness composite, Separation Insecurity, the "openness" composite and the
  symptom weights: nothing seen. The cited sources (Nolen-Hoeksema 1991; Roberts 2014; DeYoung 2015) are CB.

**Mapping.** Anxiousness with Neuroticism .70 and Emotional Lability .51 (2.1). The "openness" composite is
not openness (2.1), so DeYoung 2015 would be about a different measure even if it were read.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveSearchBudgetDefaults.pathologicalThreshold.anxiousness` | unsourced | Seven queries; no source seen that gives the direction for neuroticism or trait anxiety and rumination. Cited source CB. |
| `deriveSearchBudgetDefaults.pathologicalThreshold.emotionalLability` | unsourced | Same. |
| `deriveRecurringThoughtConfig.fixationThreshold.anxiousness` | unsourced | Same. Cited source (Eysenck 1967) CB. |
| `deriveRecurringThoughtConfig.fixationThreshold.emotionalLability` | unsourced | Same. |
| `deriveRecurringThoughtConfig.obsessionThreshold.conscientiousnessComposite` | unsourced | Not searched. Cited source CB. |
| `deriveRecurringThoughtConfig.ruminationThreshold.isolationComposite` | unsourced | Near-measure in the term's direction: loneliness with rumination r = 0.38 (abstract). The composite is not a loneliness measure. |
| `deriveRecurringThoughtConfig.ruminationThreshold.depressivity` | unsourced | One query, 0 hits. Cited source CB. |
| `deriveRecurringThoughtConfig.fixationThreshold.rigidPerfectionism` | published finding (direction only) | On the audit's reading of the Xie 2019 abstract; not re-read here. Facet link to the perfectionism scales not seen. |
| `deriveRecurringThoughtConfig.fixationThreshold.separationInsecurity` | unsourced | The code calls it a design choice. Not searched. |
| `deriveRecurringThoughtConfig.recurrenceWindow.opennessComposite` | unsourced | Not searched; the composite is not openness. |
| `deriveRecurringThoughtConfig.symptomWeights.arousalTrajectory.anxiousness`, `.valence.emotionalLability`, `.attentionalCapture.conscientiousnessComposite` | unsourced | Not searched. No citation in the code. |

#### 2.4.2 Fear onset threshold

**What the output does.** Fear about an active goal starts when the goal's urgency exceeds 0.3 times this
value. Lower means fear starts sooner.

**Human measure.** How easily fear or threat responding is triggered: attention bias to threat, generalisation
of conditioned fear to safe stimuli, fear-potentiated startle. These are all near to, not the same as, a
threshold on fear about one's own goals; nothing closer exists in the literature searched.

**Search log.** PubMed title look-ups for the meta-analyses on threat-related attention bias, on anxious
personality and fear generalisation, on emotional reactivity in major depression, and for the
sensation-seeking startle study (one hit each).

**Sources.**

- Anxiousness. Bar-Haim 2007 (abstract, 172 studies): threat-related attention bias in anxious people,
  d = 0.45, "of comparable magnitude across different types of anxious populations (… high-anxious
  nonclinical individuals…) and is not observed in nonanxious individuals". Sep 2019 (abstract, 18 studies,
  1,310 participants): "a significant, small, positive relationship between anxious personality and fear
  generalization (r = .19, 95%CI [.126, .260], p <.001)".
- Risk Taking. Lissek 2005 (abstract; sample size not given): "Low sensation seekers displayed greater
  fear-potentiated startle (FPS) to predictable aversive stimuli, and only those low on SS showed FPS and skin
  conductance response effects during experimental contexts in which aversive stimuli were delivered
  unpredictably."
- Depressivity. Nothing seen in the term's direction. A near-measure points the other way: Bylsma 2008
  (abstract, 19 laboratory studies): major depression "was characterized by reduced emotional reactivity to
  both positively and negatively valenced stimuli", d = -.25 for negative stimuli. That is patients, and
  reactivity to pictures and films, not fear onset.
- Emotional Lability. No source specific to lability was found.

**Mapping.** Anxiousness is the same named construct as trait anxiety, and correlates .70 with Neuroticism.
Risk Taking to sensation seeking rests on Moraleda-Barreno 2018 (abstract, clinical sample). Reading the
risk-appetite axis as the same trait is the code's own step (it cites Cloninger 1987, CB).

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveAppraisalWeights.fearOnsetThreshold.anxiousness` | published finding (direction only) | Same construct; two meta-analyses, abstracts; magnitudes seen for the near-measures (d = 0.45; r = .19), not for a threshold. |
| `deriveAppraisalWeights.fearOnsetThreshold.riskTaking` | published finding (direction only) | One abstract on sensation seeking (n not seen); facet link from one abstract. |
| `deriveAppraisalWeights.fearOnsetThreshold.riskAppetite` | published finding (direction only) | Same evidence, only under the code's own reading of the axis. |
| `deriveAppraisalWeights.fearOnsetThreshold.emotionalLability` | unsourced | Nothing specific to lability; its Neuroticism proxy is the weak one (.51). |
| `deriveAppraisalWeights.fearOnsetThreshold.depressivity` | unsourced | Nothing for it; one near-measure (patients, reactivity to stimuli) points the other way. |

#### 2.4.3 Negative and positive reactivity

**What the outputs do.** A gain on felt emotion after an event has been appraised: `negativeReactivity` on
emotions with negative pleasure, `positiveReactivity` on those with positive pleasure.

**Human measure.** How much more negative (or positive) emotion a person reports after a negative (or
positive) event than other people do: mood-induction studies and experience sampling with event reports.
Near-miss: a person's average level of negative or positive emotion, which is what most studies report and
which the mood baseline already models (2.4.7).

**Search log.** Europe PMC: `TITLE:(neuroticism) AND TITLE:(reactivity OR "mood induction" OR variability) AND
TITLE:(affect* OR emotion* OR stress*) AND (meta-analysis OR "mega-analysis" OR "experience sampling")` (9
hits); `TITLE:("trait anger" OR hostility) AND TITLE:(reactivity) AND TITLE:(anger OR provocation OR affective
OR emotional)` (17 hits); `("PID-5" OR "Personality Inventory for DSM-5") AND ("PANAS" OR "positive affect")
AND TITLE:(affect OR emotion* OR temperament) AND OPEN_ACCESS:y` (13 hits, none with facet-level reactivity).
PubMed: title look-ups for Lucas & Baird 2004 and Bylsma 2008; `(trait anger[Title/Abstract] OR trait
hostility[Title/Abstract] OR trait aggressiveness[Title/Abstract]) AND (provocation[Title/Abstract] OR
reactivity[Title/Abstract]) AND meta-analy*[Title/Abstract]` (3 hits). Full text read: Mader 2023.

**Sources.**

- Neuroticism and negative emotion. Wenzel 2026 (abstract, five data sets, N = 1,118): neuroticism went with
  "increased negative affect reactivity to negative events, and with decreased recovery". Mader 2023 (full
  text, 13 data sets, 2,518 people): "a robust relationship between neuroticism and higher mean negative
  emotion scores in all the 13 studies… meta-analytic estimate: b = 0.25 [0.19; 0.30]"; this is mean level,
  the near-miss. Kalokerinos 2020 (abstract, N = 1,205): "more intense, but not more variable, negative
  emotions".
- Hostility. Fenerdjian & Gagnon 2026, Bettencourt 2006 and Suls & Wan 1993 (abstracts) are about hostile
  interpretation, aggressive behaviour and cardiovascular responses. Suls & Wan: people high and low on trait
  hostility "do not consistently differ in blood pressure or heart rate reactivity to traditional laboratory
  stressors… instances of hyporeactivity were found". None measures felt negative emotion after events.
- Depressivity. For, by proxy: Depressivity with Neuroticism .65 and the neuroticism findings above. Against,
  in patients: Bylsma 2008, reduced reactivity to negative stimuli in major depression (d = -.25).
- Anhedonia and positive emotion. Kerns 2008 (abstract): people high in social anhedonia (n = 40) "reported
  less intensity of positive affect than both controls". Bylsma 2008: in major depression the reduction was
  "larger for positive stimuli (d=-.53)".
- Withdrawal, read as low extraversion. Lucas & Baird 2004 (abstract): "extraverts failed to exhibit greater
  emotional reactivity when pleasantness items were analyzed… only a slight reactivity effect overall, and
  this effect emerges only in activated positive affect items". Wenzel 2026: people high in neuroticism
  also "responded more strongly to" positive events, so positive reactivity is not only an extraversion
  matter.

**Mapping.** Anxiousness and Emotional Lability to Neuroticism (.70, .51); Withdrawal to low Extraversion
(-.67); Anhedonia is the same named construct as the anhedonia scales (the study used social anhedonia). The
code itself says which facets stand in for neuroticism and extraversion "are design choices".

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveAppraisalWeights.negativeReactivity.anxiousness` | published finding (direction only) | By proxy (.70). One abstract on reactivity to events; the full text read is about mean level. |
| `deriveAppraisalWeights.negativeReactivity.emotionalLability` | published finding (direction only) | By the weaker proxy (.51); same sources. Nothing specific to lability. |
| `deriveAppraisalWeights.negativeReactivity.hostility` | unsourced | Three abstracts, all on other outcomes; the one on bodily reactivity is a null with some reversals. |
| `deriveAppraisalWeights.negativeReactivity.depressivity` | contested | Neuroticism proxy (.65) for; reduced negative reactivity in depressed patients against (different population). |
| `deriveAppraisalWeights.positiveReactivity.anhedonia` | published finding (direction only) | Same construct (social anhedonia) and clinical group; abstracts. |
| `deriveAppraisalWeights.positiveReactivity.withdrawal` | contested | The one abstract on extraversion and reactivity is close to a null ("only a slight reactivity effect"). |

#### 2.4.4 Relationship weight

**What the output does.** Scales pity for a liked party whose prospects are bad.

**Human measure.** Empathic concern (feeling for another person in distress). Near-misses that do not count:
personal distress (feeling bad oneself); sensitivity to being rejected; wanting to be close.

**Search log.** PubMed: "meta-analysis associations callous-unemotional traits empathy prosociality guilt
youth" (1 hit); an attachment-anxiety and empathy meta-analysis query (0 hits); `(attachment
anxiety[Title/Abstract]) AND (empathic concern[Title/Abstract] OR personal distress[Title/Abstract]) AND
(adult*[Title/Abstract])` (4 hits). OpenAlex: "attachment anxiety avoidance empathy empathic concern personal
distress meta-analysis". Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND TITLE:(empathy)` (4
hits, none usable at facet level); `("PID-5" OR "Personality Inventory for DSM-5") AND TITLE:(attachment)` (14
hits; Migalova 2025 read).

**Sources.**

- Callousness. Waller 2020 (abstract, meta-analysis, children and adolescents): callous-unemotional traits
  with empathy ρ = -.57.
- Separation Insecurity, read as attachment anxiety. Kural & Kovács 2022 (abstract, 1,000 adults):
  "Attachment anxiety was positively related to empathic concern and personal distress." Pan 2022 (abstract,
  1,005 adolescents): same direction. Against: Xu 2022 (abstract, meta-analysis, 50 studies, 24,572 children
  and adolescents): "empathy was insignificantly correlated with anxious attachment". The source the code
  cites (Downey & Feldman 1996, CB) is about sensitivity to rejection, a different measure.
- Withdrawal. Kural & Kovács 2022: "Attachment avoidance was associated with lower empathic concern". Xu 2022:
  empathy "significantly negatively correlated with avoidant attachment".
- Social orientation and the function weights: nothing seen.

**Mapping.** Callousness is the same named construct (and correlates -.63 with Agreeableness). Attachment
anxiety to Separation Insecurity: not seen at facet level (Migalova 2025 has attachment anxiety with the
Negative Affectivity domain, ρ = 0.52, in 63 patients). Attachment avoidance to Detachment: ρ = 0.48 in the
same paper, domain level.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveAppraisalWeights.relationshipWeight.callousness` | published finding (direction only) | Same construct; meta-analysis abstract; young samples. Magnitude seen for that construct (ρ = -.57), not for the facet. |
| `deriveAppraisalWeights.relationshipWeight.separationInsecurity` | contested | Two abstracts in the term's direction (attachment anxiety, adults and adolescents) against a null in a meta-analysis of children and adolescents. Facet link not seen. The cited source measures something else. |
| `deriveAppraisalWeights.relationshipWeight.withdrawal` | published finding (direction only) | By proxy, two steps (Detachment to attachment avoidance, attachment avoidance to lower empathic concern); abstracts. |
| `deriveAppraisalWeights.relationshipWeight.socialOrient` | unsourced | Not searched. The axis matches no published scale. |

#### 2.4.5 Standards strictness, for self and for others

**What the outputs do.** In the (unwired) action appraisal, a stricter standard makes pride or admiration
harder to earn and weaker, and shame or reproach easier and stronger. Both values are also printed into a
classifier prompt.

**Human measure.** For self: shame, guilt and pride after one's own failure or success. For others: blame,
contempt and attribution of hostile intent. Near-miss: how high a person says their standards are.

**Search log.** Europe PMC: `TITLE:(perfectionism) AND TITLE:(shame OR guilt OR "self-criticism" OR
"self-compassion") AND TITLE:(meta-analy* OR "systematic review")` (0 hits); `TITLE:("hostile attribution")
AND TITLE:(meta-analy* OR "systematic review")`; the paranoia queries in 2.4.8. OpenAlex: "perfectionism
shame guilt meta-analysis" (found Stoeber, Kempe & Keogh 2008). PubMed: title look-up for Fayard 2012;
other-oriented perfectionism with hostility, blame, anger, narcissism or DSM-5 (13 hits; Schriber 2017 and
Visvalingam 2024 read as abstracts). Full text read: Raihani & Bell 2017.

**Sources.**

- Rigid Perfectionism, self. Stoeber, Kempe & Keogh 2008 (abstract, N = 67, experiment): "perfectionistic
  striving was associated with more pride following success, whereas all facets were associated with more
  shame and guilt following failure". The shame half agrees with the term. The pride half disagrees with the
  model: a stricter self-standard in the engine means less pride, and the study found more.
- Irresponsibility and rule following, read as conscientiousness. Fayard 2012 (abstract):
  "Conscientiousness was negatively related to guilt experience but positively related to guilt proneness."
  So conscientious people are more prone to guilt when they do fail (the term's direction) and feel guilt
  less often overall.
- Hostility, others. Fenerdjian & Gagnon 2026 (abstract, 35 studies, N = 10,451): trait anger with hostile
  attribution bias r = 0.32. The cited Kuppens 2007 is CB.
- Suspiciousness, others. Raihani & Bell 2017 (full text, N = 3,229): "High paranoid ideation was associated
  with greater attributions of harmful intent to dictators (estimate: 0.83; CI: 0.66, 1.00…)". Greenburgh
  2019 (abstract) agrees.
- Rigid Perfectionism, others. Schriber 2017 (abstract): dispositional contempt associated "with narcissism,
  other-oriented perfectionism, and various antisocial tendencies". Visvalingam 2024 (abstract, 877
  students): other-oriented perfectionism "showed positive associations with hostility". Whether the Rigid
  Perfectionism facet carries other-oriented perfectionism was not seen.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveAppraisalWeights.selfStandardsStrictness.rigidPerfectionism` | contested | One small experiment (abstract): more shame and guilt after failure (for), more pride after success (against the pride branch). |
| `deriveAppraisalWeights.selfStandardsStrictness.irresponsibility` | contested | Conscientiousness and guilt point both ways in one abstract; Irresponsibility with Conscientiousness -.61. |
| `deriveAppraisalWeights.selfStandardsStrictness.ruleFollowing` | contested | Same abstract, under the code's own reading of the axis. |
| `deriveAppraisalWeights.otherStandardsStrictness.hostility` | published finding (direction only) | Same construct (trait anger); meta-analysis abstract, r = 0.32 for hostile attribution, which is blame, not strictness as such. |
| `deriveAppraisalWeights.otherStandardsStrictness.suspiciousness` | published finding (direction only) | Same construct (paranoid ideation); full text. |
| `deriveAppraisalWeights.otherStandardsStrictness.rigidPerfectionism` | unsourced | Near-measure in the term's direction (other-oriented perfectionism with contempt and hostility, abstracts); facet link not seen. |
| `deriveAppraisalWeights.otherStandardsStrictness.ruleFollowing` | unsourced | Not searched. |
| `deriveAppraisalWeights.otherStandardsStrictness.socialOrient` | unsourced | Not searched. |

#### 2.4.6 Urgency weight

**What the output does.** In goal appraisal it scales fear and distress with a goal's urgency and damps hope.
It does not make the character act faster.

**Human measure.** Intensity of fear and distress under time pressure or threat. The code cites "negative
urgency" (acting rashly when upset; Whiteside & Lynam 2001, Cyders & Smith 2008, both CB). That is a measure
of behaviour, not of how strongly urgency is felt, so it is a near-miss for what the weight does.

**Search log.** The neuroticism queries in 2.4.3; Europe PMC `("PID-5" OR "Personality Inventory for DSM-5")
AND TITLE:("sensation seeking" OR "UPPS" OR impulsivity OR "risk taking")` (19 hits) and the two PID-5 and
UPPS queries listed in 2.3.1.

**Sources.** For Emotional Lability and Anxiousness, the neuroticism sources in 2.4.3 (Wenzel 2026; Mader
2023; Kalokerinos 2020). For Impulsivity, only Moraleda-Barreno 2018 (abstract): the Impulsivity facet "was
significant on regression models computed with lack of premeditation, positive urgency, and negative urgency
dimensions", which links the facet to the urgency scale, not to felt distress. Impulsivity with Neuroticism
is .38 (2.1).

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveAppraisalWeights.urgencyWeight.emotionalLability` | published finding (direction only) | By the weak proxy (.51), for stronger negative emotion. The cited source is about a different measure. |
| `deriveAppraisalWeights.urgencyWeight.anxiousness` | published finding (direction only) | By proxy (.70); same sources. No citation in the code. |
| `deriveAppraisalWeights.urgencyWeight.impulsivity` | unsourced | Nothing seen that ties impulsivity to stronger fear or distress; the cited measure is rash action. |

Emotional Lability and Anxiousness also raise negative emotion through `negativeReactivity` (2.4.3); see 2.5.

#### 2.4.7 Mood baseline

**What the outputs do.** The resting pleasure, arousal and dominance that mood returns to.

**Human measure.** Trait (average) pleasant mood, felt activation and felt control or influence. Near-misses:
dominance as an interpersonal style (2.1, Wright 2012); perceived social rank; physiological arousal.

**Search log.** Europe PMC: `TITLE:("sensation seeking") AND TITLE:("positive affect" OR "well-being" OR
wellbeing OR happiness OR "positive emotion*")` (2 hits); `TITLE:("emotional lability" OR "affective lability"
OR "affect intensity") AND TITLE:(arousal OR arousability OR physiological) AND TITLE:(personality OR trait OR
neuroticism)` (0 hits); `TITLE:(anhedonia) AND TITLE:(arousal) AND TITLE:(pleasure OR valence OR ratings OR
emotional)` (1 hit); `TITLE:(depress*) AND TITLE:(dominance OR submissive* OR "social rank") AND
TITLE:(meta-analy* OR review)` (1 hit). PubMed: title look-ups for Steel 2008 and Wright 2012. OpenAlex: title
look-up for Mehrabian's 1996 papers (the Australian Journal of Psychology abstract was available; the Current
Psychology paper that the code appears to cite was not).

**Sources.**

- Mehrabian 1996 (Australian Journal of Psychology, abstract): "extraverts were primarily dominant and
  secondarily pleasant… Emotional stability involved almost equal degrees of pleasant and unarousable
  characteristics, lacking the important dominant feature in this trait." So low emotional stability
  (neuroticism) is unpleasant and arousable, and is not marked by low dominance.
- Anhedonia. Kerns 2008 (abstract): less intense positive affect; and "social anhedonia was not associated
  with a decrease specifically in high-arousal emotions".
- Depressivity. Mader 2023 (full text): neuroticism with lower mean positive emotion, b = -0.24. Wetherall
  2019 (abstract, review of 70 studies): "as perceptions of social rank decreased, depressive symptoms…
  increased"; "89% of studies were cross-sectional". Social rank is a near-measure of felt dominance.
- Risk Taking. Ravert 2013 (abstract, N = 8,020): sensation seeking "positively associated with risk
  behavior, psychological well-being, and eudaimonic well-being… well-being was found to be associated with
  high novelty seeking but with low intensity seeking". In the facet table Risk Taking is unrelated to
  Neuroticism (-.04) and Extraversion (.09).
- Withdrawal. Mehrabian's abstract (extraverts dominant) with Withdrawal and Extraversion -.67. Wright 2012
  (full text) places Withdrawal at 198° on the interpersonal circle: cold, only slightly submissive.
- Emotional Lability. No source specific to lability and arousal (0 hits).
- Steel 2008 (abstract) gives no trait-specific values.

**Mapping.** The code's comment "Mehrabian (1996): trait anxiety = -P +A -D" could not be confirmed: the one
Mehrabian abstract read supports -P and +A for low emotional stability and finds no dominance component (a null for -D).

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveMoodBaseline.pleasure.riskTaking` | contested | One abstract: sensation seeking goes with more well-being overall, but its intensity part with less. No link from the facet to pleasant mood in the facet table. |
| `deriveMoodBaseline.arousal.emotionalLability` | published finding (direction only) | By the weak proxy (.51) from one abstract on emotional stability. Nothing specific to lability. |
| `deriveMoodBaseline.dominance.withdrawal` | published finding (direction only) | By proxy (-.67) from one abstract. The interpersonal near-measure shows mostly coldness. |
| `deriveMoodBaseline.pleasure.anhedonia` | published finding (direction only) | Same construct; abstract. |
| `deriveMoodBaseline.pleasure.depressivity` | published finding (direction only) | By proxy (Neuroticism .65, Extraversion -.42); full text for neuroticism and positive emotion. |
| `deriveMoodBaseline.dominance.depressivity` | published finding (direction only) | Near-measure (perceived social rank), review abstract, mostly cross-sectional. |
| `deriveMoodBaseline.arousal.anhedonia` | unsourced | Nothing seen for it. The only result seen on the right measure is a null: no specific decrease in high-arousal emotion (one abstract, n = 40 and 30; not read in full). |
| `deriveMoodBaseline.pleasure.anxiousness` | published finding (direction only) | By proxy (.70); one abstract. |
| `deriveMoodBaseline.arousal.anxiousness` | published finding (direction only) | Same. |
| `deriveMoodBaseline.dominance.anxiousness` | unsourced | Nothing seen for it. The one abstract seen says the trait lacks "the important dominant feature", which is a null. The cited paper itself was not read. |
| `deriveMoodBaseline.dominance.autonomy` | unsourced | Not searched; the code says "Magnitudes are not empirical". |
| `deriveMoodBaseline.pleasure.riskAppetite` | unsourced | Same; and see Risk Taking above. |
| `deriveMoodBaseline.arousal.socialOrient` | unsourced | Same. |

#### 2.4.8 Trust formation and conflict interpretation

**What the outputs do.** `trustFormationRate` sets how fast trust in another party builds.
`conflictInterpretation` sets how a conflict is read (repair, information, neutral, disengage).

**Human measure.** For trust: how much trust rises after a partner behaves well in repeated trust games.
Near-miss: how much is given in a one-shot game. For conflict: nothing found that measures how people with
different conflict-handling styles interpret a conflict.

**Search log.** PubMed: "paranoia trust game meta-analysis OR systematic review interpersonal trust
psychosis" (20 hits); "conflict management styles Big Five personality meta-analysis" with two author names
(0 hits). Europe PMC: `TITLE:(paranoia OR paranoid OR suspiciousness) AND TITLE:(trust) AND TITLE:(game OR
meta-analy* OR review)` (5 hits); `TITLE:(paranoi* OR persecutory OR suspicious*) AND TITLE:("trust game" OR
trust) AND TITLE:(meta-analy* OR review OR "general population")` (1 hit). OpenAlex: "paranoia trust game
behavioural economic"; "conflict management styles Big Five personality meta-analysis avoiding collaborating"
(nothing usable). Full texts read: Bellucci 2025, Kazinka 2025, Raihani & Bell 2017 and 2018.

**Sources.**

- For. Bellucci 2025 (full text, N = 54): "individuals with lower levels of paranoia were more likely to
  increase their trust in response to a partner's positive reciprocity had they manifested lower levels of
  trust in the previous trial (β = 0.03, 90% CI = [0.01, 0.06], pd = 0.98)". Kazinka 2025 (full text, 69
  participants): "those with higher persecutory ideation were less trusting", with a main effect as well.
- Mixed, same paper. Bellucci's fitted learning model: "more paranoid individuals were more willing to trust
  after positive (τp: β = 0.10, 90% CI = [0.02, 0.15], pd = 0.97) but not after negative reciprocity".
- Caution. Raihani & Bell 2018 (full text, N = 2,132, preregistered): "These findings suggest that distrust
  is not the best explanation for reduced cooperation in paranoia".
- No meta-analysis of paranoia and trust-game behaviour was found.
- Social orientation: Thielmann 2020 (abstract) names no trait; Costa & McCrae 1992 is CB.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveSocialCognition.trustFormationRate.suspiciousness` | published finding (direction only) | Same construct (paranoid ideation); two small full texts. One model parameter in the same paper points the other way, so this is close to contested. |
| `deriveSocialCognition.trustFormationRate.socialOrient` | unsourced | Nothing seen; the axis matches no published scale. |
| `deriveSocialCognition.conflictInterpretation.conflictMode` | unsourced | Two queries, nothing usable. Cited source (Thomas 1992) is not in the audit and was not read. |

#### 2.4.9 Regulation defaults

**What the outputs do.** Which way of regulating an emotion is chosen (reappraise, suppress, redirect
attention, turn to others) and how well it works.

**Human measure.** Habitual use of reappraisal and suppression (Emotion Regulation Questionnaire);
support seeking and interpersonal emotion regulation. Near-miss: how well a strategy works when instructed in
the laboratory, which the capacity names suggest but which the trait studies do not measure.

**Search log.** Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND ("Emotion Regulation
Questionnaire" OR "cognitive reappraisal") AND "expressive suppression" AND OPEN_ACCESS:y` (10 hits; none
with a usable facet table) and a wider version of it; `TITLE:(alexithymia) AND TITLE:("emotion regulation")
AND TITLE:(suppression OR reappraisal OR meta-analy* OR strategies)` (12 hits); `TITLE:(attachment) AND
TITLE:("emotion regulation") AND TITLE:(meta-analy* OR reappraisal OR suppression)` (1 hit);
`TITLE:("interpersonal emotion regulation") AND TITLE:(personality OR extraversion OR "Big Five" OR
psychopathy OR traits)` (12 hits); `("PID-5" OR "Personality Inventory for DSM-5") AND TITLE:(alexithymia)` (5
hits). PubMed: title look-up for Aldao 2010; "alexithymia emotion regulation strategies meta-analysis
suppression reappraisal" (6 hits); "attachment emotion regulation meta-analysis adults attachment anxiety
reappraisal suppression" (0 hits). Semantic Scholar by DOI for Barańczuk 2019. Full texts read: Read 2018,
Sica 2021, Duijndam 2026.

**Sources.**

- Big Five. Barańczuk 2019 (abstract, meta-analysis, 132 studies, N = 46,345): "Lower level of neuroticism
  and higher levels of extraversion, openness to experience, agreeableness, and conscientiousness were
  associated with greater typically adaptive emotion regulation strategies (reappraisal, problem solving and
  mindfulness) and lower typically maladaptive emotion regulation strategies (avoidance and suppression)."
  No effect sizes in the abstract.
- Separation Insecurity. Read 2018 (full text, N = 253): "Cognitive reappraisal was found to be negatively
  associated with both attachment anxiety (r = -.321, r2 = 10.3%, p < .001) and attachment avoidance (r =
  -.153…)".
- Withdrawal and social regulation. Sica 2021 (full text, N = 633): Detachment with social-support coping
  -.26. Howard 2025 (abstract, N = 95): "detachment was associated with a smaller network of IER partners".
- Callousness and social regulation. Sica 2021: Antagonism with social-support coping .05, not significant.
  Domain level, one sample.
- Restricted Affectivity. The cited sources (Preece 2023; Gross & John 2003) are CB. The alexithymia queries
  found nothing read at facet level; Duijndam 2026 (full text) did not include the facet.
- Rule following. If the axis is conscientiousness, as the code says, Barańczuk's abstract has higher
  conscientiousness with more reappraisal and less suppression. The engine gives strict rule followers less
  reappraisal and more suppression.
- Conflict mode, autonomy, risk appetite, social orientation: nothing found. The header comment's sources are
  CB and the comment says "All magnitudes are design heuristics".

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveRegulationDefaults.socialRegulationTendency.callousness` | unsourced | One domain-level null (Antagonism, .05); nothing at facet level. |
| `deriveRegulationDefaults.reappraisalCapacity.emotionalLability` | published finding (direction only) | By the weak proxy (.51); meta-analysis abstract. |
| `deriveRegulationDefaults.socialRegulationTendency.withdrawal` | published finding (direction only) | Domain it belongs to (Detachment): full text (-.26) and one abstract. |
| `deriveRegulationDefaults.suppressionCapacity.restrictedAffectivity` | unsourced | Cited source CB; facet link to alexithymia or suppression not seen. |
| `deriveRegulationDefaults.reappraisalCapacity.restrictedAffectivity` | unsourced | Same. |
| `deriveRegulationDefaults.reappraisalCapacity.depressivity` | published finding (direction only) | By proxy (.65); meta-analysis abstract. Cited source CB. |
| `deriveRegulationDefaults.reappraisalCapacity.separationInsecurity` | published finding (direction only) | Full text for attachment anxiety, with magnitude (r = -.321); facet link not seen. |
| `deriveRegulationDefaults.reappraisalCapacity.ruleFollowing` | contradicted | Under the code's own reading of the axis, the one meta-analysis abstract points the other way. Abstract only. |
| `deriveRegulationDefaults.suppressionCapacity.ruleFollowing` | contradicted | Same. |
| `deriveRegulationDefaults.redirectTendency.ruleFollowing` | unsourced | Not searched. |
| `deriveRegulationDefaults.socialRegulationTendency.socialOrient` | unsourced | The axis names the behaviour itself; no source. |
| All `conflictMode`, `autonomy`, `riskAppetite` and remaining `socialOrient` maps (14 rows of the census) | unsourced | Conflict styles: two queries, nothing usable. The others were not searched. |

#### 2.4.10 Search-budget curves

**What the outputs do.** They shape how arousal sets the depth, breadth, laterality and convergence of
memory search: where each curve has its midpoint, how steep it is, where it peaks and how it falls off.

**Human measure.** None maps cleanly. The nearest are divergent-thinking scores (breadth, laterality),
need for closure (convergence) and persistence on a line of thought (depth).

**Search log.** PubMed: title look-ups for the meta-analyses on anxiety and creative performance and on
schizotypy and creativity. Europe PMC: `TITLE:("need for closure" OR "need for cognitive closure") AND
TITLE:(personality OR "Big Five" OR conscientiousness OR "five-factor")` (4 hits). A look-up for the
divergent-thinking meta-analysis the code cites found only a 2024 conference abstract by the same first
author; the 2023 paper stays a record.

**Sources.**

- Grajzel 2024 (conference abstract, 63 studies, N = 24,298): divergent thinking with openness r = .20, with
  extraversion r = .09. The engine's "openness" composite is not openness (2.1); it is nearer extraversion.
- Christensen 2018 (abstract): semantic networks of people high in openness are more interconnected. Same
  caveat.
- Gärtner 2024 (abstract, N = 373): need for closure related positively to Conscientiousness. This is in the
  direction of the convergence terms for the conscientiousness composite.
- Byron & Khazanchi 2011 (abstract, 59 samples): "anxiety is significantly and negatively related to creative
  performance". In the direction of the Anxiousness terms that cut breadth and convergence at high arousal;
  it is about performance on creativity tasks, not about memory search.
- Acar 2018 (abstract): schizophrenia and creativity r = -0.324; patients, not the Eccentricity facet.
- Anhedonia and depth: audit 2 saw the abstract of Pillny 2026 (major depression); not re-read.
- All other cited sources (DeYoung 2015; Krueger 2012; Esterman 2014; Carson 2003; Wang 2018; Bereczkei 2014
  and 2017; Guralnik 2000; Hockey 1997) are CB or unconfirmed in the audit and were not read.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `breadthSteepness.connectiveBias`, `breadthMidpoint.connectiveBias` | unsourced | Near-measure only (openness and divergent thinking); the step from the function profile to openness was not seen (2.3.5). |
| `breadthSteepness.riskTaking` | unsourced | The code calls it a design choice. |
| `lateralityMidpoint.opennessComposite` and every other `opennessComposite` term (peaks, decays, amplification, fatigue) | unsourced | The composite is not openness, so openness findings are about a different measure. |
| `depthMidpoint.conscientiousnessComposite`, `convergenceMidpoint.conscientiousnessComposite` | unsourced | Near-measure in direction (need for closure, one abstract). Cited source CB. |
| `depthMidpoint.anhedonia` | published finding (direction only) | On the audit's reading of one abstract (patients); not re-read. |
| `convergenceMidpoint.rigidPerfectionism`, `lateralityMidpoint.rigidPerfectionism` | unsourced | The code calls them design choices. Not searched. |
| `depthMidpoint.distractibility`, `breadthSteepness.distractibility`, `lateralityMidpoint.eccentricity`, `breadthSteepness.eccentricity`, `lateralityMidpoint.deceitfulness`, `depthMidpoint.deceitfulness`, `depthMidpoint.cognitivePerceptualDysregulation` | unsourced | Not searched. Cited sources CB or unconfirmed. |
| `extremePeak.anxiousness`, `extremePeak.emotionalLability` | unsourced | Near-measure in direction (anxiety and creative performance). No citation in the code. |
| All peak, decay, amplification, `amplificationThreshold` and fatigue terms | unsourced | Not searched one by one; no human measure identified. |

(All ids in this table start with `deriveSearchBudgetDefaults.`)

#### 2.4.11 Capacity: Distractibility and Cognitive-Perceptual Dysregulation

**What the output does.** `workingMemorySpan` sets how fast the case-based average updates and caps search
breadth.

**Human measure.** Working-memory span and updating tasks.

**Search log.** PubMed: title look-ups for Alderson 2013 and Steffens 2018; "PID-5 distractibility ADHD
adults maladaptive personality traits attention-deficit" (0 hits).

**Sources.** Alderson 2013 (abstract, 38 studies): adults with ADHD show "moderate-magnitude" working-memory
deficits. Steffens 2018 (abstract, meta-analysis): negative schizotypy with poorer updating (g = 0.11),
positive schizotypy with shifting only, "no significant associations between schizotypy and inhibition".
Cognitive-Perceptual Dysregulation is nearer positive schizotypy by name; that link was not seen. Martinussen
2005 and Siddi 2017 are CB.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveCapacity.workingMemorySpan.distractibility` | published finding (direction only) | Clinical group (adult ADHD), abstract. The step from ADHD to the facet is the code's own; 0 hits for a published link. |
| `deriveCapacity.workingMemorySpan.cognitivePerceptualDysregulation` | unsourced | Near-measure: positive schizotypy was not related to updating in one meta-analysis abstract. Cited source CB. |

#### 2.4.12 Curiosity weights

**What the outputs do.** They multiply the score of curiosity questions about sparse or unconnected
knowledge (STRUCTURAL), contradictory or low-confidence knowledge (QUALITY) and highly connected items
(CENTRALITY).

**Human measure.** None maps onto the three kinds. Trait curiosity scales and information-seeking tasks are
the nearest.

**Search log.** Europe PMC: `TITLE:(curiosity) AND TITLE:("Big Five" OR personality OR extraversion OR
openness) AND TITLE:(dimension* OR scale OR meta-analy*)` (0 hits). PubMed: the five-dimensional curiosity
scale by title (0 hits); curiosity and the Big Five (2 hits, not usable). OpenAlex: "trait curiosity Big Five
extraversion openness correlations anhedonia depression curiosity". Semantic Scholar: Kashdan 2018 (record
only; no abstract available). Full text read: Jach 2024.

**Sources.** Jach 2024 (full text, N = 820): on a dimension from random to uncertainty-driven information
seeking, "Significant positive predictors… were need for cognition…, stress tolerance…, and behavioral
inhibition, while significant negative predictors were extraversion and thrill seeking." If STRUCTURAL
curiosity is read as uncertainty-driven seeking (this note's reading, not the paper's), this points against
`STRUCTURAL.withdrawal` (withdrawn people would seek more, not less) and against `CENTRALITY.riskTaking`
only if centrality is also uncertainty-driven, which is not obvious. Gärtner 2024 (abstract): need for
closure positive with Conscientiousness, consistent with `QUALITY.ruleFollowing` under the code's reading of
the axis. Silvia 2006 (cited for Anhedonia) is CB.

**Verdicts.** All seven census rows, nine ids (`deriveCuriosity.STRUCTURAL.autonomy`, `.QUALITY.ruleFollowing`,
`.CENTRALITY.socialOrient`, `.STRUCTURAL.withdrawal`, `.QUALITY.impulsivity`, `.CENTRALITY.riskTaking`, and
the three Anhedonia terms): **unsourced**. No human measure was found for the three kinds of question; the
near-measures above are noted, one of them pointing against `STRUCTURAL.withdrawal`.

#### 2.4.13 Case retrieval

**What the outputs do.** `temporalDecayDays` sets how far back past cases still count. Nothing reads the
derived `minSimilarity` or `retrievalMode`.

**Human measure.** None found. The code cites delay-discounting studies for two of the decay terms (Pulcu
2014; Manning 2014; both CB, and the Manning page showed a captcha). Discounting of future rewards is a
different measure from how much weight old experience gets, and the link between conscientiousness and
discounting is itself contested (2.3.1).

**Search log.** No search specific to these terms; the discounting searches are in 2.3.1.

**Verdicts.** All seven census rows of `deriveCbrStrategy`: **unsourced**, not searched beyond the
discounting literature. Two of them have no reader.

#### 2.4.14 Extraction bias

**What the outputs do.** A confidence bias on relationship links (`relationshipBias`) and on affective items
(`affectSensitivity`) extracted from text.

**Human measure.** Noticing and correctly reading other people's emotions and relationships: emotion
recognition tasks. Near-misses: awareness of one's own emotions; how strongly one feels.

**Search log.** PubMed: borderline personality and emotion recognition meta-analyses (4 hits); neuroticism
with emotion recognition or attention to emotion (3 hits, nothing usable); the psychopathy emotion-recognition
meta-analysis by title. Europe PMC: `TITLE:("emotion recognition" OR "facial affect" OR "facial expression*")
AND TITLE:(psychopath* OR "callous") AND TITLE:(meta-analy*)` (0 hits); `("PID-5" OR "Personality Inventory
for DSM-5") AND TITLE:(alexithymia)` (5 hits).

**Sources.**

- Emotional Lability, read through borderline personality disorder (the code cites McCrae & Costa 1989 and
  Gore & Widiger 2013; the first says nothing on this in its abstract). Daros 2013 (abstract, 10 studies):
  patients "were less accurate than controls in recognizing facial displays of anger and disgust, although
  their most pronounced deficit was in correctly identifying neutral (no emotion) facial expressions"; they
  "may misattribute emotions to faces depicting neutral expressions". Mitchell 2014 (abstract, 25 studies):
  "consistent evidence supporting a negative response bias to neutral and ambiguous facial expressions in
  patients… no significant recognition impairments… for any negative emotion". So the evidence is for seeing
  emotion where there is none, not for greater accuracy. Derks 2017 (abstract): lower awareness of one's own
  emotions, a near-miss.
- Callousness. Dawel 2012 (abstract, 26 studies): emotion-recognition impairments in psychopathy. That is
  about emotions, not about noticing relationships, so it is a near-miss for `relationshipBias`.
- Restricted Affectivity: audit 2 saw the abstract of Trevisan 2019; the code calls the step to the facet a
  design choice, and no facet link to alexithymia was seen here.
- Separation Insecurity: nothing searched; Mikulincer & Shaver 2003 is CB.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveExtractionBias.relationshipBias.callousness` | unsourced | Near-miss only (emotion recognition in psychopathy). |
| `deriveExtractionBias.affectSensitivity.emotionalLability` | published finding (direction only) | Clinical group; two meta-analysis abstracts; the finding is a bias to read emotion into neutral faces. Link from the diagnosis to the facet not seen. Under a strict reading of the mapping rule this is unsourced. |
| `deriveExtractionBias.affectSensitivity.restrictedAffectivity` | published finding (direction only) | On the audit's reading of one abstract; facet link not seen. |
| `deriveExtractionBias.relationshipBias.separationInsecurity` | unsourced | Not searched. |

#### 2.4.15 Habituation: novelty threshold and repetition tolerance

**What the outputs do.** A stimulus met more often than the tolerance while still above the novelty threshold
counts as a failure to habituate (read by the search budget only).

**Human measure.** Boredom proneness and tolerance of repetition. Near-miss: physiological habituation
(covered in the habituation note).

**Search log.** Europe PMC: `TITLE:(boredom) AND TITLE:(conscientiousness OR "Big Five" OR personality) AND
TITLE:(proneness OR meta-analy*)` (0 hits); `TITLE:("boredom proneness") AND TITLE:("big five" OR
"five-factor" OR personality OR conscientiousness OR HEXACO)` (0 hits); the boredom-proneness query in 2.3.2.
PubMed: boredom proneness and the Big Five (0 hits). OpenAlex: "boredom proneness Big Five conscientiousness
neuroticism" (nothing usable).

**Sources.** Watt & Vodanovich 1992 (abstract, 381 undergraduates): boredom proneness with impulsivity
r = .56. Boredom proneness is a near-measure of low tolerance for repetition. Nothing was found for
conscientiousness, autonomy, perfectionism or anxiety. Stahl 2015 is CB.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `deriveHabituationConfig.repetitionTolerance.impulsivity` | unsourced | Near-measure in the term's direction (boredom proneness, one abstract). |
| `deriveHabituationConfig.repetitionTolerance.ruleFollowing` | unsourced | Three queries, nothing found. |
| `deriveHabituationConfig.repetitionTolerance.autonomy` | unsourced | Not searched. |
| `deriveHabituationConfig.repetitionTolerance.rigidPerfectionism` | unsourced | Not searched; cited source CB. |
| `deriveHabituationConfig.noveltyThreshold.riskTaking` | unsourced | Not searched; the code calls it a design choice. |
| `deriveHabituationConfig.noveltyThreshold.anxiousness` | unsourced | Not searched here; the habituation note covers the cited studies. |

#### 2.4.16 Coping composites

**What the outputs do.** Starting tendencies for eight ways of coping.

**Human measure.** Coping questionnaires (COPE and similar), which is what the cited meta-analysis used.

**Search log.** PubMed: title look-up for Connor-Smith & Flachsbart 2007 (the full text could not be
reached). Europe PMC: `("PID-5" OR "Personality Inventory for DSM-5") AND ("Brief COPE" OR "COPE inventory" OR
"coping strategies") AND TITLE:(coping)` (3 hits; Sica 2021 read in full).

**Sources.**

- Connor-Smith & Flachsbart 2007 (abstract, 165 samples, N = 33,094): "Extraversion and Conscientiousness
  predicted more problem-solving and cognitive restructuring, Neuroticism less. Neuroticism predicted
  problematic strategies like wishful thinking, withdrawal, and emotion-focused coping but, like
  Extraversion, also predicted support seeking." The abstract does not mention Openness, Agreeableness,
  acceptance, confrontation, suppression or disengagement. The figure N = 33,094 in the code comment matches.
- Sica 2021 (full text, N = 633, PID-5 domains): avoidance strategies correlate .27 to .37 with all five
  domains; problem-focused strategies -.23 with Disinhibition and -.22 with Detachment; social support -.26
  with Detachment, .23 with Negative Affect, .05 (not significant) with Antagonism.

**Mapping.** The composites are weak stand-ins (2.1): conscientiousness is half an axis and half low
Impulsivity (-.38); the "openness" composite is not openness.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `planfulTendency.conscientiousnessComposite` | published finding (direction only) | Abstract, by composite proxy; the domain-level full text agrees (Disinhibition -.23). |
| `avoidanceTendency.neuroticismComposite` | published finding (direction only) | Abstract (withdrawal, wishful thinking); full text agrees, though avoidance rose with every domain, not only Negative Affect. |
| `supportSeekingTendency.agreeablenessComposite+extraversionComposite` | contested | Extraversion part supported (abstract; Detachment -.26). Agreeableness part not in the abstract and null at domain level (.05). The abstract and the full text both have Neuroticism raising support seeking, which the term leaves out. |
| `reinterpretationTendency.opennessComposite` | unsourced | The abstract gives Extraversion and Conscientiousness, not Openness, for cognitive restructuring; and the composite is not openness. |
| `acceptanceTendency.neuroticismComposite` | unsourced | Not in the abstract; full text not reachable. |
| `confrontationTendency.extraversionComposite+conscientiousnessComposite` | unsourced | Same. |
| `disengagementTendency.neuroticismComposite+conscientiousnessComposite` | unsourced | Same. The nearest thing seen is avoidance with Disinhibition .37 and Negative Affect .29 (Sica 2021). |
| `disengagementTendency.irresponsibility` | unsourced | The code's claim ("low C -> disengagement coping") is not in the abstract. Mapping is good (Irresponsibility with Conscientiousness -.61). |
| `suppressionTendency.neuroticismComposite+ruleFollowing` | unsourced | Not in the abstract. See also 2.4.9: conscientiousness goes with less suppression in another meta-analysis abstract. |

(All ids in this table start with `deriveCopingDefaults.`)

#### 2.4.17 Effort pool

**What the outputs do.** The size of the effort budget and how fast it refills.

**Human measure.** Willingness to spend effort: effort-for-reward tasks, persistence, physiological indices
of effort. Near-miss: questionnaires about self-control answered by the same person who rated their own
conscientiousness.

**Search log.** Europe PMC: `TITLE:(conscientiousness) AND TITLE:(effort OR persistence OR grit) AND
TITLE:(meta-analy* OR task OR behavioral)` (0 hits); `TITLE:(anhedonia OR depression) AND TITLE:(effort) AND
TITLE:(meta-analy*)` (0 hits); `TITLE:(anhedonia) AND TITLE:("effort") AND TITLE:(reward OR expenditure OR
"decision-making" OR "decision making")` (18 hits); `TITLE:(perfectionism) AND TITLE:(persistence OR effort OR
"task persistence")` (8 hits). PubMed: an effort-based decision-making meta-analysis query (0 hits). OpenAlex:
"conscientiousness cognitive effort discounting willingness to exert effort need for cognition"; title
look-ups for the perfectionism meta-analyses. Full text read: Kührt 2021.

**Sources.**

- Conscientiousness. Kührt 2021 (full text, N = 613 and 244): "Second-order cognitive effort investment was
  substantially related with conscientiousness, r = 0.65" (Study 1; r = 0.56 in Study 2). Questionnaires on
  both sides.
- Anhedonia. Mehrhof & Nord 2025 (abstract, N = 994): impaired effort-based decision-making related to apathy
  and anhedonia. Wen 2024 (cited) is CB.
- Rigid Perfectionism. Against, on a physiological index: Harper 2016 (abstract, n = 111): "Contrary to
  predictions, individual differences in perfectionism did not moderate cardiac reactivity". Near-miss for:
  Kim 2025 (abstract, 31 studies): perfectionistic strivings with sport performance r+ = .21; performance is
  not effort. Philp 2012 (cited) is CB.
- Depressivity: audit 2 saw the abstract of Pillny 2026. Irresponsibility: audit 2 saw N = 66,807 in the
  abstract of Credé 2017. Neither was re-read. Distractibility: Esterman & Rothlein 2019 is CB.
- Recovery rate: nothing searched.

**Verdicts.**

| Term | Verdict | Basis |
|---|---|---|
| `derivePoolConfig.maxEffort.conscientiousnessComposite` | published finding (direction only) | Full text, questionnaire level only; the composite is a weak stand-in (2.1). |
| `derivePoolConfig.recoveryRate.conscientiousnessComposite` | unsourced | Not searched. |
| `derivePoolConfig.maxEffort.anhedonia` | published finding (direction only) | Same construct; one abstract on task behaviour. |
| `derivePoolConfig.maxEffort.rigidPerfectionism` | unsourced | One null on a physiological effort index (abstract); the supporting evidence is about performance. |
| `derivePoolConfig.maxEffort.irresponsibility` | published finding (direction only) | On the audit's reading of one abstract; by proxy (-.61). Not re-read. |
| `derivePoolConfig.maxEffort.depressivity` | published finding (direction only) | On the audit's reading of one abstract (patients). Not re-read. |
| `derivePoolConfig.maxEffort.distractibility` | unsourced | Not searched; cited source CB. |

#### 2.4.18 Jungian function tables

**What the terms are.** Every place where the eight function weights set an output: the three capacity
bases, the domain-weight table, the function parts of three appraisal weights, the two extraction biases and
the connective bias.

**Human measure.** Scores on a Jungian type indicator against cognitive ability, emotional sensitivity or
relational focus.

**Search log.** PubMed look-up for McCrae & Costa 1989 only.

**Sources.** McCrae & Costa 1989 (abstract, 468 adults): "there was no support for the view that the MBTI
measures truly dichotomous preferences or qualitatively distinct types… the four MBTI indices did measure
aspects of four of the five major dimensions of normal personality." The abstract gives no correlations, so
the code's "r ~ .3, not checked" stays unchecked, and nothing in it concerns the eight functions as separate
quantities.

**Verdicts.** All nine census rows that end in `.functions` (`deriveCapacity` x3, `derivePersonality`,
`deriveAppraisalWeights` x3, `deriveExtractionBias` x2; `deriveGraphStructure.connectiveBias.functions` is in
2.3.5): **unsourced**. One abstract seen; not searched further. The link from thinking and feeling
preferences to Agreeableness, which `relationshipWeight.functions` relies on, is plausible from that abstract
but its size and sign were not seen.

### 2.5 Things noticed along the way

These are observations for whoever builds the register. None is a recommendation about a value.

1. **The "openness" composites are not openness, and there are two of them.** Section 2.1 gives the numbers.
   Every citation of an openness finding for these terms is a citation about a different measure. The two
   definitions differ (one has Risk Taking, the other Intimacy Avoidance), so the same word in two stages
   means two things.
2. **The conscientiousness composite is weak.** Half of it is an axis that matches no published scale, and
   the other half (low Impulsivity) correlates -.38 with Conscientiousness in the one table read.
   Irresponsibility (-.61) and Distractibility (-.58) are closer but are not in the composite.
3. **The restored outputs have no reader.** Reward profile, expression styles, inference style and domain
   modulation cannot be tested in the scripted pipeline (step 4 of the process) until something reads them.
   The same holds for the derived `minSimilarity` and `retrievalMode`.
4. **One self-standards weight drives two branches that the evidence separates.** The single study seen has
   perfectionistic striving with more shame after failure and more pride after success. The engine's
   strictness makes shame stronger and pride weaker together.
5. **The rule-following maps for reappraisal and suppression run against the one meta-analysis abstract
   seen**, if rule following is conscientiousness as the code says. If the axis is meant as rigidity rather
   than conscientiousness, the comment that equates the two is what needs changing.
6. **Emotional Lability and Anxiousness raise negative emotion in two places**: through `urgencyWeight` in
   goal appraisal and through `negativeReactivity` in event appraisal (`ReactivityGain`, applied in
   `AppraisalTickParticipant`). Whether goal emotions also pass through the gain was not traced. If they do,
   the same trait acts twice in one process, which is one of the project's grounds for removing a term.
7. **The search-budget interaction terms use raw composite scores**, not scores centred at 0.5, so a
   character with every facet at neutral still gets a shift from them. This is a property of the code, not
   of the evidence.
8. **Three citations are about a different measure from what the term does**: negative urgency (rash action)
   for a weight that scales felt distress; rejection sensitivity for a weight that scales pity; delay
   discounting for how long old cases count.
9. **The code's summary of Mehrabian 1996 ("trait anxiety = -P +A -D") was not confirmed**, and the one
   abstract read from that author in that year finds no dominance component for that trait.
10. **Design-document notation.** The affinity-profile design states facet coefficients as the largest shift
    at a facet score of 1.0; the code states them per unit of facet score. They are the same numbers, but a
    register entry should say which convention it uses.

---

## 3. Register feed: one row per census term

One row for each of the 218 census rows in 1.3, in the same order. "Label" follows the rules in 0.2 and never covers a
coefficient. "Key source" names the most relevant source that was seen and says how much of it was seen;
"none" means nothing relevant was seen in this session. Rows marked "covered elsewhere" belong to the
companion notes and were not searched here. A row whose id has braces stands for several ids that share
the verdict.

| Term id | Label | Key source and what was seen | Note |
|---|---|---|---|
| `deriveCapacity.relationalComplexity.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveCapacity.associativeReach.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveCapacity.workingMemorySpan.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveCapacity.workingMemorySpan.impulsivity` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveCapacity.associativeReach.anxiousness` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveCapacity.workingMemorySpan.depressivity` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveCapacity.workingMemorySpan.distractibility` | published finding (direction only) | Alderson 2013 (abstract; meta-analysis, 38 studies) | Clinical group (adult ADHD). The step from ADHD to the facet is the code's own; no published link found (2.4.11). |
| `deriveCapacity.workingMemorySpan.cognitivePerceptualDysregulation` | unsourced | Steffens 2018 (abstract; meta-analysis) | Near-measure null: positive schizotypy not related to updating. Cited Siddi 2017 is CB (2.4.11). |
| `deriveCapacity.associativeReach.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `derivePersonality.domainWeights.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveMoodBaseline.pleasure.riskAppetite` | unsourced | none | Not searched; code says "Magnitudes are not empirical" (2.4.7). |
| `deriveMoodBaseline.arousal.socialOrient` | unsourced | none | Not searched; axis matches no published scale (2.4.7). |
| `deriveMoodBaseline.dominance.autonomy` | unsourced | none | Not searched (2.4.7). |
| `deriveMoodBaseline.pleasure.riskTaking` | contested | Ravert 2013 (abstract, N = 8,020) | Sensation seeking goes with more well-being overall but its intensity part with less; facet unrelated to Neuroticism and Extraversion in the facet table (2.4.7). |
| `deriveMoodBaseline.arousal.emotionalLability` | published finding (direction only) | Mehrabian 1996, Australian Journal of Psychology (abstract) | By the weak proxy (Neuroticism .51). Nothing specific to lability (2.4.7). |
| `deriveMoodBaseline.dominance.withdrawal` | published finding (direction only) | Mehrabian 1996, Australian Journal of Psychology (abstract) | By proxy (Extraversion -.67). Interpersonal near-measure shows mostly coldness (Wright 2012, full text) (2.4.7). |
| `deriveMoodBaseline.pleasure.anhedonia` | published finding (direction only) | Kerns 2008 (abstract) | Same construct (social anhedonia); less intense positive affect (2.4.7). |
| `deriveMoodBaseline.arousal.anhedonia` | unsourced | Kerns 2008 (abstract) | The only result seen is a null: no specific decrease in high-arousal emotion. Not read in full (2.4.7). |
| `deriveMoodBaseline.pleasure.depressivity` | published finding (direction only) | Mader 2023 (full text: Results) | By proxy (Neuroticism .65): neuroticism with lower mean positive emotion, b = -0.24 (2.4.7). |
| `deriveMoodBaseline.dominance.depressivity` | published finding (direction only) | Wetherall 2019 (abstract; review of 70 studies) | Near-measure (perceived social rank); 89% of studies cross-sectional (2.4.7). |
| `deriveMoodBaseline.arousal.separationInsecurity` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveMoodBaseline.arousal.attentionSeeking` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveMoodBaseline.pleasure.anxiousness` | published finding (direction only) | Mehrabian 1996, Australian Journal of Psychology (abstract) | By proxy (Neuroticism .70). The paper the code appears to cite was not read (2.4.7). |
| `deriveMoodBaseline.arousal.anxiousness` | published finding (direction only) | Mehrabian 1996, Australian Journal of Psychology (abstract) | By proxy (Neuroticism .70) (2.4.7). |
| `deriveMoodBaseline.dominance.anxiousness` | unsourced | Mehrabian 1996, Australian Journal of Psychology (abstract) | The one abstract seen reports no dominance component for emotional stability (a null). Cited claim not confirmed (2.4.7). |
| `deriveCuriosity.STRUCTURAL.autonomy` | unsourced | none | No human measure found for the three kinds of curiosity question (2.4.12). Not searched. |
| `deriveCuriosity.QUALITY.ruleFollowing` | unsourced | Gärtner 2024 (abstract) | No human measure found for the three kinds of curiosity question (2.4.12). Near-measure in direction: need for closure with Conscientiousness. |
| `deriveCuriosity.CENTRALITY.socialOrient` | unsourced | none | No human measure found for the three kinds of curiosity question (2.4.12). Not searched. |
| `deriveCuriosity.STRUCTURAL.withdrawal` | unsourced | Jach 2024 (full text: abstract, Results; N = 820) | No human measure found for the three kinds of curiosity question (2.4.12). Near-measure points the other way if structural curiosity is uncertainty-driven seeking (extraversion a negative predictor). |
| `deriveCuriosity.QUALITY.impulsivity` | unsourced | none | No human measure found for the three kinds of curiosity question (2.4.12). Not searched. |
| `deriveCuriosity.CENTRALITY.riskTaking` | unsourced | Jach 2024 (full text) | No human measure found for the three kinds of curiosity question (2.4.12). Thrill seeking predicted more random, less uncertainty-driven seeking; bearing on centrality unclear. |
| `deriveCuriosity.{STRUCTURAL,QUALITY,CENTRALITY}.anhedonia` | unsourced | none (Silvia 2006 is CB) | No human measure found for the three kinds of curiosity question (2.4.12). Not searched. |
| `deriveCbrStrategy.minSimilarity.ruleFollowing` | unsourced | none | No human measure identified; not searched beyond the discounting literature (2.4.13). No reader. |
| `deriveCbrStrategy.temporalDecayDays.riskAppetite` | unsourced | none | No human measure identified; not searched beyond the discounting literature (2.4.13). |
| `deriveCbrStrategy.retrievalMode.ruleFollowing` | unsourced | none | No human measure identified; not searched beyond the discounting literature (2.4.13). No reader. |
| `deriveCbrStrategy.minSimilarity.impulsivity` | unsourced | none | No human measure identified; not searched beyond the discounting literature (2.4.13). No reader. |
| `deriveCbrStrategy.temporalDecayDays.riskTaking` | unsourced | none | No human measure identified; not searched beyond the discounting literature (2.4.13). |
| `deriveCbrStrategy.temporalDecayDays.anhedonia` | unsourced | none (Pulcu 2014 is CB) | No human measure identified; not searched beyond the discounting literature (2.4.13). Cited source is about delay discounting, a different measure. |
| `deriveCbrStrategy.temporalDecayDays.irresponsibility` | unsourced | none (Manning 2014: page showed a captcha) | No human measure identified; not searched beyond the discounting literature (2.4.13). Cited source is about delay discounting, a different measure. |
| `deriveSocialCognition.trustFormationRate.socialOrient` | unsourced | Thielmann 2020 (abstract) | Abstract names no trait; Costa & McCrae 1992 is CB (2.4.8). |
| `deriveSocialCognition.trustFormationRate.suspiciousness` | published finding (direction only) | Bellucci 2025 (full text: Methods, Results; N = 54); Kazinka 2025 (full text; 69 participants) | Same construct (paranoid ideation). One model parameter in Bellucci points the other way; close to contested (2.4.8). |
| `deriveSocialCognition.conflictInterpretation.conflictMode` | unsourced | none | Two queries, nothing usable; Thomas 1992 not read (2.4.8). |
| `deriveHabitDefaults.habitThreshold.impulsivity` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabitDefaults.arousalOnset.anxiousness` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveRewardProfile.feedbackSpeed.riskAppetite` | contested | MacKillop 2016 (full text); Cyders & Coskunpinar 2011 (abstract) | Sensation seeking and delay tasks: r = 0.131 against "no meaningful associations". Axis reading is the code's own. No reader (2.3.1). |
| `deriveRewardProfile.feedbackSpeed.ruleFollowing` | contested | Yeh 2021 (full text, N = 1,206); Mahalingam 2014 (abstract, N = 5,888) | Conscientiousness and discounting: null of -.03 against r = -.09. Axis reading is the code's own. No reader (2.3.1). |
| `deriveRewardProfile.feedbackSpeed.impulsivity` | published finding (direction only) | Keidel 2021 (full text, review); Cyders & Coskunpinar 2011 (abstract) | Same construct; every size seen is near r = .10 and two full texts call the link weak. No reader (2.3.1). |
| `deriveRewardProfile.feedbackSpeed.rigidPerfectionism` | unsourced | Wainwright 2020 (abstract, n = 206) | One abstract-level null on delay discounting; questionnaires point both ways. No reader (2.3.1). |
| `deriveRewardProfile.feedbackSpeed.riskTaking` | contested | MacKillop 2016 (full text); Zheng 2019 (abstract); Cyders & Coskunpinar 2011 (abstract) | Sensation seeking and delay tasks: r = 0.131 against two nulls. No reader (2.3.1). |
| `deriveRewardProfile.feedbackSpeed.score` | engineering choice | none | Equal thirds of an existing score (2.3.1). |
| `deriveRewardProfile.noveltyDemand.riskAppetite` | published finding (direction only) | Moraleda-Barreno 2018 (abstract, n = 110 patients) | Only under the code's reading of the axis as the same trait as Risk Taking. No reader (2.3.2). |
| `deriveRewardProfile.noveltyDemand.riskTaking` | published finding (direction only) | Moraleda-Barreno 2018 (abstract, n = 110 patients) | Facet against a sensation-seeking scale; clinical sample. No reader (2.3.2). |
| `deriveRewardProfile.noveltyDemand.impulsivity` | unsourced | Watt & Vodanovich 1992 (abstract); MacKillop 2016 (full text) | Near-measure in direction (boredom proneness r = .56); three sources treat impulsivity and sensation seeking as separate traits. No reader (2.3.2). |
| `deriveRewardProfile.noveltyDemand.withdrawal` | published finding (direction only) | Gocłowska 2018 (abstract); Barchi-Ferreira & Osório 2022 (full text) | By proxy, two steps (Withdrawal with Extraversion -.67; novelty seeking with extraversion). No reader (2.3.2). |
| `deriveRewardProfile.noveltyDemand.anxiousness` | contested | Lloyd 2024 (full text, systematic review) | Exploration tasks: three studies positive, three negative, by task type. Nothing on the questionnaire measure. No reader (2.3.2). |
| `deriveRewardProfile.noveltyDemand.score` | engineering choice | none | Equal thirds of an existing score (2.3.2). |
| `deriveRewardProfile.masterySatisfaction.ruleFollowing` | unsourced | Payne 2007 (abstract) | No trait-specific value in the abstract. No reader (2.3.3). |
| `deriveRewardProfile.masterySatisfaction.rigidPerfectionism` | contested | Stoeber, Kempe & Keogh 2008 (abstract, N = 67); Ståhlberg 2020 (abstract) | Striving side: more pride and mastery goals; concern side: less pride, avoidance goals. Facet not split. No reader (2.3.3). |
| `deriveRewardProfile.masterySatisfaction.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveRewardProfile.masterySatisfaction.impulsivity` | unsourced | none | Not searched. No reader (2.3.3). |
| `deriveRewardProfile.masterySatisfaction.score` | engineering choice | none | Equal thirds of an existing score (2.3.3). |
| `deriveGraphStructure.connectiveBias.functions` | unsourced | Christensen 2018 (abstract); McCrae & Costa 1989 (abstract) | Near-measure: Openness and semantic-network structure. Step from functions to Openness not seen (2.3.5). |
| `deriveGraphStructure.connectiveBias.withdrawal` | unsourced | McCrae & Costa 1989 (abstract) | Cited sources do not address it in what was seen; Withdrawal with Openness only -.16 (2.3.5). |
| `deriveGraphStructure.inferenceStyle.connectiveBias` | engineering choice | none | Cut points on an existing number; no reader (2.3.5). |
| `deriveExtractionBias.relationshipBias.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveExtractionBias.affectSensitivity.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveExtractionBias.relationshipBias.callousness` | unsourced | Dawel 2012 (abstract) | Near-miss only: emotion recognition in psychopathy, not relationship noticing. Blair 2005 is CB (2.4.14). |
| `deriveExtractionBias.affectSensitivity.emotionalLability` | published finding (direction only) | Daros 2013 (abstract; 10 studies); Mitchell 2014 (abstract; 25 studies) | Clinical group (borderline personality disorder): a bias to read emotion into neutral faces, not greater accuracy. Diagnosis-to-facet link not seen; unsourced on a strict reading (2.4.14). |
| `deriveExtractionBias.relationshipBias.separationInsecurity` | unsourced | none | Not searched; cited source CB (2.4.14). |
| `deriveExtractionBias.affectSensitivity.restrictedAffectivity` | published finding (direction only) | Trevisan 2019 (abstract seen by audit 2; not re-read) | Alexithymia finding; step to the facet is called a design choice in the code and no facet link was seen (2.4.14). |
| `deriveExtractionBias.affectSensitivity.cognitivePerceptualDysregulation` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveAppraisalWeights.fearOnsetThreshold.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveAppraisalWeights.urgencyWeight.functions` | unsourced | McCrae & Costa 1989 (abstract) | No finding seen for function weights and this output; one abstract read, not searched further (2.4.18). |
| `deriveAppraisalWeights.relationshipWeight.functions` | unsourced | McCrae & Costa 1989 (abstract) | The abstract gives no correlations; the code's "r ~ .3" stays unchecked (2.4.18). |
| `deriveAppraisalWeights.fearOnsetThreshold.riskAppetite` | published finding (direction only) | Lissek 2005 (abstract; n not seen) | Only under the code's reading of the axis as low harm avoidance or sensation seeking (2.4.2). |
| `deriveAppraisalWeights.selfStandardsStrictness.ruleFollowing` | contested | Fayard 2012 (abstract) | Conscientiousness: less guilt experienced, more guilt proneness. Axis reading is the code's own (2.4.5). |
| `deriveAppraisalWeights.otherStandardsStrictness.ruleFollowing` | unsourced | none | Not searched (2.4.5). |
| `deriveAppraisalWeights.relationshipWeight.socialOrient` | unsourced | none | Not searched (2.4.4). |
| `deriveAppraisalWeights.otherStandardsStrictness.socialOrient` | unsourced | none | Not searched (2.4.5). |
| `deriveAppraisalWeights.fearOnsetThreshold.anxiousness` | published finding (direction only) | Bar-Haim 2007 (abstract; 172 studies); Sep 2019 (abstract; 18 studies) | Same construct. Near-measures of a threshold: attention bias d = 0.45; fear generalisation r = .19 (2.4.2). |
| `deriveAppraisalWeights.fearOnsetThreshold.emotionalLability` | unsourced | none | Nothing specific to lability; weak Neuroticism proxy (.51) (2.4.2). |
| `deriveAppraisalWeights.fearOnsetThreshold.depressivity` | unsourced | Bylsma 2008 (abstract) | Nothing for it; a near-measure in patients points the other way (reduced negative reactivity, d = -.25) (2.4.2). |
| `deriveAppraisalWeights.fearOnsetThreshold.riskTaking` | published finding (direction only) | Lissek 2005 (abstract; n not seen) | Sensation seeking and fear-potentiated startle; facet link from one abstract (Moraleda-Barreno 2018) (2.4.2). |
| `deriveAppraisalWeights.urgencyWeight.emotionalLability` | published finding (direction only) | Wenzel 2026 (abstract); Mader 2023 (full text) | By the weak proxy (.51), for stronger negative emotion. Cited "negative urgency" is a different measure (2.4.6). |
| `deriveAppraisalWeights.urgencyWeight.impulsivity` | unsourced | Moraleda-Barreno 2018 (abstract) | Facet is linked to the urgency scale (rash action), not to felt distress, which is what the weight scales (2.4.6). |
| `deriveAppraisalWeights.urgencyWeight.anxiousness` | published finding (direction only) | Wenzel 2026 (abstract); Mader 2023 (full text) | By proxy (.70), for stronger negative emotion (2.4.6). |
| `deriveAppraisalWeights.relationshipWeight.callousness` | published finding (direction only) | Waller 2020 (abstract; meta-analysis) | Same construct, children and adolescents: empathy rho = -.57 (magnitude for the construct, not the facet) (2.4.4). |
| `deriveAppraisalWeights.relationshipWeight.separationInsecurity` | contested | Kural & Kovács 2022 (abstract, 1,000 adults); Xu 2022 (abstract; meta-analysis, youth) | Attachment anxiety with more empathic concern in two abstracts; a null in a youth meta-analysis. Facet link not seen; cited source measures rejection sensitivity (2.4.4). |
| `deriveAppraisalWeights.relationshipWeight.withdrawal` | published finding (direction only) | Kural & Kovács 2022 (abstract); Migalova 2025 (full text, n = 63) | By proxy, two steps: Detachment with attachment avoidance; attachment avoidance with lower empathic concern (2.4.4). |
| `deriveAppraisalWeights.selfStandardsStrictness.rigidPerfectionism` | contested | Stoeber, Kempe & Keogh 2008 (abstract, N = 67) | More shame and guilt after failure (for); more pride after success (against the pride branch). Unwired appraisal (2.4.5). |
| `deriveAppraisalWeights.selfStandardsStrictness.irresponsibility` | contested | Fayard 2012 (abstract) | Conscientiousness and guilt point both ways; Irresponsibility with Conscientiousness -.61 (2.4.5). |
| `deriveAppraisalWeights.otherStandardsStrictness.hostility` | published finding (direction only) | Fenerdjian & Gagnon 2026 (abstract; 35 studies, N = 10,451) | Same construct (trait anger) with hostile attribution bias, r = 0.32; blame rather than strictness as such (2.4.5). |
| `deriveAppraisalWeights.otherStandardsStrictness.rigidPerfectionism` | unsourced | Schriber 2017 (abstract); Visvalingam 2024 (abstract) | Near-measure in direction (other-oriented perfectionism with contempt and hostility); facet link not seen (2.4.5). |
| `deriveAppraisalWeights.otherStandardsStrictness.suspiciousness` | published finding (direction only) | Raihani & Bell 2017 (full text: Results; N = 3,229) | Same construct (paranoid ideation) with attribution of harmful intent (2.4.5). |
| `deriveAppraisalWeights.negativeReactivity.anxiousness` | published finding (direction only) | Wenzel 2026 (abstract, N = 1,118); Mader 2023 (full text) | By proxy (.70). The full text is about mean level, not reactivity to events (2.4.3). |
| `deriveAppraisalWeights.negativeReactivity.emotionalLability` | published finding (direction only) | Wenzel 2026 (abstract); Mader 2023 (full text) | By the weaker proxy (.51); nothing specific to lability (2.4.3). |
| `deriveAppraisalWeights.negativeReactivity.hostility` | unsourced | Suls & Wan 1993 (abstract); Bettencourt 2006 (abstract) | Abstracts are on other outcomes; the one on bodily reactivity is a null with some reversals (2.4.3). |
| `deriveAppraisalWeights.negativeReactivity.depressivity` | contested | Wenzel 2026 (abstract); Bylsma 2008 (abstract) | Neuroticism proxy (.65) for; reduced negative reactivity in depressed patients against (2.4.3). |
| `deriveAppraisalWeights.positiveReactivity.anhedonia` | published finding (direction only) | Kerns 2008 (abstract); Bylsma 2008 (abstract) | Same construct and clinical group (2.4.3). |
| `deriveAppraisalWeights.positiveReactivity.withdrawal` | contested | Lucas & Baird 2004 (abstract) | Extraversion and reactivity: "only a slight reactivity effect overall"; close to a null (2.4.3). |
| `deriveHabituationConfig.habituationRate.riskAppetite` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.noveltyThreshold.riskAppetite` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.repetitionTolerance.ruleFollowing` | unsourced | none | Three boredom-proneness queries, nothing found (2.4.15). |
| `deriveHabituationConfig.repetitionTolerance.autonomy` | unsourced | none | Not searched (2.4.15). |
| `deriveHabituationConfig.habituationRate.impulsivity` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.noveltyThreshold.riskTaking` | unsourced | none | Not searched; code calls it a design choice (2.4.15). |
| `deriveHabituationConfig.repetitionTolerance.impulsivity` | unsourced | Watt & Vodanovich 1992 (abstract, 381 students) | Near-measure in direction: boredom proneness r = .56 (2.4.15). |
| `deriveHabituationConfig.habituationRate.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.repetitionTolerance.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.habituationRate.rigidPerfectionism` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.repetitionTolerance.rigidPerfectionism` | unsourced | none (Stahl 2015 is CB) | Not searched (2.4.15). |
| `deriveHabituationConfig.habituationRate.anxiousness` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveHabituationConfig.noveltyThreshold.anxiousness` | unsourced | none | Not searched here; the habituation note covers the cited studies (2.4.15). |
| `deriveHabituationConfig.domainModulation.goals` | published finding (direction only) | Kenemans 1988; Barry 2004; Bradley 2009 (abstracts) | Not a personality term. Direction "task-relevant stimuli habituate more slowly" in physiological measures; keyword mapping and 0.5 are engineering choices. No reader (2.3.6). |
| `deriveRegulationDefaults.reappraisalCapacity.conflictMode` | unsourced | none | Conflict styles: two queries, nothing usable (2.4.8, 2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.autonomy` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.ruleFollowing` | contradicted | Barańczuk 2019 (abstract; meta-analysis, N = 46,345) | Under the code's reading of the axis as conscientiousness, the abstract has conscientiousness with more reappraisal. Abstract only (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.riskAppetite` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.socialOrient` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.conflictMode` | unsourced | none | Conflict styles: two queries, nothing usable (2.4.8, 2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.socialOrient` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.riskAppetite` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.autonomy` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.ruleFollowing` | contradicted | Barańczuk 2019 (abstract; meta-analysis, N = 46,345) | Under the code's reading of the axis, the abstract has conscientiousness with less suppression. Abstract only (2.4.9). |
| `deriveRegulationDefaults.redirectTendency.conflictMode` | unsourced | none | Conflict styles: two queries, nothing usable (2.4.8, 2.4.9). |
| `deriveRegulationDefaults.redirectTendency.riskAppetite` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.redirectTendency.autonomy` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.redirectTendency.socialOrient` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.redirectTendency.ruleFollowing` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.socialRegulationTendency.socialOrient` | unsourced | none | The axis names the behaviour itself; no source (2.4.9). |
| `deriveRegulationDefaults.socialRegulationTendency.conflictMode` | unsourced | none | Conflict styles: two queries, nothing usable (2.4.8, 2.4.9). |
| `deriveRegulationDefaults.socialRegulationTendency.autonomy` | unsourced | none | Not searched; header comment says magnitudes are design heuristics (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.emotionalLability` | published finding (direction only) | Barańczuk 2019 (abstract) | By the weak proxy (.51): lower neuroticism with more reappraisal (2.4.9). |
| `deriveRegulationDefaults.socialRegulationTendency.callousness` | unsourced | Sica 2021 (full text: Table 1; N = 633) | Domain-level null: Antagonism with social-support coping .05. Nothing at facet level (2.4.9). |
| `deriveRegulationDefaults.socialRegulationTendency.withdrawal` | published finding (direction only) | Sica 2021 (full text: Table 1); Howard 2025 (abstract) | Domain level: Detachment with social-support coping -.26 (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.depressivity` | published finding (direction only) | Barańczuk 2019 (abstract) | By proxy (.65). Cited Joormann & Gotlib 2010 is CB (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.rigidPerfectionism` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveRegulationDefaults.reappraisalCapacity.separationInsecurity` | published finding (direction only) | Read 2018 (full text: Methods, Results; N = 253) | Attachment anxiety with reappraisal r = -.321 (magnitude for that construct); facet link not seen (2.4.9). |
| `deriveRegulationDefaults.reappraisalCapacity.restrictedAffectivity` | unsourced | none (Preece 2023 is CB) | Facet link to alexithymia not seen (2.4.9). |
| `deriveRegulationDefaults.suppressionCapacity.restrictedAffectivity` | unsourced | none (Gross & John 2003 is CB) | Facet link to suppression not seen (2.4.9). |
| `deriveCopingDefaults.planfulTendency.conscientiousnessComposite` | published finding (direction only) | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094); Sica 2021 (full text) | By composite proxy; domain-level full text agrees (Disinhibition -.23) (2.4.16). |
| `deriveCopingDefaults.reinterpretationTendency.opennessComposite` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | Abstract gives Extraversion and Conscientiousness, not Openness; the composite is not openness (2.4.16). |
| `deriveCopingDefaults.avoidanceTendency.neuroticismComposite` | published finding (direction only) | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094); Sica 2021 (full text) | Abstract: withdrawal and wishful thinking. In the full text avoidance rose with every PID-5 domain (2.4.16). |
| `deriveCopingDefaults.supportSeekingTendency.agreeablenessComposite+extraversionComposite` | contested | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094); Sica 2021 (full text) | Extraversion part supported; Agreeableness part not in the abstract and null at domain level; Neuroticism also raises support seeking (2.4.16). |
| `deriveCopingDefaults.acceptanceTendency.neuroticismComposite` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | Not in the abstract; full text not reachable (2.4.16). |
| `deriveCopingDefaults.confrontationTendency.extraversionComposite+conscientiousnessComposite` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | Not in the abstract; full text not reachable (2.4.16). |
| `deriveCopingDefaults.disengagementTendency.neuroticismComposite+conscientiousnessComposite` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | Not in the abstract; full text not reachable (2.4.16). |
| `deriveCopingDefaults.disengagementTendency.irresponsibility` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | The code's claim is not in the abstract; mapping is good (Conscientiousness -.61) (2.4.16). |
| `deriveCopingDefaults.suppressionTendency.neuroticismComposite+ruleFollowing` | unsourced | Connor-Smith & Flachsbart 2007 (abstract; 165 samples, N = 33,094) | Not in the abstract; another abstract has conscientiousness with less suppression (2.4.9, 2.4.16). |
| `deriveRecurringThoughtConfig.fixationThreshold.anxiousness` | unsourced | Lyon 2021 (abstract) | Seven queries; no source seen that gives the direction. Eysenck 1967 is CB (2.4.1). |
| `deriveRecurringThoughtConfig.fixationThreshold.emotionalLability` | unsourced | Lyon 2021 (abstract) | Same (2.4.1). |
| `deriveRecurringThoughtConfig.obsessionThreshold.conscientiousnessComposite` | unsourced | none (Roberts 2014 is CB) | Not searched (2.4.1). |
| `deriveRecurringThoughtConfig.ruminationThreshold.isolationComposite` | unsourced | Patrichi 2025 (abstract; meta-analysis, N = 40,641) | Near-measure in direction: loneliness with rumination r = 0.38. The composite is not a loneliness measure (2.4.1). |
| `deriveRecurringThoughtConfig.ruminationThreshold.depressivity` | unsourced | none (Nolen-Hoeksema 1991 is CB) | One query, 0 hits (2.4.1). |
| `deriveRecurringThoughtConfig.fixationThreshold.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveRecurringThoughtConfig.fixationThreshold.rigidPerfectionism` | published finding (direction only) | Xie 2019 (abstract seen by audit 2; not re-read) | Facet link to the perfectionism scales not seen (2.4.1). |
| `deriveRecurringThoughtConfig.fixationThreshold.separationInsecurity` | unsourced | none | Code calls it a design choice; not searched (2.4.1). |
| `deriveRecurringThoughtConfig.recurrenceWindow.opennessComposite` | unsourced | none (DeYoung 2015 is CB) | Not searched; the composite is not openness (2.4.1). |
| `deriveRecurringThoughtConfig.symptomWeights.arousalTrajectory.anxiousness` | unsourced | none | Not searched (2.4.1). |
| `deriveRecurringThoughtConfig.symptomWeights.valence.emotionalLability` | unsourced | none | Not searched (2.4.1). |
| `deriveRecurringThoughtConfig.symptomWeights.attentionalCapture.conscientiousnessComposite` | unsourced | none | Not searched (2.4.1). |
| `deriveExpressionStyles.triumph.grandiosity+callousness` | unsourced | none | One query, nothing read. No reader (2.3.4). |
| `deriveExpressionStyles.gloating.grandiosity+callousness+manipulativeness` | published finding (direction only) | Sharafi Zadegan 2024 (full text: Methods, Results) | Main effects only: schadenfreude with narcissism .371, psychopathy .392, Machiavellianism .357. The three-way rule and the wording are unsourced. No reader (2.3.4). |
| `deriveExpressionStyles.scheming.manipulativeness+suspiciousness` | unsourced | none | One query, nothing read. No reader (2.3.4). |
| `deriveExpressionStyles.proving-worth.grandiosity+hostility` | published finding (direction only) | Kjærvik & Bushman 2021 (abstract; 437 studies) | Main effect only: narcissism with aggression r = .26. The split by Hostility is unsourced. No reader (2.3.4). |
| `deriveExpressionStyles.gallantry.callousness+suspiciousness` | published finding (direction only) | Waller 2020 (abstract; meta-analysis) | Callousness main effect only (prosociality rho = -.66, youth). Suspiciousness part unsourced. No reader (2.3.4). |
| `deriveExpressionStyles.distrust.suspiciousness+hostility` | published finding (direction only) | Raihani & Bell 2017 (full text); Fenerdjian & Gagnon 2026 (abstract) | Both main effects (reading harmful intent). The "watchful withdrawal" branch is unsourced. No reader (2.3.4). |
| `deriveExpressionStyles.territorial.hostility+riskTaking` | unsourced | Wilson & Scarpa 2011 (abstract); Bettencourt 2006 (abstract) | Neither is about the two traits together or about pre-emptive against reactive aggression. No reader (2.3.4). |
| `deriveSearchBudgetDefaults.breadthSteepness.connectiveBias` | unsourced | Grajzel 2024 (conference abstract) | Near-measure only (openness and divergent thinking r = .20); cited sources CB (2.4.10). |
| `deriveSearchBudgetDefaults.breadthSteepness.riskTaking` | unsourced | none | Code calls it a design choice (2.4.10). |
| `deriveSearchBudgetDefaults.breadthMidpoint.connectiveBias` | unsourced | Grajzel 2024 (conference abstract) | Near-measure only; cited sources CB (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityMidpoint.opennessComposite` | unsourced | Grajzel 2024 (conference abstract) | The composite is not openness (2.1), so openness findings are about a different measure; not searched one by one (2.4.10). |
| `deriveSearchBudgetDefaults.depthMidpoint.conscientiousnessComposite` | unsourced | none (Krueger 2012 is CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.convergenceMidpoint.conscientiousnessComposite` | unsourced | Gärtner 2024 (abstract, N = 373) | Near-measure in direction: need for closure with Conscientiousness (2.4.10). |
| `deriveSearchBudgetDefaults.pathologicalThreshold.anxiousness` | unsourced | Lyon 2021 (abstract) | Seven queries; no source seen that gives the direction. Cited source CB (2.4.1). |
| `deriveSearchBudgetDefaults.pathologicalThreshold.emotionalLability` | unsourced | Lyon 2021 (abstract) | Same (2.4.1). |
| `deriveSearchBudgetDefaults.depthMidpoint.anhedonia` | published finding (direction only) | Pillny 2026 (abstract seen by audit 2; not re-read) | Patients with major depression, not the facet (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityMidpoint.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveSearchBudgetDefaults.convergenceMidpoint.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveSearchBudgetDefaults.convergenceMidpoint.rigidPerfectionism` | unsourced | none | Code calls it a design choice; not searched (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityMidpoint.rigidPerfectionism` | unsourced | none | Code calls it a design choice; not searched (2.4.10). |
| `deriveSearchBudgetDefaults.depthMidpoint.distractibility` | unsourced | none (Esterman 2014 is CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.breadthSteepness.distractibility` | unsourced | none (Esterman 2014 is CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityMidpoint.eccentricity` | unsourced | none (Carson 2003 and Wang 2018 are CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.breadthSteepness.eccentricity` | unsourced | none (Carson 2003 and Wang 2018 are CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityMidpoint.deceitfulness` | unsourced | none (Bereczkei 2014 unconfirmed, 2017 CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.depthMidpoint.deceitfulness` | unsourced | none (Bereczkei 2014 unconfirmed, 2017 CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.depthMidpoint.cognitivePerceptualDysregulation` | unsourced | none (Guralnik 2000 is CB) | Not searched (2.4.10). |
| `deriveSearchBudgetDefaults.extremePeak.anxiousness` | unsourced | Byron & Khazanchi 2011 (abstract; 59 samples) | Near-measure in direction: anxiety with lower creative performance. No citation in the code (2.4.10). |
| `deriveSearchBudgetDefaults.extremePeak.emotionalLability` | unsourced | Byron & Khazanchi 2011 (abstract) | Same near-measure, by weak proxy (2.4.10). |
| `deriveSearchBudgetDefaults.{depthPeak,convergencePeak}.conscientiousnessComposite` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{breadthPeak,lateralityPeak}.opennessComposite` | unsourced | none | The composite is not openness (2.1), so openness findings are about a different measure; not searched one by one (2.4.10). |
| `deriveSearchBudgetDefaults.amplificationThreshold.conscientiousnessComposite` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{depthDecay,convergenceDecay}.anxiousness` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{depthDecay,convergenceDecay}.conscientiousnessComposite` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{breadthDecay,lateralityDecay}.opennessComposite` | unsourced | none | The composite is not openness (2.1), so openness findings are about a different measure; not searched one by one (2.4.10). |
| `deriveSearchBudgetDefaults.lateralityDecay.impulsivity` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.depthAmplification.conscientiousnessComposite` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.depthAmplification.anxiousness` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{breadthAmplification,lateralityAmplification}.opennessComposite` | unsourced | none | The composite is not openness (2.1), so openness findings are about a different measure; not searched one by one (2.4.10). |
| `deriveSearchBudgetDefaults.convergenceAmplification.anxiousness` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.convergenceAmplification.conscientiousnessComposite` | unsourced | none | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.fatigueDepth.conscientiousnessComposite` | unsourced | none (Hockey 1997 not checked) | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.{fatigueBreadth,fatigueLat}.opennessComposite` | unsourced | none (Hockey 1997 not checked) | The composite is not openness (2.1), so openness findings are about a different measure; not searched one by one (2.4.10). |
| `deriveSearchBudgetDefaults.fatigueLat.impulsivity` | unsourced | none (Hockey 1997 not checked) | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.fatigueConv.conscientiousnessComposite` | unsourced | none (Hockey 1997 not checked) | Not searched; no human measure identified (2.4.10). |
| `deriveSearchBudgetDefaults.fatigueConv.anxiousness` | unsourced | none (Hockey 1997 not checked) | Not searched; no human measure identified (2.4.10). |
| `deriveChannelModulationDefaults.*` | covered elsewhere | see the companion notes | Not searched here. |
| `derivePoolConfig.maxEffort.conscientiousnessComposite` | published finding (direction only) | Kührt 2021 (full text: Results; N = 613 and 244) | Questionnaires on both sides (r = 0.65, 0.56 for Conscientiousness itself); the composite is a weak stand-in (2.4.17). |
| `derivePoolConfig.recoveryRate.conscientiousnessComposite` | unsourced | none | Not searched (2.4.17). |
| `derivePoolConfig.maxEffort.anhedonia` | published finding (direction only) | Mehrhof & Nord 2025 (abstract, N = 994) | Same construct; effort-based decision task. Cited Wen 2024 is CB (2.4.17). |
| `derivePoolConfig.maxEffort.depressivity` | published finding (direction only) | Pillny 2026 (abstract seen by audit 2; not re-read) | Patients, not the facet (2.4.17). |
| `derivePoolConfig.maxEffort.rigidPerfectionism` | unsourced | Harper 2016 (abstract, n = 111) | One null on a physiological effort index; the supporting evidence seen is about performance, not effort. Philp 2012 is CB (2.4.17). |
| `derivePoolConfig.maxEffort.distractibility` | unsourced | none (Esterman & Rothlein 2019 is CB) | Not searched (2.4.17). |
| `derivePoolConfig.maxEffort.irresponsibility` | published finding (direction only) | Credé 2017 (abstract seen by audit 2, N = 66,807; not re-read) | By proxy (Conscientiousness -.61) (2.4.17). |
| `deriveBeliefResistanceFactor.beliefResistanceFactor.rigidPerfectionism` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveBeliefResistanceFactor.beliefResistanceFactor.perseveration` | covered elsewhere | see the companion notes | Not searched here. |
| `deriveBeliefResistanceFactor.beliefResistanceFactor.suspiciousness` | covered elsewhere | see the companion notes | Not searched here. |

Counts by label (census rows): published finding (direction only) 44; contested 13; contradicted 2; unsourced 130; engineering choice 4; covered elsewhere 25. Total 218.

---

## 4. Terms not searched

The budget ran out before these were searched. "Not searched" means no query was run for the term's own
measure; a few have a near-measure noted in Part 2 that turned up in another search.

- **Curiosity** (`deriveCuriosity`): `STRUCTURAL.autonomy`, `CENTRALITY.socialOrient`, `QUALITY.impulsivity`
  and the three Anhedonia terms. The other three rows have only near-measures.
- **Case retrieval** (`deriveCbrStrategy`): all seven rows.
- **Axis maps**: every `conflictMode`, `autonomy`, `riskAppetite` and `socialOrient` map in
  `deriveRegulationDefaults` (conflict styles were searched twice with nothing usable; the rest not at all);
  `deriveMoodBaseline.pleasure.riskAppetite`, `.arousal.socialOrient`, `.dominance.autonomy`;
  `deriveAppraisalWeights.relationshipWeight.socialOrient`, `.otherStandardsStrictness.ruleFollowing`,
  `.otherStandardsStrictness.socialOrient`; `deriveRegulationDefaults.redirectTendency.ruleFollowing`;
  `deriveHabituationConfig.repetitionTolerance.autonomy`; `deriveSocialCognition.trustFormationRate.socialOrient`
  (one unspecific abstract only).
- **Reward profile**: `masterySatisfaction.impulsivity`; `masterySatisfaction.ruleFollowing` (one look-up).
- **Expression styles**: `triumph` and `scheming` (one query each, nothing read); every interaction and
  every phrase.
- **Recurring thought**: `obsessionThreshold.conscientiousnessComposite`; `ruminationThreshold.depressivity`
  (one query, 0 hits); `fixationThreshold.separationInsecurity`; `recurrenceWindow.opennessComposite`; the
  three symptom weights.
- **Search budget**: all peak, decay, amplification, `amplificationThreshold` and fatigue terms; the
  Distractibility, Eccentricity, Deceitfulness, Cognitive-Perceptual Dysregulation and Rigid Perfectionism
  terms; `breadthSteepness.riskTaking`; `depthMidpoint.conscientiousnessComposite`.
- **Habituation config**: `noveltyThreshold.riskTaking`, `noveltyThreshold.anxiousness`,
  `repetitionTolerance.rigidPerfectionism`.
- **Extraction bias**: `relationshipBias.separationInsecurity`; `relationshipBias.callousness` (near-miss
  only).
- **Pool**: `recoveryRate.conscientiousnessComposite`; `maxEffort.distractibility`.
- **Jungian function tables**: all nine `.functions` rows beyond one abstract, and
  `deriveGraphStructure.connectiveBias.functions` beyond two abstracts.
- **Not re-read, taken from audit 2**: the abstracts behind `fixationThreshold.rigidPerfectionism` (Xie
  2019), `depthMidpoint.anhedonia` and `maxEffort.depressivity` (Pillny 2026), `maxEffort.irresponsibility`
  (Credé 2017) and `affectSensitivity.restrictedAffectivity` (Trevisan 2019).

## 5. Not confirmed

- **No full text for most sources.** Only the open-access papers listed under "Read in full text" in 2.2
  were read in full. Every other source was read as an abstract, so its direction is as the abstract states
  it and its numbers are only those the abstract gives. This includes the meta-analyses that carry most
  weight here: Connor-Smith & Flachsbart 2007, Barańczuk 2019, Bar-Haim 2007, Waller 2020, Kjærvik & Bushman
  2021, Fenerdjian & Gagnon 2026, Patrichi 2025, Xu 2022, Daros 2013, Mitchell 2014, Alderson 2013, Steffens
  2018, Bylsma 2008, Sep 2019, Cyders & Coskunpinar 2011.
- **Record only, nothing read:** Stoeber 2014 (perfectionism and the DSM-5 traits; the one paper that could
  settle what the Rigid Perfectionism facet measures); Mehrabian 1996 (Current Psychology), which the mood
  baseline appears to cite; Mehrabian 1997; Ravert & Donnellan 2020; Aluja, García & García 2003; Acar & Sen
  2013; Kashdan 2018; Grajzel, Acar & Singer 2023; Bagby 2026; Manning 2014.
- **Citations in the code that audit 2 has as bibliographic records and that were not read here:** Blair
  2005; Hewitt & Flett 1991; Kuppens 2007; Crick & Dodge 1994; Larsen & Ketelaar 1991; Carver & White 1994;
  Cloninger 1987; Zuckerman 1994; Gray & McNaughton 2000; Whiteside & Lynam 2001; Cyders & Smith 2008; Downey
  & Feldman 1996; Gross & John 2003; Rimé 2009; Preece 2023; Joormann & Gotlib 2010; Costa & McCrae 1992;
  Thomas 1992 (not in the audit); Gore & Widiger 2013; Davis & Nolen-Hoeksema 2000; Eysenck 1967;
  Nolen-Hoeksema 1991; Roberts 2014; DeYoung 2015; Krueger 2012; Esterman 2014; Esterman & Rothlein 2019;
  Carson 2003; Wang 2018; Bereczkei 2014 and 2017; Guralnik 2000; Hockey 1997; Silvia 2006; Pulcu 2014;
  Martinussen 2005; Siddi 2017; Stahl 2015; Philp 2012; Wen 2024; Meehl 1975; Germans & Kring 2000; Seligman
  1975; Mikulincer & Shaver 2003; McAdams 2001; Paulhus & Williams 2002; Mischel & Shoda 1995; Patrick,
  Fowles & Krueger 2009. A `published finding` label above never rests on one of these.
- **Facet-level links not seen** (2.1): Rigid Perfectionism to the perfectionism scales; Distractibility to
  ADHD; Cognitive-Perceptual Dysregulation to schizotypy; Emotional Lability to borderline diagnosis;
  Restricted Affectivity to alexithymia; Separation Insecurity to attachment anxiety; Suspiciousness to
  paranoid ideation scales; Grandiosity, Callousness and Manipulativeness to the dark-triad scales (one
  abstract without numbers); Risk Taking and Impulsivity to sensation seeking and urgency (one abstract,
  clinical sample).
- **The facet by Big Five table is from one sample** (Barchi-Ferreira & Osório 2022: 730 Brazilian adults,
  short NEO, floor effects on most items). No second facet-level table could be read; the domain-level
  values agree with a second full text (Thimm 2016).
- **Gómez-Bujedo 2020:** the sign of the Disinhibition and discounting correlation differs between Table 1
  (-.216) and the abstract (.215); the scoring direction could not be settled.
- **MacKillop 2016:** Table 2 is an image and was not read.
- **Lissek 2005:** sample size not in the abstract.
- **Whether goal emotions pass through the reactivity gain** (2.5, item 6) was not traced in the code.

## 6. Blocked hosts that would have helped, and access incidents

**Hosts the proxy refused** (not retried):

- `idp.nature.com` (www.nature.com article pages redirect through it) and `idp.springer.com`
  (link.springer.com likewise): no Nature or Springer full text through the browser.
- `linkinghub.elsevier.com` (doi.org sends Elsevier DOIs there), and `www.sciencedirect.com` returned 403:
  no Elsevier full text. This blocked Barańczuk 2019, Stoeber 2014, Stoeber, Kempe & Keogh 2008, Waller 2020,
  Bylsma 2008, Aldao 2010, Wetherall 2019, Kural & Kovács 2022 and Sep 2019.
- `challenges.cloudflare.com`: core.ac.uk and the europepmc.org web pages showed a challenge that could not
  load, so neither was used through the browser. Europe PMC was used through its REST service
  (www.ebi.ac.uk) instead, which serves open-access full text only.
- Open repositories holding accepted manuscripts of papers that mattered here: `kar.kent.ac.uk` (Stoeber
  2014; Stoeber, Kempe & Keogh 2008), `eprints.leedsbeckett.ac.uk` (Hill 2018), `repositorio.uam.es`,
  `libres.uncg.edu`, `repository.essex.ac.uk`.
- OSF file hosts `files.osf.io`, `files.au-1.osf.io`, `api.osf.io` (preprints and supplementary tables).
- Asset and analytics hosts refused while pages loaded, with no effect on the work: `cdn.ncbi.nlm.nih.gov`,
  `www.google.com`, `www.gstatic.com`, `sdfestaticassets-us-east-1.sciencedirectassets.com`,
  `www.googletagmanager.com`, `bam.nr-data.net`, `js-agent.newrelic.com`.

**Access incidents.**

- pmc.ncbi.nlm.nih.gov showed a reCAPTCHA on the first article page (Manning 2014) and again later (Wright &
  Simms 2014). The site was not used through the browser after that and no attempt was made to get past the
  challenge. Open-access papers were read through the Europe PMC REST service instead.
- PubMed's programming interface returned "429 Too Many Requests" twice during a batch of abstract look-ups;
  the two look-ups were repeated once after a pause and succeeded.
- Google Scholar was not used.
- No full text was obtained from psycnet.apa.org, onlinelibrary.wiley.com, journals.sagepub.com,
  www.tandfonline.com or academic.oup.com; the papers on them were read as abstracts from PubMed, OpenAlex or
  Semantic Scholar.

**Where the saved material is.** Fetched full texts, abstracts and the search logs are in the session
scratchpad (not in the repository). Every verbatim quotation in sections 2.1 and 2.2 was checked against
those saved files after the note was drafted; one quotation was corrected.

All queries used bibliographic terms only.
