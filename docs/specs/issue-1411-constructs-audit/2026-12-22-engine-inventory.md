# Engine inventory: what the cognitive TCK's layers are counted against

**Issue:** casehubio/neocortex#1418
**Date:** 2026-12-22
**Status:** in progress. Counted from the code, the type hierarchy and the provenance register; no model was
called. Section 11 lists what is not counted yet.

The cognitive TCK is to be exhaustive in layers. That needs a denominator at each layer, taken from the engine
itself and not from a list of scenes. This file is that denominator as far as it has been counted. "Exact" below
means taken from the type hierarchy or from a list the engine or the build keeps; anything else says how it was
found.

## 1. The space is several spaces joined end to end

Mechanical code never reads words; only a model does. The words of a scene therefore matter only where a model
is called, and the combinations are counted separately for each space.

| Space | Its combinations come from | Exhaustive means | Cost |
|---|---|---|---|
| The engine alone | Its capabilities, their input ranges, the flows between them, the register's terms | Every capability over its whole range; every flow; every term; every path | No calls |
| One model step inside the engine | What that step is shown, and what it must return | Every kind of input the step can be shown, in every family of world | One call an input |
| Saying and responding | Every sentence the engine's prompt can produce, and what is asked | Every sentence form alone, then the pairs the design says compete | 40 to 80 calls a cell |
| The whole path | Joins of the above | Each join predicted from its parts | 80 or more a cell |

The second row is not one step. 28 classes in the engine call a model (section 4); reading the moment is two of
them. The design under review has an arm for one (the appraisal).

## 2. Capabilities: 55 (exact)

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

## 3. Steps and renderers (exact, from the type hierarchy)

**Steps on a tick: 18** (implementations of `CognitionTickParticipant`). Fifteen named as participants: gut
feeling; cognitive profile; domain activation; drive-goal bridge; search budget; appraisal; dissonance; proactive
regulation; emotion-regulation goal; emotion regulation; CAPS settlement; sub-thought; interaction dynamics;
situational personality; anticipation. Three not named so: `GoalEmotionMoodBridge`, `SocialBeliefs`,
`CognitiveGoalOrchestrator`.

**Consolidation phases: 37** (implementations of `ConsolidationPhase`).

- 29 in `mindmap-intelligence`: access frequency; behavioural synthesis; community summary; concern application;
  confidence calibration; contradiction resolution; curiosity description generation; curiosity refresh; drive
  description generation; drive profile derivation; edge inference; experience consolidation; goal affect; goal
  prioritisation; goal recognition; goal resolution; knowledge enrichment; merge detection; other-model
  derivation; priority signature derivation; quality inspection; quality remediation; recurring thought;
  retokenisation; schema discovery; search-budget description generation; self-standard derivation; sub-thought
  consolidation; surfacing aggregation.
- 8 in `cognition`: belief revision; disposition evolution; dissonance detection; drive adaptation; hygiene
  adaptation; relational schema evolution; relationship stage; situational deformation.

**Prompt renderers: 43** (implementations of `CognitionPromptRenderer`).

- 32 sections in `cognition`. Thirty named as prompt sections: anticipation; appraisal; attention; behavioural;
  channel emphasis; character drive; consolidation; constraint; corpus knowledge; curiosity; dissonance; domain
  activation; drive; emergent goal; entity knowledge; interaction dynamics; mental model; mood; narrative; needs
  pyramid; other model; reflection; search budget; shadow archetype; social beliefs; social comparison; strategy;
  sub-thought; temporal focus; user model. Two not named so: `EntityRenderingSection`, `DirectiveSection`.
- 1 wrapper in `cognition`: `EmergentLintGate.LintedSection`.
- 10 in `cognitive-runtime`: appraisal; briefing; consolidation; disposition; entity knowledge; goal; inner
  thoughts; memory; needs; temporal.

Three of the sections hold no text of their own (drive, narrative, strategy): their sentences are written by
classes they call. So the sentences a renderer can produce cannot be counted from the section classes alone;
each has to be traced to where its words are written (section 11).

## 4. Steps that call a model: 28 classes

Found as every class in the main sources that holds a session pipeline directly, less ten that only wire one. A
class that reaches a model through one of these is covered by it. Grouped by name and package; when each is
called has not been traced.

| Group | Classes |
|---|---|
| Reading the moment (2) | `LlmAppraisalStrategy`; `LlmSituationClassifier` |
| Forming a response inside the engine (7) | `LlmDeductiveGoalFormationStrategy`; `LlmCrossAxisGoalEnricher`; `EmotionRegulationGenerationPhase`; `CopingGenerationPhase`; `MentalModelOrchestrator`; `UserModelOrchestrator`; `StrategyLearningOrchestrator` |
| Remembering and reflecting (4) | `NarrativeContentSummariser`; `LlmReflectionSynthesizer`; `InnerLifeOrchestrator`; `LlmConsolidationSummariser` |
| Goals in the graph (3) | `LlmGoalInvoker`; `LlmCognitiveGoalDecomposer`; `LlmCognitiveGoalRecognizer` |
| Consolidation phases (12) | search-budget description; self-standard derivation; other-model derivation; curiosity description; drive description; priority signature; community summary; belief revision; dissonance detection; edge inference; contradiction resolution; knowledge enrichment |

The reply itself is a further model step, made by the host. Local models (the ONNX inference modules) are not in
this count.

The kit's stand-in (`ScriptedSeams`) knows five of these by their system prompt: appraisal, goal formation,
regulation, coping, and the extraction of beliefs, desires and intentions. Any other call gets `{}`.

## 5. Personality terms: 284 in 50 places (exact, from the register)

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

## 6. Readings

### 6.1 The step that makes the reading

`LlmAppraisalStrategy`, read in full. It is the first of the 28 model steps to have its record written.

- **Shown** (nine blocks): the drives with their levels; the situation in the host's words; mood as three
  numbers; the disposition's five axes; personality traits with scores; the situational mode; how the exchange
  with this person has gone; what the character was already carrying; the relationship (trust, intimacy,
  utility, a description).
- **Not shown:** remembered events (issue #1424), goals as such, the time.
- **Returns:** a first-person narrative of two or three sentences; ten numbers; what each action tendency is
  aimed at.
- **Its instructions hold fixed claims** about situations and traits: seven calibration lines ("an active crisis
  with ongoing harm: urgency ≥ 0.8, conduciveness ≤ -0.5"), two lines on traits (callousness, grandiosity), two on
  modes (stress, flow). Whether the provenance register covers them has not been checked.
- The code records that a real model's values sat on a 0.05 grid in an earlier run.

### 6.2 From the reading to emotions

The reading is ten numbers: relevance, conduciveness, controllability, novelty, urgency, internal standards,
external standards, self-agency, other-agency, still-to-come. `EmotionMapper.mapEmotions`, read in full, is a
pure function of them. Every condition is a ramp of half-width 0.10 centred on its threshold (0.20 for
still-to-come); nothing is felt unless relevance is above 0.2.

| Emotion | Conditions besides relevance |
|---|---|
| Fear | bad (conduciveness below −0.2); low control (below 0.4, or below 0.6 when urgency is above 0.7); still to come |
| Anger | bad; control above 0.5; no self-blame (internal standards not below 0.5); someone caused it (other-agency above 0.3) |
| Distress | bad; whatever share is neither fear nor anger |
| Joy | good (conduciveness above 0.2) |
| Hope | good; novelty above 0.4; still to come |
| Interest | novelty above 0.5; conduciveness above 0; relevance above 0.3 |
| Remorse | internal standards below 0.5; control above 0.5 |
| Shame | internal standards below 0.5; control not above 0.5 |
| Reproach | external standards below 0.5; someone caused it |
| Pride | internal standards above 0.6; conduciveness above 0.6; self-agency above 0.5 |
| Relief | conduciveness above 0.6; urgency above 0.3 |
| Gratitude | good; someone caused it (or, with no attribution given, control below 0.4) |
| Admiration | external standards above 0.7; conduciveness above 0.6; other-agency above 0.5 |
| Satisfaction | conduciveness above 0.6; novelty below 0.3 |
| Disappointment | conduciveness below 0; relevance above 0.5 |

**The cuts, by dimension** (23 ramp centres): relevance 0.2, 0.3, 0.5; conduciveness −0.2, 0, 0.2, 0.6;
controllability 0.4, 0.5, 0.6; novelty 0.3, 0.4, 0.5; urgency 0.3, 0.7; internal standards 0.5, 0.6; external
standards 0.5, 0.7; self-agency 0.5; other-agency 0.3, 0.5; still-to-come 0.5. Self-agency, other-agency and
still-to-come may also be left out by the reading step, and each has its own rule for that.

**Ways of reaching an emotion: 19.** Twelve emotions have one way. Fear has two (low control; middling control
under high urgency). Gratitude has two (someone caused it; no attribution and low control). Distress has three
outside the ramps (a bad event with low control that has already happened; a bad, controllable event that is
one's own fault; a bad, controllable event nobody caused). These 19 are the kinds of moment for "a feeling from
an event", derived from the mapping. The list in `2026-12-22-worlds-moments-people.md` has not yet been set
against them.

**Combinations.** A sweep of 131,220 readings (levels placed on either side of every cut: 3, 5, 3, 3, 3, 3, 3
for the first seven dimensions, and 3, 4, 3 with "not given" for the last three) gives 516 distinct sets of
emotions; 48,843 readings give none. Nine emotions can be felt alone (anger, disappointment, distress, fear,
interest, joy, remorse, reproach, shame); six never are (admiration, gratitude, hope, pride, relief,
satisfaction). 36 of the 105 pairs never occur together outside the ramps. Remorse and shame do not depend on
whether the event is good or bad, so they appear beside joy. These counts come from a scratch restatement of the
conditions above, not from the mapper; a sweep of the mapper itself replaces them when the kit has one.

A golden at this layer is a rule over a region (no fear when the event is not bad; fear rises as control falls;
half weight exactly on a cut), checked on every point, not one case.

**Tendencies.** `mapTendencies` produces seven of the eight kinds the appraisal instructions name; it never
produces rejection (whether anything else does was not checked). It uses hard cuts, at other values than the
emotions' ramps (conduciveness ±0.3 against ±0.2): between 0.2 and 0.3 there is joy with no approach.

**Other producers.** The emotion type has 23 values. `EmotionMapper` produces the 15 above; fears-confirmed comes
from `ProspectEmotions`; pity has a producer that no caller reaches (issue #1422). For gloating and
gratification no producer was found. The rest are not traced yet.

## 7. Flows the build already checks: 22

`PipelineFlowTest` runs one scripted arc on both assembly paths and checks, besides one "wired" case for each
capability, these flows: appraisal to felt emotion to mood; mood to the next appraisal prompt; a repeated insult
to irritation to an anger floor; exchanges to trust; trust to relational schema to the appraisal prompt;
appraisal to CAPS settlement; regulation to the resource pool; regulation outcome to a CAPS learning step;
appraisal to theory of mind; search budget; a dated node to anticipation to a standing mood bias to the prompt;
an accusation to exposure to mood bias to CAPS input to the prompt; drives to goal proposals; a recorded
experience to consolidation to a node; three on memory hygiene; inner life observed and ticked; cognitive goals
wired; a save point restored to an identical continuation; world capture complete; one default producer for each
injected type.

`SignalCensusTest` is the other half: what is written and never read, read and never written, configured and
never honoured, across 21 modules, with a reasoned allow-list. Neither test lists every flow between
capabilities; that list does not exist yet (section 11).

**Stages the engine names itself.** `SignalTracer` records a named hop, with the numbers passed, where a signal
goes through a stage. 19 places in the main sources record one. Sixteen names are written at those places:
`reply.goal-formation`, `reply.coping`, `reply.regulation`, `reply.mood-appraisal`, `goal-emotion`,
`anticipation.pull`, `mood.signal`, `mood.deferred`, `mood.bias`, `mood.tick`, `social.exposure`,
`regulation.input`, `regulation.outcome`, `coping.outcome`, `caps.learning`, `relational.schema`. Two places pass
a name held elsewhere (the appraisal step; the core's push of emotions on mood, which includes
`mood.push.action`). These are the points where a check with no model can read what one stage handed the next.

## 8. What writes words into the stores

**Memory records, seven families** (each with a `toMemoryInput`): experience (four kinds: observation, action,
outcome, formative); mood; affect; engagement; reflection; relationship; CBR case. Among experiences only a
formative one carries a feeling (pleasure, arousal, dominance); observations, actions and outcomes carry none.
The gut-feeling step searches experiences and keeps only those that carry one.

**Graph nodes: 71 places** in the main sources create a node with `NodeInput.of`; a node made or changed another
way is not in this count.

| Where | Places |
|---|---|
| The pipeline at run time (`cognition`) | 13 |
| Consolidation and graph services (`mindmap-intelligence`) | 30 |
| Seeding (`memory-seeding`): biography 13, backstory 1, cold-start 4, import 4 | 22 |
| `generation-pipeline` | 3 |
| `knowledge-pipeline` | 2 |
| The kit's own engine (a thing that comes on the scene) | 1 |

**Who composes the words** has four answers: the host gives them (an event's text); a model writes them at one
of the steps of section 4; they are fixed in the code; or they are an identifier built from values
(`drive-profile-competence`), which is not prose. The 71 places and the memory writers have not each been sorted
into these four yet. Fixed prose that lands in a store, found so far, is all in cold-start seeding:

| Fixed text | Count | Where |
|---|---|---|
| A first-person memory and a belief for each pair of category and tendency ("I find myself drawn to new people readily. …") | 20 pairs and 1 fallback | `TemplateTextGenerator` |
| A goal for each of the four drives, the same for every character ("Connect with others — maintain meaningful relationships") | 4 | `SyntheticGraphWriter#DRIVE_GOAL_TEXT` |
| A goal phrase for a declared affinity that has no text of its own | 2 | `SyntheticGraphWriter#writeAffinityGoals` |

## 9. The kit's engine as it stands

The kit's engine switches cold-start seeding on (`Engine`: `coldStartEnabled(true)` with the shipped seeder and
its default settings). On a character's first tick, before anything has happened to it, the seeder:

1. takes two situations from each category of the CAPS network (the first and last input node by id), each with
   the description written on that node;
2. settles the network on each for this make-up and keeps the strongest tendency, if its strength is 0.15 or
   more (at most 24 in all);
3. stores for each a formative memory and a belief in the fixed wording for that category and tendency, with
   pleasure, arousal and dominance derived from the tendency, and a behavioural node when the strength is 0.3 or
   more;
4. stores six mood points for the past week and the four drive goals.

So every character of the kit starts with memories of nothing that happened, in words fixed in the code, chosen
by its make-up. In the kit these are the only experiences that carry a feeling, since the script's own events
are stored as observations.

**What the emergent prompt holds today.** Printed for GB-002 with the kit's own command (no model): 5 of the 43
renderers produce anything.

| Section | What it says | Where the words come from |
|---|---|---|
| Behavioural | Two lines, the same in both forms: "You have an emerging pull toward turning your attention elsewhere in moments of chaotic or volatile environment where anything could happen without warning. You have an emerging pull toward settling down together with someone in moments of observable distress in another agent — crying, trembling, visible anguish." | Cold-start behavioural nodes; the situation wording is the description on the CAPS node |
| Drives | Two levels with facts: "Affiliation: 1.0 — 1 relationship; longest without contact 2 days; up to 0% of exchanges negative" | Computed from the scripted history; the things named were given by the script |
| Curiosity | Four sentences | Fixed sentences chosen by computed values |
| Goals | The four drive goals with a priority each | Cold-start goal text; the priority is computed |
| Search budget | Two sentences | Fixed sentences chosen by computed values |

No memory's text is in the prompt, seeded or scripted, and there is no emotion and no mood line (the stand-in
appraisal finds every situation of little relevance). The two forms differ in the affiliation level and its
fact, the last curiosity sentence, the order of the first two goals with the affiliation goal's priority, and
the search-budget sentences.

## 10. Worlds

The thirteen dimensions of `2026-12-22-worlds-moments-people.md` have 5, 11, 5, 2, 6, 4, 5, 4, 3, 3, 2, 3 and 2
values: 28,512,000 combinations. Covering every pair of values needs at least 66 worlds (the two largest
dimensions multiplied). The lists in that file were written by thinking of cases, not derived: the kinds of
moment are to be derived from section 6 (one for each distinct way of reaching each emotion) and the written
list mapped onto the derived one to find the gaps in each.

## 11. Not counted yet

- Every flow between capabilities (section 7 has only those the build checks).
- The sentence forms each of the 43 renderers can produce.
- For each of the 28 model steps: what it is shown, what it returns, when it is called.
- The state a test can read after a tick (emotions, mood, drives, goals, prospects, habituation, how each other
  person is held, beliefs, what was recalled).
- What a host can give the engine on a tick and between ticks.
- The 71 node-writing places and the memory writers, sorted by who composes the words.
- Every place where mechanical code decides what a situation means (M1 in `cognitive-tck/TODO.md`). Candidates
  from this pass: `SituationDeriver` (which situations stand for a category), `TemplateTextGenerator` (which
  words stand for a tendency).
- Whether recall can fire on the kit's in-memory store (issue #1426): not checked here.

## References

- `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java` (`capabilityManifest`) — section 2.
- Type hierarchy of `CognitionTickParticipant`, `ConsolidationPhase`, `CognitionPromptRenderer` (IDE index) — section 3.
- Imports of the session pipeline in the main sources (IDE search) — section 4.
- `docs/research/provenance-register.yaml` — section 5 (292 entries: 284 live, 8 removed and kept with their proof).
- `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/EmotionMapper.java` — section 6.
- `cognition/src/test/java/io/casehub/neocortex/cognition/flow/PipelineFlowTest.java`, `SignalCensusTest.java` — section 7.
- `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/` (`TemplateTextGenerator`,
  `SyntheticGraphWriter`, `SituationDeriver`, `SeedContentPlanner`, `GenerationConfig`, `CognitiveGraphGenerator`,
  `CognitiveGraphColdStartSeeder`) — sections 8 and 9.
- `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/Engine.java`, `ScriptedSeams.java`; the
  kit's command `prompt GB-002 emergent` — sections 4 and 9.
- `2026-12-22-worlds-moments-people.md` — section 10.
- `specs/issue-1411-constructs-audit/decisions.md` — D10 to D12.
