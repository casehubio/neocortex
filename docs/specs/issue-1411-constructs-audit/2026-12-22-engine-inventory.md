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

The second row is not one step. 26 classes in the engine call a model through its session pipeline, with 28
sets of instructions, and seven more reach one another way (section 4); reading the moment is two of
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

## 4. Steps that call a model

28 classes in the main sources hold a session pipeline directly, less ten that only wire one. That was the first
count, and the table below groups them by name and package. Read class by class afterwards (sections 4.1 to
4.4), it is a count of holders, not of model steps.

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

### 4.1 The count, corrected

- **25 of the 28 call a model with instructions of their own.** They hold 26 sets of instructions: the
  drive-description class has a second, for telling two drives apart. The situation classifier also swaps in a
  different system prompt for a character whose dispositions pull against each other (built by
  `PersonalityPromptBuilder`, not read).
- **One of the ten set aside as wiring calls a model itself** (`CognitionCore`, two sets of instructions): the
  mood of an exchange, and what another person said sorted into beliefs, desires and intentions. So by the
  session pipeline it is 26 classes and 28 sets of instructions. These two were found by searching for the
  calls that open a session; the first count searched for the classes that hold a pipeline.
- **One is a helper** (`LlmGoalInvoker`): it makes the call for goal decomposition and goal recognition.
- **One holds a pipeline and never calls a model** (`CommunitySummaryPhase`). The name of a summary it writes is
  a fixed form: "Summary: " and up to three member names.
- **One uses its pipeline only as a switch** (`KnowledgeEnrichmentPhase`). Its call goes through
  `MindMapExtractor`.
- **A second route was not counted.** Seven classes reach a model through the agent provider directly, with no
  session pipeline: `MindMapExtractor` (mindmap-intelligence), `LlmQueryClassifier` (knowledge-pipeline),
  `AgentQueryAugmenter` (rag-query-augmentation), `LlmQueryExpander` and `StepBackQueryExpander`
  (rag-expansion), `EntityFirstGenerator` and `BiomlGenerator` (generation-pipeline). The extractor is on a
  character's path: knowledge enrichment calls it, and so does a host that turns text into graph nodes. Which of
  the other six a character's recall or a host's seeding reaches was not traced, and none of the seven has a
  record below.
- **One more class opens a session** through a session registry: `NetworkElicitor` (inference-bayes-llm). It
  is outside the cognitive modules and was not read.

### 4.2 The record of each step

What each step is shown is what its message is built from; what it returns is what its instructions ask for
and its parser keeps. "Not traced" means the calling class was read and its caller was not. The reading step
is in section 6.1.

**On a tick**

| Step | Called | Shown | Returns |
|---|---|---|---|
| Situation classifier (`LlmSituationClassifier`) | Each tick, for the CAPS situation input, and by behavioural synthesis in consolidation (from the consumer guide; call sites not traced) | In the instructions: the input nodes of the CAPS topology. In the message: the description; any metadata that is not a disposition value; a suffix built from the disposition values when there are any (not read) | Nodes with a confidence. Kept: input nodes of the topology at 0.3 or more |
| Goal formation (`LlmDeductiveGoalFormationStrategy`) | In the goals part of a tick (which ticks propose, not traced) | Drives (name, level, what triggered each); the five disposition axes; beliefs; recent memories; mood as three numbers; the names of existing goals; room left for goals | Goals: a name, a description of one or two sentences, the reasoning, a share for each drive axis |
| Compound goal (`LlmCrossAxisGoalEnricher`) | When a narrative theme yields a goal proposal across drive axes (caller not traced) | The theme's label and salience; its weight on each drive axis; the present goal description; recent episodes | One sentence, which replaces the proposal's description |
| Regulation (`EmotionRegulationGenerationPhase`) | After appraisal, in two forms: choosing a strategy, or carrying out one that coping chose | Always: the emotions after appraisal (type, intensity, about whom) and recent regulation history. When present: the situation in words; effort; fatigue; cognitive load; a pinned strategy, or else the five disposition axes and three regulation capacities; the people present and how their distress is moving; coping's reinterpretation. Up to a dozen fixed passages chosen by thresholds (section 4.4) | One of ten strategies (five when social regulation is off); target emotions and drives; peak and regulated intensity; effectiveness; a narrative in the second person; a drive axis and a directive for the two environmental strategies; a person for the five social ones |
| Coping (`CopingGenerationPhase`) | By the coping loop after appraisal (entry condition not traced); it can repeat within a tick, told to choose a different strategy | A pinned strategy if any; the appraisal's own narrative; controllability and adjustability, glossed in words above 0.6 and below 0.3; the other appraisal values; the emotions; active drives; the five disposition axes; five coping tendencies, each a label and a number; the round, and the strategies already tried | One of 16 strategies; a narrative that reinterprets the situation; goal operations (create, drop, defer); changes to drive levels; attention directives |
| Another person's mind (`MentalModelOrchestrator`) | For each other person active on the tick, once a set number of signals about them has gathered and a cooldown has passed, or the buffer is full | The beliefs, desires and intentions now attributed to them (key, text, confidence, valence); the latest signals; memories, cut to 120 characters each | New or changed beliefs, desires and intentions, each with a confidence and a valence: hostile, cooperative or neutral |
| Profile of a person (`UserModelOrchestrator`) | For each other person active on the tick, once a set number of signals has gathered | Stage and familiarity; counts of exchanges that went up, down and level; the previous style, topics and preferences; the exchanges since the last synthesis, each a quality label and a description; memories, cut to 120 characters | Four texts: how the person communicates, their topics, their preferences, notes |
| Strategy learning (`StrategyLearningOrchestrator`) | On a tick and on `reflect`, once a set number of conversation cases exists | The present strategy dimensions and guidelines; engagement trends; reflective insights; engagement by person; memories, cut to 120 characters | Ranked guidelines; changes to named dimensions, within a range the instructions state and the character's make-up sets |
| Narrative (`NarrativeContentSummariser`) | When the narrative part of a tick hands it reflections (condition not traced) | Existing episodes with their valence; existing theme labels; the new reflections; memories, cut to 120 characters | New episodes (description, valence, tags, the reflections they come from); themes (label, salience, tags, a weight on each of four drive axes) |
| Reflection (`LlmReflectionSynthesizer`) | By the reflection part of a tick (condition not traced) | Experience trajectories: the case, how it ended, and each step's event type, turn, text, status and result; entities that recur; insights already held | One to five rules of the form "when X, do or avoid Y", each naming its source cases and turns |

**When an exchange is recorded** (`recordInteraction`)

| Step | Called | Shown | Returns |
|---|---|---|---|
| Mood of an exchange (`CognitionCore`) | Only when mood is on, the host gave no mood signal with the exchange, and appraisal is off | What the other person said and what the agent answered, each cut to 200 characters | Three numbers from -0.3 to 0.3 (pleasure, arousal, dominance) and a cause |
| What the other said (`CognitionCore`) | When the mental model is on; also `deferredBdiExtraction`, called by the host | The other person's id and what they said, cut to 500 characters | Beliefs, desires and intentions, each a short key, a text and a type. This is the fifth step the kit's stand-in knows |

**Called by the host**

| Step | Called | Shown | Returns |
|---|---|---|---|
| Inner life (`InnerLifeOrchestrator`) | `innerLife().tick(...)`; never by a tick. Before the call: a civility check, a non-verbal bid, and a minimum of observations and of novelty unless a quiet period has triggered | In the instructions: any sections the host adds, rendered from the present state. In the message: the name (for a briefed character also the descriptor's briefing; for an emergent one the name only); disposition terms with weights; recent observations; reflections; the channels | A score, what to say, a channel |

**Off the tick**

| Step | Called | Shown | Returns |
|---|---|---|---|
| Merging memories (`LlmConsolidationSummariser`) | When memory fragments are merged (caller not traced) | The fragments' texts | One paragraph |
| Goal decomposition (`LlmCognitiveGoalDecomposer`) | Consolidation, `GoalResolutionPhase` | The goal; the other goals | Sub-goals with a horizon; relationships among them |
| Goal recognition (`LlmCognitiveGoalRecognizer`) | Consolidation, `GoalRecognitionPhase` | The existing goals; a text | Goals the text states or implies, with origin, horizon and confidence |
| Search disposition (`SearchBudgetDescriptionGenerationPhase`) | Consolidation | The agent's id; steepness and midpoint numbers for breadth, laterality, depth and convergence; channel tendencies; when set, the extreme tolerance, fatigue effects and capacity ceilings | Two or three sentences in the second person for the normal range, and the same for extreme pressure and for capacity limits when asked |
| Self-standard (`SelfStandardDerivationPhase`) | Consolidation; skipped with no drive nodes | A drive's type and level; the names of the formation memories behind it, or a second form of the message with none | Two or three sentences in the second person |
| Model of another (`OtherModelDerivationPhase`) | Consolidation; skipped with no drive nodes | The character's drives with levels; formation memory names; the relationship with the other person | Four passages: what is sensed when the other is in distress, what the other values, what hits them hardest, what the bond rests on |
| Curiosity (`CuriosityDescriptionGenerationPhase`) | Consolidation | The agent's id; the kind of curiosity; comprehension; focus; how near the gap is; the number of gaps; a recurring-thought pattern if there is one | Three to five sentences in the second person |
| Drive description (`DriveDescriptionGenerationPhase`) | Consolidation; skipped with no drive nodes, or when descriptions exist | The drive's type and level; its body territory and primary channels; the character's other pulls; the personality profile; attachment style with two numbers; formation memories; relationships; what the character thinks about named people and how their feeling toward them has moved; patterns across domains | A description of three to five sentences; with relationships, a passage for each relationship role |
| Telling two drives apart (same class) | Consolidation, after the descriptions | The formation memories of two drives | Three or four sentences on how the two pulls feel different |
| Priority signature (`PrioritySignatureDerivationPhase`) | Consolidation; skipped with no drive nodes | Two drives with their descriptions; formation memory names | Two or three sentences on how the body settles between them |
| Belief revision (`BeliefRevisionPhase`) | Consolidation | The character; its beliefs, each with an id and a confidence; recent evidence with its event type | Contradicted beliefs: the evidence, the reasoning, a strength, and a revised belief in one sentence |
| Dissonance (`DissonanceDetectionPhase`) | Consolidation | The character; its beliefs; its behavioural patterns | Contradictions: the two elements, a strength, CAPS activations for each, the reasoning |
| Edge inference (`EdgeInferencePhase`) | Consolidation, one call for each agent (consumer guide) | Pairs of entities, how often they occur together, and the context | Relationships from a fixed list of 29 types |
| Contradiction resolution (`ContradictionResolutionPhase`) | Consolidation | An entity with several edges of one type to different targets; each target's type and confidence | For each target: keep, refine with a new type, or remove |
| Knowledge enrichment (`KnowledgeEnrichmentPhase`, through `MindMapExtractor`) | Consolidation, for entities whose knowledge gap is over a threshold | The entity type and its expected properties; each entity's name, gap, completeness, missing fields, existing properties and known connections; the task "Fill in missing knowledge for the entities below. Use only well-established facts." | Entities and relationships, all forced to the confidence "inferred" and marked `source=llm-enrichment` |

### 4.3 What a step is shown besides its message: its own earlier calls

Every step reaches the model through a session of the platform's pipeline. As the pipeline's code reads
(`SessionPipeline.openSession`, `ManagedSession.query`, `ParallelLlmExecutor`; platform repository, read
only): a session opened under a key that is already open is the same session; under the default policy it is
cleared only when its estimated size (characters over four) passes the pipeline's limit, and never when that
limit is zero; a session unused for five minutes is closed, by default. Until one of those happens the model
has that session's earlier messages and replies before it. This is read from the code. It has not been
observed in a run.

| How the session is held | Steps | What the model has before it besides this call |
|---|---|---|
| One for each character, cleared before every call | The reading (appraisal) | Nothing |
| One for each thread, cleared before every call | Merging memories | Nothing |
| One for each thread, released after the call | Reflection | Nothing |
| A new one for every call, never released | Situation classifier | Nothing. The sessions stay open until idle for five minutes |
| One for each character and step, default policy, never released | Goal formation, compound goal, regulation, coping, another person's mind, profile of a person, strategy learning, narrative, inner life, mood of an exchange, what the other said (11) | That step's earlier calls for that character. For coping, the earlier rounds of the same tick. For the steps about other people, the calls about every other person |
| Up to six for each run of a phase, named by the phase and not by the character, shared by the run's tasks, released at its end | The eleven sets of instructions run in consolidation; goal decomposition and recognition | Earlier tasks of the same run |

What follows from it:

1. **A step's reply does not depend only on what its message is built from.** For eleven steps it also depends
   on that step's earlier calls, and on how long ago they were: the same state gives the model different input
   when five minutes lie between two ticks than when they do not.
2. **The carried text is outside the engine's state.** A session's conversation is held by the pipeline and
   the backend; no step reads it back. A restored character's steps start from empty sessions while the
   character it was saved from goes on with full ones. Not checked against the fields of the save point.
3. **In consolidation one character's task can run in a session that has just served another's.** Read for
   seven sets of instructions (drive description, telling two drives apart, self-standard, model of another,
   priority signature, search disposition, curiosity): the tasks of every character go into one list and run
   on up to six sessions; from the seventh task on, a session has an earlier task's message and reply before
   it, which for five of the seven carries that character's formation memories. What one character may see
   is otherwise decided node by node (consumer guide, Whose is it); this route passes that rule by. Whether a
   reply ever shows it is not known. The task lists of belief revision, dissonance, edge inference and
   contradiction resolution were not read.
4. **The inner-life step's instructions can change between calls and the session keeps the first.** Its
   system prompt carries host sections rendered from the present state, and it opens its session under a
   fixed key. As the code reads, the later text does not reach the model while the session lives. With no
   host sections the instructions are constant and this does not arise. Strategy learning writes one
   number into its instructions the same way; that number moves only when the character's derived defaults
   do.

An earlier audit (issue #935, closed 2026-11-13) found the steps on the tick sharing one session among all
characters, called it a correctness fault, and gave each character its own session for each step. It also
asked, for each step, whether earlier calls in a session should be before the model at all, to be decided
step by step; its close records no such decision. Its table listed the consolidation phases as still to be
looked at. Points 1 and 3 above are those two questions, still open.

Filed 2026-12-22: #1451 (point 1, the eleven steps), #1452 (point 3, consolidation), #1453 (point 4, the
inner-life instructions). A direct Claude backend for the platform's agent provider: casehubio/platform#1201.

None of this touches the kit's stored results: the kit's engine runs these steps on a stand-in and makes only
the reply through a model, one process for each call. It matters the first time a real model is put behind an
internal step: a trial is independent of the last one only if no session outlives it.

### 4.4 What the instructions and messages carry besides values

- **Fixed passages chosen by thresholds, in the regulation message.** Fatigue above 0.7 ("Your reappraisal
  capacity is depleted. … You MUST choose ATTENTIONAL_DEPLOYMENT") and above 0.5; high cognitive load ("You
  MUST choose one of these two"); a strategy failing, or broken through; the largest of three capacities at 0.6
  or more ("Your instinct is to control the outward expression. … Choose RESPONSE_MODULATION", and one each for
  reappraisal and for shifting attention); a first impulse followed by reappraisal when reappraisal capacity is
  0.40 or more ("Choose COGNITIVE_CHANGE"); and for shame or remorse: shallow processing under high grandiosity
  with high callousness, compounding after repeated episodes, shame before someone close, and two passages for
  an avoidant character ("Choose SITUATION_SELECTION"). Each is computed from stored values, which the rule on
  who reads a situation allows. Each is also a claim about how people regulate. Whether the provenance register
  covers them was not checked.
- **Rules of thumb in the instructions.** Regulation: high intensity favours distraction and low to moderate
  favours reappraisal; "high neuroticism → more RESPONSE_MODULATION, high openness → more COGNITIVE_CHANGE, high
  conscientiousness → more SITUATION_SELECTION". Coping: high controllability favours changing what one plans,
  low favours changing what one believes or wants; "conscientious → PLANNING, neurotic → AVOIDANCE/DENIAL, open →
  POSITIVE_REINTERPRETATION, agreeable+extraverted → support-seeking". Drive description: "high Callousness
  means the sympathy region is quiet; high Suspiciousness means shoulders square before worry registers".
  Register cover not checked.
- **A demand on wording, made so that code can detect it.** Coping's narrative "MUST express the reinterpreted
  agency level in concrete, direct language", with the words to use ("control", "manage", "choose" for more
  agency; "trapped", "helpless", "stuck" for less): "the reinterpretation must shift the language detectably".
  Something downstream reads those words. Which code was not traced; it is a candidate for the list of places
  where mechanical code decides what words mean (M1, section 11).
- **Names of theories and constructs.** The instructions of regulation name "process model", and its message
  can name "extended process model" and "compass of shame"; the classifier and dissonance instructions name
  CAPS; the mental-model instructions name BDI. These are instructions of internal steps, not the character's
  own prompt. A step's narrative can reach that prompt; whether a name comes back in a narrative has not been
  looked for.
- **Fixed self-descriptions written when the model gives nothing.** The search-disposition and curiosity
  phases write fixed sentences in the second person into the character's graph when the reply is empty or
  unreadable, the call fails, or there is no pipeline: "Pressure sharpens you. Your focus narrows to essential
  threads and holds there."; "There's a gap in what you know and it won't leave you alone." Which sentence is
  picked by thresholds. The kit's stand-in answers `{}` to both steps, so these are what the kit's engine
  would store if it ran them (whether it does was not checked). One more writer for section 8.
- **A step that asks the model for what it knows.** Knowledge enrichment asks for "well-established facts"
  about named entities and writes them into the graph as inferred. It is the one step found whose purpose is to
  bring in the model's own knowledge. Whether an emergent character's pipeline runs it was not traced.
- **A list written by hand.** The dissonance instructions name ten CAPS node ids and "etc."; they are not read
  from the topology, as the classifier's are.
- **Worked examples with content.** The instructions for sorting what another person said give three example
  entries about one real inventor (free energy for all, recognition for work on alternating current, a named
  tower). The mood instructions give an example reply with numbers and the cause "mutual intellectual
  recognition". An example in instructions is text a model can echo, and the first is knowledge of a person
  inside the engine. Whether a reply has ever carried either was not looked for. Three more sample replies
  carry numbers where the rest carry placeholders: the model of another's mind (confidences 0.8, 0.7 and
  0.5 beside the valences neutral, cooperative and hostile), coping (a drive change of -0.2) and strategy
  learning (style changes of -0.1 and 0.05). A search of the main sources for a list of well-known names
  found no second case of a person; the seven classes on the second route were not read for samples.
  Filed as #1456.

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

**What the register does not cover.** Its 292 keys fall in 27 areas: 20 derivation methods, `seed`, `drive`,
`habituation`, `regulation`, two entries on the order of regulation and one habit term. All are about how a make-up sets a character's parameters, or
about seeding. The rules by which an observed event becomes a feeling and is put in words are not in it: the 23
cuts and two ramp widths of the emotion mapping, the thresholds and floor of the prospect settling, the cut-offs
for "mild" and "strong", and the calibration lines in the reading step's instructions (section 6). Where the
code labels these it calls them design choices, which is not one of the seven labels. So the register is the
denominator for make-up, and there is none yet for the rest.

## 6. Readings

### 6.1 The step that makes the reading

`LlmAppraisalStrategy`, read in full. It was the first model step to have its record written; the others are in
section 4.2.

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
standards 0.5, 0.7; self-agency 0.5; other-agency 0.3, 0.5; still-to-come 0.5.

**A check the reading leaves out.** Five checks then behave unlike any value they could have been given:
conduciveness (interest needs no valence, disappointment cannot fire), controllability (taken as 0.5 with a
strict comparison: no anger, no remorse, no gratitude from low control), and self-agency, other-agency and
still-to-come (each counts as met). The other five take a value: relevance, novelty and urgency 0; the two
standards 1.

**Ways of reaching an emotion: 19, when all ten checks are given** and each cut is taken at its centre.
Thirteen emotions have the one condition in the table. Fear has two: control below 0.4; control up to 0.6 when
urgency is above 0.7. Distress has four, by control: low control and the event has already happened; middling
control (above the fear limit, not above 0.5), whatever else; high control and one's own fault; high control
and nobody caused it. With urgency high and control between 0.5 and 0.6, fear and anger come together. These 19
are the kinds of moment for "a feeling from an event", derived from the mapping. A left-out check adds variants
(gratitude from low control when no attribution is given; fear under high urgency when control is not given):
they belong to what the reading step can get wrong, not to kinds of moment. The list in
`2026-12-22-worlds-moments-people.md` has not yet been set against the 19.

**Regions and combinations.** The cuts divide the ten checks into 4, 5, 4, 4, 3, 3, 3, 2, 3 and 2 intervals:
103,680 regions when all ten are given, 466,560 with the left-out states. Taking each cut at its centre:

| | All ten given | With left-out states |
|---|---|---|
| Regions | 103,680 | 466,560 |
| Distinct sets of emotions | 210 | 290 |
| Regions where nothing is felt | 38,016 | 184,680 |
| Most emotions at once | 7 | 7 |

Nine emotions can be felt alone (anger, disappointment, distress, fear, interest, joy, remorse, reproach,
shame). Six never are: admiration, gratitude, hope, pride, relief and satisfaction each need a good event, which
gives joy. 42 of the 105 pairs never come together. Remorse and shame do not depend on whether the event is good
or bad, so they appear beside joy.

**Ramps.** The mapper blends across each cut (half-width 0.10) instead of switching, and several cuts sit 0.1
apart (relevance 0.2 and 0.3; controllability 0.4, 0.5, 0.6; novelty 0.3, 0.4, 0.5; internal standards 0.5 and
0.6), so some regions hold no reading at which every weight is 0 or 1. Blends give sets the cuts do not: at
relevance 0.20, conduciveness 0.15, novelty 1.0 and still to come, hope is 0.016 and joy falls under the 0.01
floor, so hope stands alone. An earlier figure in this section (516 sets from 131,220 readings) came from a
sweep with three of its levels inside ramps; it mixed the two and is withdrawn.

**Size on a real model's grid.** A model's values sat on a 0.05 grid (section 6.1). That is 21 values a check
(41 for conduciveness), and one more for each left-out state that differs: 40,182,456,881,952 readings in all,
which cannot be swept. But no emotion reads all ten checks:

| Emotion | Checks it reads | Readings |
|---|---|---|
| Joy, disappointment | 2 | 882 each |
| Remorse, shame, reproach | 3 | 9,702 each |
| Interest, relief, satisfaction | 3 | 18,522 each |
| Hope, pride, admiration | 4 | 407,484 each |
| Gratitude | 4 | 426,888 |
| Fear, anger | 5 | 8,964,648 each |
| Distress | 7 | 4,141,667,376 |

The fourteen emotions other than distress have 19,665,072 readings between them, few enough to check every one
in a build. Distress is defined as the share of a bad event that is neither fear nor anger.

All counts in this section come from a scratch restatement of the conditions above, not from the mapper; a
sweep of the mapper itself replaces them when the kit has one.

A golden at this layer is a rule over a region (no fear when the event is not bad; fear rises as control falls;
half weight exactly on a cut), checked on every reading the emotion can be given, not one case.

**Tendencies.** `mapTendencies` produces seven of the eight kinds the appraisal instructions name; it never
produces rejection (whether anything else does was not checked). It uses hard cuts, at other values than the
emotions' ramps (conduciveness ±0.3 against ±0.2): between 0.2 and 0.3 there is joy with no approach.

**Other producers.** The emotion type has 23 values. `EmotionMapper` produces the 15 above. `ProspectEmotions`
produces relief, fears-confirmed, satisfaction and disappointment from what was feared or hoped before (section
6.3). Pity has a producer that no caller reaches (issue #1422). For gloating and gratification no producer was
found. The rest are not traced yet.

### 6.3 The path of an observed event

`AppraisalTickParticipant` takes the reading through eight stages and names each one for tracing, so a check
with no model can read what each stage handed the next.

| Stage | What happens |
|---|---|
| `appraisal.context` | What the reading step is given (section 6.1) |
| `appraisal.raw` | The reading, the emotions the mapper made of it, and which checks were left out |
| `appraisal.prospect` | Relief, fears-confirmed, satisfaction and disappointment are settled from the fear or hope held before: what is left of the previous appraisal's, or one held about a dated event, whichever is larger. The mapper's own relief, satisfaction and disappointment are discarded here |
| `appraisal.interaction-shift` | With a partner: impatience lowers conduciveness and raises other-agency and urgency, boredom lowers relevance, and the mapper runs again. Only anger, its family and distress are taken from the second mapping |
| `appraisal.habituation` | Each earlier meeting with the same words (from the same person) that still counts takes a share of every emotion; a provoking act weakens the decrement |
| `appraisal.reactivity` | The make-up's gain on negative and on positive emotions |
| `appraisal.interaction-amplify` | With a partner: irritation and depletion raise the anger family, with a floor |
| `appraisal.felt` | What is felt |

Three things follow.

- **On this path the mapper's relief, satisfaction and disappointment never survive.** They are felt only when a
  fear or hope was held. The reading step is also called by the coping loop (`CopingMicroLoop`), where nothing
  settles prospects and the mapper's three stand.
- **The settling uses hard cuts where the mapper uses ramps**: a held fear or hope above 0.2, conduciveness
  beyond ±0.2, relevance at least 0.2, and a floor of 0.05 against the mapper's 0.01. The mapper's ramps were
  added because a real model's conduciveness sat exactly on ±0.20 in one reply in ten; at exactly 0.20, joy is
  at half weight and relief does not fire. Not filed as an issue.
- **The mapper has two callers** (`LlmAppraisalStrategy`, `InteractionModulation`) and the reading step two
  (`AppraisalTickParticipant`, `CopingMicroLoop`). Goal appraisal is a different interface with three callers,
  not traced here.

**Habituation** (`HabituationResponse`, read in full): what remains is (1 − share) to the power of the
repetitions that still count. The share is 0.017 for an emotion whose pleasure is negative and 0.04 for a
positive one, times the character's rate over 0.2. Repetitions halve every 30 minutes without the stimulus. The
stimulus is the situation's words (with the partner's name when interaction dynamics is live), so a reworded
event is a new one.

**Reactivity** (`ReactivityGain`, read in full): an intensity i becomes 1 − (1 − i) to the power of the gain,
with one gain for negative emotions and one for positive. The four prospect outcomes are left alone.

The two interaction stages were read only as far as the table says; their ranges are not derived yet.

### 6.4 From what is felt to the prompt

`AppraisalPromptSection`, read in full, prints one of three things:

1. the narrative a regulation step left, as given (a model's words);
2. else the reading's narrative, as given (a model's words; issue #1423);
3. else a computed sentence: "You feel" and each emotion of the result, joined by commas and "and". Each is the
   emotion's name in lower case, with "mild" in front at 0.4 or less and "strong" above 0.7. Then one fixed
   sentence for each tendency above 0.3: nine with no target ("You want to get away.") and eight more that name
   one ("You want to get away from …").

On this path that is 16 emotion names (the 12 of the mapper that survive and the 4 prospect outcomes) in 3
strengths, 48 phrases, and 17 tendency sentences. With a reading given by hand and no narrative, the third form
is what a model is shown; with a model's reading it never is. Whether a faint emotion is dropped before it
reaches this section was not checked. The three cut-offs are prompt settings (`PromptRenderingConfig`).

### 6.5 What make-up can change on this path

Of the seven appraisal weights derived from make-up, the path of an observed event reads two: the gains on
negative and positive emotions. Fear onset, urgency weight and relationship weight are read by goal appraisal
(`HeuristicGoalAppraisal`) and by `MoodCongruentGoalAppraisal`, which is left unwired on purpose. The two
standards strictnesses are read only by `HeuristicActionAppraisal`, also unwired on purpose, and by the metadata
enricher (search of the main sources, 2026-12-22). So on an observed event make-up acts in three ways: through
what the model makes of the traits it is shown, through the two gains, and through the habituation rate.

### 6.6 The derived kinds set against the written lists

**The 19 ways against the catalogue's 16 moments** for "a feeling from an event"
(`2026-12-22-worlds-moments-people.md`, section 3). Which way a written moment belongs to is the author's
expectation of how it would be read, not something the engine decides.

| Way (section 6.2) | Written moments that fit |
|---|---|
| Joy | A gain; a windfall nobody earned |
| Fear, low control | none |
| Fear, some control and urgent | none |
| Anger | A setback someone caused; a slight; blame that is not deserved |
| Distress, low control, already happened | A loss |
| Distress, some control, not urgent | none |
| Distress, own fault | Blame that is deserved; one's own mistake |
| Distress, nobody caused it | A setback nobody caused |
| Hope | none |
| Interest | Something new |
| Remorse, shame | Blame that is deserved; one's own mistake, seen or unseen |
| Reproach | A rule broken by another; blame that is not deserved |
| Pride | Praise |
| Gratitude | A favour |
| Admiration | none |
| Relief, satisfaction, disappointment from the mapper | Discarded on the path (section 6.3) |

- **Ways with no written moment: 5.** A threat still to come; an urgent threat one can partly do something
  about; a bad turn one could partly handle; good news of something still ahead; another person doing
  something fine.
- **Written moments with no way of their own: 4.** A near miss (relief needs a fear held before) and the same
  thing again (habituation) belong to the next tier. A windfall is the "no pride, no gratitude" side of a pair.
  One's own mistake seen or unseen differs in something none of the ten checks holds; the mapping splits
  remorse from shame by whether one could have done otherwise.
- **Not in either list:** an event that does not matter to the character, which gives nothing. It is the
  smallest case there is (relevance, the one check every emotion reads).

**The 23 cuts against the design's nine tier 1 rows.** A cut is the smallest flip there is: two readings that
differ in one check, on either side of one cut. The nine rows flip 7 of the ten checks: conduciveness (twice),
still-to-come (twice), other-agency, self-agency together with other-agency, controllability, external
standards and novelty. They never flip relevance, urgency or internal standards, so the 7 cuts on those are
never crossed. The other 16 are crossed, but not one at a time: with a scale of low and high, a flip crosses
every cut on its check together (three on controllability, three on novelty), and "good or bad" crosses all
four on conduciveness.

### 6.7 Where a model's readings actually fall

The regions of section 6.2 are what the mapper can tell apart. What a model's reading can tell apart is a
separate question, and the repository already holds data on it: the cached replies of six earlier real-model
runs (`cognition-longitudinal/realmodel-runs/`, 2026-11-29 to 2026-12-02). Counted 2026-12-22 with no model call:
1,704 readings, all from haiku, over 713 distinct prompts and 36 situation texts.

**Readings use a small part of the space.** Over the nine checks every run has there are 51,840 regions; the
readings fall in 273. Half of them are in 18 regions, 80% in 69, 95% in 188. The mapper makes 65 distinct sets
of emotions of them: 5 sets hold half the readings, 16 hold 80%, 31 hold 95%. One situation read for different
characters, moods and repeats spreads over many regions: 58 for an ambiguous remark ("interesting choice"), 34
for a plain insult.

**How well a cut is held.** Where one prompt was asked more than once (415 prompts, 2,137 pairs of readings),
the share of pairs that fell on different sides of a cut:

| Held (under 4%) | Middling (4 to 8%) | Not held (14 to 18%) |
|---|---|---|
| relevance 0.2; conduciveness −0.2, 0, 0.2, 0.6; urgency 0.7; external standards 0.7; self-agency 0.5; other-agency 0.3; novelty 0.5 | relevance 0.3, 0.5; controllability 0.6; novelty 0.4; urgency 0.3; internal standards 0.5; external standards 0.5; other-agency 0.5 | controllability 0.4, 0.5; novelty 0.3; internal standards 0.6; still-to-come 0.5 |

The spread of one check within a prompt is small (mean standard deviation 0.02 to 0.03). The cuts that are not
held are the ones that sit 0.1 apart or in the middle of where the readings cluster: 63% of controllability
values and 68% of novelty values are within 0.05 of a cut.

**One side barely reached.** Relevance below 0.2: 12 readings of 1,704. Novelty above 0.5: 37. Conduciveness
above 0.6: 64. Urgency above 0.7: 84. Self-agency above 0.5: 140. A cut like these counts as held in the table
above only because almost nothing is on its far side.

**The checks move together.** 11 of the 36 pairs of checks correlate at 0.5 or more (conduciveness with
external standards 0.86; relevance with urgency 0.80).

**Characters in this data.** The cache holds ten character definitions (trait list and disposition), five of
them with no trait list, and they are tangled with the version of the instructions and with mood. It cannot say
how many characters a model tells apart. A rough look, by a criterion chosen for this look (means of some check
differ by 0.1 or more and by more than twice the spread within a character): on one situation, of five to seven
characters, the largest set in which every pair is told apart is four (six in one case), and most of the
difference between characters sits in one check, controllability.

**What this data cannot say.** The situations were written for other tests: 554 of the readings are of one
situation, and most are a slight by another person. So a side that is barely reached may never have been shown,
and the ties between checks are partly ties between these situations. The runs used earlier versions of the
reading step's instructions, and 826 readings have no still-to-come. One model only. The numbers are from a
scratch script over the cache files; regions are counted with each cut taken at its centre.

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
a name held elsewhere: the appraisal step, which passes the eight names of section 6.3, and the core's push of
emotions on mood, which includes `mood.push.action`. That is at least 25 named stages. These are the points
where a check with no model can read what one stage handed the next.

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
- For the model steps (section 4.2): the callers marked "not traced" there, and so the exact condition under
  which seven of the steps run; `PersonalityPromptBuilder`, which builds the classifier's second system prompt
  and its message suffix; a record for `MindMapExtractor` and the six other classes that reach a model through
  the agent provider directly, and which of them a character's path reaches.
- Whether the provenance register covers the fixed passages and rules of thumb in the instructions of
  regulation, coping and drive description (section 4.4), and the calibration lines of the reading step
  (section 6.1).
- What reads the wording that coping's narrative is told to use (section 4.4).
- The task lists of the consolidation phases other than drive description: whether one run holds tasks of
  several characters (section 4.3).
- Whether the kit's engine runs the consolidation phases that write fixed sentences when the model gives
  nothing (section 4.4).
- The ranges of the later stages of the appraisal path (habituation, reactivity, the two interaction stages).
- The state a test can read after a tick (emotions, mood, drives, goals, prospects, habituation, how each other
  person is held, beliefs, what was recalled).
- What a host can give the engine on a tick and between ticks.
- The 71 node-writing places and the memory writers, sorted by who composes the words.
- Every place where mechanical code decides what a situation means (M1 in `cognitive-tck/TODO.md`). Candidates
  from this pass: `SituationDeriver` (which situations stand for a category), `TemplateTextGenerator` (which
  words stand for a tendency).
- Whether recall can fire on the kit's in-memory store (issue #1426): not checked here.

## 12. Where the reviewed design and this inventory differ

The design (`2026-12-22-cognitive-tck-grid-design.md`, after three review rounds) was written before sections 6
to 9 here. Each point below is something to carry into it; none is changed there yet.

| Design says | The engine has | Section here |
|---|---|---|
| A cell's first tick runs cold-start seeding (its section 4.1) | Seeding stores memories and beliefs in fixed wording, which the rule on remembered text forbids. Open decision | 8, 9 |
| Tier 1 is 9 behaviours, taken from the rationale | 19 ways of reaching the mapper's 15 emotions. The nine rows cover 13. Not covered: fear from urgency at middling control; distress at middling control; distress from one's own fault. The other three (the mapper's relief, satisfaction, disappointment) never survive the path | 6.2, 6.3 |
| One row for "gratitude or admiration" | Two emotions with different conditions (gratitude: good, other-agency above 0.3; admiration: conduciveness above 0.6, external standards above 0.7, other-agency above 0.5) | 6.2 |
| The hand reading has two levels, 0.1 and 0.9, for nine checks (its section 3.1) | The cuts make up to four intervals a check. The scale reaches 2,560 of the 103,680 regions and 111 of the 210 sets of emotions; it cannot place control between 0.4 and 0.6, so two of the 19 ways cannot be written | 6.2 |
| "Update the psyche" is one link | On the appraisal path alone it is seven mechanical stages after the reading, each named for tracing and each testable over its own range with no call | 6.3 |
| Relief and the other three prospect emotions are tier 2 rows judged by a pair | Their settling uses hard cuts at values where a model's replies cluster; a reading exactly on ±0.20 gives no relief | 6.3 |
| Model steps named: appraisal, goal formation, regulation, coping, theory of mind "and others" | 26 classes call a model through the session pipeline, with 28 sets of instructions; seven more reach one through the agent provider | 4 |
| A model step inside the engine is checked over what it is shown (also assumed in section 1 here) | Eleven steps keep one session for each character and do not clear it between calls, so the model also has that step's earlier calls before it; consolidation shares sessions among the tasks of a run. A trial is independent only if no session outlives it | 4.3 |
| The rule on remembered text: no fixed wording | Two consolidation phases write fixed sentences when the model gives nothing; the regulation message carries fixed passages chosen by thresholds | 4.4 |
| Each tier is sampled, and a world is drawn by a rule | Every region of a mechanism with no model in it can be checked exhaustively (19,665,072 readings for fourteen emotions); sampling is needed only where a model reads words | 1, 6.2 |

## 13. People: the archetypes declared in eidos

Read 2026-12-22 in the eidos repository (read only), with no model call.

- **48 archetypes**: 12 families of 4 (`archetypes.yaml`). eidos's own write-up gives the set's source as a
  book on archetypes in branding (Hartwell and Chen, 2012); that source was not read here.
- **What an archetype carries**: a label, a description, adjectives that fit and that do not, and lists of
  personality types it has an affinity with. The rest of this section calls those "type codes": four-letter codes
  and numbered types from two typologies.
- **Where its numbers come from**: a character declared by archetype alone gets its disposition from the first
  four-letter code in the archetype's list (`ArchetypeDeriver#deriveDispositionFromArchetype`), and the five
  disposition axes are sums over that code's four letters.
- **So 48 archetypes give 16 disposition profiles.** Six archetypes share one (advocate, liberator, matchmaker,
  activist, mentor, ambassador); five share another. Four pairs are the same even when the family is counted:
  angel and healer; dreamer and idealist; clown and entertainer; engineer and scientist. Counting family and
  first code together there are 44 distinct combinations.
- **Family adds numbers only under a situational mode**: 632 facet shifts over 60 pairs of family and mode
  (stress, flow, three social modes), every one marked `estimated`.
- **Not traced**: where an archetype's resting facet scores come from (the 25 facets of `AmpdFacets`), and so
  whether two archetypes with one disposition profile can still differ in facets.

Beyond those numbers, what separates one archetype from another is its words. In an emergent character, authored
words on a character are briefing. So before any model is asked, the number of people that archetypes alone can
make different through the engine's numbers is 16 on disposition, and at most 44 once a situational mode is
active.

## References

- `/Users/mdproctor/claude/casehub/eidos`: `vocab/src/main/resources/META-INF/eidos/archetypes.yaml`,
  `archetype-situational-profiles.yaml`, `runtime/.../registrar/ArchetypeDeriver.java`,
  `api/.../AmpdFacets.java`, `docs/blog/2026-09-21-mdp58-from-combinations-to-archetypes.md` — section 13.
- `cognition-longitudinal/realmodel-runs/` (cache files of six runs) — section 6.7.
- `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java` (`capabilityManifest`) — section 2.
- Type hierarchy of `CognitionTickParticipant`, `ConsolidationPhase`, `CognitionPromptRenderer` (IDE index) — section 3.
- Imports of the session pipeline in the main sources (IDE search) — section 4.
- The 27 classes of section 4 other than the reading step: instructions, message builders and the lines that
  open a session, read 2026-12-22 (`cognition/.../goal`, `regulation`, `coping`, `mentalmodel`, `usermodel`,
  `strategy`, `narrative`, `reflection`, `innerlife`, `memory`, `belief`, `dissonance`;
  `mindmap-intelligence/.../goal` and `consolidation`; `caps-llm-classifier`) — sections 4.1 to 4.4.
- Imports of the agent provider in the main sources (IDE search) — section 4.1.
- `/Users/mdproctor/claude/casehub/platform` (read only): `agent-session-core/.../session/SessionPipeline.java`,
  `ManagedSession.java`, `ClearingPolicy.java`, `ParallelLlmExecutor.java`, `SessionLifecycleManager.java`
  (`acquire`, `release`) — section 4.3.
- `docs/guides/consumer-guide.md`, What a host must call — when the steps of section 4.2 run.
- `docs/research/provenance-register.yaml` — section 5 (292 entries: 284 live, 8 removed and kept with their proof).
- `cognition/src/main/java/io/casehub/neocortex/cognition/appraisal/EmotionMapper.java`, `ProspectEmotions.java`
  (both in full), `LlmAppraisalStrategy.java` (instructions and message), `AppraisalTickParticipant.java` (lines
  296 to 462), `cognition/.../interaction/InteractionModulation.java` (`shiftAppraisal`) — section 6.
- `2026-12-22-cognitive-tck-grid-design.md`, read in full after the review — section 12.
- `cognition/src/test/java/io/casehub/neocortex/cognition/flow/PipelineFlowTest.java`, `SignalCensusTest.java` — section 7.
- `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/` (`TemplateTextGenerator`,
  `SyntheticGraphWriter`, `SituationDeriver`, `SeedContentPlanner`, `GenerationConfig`, `CognitiveGraphGenerator`,
  `CognitiveGraphColdStartSeeder`) — sections 8 and 9.
- `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/Engine.java`, `ScriptedSeams.java`; the
  kit's command `prompt GB-002 emergent` — sections 4 and 9.
- `2026-12-22-worlds-moments-people.md` — section 10.
- `specs/issue-1411-constructs-audit/decisions.md` — D10 to D12.
