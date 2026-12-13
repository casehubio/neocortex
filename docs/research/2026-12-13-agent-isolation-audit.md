# Agent isolation audit — can one character's private mental content reach another in the same tenant?

Date: 2026-12-13. Read-only audit of main code (`src/main/java`). No test was run (Maven was not
available to this audit), so every statement here comes from reading code, not from observing a run.

Line numbers are for commit `ba5c464`. The audit began at `29e60d1`; between the two, the only
in-scope main files that changed were `CognitionCore.java`, `EmotionRegulationTickParticipant.java`,
`HabituationConfig.java` and seven `cognitive-index` profile/defaults classes. `CognitionCore.java`
line numbers were re-checked at `ba5c464`. Each citation also names the method, so it can be found
after further edits.

Vocabulary: "A" is the acting agent, "B" another agent in the same tenant and the same `MindMapStore`.
"Factory path" is `CognitionCoreFactory` with default CDI beans; "builder path" is
`CognitivePipelineBuilder`, where the host passes each optional part. "CDI host" means a Quarkus host
with `mindmap-intelligence` and `cognition` on the classpath and `ConsolidationScheduler` running.

## 1. Answer

Yes. Private content of one character can reach another character in the same tenant, in several
places, and some of them put the other character's text into the prompt as if it were the reader's own.
The stores enforce only the tenant; keeping agents apart is left to each caller, and callers do it in
five different ways that do not agree. The most serious cases are: goal nodes written without an owner
are rendered as "Your current goals" for every agent (U1); memories imported by `memory-seeding`
carry no owner, and entity knowledge renders them as "You remember" for any agent that has their
subject in view (U2); curiosity questions are computed over every node of the tenant and name other
agents' private nodes (U3); and entity knowledge renders any node whose id reaches it, without checking
who owns it (U4). Several tenant-level consolidation phases pool all agents' experiences or nodes
(U5, U6, U9, U10), two tick participants keep "last result" in one field for all agents (U7, U8), and
two relationship phases read the other agent's own relationship memories (U11). Per-agent in-memory
state in `CognitionCore` and the orchestrators, the CAPS engine state, the per-agent save point, cache
eviction, memory hygiene, theory of mind, mental models and `social-inference` were read and are keyed
by agent; none found there (details in section 2.6).

## 2. Data model and scoping conventions

### 2.1 What the stores enforce

- `MindMapStore` (mindmap-api) is keyed by tenant only. `MindMapSubgraph(id, name, type, rootNodeId,
  tenantId, createdAt)` has no agent (`MindMapSubgraph.java:5-12`). A node has `properties`, an optional
  `principalId` and `sharedWith`. Edges have no owner. `neighbors(nodeId, tenantId)` applies no
  visibility filter.
- Reference backend `InMemoryMindMapStore.search` (`mindmap-inmem`, lines 392-413): nodes in id order,
  filters, then `limit`. `type` is the subgraph type. `text` matches when the node name or any property
  value contains it (`matchesText`, 417-421). The principal filter applies only when the query carries a
  caller principal. `resolveNode` (268-288): alias, else the first node in the tenant with that name,
  ignoring case.
- `PrincipalVisibility.isVisible` (`cognitive-api`, lines 9-15): visible when the caller is null, when
  the owner is null, when owner equals caller, or when shared. A record with no owner is visible to
  every caller.
- Memory: `MemoryInput.of(subject, domain, tenantId, text)` leaves the owner null
  (`MemoryInput.java:40-44`); `MemoryInput.ownedBy(...)` sets it (52-56). The in-memory store buckets by
  `(tenantId, subject.id(), domain)` — the subject type is not part of the key
  (`InMemoryMemoryStore.java:132`, `150-152`) — and filters by `PrincipalVisibility` (161). The JPA and
  SQLite chronological queries use the same rule: match on entity id, then
  `principal IS NULL OR principal = caller OR shared` (`JpaMemoryStore.java:142-146`,
  `SqliteMemoryStore.java:469-476`). Only those query lines were read in the two SQL backends.
- The helpers `ExperienceEvents.toMemoryInput`, `MoodEvents.toMemoryInput`,
  `ReflectionEvents.toMemoryInput` and `RelationshipEvents.toMemoryInput` use
  `Subject.of("agent", agentId)` and `PrincipalId.agent(agentId)`.
- `PrincipalId.value()` is `"agent:" + id` (platform `PrincipalId.java`), not the bare agent id.

### 2.2 The five conventions for "whose is this"

1. Kebab `agent-id` node property, compared strictly. Used by most of `cognition`
   (`CognitionObservationBuilder`, the derivation phases, `BehavioralSynthesisPhase`).
2. "Own or unowned": a node with no `agent-id` counts as shared. `CognitiveGoalOrchestrator.queryGoals`
   (`:151-163`) and cognitive-runtime `SubgraphNodes.visibleTo` (`:51-53`).
3. `PrincipalId` on the node or memory plus a caller principal on the query (`TemporalIndex`,
   `CognitiveProfile`, `DomainActivation`, `StandingProspects`, `GutFeelingParticipant`). Unowned is
   visible to all.
4. A per-agent subgraph: `ExperienceConsolidationPhase` writes graduated nodes to `"cognitive-" + id`
   (`:624-627`) with `agent-id` (`:611`) and no principal.
5. Overlays in the people subgraph: a shared person node (camelCase `agentId` = the person) and one
   overlay per observer (trait `overlay`, camelCase `agentId` = the observer, a ref to the shared node).

Where they collide:

- Only five node writers in in-scope main code set a principal (`DriveGoalBridgeParticipant:131`,
  `BeliefRevisionPhase:264,338`, `ConversationBridge:100`, memory-seeding `CognitiveSchemaHandler:65`).
  Every other pipeline writer sets `agent-id` at most. So nodes that convention 1 treats as private are
  "unowned, visible to all" under convention 3.
- The overlay id format differs. `RelationalSchemaWriter.write` (`:89`) stores the bare observer id;
  `PerspectivalResolver.loadOverlays` (`:48`) and `CognitiveProfile.compare` (`:150`) compare the property
  with `principal.value()`, that is `agent:<id>`. Overlays written by the relationship code are therefore
  never merged by `cognitive-index`. The `cognitive-index` tests write the `agent:<id>` form
  (`CognitiveProfileTest:181`).
- Several writers use "the first subgraph of a type in the tenant" (`SubgraphUtils.ensureSubgraph`,
  `MindMapExtractor.findOrCreateSubgraph`, `BiographyUtils.ensureSubgraph`) or a substring match on the
  agent id (`findCognitiveSubgraph`, U18).

### 2.3 Is the cognitive subgraph per tenant or per agent?

Both. Graduated experiences go to a per-agent `cognitive-<agentId>` subgraph. Sub-thought graduations,
extracted cognitive entities, tension nodes and the belief-revision cursor go to the tenant's first
cognitive subgraph. There is one goal subgraph and one behavioural subgraph per tenant for all agents.

### 2.4 How consolidation knows which agent

It does not, by contract: `ConsolidationPhase.run(String tenantId, List<String> subgraphPriority)`
(`ConsolidationPhase.java:12`), run by `ConsolidationScheduler` as `_system` (`:347-350`). Each phase
recovers the agent itself: from the memory subject (`ExperienceConsolidationPhase`), from the node
`agent-id` (`BehavioralSynthesisPhase`, derivation phases, `DissonanceDetectionPhase`), from the node
principal (`BeliefRevisionPhase`), from the registered agents (`CuriosityRefreshPhase`), or not at all
(`SubThoughtConsolidationPhase`, `GoalRecognitionPhase`, `MergeDetectionPhase`, `GoalResolutionPhase`,
`GoalPrioritizationPhase`, `EdgeInferencePhase`, `CommunitySummaryPhase`,
`ContradictionResolutionPhase`).

### 2.5 Keys of the other state

| State | Key | Where |
|---|---|---|
| `CognitionCore.agentState` | `AgentKey(agentId, tenantId)` | `CognitionCore.java:249-255` |
| Effective cognitive defaults | `TenantAgentKey` | `EffectiveCognitiveDefaults.java:66-67` |
| CAPS state | `key(tenantId, agentId)`; topology shared | `VolatileCapsEngine.java:46,80,89` |
| CBR state records | identity `agentId` (+ `subjectId`), filtered by `producerAgentId` | `UserProfileMemory`, `MentalModelMemory`, `NarrativeMemory`, `StrategyMemory` |
| Orchestrator maps | `agentId` + `tenantId` in several spellings | mood, drives, goals, strategy, mental model, user model, gut feeling, anticipation, interaction dynamics |
| Agent-only keys (no tenant) | `agentId` | `CognitiveAttentionMediator.drainAttention(principalId)`, `RegulationTracker`, drive `last*ByAgent` maps, `DomainActivationParticipant.lastComputedAt`, `SocialBeliefs`, `InMemorySocialInference.minds`, `CognitiveMemoryRetriever.tickContexts` |
| Attention | `principalId` + tenant; null principal = every registered agent | `CognitiveAttentionAccumulator.java:183-214` |

The agent-only keys do not mix agents inside one tenant. They would mix two tenants that reuse an agent
id; that is tenant isolation and outside this audit.

### 2.6 Places the brief asked to be reported even if clean

- **Per-agent state maps in `CognitionCore` and the orchestrators.** Keyed as in 2.5. None found, except
  the two unkeyed "last" fields in U7 and U8, and `CognitionCore.latestView` (`:147`), which the scoped
  `promptSections(agentId, tenantId)` (`:1326-1330`) does not use.
- **Save point.** `CognitionCore.snapshot(agentId, tenantId)` / `restore(AgentSnapshot)` (`:2601`) hold
  in-memory state of one agent and touch no graph node. `CognitiveWorld.restore(WorldSnapshot)`
  (`:140-199`) replaces the whole tenant: every store component and every agent. There is no per-agent
  graph restore, so restoring one agent cannot change another agent's nodes, and restoring a world
  changes all of them by design.
- **Cache eviction.** All 13 `evictIdle` bodies remove only entries whose own last-use time is older
  than the cutoff. None found.
- **Memory hygiene and experience retirement.** `MemoryHygieneOrchestratorImpl.retireExperiences`
  (`:318-345`) keeps only memories whose subject is the agent; CBR eviction works on that agent's
  records (`:256-291`). No cross-agent eviction found. Two couplings: the CBR batch limit is applied
  before the agent filter (U17), and the opt-in tenant threshold (U26).
- **Theory of mind, mental models, social-inference.** `TheoryOfMindEngine` has no store access;
  `TheoryOfMindBridge.infer` uses only the acting agent's appraisal; `MentalModelOrchestrator` reads
  `ExperienceQuery.forAgent(state.agentId, …)` (`:389-390`); `OtherModelDerivationPhase` builds A's model
  of B from A's own nodes; `InMemorySocialInference` holds one mind per observer, fed only by
  `register`, `witness` and `hear`. None found. `SocialMind` internals were not examined. The two places
  that do read the other agent's actual state are U11 and U12.
- **Prompt sections that list graph nodes.** Strict on `agent-id`: `CognitionObservationBuilder` (nine
  sites), `BehavioralPromptSection.render`, `CuriosityPromptSection`, `CharacterDrivePromptSection`,
  `NeedsPyramidPromptSection`, `OtherModelPromptSection`. Not strict: `EmergentGoalPromptSection` (U1),
  `EntityKnowledgePromptSection` (U2, U4), `AttentionPromptSection` (U3, U13),
  `DomainActivationPromptSection` (U7), `SocialComparisonPromptSection` (U12),
  `CognitionObservationBuilder.renderBeliefs` (U19), the cognitive-runtime capability sections (U20).

## 3. UNSCOPED findings

"Live by default" means: active on the factory path with default beans, in a CDI host. On the builder
path the same code is active only when the host passes the part named. Conditions on data are stated
per finding.

| id | file:line | what leaks | live by default? | existing two-agent test? | certainty |
|---|---|---|---|---|---|
| U1 | `cognition/.../goal/CognitiveGoalOrchestrator.java:151-163`; writers `memory-seeding/.../biography/GoalHandler.java:39-90`, U6, U10 | Goal nodes with no owner are listed as "Your current goals" for every agent | Reader yes (default bean). `GoalHandler` is host-called | `CognitiveGoalOrchestratorTest.queryGoals_includesSharedGoalsWithoutAgentId` asserts the unowned case as intended; none for seeded goals of two agents | read-and-traced |
| U2 | `memory-seeding/.../biography/LifeEventHandler.java:56-59` (+10 sites); reader `cognitive-index/.../CognitiveProfile.java:208-232` | B's imported life events, mood context and relationship history shown to A as "You remember" | Reader yes when the host's `SubjectResolver` returns other agents; import is host-called | none found | read-and-traced |
| U3 | `mindmap-intelligence/.../CuriositySignalGenerator.java:129-146,153-158`; `consolidation/CuriosityRefreshPhase.java:49-66` | Names of any node in the tenant, B's private nodes included, in questions sent to A | yes | none found | read-and-traced |
| U4 | `cognitive-index/.../CognitiveProfile.java:64-112,174-183`; feeders `TemporalIndex.java:79-103`, `RecurringThoughtPhase.java:162-188` | Name and edges of any node whose id reaches entity knowledge, whoever owns it | yes | `TemporalIndexTest.callerPrincipal_filtersMemoryByVisibility` covers owned memories only | read-and-traced |
| U5 | `mindmap-intelligence/.../consolidation/SubThoughtConsolidationPhase.java:111-113,143-146,176-181,244-272` | All agents' sub-thoughts pooled per entity; broadcast "Concern about X escalating"; ownerless graduated node | yes, when experiences carry sub-thought attributes | `SubThoughtConsolidationPhaseTest` has no second agent | read-and-traced |
| U6 | `mindmap-intelligence/.../consolidation/GoalRecognitionPhase.java:100-101,104-118,139-144` | All agents' experience text in one recogniser call; ownerless goal; broadcast | yes, unless `casehub.mindmap.goals.llm.enabled=false` | `GoalRecognitionPhaseTest` has no second agent | read-and-traced |
| U7 | `cognition/.../core/DomainActivationParticipant.java:52,71-76,88-89`; `CognitionCore.java:2053-2058` | B's domain-activation section rendered in A's prompt | yes | no test class for the participant | read-and-traced |
| U8 | `cognition/.../core/CognitiveProfileParticipant.java:26-28,74-76`; `CognitionCore.java:2031-2040` | B's entity knowledge rendered in A's prompt when A renders after B ticked | yes; order-dependent | no test class for the participant | read-and-traced |
| U9 | `mindmap-intelligence/.../consolidation/MergeDetectionPhase.java:104-120,135-193` | Same-named nodes of two agents in one subgraph merged; one deleted | yes; needs same-named nodes in a shared subgraph | `MergeDetectionPhaseTest` has no second agent | read-and-traced (merge); producer of the condition not traced |
| U10 | `mindmap-intelligence/.../consolidation/GoalResolutionPhase.java:159-163,180-181,244` | Other agents' goals as decomposer context; ownerless sub-goals; sub-goals of different owners merged | yes; `expand` needs `urgency > 0.7` | `GoalResolutionPhaseTest` has no second agent | read-and-traced |
| U11 | `memory-api/.../relationship/RelationshipQuery.java:11-15`; `cognition/.../relationship/RelationalSchemaEvolutionPhase.java:123-125`; `RelationshipStagePhase.java:132-134` | B's own relationship memories move A's trust, intimacy, role and familiarity toward B | yes | `RelationalSchemaEvolutionPhaseTest` stores observer-subject memories only; no `RelationshipStagePhaseTest` | read-and-traced |
| U12 | `cognition/.../core/CognitiveProfileParticipant.java:57-68`; `cognitive-index/.../CognitiveProfile.java:119-171` | Other agents' owned affect records (and `agent:`-form overlays) compared and rendered in A's prompt | yes when the resolver returns other agents | `CognitiveProfileTest.compareReturnsPerspectivePerAgent` asserts it as intended | read-and-traced |
| U13 | `mindmap-intelligence/.../consolidation/CognitiveAttentionAccumulator.java:202-214,243-249` | Any signal with a null principal goes to every agent, with a node name or free text | yes | `CognitiveAttentionAccumulatorTest.null_principal_broadcasts_to_all_registered_agents` asserts it as intended | read-and-traced |
| U14 | `mindmap-core/.../runtime/AffectTrajectoryDecorator.java:50-57` | Affect records about agent-owned nodes stored without an owner; they feed every agent's gut feeling and domain activation | yes | `AffectTrajectoryDecoratorTest.updateNode_sharedNode_noPrincipalId` asserts the unowned case | read-and-traced (writer); numeric readers read |
| U15 | `mindmap-intelligence/.../consolidation/GoalPrioritizationPhase.java:140-144,153,181-185` | One agent's goal edges scale every agent's goal `importance` and `priority` | yes | `GoalPrioritizationPhaseTest` has no two-owner case | read-and-traced |
| U16 | `consolidation/BehavioralSynthesisPhase.java:732-737`; `cognition/.../situational/ShadowArchetypePromptSection.java:128-135`; `SituationalPersonalityParticipant.java:277-282` | Agent's person node found by substring search; first hit may be another agent's node | yes; needs a `person`-type subgraph and host-seeded archetype properties | none found | read-not-traced |
| U17 | list in 3.17 | Limit applied tenant-wide before the agent filter; one agent's volume hides another's own records | yes | none found | read-not-traced |
| U18 | `findCognitiveSubgraph` in four derivation phases, e.g. `OtherModelDerivationPhase.java:275-282` | Agent's subgraph chosen by substring of the agent id in the subgraph id or name | yes | none found | read-not-traced |
| U19 | `mindmap-intelligence/.../MindMapExtractor.java:400-414,491-501`; `cognition/.../CognitionObservationBuilder.java:589-614` | Extraction for A updates B's same-named node; cognitive entities land in the tenant's first cognitive subgraph | host-called | `MindMapExtractorTest` has no second agent | read-and-traced |
| U20 | `cognitive-runtime/.../SubgraphNodes.java:51-53`; `GoalCapability.java:59-63`; `ConsolidationCapability.java:65-72` | Ownerless goals and graduated insights rendered for every agent | third assembly path (`CognitiveAvatar`), not built by factory or builder | `GoalCapabilityTest.rendersOnlyOwnAndUnownedGoals` asserts it as intended | read-not-traced |
| U21 | `cognition/.../goal/DriveGoalBridgeParticipant.java:84-88,98-110,135-141` | B's drive goal attached to A's similarly named goal node; A's node updated; B's later abandonment marks A's node dormant | opt-in | `DriveGoalBridgeParticipantTest` is single-agent | read-and-traced |
| U22 | `cognition/.../prompt/BehavioralPromptSection.java:375-389` | Another agent's intention goal replaces A's behaviour text | opt-in | none found | read-not-traced |
| U23 | `cognitive-index/.../GoalRelevanceModulationFactor.java:51-64` | All agents' active goals weight A's memory retrieval | opt-in | none found | read-not-traced |
| U24 | `mindmap-intelligence/.../consolidation/EdgeInferencePhase.java:259-262,443-469` | All agents' recent experiences in one inference prompt; edges added between any owners' nodes | opt-in | `EdgeInferencePhaseTest` has no second agent | read-not-traced |
| U25 | `mindmap-intelligence/.../consolidation/CommunitySummaryPhase.java` | Ownerless summary nodes named after member nodes | opt-in | not checked | read-not-traced |
| U26 | `cognition/.../memory/HygieneAdaptationPhase.java:168-170,235`; `MemoryHygieneOrchestratorImpl.java:209-222` | Tenant retention threshold adapts on the sum over agents | opt-in | `HygieneAdaptationPhaseTest` has tenant isolation only | read-not-traced |
| U27 | `mindmap-intelligence/.../ActionAppraisalObserver.java:90-129` | Goal relevance computed over all agents' goals | unwired | — | read |
| U28 | `cognition/.../core/ConsolidationMediator.java:52-62` | Four artifact kinds delivered to every agent | unwired (no main-code producer of those kinds) | `ConsolidationMediatorTest.differentAgentSeesSameConsolidation` | read |

Counts: 18 live by default (U1–U18; U9, U16, U17 and U18 depend on data conditions stated below),
2 host-called or third path (U19, U20), 6 opt-in (U21–U26), 2 unwired (U27, U28).

### U1. Goal nodes with no owner are every agent's goals

- Reader: `CognitiveGoalOrchestrator.queryGoals`, `:151-163`.
  ```java
  var nodeAgentId = node.property("agent-id").orElse(null);
  return nodeAgentId == null || agentId.equals(nodeAgentId);
  ```
  `doTick` (`:112-148`) appraises each such goal; `EmergentGoalPromptSection.render` (`:35-83`) prints
  `"Your current goals:"` with `goal.name()` (`fromCognitive`, `:114-136`). Goal emotions also push mood
  through `GoalEmotionMoodBridge`.
- Writers that leave the owner out: memory-seeding `GoalHandler.handle(profile, agentId, tenantId)`
  (`:38-108`) puts each imported goal and sub-goal in the tenant's one goal subgraph with no `agent-id`
  and no principal, and skips a goal when another agent already imported one with the same name
  (`:42-43`); `GoalRecognitionPhase` (U6); `GoalResolutionPhase.expand` (U10).
- What B sees: A's imported goals, by name, as B's own current goals. In a hidden-role game an imported
  goal can state the role.
- Liveness: the orchestrator is a `@DefaultBean` (`CognitionOrchestratorDefaults.java:227-234`) and the
  section is added when goals are enabled (`CognitionCore.java:1380-1383`); manifest entry
  `cognitive-goals`. Builder path: only when the host passes `cognitiveGoalOrchestrator`. `GoalHandler`
  runs when the host imports a biography. Host evidence: `wacky-manor` ships a `goals.yaml` per character
  and imports them into one tenant; it does not pass a `cognitiveGoalOrchestrator` to its builder.
- Existing test: `CognitiveGoalOrchestratorTest` checks that a goal owned by `agent-2` is excluded and
  that an unowned goal is included. `GoalHandlerTest` has no second agent.
- Proposed test: `GoalHandlerTest.importedGoal_isOwnedByTheImportingAgent` — import a profile with goal
  "Find the heir" for `ava`, tick the orchestrator for `ben`, assert `ben`'s `currentState` has no goal
  named "Find the heir". Fails today.
- Certainty: read-and-traced.

### U2. Imported backstory memories have no owner and are shown to other agents

- Writer: `LifeEventHandler.handle`, `:56-59`.
  ```java
  var input = MemoryInput.of(
      Subject.of("agent", agentId), domain, tenantId,
      entry.description())
  ```
  Same owner-less form under the agent's subject: `CurrentStateHandler.java:59` (mood domain, the
  "recent context" text), `EntityEnrichmentHandler.java:174` (relationship), `RelationshipHandler.java:92`
  (experience). Same form with a `subject` variable not traced: `engram/MemoryImportPhase.java:56`,
  `EntityEnrichmentPhase.java:256,279,302,327`, `TrajectoryImportPhase.java:39,77`.
- Reader: `CognitiveProfileParticipant.collectSeeds` (`:84-88`) adds `byName(subjectId)` for each subject
  the host's resolver returns. `CognitiveProfile.resolve` finds the node with that name, collects its id
  and name as subject ids (`collectEntityIds`, `:186-196`) and queries six domains with the caller's
  principal (`queryMemories`, `:208-232`). `EntityKnowledgePromptSection.renderEntity` (`:45-78`) prints
  up to three memories per domain under "You remember", "Your relationship", "Your reflections".
- What A sees of B: when a node is named exactly B's agent id, B's imported life events and relationship
  history, as A's own memories. Memories B stored through the standard helpers are owned and are not
  shown.
- Liveness: `CognitiveProfile` is `@ApplicationScoped` and the factory wires it
  (`CognitionCoreFactory.java:249-251`); `ENTITY_KNOWLEDGE` is on under `CognitionConfig.all()`. The
  default `SubjectResolver` returns nothing (`CognitionDefaultBeans.java:198-201`); the resolver is a
  `tick` argument, so this needs a host resolver that returns other agents' ids. Builder path: when the
  host passes `cognitiveProfile`. Host evidence: `wacky-manor` passes `cognitiveProfile`
  (`PlaybookOrchestrator.java:281`), its resolver returns the other characters in the room (`:426-433`),
  its person nodes are named by agent id (`ManorCognitiveSeeder.java:79`), and it imports
  `life-events.yaml` per character.
- Backends: holds for the in-memory store and for the JPA and SQLite chronological queries (2.1). Mem0,
  Graphiti and Qdrant were not examined.
- Existing test: none found. `LifeEventHandlerTest` has no second agent.
- Proposed test: `entityKnowledge_ofAnotherAgent_doesNotListThatAgentsImportedMemories` — import one life
  event for `ben`, add a person node named `ben`, tick `ava` with a resolver returning `{ben}`, assert
  `ava`'s entity-knowledge text does not contain the life-event description. Fails today.
- Certainty: read-and-traced.

### U3. Curiosity questions are built from every node in the tenant

- `CuriositySignalGenerator.compute`, `:129-146`; `collectStructuralSignals`, `:153-158`.
  ```java
  List<MindMapSubgraph> subgraphs = store.listSubgraphs(tenantId);
  ...
  "What is " + orphan.name() + "'s connection to other entities?",
  ```
  The agent passed to `computeSignals` (`:113-126`) changes weights only. `MindMapAnalyzer`
  (`mindmap-core`) has no owner filter. `CuriosityRefreshPhase.run` (`:49-58`) sends one such set to each
  profiled agent, or to all with a null principal; `addSignals` (`:60-67`) puts the question in the
  signal reason and the node id in `sourceNodeId`.
- What A sees of B: `AttentionPromptSection` (`:17-27`) prints `"- [DRIVE_SHIFT] <subgraph type> (score):
  <question>"`. The question carries the node name. Private nodes are named with private text: graduated
  experiences by their proposition, `wacky-manor` belief nodes by the belief
  (`ManorCognitiveSeeder.java:155`). A belief node with no edges is an orphan and scores 1.0. The node
  id then seeds entity knowledge (U4).
- Liveness: phase is `@ApplicationScoped @Priority(40)`. Needs the attention subsystem on.
- Existing test: `CuriosityRefreshPhaseTest` and `CuriositySignalGeneratorTest` have no case with two
  owners.
- Proposed test: `curiosityRefresh_doesNotNameAnotherAgentsNode` — one orphan node with
  `agent-id=ben` named "ben suspects ava", two profiled agents, run the phase, assert no signal
  addressed to `ava` contains that name. Fails today.
- Certainty: read-and-traced.

### U4. Entity knowledge renders any node id it is given

- `CognitiveProfile.resolve`, `:64-112`, and `resolveNode`, `:174-183`.
  ```java
  if (query.nodeId() != null) {
      return mindMapStore.getNode(query.nodeId(), query.tenantId());
  ```
  The node's principal and `agent-id` are not consulted. The ids are not restricted upstream:
  `collectSeeds` (`CognitiveProfileParticipant.java:90-106`) takes them from attention signals (U3, U13,
  and `RecurringThoughtPhase.resolveTopics`, `:178-185`, which takes the first node in the tenant whose
  name or any property contains the topic text) and from temporal focus. `TemporalIndex.queryMindMap`
  (`:79-103`) returns every node without a principal updated in the last seven days
  (`DefaultTemporalFocusOrchestrator.tick`, `:52-68`), which includes other agents' graduated
  experiences (2.2).
- What A sees of B: `"About <node name> (<subgraph type>):"`, up to five edges as
  `<edge type> → <node id>`, and non-memory refs. Rendered only when the node has edges, refs, a
  trajectory or visible memories. Node properties are not printed.
- Liveness: as U2 for the profile. `TemporalIndex` is `@ApplicationScoped`; the focus orchestrator is a
  `@DefaultBean` (`CognitionDefaultBeans.java:509-523`). Which nodes surface depends on id order, the
  limit of 40 and the top 7.
- Existing test: `TemporalIndexTest.callerPrincipal_filtersMemoryByVisibility` covers owned memories,
  not nodes that carry only `agent-id`.
- Proposed test: `entityKnowledge_skipsNodeOwnedByAnotherAgent` — a node with `agent-id=ben`, one edge,
  no principal; give its id to `ava` as a briefing signal; assert `ava`'s entity knowledge is empty.
  Fails today.
- Certainty: read-and-traced.

### U5. Sub-thoughts of all agents are pooled

- `SubThoughtConsolidationPhase.run`, `:111-113` and `:143-146`.
  ```java
  List<Memory> memories = memoryStore.scan(
      new MemoryScanRequest(tenantId, ExperienceEvents.DOMAIN.name(),
          null, null, MAX_PER_PASS, cursor));
  ```
  The accumulation key is `new EntityTypePair(entity, type)`, with no agent. Signals have a null
  principal: `"Concern about " + entity + " escalating (n instances)"` (`:176-181`), contradiction and
  polarity-shift signals. `graduateSubThought` (`:244-272`) writes `"<entity> — <type>"` into the
  tenant's first cognitive subgraph with no `agent-id` and no principal. `unresolvedIntentions()`
  (`:103`) is pooled too and read by U6.
- What B sees of A: that somebody holds a concern, intention or contradiction about an entity, with a
  count that sums agents; the graduated node through U4 and U20.
- Liveness: `@ApplicationScoped @Priority(16)`. Needs experience memories with sub-thought attributes.
  Those are written by `SubThoughtExtractor.applySubThoughts` (`:119-133`); the consumer of
  `SubThoughtExtractionRequested` was not traced. Imported memories with provenance
  `biographical-import` are skipped (`:131`).
- Existing test: `SubThoughtConsolidationPhaseTest` has no second agent.
- Proposed test: `concernsOfTwoAgents_areNotCountedTogether` — two agents each with fewer than the
  threshold of "concern" sub-thoughts about `carol`, together at the threshold; assert no escalation
  signal. Fails today.
- Certainty: read-and-traced.

### U6. Goal recognition reads all agents' experiences and writes ownerless goals

- `GoalRecognitionPhase.run`, `:100-101`.
  ```java
  List<Memory> experiences = memoryStore.scan(
          new MemoryScanRequest(tenantId, "experience", null, null, 100, cursor));
  ```
  All texts are joined into one string for `recognizer.recognize` (`:104-118`). Each recognised goal is
  added with no owner (`:139-140`) and announced with a null principal (`:141-144`).
- What B sees of A: a goal recognised from A's experiences, as B's own goal (U1) and as a broadcast
  attention line with the goal description.
- Liveness: `@ApplicationScoped @Priority(45)`. `LlmCognitiveGoalRecognizer` is enabled unless
  `casehub.mindmap.goals.llm.enabled` is `false` (`enableIfMissing = true`); whether it returns goals
  without a session pipeline was not traced.
- Existing test: `GoalRecognitionPhaseTest` has no second agent.
- Proposed test: `recognisedGoal_belongsToTheAgentWhoseExperienceProducedIt` — experiences for `ava`
  and `ben`, a stub recogniser returning one goal; assert the node has `agent-id` and the signal a
  principal. Fails today.
- Certainty: read-and-traced.

### U7. `DomainActivationParticipant` keeps one snapshot for all agents

- `DomainActivationParticipant`, field `:52`, `tick` `:71-76` and `:88-89`.
  ```java
  private volatile @Nullable DomainActivationSnapshot lastSnapshot;
  ...
  lastSnapshot = computeCascade(context, cognitiveSubgraphs);
  ```
  The recompute guard is per agent (`lastComputedAt`), the result is not. The prompt customizer reads
  `participant.lastSnapshot()` with no agent (`CognitionCore.java:2053-2058`).
- What A sees of B, in strict tick-then-render order: after a consolidation pass A recomputes, B
  recomputes, then A's next tick returns early and A's prompt shows B's "Your emotional patterns across
  knowledge domains" section. Separately, `computeCascade` (`:95-118`) pairs every non-empty cognitive
  subgraph of the tenant, so A's own snapshot already covers `cognitive-<B>` subgraphs by name.
- Liveness: `DomainActivation` is `@ApplicationScoped`; factory `:252-254`; `DOMAIN_ACTIVATION` on under
  `all()`; needs two non-empty cognitive subgraphs, which per-agent subgraphs give with two agents.
  Builder path: when the host passes `domainActivation`.
- Existing test: none; no test class for the participant.
- Proposed test: `promptSections_afterAnotherAgentRecomputed_rendersOwnSnapshot`. Fails today.
- Certainty: read-and-traced.

### U8. `CognitiveProfileParticipant` keeps the last tick's result in unkeyed fields

- `CognitiveProfileParticipant`, fields `:26-28`, assignment `:74-76`.
  ```java
  lastEntityKnowledge = List.copyOf(resolved);
  lastComparisons = Map.copyOf(comparisons);
  lastSocialComparisons = Map.copyOf(socialComparisons);
  ```
  Read with no agent at `CognitionCore.java:2031-2040`. `collectSeeds` (`:100`) also uses the no-argument
  `temporalFocus.lastFocus()`, a single field (`DefaultTemporalFocusOrchestrator.java:40,67,71-73`).
- What A sees of B: when `promptSections(A, tenant)` is assembled after B's tick — a host that ticks all
  agents and then renders, or concurrent ticks — A's prompt carries B's entity knowledge, including B's
  own memories under "You remember". In strict tick(A)-then-render(A) order it is A's.
- Liveness: as U2.
- Existing test: none; no test class for the participant.
- Proposed test: `promptSections_forFirstAgent_afterSecondAgentTicked_showsFirstAgentsEntityKnowledge`.
  Fails today.
- Certainty: read-and-traced. Whether the host ticks all agents before rendering was not checked.

### U9. Merge detection merges nodes of different owners

- `MergeDetectionPhase.run`, `:104-120`.
  ```java
  store.mergeNodes(keepId, removeId, tenantId);
  MindMapNode kept = store.getNode(keepId, tenantId);
  pendingSignals.add(new AttentionSignal(null, tenantId, SignalCategory.MERGE_CANDIDATE,
  ```
  `detectCandidates` (`:135-193`) compares nodes of one subgraph by name and neighbours, excluding
  `SUMMARY` and `CapsGenerated`. Names equal ignoring case give a score of at least 0.9 and auto-merge.
  No `agent-id` or principal check. The store's merge deletes one node and merges properties, newer
  wins, `agent-id` included.
- What B changes of A's: A's node is deleted or re-attributed; a broadcast names the kept node.
- Condition: two agents must each own a same-named node in one subgraph. Per-agent `cognitive-<agent>`
  subgraphs avoid this for graduated experiences, and attractors are excluded. It can happen in the
  tenant's goal subgraph, in a host that keeps all agents' nodes in one cognitive subgraph, and through
  U18. No default-path producer of that condition was traced.
- Liveness: `@ApplicationScoped @Priority(24)`.
- Existing test: `MergeDetectionPhaseTest` has no second agent.
- Proposed test: `sameNamedNodesOfTwoAgents_areNotMerged`. Fails today.
- Certainty: read-and-traced for the merge; the condition is data-dependent.

### U10. Goal resolution uses other agents' goals and merges sub-goals across owners

- `GoalResolutionPhase.expand`, `:159-163` and `:180-181`; `merge`, `:244`.
  ```java
  List<MindMapNode> contextNodes = goalNodes.stream()
          .filter(n -> !n.id().equals(node.id())).toList();
  GoalDecompositionResult result = decomposer.decompose(description, contextNodes, tenantId);
  ```
  Sub-goals are added with no owner. `merge` joins sub-goals with similar names and equal
  `contentDomain` by `store.mergeNodes(a.id(), b.id(), tenantId)` and links the survivor to both parents.
- What B sees or changes of A's: A's goals are context in the decomposition of B's goal; the sub-goals
  become everyone's (U1); a sub-goal of A can be merged into B's.
- Liveness: `@ApplicationScoped @Priority(35)`. `expand` needs a goal with `urgency > 0.7`; the only
  main-code writer of `urgency` is `GoalHandler.java:52`. `LlmCognitiveGoalDecomposer` is enabled as in
  U6. `sync` (`:358-401`) groups by principal for a host `GoalLifecycleProvider`: see section 4.
- Existing test: `GoalResolutionPhaseTest` has no second agent.
- Proposed test: `expand_passesOnlyTheOwnersGoalsAsContext_andOwnsTheSubGoals`. Fails today.
- Certainty: read-and-traced.

### U11. Relationship phases read the target's own relationship memories

- `RelationshipQuery.forPair`, `:11-15`.
  ```java
  return new MemoryQuery(
      List.of(agentId, otherAgentId), RelationshipEvents.DOMAIN, tenantId,
      null, null, 50, null, MemoryOrder.CHRONOLOGICAL);
  ```
  Both agents are subjects; there is no caller principal and no filter on the other party.
  `RelationalSchemaEvolutionPhase.updateSchema` (`:121-210`) and
  `RelationshipStagePhase.updateFamiliarity` (`:130-186`) count all returned memories by pleasure and
  write A's overlay.
- What changes: A's trust, intimacy, role, power asymmetry and familiarity toward B move with B's own
  relationship events with anyone, and with A's events with third parties. Numbers only; no text shown.
- Liveness: both `@ApplicationScoped` (`@Priority(20)` and `@Priority(18)`). Need a people subgraph
  (`casehub.cognition.relationship.subgraph`) and relationship-domain memories.
- Existing test: `RelationalSchemaEvolutionPhaseTest` stores memories only under the observer.
  `RelationshipQueryTest.forPairUsesMultiEntity` asserts the two-subject query.
- Proposed test: `targetsOwnRelationshipMemories_doNotChangeObserversSchema`. Fails today.
- Certainty: read-and-traced.

### U12. Perspective comparison reads other agents' own records

- `CognitiveProfileParticipant.tick`, `:57-68`; `CognitiveProfile.compare`, `:119-171`.
  ```java
  for (var s : subjects) agents.add(PrincipalId.agent(s));
  var cmp = profile.compare(withPerspective, agents);
  ```
  For each other agent, `compare` queries memories and affect "as seen by" that agent, so it reads
  records owned by them. It also merges that agent's overlay when the overlay id is in `agent:<id>` form;
  overlays written by `RelationalSchemaWriter` use the bare id and do not match (2.2).
  `SocialComparisonPromptSection` prints the distance and dominant difference between the two others.
- What A sees: how two other agents actually feel about an entity, from their own records. This reads
  the others' state; it is not A's belief about them. It looks intended (`PERSPECTIVE_COMPARISON`).
- Liveness: as U2; on under `all()`.
- Existing test: `CognitiveProfileTest.compareReturnsPerspectivePerAgent` and `SocialComparisonTest`
  assert the behaviour.
- Proposed test: `tick_doesNotReadMemoriesOwnedByOtherAgents` — a memory about entity `e1` owned by
  `ben`; tick `ava` with resolver `{ben}`; assert `lastSocialComparisons` holds nothing derived from it.
- Certainty: read-and-traced. No run confirmed what is rendered with bare-id overlays.

### U13. A signal with no principal goes to every agent

- `CognitiveAttentionAccumulator.addSignals`, `:202-214`.
  ```java
  for (String agentId : registry.agentIds(tenantId)) {
      String cKey = compositeKey(agentId, tenantId);
  ```
  Sources with a null principal: U5, U6, U9, `GoalPrioritizationPhase` for goals without `agent-id`
  (`:162`), and `onAffectRecorded` (`:243-249`), which reads the kebab `agent-id` only — overlays and
  shared person nodes carry camelCase `agentId`, so a PAD change over 0.3 on them is broadcast with the
  node name.
- Liveness: `@ApplicationScoped`; rendered when the attention subsystem is on.
- Existing test: asserted as intended (table).
- Proposed test: one per source, as in U5, U6, U9.
- Certainty: read-and-traced.

### U14. Affect records about agent-owned nodes are stored without an owner

- `AffectTrajectoryDecorator.updateNode`, `:50-57`.
  ```java
  String agentId = before.properties().get(io.casehub.neocortex.mindmap.OverlayRef.AGENT_ID);
  if (agentId != null) {
      principalId = io.casehub.platform.api.identity.PrincipalId.agent(agentId);
  ```
  Only camelCase `agentId` is read. A node that carries kebab `agent-id` gets an ownerless affect record.
  A PAD change on a shared person node is attributed to that person, whoever made it.
- Readers: `GutFeelingParticipant` (`:119-123`, newest 50 affect records, own or unowned),
  `DomainActivation.correlate` (`:58-74`), `CognitiveProfile.computeTrajectory`. Numeric influence.
  Which writers change PAD through `updateNode` on agent-owned nodes was not traced.
- Existing test: `GutFeelingParticipantTest.layer2OnlyReturnsAgentScopedAffectMemories` covers owned
  records only.
- Proposed test: `padUpdateOnNodeWithAgentIdProperty_recordsAffectOwnedByThatAgent`. Fails today.
- Certainty: read-and-traced for the writer.

### U15. Goal importance is scaled by the busiest goal in the tenant

- `GoalPrioritizationPhase.prioritize`, `:140-144` and `:153`.
  ```java
  for (MindMapNode node : activeGoals) {
      int inbound = countImportanceEdges(node, tenantId);
      if (inbound > maxInbound) {maxInbound = inbound;}
  ```
  `importance` and `priority` are written to each node (`:181-185`). Numeric coupling between agents.
- Liveness: `@ApplicationScoped @Priority(38)`.
- Proposed test: `importance_isNormalisedWithinOneAgentsGoals`. Fails today.
- Certainty: read-and-traced.

### U16. The agent's person node is found by substring search

- `BehavioralSynthesisPhase.resolveArchetypeFamily`, `:732-737`.
  ```java
  var nodes = store.search(
          MindMapQuery.of(tenantId, 10).withType(SubgraphTypes.PERSON).withText(agentId));
  return Optional.ofNullable(nodes.getFirst().properties().get("archetype-1-family"));
  ```
  Same pattern at `ShadowArchetypePromptSection.java:128-135` and
  `SituationalPersonalityParticipant.buildPhaseSalienceMap`, `:277-282`. The first node whose name or any
  property contains the agent id is used: a longer id, or an overlay that names the agent.
- Condition: a subgraph of type `person` and host-seeded `archetype-*` properties (no main-code writer).
  `wacky-manor`'s people subgraph has type `social`, so the search finds nothing there.
- Certainty: read-not-traced.

### U17. Limits applied before the agent filter

One agent's volume can push another agent's own records out of its read. Nothing is disclosed. Sites,
with the limit: `BehavioralPromptSection.render` `:247-253` (100);
`ShadowArchetypePromptSection.resolveDominantAttractor` `:115-118` (200);
`RecurringThoughtPhase.discoverAgents` `:136-142` (2000); `PerspectivalResolver.loadAllOverlays`
`:38-42` (1000); `TemporalIndex.queryMindMap` (40). From the first pass, lines not re-checked:
`DriveProfileDerivationPhase.run` 106-107, `SelfStandardDerivationPhase` 82-83,
`PrioritySignatureDerivationPhase` 97-98, `OtherModelDerivationPhase` 108-109 (2000 each);
`RecurringThoughtScorer` 231-244, 302-307 (200); `BehavioralSynthesisPhase.findUnprocessedGraduated`
453-461; `ExperienceConsolidationPhase` scan window 201-206 and evidence 446-456;
`StrategyMemory.subjectInsights` 58-61, `evidenceCount` 152-158, `recentEvidence` 160-168;
`MemoryHygieneOrchestratorImpl` 252-258; `ProactiveRegulationParticipant` 69-71 (opt-in).
Certainty: read-not-traced.

### U18. Subgraph placement by substring of the agent id

- `OtherModelDerivationPhase.findCognitiveSubgraph`, `:275-282`.
  ```java
  .filter(sg -> sg.id().contains(agentId) || sg.name().contains(agentId))
  ```
  Same helper in `DriveProfileDerivationPhase`, `SelfStandardDerivationPhase` (falls back to the first
  cognitive subgraph) and `PrioritySignatureDerivationPhase`. An id that is a substring of another
  (`ann`, `joanna`) matches the other's subgraph. The in-memory store uses random UUIDs as subgraph ids,
  so a short id made of hex letters (`ed`, `bea`, `ada`) can match an unrelated subgraph id by chance.
  The nodes still carry the right `agent-id`; the harm is to readers that go by subgraph (U7, U9,
  `DriveAdaptationPhase`).
- Certainty: read-not-traced.

### U19. Extraction resolves entities by name across owners (host-called)

- `MindMapExtractor`, `:400` and `:410-414`.
  ```java
  MindMapNode existing = store.resolveNode(pe.name(), null, tenantId);
  ```
  An existing node with that name, whoever owns it, is updated with the new properties and PAD.
  Cognitive kinds go to the tenant's first cognitive subgraph (`findOrCreateSubgraph`, `:491-501`).
  `CognitionObservationBuilder.renderBeliefs(beliefSubgraphName)` (`:589-614`) lists every `Belieflike`
  node of the named subgraph as "Your Beliefs" with no owner check; it is safe only while the host keeps
  one belief subgraph per agent and no other writer puts belief-like nodes in it.
- Liveness: runs when the host calls `ConversationBridge` or fires the extraction event.
- Proposed test: `extractionForOneAgent_doesNotUpdateAnotherAgentsSameNamedNode`. Fails today.
- Certainty: read-and-traced.

### U20. cognitive-runtime capabilities render ownerless nodes (third assembly path)

`SubgraphNodes.visibleTo` (`:51-53`) treats a node with no `agent-id` as shared. `GoalCapability`
(`:59-63`) prints "Active goals" and `ConsolidationCapability` (`:65-72`) prints graduated insights,
summaries and curiosity nodes on that rule. With U1, U5, U6 and U10 writing ownerless nodes, each agent
sees the others'. `NeedsCapability` and `TemporalCapability` use the same helper (first pass, not
re-checked). Reached through `CognitiveAvatar`, which neither the factory nor the builder constructs.
Certainty: read-not-traced.

### U21–U26. Opt-in

- **U21 `DriveGoalBridgeParticipant`.** `bridgeProposal` (`:81-96`) reads all goal nodes of the tenant
  and `findMatch` (`:98-110`) accepts an exact or Jaro-Winkler ≥ 0.85 match on name or description with
  no owner check; `enrichExistingNode` (`:135-141`) then updates that node and records it as B's, and
  `syncAbandonments` (`:143-161`) later sets it `dormant` when B's drive drops. Excerpt:
  `MindMapNode match = findMatch(canonical, existingGoals);` (`:86`). Wired only when exactly one
  `TermNormalizer` bean resolves (factory `:243-245`); the implementations are in `knowledge-pipeline`,
  not audited. Proposed test:
  `tick_secondAgentWithSameGoalName_createsItsOwnNodeAndDoesNotTouchTheFirstAgents`. read-and-traced.
- **U22 `BehavioralPromptSection.findMatchingIntention`** (`:375-389`): searches goal nodes of the whole
  tenant for `intention-suppress` equal to a CAPS node id, which is the same for every agent. Needs
  habit configuration; no main-code writer of the property. read-not-traced.
- **U23 `GoalRelevanceModulationFactor.getActiveGoals`** (`:51-64`): all active goals of the tenant.
  Off unless `casehub.cognition.retrieval-modulation.goal-relevance-enabled` is set (first pass).
- **U24 `EdgeInferencePhase`**: `enableIfMissing = false` (`:41-44`). Newest 500 experiences of the
  tenant (`:259-262`); `persistEdges` (`:443-469`) resolves by name and adds ownerless edges.
- **U25 `CommunitySummaryPhase`**: off by default (`casehub.mindmap.consolidation.community-summary.enabled`,
  first pass); ownerless summary nodes named after member nodes. Lines not re-checked.
- **U26 `HygieneAdaptationPhase`**: build property `casehub.cognition.hygiene-adaptation.enabled`.
  `tenantGapSummary` (`MemoryHygieneOrchestratorImpl.java:209-222`) sums all agents; the result sets the
  tenant retention config (`:235`).

### U27–U28. Unwired

- **U27** `ActionAppraisalObserver.computeGoalRelevance` (`:90-129`) iterates all goal nodes; the default
  `ActionAppraisal` is a no-op and the manifest lists `heuristic-action-appraisal` as not wired.
- **U28** `ConsolidationMediator.isRelevant` (`:52-62`) returns `true` for `MergePerformed`,
  `MergeFlagged`, `CuriosityQuestion` and `CommunitySummaryCreated`; no main-code producer of those
  artifacts was found by grep.

## 4. UNCLEAR

| Item | What was seen | What would settle it |
|---|---|---|
| `ContradictionResolutionPhase` (`@Priority(28)`) | Removes one of several conflicting edges on a node (`:145-185`, `:323-380`). Edges have no owner, so two agents' differing facts on a shared node are "resolved" by deleting one. `run` (`:105-140`) was not read in full | Decide whether per-agent facts may live as edges on shared nodes; read `run` |
| `GoalResolutionPhase.sync` (`:358-401`) | Groups by principal for a host `GoalLifecycleProvider`; default is a no-op | Read a real provider |
| `DriveAdaptationPhase` (host-constructed) | Assumes one agent per cognitive subgraph (first pass, 93-178, 271-305) | A test with two agents in one cognitive subgraph, and with U18 |
| `CognitiveDefaultsRegistry.profiles` | `Map<String, CognitiveDefaults>` of file-loaded profiles; key format not verified | Read the loader |
| `caps-situation-cbr` `CbrCachingSituationDecorator` (opt-in) | Caches classifications by tenant, description and personality-key digest under one constant entity id; can reuse another agent's classification and stores descriptions in a tenant-level domain | Decide whether a situation description is private |
| `SocialNormDetector` | Tenant-level norms from host-recorded observations, one list for every agent whether or not it witnessed the behaviour | Decide whether norms need a witness filter |
| `ReflectionQuery.salient`, `SubThoughtTickParticipant:114` | Call sites seen, definitions not opened | Read them |
| Memory backends Mem0, Graphiti, Qdrant; MindMap SQLite and other backends | Not examined | Read their query filters against 2.1 |

## 5. SHARED BY DESIGN

| What | Reason |
|---|---|
| Shared person nodes in the people subgraph | One node per person; each observer's view is in its overlay |
| `TYPE_SYSTEM` sentinel and cursor nodes | Bookkeeping per tenant, no mental content |
| `SchemaDiscoveryPhase`, `RetokenisationPhase.buildTrieFromGraph` | Tenant vocabulary of types and surface forms |
| `ConsolidationScheduler.validateCapabilities` | Wiring check |
| CAPS network topology | Static network; state is per agent |
| `CognitiveWorld` save and restore | A world save point is the whole tenant by definition |
| `ExperienceReaders` graduation and cursor keep-rules | Tenant-level rule on which experiences may be retired; retirement itself is per agent |
| `eraseSubject` in `UserProfileMemory` / `StrategyMemory` | Erasing a subject for all agents is the purpose; no in-repo caller found |
| World review and scoring dimensions (`cognition/world/review`, `world/scoring`) | Tenant-level diagnostics; not examined beyond their purpose |

Strictly, "a node with no owner is shared" (conventions 2 and 3) is also a design decision, and the
tests assert it. It is listed under UNSCOPED because the pipeline's own writers produce ownerless nodes
and memories that hold one agent's private content.

## 6. Counts

Call sites found by grep in in-scope main code (lines, not calls; wrappers and decorators are counted;
`.search(` can match a non-MindMap search):

| module | MindMap read | MindMap write | memory read | memory write | CBR read | CBR write |
|---|---|---|---|---|---|---|
| cognition | 101 | 41 | 29 | 5 | 31 | 14 |
| cognitive-index | 17 | 0 | 15 | 1 | 0 | 0 |
| cognitive-runtime | 2 | 0 | 2 | 0 | 0 | 0 |
| mindmap-api | 13 | 17 | 0 | 0 | 0 | 0 |
| mindmap-core | 40 | 18 | 0 | 1 | 0 | 0 |
| mindmap | 0 | 17 | 0 | 0 | 0 | 0 |
| mindmap-intelligence | 155 | 102 | 19 | 1 | 0 | 0 |
| caps-situation-cbr | 0 | 0 | 0 | 0 | 2 | 1 |
| memory-seeding | 45 | 56 | 6 | 15 | 0 | 0 |
| cognition-api, cognitive-api, cognitive-eidos, caps-api, caps-engine, caps-llm-classifier, social-inference | 0 | 0 | 0 | 0 | 0 | 0 |
| total | 373 | 251 | 71 | 23 | 33 | 15 |

How many were read in full was not tallied site by site. Every site in the files named in sections 2 to
5 was read in its method. The files in section 7 contain sites that were counted but not read.

## 7. What was not checked

- No test and no pipeline run. Tick order, concurrency and what a prompt finally contains were reasoned
  from code.
- Not examined (main code): mindmap-intelligence `DriveDescriptionGenerationPhase`,
  `CuriosityDescriptionGenerationPhase`, `SearchBudgetDescriptionGenerationPhase`,
  `SignificanceAccumulator`, `RetrievalAccessTracker`, `ActivityQueryService`, `TypeRegistry` internals,
  `InformationGapDetector`, `FuzzyNodeResolver`, `MindMapNameTrieProvider`, `CheckInService`,
  `HeuristicActionAppraisal`, the consumer of `SubThoughtExtractionRequested`; cognition
  `EmotionRegulationTickParticipant`, `PersonalityStateService`, `SearchBudgetPromptSection`,
  `CapsSettlementParticipant`, `LlmReflectionSynthesizer`, `SubThoughtTickParticipant`,
  `InteractionDynamics`, `InnerLifeOrchestrator`, `MemoryHygieneScheduler`, `ExperienceRetention`,
  `DefaultIntegrityChecker`, `world/*`; cognitive-index `EffectiveCognitiveDefaultsScheduler`,
  `CognitiveDerivationEngine`, `CognitiveProfileWatcher`; cognitive-runtime `BriefingCapability`,
  `MemoryCapability`, `InnerThoughtsCapability`, `AppraisalCapability`, `CognitiveAvatar*`;
  cognitive-eidos; mindmap-core `DerivedEdgeDecorator`, `TraitApplicationDecorator`,
  `UseDependentDecayStore`, `NodeRefCleanupProcessor`; caps-llm-classifier internals; `SocialMind`.
- memory-seeding: only the owner of each written memory and goal was checked. How an engram import is
  scoped, `CognitiveSchemaHandler`, `SyntheticGraphWriter`, `BackstorySeeder` and `ImportQualityGate`
  were not examined.
- Tests: checked by method name and by a search for a second agent id, except the bodies quoted in
  section 3. `PipelineFlowTest`, `SignalCensusTest`, `LongRunPipeline`, `S06TwoAgentIsolationTest` were
  not read in full. `TwoAgentIsolationTest` covers attention briefing, descriptor and view scoping only;
  `ExperienceConsolidationIsolationTest` covers the owner of graduated nodes.
- U16, U17, U18, U20 and U22–U26 were read at the cited lines; their callers and the data that would
  trigger them were not traced.
- I stopped after the modules listed in the brief; `corpus`, `rag-*`, `inference-*`,
  `knowledge-pipeline`, web capture, avatar and speech were out of scope.
