# Closing the gaps: status after the wiring and calibration pass

Date: 2026-11-28. Branch `claude/magical-sagan-5e2uum`. Companion to `REVIEW.md` in this folder.

The pass took every finding in `REVIEW.md` that lives in neocortex and either fixed it, showed it was wrong, or recorded why it is still open. Hosts (agency, wacky-manor) were not touched.

Test counts after the pass, each module run on its own, offline:

| Module | Tests |
|---|---|
| cognition | 1,486 |
| mindmap-intelligence | 794 |
| memory-api | 759 |
| cognitive-index | 604 |
| mindmap-api | 234 |
| caps-engine | 149 |
| cognitive-runtime | 136 |
| mindmap-sqlite / mindmap-inmem | 95 / 94 |
| memory-seeding | 91 |
| mindmap-core | 71 |
| memory-sqlite / memory-inmem | 77 / 72 |
| entity-token / entity-token-cdi | 76 / 42 |
| caps-testing | 75 |
| memory | 52 |
| caps-situation-cbr | 21 |

Not run: `memory-jpa` (needs Postgres), anything under Quarkus, any LLM-in-the-loop test.

---

## 1. Status of each finding

**Fixed** means there is a test that pins the behaviour. Where a test was not seen failing before the fix, section 4 says so.

### 1.1 Errors introduced by the earlier fix round (N)

| # | Finding | Status |
|---|---|---|
| N1 | ADMIRATION fires on nearly everything | Fixed. Needs a clearly positive outcome and, when the appraisal supplies it, another person's agency. |
| N2 | Loose conditions on DISAPPOINTMENT, PRIDE, RELIEF | Fixed. Pride needs self-agency; relief, fears-confirmed, satisfaction and disappointment are settled from the previous appraisal's fear or hope. |
| N3 | CAPS threat sensitivity inverted | Fixed. |
| N4 | Fear threshold: Risk Taking sign | Fixed, then superseded by the re-derivation in O5. |
| N5 | Search-budget midpoint signs | Fixed. |
| N6 | Situational pull snaps to target | Fixed. Rate is per pull interval (default one minute). |
| N7 | Memory hygiene erases unremarkable memories | Fixed. Importance slows forgetting; forgotten memories are superseded, not erased. |
| N8 | Goal merge throws on repeated words | Fixed, and no longer merges goals that differ in their object. |
| N9 | Monotonic ids on an existing database | Partly. `SpringMemoryStore` uses monotonic ids. Existing databases with UUID cursors are not migrated. |
| N10 | CBR classification cache never hits | Fixed. |
| N11 | Dissonance pushes mood every tick | Fixed. Standing bias, replaced not added, cleared on resolution. |
| N12 | Failing test on main | Fixed. |

### 1.2 Fixes that were in the code but not reached (U)

| # | Finding | Status |
|---|---|---|
| U1 | Regulation collaborators dropped by the core | Fixed. One assembly method; coping loop constructed; history persisted; CAPS engine passed by builder and factory. |
| U2 | Per-agent state is a copy-through | Fixed. One immutable view per agent. |
| U3 | Readers use no-agent accessors | Fixed for curiosity gaps and channels, temporal focus and reflections. |
| U4 | Sub-thought extractor has no trie | Fixed, with a fallback built from node names. |
| U5 | Goal signals repeat every pass | Fixed. |
| U6 | Curiosity section and budget never wired | Fixed. The curiosity drive is a bean and the default drive orchestrator uses that instance. |
| U7 | Flags on with nothing behind them | Fixed for coping, dissonance, belief revision, temporal focus and reflection. Inner life is host-driven by design (it returns speech for the host to deliver) and the manifest says so. |
| U8 | No production caller for eviction, snapshots, mood persister | Fixed in the factory. The tenant registrar still has no caller. |
| U9 | Stale appraisal consumed on idle ticks | Fixed for regulation and theory of mind. The appraisal prompt section still shows the last appraisal, deliberately. |
| U10 | Harness runs a different composition | Fixed. |

### 1.3 Original findings (O)

| # | Finding | Status |
|---|---|---|
| O1 | CAPS learning inverts threat pathways | Fixed. Per-target delta rule. |
| O2 | Regulation persists CAPS state unsafely | Fixed. Compare-and-set saves; regulation and coping learn through the atomic update. |
| O3 | No competition in CAPS | Fixed. Competition groups; conflict raises the inhibition system. |
| O4 | Strength includes the resting constant; no top-k | Fixed. Strength is activation above rest; consolidation ranks the top five and prompts honour it. |
| O5 | Fear threshold dominated by a Jungian term | Fixed. All five appraisal weights re-derived, range [0.5, 1.5], neutral profile gives 1.0. |
| O6 | Confidence halves every 30 days regardless | Fixed. Decay depends on use and origin. |
| O7 | Graduation stalls, self-corroborates, stores raw text | Fixed. |
| O8 | `scan` order and principal filter | Fixed for in-memory and SQLite; JPA changed but not run. |
| O9 | Curiosity channels constant | Fixed. |
| O10 | Theory of mind uses the agent's own appraisal for every subject | Fixed. Only the interaction partner, only on new evidence, never over an observed reading. |
| O11 | Hostile exchange counted as neutral | Fixed. |
| O12 | Mood fed twice per event | Fixed. |
| O13 | Derived fields with no consumer | Fixed for temporal-focus weights, habituation rate, CBR decay horizon, curiosity category weights, extraction bias and inference style. Expression styles and habituation domain modulation still have none; see section 3. |
| O14 | Vocabulary gaps | Fixed. One vocabulary serves the derivation engine and CAPS, with a contract test on each side. |

---

## 2. Gaps found during the pass that were not in the review

| Gap | What was wrong | Status |
|---|---|---|
| Coping switched regulation off | With coping enabled, an emotion at or below 0.6 got no regulation at all; coping only acts between 0.6 and 0.75 | Fixed |
| Regulation never moved mood | Only the coping path recorded the mood shift | Fixed |
| Problem-focused coping was invisible | Its re-interpretation never reached the prompt or mood | Fixed |
| Regulation cascade fed constants | Target distress, power balance and trajectory were always zero; the situation was not an input | Fixed |
| Habituation was a counter | Counted per stimulus; nothing read the count | Fixed, with spontaneous recovery |
| Appraisal needed a drive profile | Returned silently when drives had not ticked yet | Fixed |
| Goal-emotion bias never cleared | Stayed after the goals that caused it were gone | Fixed |
| Dissonance coping threshold unused | No consumer | Fixed: strong tensions raise attention once |
| Consolidation never superseded its sources | `supersede` called with tenant and reason swapped; every pass re-merged the same memories | Fixed |
| No default orchestrators | The factory could not build a full pipeline without a host producing each orchestrator | Fixed |
| Eviction crashed without drives | Null dereference in a factory-built core | Fixed |
| Search budget registered twice | Two participants and two prompt sections after a second configure call | Fixed |
| Mood history never recorded | Affect correlation and the gut-feeling fallback read history nobody wrote | Fixed in the factory |
| Recurring-thought thresholds | Tuned against three symptoms stuck at maximum; flat average treated unmeasured symptoms as zero | Fixed: recurrence is necessary, severity scales it |
| Strategy evidence | Limit applied before the agent filter; store order | Fixed |
| Dead CAPS nodes | Six nodes that could never activate or fed nothing, including `escape_assessment` which feeds flight and freeze | Fixed, with a topology integrity test |
| Goal SPIs are no-ops | Recognizer and decomposer had only no-op implementations, so no goal was ever recognised or expanded | Fixed with model-backed implementations. The lifecycle provider syncs from an external goal owner and stays a no-op. |
| Graduation threshold | An observation with no confidence scored 0.5 against a 0.5 threshold and could not graduate | Fixed |
| Decay outside CDI | The plain decorator applied no use-dependent decay | Fixed |

---

## 3. Still open

| Item | Why it is open |
|---|---|
| Memory hygiene has no production constructor | Nothing in neocortex or agency builds `MemoryHygieneOrchestratorImpl`. It governs CBR records in a domain and case types nobody has chosen; wiring it to the cognitive memories would evict user profiles. Needs a decision on what it should govern. |
| Tenant registrar | No bean implements it and nothing sets it. |
| Expression styles | Derived, never read. Their keys are character-drive categories; the lookup that used CAPS categories was removed. They may be behaviour instructions, so they are being reviewed before any wiring. |
| Habituation domain modulation | Derived, never read. An observation carries no domain to modulate by. |
| Things that build over time | Irritation, patience, repetition and tangents had no mechanism; habituation was the only response to repetition. In progress, see `2026-11-28-temporal-dynamics-rationale.md` when it lands. |
| Hidden-role inference | No belief over who others are, updated across rounds. In progress, see `2026-11-28-hidden-role-inference-rationale.md` when it lands. |
| Appraisal has no reward weight | `AppraisalWeights` has no joy or approach field, so Anhedonia reaches appraisal only through the mood baseline. |
| Mood fallback echo | With no model, each interaction replays half the previous mood delta. Bounded, but it is a signal with no event behind it. |
| Theory of mind evidence | The tick's inference is the agent's impression from its own appraisal of an exchange. Real evidence about another person comes only through the observation builder, which the host must call. For Traitors this is the gap that matters most. |
| Regulation effectiveness | Self-reported by the model that chose the strategy. |
| Agency fields in appraisal | `self-agency` and `other-agency` are requested from the model and used when present. Their effect has not been measured. |
| N9 migration | Existing databases with UUID cursors. |
| Quarkus container | The default orchestrator producers and the entity-token discovery change are not verified in a running container. |

---

## 4. What was not seen failing first

Most fixes have a test written before the change and seen to fail. These do not:

- Two-agent isolation: written with the fix; not run against the old shared-field code.
- Direction table and vocabulary contract in `cognitive-index`: the old code threw before reaching their assertions.
- The consolidation, decay, graduation, scan and curiosity tests: written with their fixes.
- Search-budget single-section test: its assertion is loose.
- Default orchestrator composition and factory tests: new paths with no earlier behaviour to fail against, apart from the eviction crash the factory test found.

---

## 5. Values that are design choices, not published constants

Each is documented at its definition.

- **CAPS:** inhibition 0.4, BAS/FFFS inhibition 0.3, conflict gain 2.0, distortion gate width 0.7, accessibility gain (1 + r), learning saturation 0.95, weight bound ±2.
- **Regulation:** cascade threshold 0.3 and margin 0.10; coping window 0.6 to 0.75 (pre-existing).
- **Appraisal:** all axis coefficients; facet coefficients and their order (no effect sizes are cited for them; see 2026-11-29-citation-audit.md); prospect thresholds 0.2.
- **Habituation:** recovery half-life 30 minutes; the rule that a maximal response does not habituate.
- **Mood:** standing biases are summed and clamped to the PAD cube.
- **Memory:** importance protection 0.9; evidence horizon of three half-lives.
- **Situational personality:** pull interval one minute.
- **Decay:** origin factors 4 / 1 / 0.5 / 1; half-life scaled by 1 + ln(1 + storage strength).
- **Curiosity:** dominance ratio 2.0; salience floor 0.3.
- **Recurring thought:** a recurring but untroubling thought is capped at 0.5.
- **Prompt selection:** top five attractors.

These are the constants the evaluation programme in `REVIEW.md` section 6 should treat as free parameters. None has been tuned against behaviour.

---

## 6. What a host must do to benefit

- **Pass an observation and a target to `tick`.** Appraisal, habituation, prospect emotions, theory of mind and regulation all act only on a tick that carries one.
- **Use `promptSections(agentId, tenantId)`,** not the no-argument form, when more than one agent shares a core.
- **Call the observation builder's `observeCharacterState`** when an agent sees another agent act. That is the only source of observed evidence for theory of mind and for the regulation cascade's reading of others.
- **Inject the `CuriosityDrive` bean** into a host-built drive orchestrator, or drop the host's own producers and use the defaults. agency builds its own curiosity drive inline, so the bean the prompt section reads would never be evaluated.
- **Biography seeding no longer trains CAPS.** Agents start from disposition-only weights.
- **Old vocabulary still canonicalises** (`autonomy: low/high`, `cooperative`, `calculated`, `cautious`); unknown terms are logged.
- **Stale CAPS saves throw.** Use `updateAndSave`.
- **Dissonance and belief revision now run by default** when a session pipeline exists. Turn them off with `casehub.cognition.dissonance.enabled=false` and `casehub.cognition.belief-revision.enabled=false`.
