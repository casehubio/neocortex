# Engine inventory: what the cognitive TCK's layers are counted against

**Issue:** casehubio/neocortex#1418
**Date:** 2026-12-22
**Status:** in progress. Counted from the code and the provenance register; no model was called. Section 7 lists what is not counted yet.

The cognitive TCK is to be exhaustive in layers. That needs a denominator at each layer, taken from the engine
itself and not from a list of scenes. This file is that denominator as far as it has been counted.

## 1. The space is four spaces joined end to end

The engine never reads words; only a model does. The words of a scene therefore matter at two steps only, and
the combinations are counted separately for each space.

| Space | Its combinations come from | Exhaustive means | Cost |
|---|---|---|---|
| The engine alone | Its capabilities, their input ranges, the flows between them, the register's terms | Every capability over its whole range; every flow; every term; every path | No calls |
| Reading a moment | Kinds of moment, worlds, and the state the reader is shown | Every kind of moment in every family of world | One call a scene |
| Saying and responding | Every sentence the engine's prompt can produce, and what is asked | Every sentence form alone, then the pairs the design says compete | 40 to 80 calls a cell |
| The whole path | Joins of the three above | Each join predicted from its parts | 80 or more a cell |

## 2. Capabilities: 55

The engine lists its own capabilities at run time (`CognitionCore.capabilityManifest()`), so a kit check can read
the list and require a cell, or a stated reason for having none, for each.

**31 that a switch turns on or off** (`CognitionConfig.Subsystem`): mood; drives; mental model; user model;
strategy; narrative; goals; memory hygiene; inner life; directive prompts; character drives; needs pyramid;
attention; temporal focus; reflection; consolidation; entity knowledge; perspective comparison; domain activation;
appraisal; salience; behavioural; sub-thoughts; other model; regulation; coping; situational personality;
dissonance; interaction dynamics; social inference; anticipation.

**24 others:**

| Kind | Capabilities |
|---|---|
| Wired when its collaborator is present (12) | search-budget; curiosity-section; theory-of-mind; gut-feeling; cognitive-goals; caps-situations; caps-engine; character-facet-nodes; resource-pool; journal; snapshot-store; cache-eviction |
| Opt-in (2) | proactive-regulation; drive-goal-bridge |
| Left unwired on purpose, with the reason in the manifest (3) | mood-congruent-goal-appraisal; heuristic-action-appraisal; cbr-record-hygiene |
| Supplied by the host (5) | character-nodes; action-emotions; group-narrative; corpus-knowledge-section; recurrence-expansion |
| How the pipeline is set (2) | character-source (emergent or briefed); emergent-lint |

## 3. Personality terms: 284 in 50 methods

Each live term in `docs/research/provenance-register.yaml` is one claim: a part of the make-up moves one setting
in one direction. Checked in both directions that is 568 checks on the engine alone. Labels: u unsourced, pf
published finding, c contested, ec engineering choice, pm published model, fp first principles.

| Where | Terms | Labels |
|---|---|---|
| `CognitiveDerivationEngine#deriveSearchBudgetDefaults` | 46 | 44 u, 1 pf, 1 c |
| `CognitiveDerivationEngine#deriveAppraisalWeights` | 29 | 12 pf, 11 u, 6 c |
| `CognitiveDerivationEngine#deriveRegulationDefaults` | 26 | 20 u, 4 pf, 2 c |
| `CognitiveDerivationEngine#deriveRewardProfile` | 17 | 17 u |
| `CognitiveDerivationEngine#deriveMoodBaseline` | 15 | 8 pf, 6 u, 1 c |
| `CognitiveDerivationEngine#deriveHabituationConfig` | 14 | 9 u, 5 c |
| `CognitiveDerivationEngine#deriveRecurringThoughtConfig` | 12 | 10 u, 2 pf |
| `CognitiveDerivationEngine#deriveCapacity` | 9 | 4 u, 4 pf, 1 c |
| `CognitiveDerivationEngine#deriveCopingDefaults` | 9 | 6 u, 2 pf, 1 c |
| `CognitiveDerivationEngine#deriveCuriosity` | 9 | 9 u |
| `CognitiveDerivationEngine#deriveChannelModulationDefaults` | 8 | 7 u, 1 c |
| `CognitiveDerivationEngine#deriveCbrStrategy` | 7 | 7 u |
| `CognitiveDerivationEngine#deriveExpressionStyles` | 7 | 7 u |
| `CognitiveDerivationEngine#deriveExtractionBias` | 7 | 4 u, 2 pf, 1 c |
| `CognitiveDerivationEngine#derivePoolConfig` | 7 | 4 pf, 3 u |
| `DriveComposer#personalityDelta` | 5 | 5 u |
| `AttractorPadMapper#derive` | 4 | 4 u |
| `CognitiveDerivationEngine#deriveBeliefResistanceFactor` | 4 | 1 pf, 1 u, 1 c, 1 ec |
| `DriveOrchestrator#applySmoothing` | 4 | 3 u, 1 fp |
| `GenerationConfig#defaults` | 4 | 2 u, 2 ec |
| `CognitiveDerivationEngine#deriveGraphStructure` | 3 | 3 u |
| `CognitiveDerivationEngine#deriveHabitDefaults` | 3 | 1 pf, 1 u, 1 ec |
| `CognitiveDerivationEngine#deriveSocialCognition` | 3 | 2 u, 1 pf |
| `EmotionRegulationTickParticipant#handleRegulationResult` | 3 | 2 c, 1 pm |
| `SyntheticGraphWriter#writeAffinityGoals` | 3 | 3 u |
| `SyntheticGraphWriter#writeAffectTrajectory` | 2 | 2 u |
| 24 further places with one term each | 24 | 17 u, 5 ec, 2 pf |

The 24 single-term places: `CognitiveDerivationEngine#derivePersonality`;
`CognitiveGraphColdStartSeeder#hasExistingContent`; `CognitiveGraphGenerator#NEUTRAL_BASELINE`;
`HabitReliabilityComputer#compute`; five in `HabituationResponse`; `MoodOrchestrator#recordForNextTick`; three in
`SeedContentPlanner`; three in `SituationDeriver`; six in `SyntheticGraphWriter`; two in `TemplateTextGenerator`.

236 of the 284 sit in `CognitiveDerivationEngine`, which turns a make-up into settings.

## 4. Readings

The reading of a moment is ten numbers: relevance, conduciveness, controllability, novelty, urgency, internal
standards, external standards, self-agency, other-agency, still-to-come. `EmotionMapper` turns them into emotions
by graded conditions with stated thresholds (relevance 0.2; conduciveness plus or minus 0.2; controllability 0.5
and 0.4; other-agency 0.3; urgency 0.6; novelty 0.5). It is a pure function, so it can be run over a whole lattice:
three levels on each dimension is 59,049 readings. A golden at this layer is a rule over a region (no fear when
the event is not obstructive; fear rises as control falls), not one case.

The emotion type has 23 values. `EmotionMapper` produces 15; fears-confirmed comes from `ProspectEmotions`; pity
has a producer that no caller reaches (issue #1422). For gloating and gratification no producer was found. The
rest are not traced yet.

## 5. Worlds

The thirteen dimensions of `2026-12-22-worlds-moments-people.md` have 5, 11, 5, 2, 6, 4, 5, 4, 3, 3, 2, 3 and 2
values: 28,512,000 combinations. Covering every pair of values needs at least 66 worlds (the two largest
dimensions multiplied). The lists in that file were written by thinking of cases, not derived: the kinds of
moment are to be derived from section 4 (one for each distinct way of reaching each emotion) and the written
list mapped onto the derived one to find the gaps in each.

## 6. Counted by class name only

Not censuses: a class named differently is missed.

- Tick steps: 15 classes named `*Participant` in `cognition` (gut feeling, cognitive profile, domain activation,
  drive-goal bridge, search budget, appraisal, dissonance, proactive regulation, emotion-regulation goal, emotion
  regulation, CAPS settlement, sub-thought, interaction dynamics, situational personality, anticipation).
- Prompt sections: 30 classes named `*PromptSection` in `cognition`, 10 in `cognitive-runtime`.

## 7. Not counted yet

- Signals and flows between capabilities: to be taken from `SignalCensusTest` and `PipelineFlowTest`, which the
  build already checks.
- The sentence forms each prompt section can produce.
- The state a test can read after a tick (emotions, mood, drives, goals, prospects, habituation, how each other
  person is held, beliefs, what was recalled).
- What a host can give the engine on a tick and between ticks.
- The steps that call a model.
- Every place that writes a memory or a node's text, and who composes the words. To be read first: the cold-start
  seeding the kit's engine wires in, where the register names `TemplateTextGenerator#TEMPLATES`,
  `SyntheticGraphWriter#writeFormativeMemory` and `SyntheticGraphWriter#DRIVE_GOAL_TEXT`.
- Every place where mechanical code decides what a situation means (M1 in `cognitive-tck/TODO.md`); the register
  names `SituationDeriver#CATEGORY_TO_DOMAIN`.

## References

- `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java` (`capabilityManifest`) — section 2.
- `docs/research/provenance-register.yaml` — section 3 (292 entries: 284 live, 8 removed and kept with their proof).
- `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/EmotionMapper.java` — section 4.
- `2026-12-22-worlds-moments-people.md` — section 5.
- `specs/issue-1411-constructs-audit/decisions.md` — D10 to D12.
