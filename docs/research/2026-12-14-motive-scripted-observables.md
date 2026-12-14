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
