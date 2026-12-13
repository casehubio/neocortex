# Neocortex Cognitive Coherence Audit

Rewritten 2026-11-28 against the code on branch `claude/magical-sagan-5e2uum`. Every row below was checked against the source. The original audit listed gaps across six dimensions; most have since been closed, and this version records what is closed, what is still open, and what the earlier text got wrong about the present code.

The audit asks one question: do the cognitive types behave as one system at the boundaries between text memory, case-based memory, the knowledge graph and the cognitive pipeline?

For why each mechanism is built as it is, see `docs/research/2026-11-28-cognitive-model-rationale.md`.

---

## Summary

| Dimension | State | What is still open |
|---|---|---|
| 1. Composability | Closed | Experiences cannot name a graph node at creation; CBR results have no mood or personality modulation |
| 2. Temporal coherence | Mostly closed | No upper time bound on memory or CBR queries; `since` and `notBefore` name the same thing |
| 3. Knowledge-graph time | Closed | Curiosity still scans every node instead of using the temporal query |
| 4. Affective tagging | Mostly closed | Coarse relationship quality does not map to PAD; reflections and CBR records carry no affect |
| 5. Future-facing knowledge | Mostly closed | No importance or certainty on nodes; no audit trail when a hope becomes a fact |
| 6. Prospection | Mostly closed | Dated events are anticipated in the tick: held fear and hope bias mood, settle into outcome emotions, and are described in the prompt. No forecasting error |
| 7. Behaviour over time | Partly closed | Irritation, patience, repetition, tangents and hidden-role belief are in the tick behind flags; the likelihoods are not fitted. The whole agent can now be saved and restored (`CognitionCore.snapshot` / `restore`) |

---

## Dimension 1: Composability

### Current state

| Capability | State | Evidence |
|---|---|---|
| Composable case-based query | Present | `CbrQuery` has 17 `with*()` methods (features, filters, weights, scope, scope decay, temporal decay, retrieval mode, fusion strategy, caller principal and others) |
| Composable memory query | Present | `MemoryQuery`: `withCaseId`, `withQuestion`, `withLimit`, `withSince`, `withOrder`, `withCallerPrincipalId`; factories `forSubject`, `forSubjects`, `forEntity`, `forEntities` |
| Composable graph query | Present | `MindMapQuery.of(tenantId, limit)` plus 12 `with*()` methods, including `withValidAfter`, `withValidBefore`, `withUpdatedAfter`, `withTraits`, `withMinConfidence`, `withCallerPrincipal` |
| One confidence model | Present | `Confidence(origin, value, decayReference)` in `cognitive-api`, used by the graph, text memory and CBR |
| Mood and personality modulation of retrieval | Present for memories, graph nodes and corpus results | `RetrievalModulator` applies composable `ModulationFactor<T>`s; profiles `MEMORY`, `NODE`, `CORPUS` in `ModulationProfiles`; factors for recency, confidence, mood congruence, domain weight and goal relevance |
| Cross-store query for one entity | Present | `CognitiveProfile.resolve` returns the node, its edges, memories across six domains, the affect trajectory and followed references as one `EntityKnowledge` |
| Event cascade without coupling | Present | `ExperienceRecorded` → `RelationshipProcessor` → `RelationshipRecorded` |

The original audit said `MindMapQuery` had a nine-argument constructor and no builders, that three confidence models coexisted, that modulation worked on memories only through `PersonalityWeightedRetrieval` and `MoodModulatedRetrieval`, and that no cross-store query existed. None of that is true of the present code. The two retrieval classes no longer exist; `RetrievalModulator` replaced them.

### Still open

| Gap | Detail |
|---|---|
| Experiences cannot name a graph node | `ExperienceEvent` has no node reference. The link is made afterwards, by extraction or by `SubThoughtRef` on graduated sub-thoughts |
| CBR results are not modulated | There is no `ModulationProfile` for `CbrMatch`. Mood and personality do not affect case similarity scores |

---

## Dimension 2: Temporal coherence

### Current state

| Subsystem | Timestamp | Time-range query | Decay |
|---|---|---|---|
| Text memory | `Memory.createdAt` | `MemoryQuery.since` | Recency factor in `RetrievalModulator` |
| Case-based memory | `CbrMatch.storedAt` | `CbrQuery.notBefore` | `TemporalDecay` (half-life, linear, step) |
| Graph node and edge | `createdAt`, `updatedAt`, `validFrom`, `validUntil`, `confidence().decayReference()` | `MindMapQuery.withValidAfter` / `withValidBefore` / `withUpdatedAfter` | Use-dependent decay (`UseDependentDecayStore`) |
| Experience, relationship, reflection, mood, engagement events | `timestamp` (`Instant`) on each | Through `MemoryQuery.since` after conversion | Through text memory |
| Scan | Ordered by memory id | `MemoryScanRequest` oldest-first by default, `NEWEST_FIRST` on request, principal-filtered | n/a |

The original audit said the five event types carried only a `turnId` and no time. Each now carries an `Instant timestamp`, and the converters write it to the stored memory.

A cross-store chronological view exists: `TemporalIndex.query(TemporalQuery)` merges graph nodes and memories by time, and `TemporalFocus.focus` ranks them.

### Still open

| Gap | Detail |
|---|---|
| No upper bound | `MemoryQuery` has `since` and `CbrQuery` has `notBefore`; neither has an "until". A bounded window must be filtered by the caller |
| Two names for one thing | `since` and `notBefore` both mean "created at or after" |
| Wall-clock reads | Several components read `Instant.now()` directly instead of an injected clock. This blocks deterministic replay. The list is being produced by the longitudinal audit (`docs/research/2026-11-28-longitudinal-audit.md` when it lands) |

---

## Dimension 3: Knowledge-graph time

### Current state

| Feature | State | Evidence |
|---|---|---|
| Validity window on nodes and edges | Present | `validFrom`, `validUntil` |
| Temporal query | Present | `MindMapQuery.withValidAfter`, `withValidBefore`, `withUpdatedAfter` |
| Confidence decay | Present, use-dependent | `UseDependentDecayStore`: decay runs from the latest of the decay reference, last observation, last retrieval and last progress; half-life scaled by origin and by storage strength. The CDI decorator and the plain decorator share it |
| Per-edge-type decay | Present | Each edge type's declared half-life is its base |
| Decay on every read path | Present | `getNode`, `getEdge`, `resolveNode`, `nodesIn`, `search`, `neighbors`, `bridgeEdges` |
| Lifecycle dates | Present | `LifecycleDate` (partial dates with uncertainty), `LifecycleEvents`, `LifecycleResolver` derive validity from lifecycle properties |
| Stale-node analysis | Present | `MindMapAnalyzer.staleNodes` uses the later of the confidence reference and last activity |

### Still open

| Gap | Detail |
|---|---|
| Curiosity scans every node | `CuriositySignalGenerator` still iterates `nodesIn` for each subgraph to find upcoming and past events. The temporal query that would avoid this exists and is not used there |

---

## Dimension 4: Affective tagging

### Current state

| Subsystem | Affect | Model |
|---|---|---|
| Graph node and edge | `pleasure`, `arousal`, `dominance` | PAD, nullable |
| Text memory | `pleasure`, `arousal`, `dominance` on `MemoryInput` and `Memory` | PAD, nullable |
| Mood | `pleasure`, `arousal`, `dominance`, validated to [−1, 1] | PAD |
| Affect history per node | `domain="affect"` memories written on every PAD change | PAD time series |
| Relationship event | `QualitySignal` (positive, negative, neutral) | Three values |
| Engagement event | `affectShift` | Scalar |
| Reflection, CBR record | None | n/a |

The original audit said text memory had no affective fields and that mood-congruent retrieval only worked on mood-domain memories. `MemoryInput` and `Memory` carry PAD directly, and the mood-congruence factor reads it from any memory.

Interaction quality now takes its sign from valence, so a hostile exchange (unpleasant and arousing) is negative. See the rationale document §3.

### Still open

| Gap | Detail |
|---|---|
| Quality signal does not map to PAD | A negative relationship event may be conflict (high arousal) or neglect (low arousal); the three-value signal cannot say which |
| Reflections and CBR records carry no affect | An insight or a past case cannot be recalled by how it felt |

---

## Dimension 5: Future-facing knowledge

### Current state

| Feature | State | Evidence |
|---|---|---|
| Dated future events | Present | Node with `validFrom` in the future |
| Hope versus fact | Present | `ConfidenceOrigin` (stated, inferred, speculated, unknown) |
| "What is coming up" as a query | Present | `TemporalQuery.upcoming` through `TemporalIndex`; `MindMapQuery.withValidAfter` |
| Ranked attention list across stores | Present | `TemporalFocus`; `DefaultTemporalFocusOrchestrator` runs it each tick with the agent's derived subgraph weights, capped at seven items |
| Kinds of future event | Present | Trait rules: `Appointable`, `Aspirational`, `Threatening`, `Opportunistic`, `Temporal`, `Eventlike` |
| Event status | Present as a convention | `Eventlike.status()`; recurrence instances start as `planned`; goals carry `status` |
| Recurring events | Present | `RecurrenceRule` (a subset of iCalendar recurrence) and `RecurrenceGenerator` |
| Goals as first-class future knowledge | Present | Goal subgraph with vocabulary, resolution, affect, prioritisation with urgency from the target date, recognition and decomposition |
| Past-event follow-up | Present | Nodes whose `validUntil` has passed generate "what happened?" curiosity signals |

The original audit listed the temporal query, the cross-store focus utility, event categories and recurring events as missing. All four exist.

### Still open

| Gap | Detail |
|---|---|
| No importance on nodes | A dentist appointment and a job interview tomorrow rank the same unless one is a goal. `NodeInput` has no importance field |
| No certainty separate from origin | Origin says how the agent learned something, not how likely it is to happen |
| No trail when a hope becomes a fact | Changing a node's origin leaves no record of the transition beyond the mutation log in `cognitive-observability` |
| Status is a convention, not a lifecycle | Nothing moves an event from planned to completed or cancelled when its date passes |

---

## Dimension 6: Prospection and affective forecasting

People feel things now about events that have not happened, and those feelings change as the event approaches (Gilbert & Wilson 2007 on prospection; Wilson & Gilbert 2003 on affective forecasting; Trope & Liberman 2003 on psychological distance).

### Current state

| Feature | State | Evidence |
|---|---|---|
| Affect as a trajectory | Present | `AffectTrajectoryDecorator` records each PAD change; `AffectTrajectoryAnalyzer` gives slope, volatility and trend |
| Trajectory-aware curiosity | Present | `CuriositySignalGenerator` boosts worsening and volatile topics and dampens improving ones |
| Trajectory in attention ranking | Present | `TemporalFocus` multiplies an item's salience by a trajectory modifier |
| Prospect emotions | Present | Fear and hope held from the previous appraisal turn into relief, fears-confirmed, satisfaction or disappointment when the outcome arrives (`ProspectEmotions`; rationale §2.3) |
| Anticipation of dated events | Present | `AnticipationTickParticipant` holds a fear or hope for each dated event ahead, growing as it nears; it biases where mood settles, is the prior that an outcome about that event settles, is recorded as anticipatory affect, and is described in the prompt (flag `anticipation`; rationale §2.5) |
| Goal emotions bias mood | Present | Unresolved goals shift where mood settles, and the shift ends with them |
| Cross-domain affect correlation | Present | `DomainActivation` |

The original audit said affect on a node was a single overwritten value with no history, and that curiosity was blind to trajectory. Both have been addressed.

### Still open

| Gap | Detail |
|---|---|
| No forecasting error | The model does not predict how it will feel and later compare, so impact bias and focalism have no counterpart |

---

## Dimension 7: Behaviour over time

Added in this revision. The six dimensions above concern whether the stores and types fit together. This one concerns whether a sequence of events produces a coherent change in the agent.

### Current state

| Capability | State |
|---|---|
| Response to a repeated neutral stimulus falls | Present (`HabituationResponse`; rationale §2.4) |
| Response to repeated provocation rises | Present behind the `interactionDynamics` flag: sensitisation runs alongside habituation (temporal dynamics rationale §3) |
| Patience with a particular person wears down | Present behind the flag, with spill-over to others and recovery over time (§4–5). Held in memory and saved with the agent snapshot; a grudge fades within about an hour |
| Noticing "you already said that" or "I already answered that" | Present behind the flag (§1) |
| Reluctance to repeat oneself | Present behind the flag; the host asks `ownRepetition` before the agent speaks (§7) |
| Minding tangents | Present behind the flag, once the host sets the conversation topic (§6) |
| Fatigue shortens temper | Partly: regulation effort falls with depletion; nothing lowers the threshold for a sharp response |
| A recurring topic escalates | Present (`RecurringThoughtScorer`; rationale §10.2) |
| Learning what works in a situation | Present (CAPS learning; rationale §4.4) |
| Belief about who others are, across rounds | Present behind the `socialInference` flag. `social-inference` keeps evidence-based role beliefs, second-order beliefs, exposure and alliances; `SocialBeliefs` feeds them to mood, regulation, theory of mind and the prompt (hidden-role rationale §12). Likelihoods are not fitted; appraisal does not read them; state is in memory and saved with the agent snapshot |

A language model is patient without limit and content to repeat itself. The rows above work against that, but none has been checked against a language model's actual output.

The in-memory state behind these rows is no longer lost between sessions unless the host lets it be. `CognitionCore.snapshot(agentId, tenantId)` returns an `AgentSnapshot` holding everything the pipeline keeps in memory for one agent (mood, drives, appraisal and habituation, regulation and its history of readings of others, the resource pool, mental and user models, strategy learning, goal proposals, interaction dynamics, anticipation, social beliefs and the rest), and `CognitionCore.restore(snapshot)` puts it back into the same pipeline or another one. The host saves its stores alongside it. `AgentSnapshotTest` checks that a restored agent plays on exactly as the original did and that the snapshot round-trips through JSON. The inner-life orchestrator, which the host drives directly, is not included.

The mechanisms are described in `docs/research/2026-11-28-temporal-dynamics-rationale.md` and `docs/research/2026-11-28-hidden-role-inference-rationale.md`. The citations in those two documents have not yet been checked against their sources. Long-run measurements will be in `docs/research/2026-11-28-longitudinal-audit.md`.

---

## Open items in priority order

| Priority | Item | Dimension |
|---|---|---|
| High | Fit the hidden-role likelihoods to logged games; let appraisal read the social position | 7 |
| High | Injected clock everywhere, for deterministic replay | 2 |
| Medium | Importance and certainty on graph nodes | 5 |
| Medium | Event lifecycle that advances when a date passes | 5 |
| Low | Upper time bound and one name for the lower bound on memory and CBR queries | 2 |
| Low | Curiosity to use the temporal query instead of a full scan | 3 |
| Low | Mood and personality modulation of CBR results | 1 |
| Low | Affect on reflections and CBR records; a PAD reading for relationship quality | 4 |
| Low | Node reference on experiences at creation | 1 |

## Design observation

The stores were built in layers: text memory, then case-based memory, then the knowledge graph, then the pipeline on top. The original audit found the seams between layers. Those seams are now largely closed: one confidence model, PAD on memories, builders and temporal filters on every query, a cross-store profile and a cross-store timeline.

What remains is of a different kind. The system represents what an agent knows and how it feels at a moment well. It is weaker at how that changes because of what keeps happening: a prospect held over days, a provocation repeated ten times, a suspicion built over five rounds. That is the subject of dimension 7 and of the open rows in dimension 6.

## References

Gilbert, D. T., & Wilson, T. D. (2007). Prospection: experiencing the future. *Science*, 317, 1351–1354.

Trope, Y., & Liberman, N. (2003). Temporal construal. *Psychological Review*, 110, 403–421.

Wilson, T. D., & Gilbert, D. T. (2003). Affective forecasting. *Advances in Experimental Social Psychology*, 35, 345–411.
