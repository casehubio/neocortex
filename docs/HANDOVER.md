# Handover: cognitive pipeline work (issue #1255)

> For the needs-and-goals work, `docs/research/STATUS.md` is the current state and is newer than this file.
Written at the end of a long session, for a new session that continues the work. Read this first, then the
documents it points to. Section 9 ("State at handover") is filled in last and says exactly what was and
was not verified.

## 1. What the work is for

The owner is building emergent characters for a hidden-role game in the format of "The Traitors" (a few
Traitors among many Faithful; accusations and banishment votes by day, murders by night). It needs
incremental runs, save state and what-ifs. The goal for the `cognition` pipeline is real emergent cognitive
behaviour: character that comes from memories, emotions and personality facets, with no briefing or
scripting.

One concern drives much of the work, in the owner's words: "A key LLM characteristic, we need to work
against, is it's ok to repeat, has endless patience." Characters must not have endless patience, and must
stay distinguishable by personality over time.

## 2. Rules the owner has set (these are standing instructions)

- **Evidence, literature and first principles.** "Every issue must be based on empirical evidence and
  literature, with first principles." Do not ask the owner to choose between designs by taste; settle it by
  confirmed literature plus a controlled experiment, then report. Never tune a number until a test passes.
- **No hallucinated citations.** A citation audit found fabricated and misattributed sources in this
  codebase. Cite only a source you confirm by search in the session, or one that
  `docs/research/2026-11-29-citation-audit.md` records as confirmed. Say whether you saw an abstract or the
  full text. Publisher sites, Crossref and PubMed are blocked in this environment; only web search works.
- **Label every rule and constant** in Javadoc and in the rationale documents as "published model",
  "published finding (direction only)" or "design choice". Most numbers are design choices; say so.
  **Note added 2026-12-13:** superseded by the provenance rule in `CLAUDE.md` ("Provenance of Cognitive Rules and
  Constants"): seven labels (`published model`, `published finding`, `first principles`, `own experiment`,
  `contested`, `unsourced`, `engineering choice`), in the code and in `docs/research/provenance-register.yaml`.
  An `unsourced` or `contested` term is kept and labelled, not deleted. The second citation audit is
  `docs/research/2026-12-12-citation-audit-2.md`; the 2026-12-13 notes record full-text reading through a browser.
- **Two kinds of character, never mixed.** *Emergent*: no briefing; character from memories, emotions and
  facets. *Briefed*: a brief plus echo supplies the character, the cognitive models still drive goals,
  motivation and learning, and emergent emotion is left out for its cost. Module `cognition` is the emergent
  stream; `cognitive-runtime` is the briefed stream.
- **Prompt text in the emergent stream describes; it never instructs.** Guards: `PromptFramingTest`,
  `PromptCitationTest` (no citations in prompt text), `EmergentCharacterGuardTest`, and `EmergentLint`
  (run at FAIL in this repository's tests). Task prompts to sub-models may instruct the sub-model about its
  task but may not brief or script the character.
- **Each trait acts once per process.** Before adding a personality term, check the process × facet matrix
  in `docs/research/2026-11-28-temporal-dynamics-rationale.md` §9a. New personality terms are derived in
  `CognitiveDerivationEngine` in the form `1 + Σ coefficient × (facet − 0.5)`, clamped to [0.5, 1.5], with a
  neutral profile exactly 1.0 and bit-identical to before.
- **Nothing is "validated".** Scripted models are scripts; real-model runs so far are one small model,
  short arcs, few trials. Give exact n. Write predictions to a file before a real-model run.
- **Avatar and speech are out of scope.** Do not develop features in agency's speech or avatar modules.
  A compile fix there is acceptable if a build reports one.
- **Git discussion costs the owner tokens.** Keep it minimal; give commands for them to run.
- The owner codes mainly in Java. Use they/them for anyone whose pronouns are not stated.

## 3. Repositories, branches and how work reaches upstream

- Work happens on branch `claude/magical-sagan-5e2uum` of `mdproctor/neocortex` (the fork). Upstream is
  `casehubio/neocortex`. This environment cannot push to upstream; the owner syncs by hand:
  ```
  git fetch https://github.com/mdproctor/neocortex claude/magical-sagan-5e2uum
  git push https://github.com/casehubio/neocortex FETCH_HEAD:main
  ```
  Give them a commit hash instead of the branch name when the branch tip holds unverified checkpoints.
- `casehubio/agency` and `casehubio/examples` are attached with push, same branch name. `casehubio/eidos`,
  `parent`, `platform` are attached and unchanged.
- Commits end with `Refs #1255` (in other repositories `Refs casehubio/neocortex#1255`) and the session's
  attribution trailers. No model names in commits. No pull request unless asked.
- **Commit regularly.** The owner's instruction: "should commit regular, can always squash. to avoid losing
  work." Use `wip:` checkpoint commits while agents edit, then squash into a verified commit
  (`git reset --soft <last verified>`, commit, `git push --force-with-lease`). A stop hook also asks for
  uncommitted work to be pushed.
- Linear history. Never push to `main` from here.

## 4. Building and testing here

- Java 21 only (no Java 22, so agency's `speech-ws` / `avatar-yaml` and connectors `voice-sherpa` cannot be
  compiled here). Maven, offline by default.
- One module at a time; modules resolve each other from `~/.m2`, so install an upstream module before
  testing its dependents:
  ```
  cd /home/user/neocortex
  mvn -o -q --batch-mode install -pl <module> -Dsurefire.rerunFailingTestsCount=0
  mvn -o -q --batch-mode test    -pl <module> -Dsurefire.rerunFailingTestsCount=0
  ```
  Never `-am` / `-amd` while another agent is building. Never two Maven runs on one module.
- Going online: Maven does not use the session proxy by itself. `~/.m2/settings.xml` holds a proxy entry;
  its port must match `$HTTPS_PROXY` (it changes between sessions — fix it with
  `P=$(echo "$HTTPS_PROXY" | sed -E 's/.*:([0-9]+).*/\1/'); sed -i -E "s#<port>[0-9]+</port>#<port>$P</port>#" ~/.m2/settings.xml`).
  Then `mvn --batch-mode -q -nsu ... -Denforcer.skip=true`. A fresh container will have an empty `~/.m2`:
  the other casehub repositories (platform, engine, qhorus, work, ledger, connectors, eidos, agency) were
  built from source with tests skipped and installed; expect to repeat that.
- The parent POM kills a test JVM after 300 seconds. Real-model tests are split into short methods and rely
  on a disk cache.
- Verification pattern used all session: an agent implements and reports; the main session then installs
  the changed modules and re-runs them plus dependents and agency's `agency` module itself before squashing.
  Typical dependents to re-run after a `cognition` change: `cognition-longitudinal`, `cognitive-runtime`,
  `caps-llm-classifier`, `memory-seeding`, and `/home/user/agency` module `agency`.
- Subagents: disjoint modules per agent, no git writes by agents, "tests only, no install" for any agent
  running beside one that installs.

## 5. A real model is callable

`claude -p "<prompt>" --model haiku` works from the container (uses the owner's usage; about $0.0005 per
appraisal call). The harness is in
`cognition-longitudinal/src/test/java/.../longitudinal/realmodel/` (`RealModel`, `Hybrid`, `PromptFilter`,
`RealModelSupport`); tests are skipped without `-Drealmodel=true`. Recorded replies, predictions and
results of every run are kept under `cognition-longitudinal/realmodel-runs/<date>/`, so earlier runs can
be re-read without new calls. Keep budgets explicit (runs so far: 140–590 calls each).

## 6. Where things are documented

Read in this order:

| Document | What it holds |
|---|---|
| `docs/research/2026-11-28-cognitive-model-rationale.md` | Every rule of the pipeline with its basis and label. §1 character kinds and prompt framing; §2 appraisal (2.8 reaction size, 2.9–2.12 real-model fixes); §3 mood; §4 personality network; §5 regulation; §9 memory and storage; §10.4–10.5 trust, acquaintance, familiarity |
| `docs/research/2026-11-28-temporal-dynamics-rationale.md` | Interaction dynamics: habituation, sensitisation, irritation, patience. §9a is the process × facet matrix |
| `docs/research/2026-11-28-longitudinal-audit.md` | The long-run audit and one "Since this audit" section per fix, with before/after numbers and the list of disabled findings |
| `docs/research/2026-11-29-real-model-first-run.md` | First run against a real model, the fixes that followed, prediction against outcome |
| `docs/research/2026-11-29-where-personality-and-relationship-act.md` | Evidence on where personality and relationship history should act, with the wording follow-up |
| `docs/research/2026-11-29-citation-audit.md` | What was checked, removed, corrected; what is still unchecked (about 545 author–year strings) |
| `docs/research/2026-11-29-design-personality-dynamics.md` | Unimplemented design: personality in recovery speed, action tendencies, anticipation |
| `docs/research/2026-11-28-hidden-role-inference-rationale.md`, `2026-12-01-social-inference-evidence.md` | Hidden-role inference: inventory of likelihoods with labels, evidence, fitting plan, unrepresented game events |
| `docs/research/2026-12-12-citation-audit-2.md` | Second citation audit: what was actually seen for each cited source |
| `docs/research/provenance-register.yaml` | One entry per personality derivation term and other labelled constants: label, sources, what was seen. Checked against the code by `ProvenanceRegisterTest` (cognitive-index) |
| `docs/research/2026-12-13-habituation-experiment-protocol.md`, `2026-12-13-habituation-and-personality.md` | The habituation law: benchmark findings, candidates, predictions, results; what is published on habituation and personality |
| `docs/research/2026-12-13-personality-terms-evidence-1.md`, `-2.md`, `2026-12-13-traits-as-process-parameters.md`, `2026-12-13-decision-literature.md`, `2026-12-13-suppression-and-felt-emotion.md` | Evidence and labels for the personality derivation terms; how a trait finding becomes a process parameter |
| `docs/research/2026-12-13-agent-isolation-audit.md` | Where one character's private content could reach another in a shared tenant (the audit behind the isolation fixes) |
| `docs/research/2026-12-13-where-character-motives-come-from.md`, `2026-12-13-motive-system-protocol.md` | Lasting motives for an emergent character: not built; measure, benchmarks, candidates and decision rules fixed before anything is built |
| `docs/guides/simulation-harness-foundations.md` | Orientation for whoever designs the multi-agent test harness |
| `docs/guides/consumer-guide.md` | Host-facing: time, saving/restoring/forking a world, two kinds of character and the lint |
| `/home/user/examples/wacky-manor/docs/EMERGENT-PROFILE-PLAN.md` | Plan for a genuinely emergent wacky-manor profile; seven decisions for the owner |

## 7. What the session built (all in upstream or on the branch)

- **One clock, save points, exact replay.** `CognitionCore.snapshot/restore` per agent; `CognitiveWorld`
  captures every agent plus the in-memory stores into a `WorldSnapshot`; with a `SimulatedClock` and
  `IdSource.sequence` two runs are byte-identical, stop/resume equals an uninterrupted run, forks are
  independent. Durable backends (SQLite, JPA, Qdrant) are not captured and do not take the simulated clock.
- **Storage bounded by kind.** State records supersede per identity; graduated knowledge strengthens one
  node per proposition; evidence is retired past its readers' windows; memories can be superseded and
  reinstated (`CaseMemoryStore` supersession; not Mem0 or Graphiti).
- **Trust, acquaintance, familiarity** as three values; relationship stage reads min(familiarity, trust).
- **Reaction size by personality** (`ReactivityGain`), ramps across emotion-mapper thresholds, fear only
  for what is still to come, the mood bridge pooling split emotions, reproducible sub-model prompts.
- **Interaction dynamics** (flag `interactionDynamics`): standing irritation is felt as anger; each state
  acts once so personality reaches what is felt under sustained provocation.
- **Emergent / briefed separation** with `CharacterSource` and `EmergentLint`.
- **Hidden-role inference** (`social-inference`): exact joint, likelihoods bounded by lie-detection
  accuracy, resolved role claims as hard evidence, a hook for fitted likelihoods.
- **Audits:** a long-run audit module (`cognition-longitudinal`, scenarios S01–S14, S05b, S07b, S10b),
  a citation audit, and the first real-model runs.

## 8. Open threads, most consequential first

1. **Where to prove emergence: Traitors, not wacky-manor (agreed with the owner at handover).** Wacky-manor is briefed at the host level on 10 of its 18 text paths, its plot,
   ids and narrator carry Wacky Races / Penelope Pitstop priors even in the renamed profile, only 5 of 17
   characters exist under neutral names, and its drive-expression rubric rewards being told what to feel.
   An emergent profile there means replacing the host's prompt path, descriptors, templates and plot —
   close to a new host. It is left compiling and explicitly BRIEFED, as the briefed demo. The emergence
   work should go to a clean Traitors host built on what exists: `CognitivePipelineBuilder` with
   `CharacterSource.EMERGENT` and the lint at FAIL, `social-inference` (hidden roles, shields, votes,
   murders), `interactionDynamics`, `anticipation` (dated banishments), `CognitiveWorld` save points for
   incremental runs and what-ifs, and the multi-agent harness (thread 6). The smallest emergence experiment
   from the wacky-manor plan (blind matching of excerpts to facet profiles; chance 20%, 35% rejects it)
   transfers unchanged. Reuse from wacky-manor only its wiring patterns (`ManorCognitivePipelineBuilder`,
   `ManorBiographyImporter`). **The owner intends to "finish" wacky-manor as a fun demo (narrator and all), not as the
   vehicle for empirical testing.** Finishing it means making the briefed demo healthy, nothing more:
   (a) fix its ten failing fast tests (five prompt-section expectations and one derivation test not yet
   investigated; two from appraisal/regulation not being switchable off; two from the ambiguous producer —
   the last four are neocortex-side); (b) wire the full PID-5 profile from
   `biographies/<id>/personality-profile.yaml` into `withFacets`, so the personality work reaches its
   characters; (c) run the demo once end to end (`-Dquarkus.profile` and port per `/home/user/examples/CLAUDE.md`);
   (d) merge the examples branch. Do NOT build the emergent profile there, and do not use its eval scores
   as evidence about emergence. Keep it BRIEFED and say so in its README/docs.
2. **Hostile and neutral characters still converge under a real appraiser** by about the 4th identical
   insult. Two upstream causes are identified and not resolved: the hostile-labile profile habituates
   faster (rate derived from boldness and Impulsivity, applied to provocation as well as to neutral
   repetition; B9 removed the boldness term, which Neary & Zuckerman 1976 and Ridgeway & Hare 1981 contradict,
   so the base rate is 0.2 for every risk position and only the Impulsivity term, a design choice, remains), and the neutral agent's appraisal worsens across the arc while the hostile agent's does
   not (drive lines in the appraisal prompt change most; the affiliation drive jumps after the first
   insult). See the "Open" section in the temporal-dynamics rationale.
   **Note added 2026-12-13.** The boldness (risk-axis) term was restored under the provenance rule in
   `CLAUDE.md`: the base rate is again 0.1 / 0.2 / 0.3 for conservative / measured / bold, so the rate is again
   derived from boldness and Impulsivity. The term's label is `contested`: for it, LaRowe et al. 2006 (startle
   habituation); against it, Neary & Zuckerman 1976, Ridgeway & Hare 1981 and Blanch et al. 2014 (no difference)
   and Jiang et al. 2019 (reversed on the novelty P3); abstracts seen only. Its magnitudes are `unsourced`. A
   contested term stays until it is shown wrong. Open question: these sources measure physiological habituation;
   whether that is the right human measure for this model variable is not yet settled (resolution: the
   habituation experiment, provenance process steps 1–4).
   **Note added 2026-12-13: the habituation law changed.** `HabituationResponse` now takes a fixed share of an
   emotion per repetition, one constant per valence: `remaining = (1 − share)^repetitions`,
   `share = constant × rate / 0.2`, constants 0.017 (pleasure negative) and 0.04 (pleasure positive), label
   `published finding` (Yartsev, John & Ayduk 2026, full text and supplement read). The factor `(1 − intensity)`
   was removed: published evidence against it on the matching measure, nothing found for it there. Protocol,
   candidates and closed-form results: `docs/research/2026-12-13-habituation-experiment-protocol.md`. In the
   scripted pipeline (`HabituationBenchmarkTest`, no model calls) the four benchmark slopes are −0.3925, −0.6794,
   −0.2915 and −0.3472, inside the ±2 SE bands of the published slopes. Not changed and still open: the
   derivation of the rate (the `contested` risk-axis term above; the rate is now read as a multiple of the
   neutral rate 0.2), the recovery half-life (`unsourced`), one event a minute (the law leaves 61.5% after
   thirty; people's ratings did not fall), and joy at a partner's repeated act, which boredom damping lowers on
   top of habituation (slopes −1.0668 and −0.5452, outside the bands). No real-model run was made.
   Scenario tests that asserted how fast the old law faded a response were restated to the new law's closed form
   (`InteractionDynamicsSequenceTest`, `S05RepetitionTest`, `S05b…`), and `S05RepetitionHostPathTest` now asserts
   that every insult is acted on once, by regulation or by coping. `S07bSustainedProvocationTest.theIrritableAgentFeelsItsIrritationUnderSustainedProvocation`
   keeps its "half of the irritation difference" claim only where the anger floor binds, which under the new law is
   at none of the insults checked (experiment protocol, section 15).
   The 50th identical insult with interaction dynamics off is now felt at 0.21 (was 0.0025; first 0.48).
3. **The relationship-aware default is on by a thin margin** (repair gain per exchange 0.0278 against
   formation 0.029, n = 15, about one standard error). Neither flag setting matches the intended single
   discount (≈ 0.0226; on 0.0278, off 0.0144). Re-sample at n ≥ 30 per setting; consider whether wariness
   should supply only the remainder. `LlmAppraisalStrategy(pipeline, false)` restores the mechanical path.
4. **Personality in recovery speed, action tendencies and anticipation** — designed, not built. Whether
   duration or intensity is what differs between people is contested (Verduyn & Brans 2012 against the
   reactivity sources); this needs full-text reading, which this environment cannot do.
5. **Traitors events not represented in social inference:** shields and no-murder nights (status in
   section 9), recruitment (needs role histories), an unknown number of traitors. Likelihoods other than
   the four bounded ones are unfitted; the fitting plan needs about 250 logged acts per cell.
6. **The multi-agent "proving ground"** (another session's design task, held until this base landed):
   agents exchanging turns with each other, a trajectory assertion API, composed macro tests, the Traitors
   format. Its checkpoint item is now "use `WorldSnapshot`".
7. **Citations:** about 545 author–year strings unchecked, mostly in older research documents and specs;
   a blog post and a few specs repeat items corrected elsewhere.
8. **Smaller items.**
   - Coping treats a sub-model reply that lists no remaining emotions as "emotion gone". (Fixed: section 9,
     "Done in the final pass".)
   - No action tendency for a past loss (needs a new `ActionReadiness` value, an API change).
   - The role word still appears in two sub-model prompts (regulation's shame-context line;
     `DriveDescriptionGenerationPhase`).
   - Resting mood is shaped by disposition axes only, not facets.
   - The appraisal system prompt still mentions "how well they know them and how close they feel", which
     the relationship block no longer shows.
   - Scripted vectors carry no `still-to-come` check; THREAT has no recorded real reply and is not re-based.
   - Existing scenarios S01–S14 run on random ids; only `WorldScenario` and `S09Replay` are deterministic.
   - `MemoryHygieneOrchestratorImpl`'s older record-eviction path is unwired (it now has a reader rule, see the
     engineering fixes of 2026-12-13).
   - Records written before storage-by-kind have no identity; Qdrant gives such records colliding ids.
   - A `: eidos` suffix prints after each facet in the appraisal prompt. (Fixed: section 9, "Done in the final
     pass".)
   - 23 of 108 replayed real-model rows in `SustainedProvocationTraceTest` did not match its recomputation.
   - Agency `speech-ws` (`SpeechSession.perceiveUserMessage`) has never been compiled; it reads correctly.

**Closed by the B1–B11 fix batch (2026-12-12):** A12 coping and CAPS (B1: direct coping teaches the strategy's
output node once per episode at (peak − after) / peak); S10 hand-built mood after the betrayal (B2: coping's mood
shift applies from the next tick, sized to what mood kept, so the felt betrayal takes mood to -0.0786); the S05,
S02, S03, S10 and S10b host-path FINDINGs (B11 and B2: restated as the documented direction or ordering, or passing;
no `@Disabled` remains in neocortex). The A3/A8 character-node question is now answered in the manifest
(`character-nodes`, host-supplied).

**Closed by the engineering fixes of 2026-12-13:**

- **Mood history under a steady provoked stream.** A step now writes at most one mood to history: the mood after
  the step's last mood tick, when it has moved ≥ 0.02 from the last mood written (`CognitionCore.recordMoodHistory`;
  `MoodHistoryOncePerStepTest`, both assembly paths). Mood, both mood ticks and both `MoodShifted` journal entries
  are unchanged. The S02 host run holds at 12 memories through the 300-tick stream (it wrote two a step: 597 at
  tick 300) and ends at 39 (was 624). The first observed step of an agent writes one mood (the mood it ended on),
  not two (the resting mood, then the appraised one), so every scenario's memory count is lower by at least one.
- **`ActionAppraisalObserver` no longer drops the emotions it asks for.** Each appraisal that returns an emotion is
  handed once to an `ActionEmotionSink` (mindmap-api); cognition's `ActionEmotionMoodBridge` (the default sink bean
  on the factory path; constructed by the host in code) pushes them on the mood of the agent who appraised, by the
  appraisal bridge's mapping, under the cause `action-emotions` (`ActionEmotionTraceTest`, both paths). With the
  default `NoOpActionAppraisal` nothing changes. **Still open (manifest `action-emotions`):** these emotions are
  not in the felt-emotion list, are not regulated, and the bridge does not read the mood switch. The emotions of
  the appraisal of a `TARGET_AGENT`'s action go to the appraising agent (the outcome's agent), as the
  `ActionContext` says, not to the target. Goal relevance of an outcome no longer counts another agent's goal
  (`agent-id`); a goal with no `agent-id` still counts for every agent.
- **CBR-record hygiene has a reader rule.** `MemoryHygieneOrchestratorImpl` over a `CbrRecordStore`, constructed
  with `CbrRecordReader`s, neither evicts nor merges away a record a registered reader can still retrieve
  (`CbrRecordRetentionTest`). `CbrRecordReaders` lists every reader of CBR records in the cognitive modules: each
  is a similarity or feature query with no age bound, so each can still retrieve every record of its case type,
  and over the pipeline's own records the path would retire nothing. The path stays unwired (manifest
  `cbr-record-hygiene`): it is for a host's own record types, whose readers the host registers. The constructor
  without readers is kept and protects nothing.
- **Drive-goal bridge: what it writes, and whose node.** The manifest said the bridge "adopts proposals without
  the host's registerGoals step"; it does the opposite. It writes only the goals on the registered list
  (`registerGoals` / `appendGoals` by the host, a coping-created goal the pipeline appends, a restored list); a
  proposal formed and never registered produces no node (`DriveGoalBridgeOwnershipTest`). It is opt-in because
  it needs a `TermNormalizer` the core does not supply. Fixed: matching ignored the owner, so a second agent who
  registered a goal of the same (or a nearly equal) name got the first agent's node, rewrote its origin drive
  and reason, and marked it dormant on abandoning its own goal. A node that carries another agent's `agent-id`
  is no longer a match. A node with no `agent-id` can still be matched, and so can still be marked dormant by
  one agent's abandonment.
- **Labels on the order of regulation and felt emotion (comments only).** Ordinary regulation on the felt tick:
  `published model` for reappraisal early and suppression late (Gross 1998 *RGP*; Gross 2002; abstracts seen).
  Coping's one-tick delay: `unsourced` (searched 2026-12-13), with its engineering reason
  (`MoodOrchestrator.recordForNextTick`). `MoodCongruentGoalAppraisal` stays unwired on a `first principles`
  argument, recorded in its Javadoc. No behaviour changed; suppression's mood shift is untouched.

**Open after the B1–B11 fix batch, each with the question or experiment that settles it:**

- **Ordinary regulation's mood order.** Coping's shift now applies from the next tick; ordinary regulation still
  shifts mood on the felt tick. No confirmed source settles whether the two should share one order.
- **Suppression and mood.** Gross (1998, JPSP, abstract) found suppression did not reduce felt disgust; whether a
  RESPONSE_MODULATION regulation should shift mood at all is for the owner.
- **Unsupported personality terms (B9), relabelled design choice and kept:** novelty threshold axis map,
  Impulsivity / Risk Taking habituation terms, Attention Seeking → arousal, `deriveHabitDefaults`,
  `deriveChannelModulationDefaults` (not in the multiplier form), the belief-resistance clamp, Perseveration →
  belief resistance, Rigid Perfectionism −0.1 on reappraisal, Impulsivity → working-memory span, CPD →
  affect sensitivity. Owner decides keep, re-form or drop.
- **Not wired, by decision (B5/B6/B8; manifest entries with reasons):** `MoodCongruentGoalAppraisal`
  (closed loop bounded, gain ≤ 0.11 per cycle, but a second mood-on-appraisal path), `HeuristicActionAppraisal`
  (would double-count standards strictness; what an `ActionAppraisal` returns now reaches mood, see the
  engineering fixes of 2026-12-13), CBR-record hygiene
  (the reader rule now exists; opt-in because over the pipeline's own records it would retire nothing, and a
  host's readers cannot be enumerated by the core), `drive-goal-bridge` (opt-in because it needs a `TermNormalizer`
  the core does not supply; it writes only goals on the registered list, see the engineering fixes of 2026-12-13).
- **PLANNING learns nothing under a social threat (topology question; investigated 2026-12-13, no connection
  added).** The learning step is handed every settled node activation, built by one method for regulation and
  coping alike (`CapsTaughtNodesTest`, both assembly paths). `planning`'s only incoming connections come from
  `self_efficacy` (fed by mastery, observed_success, agency_granted, submission and self_worth) and
  `BAS_activation` (fed by reward, goal_obstruction, choice_available, dominance, competence_recognition,
  competition, abundance, aversive_removal, power_asymmetry). Under the S02 insult stream the situation inputs
  are social_threat, social_isolation, punishment, monotony and perceived_responsiveness (power_asymmetry and
  target_distress at 0), both sources settle at exactly 0, and the delta rule credits only active sources. Whether
  a threat input should reach `planning` needs literature. A learning step that credits nothing still advances
  the CAPS generation. Seven secondary coping nodes (seek_information, suppress_information,
  shift_responsibility, wishful_thinking, denial, procrastination, resignation) have no incoming connection by
  decision (#1051) and can never learn; the guard lists them with that reason.
- **Citation:** Bereczkei 2014 vs 2017 left for the owner (citation-fixes-for-java §E).

## 9. State at handover

**B1–B11 fix batch (2026-12-12), state after the last edit.** Each module below ran in full after the last edit
(installed in dependency order first); cognition-longitudinal ran twice after the last edit and
`target/longitudinal` was byte-identical (198 files).

| Module | Tests | Failed | Skipped |
|---|---|---|---|
| cognitive-api | 228 | 0 | 0 |
| cognitive-index | 675 | 0 | 0 |
| mindmap-intelligence | 871 | 0 | 0 |
| cognition-api | 203 | 0 | 0 |
| cognition | 2187 | 0 | 1 (needs `-Dbiographies.dir`) |
| cognition-longitudinal | 270 | 0 | 40 (real-model and trace/probe diagnostics, property-gated) |
| caps-engine | 160 | 0 | 0 |
| caps-llm-classifier | 82 | 0 | 0 |
| memory-seeding | 298 | 0 | 0 |
| cognitive-runtime | 144 | 0 | 0 |
| cognitive-observability-core | 81 | 0 | 0 |
| cognitive-eidos, mindmap-core, schema-generator | 40, 74, 20 | 0 | 0 |
| agency (`agency` module) | 1875 | 0 | 0 |

No `@Disabled` test remains in neocortex. `corpus-management` cannot resolve `rag-scoring` offline here (not
built). `DarwinEngramIntegrationTest.darwinNodeHasPad` was flaky (text search hit a node that only mentions
Darwin; random ids) and now selects the node by name.

**Note added 2026-12-13: restoration under the provenance rule, state after the last edit.** The fix batch above
removed five things: the risk-axis habituation term, because two sources reported no difference in habituation rate
(B9), and four derived values, because nothing read them and no source was confirmed for them (B7). Under the
provenance rule in `CLAUDE.md` a term with published findings on both sides is `contested` and stays, a term with no
source is an open TODO to label, and a derived value nothing reads yet is unfinished wiring to track. So all five were
restored from the commit before the removal (`07b914e^`), test-first, each with a provenance label in the code:

| Restored | Label |
|---|---|
| Risk-axis habituation rate (`RISK_HABITUATION_RATE`: conservative 0.1, measured 0.2, bold 0.3) | `contested`; magnitudes `unsourced` |
| `HabituationConfig.domainModulation` and its derivation from goal keywords | `unsourced`; derived, no reader yet |
| `GraphStructureDefaults.inferenceStyle` (`InferenceStyle`; cut points 0.6 and 0.4) | `unsourced`; derived, no reader yet |
| Reward profile: `deriveRewardProfile`, `RewardProfile`, `FeedbackSpeed`, `NoveltyDemand`, `MasterySatisfaction`, `AffinityProfile.rewardProfile` | `unsourced`, every term; derived, no reader yet |
| Expression styles: `deriveExpressionStyles`, `ExpressionStyleDefaults`, `PersonalityProfile.expressionStyles` and its accessors | `unsourced`, every rule (the sources its comments name are bibliographic records only); derived, no reader yet |

The restored main code is the pre-removal code (identical once comments are stripped); every other change of the
fix batch is kept. `SignalCensusTest` lists the seven unread components again, with the reason "derived, no reader
yet — unfinished wiring, tracked in the provenance register". The table above is left as written. After the
restoration each module below ran in full after the last Java edit (scripted model only):

| Module | Tests | Failed | Skipped |
|---|---|---|---|
| cognitive-api | 228 | 0 | 0 |
| cognitive-index | 698 | 0 | 0 |
| cognitive-eidos | 40 | 0 | 0 |
| mindmap-intelligence | 879 | 0 | 0 |
| memory-seeding | 300 | 0 | 0 |
| cognition-api | 205 | 0 | 0 |
| cognition | 2209 | 0 | 1 |
| caps-llm-classifier | 82 | 0 | 0 |
| cognition-longitudinal | 270 | 0 | 40 |
| cognitive-runtime | 144 | 0 | 0 |
| cognitive-observability-core | 81 | 0 | 0 |
| agency (`agency` module) | 1875 | 0 | 0 |

The counts differ from the table above by the tests added in `c10bc1b` (cognitive-index 1, mindmap-intelligence 8,
memory-seeding 2, cognition-api 2, cognition 21) and by the 23 tests the restoration brought back (cognitive-index 22,
cognition 1).

**A1–A19 fix batch (earlier the same day), for history:**

Every module is from its own full run after
its last change. cognition-longitudinal was run twice after the last edit, and the reports were byte-identical.

| Module | Tests | Failed | Skipped |
|---|---|---|---|
| cognition | 2164 | 0 | 1 |
| cognition-api | 203 | 0 | 0 |
| cognitive-index | 697 | 0 | 0 |
| mindmap-intelligence | 871 | 0 | 0 |
| caps-engine | 160 | 0 | 0 |
| memory-seeding | 298 | 0 | 0 |
| cognitive-runtime | 144 | 0 | 0 |
| caps-llm-classifier | 80 | 0 | 0 |
| cognitive-observability-core | 81 | 0 | 0 |
| cognition-longitudinal | 270 | 0 | 50 (real-model, diagnostics, and recorded FINDINGs) |

`@Disabled("FINDING …")` entries are back in cognition-longitudinal (host-path files, plus S10 hand-built
above). The table below this paragraph is the earlier hand-over state, kept for history.

**Neocortex branch `claude/magical-sagan-5e2uum` — everything on it is verified** by an independent re-run
in the main session after the last change (install `social-inference` and `cognition`, then test dependents):

| Module | Tests | Failed | Skipped |
|---|---|---|---|
| social-inference | 63 | 0 | 0 |
| cognition | 1720 | 0 | 0 |
| cognition-longitudinal | 133 | 0 | 40 (real-model tests without `-Drealmodel=true`, trace and probe diagnostics) |
| cognitive-runtime | 140 | 0 | 0 |
| caps-llm-classifier | 80 | 0 | 0 |
| memory-seeding | 91 | 0 | 0 |
| agency (`agency` module) | 1407 | 0 | 0 |

No `@Disabled("FINDING …")` test remains anywhere in neocortex. Not run in this last pass, but run green
earlier in the session and not touched since: `memory-*` backends, `mindmap-*`, `caps-engine`,
`caps-testing`, `cognitive-index`, `cognition-api`, `knowledge-pipeline`, `cognitive-observability`.
Never run here: `memory-jpa` tests (need PostgreSQL), `memory-qdrant` tests (need Docker); both compile.

**Done in the final pass** (each fix test-first unless noted):
- Shields and nights with no murder in `social-inference`, as exact structural evidence
  (`EventType.SHIELDED` / `NO_MURDER`, `GameSetup.traitorsMayAbstain` default true because the real
  format's rule on abstention could not be confirmed, `NightParameters` with two unfitted numbers).
  Old saved worlds still restore. `cognition` needed no change; `SocialBeliefsPromptSection` does not yet
  mention shields.
- Finding 24: a newly appraised event ends the earlier regulation and clears its goal; goal text is plain
  description.
- Finding 25: the test was wrong for a mild stimulus and is restated as two properties that hold.
- Coping no longer reads an empty re-appraisal as "emotion gone".
- Appraisal prompt: no stray `: eidos`; the system prompt describes the relationship block as shown.
  **These two change the prompt text, so no real-model reply recorded before this point will replay;
  a rerun makes new calls.**

**Noticed in the final pass and NOT fixed:**
- ~~The regulation parser reads a missing `regulatedIntensity` as 0.0~~ **Fixed (pipeline-wiring pass):** a
  missing peak is the appraisal's strongest emotion, regulated intensity and effectiveness are recovered
  from each other by the prompt's own definition, and a reply with neither is no regulation
  (`RegulationResponseParsingTest`). `ProactiveRegulationParticipant` likewise skips an episode with no
  recorded effectiveness instead of reading it as total failure.
- The environmental-directive goal text is supplied by the sub-model and may be instruction-shaped.
- ~~An ambiguous CDI producer between `CognitionDefaultBeans` and `CognitionOrchestratorDefaults`~~ **Fixed:**
  the no-op `MentalModelLookup` producer is gone (`MentalModelMemory` is the lookup) and
  `DriveDescriptionGenerationPhase` resolves its optional beans with `isResolvable()`.
- `CognitionConfig.all()` enables appraisal and regulation, so a host that only ever switches them on
  cannot switch them off (wacky-manor's `manor.appraisal.enabled=false` has no effect). **Neocortex side
  fixed:** `CognitionConfig.withOverrides(lookup)` and `CognitionCoreFactory.withConfiguredOverrides(config)`
  (`casehub.cognition.subsystem.<name>.enabled`). Wacky-manor still has to apply its own flag (host side).
- Scenario numbers that moved in the long-run module after the finding-24 fix were not diffed.

**Pipeline-wiring pass (after handover).** Scripted flow harness `cognition/.../flow/PipelineFlowTest`
(both factory and builder paths, ~2 s). Wired or fixed: social inference in the factory; a default
`VolatileCapsEngine` with lazy per-agent CAPS initialisation (CAPS settlement and regulation learning were
dead without a host engine); cognitive-goal orchestrator and goal-emotion mood bridge defaults; factory
`IdSource` and curiosity using the drive's own bias (replay was not byte-identical on the factory path);
habit and proactive regulation honour their properties (both opt-in); hygiene reads the shared
`RetentionConfigSupplier` and `HygieneAdaptationPhase` can now be constructed; regulation social switch
renamed to `casehub.cognition.regulation.social.enabled`. Left for the owner: `DriveAdaptationPhase`
(needs host reinforcement data and host-seeded drive nodes), `MoodCongruentGoalAppraisal` and
`HeuristicActionAppraisal` (would make a trait act twice), the CBR record-eviction path and
`MemoryHygieneScheduler`. Long-run numbers after this pass: see the pass report.

**Examples branch `claude/magical-sagan-5e2uum` (wacky-manor).**
- The app compiles against current neocortex. Bugs B1–B3 of the plan are fixed, each with a test seen
  failing first: descriptors are found for renamed profiles (`ProfileCharacterIds`), biographies load from
  the classpath under the right id (`ManorBiographyImporter`), and personality facets are passed to
  derivation (`ManorCognitiveSetup.toDescriptorView(...).withFacets`, converting 0–100 to 0–1).
  Existing profiles are set to `CharacterSource.BRIEFED` explicitly.
- Verified in the main session: the two new test classes only (`ProfileCharacterWiringTest` 10,
  `ManorBiographyImporterTest` 5, all passing). The agent's `-Pfast` run: 727 tests, 10 failing — the same
  10 that failed before the fixes (712 run). Those 10 are NOT fixed: five prompt-section expectations and
  one derivation test not investigated; two from the appraisal/regulation flag problem above; two from the
  ambiguous producer above.
- **The effect of B3 is limited by the data:** the app's social configs hold only a few facets (no
  Anxiousness, Emotional Lability, Depressivity, Anhedonia). The full PID-5 scores sit in
  `biographies/<id>/personality-profile.yaml` and reach only MindMap node properties, not derivation.
  Wiring those into `withFacets` is the next step before any personality evaluation of the app.
- **Building wacky-manor in a fresh container:** `.mvn/slot-settings.xml` is machine-local and absent
  here. Two artifacts are not in `~/.m2` and must be built from source and installed first:
  `casehub-neocortex-corpus` (`mvn install -pl corpus-api,corpus -DskipTests` in neocortex) and
  `casehub-eidos-eval` (test scope, from `/home/user/eidos`). The pom's `github` repository returns 401
  here; mirror it to Maven Central in a settings file, with the session proxy. Quarkus deployment artifacts
  need `quarkus:go-offline` once (the proxy returns 404 intermittently; retry). Then
  `mvn --batch-mode -nsu -f wacky-manor/pom.xml test -Pfast -Denforcer.skip=true`.

**Agency branch** — merged to agency `main` by the owner earlier (`6bbfd6f`); nothing pending.

**What the owner still has to run** (this environment cannot push upstream):
```
git fetch https://github.com/mdproctor/neocortex claude/magical-sagan-5e2uum
git push https://github.com/casehubio/neocortex FETCH_HEAD:main
```
The examples branch is pushed to `casehubio/examples` as `claude/magical-sagan-5e2uum` and is not merged
to its `main`; merging it is the owner's call (ten of the app's fast tests fail, as they did before).

**Suggested first steps for the next session**
1. Rebuild the local Maven repository (section 4), then run the neocortex suites above to confirm the
   starting point.
2. Fix the two neocortex-side defects wacky-manor exposed (ambiguous producer; appraisal/regulation
   cannot be switched off) — they affect any host. Then finish wacky-manor as the briefed demo (section 8,
   thread 1, items a–d); it is a bounded job.
3. Emergence is to be proved in a Traitors host: start the multi-agent harness design (thread 6).
4. The three evidence experiments already specified: drive lines frozen and mood line frozen
   (temporal-dynamics rationale §9b, about 70 calls each), and the relationship-aware switch at n ≥ 30
   (cognitive-model rationale §10.4).
5. Then the remaining threads in section 8.

**Character nodes, the honest subset (2026-12-13, after the isolation pass).**
- **Built.** `CharacterNodeWriter` (cognition, `character/`): on an agent's first tick, and when its descriptor's
  disposition changes, the core copies the agent's own personality facets (`restingFor(...).facets()`, the
  source `RelationalSchemaWriter` already reads) into `personality-facet` nodes (`facet`, `score` 0–100) and,
  when its cognitive defaults carry an attachment profile, an `attachment-style` node. Owned by the agent
  (`agent-id` + agent principal), in `cognitive-<agentId>`, marked `character-node-source=agent-descriptor`,
  updated in place, a host's node for the same facet wins. Both assembly paths (it is called from
  `CognitionCore.tick`). Manifest entry `character-facet-nodes`.
- **Deliberately not built.** No `drive-intensity` nodes (emergent motives are undecided: see
  `docs/research/2026-12-13-where-character-motives-come-from.md`; the four axes as nodes would reach appraisal
  twice), no prose, no `relational-schema` nodes. The derivation engine derives no attachment profile, so by
  default no attachment node is written: attachment stays host-supplied (explicit profile or seeded node).
- **What it changes downstream: almost nothing yet.** The only reader of the two kinds is
  `DriveDescriptionGenerationPhase`, which runs only for agents with host-seeded `drive-intensity` nodes. For a
  character with drive nodes and no formation memories the phase now makes its model call (it skipped before)
  and lists the facets; for an emergent character with no drive nodes the facet nodes are read by nothing.
  No reader applies a facet node to a number the derivation engine derived from the same facet.
- **Reader key audit.** One bug fixed: `OtherModelDerivationPhase` read the relationship prose from `schema`, a
  key nothing wrote; it now reads `rel.description` like `DriveDescriptionGenerationPhase`
  (`CharacterNodeKeyAuditTest`, mindmap-intelligence). The consumer-guide dossier row now lists every key the
  readers read. Not fixed (other repo): wacky-manor seeds `rel.target-id` on `relational-schema` nodes; both
  readers and the guide use `target-id`, so its schemas never match a target.
- **Emergent lint for character nodes.** `EmergentLint.checkCharacterNodes` / `EmergentLintGate.checkCharacterNodes`
  (rule `CHARACTER_NODE_PROSE`): for an EMERGENT pipeline, prose on a character node the host seeded
  (`description`, `rel.description`, `schema`, `body-location`, `channel-emphasis`, any other value or a node
  name of four or more words) is briefing. Checked on the agent's first tick (WARN logs, FAIL refuses the tick,
  every tick until it is removed). The cognition suite runs with FAIL, so every emergent fixture is checked.
  Not checked: prose a host adds after the first tick (until the disposition changes or the process restarts),
  and whether prose-free `drive-intensity` nodes are themselves a brief in numeric form.
- **Open.** (1) Lived drift of resting facets between copies is not written. (2) A host that seeds a facet node
  after the agent's first tick leaves two nodes for that facet until it removes the core's
  (`character-node-source`). (3) ~~`CLAUDE.md` gotcha "Character drives are host-seeded" needs rewording~~ Done in
  `b550651`: `CLAUDE.md` and `claude-md.yaml` (both in this repo) now read "Character drives are host-seeded;
  facets are copied". (4) Reader defaults for a missing `intensity` differ
  (0.5 appraisal and phases, 0.4 `MindMapDriveSource`, 0 prompt sections); left alone, they are cognitive values.

**Isolation between agents (2026-12-13; commits `fe684d1`, `c14e492`).**
- **Rule.** A node belongs to the agent in its `agent-id` property, else to its `agent:<id>` principal; a memory
  belongs to its principal. Content marked `visibility=public` (`AgentVisibility`) is visible to every agent of the
  tenant and is written only by the host. Content with no owner and no marker is visible to nobody. The stores do
  not enforce this; the readers that act for one agent do.
- **Helpers and store methods.** `AgentVisibility` (cognitive-api), `NodeOwnership` and `AgentScopedMindMapStore`
  (mindmap-api), `MemoryOwnership` (memory-api); default methods `MindMapStore.searchVisibleTo` / `ownerIds`,
  `CaseMemoryStore.scanSubject`, `CbrRecordRetrieval.retrieveSimilarProducedBy`.
- **Signature changes a host sees.** `GoalRelevanceModulationFactor(store, tenantId, agentId)` is the only
  constructor. `MindMapExtractor.parse(text, tenantId, recentEntityNames, principalId)` reads the graph context
  through the agent's view; the three-argument form is tenant-wide and for host callers. `AgentSnapshot` gained
  `domainActivation`.
- **Check.** `TwoAgentPrivacyFlowTest` (cognition, `flow/`), both assembly paths.
- **Where it is written down.** Contributor guide §Isolation Between Agents (with the list of paths still open);
  consumer guide §What a host must call ("Whose is it"); the audit
  `docs/research/2026-12-13-agent-isolation-audit.md`.
- **Not fixed (outside the reactor).** `examples/example-goal-cognition` does not compile (contributor guide,
  same section).

**Provenance register (2026-12-13; commit `74767ca`).** `docs/research/provenance-register.yaml` holds one entry per
labelled term (247 entries at this commit; one has `status: removed`, kept with its proof). On 2026-12-14 the
cold-start seeding path (`memory-seeding`, package `synthetic`) was added: 36 entries, 31 unsourced and not searched,
5 engineering choice. The register now has 283 entries: 206 unsourced (109 of them not searched), 44 published
finding, 22 contested, 9 engineering choice, 1 published model, 1 removed. `ProvenanceRegisterTest` reads the
`PROVENANCE` comments of `memory-seeding` as well as the five cognitive modules. `ProvenanceRegisterTest`
(cognitive-index) fails the build when a personality derivation term has no entry or an entry lacks what its label
must record. The rule and the resolution process are in `CLAUDE.md`.

**Motives (2026-12-13; research notes only, nothing built).** `docs/research/2026-12-13-motive-system-protocol.md`
fixes the measure, benchmark findings, candidates, predictions and decision rules before any code. The owner's
decision recorded there (O7): a drawn per-character residual is accepted only when a synthetic is generated from
a personality profile alone (the codex's dispositional synthetic); it is drawn once at profiling and sealed into
the incepted connectome, and is not accepted where behaviour is expected to be earned through living. The relation
of lasting motives to the four momentary drives is left open.

**Test counts at the branch head are not recorded in this document** for the commits after the restoration table
above (`565753d` onward); the tables in this section are the last full runs written down.
