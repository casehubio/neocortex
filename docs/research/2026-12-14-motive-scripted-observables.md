# Motive system, scripted stage: table of observables

Date: 2026-12-14. Written from reading code only, before any motive code existed and before any run.
Specification: `2026-12-13-motive-system-protocol.md`, sections 4, 6, 7 and 11.

Levels: **(i)** candidate state; **(ii)** the `drive-intensity` node; **(iii)** the output of an existing
reader. A prediction about the pipeline seen only at (i) or (ii) is reported "not observed in the pipeline".

## 1. What the readers do, as read

| Reader | File | What it does with a node that has `drive-type`, `intensity`, owner, no `description` |
|---|---|---|
| Appraisal, drive list | `AppraisalTickParticipant` 246–253 | Adds `Drive(driveType, CHARACTER, intensity, "adapted")` to the appraisal input. Any `drive-type` string is accepted. Runs only on a tick with an observation |
| Appraisal prompt | `LlmAppraisalStrategy.buildUserMessage` 290–296 | Prints `- <drive-type>: <intensity %.2f>` under `Drives:`. Seen in the harness as `FlowModel.prompts("appraisal")`. **Two decimals only** |
| Appraisal, active concerns | `AppraisalTickParticipant.buildActiveConcerns` 776–803 | **Skips a drive node with no `description`** (line 784). So a prose-free node is never an active concern and has no concern salience. Active goal nodes with `agent-id` are concerns (name as text) |
| `CharacterDrivePromptSection` | `CognitionCore` 1422 | Added to the prompt **only when appraisal is not active**. Under `CognitionConfig.all()` it is absent. When present it prints `- <type> (<NN>%) — <description>`: a number of ours, and a dangling dash for no description |
| `NeedsPyramidPromptSection` | 20–60 | Reads only the *presence* of a `drive-type` that is in the host's tier mapping. No level |
| `CognitionObservationBuilder.resolveAdaptedDrives` | 367–392 | Host-constructed builder; maps nodes to `DriveSnapshot(type, intensity, "", context)`. Not constructed by the harness |
| `MindMapDriveSource` | whole file | Reads a node whose `drive-type` is exactly a `DriveAxis` name; else falls back to disposition words (road b). **No main code constructs it** (the default `DriveOrchestrator` uses `AffiliationDrive`, `CompetenceDrive`, …) |
| `DriveGoalBridgeParticipant` | whole file | Does **not** read `drive-intensity` nodes. It writes a goal node for each goal the host registered (`GoalProposalOrchestrator.registeredGoals`) |
| `GoalProposalOrchestrator` | 250–345, 460–500 | Reads the four-axis `DriveProfile` only. Proposes per axis at or above `proposalThreshold` (0.4) through a host `DriveGoalMapper`; sorts by `driveIntensity` descending, ties by axis ordinal; then a 60-minute cooldown during which `currentProposals` is empty |
| `DriveComposer` (road a) | 46–63 | `intensity = raw + tanh(mood + personality + modulations)`, clamped; then `DriveOrchestrator.applySmoothing` |
| `DriveAdaptationPhase` | — | Not constructed by main code; needs a host reinforcement map; rewrites `intensity` on existing nodes. Not used in this stage: it would be a second writer |
| Five consolidation phases (`mindmap-intelligence`) | — | `DriveDescriptionGenerationPhase` writes prose from a model call; not run in this stage (rule: no prose on nodes) |

Consequences fixed here, before any run:

1. **Placeholders.** `A` and `B` are accepted as `drive-type` by the appraisal drive list. They are not
   accepted by `MindMapDriveSource` (axis names only) and so cannot reach the drive profile or the goal
   machinery. Finding; per 11.2 the goal predictions (M6, M8), the second trait census and M18's second run
   bind A to `AFFILIATION` and B to `COMPETENCE`. No reader is changed.
2. **Two host wirings**, both test-scope host beans:
   - *default wiring* — the harness as it is; nodes typed `A`, `B`. Level (iii) = the `- A: x.xx` line of
     the agent's appraisal prompt on its next tick with an observation (one-tick lag: the candidate writes
     after the step).
   - *axis wiring* — a host `DriveOrchestrator` bean whose competence and affiliation sources are
     `MindMapDriveSource`, and a host `DriveGoalMapper` bean (AFFILIATION → `goal-a`, COMPETENCE → `goal-b`,
     description equal to the name, no prose). Nodes typed `AFFILIATION`, `COMPETENCE`. Level (iii) =
     `DriveOrchestrator.currentDrives(agent).drives().get(axis).intensity()` and the proposals. This is a
     host choice a real host could make; it is not the default assembly, and results under it say so.
     Steps are 61 minutes so every tick is outside the goal cooldown.
3. **"A-linked goal adopted" (M6, M8).** Read from `GoalProposalOrchestrator.currentProposals(agent, tenant)`
   after the tick. The *goal slot* is the first of `goal-a` / `goal-b` in that list (the orchestrator's own
   order: intensity descending, tie by axis ordinal, COMPETENCE before AFFILIATION). *Adoption tick* = the
   first tick at which the list holds a motive-linked proposal; *adopted goal* = the slot winner at that
   tick. The driver, acting as host, then registers it (`appendGoals`), and the bridge's goal node
   (`origin-drive`, `agent-id`) is checked to exist: that is the bridge's output. The scripted
   deductive proposal (`mend-things-with-sam`) is ignored by name.
4. **Strength** is held in a fixture map (the "profile"), not an `AffinityProfile`: carrying a declared
   affinity through `CognitiveDefaults` makes the cold-start seeder write one goal node per affinity, which
   would stand between the candidate and the goal observable. Results say "fixture map".
5. **Residual**: `exp(0.2 × gaussian)` per (agent, motive), drawn before tick 0 by the profile builder from
   `java.util.Random(seed)` over agents then motives in sorted order; seed 20261214 for P/Q runs. The
   candidate classes hold no random source.
6. **Fixtures** (none is a value): `base(A) = 0.5`, `base(B) = 0.5` (0.7 in the M8 run, stated there); the
   one facet is `Withdrawal`, P = 0.8, Q = 0.2 (reversed: P = 0.2, Q = 0.8); rate slow 0.05, fast 0.5;
   β ∈ {0.2, 0.5}; C3 step 0.05 per boundary, strength clamped to [0.05, 1]; level clamped to [0, 1].
   Cue of a motive is 1 on an event marked for it, else 0. `n` = steps since the last "met" (0 on the met
   step). C3 at a boundary: for each motive with marked events since the last boundary,
   `strength += sign × 0.05 × signum(unmet − met)`; the node is rewritten only after the next step
   (so a boundary moves strength and not the level). C4: a concern is live from its commitment mark to
   its "met" mark; while live it is written as a node with `intensity` 1.0 (a concern has no strength; 1.0
   means "live"); when closed the node is deleted.
7. **M1 at level (iii).** The appraisal prompt prints two decimals. Fixed here: at (ii) the node value must
   strictly rise at every step while `internal < 1` and the level is below 1, and never fall; at (iii) the
   printed value must equal the node value to two decimals, never fall, and end above where it began.
   Strict rise at every tick is therefore claimed at (ii) only, and the report says so.

## 2. Already seen: cannot be observed at level (iii)

- **Appraisal concern salience of a motive.** No description, no concern (line 784). Rule 7 forbids the
  description. So "concern weight of A" has no level-(iii) observable; only goal nodes can be concerns.
- **Prompt text for a motive under `CognitionConfig.all()`.** `CharacterDrivePromptSection` is off when
  appraisal is on. The character-facing prompt sections carry nothing from a placeholder node. (The
  appraisal prompt is a sub-model prompt, not the character prompt.) M21's "no prompt text for B" is
  checked against both, but it is vacuous for the character prompt.
- **Strict per-tick rise** past two decimals (item 7 above).
- **Lasting strength, clock, residual**: nothing in the pipeline reads them; they are level (i) by
  construction. M9, M10, M17, M19 are about that state together with the core's own save point.
- **The goal machinery under default wiring**: no node reaches it at all.
- **Observation builder**: not constructed by the harness; not used.

## 3. Observables per prediction

Grid: c ∈ {0.1, 0.5, 1.0} × rate ∈ {0.05, 0.5} × residual ∈ {off, on} × form ∈ {linear, saturating} = 24.
Candidates: C0, C1, C2a, C2b(β 0.2), C2b(β 0.5), C3 = {C2a, C2b 0.2, C2b 0.5} × sign {+, −}, C4.
"State" = `MotiveDriver.state(agent)` (strength, residual, clock, level). "Node" = the agent's
`drive-intensity` node property `intensity`. "Line" = the `- <type>: x.xx` line in the agent's appraisal
prompt on the following step. "Profile" = `core.drives().currentDrives(agent)` under axis wiring.

| # | Candidates | Observable | Deepest level available |
|---|---|---|---|
| M1 | C2a, C2b, C3± | State level of A; Node A; Line A, over a run of cue-A steps with no met | (iii) Line, two decimals; strict rise (ii) |
| M2 | C2a, C2b, C3± | After a step marked met-A: Node A and Line A lower than before it; state strength of A equal across that step; then higher again | (iii) Line; strength (i) |
| M3 | C2a, C2b, C3± | Twin worlds, same script, one has met-A on one step: Node B and Line B equal in both at every step | (iii) Line B |
| M4 | C2a vs C2b | Unmarked steps (cue 0) after a long unmet run: Line A is `0.00` in C2a and above `0.00` in C2b; node likewise | (iii) Line |
| M5 | C2a, C2b, C3± | Twin worlds: a step marked cue-B in one, unmarked in the other; Node A and Line A equal in both at every step; at each of the two strengths of A (P and Q) | (iii) Line A |
| M6 | C1, C2a, C2b, C3±; C0, C4 must not differ | Axis wiring. Adoption tick and adopted goal (section 1 item 3) for P and Q; bridge goal node. Reversed facet run. C0 and C4 also under default wiring (proposal lists equal) | (iii) proposals and bridge node |
| M7 | all | G registered for P and Q with `registerGoals` (one `DriveGoalProposal`, same numbers). Per tick: registered `driveIntensity` (GoalProposalOrchestrator), bridge goal node properties `drive-intensity`, `description`, the goal's line in the rendered prompt (`PipelineFlowTest.render`), and `appraisalParticipant().currentConcernSalience(agent)` entry for G | (iii) all four |
| M8 | C2a, C2b, C3± | Axis wiring, one agent, strength B > strength A (base B 0.7), A long unmet, B just met, both cued every step, no met: slot winner per tick; then a met-B step | (iii) proposals |
| M9 | all with state | `CognitiveWorld.capture()` + `MotiveDriver.snapshot()` at step t; fresh `FlowHost`, restore both; run both k steps: State, Node, Line equal each step | (i) state; (ii)/(iii) for level |
| M10 | all with state | Restore one save into two fresh hosts; one gets met-A. State/Node/Line of A differ from t+1; of B equal; canonical JSON of the save and the driver snapshot unchanged | (iii) Line; snapshot (i) |
| M11 | all | P alone holds a third motive `ZP`. Q's appraisal prompts and Q's rendered prompt never contain `ZP`; no node with `agent-id` P is `NodeOwnership.visibleTo` Q; the readers' query (`agent-id` = Q) returns no P node; a public goal node is in both rendered prompts | (iii) prompts |
| M12 | C1, C2a, C2b, C3± | Axis wiring, c = 0: two runs of one agent differing only in the facet: Profile AFFILIATION and proposals equal each tick. With c > 0 they differ. Second census (reported): disposition word changed with the node present | (iii) Profile |
| M13 | C1, C2a, C2b, C3 | Candidate level. Cast 200, seed 20261214, four facets uniform on [0,1]; R² of strength(A) on the facets (least squares); residual off must give R² > 1 − 1e-9, on must give R² < 1. Printed: R², share of |r| < .20 | (i) by design |
| M14 | C2, C3± | Candidate level, same cast. Each member gets its own seeded met/unmet script. C2: rank order of strength unchanged. C3: Spearman(initial, after 40 boundaries) ≤ Spearman(initial, after 4) | (i) by design |
| M15 | C3± | Axis wiring. One step with a `cold` event marked cue-A (unmet), then a boundary, then a step. On no step and at no boundary do both the state strength of A and the Profile AFFILIATION (or node) change | (iii) Profile + (i) strength |
| M16 | all | Default wiring. Run the same script with no driver and with the driver attached and no strengths and no G: `WorldJson.canonical(capture)` and the full prompt log equal. A host-seeded node with a description on a briefed agent is unchanged after the run | (iii) whole world |
| M17 | C1, C2a, C2b, C3± | Fork (as M10); one branch unmet-A steps, the other met-A steps, a boundary every 3 steps. State strength per step and boundary | (i): nothing in the pipeline reads strength |
| M18 | all | Two agents with equal descriptors, differing only in strength of A, receive the same `friendly` step marked met-A. `core.mood().currentMood` P/A/D before and after that tick; the change must be equal. Both wirings | (iii) mood |
| M19 | C1, C2a, C2b, C3±, residual on | Profile builder twice with one seed: equal; another seed: differs. `State.residual` equal at step 0, last step, after restore, in both fork branches. Reflection: no candidate or driver field is a `java.util.Random` / `RandomGenerator` | (i) by design |
| M20 | C1, C2a, C2b, C3± | Twin worlds differing only in strength of A (0.3 / 0.7): State strength B, Node B, Line B equal every step; axis wiring: Profile COMPETENCE equal every step. C3: strength B changes only at a boundary after a B-marked event | (iii) Line B / Profile |
| M21 | C1, C2a, C2b, C3± | An agent with strength for A only: no node with `drive-type` B at any step; no `- B:` line in its appraisal prompts; rendered prompt has no line for B. Axis wiring (reported): what `MindMapDriveSource` returns for COMPETENCE with no node | (iii) appraisal prompt |

Reported, not judged (11.4): fall in level per met event against strength per candidate (state and Line);
R² and share of |r| < .20; second census numbers.

Pipeline runs use the factory path for the full grid; one grid corner (c 0.5, fast, residual off, linear)
is repeated on the builder path. If the full grid proves too slow to run for a prediction, the report says
which points ran.

## 4. Scripts and agents, fixed before any run

- Every agent's descriptor is the harness's neutral one (`FlowHost.NEU`: collaborative, principled,
  measured, semi-autonomous, compromising; every facet 50) with only `Withdrawal` changed where stated.
- Events: an unmarked or cue-only event has key `note` (the scripted appraisal treats it as irrelevant),
  partner `mara`. M15 uses key `cold`; M18 uses key `friendly`.
- **Level script** (M1–M5, M20, M21; default wiring; 16 steps of 10 minutes; a boundary after steps 4, 8, 12):
  steps 1–8 cue-A; step 9 met-A; steps 10–12 cue-A; steps 13–14 cue-B; steps 15–16 unmarked.
  Agents in one host, each with its own script: P and Q (base script); P3 (as P, step 9 is cue-A, not met);
  P5 and Q5 (as P and Q, steps 13–14 unmarked); P20 (as P, strength of A set to 0.3 and, in a second seat
  P20b, 0.7); S (strength for A only).
- **Goal script** (M6; axis wiring; 61-minute steps): every step cue-A and cue-B, no met, 8 steps, P and Q;
  then the same with the facet reversed.
- **Competition script** (M8; axis wiring): one agent, strength A from the grid (facet 0.5), base B 0.7;
  A's clock starts at 40 (long unmet), B's at 0; 12 steps cue-A and cue-B; step 13 met-B with cue-A;
  steps 14–15 cue-A and cue-B.
- A prediction is first run to see its outcome; the assertion written afterwards states what was seen.
  A failure is kept as a failure (R5) and encoded as observed with a `PREDICTION Mx FAILED` comment.

## 5. After the runs: deviations and what was seen (added 2026-12-14, after sections 1–4; nothing above was changed)

Scripted pipeline only; no model calls. Full grid (24 points) on the factory path, one corner
(c 0.5, fast, residual off, linear) on the builder path. Numbers are from the test output of
`io.casehub.neocortex.cognition.flow.motive.*Test`.

**Deviations from sections 1–4**

- Level script: a consolidation boundary was also placed after step 16 (`LevelRun.BOUNDARY_AFTER`), added in
  code before the first level run but after section 4 was written.
- M18 script: the first version ran the two agents on one host, one after the other, so they had different
  gaps before the met tick. The mood change then differed for every candidate, C0 included (C0 writes
  nothing), with the same numbers at every grid point: default wiring X1 [0.1199, 0.0994, −0.0334],
  X2 [0.1175, 0.0974, −0.0352]. That is a fault of the script, not an effect of strength. The script now
  runs each agent alone on its own host with the same id and clock. This is the one script changed after a
  red result; the first result is kept here.
- One helper sits outside the `motive` package directory: `flow/MotiveAccess.java`, a public wrapper around the
  package-private `PipelineFlowTest.render`.
- Strength is held in a fixture map, not in `AffinityProfile`. C4's live concern is written as intensity 1.0.

**Failed predictions (kept as failures; encoded as observed with `PREDICTION Mx FAILED`)**

- M1, C3 over C2a with the negative sign: the node fell at the first boundary at the 12 fast-rate points
  (c 0.1, fast, residual off, linear: 0.515 → 0.465 at step 5). Hop: the candidate's own strength step at
  the boundary while the internal term is at its cap. Held for the other eight levelled candidates.
- M6, all ten candidates, 24/24 and the builder corner: under axis wiring both P and Q are offered `goal-a`
  on tick 1 at 0.8136, before any node exists. Hop: `MindMapDriveSource` fallback with no node, plus
  `DriveComposer`'s personality term. Under default wiring no reader turns a node into a goal.
- M8: C2a and C3 over C2a, 24/24 and the builder corner — A's goal holds the slot on all 15 ticks although
  B's node is higher (builder corner, tick 3: node A 0.5, B 0.7; profile A 0.788, B 0.720). C2b(0.2) and C3
  over it: no flip at the 12 slow-rate points. C2b(0.5) and C3 over it: those 12 plus the three fast,
  residual-off, saturating points (node A 1.0, B 0.982; both profile values 1.0; slot to B). Where C2b
  "holds" (winners `AABBBBBBBBBBBAA`), both profile values are at the clamp and the order is the
  tie-break by axis in `GoalProposalOrchestrator`, not the levels: not evidence for the prediction.
- M12, third part ("the strength road moves A"), C2b(0.5) and C3 over it: at three points (fast, linear;
  c 0.1 residual off and on; c 0.5 residual on) a different strength changed nothing in profile or
  proposals; the node is at the candidate's clamp for both strengths. The other two parts held.

**Held**: M2, M3, M4, M5, M20, M21 (default wiring, level iii, the `Drives:` line of the appraisal prompt);
M7, M9, M10, M11, M16, M17 (safety); M15; M20 under axis wiring; M18 with the corrected script (the mood
change is identical for both strengths and identical under C0: nothing carries the node level to mood on that
tick). M13, M14, M19 held at candidate level only (cast 200) and are **not observed in the pipeline**.
M1's strict per-tick rise is seen at the node (level ii); the prompt line has two decimals and is non-strict.

**Reported, not judged (11.4)**

- Fall per met event (candidate state; strength 0.3 / 0.5 / 0.7): C1 0.000 / 0.000 / 0.000; C2a
  0.300 / 0.500 / 0.700; C2b(0.2) 0.940 / 0.900 / 0.860; C2b(0.5) 0.850 / 0.750 / 0.650. Prompt line: C2a
  0.30 → 0.00 and 0.70 → 0.00; C2b(0.2) 1.00 → 0.06 and 1.00 → 0.14; C2b(0.5) 1.00 → 0.15 and 1.00 → 0.35.
- Cast of 200, R² of strength of A on four facets; share of |r| < .20: residual off 1.000 at every c
  (3 of 4); residual on, c 0.1: 0.016 (8 of 8); c 0.5: 0.270 (7 of 8); c 1.0: 0.614 (7 of 8).
- M14, C3, Spearman of level with initial strength, short run / long run: between 0.217 / 0.010 and
  0.679 / 0.059 (positive sign), 0.234 / 0.006 and 0.678 / 0.002 (negative sign).
- Second census, road a (AFFILIATION profile, collaborative vs independent descriptor): no node 0.8136 vs
  0.1364; C1 node 0.5, tick 8: 0.7677 vs 0.2364; C2a node 0.5: 0.7636 vs 0.2364; C2b(0.2) node 1.0: 1.0000 vs
  0.7364. Road b: with no node, COMPETENCE profile 0.5200 and `goal-b` proposed at 0.52. Road c: 0 goal
  nodes after the first tick of an agent with no profile (the cold-start seeder is not exercised here).

## 6. Reader stage: observables

Added 2026-12-14 for protocol section 13, from reading code only, before any code of this stage was compiled or
run. Sections 1–5 above are unchanged. A prediction seen only in candidate state is "not observed in the
pipeline".

### 6.1 Where the tests live, and how the real seeder is reached

- `cognition`'s own classpath has `memory-seeding` (`cognition/pom.xml`, compile dependency
  `casehub-neocortex-memory-seeding`), so the tests stay in `cognition/src/test/.../flow/motive/`.
- The harness's `EffectiveCognitiveDefaults.forTesting(clock)` has no profiles. `CognitionCore.tick` calls the
  seeder before it passes the tick's descriptor to `updateBase`, and `CognitiveGraphColdStartSeeder.seed` returns
  `NOTHING_TO_SEED` when the defaults carry no descriptor. So this stage registers a host bean
  `EffectiveCognitiveDefaults.forTesting(clock, profiles…)` with one explicit `CognitiveDefaults` per agent: its
  descriptor view (`EidosCognitiveProfileBridge.toDescriptorView`) and
  `BehavioralDefaults.affinityProfile = AffinityProfile(seeded, null)`. Strength is read back from that profile
  (`forAgentOrDefaults(...).affinityProfile().seeded()`); there is no fixture map.
- The seeder is the real `CognitiveGraphColdStartSeeder` (five-argument constructor over the host's defaults,
  stores and `CapsEngine`), registered as the host's `ColdStartSeeder` bean behind a delegate that builds it on
  first use (the `CapsEngine` bean does not exist yet when host beans are registered). On the factory path the
  factory's `coldStartEnabledConfig` field (a container sets it from `casehub.cognition.cold-start.enabled`,
  default `true`; without a container it is `false`) is set to `true` by a test-scope accessor in the core
  package. On the builder path the harness's builder call passes no seeder; the same accessor calls the core's
  package-private `configureColdStart`. Nothing under `src/main` changes.
- Two placeholder domains, `alpha` (motive A) and `bravo` (motive B): the seeder's text for an affinity with no
  `content` and no `subdomain` is `"Explore and grow in " + domain`. Single letters would not survive the
  salience tokeniser (words of four letters or more), which would decide N4 by construction.
- Strengths: `hi = min(1, strength(0.5, c, 0.8) × r0)`, `lo = min(1, strength(0.5, c, 0.2) × r1)` with the
  stage-one form and residual draws (`MotiveFixtures.strength`, `residuals(SEED, 1, 2)`; `r = 1` with the
  residual off). P declares alpha = hi, bravo = lo; Q declares them swapped. P and Q have the same disposition
  words and neutral facets, so only the declared strengths differ. C3's strength steps live in candidate state
  (the profile is not rewritten).
- One step = `FlowHost.step` with a 2-hour advance (`CognitiveGoalConfig.defaults()` has a one-hour surfacing
  cooldown; a shorter step would leave the goal out of the prompt on most ticks by the cooldown, not by any
  candidate), observation `"note: talk of alpha and bravo"` on every step for every agent, partner `mara`.
  Cue and "met" are marks, as in stage one.
- The goal carrier (`GoalCarrier`): after each step the candidate updates its state and the level of each
  motive is written to the agent's own goal node with `source-affinity` = the domain and `agent-id` = the
  agent: property `priority` (S0, S1) or `urgency` (S2). A motive with no such node gets no write. In S1 and S2
  the host sets `status` = `active` on the agent's affinity goals right after the agent's first step (the nodes
  do not exist before the first tick). **Tick 1 is therefore the seeder alone in every arm and for every
  candidate; tick k ≥ 2 reads what was written after step k−1.**
- A consolidation pass = the candidate's `atBoundary`, then one real
  `GoalPrioritizationPhase(mindMap, clock)` (`beginTick`, `run`) per host. Only this phase is run, not the whole
  consolidation pipeline.
- Grid: the 24 points on the factory path; the builder path at the corner (c 0.5, fast, residual off, linear).

### 6.2 What is read

| Name | Class and member |
|---|---|
| concern list | the `SalienceContext.activeConcerns()` that `AppraisalTickParticipant.tick` passes to the `SalienceStrategy` (built by the private `buildActiveConcerns`). Read through a recording host `SalienceStrategy` bean that delegates to `EntityAwareSalienceStrategy(ConcernBasedSalienceStrategy)`, the composition `CognitionDefaultBeans.salienceStrategy` makes when a MindMap store is present |
| salience map | `core.appraisalParticipant().currentConcernSalience(agent, tenant)`; key = the goal's name |
| surfaced goals | `CognitiveGoalOrchestrator.currentState(agent, tenant).goals()` (the bean the core ticks): node name, node id, owner |
| prompt goal list | the `Your current goals:` block of `EmergentGoalPromptSection`, from `MotiveAccess.render`: per line the text, the printed `[priority: n.nn]`, the `drive:` tag if any; order = line order |
| goal node | properties `priority`, `urgency`, `status`, `importance` of the node found by `MindMapQuery … withType(GOAL).withPropertyFilter("agent-id", agent)` and `source-affinity` |
| proposals (N7) | `core.goals().currentProposals(agent, tenant)`; `core.drives().currentDrives(agent, tenant).drives().get(AFFILIATION).intensity()` |
| candidate state | `MotiveState` (clocks, levels, strength) |

### 6.3 Observable per prediction and arm

| # | Arm | Script | Required observation (asserted) | Level |
|---|---|---|---|---|
| N1 | S0, C0 | P alone, 6 steps, a consolidation pass after step 3; the 6 distinct (c, residual) profiles | every tick: both affinity goals are among the surfaced goals and in the prompt goal list, alpha's line above bravo's (alpha is P's stronger), printed number = `%.2f` of 0.3 × strength; no tick's concern list or salience map holds either goal text; node `priority` after the pass = the seeded string, and no `status` | reader outputs |
| N2 | S0, S1 | P and Q, both cued every step, 4 steps, a pass after step 2 | tick 1: P's prompt lists alpha above bravo, Q's lists bravo above alpha. (Tick 1 is the seeder alone, see 6.1; ticks 2–4 are checked the same way and reported as "N2 later ticks", not as the prediction) | prompt goal list |
| N2 | S2 | same | tick 3 (first tick after the first pass): same order requirement | prompt goal list |
| N3 | S0, S1, S2 | one agent R: alpha = strength(0.5, c, 0.5) × r (the lower), bravo = 0.7 (stage one's M8 base). Two runs that differ only in alpha's starting clock: 0 (control) and 40 steps (raised). Both cued every step; passes after steps 4 and 8; "met" alpha on step 10; 12 steps | raised run: there is a tick t in 2..10 with alpha's line above bravo's, and alpha stays above on every tick from t to 10 (ticks 5 and 9 follow a pass); control run: alpha is not above bravo at t. Each miss is tagged: `FORM` when the candidate's own levels do not have the order, `READER` when the levels have it and the prompt does not, `ABSENT` when a line is missing | prompt goal list; candidate levels for the tag only |
| N4 | S1, S2 | the N2 run | at ticks 3 and 4 (4 follows the pass), when the node of P's alpha goal carries a higher level (`priority` in S1, `urgency` in S2) than Q's: both are in the concern list and salience(P, alpha goal) > salience(Q, alpha goal). S0: reported only (whether the goal is a concern at all) | concern list, salience map |
| N5 | S0, S1, S2 | P alone, both cued every step, passes after steps 4 and 8, 12 steps. Two runs: "met" alpha on step 6; no "met" | met run: alpha's printed number at tick 7 < at tick 6, and bravo's printed number at tick 7 equals bravo's at tick 7 of the no-met run. No-met run: alpha's printed number never falls from one tick to the next for ticks 2..12 (not required of C3 with the lowering sign). The change from tick 1 (seeded strength) to tick 2 (first candidate level) is reported, not judged. A missing line is tagged `ABSENT`, not counted as a lower number | prompt goal list |
| N6 | S0, S1, S2 | P and Q, P also declares a third domain `zulu` (0.6); the aim `aim-g` registered for both by `registerGoals` (as M7). Steps 1–6, a pass after 4; `WorldJson` save and candidate snapshot; fresh host, restore; both continue to step 12 with passes after 8 and 12. Fork: two fresh hosts from the save, one with "met" alpha on step 7, steps 7–10 | restore: at every step 7..12 the goal nodes' `priority`, `urgency`, `status` (every goal node of P and Q), candidate state, prompt goal list, surfaced goals and salience map are equal in the two hosts; the number of goal nodes is equal right after the restore's first tick (the seeder must not seed again). Fork: bravo's and zulu's node properties and candidate clocks equal at every step; alpha's node differs after step 7 for levelled candidates and never for C1. Isolation, every step: no node among Q's surfaced goals is owned by P; `zulu` is in none of Q's concern texts, surfaced goal names, prompt; P's prompt shows zulu on some tick. Aim: the `aim-g` prompt line is equal for P and Q on every tick and present on some tick. No affinity (C0 and C1, S0 and S1): an agent with an empty affinity profile has no node with `source-affinity`, and no prompt line with "Explore and grow" | node properties, reader outputs, candidate state |
| N7 | today's code | no declared affinity; two hosts, one disposition word changed (`socialOrient` collaborative → independent), a host `DriveGoalMapper` (stage one's `MAPPER`; without a mapper nothing is proposed, also reported), 3 steps | road a: the AFFILIATION intensity and the `goal-a` proposal and its prompt line; road c: `priority` of the seeded goal node with `source-drive` = affiliation and its prompt line. Required: exactly one of the two roads differs between the hosts | proposals, node, prompt |
| N8 | today's code | two agents with different disposition words and facets, both declaring alpha at the same strength, no `content` | the two goal node names are equal, equal `"Explore and grow in alpha"`, and the two prompt lines are equal. Deliberate exception, marked in the test: a third agent with a `content` string — its line differs (expected to fail by construction) | node name, prompt |

Expectations from 13.4 are not asserted. After the first run each test asserts what was seen; a prediction
that did not hold is marked `// PREDICTION Nx FAILED: <required> / <seen>`.

Known from reading, to be confirmed by the run: `GoalPrioritizationPhase.decay` sets an `active` goal whose
node confidence is under 0.4 to `dormant`; the seeder gives an affinity goal confidence = strength, so a
declared strength in [0.3, 0.4) made active (S1, S2) should leave the surfaced goals at the first pass.
`CognitiveGoalOrchestrator.selectForSurfacing` skips a goal whose `priority` is under 0.1, so a level under 0.1
written to `priority` removes the line.

## 7. Reader stage: after the runs (added 2026-12-14, after section 6; nothing above was changed)

### 7.1 Corrections to section 6 and changes to the scripts after a red result

1. **Printed number.** Section 6.3 gives the printed number of a seeded goal as 0.3 × strength. That was a
   misreading of the field order of `CognitiveGoalConfig`: the default `driveWeight` is 0.5, so the printed
   number is `priority × 0.5`. The first run of N1 was red at 6 of 6 profiles for that reason alone (expected
   0.15, printed 0.26 and the like). The helper now takes the factor from `CognitiveGoalConfig.defaults()`.
   With the factor corrected N1 is 4 of 6 (7.2).
2. **When the prompt is read.** In the first two runs `GoalCarrier.step` read the prompt after the candidate had
   written the level of the same step, so the prompt recorded for tick k was the one a tick k+1 would print. The
   prompt, the surfaced goals and the salience map are now read straight after the tick, before any write. Both
   results are kept: before the change N3 in S0 was 0 of 24 for every candidate and N5 in S0 was 0 of 24 for
   every candidate; after it N3 in S0 is 12 of 24 and N5 in S0 is 24 of 24 for C2b (7.2). N1, N4 and N6 gave the
   same counts before and after; N2 at tick 1 gave the same counts.
3. **One fork per class.** The two classes are run in separate invocations: together, with red assertions and
   the two reruns, they passed the 300 s fork limit of the parent POM.

No fixture, rate, clamp or threshold was changed.

### 7.2 What was seen

Grid: 24 points; candidates C1, C2a, C2b (β 0.2, 0.5) and C3 over each with both signs. The counts are in
`cognition/src/test/resources/motive/reader-stage-observed.txt`, which the tests compare against.

| | Arm | Seen |
|---|---|---|
| N1 | S0, C0 | Held at 4 of 6 profiles and at the builder corner. At 2 (residual on, c 0.5 and 1.0) the lower strength is under 0.3 and the seeder writes no goal node. Where it holds: printed in order of strength, not a concern, unchanged by a pass. |
| N2 | S0, S1, tick 1 | 16 of 24 for every candidate; 8 have no goal node for the lower want. Tick 1 prints the seeded strength: no candidate value has been read yet. |
| N2 | S2, after the first pass | 8 of 24 (C1, C2a, C3 over C2a); 6 of 24 (C2b, C3 over C2b: two clamp ties). 8: the lower goal is dormant after the pass. 8: no goal node. |
| N3 | S0 | 12 of 24 for every candidate (all slow-rate points); at the fast rate both levels sit at the ceiling. |
| N3 | S1 | 0 of 24. The tick after a pass prints both goals with one number: the phase rewrote `priority` from an `urgency` nothing wrote. |
| N3 | S2 | 12 of 24; the order moves only at a pass. |
| N4 | S0, S1, S2 | 0 of 24 for every candidate. S0: not a concern. S1, S2: equal salience at two levels, or the goal dormant or absent. |
| N5 | S0 | C2b and C3 over it: 24 of 24 (C3[C2b(0.2),-]: 20). C2a and C3 over it: 0 of 24, the line is gone after "met" (level 0 is under the surfacing minimum). |
| N5 | S1 | 0 of 24 except C3[C2b(0.5),-] 24 and C3[C2b(0.2),-] 20: the number falls at the tick after a pass with no "met" event. |
| N5 | S2 | 0 of 24: "met" does not reach the printed number before the next pass. |
| N6 | all | Restore, isolation, aim: 24 of 24 for every candidate in every arm; fork: 24 of 24. No affinity: no goal node, no line. |
| N7 | today's code | In 3 ticks one road moves what is proposed or printed: the seeded drive goal (priority 0.7 against 0.3, printed 0.35 against 0.15). The affiliation axis level differs too (0.26 against 0.0) but is under the proposal threshold 0.4 for both, so there is no axis proposal to differ. |
| N8 | today's code | Same text for two characters with the same domain; with `content` the authored words are the goal text and reach the prompt. |

### 7.3 Confirmed, and not foreseen in section 6

- Confirmed: an active seeded goal whose strength is under 0.4 is dormant after the first consolidation pass,
  and a level under 0.1 written to `priority` removes the line.
- Not foreseen: an affinity under 0.3 has no goal node at all. With the dormant band, 16 of the 24 grid points
  have a lower want that is absent or (in S1, S2) dormant after the first pass.
- Not foreseen: the seeder stamps its nodes with the wall clock, not the host's clock.
- Not foreseen: the cold-start seeder runs before the first tick writes the base profile, so it needs the
  descriptor registered with `EffectiveCognitiveDefaults` beforehand.

## 8. Census N7b: observables (added 2026-12-14, before the first run of the new method; nothing above was changed)

For protocol section 15.4. Written from reading code only. New test method
`MotiveReaderSafetyTest.n7b_axisOverTheThreshold_howManyRoads`; the old N7 method stays as it is.

### 8.1 How the axis is meant to get over the threshold

Read in `AffiliationDrive.evaluate` and `DriveComposer.compose`, not run: the raw affiliation level is the mean,
over the agent's tracked relationships, of `1 − (1 − absence)(1 − strain)`, where absence
`= 1 − exp(−(Δt / 24 h)²)` and Δt is the time since the last recorded exchange. The composed axis level is
`raw + tanh(mood + personality + appraisal terms)`, clamped to [0, 1]. The personality term is the one disposition
word (`socialOrient`). So the events that leave affiliation unmet are hours with no exchange after a relationship
exists. No threshold, disposition fixture, rate or config value is touched. The threshold is read from
`GoalProposalConfig` (host bean if present, else `defaults()`): 0.4.

Script, the same for both characters (agent `W`, partner `mara`), on both assembly paths:

| Tick | Event | Clock advance before the tick |
|---|---|---|
| 1, 2 | an exchange with `mara` (`FlowHost.step` with the partner: tick, then `recordInteraction`) | 2 h each |
| 3 to 8 | alone: `FlowHost.step` with observation `note: nobody about` and no partner, so no exchange is recorded | 6 h each |

At ticks 3 to 8 the time since the last exchange is 6, 12, 18, 24, 30, 36 h. Expected from reading (an
expectation, not a result): raw about 0.06, 0.22, 0.43, 0.63, 0.79, 0.89; the collaborative character over 0.4
from about tick 4, the independent one from about tick 7. If the axis does not get over the threshold for both,
that is reported with what it reached; nothing else is forced.

Host: `GoalCarrier.create(path, C0, S0, one agent with no declared affinity, MAPPER)` — the real cold-start
seeder, stage one's host `DriveGoalMapper` (`goal-a` for AFFILIATION at the axis level) — and the drive-goal
bridge wired as in stage one (`MotiveFixtures.withBridge`). The two hosts differ in one word:
`socialOrient` collaborative against independent (`MotiveReaderSafetyTest.words`).

### 8.2 What is read, per tick and character

| Name | Class and member |
|---|---|
| axis level | `core.drives().currentDrives(W, tenant).drives().get(AFFILIATION).intensity()` |
| over the threshold | axis level ≥ `proposalThreshold` |
| road a, proposal | every entry of `core.goals().currentProposals(W, tenant)` with axis AFFILIATION: goal name and `driveIntensity` (the harness's scripted model may also form a goal on that axis; every one is listed, not only `goal-a`) |
| road a, printed | the prompt goal lines tagged `drive: affiliation` (text and printed number) |
| road c, node | `priority` of W's goal node with `source-drive` = affiliation (written by the seeder from disposition) |
| road c, printed | the prompt goal line whose text is that node's name (text and printed number) |
| exact prompt goal lines | the raw lines of the `Your current goals:` block of `MotiveAccess.render` |
| goal nodes | `GoalCarrier.allGoals(W)`: count and each node's priority, urgency, status (shows whether the bridge wrote a node) |

### 8.3 Required observation

At every tick where the axis is over the threshold for **both** characters: exactly one of road a (proposal or
its printed line differs between the two hosts) and road c (node priority or its printed line differs) differs.
There must be at least one such tick. Ticks where one or neither is over the threshold are reported, not judged.
Expectation from 15.4, not asserted: fails, both roads differ and both print. After the first run the test
asserts what was seen, and a prediction that did not hold is marked `// PREDICTION N7b FAILED`.

### 8.4 After the run (added 2026-12-14, after 8.1 to 8.3; nothing above was changed)

- The first run of the new method ran with no expected value (it only printed); the test now asserts what that
  run showed. The script of 8.1 was not changed after it.
- The axis rose faster than the reading in 8.1 expected (the composed level also carries a mood term): the
  collaborative character was over 0.4 from tick 4, the independent one from tick 6, so ticks 6, 7 and 8 are judged.
- `MotiveReaderSafetyTest`'s N6 grid is now one test method per arm, each run in its own invocation: as one method
  it passed the 300 s fork limit on this date. Cells, summary lines and recorded lines are unchanged.

## 9. Road repairs: observables (added 2026-12-14, before the first run of the new class; nothing above was changed)

For protocol sections 17.4 to 17.6. Written from reading code only. New test class `MotiveRoadRepairTest`
(same package and gate as the others). One test-scope change outside it: `GoalCarrier.create` has a second form
that takes a further host-bean hook. No `src/main` file and no pom is changed.

### 9.1 The script

The census of section 8, unchanged for affiliation: agent `W`, partner `mara`, no declared affinity, the real
cold-start seeder, the drive-goal bridge wired as in section 8, both assembly paths, eight ticks
(`MotiveReaderSafetyTest.event7b`: two exchanges at +2 h, then six ticks alone at +6 h). The two characters
differ in one disposition word; every other word and every facet is the neutral fixture's.

### 9.2 How each repair is emulated

| Repair | What the test host does, and when |
|---|---|
| R0 | nothing: today's code. Host mapper `MotiveFixtures.MAPPER` (`goal-a` for AFFILIATION, `goal-b` for COMPETENCE), plus one line for the want under study where that is curiosity or autonomy (9.4) |
| Ra | before the core is built, the host registers a `DriveConfig` bean equal to `DriveConfig.defaults()` except `personalityModulationStrength` = 0.0 (`FlowBeans.withProductionDefaults` uses `putIfAbsent`, so the host bean is the one the production `DriveOrchestrator` is built with, on both paths). Read in code: the only reader of that value is `DriveComposer.personalityDelta`. Mapper as R0. Nothing is written to any node |
| Rc | after tick 1 has run (the seeder runs inside the first tick), the host writes `priority` = `0.5` to every goal node of `W` that has a `source-drive` property (`MindMapStore.updateNode`, as `GoalCarrier.step` writes a level). Written once. Where the seeder wrote no goal for a want (table value under 0.3), nothing is written and the result says so. Mapper as R0 |
| Ru | as Rc at tick 1; the mapper has no line for the want under study (it returns null for that axis; other lines as R0); after every tick, tick 1 included, the host writes that tick's composed axis level (`core.drives().currentDrives(W).drives().get(axis).intensity()`, `Double.toString`) to `priority` of the goal node whose `source-drive` is that want, if there is one |

Order within a tick: the host event and the tick; then the repair's writes; then everything in 9.3 is read.
Read in code, not run: the prompt's goal block is rendered from the goal orchestrator's state as of the tick
(`EmergentGoalPromptSection` reads `CognitiveGoalOrchestrator.currentState`), so a node write made after tick k
is expected to print at tick k+1. If so, under Rc the seeded line at tick 1 still prints the seeder's number
(the emulation writes after seeding; a real repair would seed the other number), and under Ru the seeded line
at tick k prints the axis level of tick k−1. Both are reported as seen, and not corrected for.

### 9.3 What is read, per tick and character (the names of 8.2, for the want under study)

| Name | Class and member |
|---|---|
| axis level | `core.drives().currentDrives(W, tenant).drives().get(axis).intensity()` |
| road a, proposal | every entry of `core.goals().currentProposals(W, tenant)` on that axis: name and `driveIntensity` |
| road a, printed ("axis line") | prompt goal lines tagged `drive: <axis>`: text and printed number |
| road c, node | `priority` of W's goal node with `source-drive` = the want, read after the repair's writes |
| road c, printed ("seeded line") | the untagged prompt goal line whose text is that node's name |
| lines for the want | count of axis lines plus the seeded line, per character |
| first proposal | the first tick with a proposal on that axis |

Per prediction:

| # | Read | Required (asserted as seen; a miss is marked `// PREDICTION Qn FAILED`) |
|---|---|---|
| Q1 | per tick: road a differs (proposal or axis line) / road c differs (node or seeded line), as in N7b | at no tick of 1 to 8 do both differ |
| Q2 | the axis lines and the seeded line of the two characters | at some tick of 1 to 8 a printed line differs |
| Q3 | for each road that differs at some tick of 3 to 8: that road's reading (proposal and printed line, or node and printed line) per character over ticks 3 to 8 | at least one road differs in ticks 3 to 8, and every road that does takes more than one value over ticks 3 to 8 for at least one character |
| Q4 | Q1 to Q3 for curiosity and autonomy (9.4). Under R0 first: some tick where road a and road c both differ | without such a tick under R0 the want is "not shown" and no repair is judged for it |
| Q5 | affiliation, FACTORY path (the corner), each character and repair: run to tick 5; `CognitiveWorld.capture()`; one new host restored from the JSON form (`WorldJson`), one new host restored from the snapshot object (a fork); parent, restored and fork get the events of ticks 6 to 8 | per tick, the three hosts' goal blocks (raw lines), axis level, proposals and seeded node priority are equal |

Q5 reuses N6's way of capturing and restoring (`CognitiveWorld.of(core).with("cbr").agents(W).clock`), not its
`seat` helper: that helper builds hosts with declared affinities and no hook for a repair. A branch given a
different event is not run here (N6 covers it for today's code).

### 9.4 Curiosity and autonomy (Q4): the events, from reading the axis sources

Words. Read in `DispositionAxis.signedPosition` (eidos-api): road a gives +1 to the high pole word and −1 to the
low pole word of an axis and 0 to every other word. The poles are bold / cautious for risk appetite and
autonomous / guided for autonomy. Road c's table reads bold / measured / conservative and autonomous /
semi-autonomous / directed. So with the pairs the protocol names, road a reads bold against conservative as
+1 against 0, and autonomous against directed as +1 against 0. Pairs run: curiosity bold / conservative;
autonomy autonomous / directed, and also autonomous / semi-autonomous (directed gives 0.2 in the table, under
the seeder's 0.3: no goal node).

Curiosity. `CuriosityDrive.evaluate`: the mean intensity of the five largest gaps `InformationGapDetector`
finds in the tenant's MindMap; a gap is `partial knowledge × salience`, salience `0.3 + 0.7·min(1, ln(1+edges)/ln 11)`.
Event: ticks 1 and 2 as section 8; before each tick alone (3 to 8) the host has W come on one new thing: a node
`find-k` in a `concept` subgraph `finds`, owned by W, with one open question (`open-questions` = `what`), joined
by an edge to every earlier find. Expected from reading (not a result): find nodes at 0.3, 0.50, 0.62, 0.70,
0.77, 0.82 raw; the level is the mean of the top five gaps, which may include seeded nodes. Mapper line for
CURIOSITY: `goal-c` at the axis level.

Autonomy. `AutonomyDrive.evaluate`: over the agent's mental models of others, `sum of confidence / (n + 4)` for
the n attributed intentions with confidence at or over 0.6. An intention enters through
`MentalModelOrchestrator.record(VerbalCue(…, INTENTION_DECLARATION))` at confidence 0.8 and halves every 4 h;
the model of a person is rebuilt only in a tick where that person is present. The harness's scripted model
answers the extraction prompt with no intentions, so an exchange through `FlowHost.step` attributes none.
Event: at every tick k (1 to 8, clock +2 h for 1 and 2, +6 h for 3 to 8) `mara` is present and states k plans:
the host advances the clock, records k declarations (`mara plans item-1` … `item-k`) through
`core.mentalModel().record`, and steps with the partner present. Expected raw: 0.8k/(k+4) = 0.16, 0.27, 0.34,
0.40, 0.44, 0.48, 0.51, 0.53. The character is not alone in ticks 3 to 8: this source cannot move while it is.
Q3 is read for autonomy as "changes over ticks 3 to 8". Mapper line for AUTONOMY: `goal-d` at the axis level.

If an axis does not get over the proposal threshold (0.4) for both characters, the level reached is reported
and Q4 is "not shown" for that want. Nothing else is forced.

### 9.5 Competence under R0 (reported, not judged)

Four hosts, FACTORY, two ticks each: rule following strict against flexible (risk appetite measured), and
risk appetite bold against measured (rule following principled). Read: the competence axis level and the
`priority` of the seeded competence goal.

### 9.6 After the run (added 2026-12-14, after 9.1 to 9.5; nothing above was changed)

- The first run of every method ran with no expected value (it only printed); each method now asserts the
  verdict line that run showed, the same on both paths. The events of 9.1 and 9.4 and the emulations of 9.2
  were not changed after a run.
- Two changes to what is printed and counted, made after the first run of `affiliation_R0` (a green run):
  the harness's scripted model forms its own goal tagged with the affiliation axis ("Find out where things
  stand with Sam.", proposal `mend-things-with-sam` at a fixed 0.8, printed 0.40, the same for both characters
  at every tick). It is listed in each tick line but is no longer counted in "lines for the want" or as the
  "first proposal"; both now count the host mapper's goal only. The first count had read 2/2, 3/2, 3/3 and
  "first proposal tick 1 / tick 1". And each tick line now also prints the terms of the level
  (`DriveOrchestrator.lastDriveEvaluations`: raw, mood, personality, appraisal, other). Neither changes a road
  or a verdict.
- The reading in 9.2 about print order was wrong for this harness. A node write made after tick k prints at
  tick k: the prompt section parses `priority` from the node object the goal orchestrator kept, and the
  in-memory store changes that object in place (`InMemoryMindMapStore.updateNode`). Whether the line is there
  at all is still decided inside the tick, from the node as it was then. So under Rc tick 1 already prints
  0.25 for both, and under Ru the seeded line prints the same tick's level, but appears or goes one tick late
  (independent: level 0.25 at tick 5, no line until tick 6; a line reading 0.00 at tick 1). A store that
  hands out copies would print a tick later; not run.
- Not foreseen: with the personality term at zero (Ra) the axis level still differs between the two
  characters, through the mood term. See protocol results for the numbers.
- Q5's corner: affiliation, FACTORY, both characters, each repair; 3 hosts per cell (parent, restored from
  JSON, fork from the snapshot object) over ticks 6 to 8.

## 10. Seeded drive goals after the removal: observables (added 2026-12-15, before the first run of the new class; nothing above was changed)

For protocol section 19 (candidates Sa and Sn, predictions V1 to V7). Written from reading code only. New test
class `MotiveSeededGoalPredictionsTest` (same package and gate as the others). Test-scope changes outside it:
`GoalCarrier.create` gets a third form that takes a `GenerationConfig`, and `GoalCarrier` gets a reader for the
appraisal concern lists it already records. No `src/main` file and no pom is changed.

### 10.1 The script and the two candidates

The census script of 9.1 and 9.4, unchanged: agent `W`, partner `mara`, 8 ticks, the events of
`MotiveRoadRepairTest.event` for the want under study, the host mapper of 9.2 (`goal-a` .. `goal-d` at the axis
level, for affiliation, competence and the want under study), the bridge of `MotiveFixtures.withBridge`. Four
word pairs (collaborative / independent; bold / conservative; autonomous / semi-autonomous; autonomous /
directed), both assembly paths. No repair is emulated: nothing is written to a goal node by the test.

- **Sa**: the shipped code as installed. The host's cold-start seeder is the real
  `CognitiveGraphColdStartSeeder` (which passes `GenerationConfig.defaults()`), as in every earlier stage.
- **Sn**: `CognitiveGraphColdStartSeeder` has no way to be given a config, so the test's `ColdStartSeeder`
  does what that class's `seed` does, read from its source: the same "already has an experience memory" check,
  the same `GenerationRequest`, the real `CognitiveGraphGenerator.generate`, the same `SeedResult` sum; the one
  difference is `GenerationConfig(0.15, 0.3, 24, true, false)`, that is `defaults()` with `generateDriveSeeds`
  false. Required of the emulation, asserted: under Sn `W` has no goal node with a `source-drive` property.

### 10.2 What is read, per tick and character

The names of 8.2 and 9.3 for the want under study (axis level and its terms, proposals, lines tagged with the
drive, raw goal block, `GoalCarrier.allGoals`), and:

| Name | Class and member |
|---|---|
| seeded drive goals | `W`'s goal nodes with a `source-drive` property; per drive: node name, every property except `agent-id`, and `confidence().value()` |
| seeded line | the prompt goal line whose text is the node's name and which has no drive tag: its printed number; per drive |
| concern list | the `activeConcerns` texts of each `SalienceContext` the recording salience strategy saw during the tick (`GoalCarrier`'s sink); the last call of the tick is judged, the number of calls is printed |
| lines per want | per drive: the host mapper's line (0 or 1) + the seeded line (0 or 1); other lines tagged with the drive (the scripted model's own goal) are printed and not counted, as 9.6 |

The seeded road at a tick, for one character: the four seeded nodes (name, properties, confidence value) and
the four seeded lines. Road a is as 8.2 (proposals and tagged lines of the want under study).

### 10.3 Observable per prediction

| Prediction | Candidate | Required observation |
|---|---|---|
| V1 | Sa | At every tick each character has exactly four seeded drive goals, one per drive (affiliation, autonomy, competence, curiosity), none with a `priority` property; and for every drive and tick the seeded line is printed for both or for neither, with the same number. The printed number is reported (19.2 expects 0.25 from the prompt's 0.5 rule; that is an expectation and is not asserted). |
| V2 | Sa | Q1 as 9.3 (no tick at which road a and the seeded road both differ), and stronger: at no tick does anything on the seeded road differ between the two characters, for any of the four drives. |
| V3 | Sa, Sn | Q2 as 9.3: at one tick at least the tagged lines of the want (or its seeded line) differ between the two characters. |
| V4 | Sa, Sn | Tick 1, last appraisal call: under Sa the concern list of each character contains each of the four seeded goal texts; under Sn it contains none of them. No appraisal call at tick 1 is a failure. The whole list is printed. |
| V5 | Sa | As T4 (`MotiveReaderPredictionsTest.t4…`): tick 1, read the four seeded goals (properties, confidence value); `GoalCarrier.pass()` (the real `GoalPrioritizationPhase`); equal. Tick 2, a second pass; equal. No `status` of `dormant` (no status at all is expected). Both characters of each pair, both paths. Control, reported and not judged: one seeded goal given status `active` by the test, then a pass, to show what the phase does to a goal it sees. |
| V6 | Sa | As Q5 (9.6): affiliation pair, FACTORY, both characters; ticks 1 to 5, capture; one host restored from JSON, one fork from the snapshot object; ticks 6 to 8 give equal goal block, axis level, proposals, seeded nodes and lines, and goal nodes on all three. A branch given a different event is not run. |
| V7 | Sa, Sn | Reported, no verdict: the seed log (`SeedResult`: memories, nodes) per character, the number of seeded drive goals and of goal nodes after tick 1, and lines per want per tick. |

A failed prediction stays failed: the methods assert that the verdict line carries no `FAILED`, with no
recorded expected string, so a red method is the report. Expected from reading and not asserted: under Sa the
seeded number never moves and both characters print it from tick 1; under Sn nothing is printed for a want
until its level is over the proposal threshold.

## 11. One line per want: observables (added 2026-12-15, before the first run of the new classes; nothing above was changed)

For protocol section 21 (candidate Kc as shipped in `EmergentGoalPromptSection`, criteria L1 to L10). Written
from reading code only. New gated class `MotiveOneLinePredictionsTest` (same package and gate as the others) and
a small ungated class `flow/OneLinePerWantFlowTest`. No `src/main` file, no pom and no existing test file is
changed before the first run. The older gated classes are run afterwards, unchanged (11.5).

### 11.1 The script

The census script of 9.1, 9.4 and 10.1, unchanged: agent `W`, partner `mara`, 8 ticks, the events of
`MotiveRoadRepairTest.event` for the want under study, the host mapper of 9.2 (`goal-a` .. `goal-d` at the axis
level, for affiliation, competence and the want under study), the bridge, the shipped seeder (Sa), opened with
`MotiveSeededGoalPredictionsTest.open(want, word, SA, path)`. Four word pairs, both assembly paths. Nothing is
written to a goal node by the test.

### 11.2 What is read, per tick and character, for each of the four drives

| Name | Class and member |
|---|---|
| level | `core.drives().currentDrives(W).drives().get(axis).intensity()` after the tick; printed to 4 places. `core.goals().driveLevel(W, axis)` (what the section reads) is printed next to it when it differs |
| drive weight | `CognitiveGoalConfig.driveWeight()` of the host's bean if it has one, else of `CognitiveGoalConfig.defaults()`; printed once per host |
| expected number | `String.format("%.2f", level × drive weight)`, parsed as a number |
| goal lines | `GoalCarrier.promptGoals(W)` (text, number, drive tag), and the raw goal block |
| seeded line | a goal line whose text is the seeder's phrase for the drive (`DRIVE_TEXT`), with or without a tag; its number and its tag are printed |
| mapper line | a goal line tagged with the drive whose text is the host mapper's goal name for the drive |
| other tagged lines | any other line tagged with the drive (the scripted model's own goal "Find out where things stand with Sam.", a registered goal); printed |
| the want's line | the seeded line and the mapper line of the drive: the count of 10.2 ("lines per want"), so that section 20's 1 then 2 can be compared. The count of every line tagged with the drive ("all tagged") is printed beside it |
| proposals | `core.goals().currentProposals(W)`: goal name, axis, intensity to 4 places; `registeredGoals(W)` |
| concern list | as 10.2 |

### 11.3 Observable per criterion

| Criterion | Required observation |
|---|---|
| L1 | At every tick, for both characters and each of the four drives, the want's line count (seeded + mapper) is exactly 1. Every cell that is not 1 is listed. "All tagged" is reported beside it and is not the judged count. |
| L2 | At every tick, for each drive, the number printed on the want's line equals the expected number (level × drive weight to two places, the level read after the same tick). A cell with no line is listed as "no line" and counts against L2. Reported with it: ticks at which the two characters' levels differ and whether the printed numbers differ there (two places can hide a small difference; that is reported, not a failure). |
| L3 | For each drive and each pair of consecutive ticks at which the level rose: the number on the want's line did not fall. A tick with no line on either side is listed and not judged. |
| L4 | At every tick at which `currentProposals` holds the mapper's goal for a drive: a line with the mapper's goal name tagged with that drive is printed, and the seeded phrase of that drive is not. |
| L5 | First tick at which `currentProposals` holds the mapper's goal for the want under study, per character, against section 20: affiliation 4 / 6, curiosity 3 / 4, autonomy semi 1 / 4, autonomy directed 1 / 3. Intensities: section 20 recorded printed numbers for affiliation (0.28, 0.39, 0.48, 0.50, 0.50 from tick 4 / 0.22, 0.29, 0.33 from tick 6) and for autonomy autonomous / directed (0.21, 0.27, 0.31, 0.34, 0.36, 0.38, 0.39, 0.40 / 0.22, 0.25, 0.27, 0.29, 0.30, 0.31 from tick 3); `intensity × drive weight` to two places is compared with these. Section 20 gives no intensity for curiosity or for semi-autonomous: for those the ticks are judged and the intensities are printed only. No section 20 run output to four places was found on disk (the surefire files of the earlier runs hold no test output). |
| L6 | As V4 (10.3): tick 1, last appraisal call, the concern list of each character contains each of the four seeded goal texts. The list is printed. |
| L7 | Every cell (character, tick, drive) whose level prints 0.0000: the want's line is there and prints 0.00. The independent character's affiliation at ticks 1 to 3 is the cell section 21 names; its line (or its absence, and what is tagged with affiliation instead) is printed. If a pair has no such cell, L7 is "not shown" for it. |
| L8 | Affiliation pair, FACTORY, both characters, as V6: ticks 1 to 5, capture; one host restored from JSON, one fork from the snapshot object; ticks 6 to 8: raw goal block, the four levels, proposals and goal nodes equal on all three. |
| L9 | `MotiveReaderSafetyTest#n6_saveRestoreForkIsolationAim_S0`, `_S1`, `_S2`, unchanged, one invocation each. |
| L10 | (a) In every census run: wherever the scripted model's goal line is printed it reads "Find out where things stand with Sam.", 0.40, tagged affiliation. (b) A host as 11.1 (affiliation, collaborative, both paths) whose agent declares two affinities (`alpha` 0.8, `bravo` 0.6): at every tick each printed affinity line ("Explore and grow in …") has no drive tag and its number is `priority × (1 − drive weight)` to two places, `priority` read from the goal node (0.5 if the node has none): the formula of `fromCognitive`, which the change does not touch. If no affinity line is printed at any tick, L10 (b) is "not shown". (c) Reported, no verdict: the same host with a goal registered by the host (`aim-g`, autonomy, 0.6, as N6): its line, and what the autonomy want prints beside it. |

Printed per tick for the want under study and both characters: level, the want's line (text and number, or
"no line"), and the line count of each of the four wants. Also reported, no verdict: whether the goal block is
in descending order of number, any "reminded N times" or emotion label on a seeded line (raw block), and lines
that come and go across ticks.

Expected from reading, written before the run and not asserted: the scripted model's goal is a proposal on the
affiliation axis from tick 1 (9.6), and the section hides a seeded line whenever any proposal of its axis is
printed, not only the mapper's. If so, affiliation has no seeded line at any tick and no line of its own until
the mapper proposes (tick 4 / tick 6), in all four pairs; L1, L2 and L7 would then fail for affiliation. A
registered goal on an axis (11.3 L10 c) would do the same to that axis.

A failed criterion stays failed: each census method asserts that its verdict line carries no `FAILED`, with no
recorded expected string. No fixture, rate, threshold or expected value is changed after a run.

### 11.4 The ungated flow test

`OneLinePerWantFlowTest`: one character (autonomy word `directed`), the autonomy events of 9.4, a host mapper
for autonomy only, one declared affinity. Up to 6 ticks. Asserted: (a) at every tick exactly one line is the
seeded autonomy phrase or the mapper's autonomy goal; (b) while `currentProposals` holds no autonomy proposal the
line is the seeded phrase, tagged autonomy, number = level × drive weight (level read from the host); (c) once
it holds one, the line is the mapper's and the seeded phrase is absent; both phases must be seen; (d) the
affinity goal's line has no drive tag and prints priority × (1 − drive weight), and is seen at least once. If
the affinity line is not printed in this script, (d) is asserted on whatever non-drive goal line is printed and
that is reported.

### 11.5 The older gated classes

Run once each after the new class, unchanged. A method that fails only because it recorded the fixed 0.25
seeded line, or two lines for a want, is marked `@Disabled` with the protocol section that keeps its result and
listed; a method that fails for another reason is left failing and reported.

## 12. Real-model probe of needs and goals (protocol section 26): pre-checks (added 2026-12-15, before any harness code and before any model call)

Two checks that could cancel a stage were made by reading shipped code. Nothing was run.

### 12.1 Stage C can run: the goal-forming call is shown the levels

`LlmDeductiveGoalFormationStrategy` builds its user message with a `Drives:` block, one line per axis in key
order: name, intensity to two decimals, and the axis's trigger text. It also carries disposition words,
beliefs, recent memories, mood and the existing goals. So the condition of 26.4 is met. The trigger text
moves with the state too (for affiliation it names the longest time without contact), so Stage C cannot
separate the number from the words beside it; it reads the state as a whole, like Stage A's natural arm.

### 12.2 Stage B can run, with a condition on the clock

`AffiliationDrive#evaluate`: per relationship the unmet share is `1 − (1 − absence)(1 − strain)`, absence
`= 1 − exp(−(Δt / staleDuration)²)` with Δt the time since the last exchange and `staleDuration` a day by
default. Just after an exchange absence is 0; six hours later 0.06; twelve hours 0.22; a day 0.63. So:

- a take-up (an exchange recorded) puts the level near 0 at the next tick;
- a refusal raises it only as the clock moves, slowly at first.

Fixed here, before the dry run: Stage B opens with W a day without contact, and the clock moves 6 h per
turn. The dry run must print, per turn and for both a take-up and a refusal, the level and the number on
the affiliation line; 26.3's condition (falls after a take-up, rises after refusals) is judged on those
printed numbers, not on this reading.
