# Citation fixes for Java

From the 2026-12-12 citation audit ([`2026-12-12-citation-audit-2.md`](2026-12-12-citation-audit-2.md)).
The audit did not edit Java. Each entry gives the file and line as of 2026-12-12, the current text, a
replacement and the reason. All are comment or Javadoc changes; none changes behaviour. Paths are
relative to the repository root. `CDE` = `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/CognitiveDerivationEngine.java`.

## A. Mechanical fixes (apply as written)

**A1. Wrong author.** `CDE:383–384`

Current:
```
            // Perseveration — better set-shifting predicts more divergent thinking (Feng et al. 2026, BMC Psychology,
            // adolescents); the size is a design choice.
```
Replacement:
```
            // Perseveration — better set-shifting predicts more divergent thinking (Fischer et al. 2026, BMC Psychology
            // 14, doi:10.1186/s40359-026-04584-5; 344 adolescents); the size is a design choice.
```
Reason: the paper with this finding and sample is Fischer, Kalaivanan, Tong, … Ellefson (2026). No
author named Feng is on it. The name was introduced by the 2026-11-29 audit.

**A2. Authorship now known.** `CDE:333–335`

Current:
```
    // association: Kofler et al. (2024) report working-memory load causing inhibition errors in ADHD (the opposite
    // causal direction); a 2024 Memory study (authorship not confirmed here) links working memory to prospective
    // memory through lack of perseverance.
```
Replacement:
```
    // association: Kofler et al. (2024) report working-memory load causing inhibition errors in ADHD (the opposite
    // causal direction); Heydarloo, Issazadeghan & Soleymani (2024, Memory 33(2)) find lack of perseverance partly
    // mediates the link from working memory to prospective memory (cross-sectional).
```
Reason: the study was identified (doi:10.1080/09658211.2024.2431249); its abstract supports the clause.

**A3. Authorship now known.** `CDE:858–859`

Current:
```
            // association that was not significant (k = 3) in a 2025 meta-analysis (Ozdemir et al.; bibliographic details
            // not confirmed here). Direction and size are design choices.
```
Current (lines 856–858 as of the second check; the comment begins on the line above):
```
            // Cognitive Perceptual Dysregulation — disorganised schizotypy and difficulty identifying feelings: a positive
            // association that was not significant (k = 3) in a 2025 meta-analysis (Ozdemir et al.; bibliographic details
            // not confirmed here). Direction and size are design choices.
```
Replacement (revised after the full text was read):
```
            // Cognitive Perceptual Dysregulation — difficulty identifying feelings: Ozdemir, Xiao, Griffiths & MacBeth 2025
            // (J. Clinical Psychology 81(6)) report r = 0.32 with disorganized symptoms in schizophrenia samples, not
            // significant (k = 3, n = 2827). No schizotypy estimate is given. Direction and size are design choices.
```
Reason: bibliographic record found (doi:10.1002/jclp.23788). Full text (PMC12050105, Table 5):
"Disorganized symptoms 0.19 0.32 0.23 … k = 3, n = 2827", CI crossing zero. The population is
schizophrenia samples, so "disorganised schizotypy" was not what the meta-analysis measured.

**A4. Authorship now known.** `CDE:1146–1147`

Current:
```
            // Rigid Perfectionism — perfectionistic concerns and suppression are related over time at the group level in a
            // three-wave study (J. Personality 2026; authorship not confirmed here, and no within-person effect was found)
```
Replacement:
```
            // Rigid Perfectionism — perfectionistic concerns and suppression are related over time at the group level in a
            // three-wave study (Vois, Damian & Negru-Subtirica 2026, J. Personality; no within-person effect was found).
            // The term acts on reappraisal; the study links reappraisal to strivings, not concerns: design choice.
```
Reason: study identified (doi:10.1111/jopy.70077). Its abstract: strivings → reappraisal and concerns ↔
suppression at group level; nothing within person. The term below the comment reduces reappraisal,
which the cited finding does not cover (see B2).

## B. For the owner to decide (not mechanical)

**B1. No source.** `CDE:485` — `// Attention Seeking — HPD clinical literature`. No paper is named and
none was found for "attention seeking raises arousal baseline". Either name a source or relabel as
design choice.

**B2. Source does not support the term.** `CDE:1146–1149`, Rigid Perfectionism −0.1 on
`reappraisalCapacity`. See A4. If Rigid Perfectionism is read as perfectionistic concerns, the cited
study supports a suppression term instead; otherwise label the reappraisal term a design choice.

**B3. Claim unsupported (carried from the first audit).** `CDE:125` — "Sensation seeking habituates
faster … (Zuckerman 1994)". The book exists (review record); no source for the claim was found.
Relabel as design choice or remove the citation.

**B4. No citation and not in the standard form.** `CDE:1717` `deriveBeliefResistanceFactor` (base
0.3; Rigid Perfectionism +0.4, Perseveration +0.3, Suspiciousness +0.2; clamp [0.1, 0.6]);
`CDE:689` `deriveRewardProfile`; `CDE:651` `deriveHabitDefaults`; `CDE:1686`
`deriveChannelModulationDefaults` (its "openness" and "conscientiousness" are facet composites with no
citation). None cites a source. The belief-resistance, reward and channel terms are not of the form
`1 + Σ coefficient × (facet − 0.5)` clamped to [0.5, 1.5]. Mark them "design choice" in comments at
least.

**B5. Number never checked.** `CDE:370` `// Depressivity — Nikolin 2021 meta (d=0.34-0.65)`. The paper
(J. Affect. Disord. 284, 1–8) is confirmed and its abstract supports a working-memory deficit; the d
range is not in the abstract. An open-access PDF exists. Until checked, suggest:
`// Depressivity — n-back working-memory deficit in depression (Nikolin et al. 2021 meta-analysis; effect sizes not checked)`.

**B6. Numbers.** `CDE:1674` Credé 2017 "N=66,807": seen in the PubMed abstract; no change.
`CDE:876–878` McCrae & Costa 1989 "r ~ .3" and `CDE:1299` Xie 2019 "k=12": not visible in any
accessible text (abstracts only). Leave, or append "(not checked)". `CDE:370` Nikolin d range: see B5,
still not visible.

**B7. Standard works.** Costa & McCrae 1992 is now confirmed (OpenAlex book record for the NEO PI-R /
NEO-FFI manual, 1992; PsycTESTS doi:10.1037/t03907-000). Frijda 1986 is confirmed only through a 1988
book review record (*Contemporary Sociology*, doi:10.2307/2069691). No change for either. Bereczkei
2014 (`CDE:1571`): no single 2014 record matches. Bereczkei's 2014 papers found are Szíjjártó &
Bereczkei (*Curr. Psychol.*), Bereczkei & Birkás (*Int. J. Psychol. Stud.*, "The Insightful
Manipulator"), Bereczkei & Czibor (*PAID*, doi:10.1016/j.paid.2014.02.035), Paál & Bereczkei, and
Czibor, Vincze & Bereczkei (*Int. J. Psychol.*). None is chosen here. Bereczkei 2017
(*Machiavellianism*, Routledge, ch. "Flexibility") is confirmed. Suggest
`// Deceitfulness — Bereczkei 2017 (Machiavellianism, ch. "Flexibility")` unless the owner knows
which 2014 paper was meant.

## C. Author names, theory-owner names and years in string literals

Scan: every string literal and text block in `src/main` of the cognitive modules (cognition-api,
cognition, cognitive-api, cognitive-index, cognitive-eidos, cognitive-runtime,
cognition-longitudinal, mindmap-*, caps-*, social-inference, memory-*), matched against every cited
surname found in the docs and code, the theory initials OCC and SEC, and any year 1940–2029. Hits
other than these were dates in test fixtures (ISO timestamps such as `2026-01-01T00:00:00Z`) or
ordinary words.

**C1. Prompt text (change).**
`cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/LlmAppraisalStrategy.java:108`

Current:
```
            action_targets: for each Frijda action tendency that fires, name what it is \
```
Replacement:
```
            action_targets: for each action tendency that fires, name what it is \
```
Reason: author name in an LLM prompt. `PromptCitationTest` looks for author + year, so it misses this.
The tendency names listed on the next lines carry the meaning.

**C2. Prompt text (change).**
`cognition/src/main/java/io/casehub/neocortex/cognition/coping/CopingGenerationPhase.java:164`

Current:
```
        sb.append("SEC dimensions:\n");
```
Replacement:
```
        sb.append("Appraisal dimensions:\n");
```
Reason: "SEC" (stimulus evaluation check) is Scherer's term, used here as a heading in a generation
prompt. The values listed under it (controllability, adjustability, …) keep the meaning.

**C3. Observation text stored to memory (change suggested).**
`mindmap-intelligence/src/main/java/io/casehub/neocortex/mindmap/intelligence/consolidation/GoalAffectPhase.java:201`

Current:
```
                        "OCC emotion: " + dominant.type().name(),
```
Replacement:
```
                        "Emotion: " + dominant.type().name(),
```
Reason: the string becomes the content of a stored experience memory (`ExperienceEvents.toMemoryInput`)
and can later be retrieved into prompts. "OCC" is the theory owners' initials. Check first whether any
code or test matches on the `"OCC emotion: "` prefix.

**C4. No change.** `cognition/.../world/scoring/SecAppraisalDimension.java:27` ("… have SEC appraisal")
and `cognition/.../world/scoring/OccEmotionsDimension.java:44` ("distinct OCC types") are scoring
report strings, not prompts. `cognition/.../mentalmodel/MentalModelOrchestrator.java:31` ("updated BDI
assessment") and "Theory of Mind" in `MentalModelPromptSection` are generic terms, not owners' names.
`PromptCitationTest.java:41` ("Strategy selection factors (Petter et al. 2025):") is a test fixture for
the detector. No year was found in any prompt literal.

**C5. Resources (report only; not Java, properties not edited).**
`caps-engine/src/main/resources/caps-topology.yaml` carries citations in `source:` fields (data, not
prompt text: `CapsTopologyLoader` reads them into `CapsConnection.source`, and no `src/main` code calls
`source()` on a connection).
`cognition/src/main/resources/cognitive-pipeline-defaults.properties` has citations in comments only.

## D. Checked and correct (no change)

- `cognition/.../interaction/InteractionDynamics.java:49–50` reads "Anderson & Bushman 2002" across a
  line break; correct (*Annu. Rev. Psychol.* 53, 27–51).
- `memory-seeding/src/test/.../PersonalityProfileHandlerTest.java:294,307` "Herrera 1983", "Zamora
  1990" are test fixture strings, not citations.
- Every other Java citation in §3 of the audit has a matching record (see the audit for the record
  and what was seen).

## E. Complete list of citations in cognitive-module Java (2026-12-12)

Every author–year string found in the Java under cognition-api, cognition, cognitive-api, cognitive-index, cognitive-eidos,
cognitive-runtime, cognition-longitudinal, mindmap-*, caps-*, social-inference and memory-* (438 locations, 224 distinct strings,
80 of the locations in tests). Status codes are those of the audit (CA = record and claim seen; CB = record found, claim not
checked against text; COR = citation corrected; ID = source identified; UNC = no record; CNS = claim not supported).
"title identified by the audit" means the Java gives only author and year: the audit took the standard work for that
author–year and found its record, so the row is an existence check for that work, not proof that it is the one meant.
Fix column: a letter refers to sections A–B above; "none" means no change is needed or none is certain.

| Citation string | Status (where seen) | Fix | Locations |
|---|---|---|---|
| AAMAS 2005 | CB — ALMA: a layered model of affect (Adaptive Agents and Multi-Agents Systems, 2005, doi:10.1145/1082473.1082478); title identified by the audit | none | cognitive-api (main): AlmaPadTable.java:8 |
| Abramson et al. 1989 | CB — Hopelessness depression: A theory-based subtype of depression. (Psychological Review, 1989, doi:10.1037/0033-295x.96.2.358); title identified by the audit | none | caps-engine (test): CapsDeadNodeWiringTest.java:47 |
| Anderson & Schooler 1991 | confirmed in audit 1 | none | cognition-api (main): RetentionScore.java:24; mindmap-core (main): UseDependentConfidenceDecay.java:26 |
| Asch 1946 | CB — J. Abnorm. Soc. Psychol. 41(3), 258–290, doi:10.1037/h0055756 | none | social-inference (main): InferenceBias.java:12 |
| Avery & Blackford 2016 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1083 |
| Bandura 1965 | CB — "Vicarious processes: a case of no-trial learning", Adv. Exp. Soc. Psychol., doi:10.1016/s0065-2601(08)60102-1 | none | caps-engine (test): CapsDeadNodeWiringTest.java:82 |
| Bar-Haim 2007 | CB (10) (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:13 |
| Bar-Haim et al. 2007 | CB (10) (audit 2, §2–§4) | none | mindmap-intelligence (main): TheoryOfMindEngine.java:73; cognitive-index (main): CognitiveDerivationEngine.java:920 |
| Barrett 2017 | CB (audit 2, §2–§4) | none | cognition-api (main): ChannelWeightProfile.java:4; mindmap-intelligence (main): OtherModelDerivationPhase.java:42; mindmap-intelligence (main): PrioritySignatureDerivationPhase.java:46; mindmap-intelligence (main): DriveProfileDerivationPhase.java:33; mindmap-intelligence (main): DriveDescriptionGenerationPhase.java:51; cognition (main): TopologyChannelWeighter.java:16; cognition (main): AppraisalSnapshot.java:41 |
| Bartlett 1932 | CB (1995 reissue record only) | none | mindmap-intelligence (main): MindMapExtractor.java:174 |
| Batson 1991 | CB (2014 reissue record only) | none | caps-engine (main): DispositionWeightMapper.java:232 |
| Baumeister & Leary 1995 | CB — The need to belong: Desire for interpersonal attachments as a fundamental human motivation (Psychological Bulletin, 1995, doi:10.1037/0033-2909.117.3.497); title identified by the audit | none | cognition (main): AffiliationDrive.java:61; cognition (main): MechanicalMoodAppraiser.java:32 |
| Beck 1976 | UNC — no record returned | none | caps-engine (main): CapsSettler.java:278 |
| Bereczkei 2014 | CB (2017) / UNC (2014) (audit 2, §2–§4) | B7 (owner decides) | cognitive-index (main): CognitiveDerivationEngine.java:1571 |
| Berkowitz 1989 | CB (audit 2, §2–§4) | none | cognition (main): InteractionDynamics.java:49 |
| Berlyne 1960 | CB — Conflict, Arousal, and Curiosity, doi:10.1037/11164-000 | none | cognition-api (main): CuriosityChannel.java:4; cognition-api (main): CuriosityChannel.java:29; mindmap-intelligence (main): CuriosityChannelComputer.java:11 |
| Bettencourt et al. 2006 | confirmed in audit 1 (seen: abstract, press release) | none | cognition (test): IrritationPassThroughTest.java:19; cognition (main): InteractionModulation.java:122; cognition-longitudinal (test): S07bSustainedProvocationTest.java:27 |
| BIS, Gray & McNaughton 2000 | CB — OUP record dated 2003, doi:10.1093/acprof:oso/9780198522713.001.0001 | none | cognitive-index (main): CognitiveDerivationEngine.java:921 |
| Bjork & Bjork 1992 | CB (audit 2, §2–§4) | none | mindmap-core (main): ConfidenceDecayDecorator.java:15; mindmap-core (main): UseDependentConfidenceDecay.java:20; mindmap-core (main): UseDependentConfidenceDecay.java:25 |
| Bjork & Bjork's 1992 | CB (audit 2, §2–§4) | none | mindmap-api (main): NodeActivity.java:19 |
| Blackford et al. 2013 | CB — SCAN 8(2) (first-session record) | none | cognitive-index (main): CognitiveDerivationEngine.java:1083 |
| Blair 2005 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): TheoryOfMindEngine.java:104; cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:13; cognitive-index (main): CognitiveDerivationEngine.java:819; cognitive-index (main): CognitiveDerivationEngine.java:925; cognition (test): TheoryOfMindBridgeDivergenceTest.java:43 |
| Blanchard & Blanchard 1988 | CB — Ethoexperimental Approaches To The Biology Of Emotion (Annual Review of Psychology, 1988, doi:10.1146/annurev.ps.39.020188.000355); title identified by the audit | none | caps-engine (test): CapsDeadNodeWiringTest.java:58 |
| Bonanno & Burton 2013 | confirmed in audit 1 | none | cognition (main): RegulationCapacityModulator.java:10; cognition (main): RegulationCapacityModulator.java:66; cognition (main): RegulationStrategyPredictor.java:107 |
| Bond & DePaulo 2006 | CB — PSPR 10(3), 214–234, doi:10.1207/s15327957pspr1003_2 | none | social-inference (test): EvidenceBasisTest.java:24; social-inference (main): InferenceBias.java:9; social-inference (main): LikelihoodTable.java:15 |
| Bono 1970 | UNC — De Bono 1970, no record returned | none | cognition-api (main): SearchBudget.java:20 |
| Bosse et al. 2010 | confirmed in audit 1 | none | cognition (main): EmotionRegulationTickParticipant.java:121; cognition (main): EmotionRegulationTickParticipant.java:123; cognition (main): EmotionRegulationTickParticipant.java:386 |
| Botvinick et al. 2001 | confirmed in audit 1 | none | caps-api (main): CompetitionGroup.java:12; caps-engine (main): CapsSettler.java:37; caps-engine (main): CapsSettler.java:94 |
| Bouton 2004 | CB — Context and Behavioral Processes in Extinction: Table 1. (Learning & Memory, 2004, doi:10.1101/lm.78804); title identified by the audit | none | caps-api (main): TeachingSignals.java:38 |
| Bowlby 1969 | CB (book record) | none | cognition (main): MechanicalMoodAppraiser.java:15 |
| Bradbury & Fincham 1990 | CB — Attributions in marriage: Review and critique. (Psychological Bulletin, 1990, doi:10.1037/0033-2909.107.1.3); title identified by the audit | none | cognition-api (main): RelationalTrust.java:122 |
| Broadbent 1958 | CB — Perception and Communication, doi:10.1037/10037-000 | none | mindmap-intelligence (main): MindMapExtractor.java:175 |
| Brosschot et al. 2006 | CB — The perseverative cognition hypothesis: A review of worry, prolonged stress-related physio (Journal of Psychosomatic Research, 2006, doi:10.1016/j.jpsychores.2005.06.074); title identified by the audit | none | mindmap-intelligence (main): RecurringThoughtScorer.java:273 |
| Bushman 2002 | CB (audit 2, §2–§4) | none | cognition (main): InteractionDynamics.java:50 |
| Bushman, Bonacci, Pedersen, Vasquez & Miller 2005 | CB — Chewing on It Can Chew You Up: Effects of Rumination on Triggered Displaced Aggression. (Journal of Personality and Social Psychology, 2005, doi:10.1037/0022-3514.88.6.969); title identified by the audit | none | cognition-longitudinal (test): S05bRepetitionWithInteractionDynamicsTest.java:133 |
| Carson 2003 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1565 |
| Carver & White 1994 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:935; cognitive-index (main): CognitiveDerivationEngine.java:940; cognition (main): ReactivityGain.java:26 |
| Cassidy & Berlin 1994 | CB — The Insecure/Ambivalent Pattern of Attachment: Theory and Research (Child Development, 1994, doi:10.2307/1131298); title identified by the audit | none | memory-seeding (test): BackstorySeederTest.java:296 |
| Cattell 1971 | CB (book reviews only) | none | caps-engine (test): CapsWeightUpdaterCapacityTest.java:17; mindmap-intelligence (test): CapacityLearningRateIntegrationTest.java:28; mindmap-intelligence (main): BehavioralSynthesisPhase.java:952; mindmap-intelligence (main): BehavioralSynthesisPhase.java:975; cognition (main): DriveAdaptationPhase.java:276; cognition (main): StrategyLearningOrchestrator.java:59 |
| Cattell's 1971 | CB (book reviews only) | none | memory-api (main): CbrRecordLifecycle.java:16; memory-api (main): GraduationContext.java:5; mindmap-intelligence (main): DefaultGraduationScorer.java:65 |
| Chamberlain 2006 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1547 |
| Charnov 1976 | CB — Theor. Popul. Biol. 9, 129–136, doi:10.1016/0040-5809(76)90040-x | none | cognition-api (main): SearchBudget.java:11 |
| Cloninger 1987 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:898; cognitive-index (main): CognitiveDerivationEngine.java:922 |
| Collins 1988 | CB (audit 2, §2–§4) | none | cognition (main): EmotionMapper.java:107 |
| Combs et al. 2007 | CB — Cogn. Neuropsychiatry 12(2), 128–143, doi:10.1080/13546800600787854 | none | social-inference (main): InferenceBias.java:8; cognition (main): TheoryOfMindBridge.java:110 |
| Connor-Smith & Flachsbart 2007 | CB (audit 2, §2–§4) | none | caps-engine (main): DispositionWeightMapper.java:336; cognitive-index (main): CognitiveDerivationEngine.java:1171; caps-llm-classifier (test): CopingEmergenceEvalTest.java:45; cognition (test): PromptCitationTest.java:45; cognition (main): CopingStrategyPredictor.java:39; cognition (main): CopingGenerationPhase.java:29 |
| Connor-Smith 2007 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1216 |
| Costa & McCrae 1992 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:151; cognitive-index (main): CognitiveDerivationEngine.java:1426 |
| Cowan 2001 | CB — The magical number 4 in short-term memory: A reconsideration of mental storage capacity (Behavioral and Brain Sciences, 2001, doi:10.1017/s0140525x01003922); title identified by the audit | none | mindmap-intelligence (main): BehavioralSynthesisConfig.java:35 |
| Cox 2004 | CB — Systematic Motivational Counseling: The Motivational Structure Questionnaire in Action (Wiley eBooks, 2003, doi:10.1002/9780470713129.ch11); title identified by the audit | none | cognition-api (main): AppraisalThresholds.java:11 |
| Crede 2017 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1674 |
| Crick & Dodge 1994 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:931 |
| Cyders & Smith 2008 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:924 |
| Damasio 1994 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): OtherModelDerivationPhase.java:42; mindmap-intelligence (main): DriveDescriptionGenerationPhase.java:51 |
| Davis & Nolen-Hoeksema 2000 | CB (audit 2, §2–§4) | none | cognition-api (main): SearchBudget.java:25; cognitive-index (main): CognitiveDerivationEngine.java:1294; cognitive-index (main): CognitiveDerivationEngine.java:1483; cognitive-api (main): SearchBudgetConfig.java:21; cognition (main): SearchBudgetTickParticipant.java:41 |
| Deci & Ryan 2000 | CB — The "What" and "Why" of Goal Pursuits: Human Needs and the Self-Determination of Behavior (Psychological Inquiry, 2000, doi:10.1207/s15327965pli1104_01); title identified by the audit | none | cognition (main): MechanicalMoodAppraiser.java:43 |
| Deffenbacher et al. 1996 | confirmed in audit 1 (seen: abstract (citation-index mirror)) | none | cognition (test): IrritationPassThroughTest.java:20; cognition (main): InteractionModulation.java:123; cognition-longitudinal (test): S07bSustainedProvocationTest.java:126 |
| DeYoung 2015 | CB (audit 2, §2–§4) | none | cognition-api (main): SearchBudget.java:19; cognition-api (main): SearchBudget.java:21; cognitive-index (main): CognitiveDerivationEngine.java:1310; cognitive-index (main): CognitiveDerivationEngine.java:1477; cognitive-index (main): CognitiveDerivationEngine.java:1480 |
| Dickerson & Kemeny 2004 | confirmed in audit 1 | none | cognition (main): MechanicalMoodAppraiser.java:22 |
| Downey & Feldman 1996 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:926 |
| Easterbrook 1959 | CB (audit 2, §2–§4) | none | cognition-api (main): ChannelWeightProfile.java:8; mindmap-intelligence (main): OtherModelDerivationPhase.java:43; mindmap-intelligence (main): PrioritySignatureDerivationPhase.java:47; mindmap-intelligence (main): DriveDescriptionGenerationPhase.java:52; cognitive-api (main): ExtremeInteractionConfig.java:18; cognition (main): TopologyChannelWeighter.java:14; cognition (main): SearchBudgetTickParticipant.java:146; cognition (main): ChannelEmphasisPromptSection.java:9; cognition (main): CognitionObservationBuilder.java:738 |
| Eastwood et al. 2012 | CB (audit 2, §2–§4) | none | cognition (main): InteractionDynamics.java:55; cognition (main): InteractionDynamics.java:379 |
| Ebbinghaus 1885 | CB (1948 reprinted excerpt "Concerning memory, 1885", doi:10.1037/11304-034) | none | mindmap-core (main): ConfidenceDecayDecorator.java:15 |
| Elliot & Devine 1994 | CB — On the motivational nature of cognitive dissonance: Dissonance as psychological discomfort (Journal of Personality and Social Psychology, 1994, doi:10.1037/0022-3514.67.3.382); title identified by the audit | none | cognition (main): DissonanceTickParticipant.java:85 |
| Ellsworth & Scherer 2003 | CB — Appraisal Processes In Emotion (Oxford University Press eBooks, 2002, doi:10.1093/oso/9780195126013.003.0029); title identified by the audit | none | mindmap-intelligence (main): TheoryOfMindEngine.java:14 |
| Engle & Kane 2004 | confirmed in audit 1 | none | memory-api (main): CbrRecordLifecycle.java:17; mindmap-intelligence (main): BehavioralSynthesisPhase.java:975; cognitive-api (main): CognitiveCapacityConfig.java:25; cognition (main): StrategyLearningOrchestrator.java:59 |
| Engle 2002 | CB (audit 2, §2–§4) | none | cognition-api (main): SearchBudget.java:36 |
| Epley et al. 2004 | CB — Perspective Taking as Egocentric Anchoring and Adjustment. (Journal of Personality and Social Psychology, 2004, doi:10.1037/0022-3514.87.3.327); title identified by the audit | none | cognition (main): CognitionCore.java:577 |
| Esterman & Rothlein 2019 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1670 |
| Esterman 2014 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1559 |
| Eysenck 1967 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1267 |
| Feng et al. 2026 | COR (audit 2, §2–§4) | A1 (replace with Fischer et al. 2026) | cognitive-index (main): CognitiveDerivationEngine.java:383 |
| Fenigstein & Vanable 1992 | CB — Paranoia and self-consciousness. (Journal of Personality and Social Psychology, 1992, doi:10.1037/0022-3514.62.1.129); title identified by the audit | none | cognition (test): CognitionObservationBuilderTomModulationTest.java:45; cognition (main): TheoryOfMindBridge.java:110 |
| Festinger 1957 | CB — A Theory of Cognitive Dissonance, doi:10.1515/9781503620766 | none | cognition (main): DissonanceTickParticipant.java:49; cognition (main): DissonanceTickParticipant.java:84 |
| Fixed 2026 | not a citation | none | cognition-longitudinal (test): S11PromptOverTimeTest.java:170 |
| Fleeson 2001 | CB — Toward a structure- and process-integrated view of personality: Traits as density distribu (Journal of Personality and Social Psychology, 2001, doi:10.1037/0022-3514.80.6.1011); title identified by the audit | none | cognition (main): DynamicsConfig.java:27 |
| Ford & Troy 2019 | CB — Reappraisal Reconsidered: A Closer Look at the Costs of an Acclaimed Emotion-Regulation St (Current Directions in Psychological Science, 2019, doi:10.1177/0963721419827526); title identified by the audit | none | cognition (test): RegulationStrategyPredictorTest.java:220 |
| Frijda 1986 | CB (review) (audit 2, §2–§4) | none | cognition-api (main): ChannelWeightProfile.java:6; cognition-api (main): SearchMotivation.java:14; mindmap-intelligence (main): OtherModelDerivationPhase.java:43; mindmap-intelligence (main): PrioritySignatureDerivationPhase.java:47; mindmap-intelligence (main): DriveDescriptionGenerationPhase.java:52; cognitive-api (main): SearchBudgetConfig.java:18; cognition (main): AppraisalDriveModulator.java:11; cognition (main): AppraisalDriveModulator.java:71; cognition (main): TopologyChannelWeighter.java:18; cognition (main): SearchBudgetTickParticipant.java:36; cognition (main): SearchBudgetTickParticipant.java:40 |
| Gebhard 2005 | confirmed in audit 1 | none | cognition (main): MoodOrchestrator.java:252 |
| Germans & Kring 2000 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:469 |
| Golman & Loewenstein 2016 | UNC — no 2016 record; candidate Golman & Loewenstein 2018, "Information gaps", Decision 5(3), 143–164, doi:10.1037/dec0000068 | none certain (year unconfirmed) | mindmap-intelligence (main): InformationGapDetector.java:36; mindmap-intelligence (main): InformationGapScore.java:4 |
| Gore & Widiger 2013 | CB (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:14; cognitive-index (main): CognitiveDerivationEngine.java:336; cognitive-index (main): CognitiveDerivationEngine.java:781; cognitive-index (main): CognitiveDerivationEngine.java:820 |
| Grajzel, Acar & Singer 2023 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1478 |
| Gratch 2009 | confirmed in audit 1 | none | cognition (main): CopingGenerationPhase.java:27 |
| Gray & McNaughton 2000 | CB — OUP record dated 2003, doi:10.1093/acprof:oso/9780198522713.001.0001 | none | caps-api (main): CompetitionGroup.java:15; caps-api (main): TeachingSignals.java:17; caps-engine (test): CapsDeadNodeWiringTest.java:58; caps-engine (test): CapsCalibrationTest.java:24; caps-engine (test): CapsCompetitionTest.java:28; caps-engine (main): CapsSettler.java:38; mindmap-intelligence (main): RecurringThoughtScorer.java:215; mindmap-intelligence (main): EmotionReinforcementMapper.java:16; mindmap-intelligence (main): BehavioralSynthesisPhase.java:594 |
| Gray 1982 | CB (audit 2, §2–§4) | none | caps-engine (main): DispositionWeightMapper.java:222; caps-engine (main): DispositionWeightMapper.java:226; cognition (main): MechanicalMoodAppraiser.java:22; cognition (main): MechanicalMoodAppraiser.java:48 |
| Gross & John 2003 | CB (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEngineTest.java:690; cognitive-index (main): CognitiveDerivationEngine.java:167; cognitive-index (main): CognitiveDerivationEngine.java:1161; cognition (test): RegulationStrategyPredictorTest.java:22; cognition (test): PromptCitationTest.java:27; cognition (test): PromptCitationTest.java:42; cognition (main): EmotionRegulationGenerationPhase.java:43 |
| Gross 1998 | CB (audit 2, §2–§4) | none | cognition-api (main): EmotionRegulationStrategy.java:3; caps-engine (main): DispositionWeightMapper.java:295; caps-llm-classifier (test): EmotionRegulationActivationEvalTest.java:25; caps-llm-classifier (test): RegulationMonitorEvalTest.java:33; caps-llm-classifier (test): SuppressionFatigueEvalTest.java:33; caps-llm-classifier (test): PipelineObservationTest.java:44; cognition (test): PromptCitationTest.java:27; cognition (test): PromptCitationTest.java:46; cognition (main): EmotionRegulationTickParticipant.java:605; cognition (main): EmotionRegulationGenerationPhase.java:32 |
| Gross 2015 | CB (audit 2, §2–§4) | none | cognition (main): EmotionRegulationGenerationPhase.java:42 |
| Gross's 1998 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): PrioritySignatureDerivationPhase.java:30 |
| Groves & Thompson 1970 | CB (audit 2, §2–§4) | none | cognition (test): InteractionDynamicsSequenceTest.java:52; cognition (main): InteractionModulation.java:166; cognition (main): InteractionDynamics.java:46 |
| Guilford 1967 | CB (book reviews only) | none | cognition-api (main): SearchBudget.java:9 |
| Guralnik 2000 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1577 |
| Halford 1998 | confirmed in audit 1 | none | cognition-api (main): SearchBudget.java:34; cognitive-api (main): CognitiveCapacityConfig.java:23 |
| Herrera 1983 | not a citation (test fixture) | none | memory-seeding (test): PersonalityProfileHandlerTest.java:294; memory-seeding (test): PersonalityProfileHandlerTest.java:307 |
| Hewitt & Flett 1991 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:928; cognitive-index (main): CognitiveDerivationEngine.java:931 |
| Higgins 1996 | CB (audit 2, §2–§4) | none | cognition (main): CognitionObservationBuilder.java:33 |
| Higgins, King & Mavin 1982 | CB (audit 2, §2–§4) | none | caps-engine (main): CapsSettler.java:42 |
| Hobfoll 1989 | CB — Conservation of resources: A new attempt at conceptualizing stress. (American Psychologist, 1989, doi:10.1037/0003-066x.44.3.513); title identified by the audit | none | cognition (main): MechanicalMoodAppraiser.java:38 |
| Hockey 1997 | confirmed in audit 1 | none | cognitive-api (main): SearchBudgetConfig.java:31; cognition (main): SearchBudgetTickParticipant.java:159 |
| Hockey's 1997 | confirmed in audit 1 | none | cognition-api (main): CognitiveResourcePool.java:6; cognitive-api (main): SearchFatigueEffects.java:5; cognitive-api (main): CognitiveResourcePoolConfig.java:5 |
| Hopfield 1982 | CB — Neural networks and physical systems with emergent collective computational abilities. (Proceedings of the National Academy of Sciences, 1982, doi:10.1073/pnas.79.8.2554); title identified by the audit | none | caps-engine (main): CapsSettler.java:186 |
| Hopfield 1984 | CB (audit 2, §2–§4) | none | caps-engine (main): CapsSettler.java:35; caps-engine (main): CapsSettler.java:170 |
| Ibraheem et al. 2020 | CB — Ibraheem, Gates, DeNero & Griffiths, CogSci 2020 (OpenAlex) | none | social-inference (main): LikelihoodTable.java:72 |
| Ibraheem, Gates, DeNero & Griffiths 2020 | CB — CogSci 2020 (OpenAlex) | none | social-inference (test): EvidenceBasisTest.java:39 |
| IJzendoorn 1995 | confirmed in audit 1 | none | memory-seeding (test): BackstorySeederTest.java:275; cognition (main): RelationalBiasing.java:17 |
| Janoff-Bulman 1992 | CB (book record) | none | caps-engine (test): CapsDeadNodeWiringTest.java:40 |
| Joormann & Gotlib 2010 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1141 |
| Kashdan et al. 2015 | confirmed in audit 1 | none | mindmap-intelligence (main): DriveProfileDerivationPhase.java:34 |
| Klinger 1971 | CB (book reviews only) | none | cognition-api (main): AppraisalThresholds.java:10; cognition (main): ConcernBasedSalienceStrategy.java:21 |
| Kofler et al. 2024 | CB + CNS (audit 2, §2–§4) | A2 | cognitive-index (main): CognitiveDerivationEngine.java:333 |
| Kramer 2025 | not in bibliographic databases (news commentary, The Conversation) | none | social-inference (main): LikelihoodTable.java:63 |
| Krueger et al. 2012 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1414; cognitive-index (main): CognitiveDerivationEngine.java:1438; cognitive-index (main): CognitiveDerivationEngine.java:1481; cognition (main): SocialBiasDerivation.java:14 |
| Kuppens et al. 2007 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:930 |
| Larsen & Ketelaar 1991 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:934; cognitive-index (main): CognitiveDerivationEngine.java:939; cognition-longitudinal (test): S07PersonalityContrastTest.java:138 |
| Lazarus & Folkman 1984 | CB (audit 2, §2–§4) | none | cognition (main): EmotionRegulationTickParticipant.java:888; cognition (main): CognitionCore.java:1598 |
| Lazarus 1991 | CB — Emotion and Adaptation, doi:10.1093/oso/9780195069945.001.0001 | none | caps-llm-classifier (test): CognitiveTestObservation.java:19; cognition (main): AppraisalDriveModulator.java:72 |
| Levine 2014 | CB — JLSP 33(4), 378–392, doi:10.1177/0261927x14535916 | none | social-inference (main): InferenceBias.java:9; cognition (main): SocialBiasDerivation.java:15 |
| Litman 2005 | confirmed in audit 1 | none | cognition-api (main): CuriosityChannel.java:4; cognition-api (main): CuriosityChannel.java:19; mindmap-intelligence (main): CuriosityChannelComputer.java:25; cognition (main): CognitionOrchestratorDefaults.java:78 |
| Litman, Hutchins & Russon 2005 | confirmed in audit 1 | none | mindmap-intelligence (main): CuriosityChannelComputer.java:27 |
| Loewenstein 1987 | CB (audit 2, §2–§4) | none | cognitive-index (main): Anticipation.java:20 |
| Loewenstein 1994 | CB (audit 2, §2–§4) | none | cognition-api (main): CuriosityChannel.java:5; mindmap-intelligence (main): InformationGapDetector.java:38; mindmap-intelligence (main): InformationGapScore.java:4; mindmap-intelligence (main): InformationGapScore.java:35; mindmap-intelligence (main): CuriosityChannelComputer.java:18 |
| Loewenstein's 1994 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): InformationGapDetector.java:22 |
| Manning 2014 | CB (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:455; cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:556 |
| Manning et al. 2014 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:612 |
| Marsella & Gratch 2009 | confirmed in audit 1 | none | cognition-api (main): CopingStrategy.java:7; caps-engine (test): CapsTopologyLoaderTest.java:219; caps-llm-classifier (test): CopingEmergenceEvalTest.java:45; cognition (test): PromptCitationTest.java:44; cognition (main): CopingStrategyPredictor.java:41 |
| Martinussen et al. 2005 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:374 |
| Mayer, Davis & Schoorman 1995 | confirmed in audit 1 | none | cognition-api (main): RelationalTrust.java:32 |
| Mazur 1987 | CB — "An adjusting procedure for studying delayed reinforcement" (OpenAlex) | none | cognitive-index (main): Anticipation.java:29 |
| McAdams 2001 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1378 |
| McClelland & Rumelhart 1981 | CB — An interactive activation model of context effects in letter perception: I. An account of (Psychological Review, 1981, doi:10.1037/0033-295x.88.5.375); title identified by the audit | none | caps-api (main): CompetitionGroup.java:11; caps-engine (test): CapsSettlerConvergenceTest.java:16; caps-engine (test): CapsCompetitionTest.java:28; caps-engine (main): CapsSettler.java:36 |
| McClelland 1961 | CB — The Achieving Society, doi:10.1037/14359-000 | none | cognition (main): MechanicalMoodAppraiser.java:27 |
| McCrae & Costa 1989 | CB (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:14; cognitive-index (main): CognitiveDerivationEngine.java:336; cognitive-index (main): CognitiveDerivationEngine.java:781; cognitive-index (main): CognitiveDerivationEngine.java:820; cognitive-index (main): CognitiveDerivationEngine.java:876; cognitive-index (main): CognitiveDerivationEngine.java:878 |
| McGaugh 2004 | CB — THE AMYGDALA MODULATES THE CONSOLIDATION OF MEMORIES OF EMOTIONALLY AROUSING EXPERIENCES (Annual Review of Neuroscience, 2004, doi:10.1146/annurev.neuro.27.070203.144157); title identified by the audit | none | cognition-api (main): RetentionScore.java:17 |
| McNaughton & O'Reilly 1995 | confirmed in audit 1 | none | mindmap-intelligence (main): ExperienceConsolidationPhase.java:195 |
| McNaughton 2000 | CB (audit 2, §2–§4) | none | caps-engine (test): CapsSettlerConvergenceTest.java:16 |
| Measured 2026 | not a citation | none | cognition (test): InteractionDynamicsSequenceTest.java:57 |
| Mednick 1962 | confirmed in audit 1 | none | cognition-api (main): SearchBudget.java:35; mindmap-intelligence (main): BehavioralSynthesisPhase.java:952; cognitive-api (main): CognitiveCapacityConfig.java:24; cognition (main): DriveAdaptationPhase.java:276 |
| Meehl 1975 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:469 |
| Mehrabian 1996 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:63; cognitive-index (main): CognitiveDerivationEngine.java:475; cognitive-index (main): CognitiveDerivationEngine.java:489 |
| Mikulincer & Shaver 2003 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:481; cognitive-index (main): CognitiveDerivationEngine.java:848 |
| Miller 1944 | CB (reviews of the 1944 handbook only) | none | cognitive-index (main): Anticipation.java:22 |
| Miller 1956 | CB — The magical number seven, plus or minus two: Some limits on our capacity for processing in (Psychological Review, 1956, doi:10.1037/h0043158); title identified by the audit | none | cognition (main): DefaultTemporalFocusOrchestrator.java:29 |
| Miller's 1944 | CB (reviews of the 1944 handbook only) | none | cognitive-index (main): AnticipationConfig.java:39 |
| Miller, Pedersen, Earleywine & Pollock 2003 | CB — A Theoretical Model of Triggered Displaced Aggression (Personality and Social Psychology Review, 2003, doi:10.1207/s15327957pspr0701_5); title identified by the audit | none | cognition-longitudinal (test): S05bRepetitionWithInteractionDynamicsTest.java:132 |
| Mischel & Shoda 1995 | CB (audit 2, §2–§4) | none | cognition-api (main): AppraisalThresholds.java:8; caps-engine (test): DispositionAttractorDifferentiationTest.java:70; caps-engine (main): CapsSettler.java:42; caps-engine (main): CapsSettler.java:235; cognitive-index (main): CognitiveDerivationEngine.java:1403; cognitive-api (main): SearchBudgetConfig.java:10; cognition (main): SearchBudgetTickParticipant.java:36; cognition (main): CognitionObservationBuilder.java:33 |
| Nathanson 1992 | CB (book reviews only) | none | cognition (test): RegulationStrategyPredictorTest.java:46; cognition (test): RegulationStrategyPredictorTest.java:173; cognition (test): PromptCitationTest.java:47; cognition (main): RegulationStrategyPredictor.java:106; cognition (main): EmotionRegulationGenerationPhase.java:45; cognition (main): CopingStrategyPredictor.java:40; cognition (main): CopingStrategyPredictor.java:116 |
| Newell & Rosenbloom 1981 | UNC — no record returned (book chapter) | none | mindmap-intelligence (main): BehavioralSynthesisConfig.java:12 |
| Newell & Simon 1972 | CB (OpenAlex book record) | none | mindmap-intelligence (main): LlmCognitiveGoalDecomposer.java:25 |
| Ng & Diener 2009 | CB (audit 2, §2–§4) | none | cognition (main): EmotionRegulationTickParticipant.java:127 |
| Nickerson 1998 | CB — RGP 2(2), 175–220, doi:10.1037/1089-2680.2.2.175 | none | social-inference (main): InferenceBias.java:11 |
| Nikolin 2021 | CA (audit 2, §2–§4) | B5 (number not visible) | cognitive-index (main): CognitiveDerivationEngine.java:370 |
| Nisbett, Peng, Choi & Norenzayan 2001 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): EdgeInferencePhase.java:158 |
| Nolen-Hoeksema 1991 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): RecurringThoughtScorer.java:222; mindmap-intelligence (main): RecurringThoughtScorer.java:273; cognitive-index (main): CognitiveDerivationEngine.java:1282; cognitive-index (main): CognitiveDerivationEngine.java:1289 |
| Ong, Zaki & Goodman 2019 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): OtherModelDerivationPhase.java:28; mindmap-intelligence (main): OtherModelDerivationPhase.java:44 |
| Ortony, Clore & Collins 1988 | CB (audit 2, §2–§4) | none | cognition-api (main): SecDimensions.java:28; cognition (main): ProspectEmotions.java:11 |
| Park et al. 2023 | CB — Generative Agents: Interactive Simulacra of Human Behavior (ACM Symposium on User Interface Software and Technology (UIST), 2023, doi:10.1145/3586183.3606763); title identified by the audit | none | cognition (main): DefaultReflectionRetrievalOrchestrator.java:19 |
| Patrick et al. 2009 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1450 |
| Paulhus & Williams 2002 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1390 |
| Pearce & Hall's 1980 | confirmed in audit 1 | none | caps-engine (main): CapsWeightUpdater.java:67 |
| Pearl 1988 | CB — Probabilistic Reasoning in Intelligent Systems: Networks of Plausible Inference (book, 1988); title identified by the audit | none | mindmap-intelligence (main): DefaultGraduationScorer.java:58 |
| Perlman & Oskamp 1971 | confirmed in audit 1 | none | cognition (main): UserModelOrchestrator.java:265 |
| Personality 2026 | ID + CNS (audit 2, §2–§4) | A4 | cognitive-index (main): CognitiveDerivationEngine.java:1147 |
| Petter et al. 2025 | confirmed in audit 1 | none | caps-llm-classifier (test): StrategyExplorationTest.java:22; caps-llm-classifier (test): RegulationPredictorBackTest.java:28; caps-llm-classifier (test): RegulationEndToEndEvalTest.java:40; cognition (test): PromptCitationTest.java:41; cognition (main): RegulationStrategyPredictor.java:12; cognition (main): EmotionRegulationTickParticipant.java:151; cognition (main): EmotionRegulationGenerationPhase.java:37 |
| Philp 2012 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1666 |
| Pillny et al. 2026 | CA (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1542; cognitive-index (main): CognitiveDerivationEngine.java:1662 |
| Pirolli & Card 1999 | CB — Information foraging. (Psychological Review, 1999, doi:10.1037/0033-295x.106.4.643); title identified by the audit | none | cognition-api (main): SearchBudget.java:11; cognition-api (main): SearchBudget.java:25 |
| Pontier & Treur 2010 | confirmed in audit 1 | none | cognition (main): EmotionRegulationTickParticipant.java:133 |
| Preece et al. 2023 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1156 |
| Pulcu 2014 | CB (audit 2, §2–§4) | none | cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:455; cognitive-index (test): CognitiveDerivationEnginePid5FacetTest.java:556 |
| Pulcu et al. 2014 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:605 |
| Rabin & Schrag 1999 | CB — QJE 114(1), 37–82, doi:10.1162/003355399555945 | none | social-inference (main): InferenceBias.java:11 |
| Rankin et al. 2009 | confirmed in audit 1 | none | mindmap-intelligence (main): RecurringThoughtScorer.java:147; cognition (main): HabituationResponse.java:10 |
| Read & Miller 2002 | CA (audit 2, §2–§4) | none | caps-engine (main): DispositionWeightMapper.java:22 |
| Read et al. 2010 | CB — Read, Monroe, Brownstein, Yang, Chopra & Miller 2010, Psych. Rev. 117(1), 61–92 (current Java text names no title) | none | caps-engine (main): DispositionWeightMapper.java:220; caps-engine (main): DispositionWeightMapper.java:257 |
| Read et al. 2018 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1152 |
| Rempel, Ross & Holmes 2001 | CA (audit 2, §2–§4) | none | cognition-api (main): RelationalTrust.java:123 |
| Rescorla & Wagner 1972 | CB — A theory of Pavlovian conditioning : Variations in the effectiveness of reinforcement and (book, 1972); title identified by the audit | none | caps-api (main): WeightUpdateContext.java:9; caps-engine (test): CapsCalibrationTest.java:25; mindmap-intelligence (main): BehavioralSynthesisConfig.java:10 |
| Rescorla & Wagner's 1972 | CB — A theory of Pavlovian conditioning : Variations in the effectiveness of reinforcement and (book, 1972); title identified by the audit | none | caps-engine (main): CapsWeightUpdater.java:57 |
| Rime 2009 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:169 |
| Roberts et al. 2014 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1275 |
| Robinson 2010 | confirmed in audit 1 (seen: abstract, lab publication list) | none | cognition (test): IrritationPassThroughTest.java:21 |
| Roseman 1996 | CB — Appraisal Determinants of Emotions: Constructing a More Accurate and Comprehensive Theory (Cognition & Emotion, 1996, doi:10.1080/026999396380240); title identified by the audit | none | cognition-api (main): SecDimensions.java:15 |
| Rumelhart, Hinton & Williams 1986 | CB — Learning representations by back-propagating errors (Nature, 1986, doi:10.1038/323533a0); title identified by the audit | none | caps-engine (main): CapsSettler.java:157 |
| Russell 1980 | CB — A circumplex model of affect. (Journal of Personality and Social Psychology, 1980, doi:10.1037/h0077714); title identified by the audit | none | cognition (main): CognitionObservationBuilder.java:337 |
| Schank & Abelson 1977 | CB (reprint/reissue records) | none | mindmap-intelligence (main): LlmCognitiveGoalRecognizer.java:22 |
| Scheier 1998 | CB (audit 2, §2–§4) | none | mindmap-intelligence (main): LlmCognitiveGoalDecomposer.java:25 |
| Scherer 2001 | CB (audit 2, §2–§4) | none | cognition-api (main): SecDimensions.java:14; cognition-api (main): SecDimensions.java:34; mindmap-intelligence (main): TheoryOfMindEngine.java:14; mindmap-intelligence (main): TheoryOfMindEngine.java:92; cognition (main): MechanicalMoodAppraiser.java:9 |
| Seligman 1975 | CB (audit 2, §2–§4) | none | caps-engine (test): CapsDeadNodeWiringTest.java:47; cognitive-index (main): CognitiveDerivationEngine.java:475 |
| Semerari et al. 2003 | CB — How to evaluate metacognitive functioning in psychotherapy? The metacognition assessment s (Clinical Psychology & Psychotherapy, 2003, doi:10.1002/cpp.362); title identified by the audit | none | mindmap-intelligence (main): DriveProfileDerivationPhase.java:35 |
| Sheppes et al. 2011 | confirmed in audit 1 | none | caps-llm-classifier (test): StrategyExplorationTest.java:23; caps-llm-classifier (test): RegulationPredictorBackTest.java:29; caps-llm-classifier (test): RegulationEndToEndEvalTest.java:41; cognition (main): RegulationStrategyPredictor.java:12; cognition (main): EmotionRegulationTickParticipant.java:151; cognition (main): EmotionRegulationGenerationPhase.java:35 |
| Siddi 2017 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:379 |
| Silvia 2006 | CB (audit 2, §2–§4) | none | cognition-api (main): CuriosityChannel.java:4; mindmap-intelligence (main): CuriosityChannelComputer.java:22; cognitive-index (main): CognitiveDerivationEngine.java:544; cognitive-api (main): EmotionType.java:11 |
| Skinner 1953 | CB (book record) | none | cognition (main): MechanicalMoodAppraiser.java:48 |
| Slovic 1993 | confirmed in audit 1 | none | cognition-api (main): RelationalTrust.java:20; cognition-api (main): RelationalTrust.java:57; social-inference (main): TrustParameters.java:5 |
| Snyder 2002 | CB — TARGET ARTICLE: Hope Theory: Rainbows in the Mind (Psychological Inquiry, 2002, doi:10.1207/s15327965pli1304_01); title identified by the audit | none | caps-engine (test): CapsDeadNodeWiringTest.java:47 |
| Stahl et al. 2015 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1075 |
| Stickgold & Walker 2013 | CB — Sleep-dependent memory triage: evolving generalization through selective processing (Nature Neuroscience, 2013, doi:10.1038/nn.3303); title identified by the audit | none | mindmap-intelligence (main): ExperienceConsolidationPhase.java:42 |
| Sutton & Barto 1998 | CB — Reinforcement Learning: An Introduction (IEEE Transactions on Neural Networks, 1998, doi:10.1109/tnn.1998.712192); title identified by the audit | none | cognition-api (main): RegulationCascadeConfig.java:37; cognition (main): RegulationChoice.java:15 |
| Swap 1977 | CB (audit 2, §2–§4) | none | cognition (main): UserModelOrchestrator.java:266 |
| TENANT 2000 | not a citation (test string) | none | memory-seeding (test): EntityEnrichmentHandlerTest.java:291 |
| Thomas & Kilmann 1974 | CB — Thomas-Kilmann Conflict Mode Instrument (PsycTESTS Dataset, 1974, doi:10.1037/t02326-000); title identified by the audit | none | caps-engine (test): DispositionVocabularyContractTest.java:124 |
| Thomas 1992 | CB (first-session record) | none | caps-engine (test): DispositionVocabularyContractTest.java:124; caps-engine (main): DispositionWeightMapper.java:191; caps-engine (main): CapsDispositionTerms.java:25; cognitive-index (main): CognitiveDerivationEngine.java:163; cognitive-index (main): DispositionVocabulary.java:89 |
| Thompson & Spencer 1966 | confirmed in audit 1 | none | mindmap-intelligence (main): RecurringThoughtScorer.java:147; cognition (main): HabituationResponse.java:10 |
| Thompson 1970 | CB (audit 2, §2–§4) | none | cognition (test): StandingIrritationAsAngerTest.java:23; cognition (main): InteractionModulation.java:120 |
| Tracy & Robins 2004 | CB — TARGET ARTICLE: "Putting the Self Into Self-Conscious Emotions: A Theoretical Model" (Psychological Inquiry, 2004, doi:10.1207/s15327965pli1502_01); title identified by the audit | none | mindmap-intelligence (main): SelfStandardDerivationPhase.java:30 |
| Trevisan et al. 2019 | CA (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:852 |
| Until 2026 | not a citation | none | cognition (main): InteractionModulation.java:108 |
| Wagner 1972 | CB — A theory of Pavlovian conditioning : Variations in the effectiveness of reinforcement and (book, 1972); title identified by the audit | none | caps-api (main): TeachingSignals.java:36 |
| Walker 2017 | CB (book reviews only) | none | mindmap-intelligence (main): ExperienceConsolidationPhase.java:42 |
| Wang 2018 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1565 |
| Webb et al. 2012 | confirmed in audit 1 | none | cognition (test): PromptCitationTest.java:27; cognition (test): PromptCitationTest.java:43 |
| Webb, Miles & Sheeran 2012 | confirmed in audit 1 | none | cognition (main): EmotionRegulationGenerationPhase.java:46 |
| Wen et al. 2024 | CB (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1658 |
| Whiteside & Lynam 2001 | CB (10) (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:924 |
| Wilkowski & Robinson 2008 | CB — The Cognitive Basis of Trait Anger and Reactive Aggression: An Integrative Analysis (Personality and Social Psychology Review, 2007, doi:10.1177/1088868307309874); title identified by the audit | none | cognition (main): EmotionRegulationTickParticipant.java:128; cognition-longitudinal (test): S07PersonalityContrastTest.java:152 |
| Wilkowski & Robinson 2010 | confirmed in audit 1 (seen: abstract, lab publication list) | none | cognition-longitudinal (test): S07bSustainedProvocationTest.java:28 |
| Wilson 2007 | confirmed in audit 1 | none | cognitive-index (main): Anticipation.java:20 |
| Wixted & Ebbesen 1991 | CB — On the Form of Forgetting (Psychological Science, 1991, doi:10.1111/j.1467-9280.1991.tb00175.x); title identified by the audit | none | mindmap-core (main): UseDependentConfidenceDecay.java:36 |
| Xie 2019 | CA (audit 2, §2–§4) | none | cognitive-index (main): CognitiveDerivationEngine.java:1299 |
| Zajonc 1968 | CB — Attitudinal effects of mere exposure. (Journal of Personality and Social Psychology, 1968, doi:10.1037/h0025848); title identified by the audit | none | cognition (main): UserModelOrchestrator.java:262 |
| Zaki & Williams 2013 | CB (audit 2, §2–§4) | none | cognition-api (main): EmotionRegulationStrategy.java:10; caps-engine (main): DispositionWeightMapper.java:232; caps-engine (main): DispositionWeightMapper.java:295; cognition (main): EmotionRegulationGenerationPhase.java:33 |
| Zamora 1990 | not a citation (test fixture) | none | memory-seeding (test): PersonalityProfileHandlerTest.java:294; memory-seeding (test): PersonalityProfileHandlerTest.java:307 |
| Zuckerman 1994 | CB + CNS (audit 2, §2–§4) | B3 (claim unsupported) | cognitive-index (main): CognitiveDerivationEngine.java:125; cognitive-index (main): CognitiveDerivationEngine.java:922 |

Not in this table because the Java gives no year: "Ozdemir et al." at `CDE:856–858` (see A3) and the
theory names in prompt literals (Frijda, OCC, SEC, BDI; see C). The four "not a citation" rows and
the two test-fixture rows need no change. No year appears in any prompt string literal in these
modules (scan of string literals and text blocks, 2026-12-12).
