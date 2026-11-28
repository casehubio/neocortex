# Neocortex cognitive review 2 — progress since c3230fd, and readiness for empirical testing

Date: 2026-11-28. Reviewed: neocortex `a3e191d` (137 commits after the first review), agency `1505621`, examples `a089e0d`, eidos `62b727e`. Nothing in any repo was changed.

Status column, as before:

- **V** — I checked the code path myself, or ran the real Java.
- **R** — a reviewer read the code path end to end; I did not re-verify it. Line numbers in R items are approximate. Numbers marked "replica" come from a reviewer's Python re-implementation, not the Java.

Tests on latest main, run locally: cognition 1,422 (1 failing), mindmap-intelligence, cognitive-index, caps-engine and cognitive-runtime 1,565 combined (all passing).

---

## 1. Verdict

The fix round was real work and a good share of it holds. It is not yet safe to start measuring, for three reasons:

1. **Some fixes introduced new errors that would be measured as cognition.** The clearest: the new emotion mappings make ADMIRATION the strongest emotion on almost any input, so negative events barely move mood.
2. **Several fixes are in the code but not reached.** The regulation fixes (fatigue pool, regulated mood shift, coping) are not passed by the core's own wiring.
3. **No host runs the reviewed pipeline.** wacky-manor on `examples` main is written against an API that neocortex and agency no longer have, and its default mode never ticks cognition. agency is unchanged on the two findings that mattered most there.

Separately from correctness, the stated goal ("emergent … free of briefing and scripting") is not what the current prompts do. Section 5 covers that; it is the most important thing to decide before designing the measurements.

---

## 2. What is now good

| Area | What holds | Status |
|---|---|---|
| CAPS settling | No input gives 0 attractors (was 14). Threat and reward inputs share 0 attractors (was 14). Reward → approach 0.58; threat → flight 0.22. Opposite personalities differ by 0.35 in settled state (was 0.18). | V (run) |
| Mood numerics | Decay runs before new signals; decay is wall-clock exponential; repeated pushes saturate asymptotically, not at a hard clamp; goal emotions are a bounded set-point bias (about +0.12 pleasure for five hopeful goals, replica). | V (code), R (replica) |
| Config | `CognitionConfig` is an EnumSet and `all()` really enables everything. | V |
| Builder | One `CognitivePipelineBuilder` path used by factory, agency-spring, manor and the harness; search budget, ToM, dissonance, situational personality wired in the factory. | R |
| Drives | Single smoothing per tick; modulation merge; signed personality pole; a drive at 0 can recover. | R |
| Higher cognition | Mental-model decay is idempotent; mental-model and user-model signals accumulate across ticks; hygiene groups by pairwise similarity; reflection keeps unlinked heuristics; goal surfacing no longer writes synthetic memories. | R |
| Consolidation | Attention accumulator and significance reset are tenant-keyed; tenants are discovered dynamically; SQL-side trait filter; goal-affect no longer floods the experience store; ConversationBridge no longer mints STATED 1.0 nodes; `RecurringThoughtPhase` is discovered and its artifacts reach the core. | R |
| Derivation | Anxiousness now lowers the fear threshold; per-agent mood baseline reaches `MoodOrchestrator`; `updateBase` only on change; absent facets are neutral for expression styles; recency uses a live clock. | R |
| wacky-manor | Memory-domain mismatch fixed; the autonomous loop ticks with an observation and fetches sections per turn. | R |

---

## 3. Blocking issues before any measurement

### 3.1 New errors introduced by the fixes

| # | Finding | Evidence | Status |
|---|---|---|---|
| N1 | **ADMIRATION fires on nearly everything.** Rule: `externalStd > 0.7 && relevance > 0.3`; external standards default to 1.0 and the appraisal prompt tells the LLM "1.0 = fine". The bridge averages emotions, so it cancels negative affect. | Real `EmotionMapper`: threat → ADMIRATION 0.81, FEAR 0.72, DISAPPOINTMENT 0.72, bridged pleasure shift −0.07. Mundane neutral event → ADMIRATION 0.60, shift +0.30. Good news → six emotions at once. `appraisal/EmotionMapper.java:99-102` | V (run) |
| N2 | Other new mappings have loose conditions: DISAPPOINTMENT co-fires with every FEAR at equal intensity; PRIDE fires on any good news (no self-agency); RELIEF uses absolute urgency, not a disconfirmed threat. Prospect and attribution emotions need a stored prior prospect and an agency field that the appraisal vector does not carry. | `EmotionMapper.java:84-112` | V (code) |
| N3 | **CAPS threshold fix inverts threat sensitivity.** Conservative agents get the highest threshold. | Real engine, `physical_threat=1`: threat_sensitivity 0.486 (measured), 0.153 (bold), 0.000 (conservative); the cautious agent drops from 8 attractors to 3. `DispositionWeightMapper.java:117-120` | V (run) |
| N4 | **Fear threshold: only one of two coupled terms was flipped.** Anxiousness and Risk Taking now both subtract, so anxious-and-cautious equals bold-and-calm, and high Risk Taking lowers the threshold. The test asserts it. | `CognitiveDerivationEngine.java:751-752`; replica: both profiles give 1.000 | V (code), R (replica) |
| N5 | All nine new search-budget midpoint rules have the opposite sign to their stated rationale (a lower midpoint means more of that parameter). | `CognitiveDerivationEngine.java:1240-1277`; tests encode the same sign | R |
| N6 | Situational-personality pull: `1 − (1 − 0.30)^dtSeconds` is about 1.0 at a 30-second tick, so displacement snaps to target every tick. | `PersonalityStateIntegrator.java:89` | V |
| N7 | Memory hygiene flipped from "never evicts" to "erases anything unexciting": composite is recency × confidence × trust with frequency hard-coded 0, default confidence about 0.15–0.17 for neutral text, threshold 0.1, and eviction is a hard `store.erase`. | `RetentionScore.java:14-23`; `MemoryHygieneOrchestratorImpl.java:138-155` | V (formula), R (scorer values) |
| N8 | Goal merge throws on any goal name with a repeated word (`Set.of(...)` on split words), outside the try, so merge, revise, sync and progress are skipped for that tenant every pass. | `GoalResolutionPhase.java:214-215` | V |
| N9 | Monotonic IDs on an existing database: stored UUID cursors mostly sort above every new id, so `memory_id > cursor` returns nothing. Fresh databases are fine. `SpringMemoryStore` still uses random UUIDs. | `MonotonicId.java:23-28`; `SpringMemoryStore.java:322` | V (format, Spring), R (cursor effect) |
| N10 | CBR classification cache adds filters on fields not in its schema; the validator throws, the exception is logged, and every lookup falls through to the LLM. | `CbrCachingSituationDecorator.java:148-156` | R |
| N11 | Dissonance pushes mood with a per-tick delta while any tension is cached, the same pattern the goal-emotion fix removed. | `DissonanceTickParticipant.java:28-36` | R |
| N12 | `main` has a failing test: after a shame shift, mood pleasure is +0.063, not negative. Likely a side effect of the per-agent baseline. | `EmotionMappingIntegrationTest.shameWithUrgencyHasElevatedArousalAboveBaseline:134` | V (run) |

### 3.2 Fixes that are in the code but not reached

| # | Finding | Evidence | Status |
|---|---|---|---|
| U1 | Regulation fixes are unreachable from the core. All three `configureRegulation` overloads use shorter constructors that pass no resource pool, mood orchestrator, coping loop, drive orchestrator or subgraph id. So fatigue is always 0, regulation never changes mood, coping never runs, and regulation history is never persisted. | `CognitionCore.java:990-1016` | V |
| U2 | Per-agent state is a copy-through. `tick()` still writes the shared `last*` fields and copies them into the per-agent map; `promptSections(agent, tenant)` copies them back into the shared fields and then reads them. Drive accessors, the tier filter and the search-budget appraisal supplier still read `lastAgentId`. | `CognitionCore.java:281-326, 806-818` | V |
| U3 | Drive sources are keyed per agent, but production readers call legacy no-arg accessors that return an arbitrary agent's entry. | `CuriosityPromptSection.java:74,144`; `SearchBudgetTickParticipant.java:114` | R |
| U4 | Sub-thought consolidation still does nothing: the extractor injects `SurfaceFormTrie`, which is a plain class with no bean, so entity stays null. | `SubThoughtExtractor.java:24-38` | V |
| U5 | "Edge-triggered" goal signals: the dedup set is cleared at the start of every pass, so overdue and decayed goals re-signal each pass. | `GoalPrioritizationPhase.java:84` | V |
| U6 | Curiosity section and curiosity-driven search budget: the factory only wires them if a `CuriosityDrive` bean exists, and none is produced. | `CognitionCoreFactory.java:176-179` | R |
| U7 | Flags on with nothing behind them: coping (no loop constructed), dissonance (phase config defaults off), temporal focus and reflection (no-op defaults), inner life (never ticked by the core). Nothing reports this at startup. | `CognitionConfig`, `CognitionDefaultBeans.java:455-476` | R |
| U8 | Cache eviction, pipeline snapshot store, tenant registrar, mood persister and the cognitive journal still have no production caller or bean. | builder and factory | R |
| U9 | Stale appraisal: mood and drive bridging is now gated on an observation, but regulation, ToM and the appraisal prompt section still consume the last result on idle ticks (one regulation LLM call per idle tick). | `AppraisalTickParticipant.java:164-166`; `EmotionRegulationTickParticipant.java:220` | R |
| U10 | The harness registers the search-budget participant itself on top of the builder's, so divergence tests still do not run the production composition. | `CognitionTestHarness.java:546-552` | V |

### 3.3 Original findings still open and material

| # | Finding | Evidence | Status |
|---|---|---|---|
| O1 | **CAPS learning still inverts threat pathways.** The update now sums over cues, but the teaching signal is still one global valence applied to every target node, and FEAR maps to −1 on the BIS and threat pathways. | Real engine, 30 fear events: `social_threat→BIS` +0.400 → −0.839; BIS under threat 0.478 → 0.000. `CapsWeightUpdater.java:50-62` | V (run) |
| O2 | Regulation now persists those weight updates each tick, with the sign taken from the LLM's self-reported effectiveness (missing field → −1). No lock or version on the whole-state save shared with consolidation. | `EmotionRegulationTickParticipant.java:388-391, 485-488` | R |
| O3 | No competition in CAPS: threat plus reward is plain superposition. | Real engine: approach 0.544, flight 0.220, fight 0.194, freeze 0.167 together; 21 attractors | V (run) |
| O4 | CAPS reported "strength" still adds the resting constant after settling, so ranking and the "deeply ingrained" label come largely from a constant; no top-k or contradiction filter on what reaches the prompt. | `CapsSettler.java:257`; `BehavioralSynthesisPhase.java` | R |
| O5 | Fear threshold base is still the Jungian Sensing/Intuition term, spanning 0.1–2.5, against ±0.15 from Anxiousness. Replica: a calm intuitive is about 8× easier to frighten than an anxious sensor. | `CognitiveDerivationEngine.java:689-692` | R |
| O6 | Node confidence still halves every 30 days for everything and is not refreshed on re-observation; goal dormancy is now purely age-driven as a result. | `ConfidenceDecayDecorator.java:94-99` | R |
| O7 | Graduation: one blocked memory pins the 20-memory window for 10 passes and is then dropped; corroboration counts the memory itself and other agents' memories; the graduated node is still raw text with a prefix. | `ExperienceConsolidationPhase.java:175-244` | R |
| O8 | `scan(cursor=null, limit=N)` returns the oldest N; several callers treat it as most recent. SQLite and JPA `scan` ignore the principal filter. | `RecurringThoughtScorer.java:83-88`; `GutFeelingParticipant.java:106` | R |
| O9 | Curiosity channels are constant by construction (focus is always DIVERSIVE with five or more gaps), and the information-gap score still measures provenance and node degree. Parked by the team; they will be flat in any measured run. | `CuriosityChannelComputer.java`; `InformationGapDetector.java` | R |
| O10 | Tick-path ToM still feeds the agent's own previous-tick appraisal and stores the same posterior for every subject. It is now wired unconditionally. | `CognitionCore.java:388-397` | R |
| O11 | Interaction quality: NEGATIVE needs pleasure and arousal both below −0.05, so a hostile exchange (negative pleasure, raised arousal) is NEUTRAL. | `CognitionCore.java:643-655` | R |
| O12 | Mood is still fed more than once per event: appraisal `DirectShift` in the tick plus a post-turn mood appraisal. | `CognitionCore.java:605, 1529` | R |
| O13 | Seven derived fields still have no consumer: curiosity weights, temporal-focus weights, CBR strategy, extraction bias, inference style, `habituationRate`, `domainModulation`. Seven of the new facet rules land on these. | grep of consumers | R |
| O14 | Vocabulary: `facilitative` and `accommodating` still miss most maps; `DispositionWeightMapper` tests autonomy against `independent`/`dependent`, which are not autonomy terms. No contract test iterates the eidos enums. | `CognitiveDerivationEngine.java`; `DispositionWeightMapper.java:189-236` | R |

### 3.4 Hosts

| # | Finding | Evidence | Status |
|---|---|---|---|
| H1 | **wacky-manor does not match neocortex or agency HEAD.** It calls `CognitivePipelineBuilder.defaultsRegistry(...)`, which does not exist, and uses memory-hygiene classes that are no longer in agency. Either it does not compile against HEAD or runs use older jars. | `ManorCognitivePipelineBuilder.java:229,161-173`; `agency-core/.../social/memory` is gone | V |
| H2 | **wacky-manor character files still use the old disposition vocabulary** (`autonomy: low/high`, `cooperative`, `calculated`, `cautious`), while the engine now keys on eidos terms. Nothing canonicalises in between. Once H1 is fixed, most characters will derive neutral on most axes. | manor YAML counts; `ManorCognitiveSetup.java:24-29`; `CognitiveDerivationEngine.java:62-84` | V |
| H3 | wacky-manor default is `manor.scenario.mode=scripted`, and the scripted loop never calls `tick` or `recordInteraction`. | `application.properties:63`; `PlaybookOrchestrator.runScripted` | V (default), R (loop) |
| H4 | wacky-manor mood is driven by the acting LLM's own self-reported PAD delta, in addition to the appraisal bridge. | `PlaybookOrchestrator.java:678-719` | V |
| H5 | wacky-manor passes no effective defaults to the core builder, so search budget, situational personality and per-agent appraisal weights are absent; `manor.regulation.enabled=false` is a no-op; there is no cognition-off or brief-only switch. | `ManorCognitivePipelineBuilder.java:147-235` | R |
| H6 | wacky-manor has no run isolation: stores are only reset by a JVM restart; the consolidation cache is keyed by profile name only; transcripts and snapshots have no run or arm id. | `TranscriptStore`, `CognitiveSnapshotRecorder`, `ConsolidationCache` | R |
| H7 | agency still captures `core.promptSections()` once per session before the first tick, still ticks on a timer with no observation, and binds the subject supplier to a session object it then replaces. With `all()` now enabling appraisal, the mood section is suppressed and the appraisal section renders nothing. | `CognitionAvatarAdapter.java:53,77,84`; `SpeechWebSocket.java:166-168` | V (capture), R (rest) |
| H8 | `cognitive-runtime` (new) is a fourth, read-only composition with no consumer. Its MindMap capabilities pass a subgraph *type* where the store expects a subgraph *id*, and its memory capabilities scan tenant-wide and oldest-first. | `GoalCapability.java:57`, `NeedsCapability.java:62`, `ConsolidationCapability.java:63`; `MindMapStore.java:55` | V (type/id), R (scan) |

---

## 4. Tests

- Several new tests restate the code's sign and so pass on inverted logic (N4, N5; `riskTakingReducesFear`, `rigidPerfectionismIncreasesConvergence`). (R)
- CAPS: `CapsSettlerConvergenceTest` wraps its only assertion in a branch that never runs; `SituationalNoiseFloorTest` had its floor raised from 0.35 to 0.97; `oppositePersonalitiesDiverge` was lowered from 0.3 to 0.1. (R)
- Mapper tests assert `contains` only, which is why N1 passes. (R)
- No test builds from `CognitionCoreFactory`; no test ticks two agents on one core; no store contract test for scan order, traits-plus-limit, or unknown subgraph ids on SQLite. (R)

Highest-value additions:

1. Emotion mapper negative-space table: threat, insult, neutral and good-news inputs asserting the exact emotion set and the peak type.
2. Repeated fear with threat input must not reduce BIS, FFFS or flight.
3. A conservative agent's threat sensitivity is at least a bold agent's under the same threat.
4. A contract test in `cognitive-eidos` that runs every eidos enum term through every consumer and fails on a silent neutral.
5. Factory-built core: every enabled capability emits a section after scripted turns, plus a startup capability report.
6. Two agents interleaved on one core with distinct state.
7. SQLite contract tests for the memory and MindMap stores.

---

## 5. "Free of briefing and scripting": where the system stands

This is the area with the largest gap between the goal and the code. Three layers of authored behaviour are stacked:

1. **Persona and plot** (wacky-manor, eidos descriptors): briefing prose, catchphrases, constraints such as "You see the best in everyone and trust them by default, even when they are clearly scheming", goals such as "Kill Clara Bellingham", and scripted scene beats.
2. **Register scripting** (wacky-manor): the "How to Feel" block, ensemble templates, the thinking-field instruction.
3. **State-to-behaviour glue inside neocortex itself**: `DirectiveSection`, `MoodPromptSection.behavioralColoring`, `deriveExpressionStyles`, the cognitive preamble.

Layer 3 matters most, because it means the cognition module tells the LLM what a state implies even with an empty descriptor.

Examples (V unless marked):

| Location | Text |
|---|---|
| `prompt/DirectiveSection.java` (drives) | "The strongest drive should steer what you choose to talk about — high curiosity means you ask probing questions, high affiliation means you seek connection" |
| `prompt/DirectiveSection.java` (goals) | "Actively work toward them in the conversation — steer discussion toward goal-relevant topics" |
| `prompt/MoodPromptSection.java` | Pleasure above 0.3 → "more generous and open"; arousal above 0.3 → "quicker to react and more impulsive" |
| `prompt/CognitivePreambleGenerator.java` | "pursue them, reprioritise when circumstances change"; "apply what worked, abandon what didn't" |
| `CognitiveDerivationEngine.deriveExpressionStyles` (R) | About 28 strings chosen by facet thresholds, e.g. scheming → "elaborate, multi-step, assumes others are doing the same"; these become CAPS attractor labels in the prompt |
| `regulation/EmotionRegulationGenerationPhase.java` (R) | "You MUST choose ATTENTIONAL_DEPLOYMENT." |
| `coping/CopingGenerationPhase.java` (R) | Narrative "MUST" use words like "control", "manage" or "trapped", "helpless", so the downstream keyword detector fires |
| `appraisal/LlmAppraisalStrategy.java` (R) | "High Callousness dampens empathic concern. High Grandiosity amplifies self-referential appraisal" |
| `cognitive-runtime` personas (R) | "You are a bold strategist… Be ambitious. Be decisive." |
| wacky-manor `CharacterCognition.java:209-261` | "Show the sensation, never name it." "Discovery verbs: arrives, settles, pools, fizzes…" |

`CognitionConfig.all()` now turns directive wrapping on for every host that uses it (it was off before).

Composition of the one saved wacky-manor character prompt (`hc-dialogue-event0-prompt-v4.txt`, 7,564 characters, cognitive block only, event 0, late October; R, with the total V):

| Section | Share | Kind |
|---|---|---|
| How to Feel | 39% | style script |
| Where You Come From (formation memories) | 22% | authored |
| What Pulls at You (drives) | 22% | LLM rewrite of authored drive prose, authored intensities |
| How You Feel About Those Present | 8% | authored |
| Other | 9% | facet scores, rules |

None of it is tick-computed state at event 0. Later ticks add mood, appraisal and regulation sections; there is no later dump to measure.

Two consequences for evidence:

- **The rubric rewards what the prompt instructs.** The drive-expression and thinking-field scorers reward four-channel somatic prose; "How to Feel" and the thinking-field text instruct exactly that. A high score shows instruction-following.
- **The project's own findings say the prescriptive parts are what work.** Descriptive load state "was ignored by the LLM"; "You MUST choose" took capacity evals from 0% to 90%; and `CHARACTER-EMERGENCE-FINDINGS.md:1398` says "a good briefing gets you 90% of the way without the full emergent pipeline".

A workable distinction is authored *initial conditions* versus authored *behaviour*. Who the character was (name, numeric dispositions, formative events as events, who knows whom, world rules) is initial conditions. What they want now, how they act, how they talk, and what a state means they should do is behaviour. A practical test: if deleting an authored string changes the behavioural metric in a prompt-only control with no pipeline, that string is behaviour.

A description-only rendering policy would be:

1. Second-person statements of state only: felt, believed, wanted, remembered, noticed. No imperatives addressed to the actor.
2. No state-to-behaviour or trait-to-behaviour table text. Frijda-style action tendencies ("You feel drawn toward X") are state and stay.
3. No style instructions in the cognitive block; one fixed format block, identical across arms and characters.
4. One personality-blind verbaliser for numbers.
5. Inner LLMs get an output schema, not the theory's answer. If Java decides, Java sets the value and skips the LLM.
6. A lint test over rendered prompts that fails the build on imperatives and banned phrases.

`CuriosityPromptSection` is the closest existing example of this style.

---

## 6. Readiness for empirical testing

What exists today can show that internal numbers differ and that an LLM can express a trait it is told about. It cannot yet separate emergence from instruction-following. Missing pieces: repeated runs with variance, a runner that switches arms, blind or cross-vendor judging, held-out scenarios, a fixed drift probe battery, per-tick state joined to transcript events, and a cost ledger. (R)

### 6.1 Testable definitions of "emergent"

1. **Counterfactual sensitivity.** Clamp one state variable at three levels with everything else fixed; behaviour moves in the theory's direction with a dose-response.
2. **Non-derivability.** A predictor given only the authored inputs and scene predicts the agent's next action worse than one also given the state log.
3. **History dependence.** Two clones with identical seeds and different experience histories diverge in a cleared-context probe, and a plain memory summary does not reproduce the divergence.
4. **Mechanism signatures.** Published human effects that are stated nowhere in the prompt appear in the pipeline arm and not in the baseline arms.
5. **Unprompted formation.** Goals or beliefs not entailed by the authored inputs form and later change action choices.

### 6.2 Programme, cheapest first

Noise basis: the docs report about ±1–2 per item on a 0–5 scale. Detecting a 0.3 difference at 80% power needs roughly 90 paired items, so plan on at least 100 scenario × seed items per arm. Call estimates assume about four LLM calls per agent-turn and are rough.

| # | Step | Arms | Pass / kill | Rough calls |
|---|---|---|---|---|
| 0 | Deterministic theory checks, no LLM: blocking in the weight updater, habituation curve, inverted-U of search budget, mood-congruent ordering, no mood saturation over 300 synthetic ticks | — | Signature present, or the citation is removed | 0 |
| 1 | Noise floor | One frozen config, 20 scenarios × 10 seeds, each judged 3× | Gives the minimum detectable effect; earlier claims below it are withdrawn | ~1.4k |
| 2 | Judge validation | 150 pairwise items; three blind human raters; a cross-vendor judge; planted negatives | Agreement α ≥ 0.6 and ≥ 80% planted-negative detection, else redesign the rubric | ~500 + human time |
| 3 | Prompt-mass curve | Sheet + k tokens of real state, shuffled state from another character, or neutral filler | Real beats shuffled at matched size, else the content is not being read | ~3k |
| 4 | Baseline ladder | Sheet only; sheet + plain-language memory and belief summary; sheet + one cheap inner-state call; full pipeline. Held-out cast and scenarios. | Full pipeline beats the two middle arms by at least the step-1 effect | ~8–10k |
| 5 | Description-only vs prescriptive rendering | Current prompts; section-5 policy; sheet only | If description-only equals sheet-only while prescriptive beats it, the effect is instruction-following | ~3k |
| 6 | State intervention | Eight variables × three levels, fixed scene, forced-choice actions | Slope in the predicted direction; variables with none are parked | ~5k |
| 7 | Leave-one-capability-out | Full vs full minus each of about ten groups | Remove or park any group whose removal is within noise | ~12k |
| 8 | Mechanism signatures | Mood-congruent recall, habituation, induced compliance, rumination persistence, intensity → strategy with the "MUST" lines removed | Effect present in the pipeline arm and larger than in baselines | ~6k |
| 9 | History dependence | Clones with divergent histories, cleared-context probe, vs memory-summary arm | Pipeline diverges more than the summary arm | ~3k |
| 10 | Long-horizon drift | Three arms; callous, hostile and withdrawn characters; 500–1,000 turns; fixed probe battery every 50 turns | Pipeline slope less negative than baselines; no mood pinning | ~40–60k |
| 11 | Cost ledger, alongside 4–10 | — | Calls, tokens and seconds per agent-tick reported on every table | 0 |

Step 0 is the one to do first: it needs no LLM and several findings above (O1, N3, N4, N5) would fail it today.

### 6.3 Freeze and log

Before the first measured run, freeze and record with every result: the four repo SHAs, all config and topology files, every prompt constant, model IDs and temperatures, the cast, a sealed held-out scenario set, and the judge rubric. Pre-register hypotheses with direction, one primary metric per step, n, exclusions, and kill criteria.

Log one row per agent-tick, keyed to the transcript event: the full rendered prompt with per-section sizes, the raw output, every inner LLM prompt and response, the pipeline trace (appraisal dimensions, emotions, mood before and after with its source, drive breakdown, CAPS inputs and settled activations, regulation choice and whether it was pinned, retrieved memory IDs), store mutations, and a startup manifest of which capabilities are live.

### 6.4 Threats specific to this setup (R unless marked)

- One model family is appraiser, regulator, verbaliser, actor and judge.
- The judge is told the construct it is scoring and is not blind to arm.
- The actor writes its own mood input in wacky-manor (V).
- The cast is Wacky Races characters; the GENERIC profile keeps the archetypes and agent ids.
- The scene text and the actor's own prior thinking may be enough to infer state, bypassing the pipeline. The shuffled-state arm is the direct test.
- Constants were tuned on the reported scenarios.
- The base model may already show some "signature" effects, so every mechanism test needs the no-pipeline arm.

---

## 7. Suggested order

1. Fix the errors that would be measured as cognition: N1–N8, N12, O1 (or switch CAPS learning off for now), U1, U2.
2. Bring wacky-manor to HEAD on the single builder path, migrate its vocabulary, add a contract test and fail on unknown terms, add run ids and a store reset, and add arm switches including cognition-off (H1–H6).
3. Add the startup capability manifest and per-tick journal export.
4. Decide the rendering policy (section 5) and make it switchable, so step 5 of the programme is possible.
5. Run step 0, then steps 1–5 before anything larger.
6. Keep the new-theory epics on hold until step 4's result is in.

---

## 8. Not covered

- I did not run wacky-manor, agency, or any LLM-in-the-loop scenario. "Does not compile against HEAD" for wacky-manor is inferred from source (the missing method and classes are confirmed).
- GitHub issues were not re-read this round; direction is taken from the triage and plan documents in the repo.
- `inference-bayes`, CBR internals, RAG and corpus modules remain out of scope.
- Reviewers listed gaps: situational-personality YAML and `ShadowArchetypePromptSection`, narrative internals, the drive→goal mappers, `BehavioralSynthesisPhase` beyond the CAPS paths, and the LLM eval tests' bodies.
- Reviewer replicas (mood sequences, derivation thresholds, CAPS learning in the regulation path) were not re-run in Java. The CAPS settling, CAPS fear-learning, threshold-inversion, superposition and emotion-mapper results were.

---

## 9. Fixed on this branch after the review

Each has a test that failed before the change. Suites after all changes: cognitive-index 588, caps-engine 109, caps-testing 67, mindmap-intelligence 753, cognition 1,436, cognitive-runtime 136, caps-situation-cbr 19, memory-seeding 90; all passing.

| Finding | Change |
|---|---|
| N1, N2 (part), N12 | ADMIRATION now needs a clearly positive outcome; DISAPPOINTMENT needs a negative one. Negative-space mapper tests added. The test failing on main passes. PRIDE and RELIEF conditions are unchanged. |
| N3 | CAPS threat sensitivity is a gain on incoming weights. Conservative 0.831, measured 0.486, bold 0.342 under the same threat (was 0.000 / 0.486 / 0.153). |
| O14 (part) | CAPS disposition checks accept canonical eidos terms and legacy synonyms. `facilitative`, `principled`, `measured`, `analytical` still have no branch; the YAML weight-modifier lookup is still keyed on the raw term. |
| N4 | Risk Taking raises the fear threshold. |
| N5 | Ten search-budget midpoint rules flipped to match their stated direction; tests assert on activation, not the raw midpoint. |
| N8 | Goal merge no longer throws on repeated words. Overlap is measured on content words, and two names that each carry a word the other lacks are kept apart, so "…buy the milk" and "…buy the bread" are no longer merged. |
| O1, O2 | CAPS learning rewritten as a per-target delta rule (see 9.1). |
| Stale appraisal | Regulation acts only on the appraisal produced by the current tick. An idle tick no longer repeats regulation effort, pool depletion and the CAPS update for one event. |
| Goal signals | A goal that stays urgent, or a linked goal that stays in decay, is signalled once and again only after the condition clears. It was signalled on every consolidation pass. |
| N9 (part) | `SpringMemoryStore` uses `MonotonicId`. Existing databases with UUID cursors are not migrated. |
| U1 | The core passes the shared resource pool, mood and drive orchestrators to regulation. Coping is still unwired, so `RegulatedShift` is still unreachable. |
| U7 | `CognitionCore.capabilityManifest()` and a start-up log of what is enabled and what is wired. |
| H8 | `cognitive-runtime` capabilities resolve subgraphs by type, are scoped to the agent, and read the agent's newest memories. |

### 9.1 CAPS learning

The old rule applied one outcome value to every connection with an active source. Thirty fear episodes under social threat moved the threat-to-inhibition weight from +0.40 to -0.84.

The new rule:

- **Each caller states what the episode is evidence about.** A teaching value per target node, for example fear at 0.7 teaches the inhibition and fight-flight systems that they were engaged at 0.7.
- **Error is what happened minus what the network delivered.** It is measured against the settled activation, so a fully predicted outcome teaches nothing (blocking) and an outcome that stops occurring extinguishes without the weight going negative.
- **Only cues that were present are credited.** Consolidation used to add an invented `punishment` input; it now uses the episode's own activations.
- **Steps are normalised and weights bounded** at ±2.
- **Regulation and coping teach the output node of the strategy that was used**, at its reported effectiveness.
- **Biography seeding no longer trains.** A recurring pattern has no outcome, so there is nothing to learn from; seeding also no longer overwrites learned state.

Limits that remain:

- **Distortion gates are steps.** Activation jumps from about 0.6 to about 0.8 when a gate opens, so teaching values in between cannot be reached by any weight.
- **Regulation effectiveness is self-reported** by the model that chose the strategy.
- **The emotion-to-node table** follows reinforcement sensitivity theory for the affect systems; the self and other-model entries are a design heuristic.
- **Learning only adjusts existing connections.** No new associations form.

Not changed: per-agent state copy-through (U2), situational pull (N6), memory hygiene (N7), the hosts (H1–H7), and everything in section 5. On N6: the pull rate of 0.30 is applied per elapsed second, so any tick longer than about ten seconds moves displacement almost all the way to the target. The intended time unit is not written down anywhere, so it was left for the team to decide.
