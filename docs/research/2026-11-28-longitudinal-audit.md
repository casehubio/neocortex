# Longitudinal audit of the cognitive pipeline

Date: 2026-11-28. Module: `cognition-longitudinal` (test-only).

This report records what the long-run harness measured when it drove `CognitionCore.tick` through scripted
runs of 160 to 631 ticks (and one 16-day run of 384 hourly ticks), and what those numbers say about how
signals flow, balance, saturate and recover over time. Every number below was produced by a run of this
module on 2026-11-28; the per-tick series are in `cognition-longitudinal/target/longitudinal/*.csv` and the
printed tables in `cognition-longitudinal/target/longitudinal/<TestClass>.txt`.

The language model in these runs is scripted (`ScriptedModel`): the appraisal "model" returns a fixed
stimulus-evaluation vector per kind of situation, the regulation "model" returns a strategy and a fixed
effectiveness. Nothing here says anything about how a real model would appraise these events or use the
prompt. What the runs do show is what the deterministic pipeline does with a given appraisal over time.

## 1. What was run

### 1.1 Build and harness

- The module resolves `casehub-neocortex-cognition` from `~/.m2`. The jar used was installed at 18:25 on
  2026-11-28 by another process from the working tree, i.e. commit `ba51ff1` plus uncommitted changes
  (social inference, a change in `EmotionRegulationTickParticipant`). Source line numbers in this report are
  against the working tree at the time of writing; `cognition` was being edited concurrently, so a few may
  have moved by a handful of lines. Method names are given alongside.
- `LongRunPipeline` assembles the pipeline by hand through `CognitivePipelineBuilder`, as
  `CognitionCoreFactory` does from its default beans: mood, drives (four sources), user model, mental model,
  strategy learning, narrative, goals, inner life (not ticked), appraisal (`LlmAppraisalStrategy` over the
  scripted model) with entity-aware concern salience, CAPS (`InMemoryCapsEngine`, rule-based situation
  classifier), regulation and coping, situational personality, dissonance (participant only), resource pool,
  search budget, curiosity, gut feeling, the mood persister. Stores are in-memory (memory, MindMap, CBR).
- `CognitionConfig.all()` is used. The core's own manifest (S01 output) reports these flags as enabled but
  not wired: `entity-knowledge, perspective-comparison, domain-activation, sub-thoughts,
  interaction-dynamics, anticipation, social-inference` (interaction dynamics is wired in S05b-C and S12-C/D,
  anticipation in S12-A/B/C/E). Journal, snapshot store, proactive regulation and idle-state eviction are not
  wired. Memory hygiene is a no-op stub; the reflection source returns nothing; the temporal index is empty.
- Clock: a `SimClock` advanced by hand. Components that accept a `Clock` get it (mood through its
  package-private constructor, mental model, strategy, drives, goals, temporal focus, situational
  personality by reflection, interaction dynamics, anticipation). The appraisal participant stays on the wall
  clock except in S05b-B and when interaction dynamics is wired. Everything that calls `Instant.now()`
  directly reads the wall clock (section 4, finding E, and the appendix).

### 1.2 Scenarios

| Scenario | Ticks | Step | Stream | Profile(s) |
|---|---|---|---|---|
| S01 idle | 501 | 1 min | nothing | neutral |
| S02 steady stream | 600 | 1 min | 300 mild positive (or mild negative) exchanges with sam, then 300 quiet | neutral |
| S03 alternating | 500 | 1 min | 400 exchanges alternating mild good / mild bad, then 100 quiet | neutral |
| S04 shock | 631 | 1 min | 30 quiet, one attack (relevance 1.0, conduciveness -0.95), 600 quiet | neutral |
| S05 repetition | 160 | 1 min | same insult from mara x50, same neutral remark x50, 60 quiet | neutral |
| S05b repetition x3 | 160 | 1 min | as S05: A interaction dynamics off; B off, appraisal on sim clock; C on | neutral |
| S06 two agents | 300 rounds | 1 min per round | ava: good exchange every 3rd round; ben: insult every 2nd round to 200, attack at 100 | neutral, hostile-labile |
| S07 personality | 300/300/200/60 | 1 min | S02 pos, S02 neg (150 exchanges each), S04, S05 | 4 profiles |
| S08 learning | 600 episodes; 300 ticks | -; 2 min | A: CAPS settle+update, 300 harm then 300 safety. B: 300 threats through the full tick | neutral |
| S09 consolidation | 7 passes | 30 min per experience | 210 experiences about 8 subjects; experience consolidation + behavioural synthesis once a day | neutral |
| S10 relationship arc | 80 | 2 min | 20 friendly, betrayal, 15 cold, apology, 23 repair, 20 quiet | neutral |
| S11 prompt over time | 160 + 80 | as S05, S10 | the prompt rendered every 10th tick | neutral |
| S12 anticipation (new) | 384 | 1 h | dreaded "final exam" (pleasure -0.8, stated) 14 days ahead; outcome observed 1 h after it (A bad, B cancelled), C adds interaction dynamics and an insult every 4 h from day 7 to the exam, D the insults without the exam, E bad news 6 h before | neutral |

## 2. Test status

57 tests in the module (DefaultsProbeTest is tagged `probe` and not run): 31 pass, 26 are disabled. Each
disabled test states an expected property that does not hold, with the measured numbers in its reason.
All 26 were also run with `@Disabled` deactivated
(`-Djunit.jupiter.conditions.deactivate=org.junit.*DisabledCondition`): all 26 still fail, so every finding
they encode is still present in this build.

Harness changes made for this audit: printed output now also goes to `target/longitudinal/<Test>.txt`
(`Report`); CSV cells no longer break on embedded newlines; S09's bound on attractor nodes was wrong (see
finding D3) and flaky; S12 was added; S05b records irritation, patience, sensitisation and boredom; S01,
S02 and S06 print state censuses and the largest two-agent difference. The module's pom now declares
`cognition`'s direct dependencies itself, because the installed `cognition` POM references
`casehub-neocortex-social-inference` without a version that the installed parent manages, and Maven then
drops all of `cognition`'s transitive dependencies.

## 3. Measured results

### 3.1 S01 idle (501 ticks)

Every recorded variable is constant from the first tick: P 0.000, A 0.100, D 0.000 (the neutral profile's
derived baseline), drive composite 0.081, search breadth 0.155, convergence 0.175, pool 0. No model call.
The only map that grows after the first tick is `DriveOrchestrator.preTickBaselines` (0 to 1, once). One
MindMap node (the situational personality state) and two memories exist after the first tick and no more
are written.

### 3.2 S02 steady stream (300 exchanges, then 300 quiet minutes)

| | mild positive | mild negative |
|---|---|---|
| first exchange P / A / D | +0.222 / 0.276 / -0.072 | -0.056 / 0.187 / +0.028 |
| settled P / A / D (mean of exchanges 250-300) | **+0.854 / 0.914 / -0.615** | -0.401 / 0.601 / +0.287 |
| exchanges until P within 0.01 of settled | 14 | 22 |
| P half-life after the stream | 14 min | 14 min |
| P back within 0.01 of baseline | +90 min | +74 min |
| A half-life / back within 0.01 | 14 min / +88 min | 14 min / +80 min |
| resource pool after 1 / 100 / 300 exchanges; 300 min after | 0 / 0 / 0; 0 | 0.0036 / 0.2322 / 0.4385; **0.4385** |
| affiliation drive at 1.0 (stream ticks) | 9 of 300 | **299 of 300**, still 1.000 at minute 600 |
| familiarity / stage at end | 0.968 / confidant | 0.242 / acquaintance |
| largest CAPS weight at 0 / 200 / 225 / 300 / 600 | 0.600 throughout | 0.600 / 1.095 / 1.214 / **1.492** / 1.492 |
| drive composite: stream mean / at minute 600 (idle 0.081) | 0.510 / 0.081 | 0.307 / **0.265** |
| search breadth / convergence at minute 600 (idle 0.155 / 0.175) | 0.179 / 0.175 | **0.276 / 0.320** |
| memories at 1 / 100 / 300 / 450 / 600 ticks | 2 / 101 / 301 / 376 / 451 | same |
| model calls (negative run) | | appraisal 300, regulation 300, BDI extraction 300, other 6 |

Over the negative run these per-run containers grew and do not shrink: `AppraisalTickParticipant.lastSeen`
0 to 301 entries (one per distinct observation text), habituation `observationCounts` 300 stimuli,
MindMap nodes 0 to 301 (one regulation-history node per regulated exchange), CBR cases 0 to 299, memories
0 to 452.

### 3.3 S03 alternating good and bad (400 exchanges, 100 quiet)

Mean P over the stream **+0.477** (+0.532 after a good exchange, +0.422 after a bad one); mean A 0.761,
mean D -0.233. The first good exchange moves P by +0.222, the first bad one by -0.079. The emotion mapper
gives the good event a summed intensity of 0.77 and the equal-and-opposite bad event 0.44 (ADMIRATION 0.55
against ANGER and DISAPPOINTMENT 0.22 each). Mood comes back (P 0.021 at +60 min, 0.003 at +100). The
pool ends at 0.356 and stays; the largest CAPS weight goes 0.600 to 1.094 (sum 65.115 to 65.959) and stays.

### 3.4 S04 one overwhelming event (recovery after the attack at minute 30)

| variable | before | peak | half back at | back within 0.01 at |
|---|---|---|---|---|
| P | 0.000 | -0.304 | +14 min | +70 min |
| A | 0.100 | 0.815 | +14 min | +86 min |
| D | 0.000 | -0.204 | +14 min | +62 min |
| autonomy drive | 0.020 | 0.552 | +4 min | +59 min |
| drive composite | 0.081 | 0.263 | +6 min | +47 min |
| felt emotion (current appraisal) | 0 | FEAR 0.950 | never | never (FEAR 0.950 at +600) |
| search laterality | 0.075 | 0.000 | never | never (0.000 at +600) |
| search convergence | 0.175 | 0.265 | +18 min | never (0.200 at +600) |
| reading of sam (ToM distressed) | - | 0.711 | never | never (DISTRESSED 0.711 at +600) |
| prompt contains the regulation wording | no | yes | never | never |
| resource pool | 0 | 0.0281 | never | never (0.0281 at +600) |
| situational STRESS intensity | 0 | 0 | - | - |
| memories | 1 | - | - | 37 at +70, 152 at +300, 302 at +600 |

The situational detector, given the evidence the core supplies at the attack, scores STRESS exogenous 0.306,
endogenous 0.711, total 0.415, below its `threshold_on` of 0.50. A good exchange ten hours after the attack
is appraised JOY 0.220, ADMIRATION 0.550, **RELIEF 0.523**.

### 3.5 S05 / S05b repetition (50 insults, 50 neutral remarks, 60 quiet)

| row | A peak | B peak | C peak | A effort | C effort | A P | C P | A A | C A | A pool | C pool | A neg | C neg | A familiarity | C familiarity |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1st insult | 0.560 | 0.560 | 0.560 | 0.186 | 0.186 | -0.119 | -0.122 | 0.383 | 0.391 | 0.011 | 0.010 | 0 | 0 | - | - |
| 10th | 0.244 | 0.249 | 0.948 | 0.083 | 0.413 | -0.383 | -0.791 | 0.825 | **0.993** | 0.051 | 0.117 | 9 | 10 | 0.118 | 0.125 |
| 20th | 0.097 | 0.101 | 0.987 | 0.153 | 0.394 | -0.310 | -0.720 | 0.710 | 0.967 | 0.117 | 0.206 | 14 | 20 | 0.207 | 0.167 |
| 50th | 0.006 | 0.007 | 0.991 | 0.150 | 0.313 | -0.096 | -0.723 | 0.307 | 0.967 | 0.298 | 0.371 | 14 | 50 | 0.356 | 0.208 |
| 10th neutral | 0.000 | 0.000 | 1.000 (ANGER) | 0 | 0.297 | -0.058 | -0.817 | 0.226 | 0.939 | 0.298 | 0.409 | 14 | 60 | 0.377 | 0.214 |
| 50th neutral | 0.000 | 0.000 | 1.000 (ANGER) | 0 | 0.240 | -0.008 | -0.835 | 0.117 | 0.954 | 0.298 | 0.522 | 14 | 100 | 0.422 | 0.227 |
| +60 quiet | 0.000 | 0.000 | 1.000 (stale) | 0 | 0 | 0.000 | -0.091 | 0.101 | 0.200 | 0.298 | 0.522 | 14 | 100 | 0.422 | 0.227 |

A: interaction dynamics not wired; B: not wired, appraisal on the simulated clock; C: wired. Stage under A:
stranger, acquaintance from the 22nd insult, familiar from the 28th neutral remark. ToM reads mara as
POSITIVE (0.452) for all 50 insults in A and C.

Interaction state in C (partner mara):

| row | peak | irritation | patience | sensitisation | trajectory | boredom |
|---|---|---|---|---|---|---|
| 1st insult | REPROACH 0.560 | 0.182 | 0.958 | 0.54 | INSUFFICIENT | 0.075 |
| 3rd | REPROACH 0.754 | 0.534 | 0.845 | 1.60 | STEADY | 0.359 |
| 10th | REPROACH 0.948 | 0.961 | 0.343 | 5.63 | ESCALATING | 0.490 |
| 20th | ANGER 0.987 | 0.983 | **0.000** | 8.46 | STEADY | 0.493 |
| 50th | ANGER 0.991 | 0.988 | 0.000 | 8.54 | STEADY | 0.493 |
| 1st neutral | ANGER 1.000 | 0.978 | 0.000 | 8.10 | DE_ESCALATING | 0.544 |
| 50th neutral | ANGER 1.000 | 0.966 | 0.000 | 4.82 | STEADY | 0.610 |
| +20 quiet | (stale) | 0.503 | 0.487 | 1.27 | STEADY | 0.224 |
| +60 quiet | (stale) | 0.124 | 0.865 | 0.09 | STEADY | 0.030 |

### 3.6 S06 two agents on one core

Over 300 interleaved rounds, ava's trajectory on the shared core equals her trajectory alone on her own
core exactly (largest difference over every numeric column 0). Ben's differs by at most 2.0e-7 (D, round 30;
6.6e-7 on peak intensity in another run). The residue is wall-clock noise in habituation recovery (finding
E), not leakage: it appears in an agent run alone too, varies from run to run, and stays at the seventh
decimal.

### 3.7 S07 four personalities (same scripted appraisals for every profile)

| metric | neutral | anxious-cautious | bold-calm | hostile-labile | spread |
|---|---|---|---|---|---|
| resting P / A / D | 0.000 / 0.100 / 0.000 | -0.385 / 0.268 / -0.385 | +0.445 / -0.145 / +0.565 | +0.100 / 0.040 / +0.200 | 0.830 / 0.413 / 0.950 |
| pos stream settled P / A / D | 0.854 / 0.914 / -0.615 | 0.469 / **1.000** / **-1.000** | **1.000** / 0.669 / -0.050 | 0.954 / 0.854 / -0.415 | |
| neg stream settled P / A / D | -0.401 / 0.601 / 0.287 | -0.786 / 0.768 / -0.098 | +0.044 / 0.356 / 0.852 | -0.301 / 0.541 / 0.487 | |
| neg stream affiliation | 1.000 | 1.000 | 1.000 | 0.772 | 0.228 |
| neg stream pool at 150 | 0.301 | 0.000 | 0.000 | 0.000 | 0.301 |
| shock: P / A / D | -0.304 / 0.815 / -0.204 | -0.689 / 0.983 / -0.589 | +0.141 / 0.570 / +0.361 | -0.204 / 0.755 / -0.004 | |
| shock: change from resting P / A / D | -0.304 / +0.715 / -0.204 | -0.304 / +0.715 / -0.204 | -0.304 / +0.715 / -0.204 | -0.304 / +0.715 / -0.204 | **0** |
| shock: P half-life | 14 | 14 | 14 | 14 | 0 |
| shock: convergence | 0.200 | 0.244 | 0.264 | 0.001 | 0.263 |
| insult intensity 1st / 10th / 50th | 0.560 / 0.244 / 0.006 | 0.560 / 0.458 / 0.188 | 0.560 / 0.133 / 0.000 | 0.560 / 0.130 / 0.000 | 0 / 0.328 / 0.188 |
| insult: lowest P / highest A | -0.384 / 0.827 | -0.880 / **1.000** | +0.127 / 0.495 | -0.219 / 0.677 | |
| pos stream curiosity / convergence | 0.463 / 0.585 | 0.431 / 0.683 | 0.619 / 0.530 | 0.638 / 0.229 | |

### 3.8 S08 learning

Part A (CAPS engine, threat inputs physical 0.8, psychological 0.6):

| episode | phase | FFFS | BIS | punishment expectation | physical_threat->FFFS weight | its precision |
|---|---|---|---|---|---|---|
| 0 | harm | 0.510 | 0.306 | 0.000 | 0.550 | 10.00 |
| 30 | harm | 0.735 | 0.697 | 0.000 | 0.820 | 0.42 |
| 60 | harm | 0.798 | 0.797 | 0.000 | 0.913 | 2.63 |
| 299 | harm | 0.799 | 0.799 | 0.000 | 0.917 | 26.6 |
| 360 | safety | 0.751 | 0.024 | 0.000 | 0.917 | 26.6 |
| 599 | safety | **0.751** | 0.010 | 0.000 | **0.917** | 26.6 |

Part B (300 threat exchanges; COGNITIVE_CHANGE effectiveness 0.9, the other four strategies 0.2): every
episode was pinned by the cascade before the model could choose: ATTENTIONAL_DEPLOYMENT 270,
SITUATION_SELECTION 30, COGNITIVE_CHANGE 0. Regulation attractors before / after: attentional deployment
0.559 / 0.148, situation selection 0.522 / 0.332, response modulation 0.225 / 0.225. Pool 0.012 (1st) to
0.670 (271st). FEAR stays 0.56 throughout; mood P -0.664, A 0.886 from the 31st episode on.

### 3.9 S09 consolidation over seven simulated days

| day | experiences | COGNITIVE nodes | BEHAVIORAL nodes | CAPS weight sum |
|---|---|---|---|---|
| 0 | 30 | 30 | 27 | 65.115 |
| 3 | 120 | 120 | 27 | 65.115 |
| 6 | 210 | 210 | 27-28 (59 in one run) | 65.115 |

All 210 experiences are kept and all 210 graduate, one node each. The behavioural attractor nodes are keyed
by (CAPS output, agent, dominant input); this run had 28 distinct outputs of 51 and 1 distinct dominant input
of 40. The count and which attractors appear vary between runs (iteration order over random ids).

### 3.10 S10 relationship arc (one exchange every 2 minutes)

| point | P | A | stage | ToM reading of sam | affiliation |
|---|---|---|---|---|---|
| after 1st friendly | +0.219 | 0.285 | - | POSITIVE 0.740 | 0.657 |
| friendly 2-10 | | | stranger to familiar | POSITIVE | **1.000** ("1 of 1 neglected") |
| 'friend' reached | | | at the 16th friendly exchange | | |
| end of friendly (20) | +0.746 | 0.803 | friend | POSITIVE 0.740 | 0.788 |
| betrayal | +0.428 | 0.857 | friend | NEUTRAL | 0.708 |
| stage leaves 'friend' | | | after the betrayal and 5 cold exchanges | | |
| end of cold (15) | -0.216 | 0.285 | familiar | NEUTRAL | 0.306 |
| apology | -0.033 | 0.459 | familiar | POSITIVE 0.471 | 0.499 |
| 'friend' again | | | 9 exchanges after the apology | | |
| end of repair | **+0.769** | 0.830 | friend | POSITIVE 0.740 | 0.704 |

The relational schema for sam is null at the end: nothing in the tick path writes it.

### 3.11 S11 prompt over time

Prompt size (characters) every 10th tick: S05 786, 1594 (rows 19-39), 1483, then 849-853 for rows 59-159;
S10 between 655 and 1377. Over 16 samples of S05 the appraisal section has 2 distinct texts while the felt
intensity goes 0.56 to 0.006 to nothing; the search-budget section 2; the drive section 4; the user-model
section 9. Over 8 samples of S10: drives 7 distinct texts, appraisal 2, search budget 2, user model 4.
Contradictions found inside one prompt: "Relationship stage: familiar" after 14 negative and 0 positive
exchanges (S05, rows 79-159); the search budget saying the matter does not hold attention while the
appraisal section's emotion is at 0.6 (S10, row 79); "Curiosity: 0.4 — no knowledge gaps" and "Affiliation:
0.7 — 0 of 1 relationships neglected" (S10, row 20). Every section that has a preface addresses the actor
("Consider this context in your response", "The strongest drive should steer what you choose to talk
about", "Adjust your tone and depth accordingly", "Foreground the channels marked below", "A quick scan for
the socially relevant signal, then move.").

### 3.12 S12 anticipation of a dreaded dated event (new)

Variant A (dread only), sampled at the start of each day; mood is the agent's after that tick:

| day | held intensity | P | A | D | prompt |
|---|---|---|---|---|---|
| 0 | 0.160 | 0.000 | 0.100 | 0.000 | "Final exam is 2 weeks away. It is weighing on you a little." |
| 1 | 0.170 | -0.054 | 0.151 | -0.037 | |
| 7 | 0.268 | -0.085 | 0.180 | -0.057 | "7 days away. It is weighing on you a little." |
| 11 | 0.434 | -0.138 | 0.229 | -0.093 | "3 days away" switches to "You are dreading it." during day 11 |
| 13 | 0.628 | -0.199 | 0.287 | -0.134 | "Final exam is tomorrow. You are dreading it." |
| 14, exam -1 h | 0.791 | -0.250 | 0.334 | -0.168 | "... an hour away. You are dreading it and it is hard to think about anything else." |
| 14, exam time | **0.000** | -0.253 | 0.337 | -0.170 | (no section) |
| 14, exam +1 h, news | 0.000 | -0.013 | 0.342 | -0.009 | |
| 15 | 0 | 0.000 | 0.100 | 0.000 | |

The anticipation section had 38 distinct texts over the 14 days (one per day, then one per hour on the last
day); it changes in step with the held intensity. Its block tag is `[SOCIAL]`.

The outcome:

| variant | news | when | emotions | P before -> after |
|---|---|---|---|---|
| A | "the final exam went badly" | exam + 1 h | FEAR 0.72 | -0.253 -> -0.013 |
| B | "the final exam has been cancelled" | exam + 1 h | JOY 0.63, HOPE 0.54, INTEREST 0.43 | -0.253 -> +0.158 |
| E | "the final exam went badly" | exam - 6 h | FEAR 0.72, **FEARS_CONFIRMED 0.54** | -0.234 -> -0.155 |

Two standing biases at once (C: anticipation plus irritation from an insult every 4 hours, days 7-14; D:
the insults alone):

| | anticipation bias P | irritation bias P (insult ticks) | settling P | lowest P | highest A |
|---|---|---|---|---|---|
| A | -0.051 (day 0) to -0.253 (exam -1 h) | - | = anticipation | -0.253 | 0.342 |
| C | same | -0.037 (1st insult) to -0.072 (last) | -0.123 to -0.319 on insult ticks | -0.374 | 0.631 |
| D | - | -0.037 to -0.072 | -0.037 to -0.072 on insult ticks, 0 between | -0.130 | 0.402 |

The irritation bias is present only on the tick that carries the insult (43 of 384 ticks in C and D) and is
gone on the next hourly tick. Biases add linearly; nothing pinned at the cube boundary. The gut feeling
turns CAUTIOUS 0.39-0.40 at the outcome tick and stays at that value for the remaining 48 ticks of A, B, C
and E; it fires in no other scenario. Memories: 398 after 384 ticks in A (about one mood record per tick,
plus anticipatory affect records), 259 in D.

## 4. Findings

Each finding: what was observed, the numbers, the responsible code, a classification, and a suggested
change. Classifications: **defect** (does not do what its own documentation or the evident intent says),
**imbalance** (works, but one signal dominates or a symmetric case is asymmetric), **calibration question**
(a parameter whose value decides the behaviour and whose basis was not checked here), **working as
designed**. Where a parameter is labelled a design choice or a published finding in the code, that is said;
otherwise "not checked".

### A. Saturation and pinning

**A1. Mild positive input drives mood close to the PAD boundary.** A stream of mild positive exchanges
(relevance 0.55, conduciveness +0.40) settles at P +0.854, A 0.914, D -0.615 in 14 exchanges; for
anxious-cautious A reaches 1.000 and D -1.000, for bold-calm P 1.000. The matching negative stream settles
at P -0.401, A 0.601. Under interaction dynamics (S05b-C) arousal sits at 0.94-0.99 from the 5th insult to
the 100th exchange. Code: one appraisal per exchange becomes one `DirectShift` of the intensity-weighted PAD
of all emotions (`CognitionCore.bridgeAppraisalToMood`, `CognitionCore.java:1998-2015`;
`AppraisalTickParticipant.bridgeToMood`), applied against a decay time constant of 20 minutes and a maximum
displacement of 1.0 (`MoodConfig.defaults()`, `cognition-api/.../mood/MoodConfig.java:29-35`); the
headroom damping in `MoodOrchestrator.dampenedAdd` (`MoodOrchestrator.java:204`) slows approach to the
clamp but has no equilibrium short of it when one input arrives every minute. Calibration question (values
not checked; the comments do not cite a source). Suggested change: set the per-signal gain and the decay
constant from a target equilibrium (for example, a sustained mild input should settle near 0.3-0.4), and
add a test that pins it; consider a maximum displacement below 1.0 so the cube edge is not reachable by
ordinary events.

**A2. Interaction dynamics saturates the anger family and patience.** In S05b-C the insult goes 0.560
(1st) to 0.948 (10th) to 0.991 (50th); irritation 0.18 to 0.96 to 0.99; patience 0.96 to 0.34 to 0.000 by
the 20th insult and stays at 0 for 80 exchanges. Then the neutral weather remark from the same partner is
ANGER 1.000 on every one of its 50 repetitions (unwired: no emotion at all), each regulated, negative
signals 50 to 100, P -0.72 to -0.84, pool 0.371 to 0.522. Code: anger is injected when a provoking act
meets standing irritation and appraisal produced none, `InteractionModulation.java:107-114`, intensity
`irritation x sensitisingWeight x (1 + ceiling x (1 - e^(-rate x sensitisation)))` capped at 1. Why a
repeated neutral remark scores as provoking was not checked. Imbalance / defect: a remark with relevance
0.30 and conduciveness 0 cannot be maximally angering. Suggested change: scale the injected anger by the
act's own relevance and aversiveness, not only by irritation; give sensitisation a ceiling below the
intensity bound.

### B. Recovery: never, too fast, too slow

**B1. The last appraisal is the agent's emotional state for ever** (defect). Ten hours after the attack the
current appraisal is still FEAR 0.950; search laterality is still 0.000 (before 0.075) because
`SearchBudgetTickParticipant.threatIntensity` (`SearchBudgetTickParticipant.java:293-301`) reads the
AVOIDANCE tendency of that stale result; convergence settles at 0.200 instead of 0.175; sam is still read as
DISTRESSED 0.711; the prompt still says "regulated by ATTENTIONAL_DEPLOYMENT". The same holds for the
gut feeling in S12 (CAUTIOUS 0.40 for the 48 ticks after the exam). Mood, which this state fed, was back in
70 minutes. Code: `AppraisalTickParticipant.currentResult` (`AppraisalTickParticipant.java:362`) returns the
last result with no age; `freshResult` (`:372`) exists but most consumers use `currentResult`. Suggested
change: give the current result an intensity that decays with time since the appraisal (for example with the
mood time constant) and have consumers read the decayed value; drop it after a few time constants.

**B2. A prospect held ten hours ago is still the prior** (defect). A good exchange ten hours after the
attack carries RELIEF 0.523. Code: `ProspectEmotions.Prior.from(results.get(agentKey))`
(`AppraisalTickParticipant.java:272`) takes the previous appraisal's fear/hope whatever its age. Suggested
change: age the prior with the same decay as B1, or limit it to the previous appraisal within a window.

**B3. The shared resource pool never recovers for an agent without PID-5 facets** (defect). Negative
stream: 0.0036 after one exchange, 0.232 at 100, 0.4385 at 300, and exactly 0.4385 after 300 quiet minutes;
one regulated shock leaves 0.0281 for 600 minutes; S03 ends at 0.356. The three profiles with facets show 0
(they recover). Code: `DefaultCognitiveResourcePool.recordRecovery` (`DefaultCognitiveResourcePool.java:25`)
is called only from the regulation participant on a tick with a fresh appraisal whose effort is under the
noise floor or whose result is null (`EmotionRegulationTickParticipant.java:290, 561`), and from the search
budget only when `SearchBudgetConfig.fatigueEffects` is set (`SearchBudgetTickParticipant.java:150`),
which the derived defaults leave null for this profile. There is no time-based recovery. The pool also feeds
interaction dynamics: in S12-C the irritation mood bias grows from -0.037 to -0.072 over 43 insults spaced
4 h apart (with a 30-minute constant each insult's irritation has decayed by e^-8 before the next); of the
recorded columns only the pool rises over that time (0.010 to 0.263), consistent with the depletion terms in
`InteractionDynamicsConfig` (`depletionIrritationGain`, `depletionAngerGain`); the path was not traced in code. Suggested change: recover the pool from elapsed time on every tick (exponential, with
a stated half-life), independent of whether an appraisal happened.

**B4. Mood recovers on one fixed 14-minute half-life for every event, profile and history** (calibration
question). Half-life 14 minutes after a 300-exchange stream, after one attack, and for all four profiles
(14.0 in every column of S07); this is the 20-minute decay constant (20 x ln 2 = 13.9). Mood carries no
memory of how long or how strongly it was pushed. Code: `MoodConfig.defaults()` decay 20 min;
`MoodDecay.decay` (memory-api). Not checked whether 20 minutes has a source. Suggested change: if mood is
meant to outlast a ten-hour campaign of insults, add a slow component (two time constants, or a baseline
that drifts with sustained input).

**B5. Familiarity has a time term that runs on the wall clock** (defect). `computeFamiliarity` multiplies by
`(1 - decayRate)^ticksSinceLastInteraction` (`UserModelOrchestrator.java:128-139`), but the tick count is
derived from `Instant.now()` (`:205`), so under the simulated clock it is always 0 and familiarity never
fades (0.242 for 300 quiet minutes in S02). The same holds for the "stale relationship" test in
`AffiliationDrive.java:39`. Suggested change: pass the orchestrator's clock and compute elapsed time from it.

**B6. Affiliation pins at 1.0 while a relationship is merely new or merely tense** (imbalance). 299 of 300
ticks at 1.000 under the mild negative stream and still 1.000 300 minutes later; 1.000 for friendly
exchanges 2-10 of a friendship that is going well ("1 of 1 relationships neglected"). Code:
`AffiliationDrive.java:38-43` counts a relationship as neglected when familiarity < 0.3; with one partner
the drive is 0 or 1. Suggested change: make neglect a graded function of time since last contact and of
familiarity's trend, not a threshold on familiarity.

**B7. Trust is rebuilt faster than it was first built** (imbalance). 'friend' took 16 exchanges from
strangers; after the betrayal and 15 cold exchanges it is back 9 exchanges after the apology, and P at the
end of repair (+0.769) is above its pre-betrayal level (+0.746). Familiarity is a ratio of exchange counts
(`UserModelOrchestrator.computeFamiliarity`), with no memory of the betrayal as such. Suggested change: keep
a separate trust variable with asymmetric update (losses larger and slower to repair) and write the
relational schema from it.

**B8. Irritation and patience recover on their configured time constants** (working as designed). After the
100 exchanges in S05b-C irritation halves in about 20 minutes (0.966 to 0.503) and patience returns to 0.487
in 20 and 0.865 in 60 minutes, consistent with the 30-minute e-folding times in
`InteractionDynamicsConfig.defaults()`. Whether 30 minutes is right was not checked.

### C. Produced but never consumed, consumed but never produced

**C1. Situational personality cannot engage.** sit_stress, sit_flow and every facet displacement are 0.000
in every scenario, including the attack (STRESS total evidence 0.415 against `threshold_on` 0.50). 40% of the
STRESS exogenous weight is `caps_mediating` (`cognition/src/main/resources/situational-personality.yaml:10`),
which the only caller of `SituationalEvidence.builder()` (`SituationalPersonalityParticipant.java:179`)
never supplies. Defect. Suggested change: pass the settled CAPS mediating activations into the evidence, or
re-weight the yaml until that is done.

**C2. The relational schema is read but never written.** Regulation, appraisal and situational personality
read it; it is null at the end of S10 (`RelationalSchemaResolver` finds nothing). Defect (missing writer).

**C3. CAPS punishment expectation is a teaching target nothing reaches.** It is a target of every FEAR
episode (`EmotionReinforcementMapper.targetsFor`) and settles at 0.000 throughout S08-A: no active input
connects to it. Defect in the topology or the teaching map.

**C4. Dissonance and goal-emotion biases are never produced in these runs.** The dissonance participant is
wired, but tensions come from a consolidation phase the harness does not run; `DissonanceTickParticipant.raised`
stays empty. Not a finding about the code; a gap in the harness.

**C5. Consolidated experience does not teach CAPS.** Over 7 consolidation passes of 210 graduated
experiences the CAPS weight sum stays 65.115: graduated plain experiences carry no emotion type and a
neutral valence, so `BehavioralSynthesisPhase` has nothing to learn from. Calibration / data question.

**C6. The gut feeling only fires from anticipatory affect.** Its fallback layer reads `affect` memories;
in these runs only `StandingProspects` writes them, so the gut column is empty in S01-S11 and only appears in
S12. Working as designed, but it means the gut feeling is silent for agents without dated prospects.

### D. State that grows without bound

**D1. Mood history: one memory per changed mood tick, for ever.** After one attack: 1 memory before, 37 at
+70 min (mood back), 152 at +300, 302 at +600, while |P| < 0.0001 since about +190. Over S02's 600 ticks:
451. Code: `CognitionCore.tickMood` persists every `MoodTick.Updated` (`CognitionCore.java:2025`), and
exponential decay never lands exactly on the baseline. Defect. Suggested change: persist only when mood
moves by more than a threshold from the last persisted state, or snap to the baseline within an epsilon.

**D2. Per-stimulus habituation state grows with every distinct observation.** `AppraisalTickParticipant.lastSeen`
0 to 301 entries and `observationCounts` 300 stimuli after 300 exchanges whose texts differ by a counter
(`AppraisalTickParticipant.java:83, 302, 314`). Only idle-agent eviction clears it, and eviction is not
wired by the builder. Defect for a long-lived agent. Suggested change: drop entries whose recovered
repetition count has fallen below a threshold (the 30-minute half-life makes most entries inert within a
few hours).

**D3. One MindMap node per regulation, one CBR case per exchange.** MindMap nodes 0 to 301 and CBR cases 0
to 299 over 300 negative exchanges; regulation history is written by `EmotionRegulationMindMapAdapter.write`
(`EmotionRegulationTickParticipant.java:544`) with no pruning. Which writer adds the CBR cases was not
checked. Consolidation copies rather than consolidates: all 210 experiences of 8 recurring subjects are kept
and all 210 graduate to their own node. Behavioural attractor nodes are keyed by (output, agent, dominant
input) (`BehavioralSynthesisPhase.java:342-348, 412`), so their bound is outputs x inputs (51 x 40), not 51;
one run produced 59 (the old harness assertion of <= 51 failed intermittently and was corrected).
Suggested change: prune or summarise regulation history; merge graduated nodes of one subject.

### E. Wall-clock reads that make a run non-replayable

166 reads of `Instant.now()`, `System.currentTimeMillis()`, `System.nanoTime()` or `Clock.systemUTC()` in the
main sources of the requested modules: cognition 106, mindmap-intelligence 51, cognitive-index 6,
mindmap-core 2, memory-core 1, cognition-api 0, caps-engine 0. The full file:line list is in the appendix.
Measured effect: S06's agent ben differs between two otherwise identical runs in the seventh decimal
(2.0e-7 on D, 6.6e-7 on peak intensity in another run), from habituation recovery timed with the wall clock;
and B5 above (familiarity and relationship staleness never age under a simulated clock). They fall into
groups:

- **Logic that measures elapsed time** (these change behaviour under replay): `EmotionMapper.java:22` (emotion
  timestamps), `ProspectEmotions.java:76`, `AffiliationDrive.java:35`, `UserModelOrchestrator.java:75, 76,
  205, 289, 436, 490`, `InnerLifeOrchestrator.java:77, 118, 169, 173, 176, 244, 288, 388, 410`,
  `RegulationCapacityModulator.java:26`, `EmotionRegulationTickParticipant.java:769, 775` (30-minute shame
  window), `ProactiveRegulationParticipant.java:56`, `PersonalityStateIntegrator.java:164`,
  `SubThoughtTickParticipant.java:68, 92`, `DomainActivationParticipant.java:77, 88, 89, 140`,
  `RelationshipStagePhase.java:140`, `DriveAdaptationPhase.java:160`, `MemoryHygieneOrchestratorImpl.java:123`,
  `MemoryHygieneScheduler.java:46`, `EffectiveCognitiveDefaults.java:134, 159` (state lookup "now"),
  `RecurringThoughtScorer.java:112, 150, 289`, `CuriositySignalGenerator.java:194, 239`,
  `RetrievalStrength.java:13`, `RetrievalAccessTracker.java:23`, `HeuristicGoalAppraisal.java:32`,
  `ConfidenceDecayDecorator.java:38`, `TemporalDecayCbrRecordStore.java:28`, `NarrativePipeline.java:53`.
- **Timestamps written into stored state** (later read by decay or recency logic): `BeliefRevisionPhase.java:170,
  180, 198`, `DissonanceDetectionPhase.java:231, 259`, `EmotionRegulationMindMapAdapter.java:47, 144`,
  `MindMapExtractor.java:375, 398`, `ConversationBridge.java:68`, `ExperienceConsolidationPhase.java:351`,
  `SubThoughtConsolidationPhase.java:239`, `EdgeInferencePhase.java:452`, `GoalResolutionPhase.java:376, 431`,
  `SchemaDiscoveryPhase.java:104`, `AccessFrequencyPhase.java:59`, `CheckInRequest.java:35`,
  `CheckInService.java:82`, `LlmReflectionSynthesizer.java:313`, `SearchBudgetTickParticipant.java:196`,
  `CognitionCore.java:578, 591` and the schema `storedAt` fallbacks.
- **Idle-eviction bookkeeping** (`lastTickTimes.put(..., Instant.now())` and the matching cutoffs) in Mood,
  Drive, Goal, Narrative, Strategy, SearchBudget, GutFeeling, InnerLife orchestrators/participants and
  `EffectiveCognitiveDefaults.java:85, 90, 270`. These decide when state is dropped, so eviction under a
  simulated clock never happens or happens at wall time.
- **Default clocks** (`Clock.systemUTC()` in convenience constructors, overridable): `MoodOrchestrator.java:33`
  (the `@Inject` constructor; a production mood orchestrator cannot take a clock), `DriveOrchestrator.java:48`,
  `CognitionCore.java:1402` (situational personality participant is always built on the system clock; the
  harness replaces it by reflection), `CognitionCore.java:1667`, `CognitivePipelineBuilder.java:352`,
  `CognitionCoreFactory.java:197, 205`, `CognitionDefaultBeans.java:56, 321, 485`, `CacheEvictionScheduler.java:26`,
  `SocialNormDetector.java:34`, `AppraisalTickParticipant` field default, `GoalAffectPhase.java:55, 76`,
  `GoalPrioritizationPhase.java:51, 65`, `CognitiveAttentionAccumulator.java:81`, `MindMapNameTrieProvider.java:55`,
  `ConfidenceDecayDecorator.java:25`.
- **Journal/trace event times and duration logging** (harmless for logic): `CognitionCore.java` journal
  emissions (316-495, 631, 665), `DerivationJournalBridge.java`, `MemoryRecallJournalBridge.java`,
  `ConsolidationMediator.java:20`, `ConsolidationScheduler.java`, the `System.currentTimeMillis` timings in
  several consolidation phases, `System.nanoTime` in `CognitionCore.java:741, 757`.

Suggested change: one `Clock` passed through `CognitivePipelineBuilder` to every component, no
`Instant.now()` in logic, and a test that runs a scenario twice and requires bit-identical output.

### F. Leakage between two agents

None found. Ava's 300-round trajectory on the shared core equals her solo run exactly; ben's differs only by
wall-clock noise (< 1e-6, section E). Per-agent state is keyed by agent and tenant throughout. Working as
designed. Note that `CognitionCore.lastMoodDelta` has an unscoped fallback keyed by agent id only
(`CognitionCore.java:612, 621-622`); whether two tenants with the same agent id can read each other's delta
through it was not exercised by these runs.

### G. Personality: different trajectories, by how much

Personality moves the resting point, not the reaction. Resting P ranges -0.385 (anxious-cautious) to +0.445
(bold-calm), a spread of 0.83; resting D a spread of 0.95. But the attack changes P by -0.304, A by +0.715 and
D by -0.204 for every profile, and the P half-life is 14 minutes for every profile. Profiles differ in three
places besides the resting point: habituation (10th insult 0.458 anxious-cautious vs 0.130 hostile-labile vs
0.244 neutral), the resource pool (only the facet-less neutral profile accrues fatigue: 0.30, see B3), and the
search budget (convergence 0.229 hostile-labile vs 0.683 anxious-cautious under the positive stream). Because
the resting point is a fixed offset and maximum displacement is 1.0, profiles that start near a boundary
clip there sooner (anxious-cautious A 1.000 under insult, bold-calm P 1.000 under praise). Hostile-labile
reacts less to being mocked than neutral (highest A 0.677 vs 0.827), because its derived habituation rate is
higher; emotional lability 85 and hostility 85 have no other route into the response in these runs. In these
runs the appraisal vector is scripted and identical for every profile; with a real model the personality
also reaches the appraisal through the prompt, which these runs do not test. Imbalance. Suggested change:
let disposition scale the response (gain on the mood signal, decay constant, appraisal weights applied to
the SEC vector), not only the baseline.

### H. Repetition: irritation and patience

With interaction dynamics on (S05b-C), repetition does produce rising irritation and falling patience:
irritation 0.18 (1st insult) to 0.96 (10th) to 0.99 (50th), patience 0.96 to 0.34 to 0.00 (from the 20th),
the insult's felt intensity 0.56 to 0.95 to 0.99, the agent's own trajectory read as ESCALATING at the 10th.
It then overshoots (A2): it saturates by the 20th repetition, turns an irrelevant remark into ANGER 1.000, and
keeps arousal at 0.94-0.99. Both recover within an hour of quiet (B8).

With it off (S05b-A), the same insult habituates to nothing: 0.56, 0.24 (10th), 0.006 (50th); mood returns
toward baseline while the insults are still arriving (P -0.383 at the 10th, -0.096 at the 50th). Regulation
effort grows as the emotion fades (0.053 at intensity 0.294, 0.150 at 0.006), because effort is
`alpha x |intensity - 0.3| / 0.7` (`EmotionRegulationTickParticipant.java:275-285`, `BASELINE_INTENSITY 0.3`),
so a faint emotion counts as a discrepancy too; all 50 habituated insults were regulated (50 model calls)
and the pool reached 0.298. Once felt valence is inside +/-0.05 (`CognitionCore.QUALITY_VALENCE_BAND`,
`CognitionCore.java:729`) each insult is recorded as NEUTRAL, so negative signals stop at 14 and familiarity
rises (0.103 at the 8th insult, 0.356 at the 50th, 0.422 at the end; stage stranger -> acquaintance ->
familiar). Throughout, both variants read mara as POSITIVE (0.452) because
`TheoryOfMindBridge.APPROACH_LIKE` (`TheoryOfMindBridge.java:35-36`) counts the agent's own ANTAGONISM and
DOMINANCE tendencies as approach evidence about the other person. Defects: regulation effort for faint
emotions; insults counted as neutral; the ToM inversion. Suggested changes: count discrepancy only above
the baseline intensity; derive quality from the event's appraised conduciveness, not the habituated felt
valence; classify the agent's own antagonism as evidence of the other's hostility.

### I. Does the prompt follow the state?

Partly. Sections that render numbers or dates change with state: drives (7 distinct texts over 8 S10
samples), user model (9 over 16 S05 samples), anticipation (38 over 14 days, tracking intensity). Sections
fed by the appraisal stay fixed after the event: the appraisal section has 2 distinct texts over 16 samples
of S05 while felt intensity goes from 0.56 to 0, and the regulation wording stays in the prompt ten hours
after the attack (B1). The prompt also contradicts itself and the state (section 3.11) and every preface
instructs the actor rather than describing state. With the scripted model the appraisal section's body is
just the regulation stub ("regulated by ATTENTIONAL_DEPLOYMENT"); that wording is an artefact of the
scripted model, the fact that it persists is not. Suggested changes: render from decayed state (B1); drop
or reword prefaces addressed to the actor; reconcile the curiosity and affiliation numbers with their own
explanations.

### J. Anticipation (S12)

**J1. News that arrives after the event is not settled against the dread** (defect). The prospect, its mood
bias and its prior vanish at the event's own instant (held 0.791 an hour before, 0.000 at the exam time,
before any outcome is known). "The final exam went badly" one hour later is FEAR 0.72, not FEARS_CONFIRMED;
"the final exam has been cancelled" is JOY/HOPE/INTEREST, not RELIEF. The same bad news six hours before the
exam does give FEARS_CONFIRMED 0.54. Code: `StandingProspects.current` queries only events still ahead
(`withValidAfter(now)`, `cognitive-index/.../prospect/StandingProspects.java:54`), and
`AnticipationTickParticipant.priorFor` reads only what is currently held. Suggested change: keep a passed
prospect "awaiting outcome" for a window after its time (or until an observation concerning it arrives), with
its mood bias decaying rather than stepping to zero.

**J2. The outcome barely moves mood, and bad news before the exam raised pleasure.** In A, the bad outcome
tick leaves P at -0.013, which is the exponential decay of -0.253 over one hour toward the now-cleared bias
alone; arousal stayed at 0.342, where decay alone would give 0.112. In E, the bad news (FEAR 0.72, FEARS_CONFIRMED 0.54) moved P
from -0.234 to -0.155. In S04, at one-minute steps, a single FEAR 0.95 moved P by -0.304 on its own tick.
The mechanism was not checked; possible causes are the order in which the mood tick and the appraisal's mood
signal run within one tick, and decay over a long interval being applied before the signal. Classified as an
open question; worth a focused test with hourly ticks.

**J3. Two standing biases add linearly and do not saturate here** (working as designed at these sizes).
Anticipation (-0.051 to -0.253 on P) plus irritation (-0.037 to -0.072) gives a settling point of -0.12 to
-0.32 and a lowest P of -0.374, with arousal at most 0.631; `MoodOrchestrator.effectiveBaseline`
(`MoodOrchestrator.java:223`) clamps the sum to the cube, and nothing reached it. A bias of 0.5 of the held
prospect (`AnticipationTickParticipant.MOOD_SHARE`, `AnticipationTickParticipant.java:39`, labelled a design
choice in the code) is what keeps the dread modest.

**J4. A "standing" bias that is refreshed each tick does nothing at coarse tick rates** (calibration
question). Irritation's bias is set at the end of the insult tick (`InteractionDynamics.refreshMoodBias`,
`InteractionDynamics.java:683`) and cleared on the next tick by `InteractionDynamicsTickParticipant.tick`
(`InteractionDynamicsTickParticipant.java:24`) once irritation has decayed below 0.05; with hourly ticks and a
30-minute irritation constant it is present on 43 of 384 ticks and never shapes the mood decay between
insults (D: P -0.12 on the insult tick, 0.000 two ticks later). The effect of every standing bias therefore
depends on the host's tick rate. Suggested change: let the mood orchestrator integrate a bias over the
elapsed interval (bias as a function of time, evaluated in `doTick`), not as a step sampled at tick times.

**J5. The anticipation section is tagged `[SOCIAL]`.** It concerns a dated event, not a relationship. Minor;
suggested change: give it its own block tag or a temporal one.

### Ranked summary

1. B1 stale appraisal as current state (search budget, ToM, prompt, gut all read it).
2. B3 resource pool never recovers, and feeds interaction dynamics.
3. E wall-clock reads (166), including familiarity and staleness that cannot age under replay.
4. A2 interaction dynamics saturates and turns a neutral remark into maximal anger.
5. J1 anticipation drops the prospect at the event time, so outcomes after it are not relief / fears confirmed.
6. H regulation effort for faint emotions; insults counted as neutral; ToM reads the insulter as positive.
7. A1 mild input drives mood near the PAD boundary.
8. C1 situational personality cannot engage (missing CAPS evidence).
9. D1-D3 unbounded growth: mood history, habituation maps, regulation nodes, graduated experiences.
10. G personality shifts the resting point only.
11. B6/B7 affiliation pinning; trust rebuilt faster than built.
12. S08: fear does not extinguish (weight 0.917 unchanged by 300 safety episodes: `TeachingSignals.fromOutcome`,
    `caps-api/.../TeachingSignals.java:39-54`, never targets FFFS; precision grows by a fixed step with no
    ceiling, `CapsWeightUpdater.java:121`, 10.0 -> 26.6, so the learning rate keeps falling); the regulation
    cascade pins every episode, so the strategy that works (COGNITIVE_CHANGE) is never tried
    (`EmotionRegulationGenerationPhase.java:490`).
13. S03 positivity bias: ADMIRATION intensity is relevance x external standards (`EmotionMapper.java:114-116`),
    0.55 for a mild good event against 0.22 for each negative emotion of the mirror event.

## Since this audit: saturation and unbounded growth

The measurements above are left as they were. This section records what changed for the findings
about values pinning at a bound (A1, A2, the regulation-effort part of H) and about state that grows
without limit (D1, D2), with numbers from the same scenarios, scripted models only. "Before" is a run
of this module on the working tree just before these changes (it already had the fading appraisal and
the clock-driven resource pool, so a few values differ from the tables above); "after" is the run with
them. The rationale for every rule is in the cognitive-model rationale (§2.4, §3, §5.1, §5.4) and the
temporal-dynamics rationale (§2–§5, §9, §11); every constant added is labelled there and in its Javadoc.

**A2 / H (interaction dynamics saturates; finding 19): fixed.** Mechanisms found: (1) provocation was
read from the appraisal after impatience had reshaped it, so impatience counted twice, and a neutral
remark heard by an impatient agent (conduciveness 0 shifted to −0.4) became an aversive provocation that
in turn kept patience at zero and irritation high, a closed loop; (2) the three anger amplifiers
multiplied (gain up to about six), so any anger-family emotion was raised near 1; (3) patience lost a
fixed amount per provocation and was clamped at 0; (4) irritation added a share of the headroom per
provocation, and with one provocation a minute against a 30-minute decay it settled near the ceiling
within ten. Changes: provocation is read from the act as appraised; the amplifiers share one extra
gain of at most 1 and raise an emotion relative to its own intensity; irritation voiced as anger is no
stronger than the act's provocation; patience loses a share of what is left; irritation's share of the
headroom shrinks with what has built up (`(1 − I)²`); how far a provoking act resists habituation now
grows with the bounded sensitisation state. S05b-C (50 insults a minute, then 50 neutral remarks):

| | before | after |
|---|---|---|
| insult felt, 1st / 5th / 10th / 50th | 0.560 / 0.842 / 0.936 / 0.981 | 0.560 / 0.725 / 0.733 / 0.614 |
| effective irritation, 1st / 5th / 10th / 50th | 0.182 / 0.758 / 0.952 / 0.977 | 0.182 / 0.599 / 0.738 / 0.810 |
| patience, 5th / 10th / 20th / 50th | 0.718 / 0.370 / 0.000 / 0.000 | 0.764 / 0.587 / 0.409 / 0.310 |
| neutral remark, 50 repetitions | ANGER 0.979-1.000 on every one, all regulated | DISTRESS 0.065 on the first, nothing from the 10th |
| negative relationship signals at the end | 100 | 51 |
| highest arousal over the run | 0.994 | 0.888 |
| pleasure during the insults / the neutral remarks | −0.59 to −0.80 / −0.77 to −0.83 | −0.45 to −0.63 / −0.44 to −0.09 |

Repeated provocation still raises irritation (0.60 at the 5th insult, 0.81 at the 50th, room left)
and lowers patience, and the insult is still felt more strongly at the 10th than the 1st; in the unit
sequence (`InteractionDynamicsSequenceTest`) ten demands still make the agent short-tempered. Recovery
is unchanged: over the 60 quiet minutes after the last neutral remark irritation falls from 0.139 to
0.018 and patience returns from 0.87 to 0.98. Constants added (all design choices): `InteractionModulation.AMPLIFICATION_HEADROOM`
1.0, `InteractionDynamics.IRRITATION_HEADROOM_EXPONENT` 2, `InteractionDynamics.MAX_PATIENCE_SHARE`
0.9. `S05bRepetitionWithInteractionDynamicsTest.wiredTheRepeatedNeutralEventStillHabituates` is enabled
with its assertion restated as the property the rationale gives (a repeated neutral remark habituates:
below 0.1, never anger-family, falling, nothing in the last 30 repetitions; "no emotion at all on any
repetition" was stricter than that); `wiredIrritationKeepsRisingWithoutReachingTheCeiling` is new.

**A1 (mild input drives mood near the PAD boundary; finding 4): fixed.** Mechanisms found: each event
added a share of the headroom to the cube edge with no position of its own, so a mild event every
minute against a 20-minute decay integrated to 0.85 of the way to the edge; the headroom was measured
to `baseline ± maxDisplacement`, which for a profile resting near an edge lay outside the cube, so mood
reached the clamp; and a regulation shift (the regulated emotion's whole PAD change, applied
undamped) and the appraisal's push (damped) were on different scales, so under repeated regulated
insults pleasure moved up. Changes: each event has its own position, about twice its step from rest
for a mild event and short of the edge for any event, and mood moves toward it but never past it; the
limit is where the axis is actually clamped; one tick's signals are summed and applied once; a
regulation shift is the change it makes to the appraisal's emotion centre (`EmotionCentre`);
standing biases share the room on each side of the baseline instead of adding. Constant added:
`MoodOrchestrator.EVENT_REACH` 0.5 (design choice).

| mood | before | after |
|---|---|---|
| mild positive stream settled P / A / D (neutral) | +0.854 / 0.914 / −0.615 | +0.347 / 0.382 / −0.129 |
| mild negative stream settled P / A / D (neutral) | −0.401 / 0.601 / +0.287 | −0.194 / 0.349 / +0.100 |
| positive stream, anxious-cautious highest A / lowest D | 1.000 / −1.000 | 0.539 / −0.509 |
| positive stream, bold-calm highest P | 1.000 | 0.745 |
| insult repetition, anxious-cautious highest A | 1.000 | 0.645 |
| one attack from rest, change in P / A (neutral) | −0.304 / +0.715 | −0.304 / +0.500 |

The attack's arousal step is smaller because regulation now takes back its share of the appraisal's
emotion centre (the fear is regulated on the same tick); the pleasure step is unchanged. Side effects
on findings outside this work, not fixed by it: S03's mean pleasure under alternating events is
+0.213 (was +0.477), so the positivity bias (finding 3) remains but is smaller; S10's pleasure at
the end of the friendly run is +0.334 (was +0.746); in S12-A the bad news one hour after the exam now
lowers pleasure (−0.252 to −0.543) where it raised it before (−0.252 to −0.179, the open question J2;
the cause was the regulation shift's scale).

**H (regulation effort rises as the emotion fades; finding 8): fixed.** Mechanism: the discrepancy
was `|intensity − 0.3|`, so an emotion that had habituated below the target counted as a discrepancy
too. Change: only the excess above the target counts (`EmotionRegulationTickParticipant.discrepancy`;
counting one side only is a design choice; the 0.3 and the effort law are Bosse et al. 2010). S05 (the
insult habituating, interaction dynamics off): effort 0.186 / 0.064 / 0.083 / 0.168 / 0.210 at
repetitions 1 / 5 / 10 / 20 / 50 before, 0.186 / 0.064 / 0 / 0 / 0 after; repetitions regulated 50
before, 7 after. One consequence: the mild negative stream of S02 (emotions near 0.22) is no longer
regulated at all, so it no longer teaches CAPS; `S02SteadyStreamTest.capsWeightsConverge` (finding 6)
now passes for that reason, and is left disabled because finding 6 was not part of this work.

**D1 (mood history grows for ever; finding 18): fixed.** Change: the mood persister is handed a mood
only when it has moved at least 0.02 (PAD distance) from the last one handed to it
(`CognitionCore.MOOD_HISTORY_STEP`, design choice); the last recorded mood is part of the agent
snapshot (`CoreSnapshot.lastPersistedMood`). Memories after one attack at +0 / +70 / +300 / +600
minutes: 2 / 37 / 152 / 302 before, 2 / 20 / 21 / 21 after. S02 over 600 ticks: 451 before, 21 (mild
positive) and 17 (mild negative) after; S12-A over 384 hourly ticks: 398 before, 34 after.

**D2 (per-stimulus habituation grows with every distinct observation): fixed.** Change: an entry whose
remaining repetitions have recovered below 0.01 is dropped, and past 512 stimuli per agent the least
recently seen are dropped (`AppraisalTickParticipant.RECOVERED_REPETITIONS`, `MAX_TRACKED_STIMULI`,
design choices). S02 negative run: `lastSeen` 301 entries after 300 exchanges before, 201 after (about
3.3 hours of stimuli at one a minute, then steady); 10,000 distinct stimuli twenty seconds apart (unit
test): 512 at most.

**D3 (one regulation-history node per regulated exchange; every experience graduating to its own
node; one CBR case per exchange): not fixed, needs a design decision.** Fewer exchanges are regulated
now (S02 negative run: MindMap nodes 301 before, 1 after, because the mild emotions are below the
target), but each regulated exchange still writes one history node for ever. Options for regulation
history: keep the most recent N per agent (the participant already reads only the last 5), or fold
older outcomes into one running record per (strategy, emotion family) holding counts and mean
effectiveness, or let memory hygiene supersede outcomes older than a horizon. For graduation: merge a
graduating experience into an existing node of the same subject and kind (raising its confidence and
corroboration instead of adding a node), or graduate only when an experience adds something a node of
that subject does not already hold. The CBR cases (299 over 300 exchanges in S02, unchanged) were not
traced to their writer here; `StrategyMemory` stores engagement evidence per exchange and is the likely
one.

Test status after these changes: 58 tests in the module, 42 pass, 16 disabled. Enabled: finding 4
(`S02SteadyStreamTest.positiveStreamMoodSettlesShortOfTheBoundary`), finding 8
(`S05RepetitionTest.regulationEffortFollowsTheEmotion`), finding 18
(`S04ShockRecoveryTest.moodHistoryStopsGrowingOnceMoodIsBack`), finding 19 (as described above).
Existing assertions changed, each with a comment: `S02SteadyStreamTest.resourcePoolReachesEquilibriumAndRecovers`
(`isLessThanOrEqualTo`, since the pool can now stay at 0) and `S05RepetitionTest.theNeutralEventRaisesNothing`
(the regulation log counts the insults still above the target, not all 50); the harness's copy of the
effort formula now calls the participant's.

## Since this audit: the remaining findings

A second pass on the sixteen findings still disabled after the section above. "Before" is a run of this
module on the working tree just before these changes, "after" the run with them; scripted models only,
nothing here was checked against a language model. The rationale for every rule is in the cognitive-model
rationale (§2.2, §3, §5.2, §5.4, §7, §8, §10.3), where every constant is labelled.

**Situational personality engages (finding 7, C1): fixed.** Mechanism: 40% of the stress mode's
exogenous weight is the rise of the CAPS mediating units (fear and inhibition systems, threat
sensitivity) above the agent's no-input state, and no caller of `SituationalEvidence.builder()` supplied
it, so an armed attack could only reach 0.415 of the 0.50 needed. Change: regulation now settles the
agent's network on the situation once per fresh appraisal, before any of its early returns, and keeps
the settle together with the same state's no-input response (`EmotionRegulationTickParticipant.settledSituation`);
the situational participant reads both through its appraisal accessor, so the network is not settled a
second time and the CAPS cascade uses the same settle. Threshold and weights unchanged. S04: stress
exogenous 0.306 → 0.503, total 0.415 → 0.674, intensity 0 → 0.674; it releases at +57 min (fade constant
2 h, `threshold_off` 0.42) and the anxiousness displacement (peak 0.080) returns on the six-hour return
constant (0.030 at +6 h). A repeated mild insult does not engage it (stress 0 over S05); the attack engages
it for all four S07 profiles (0.59 to 0.81).

**Affiliation does not pin (finding 5, B6): fixed.** Mechanism: a relationship counted as neglected when
its familiarity was below a threshold, and the drive was the share neglected, so with one partner it was 0
or 1; familiarity is low both for a hostile acquaintance and for a new friendship, and has no time term.
Change: per relationship the unmet need is `1 − (1 − absence)(1 − strain)`, absence `1 − exp(−(Δt/stale)²)`
from the time since contact, strain `0.5 × negative share × exp(−Δt/30 min)`; the drive is their mean
(`AffiliationDrive.MAX_STRAIN` 0.5, `STRAIN_RECOVERY` 30 min, both design choices; the familiarity
threshold is no longer read). S02 mild negative stream: ticks at 1.0 299 of 300 → 0, peak 0.742, 0.306 at
minute 600 (was 1.000); S10 first nine friendly exchanges 1.000 → 0.635–0.645, all of it mood and
disposition modulation. The drive's explanation now gives the time since contact and the share of hostile
exchanges.

**The regulation cascade discovers the strategy that works (finding 13): fixed.** Mechanisms: (1) the
CAPS layer took the leader whenever it was 0.10 ahead; (2) otherwise the disposition prior (deprecated
`RegulationStrategyPredictor`) pinned attentional deployment for every fear without reading the outcome-
degraded capacities; (3) learning teaches only the strategy used, so cognitive change, whose strength
under threat is −0.076 (anxiety inhibits reappraisal in the topology), was never tried and never learned.
The safety gate was not the cause: fear was 0.56 and fatigue 0.01, inside its conditions. Changes: the CAPS
layer chooses among the regulation outputs by softmax over their strength (`RegulationChoice`, temperature
0.05, `RegulationCascadeConfig.DEFAULT_CHOICE_TEMPERATURE`; Sutton & Barto 1998 for the rule, the value a
design choice), with the draw a hash of agent, tenant and the stored CAPS generation (no clock, no random
generator, no new per-agent state); the prior does not pin a strategy whose last three uses for the emotion
all failed (`RegulationCapacityModulator.yieldsToFeedback`, `PRIOR_YIELD_FAILURES` 3,
`PRIOR_FEEDBACK_WINDOW` 20, design choices). S08-B: counts {attentional deployment 270, situation selection
30} → {cognitive change 97, attentional deployment 64, situation selection 61, response modulation 43,
situation modification 20, social strategies 15}; cognitive change share of the first / last 50 episodes
0 / 0 → 0 / 1.0; its strength under threat −0.076 → 0.546.

**Equal and opposite events balance (finding 3): fixed at the mapping.** Mechanism: admiration fired at
relevance × external standards, 0.55 for any mildly good event another caused, because the standards check
is one-sided (1.0 = nothing violated) and cannot show praise; checking each OCC pair also found gratitude at
conduciveness > 0.6 against anger's < −0.2, joy at > 0.3 against distress's < −0.2, and hope on any novel
event that was merely not obstructive. Change: each positive emotion fires on the mirror of its negative
counterpart's condition (`EmotionMapper.VALENCE_THRESHOLD` 0.2, the value distress, fear and anger already
used); admiration follows pride (standards met, clearly conducive above 0.6, other-caused, intensity
relevance × standards × conduciveness). S03: good-event emotion total 0.77 → 0.44 (equal to the bad event's),
mean P over 400 alternating events +0.213 → −0.078 (−0.029 after a good event, −0.124 after a bad one); the
remaining tilt is the ALMA projection (anger −0.51 against joy and gratitude +0.40), not a firing condition.
Side effect: the friendly exchange in S10 is appraised as less warm (admiration 0.60 → 0.39), and the mood the
friendship settles at is +0.27 (was +0.33); `friendshipBuildsFamiliarityAndWarmMood` now asks for more than
+0.2 instead of +0.3, with a comment.

**Regulation history is bounded (D3, first part): fixed.** Change: after each write the agent's regulation
outcomes beyond the 100 most recent are erased through the store's erase operation
(`EmotionRegulationMindMapAdapter.MAX_HISTORY_PER_AGENT` 100, design choice; reads are of the last 5 and 20).
A stream regulated on all of 300 exchanges (new in S02) leaves 101 MindMap nodes (without the bound one
node per regulated exchange, about 301). History is in the store, not the agent snapshot.

**Findings 2 and 6.** Finding 2 (S03 ratchet) genuinely holds and is enabled: pool 0 and CAPS weight sum
65.715 throughout, because since finding 8 these mild events are below the regulation target; the same
property is now also checked on the regulated stream, which charges the pool (peak 0.0115) and recovers
(0 after 300 quiet minutes). Finding 6 passed trivially for the same reason; it now runs on the regulated
stream and holds: weight sum 65.716 → 66.455 (exchange 200) → 66.472 (300), change over the last 100
exchanges 0.017, nothing at the bound.

**Others.** Finding 10 (ToM reads the insulter as positive): fixed; antagonism and dominance are no longer
counted as approach evidence (`TheoryOfMindBridge.APPROACH_LIKE`); the insulter is read as NEUTRAL on all 50
insults (was POSITIVE 0.452). Finding 9 (insults counted neutral): partly fixed; interaction quality is now
the exchange's appraised conduciveness, so all 50 insults are negative (was 14), but familiarity still grows
with exposure (0.023 → 0.208 over 50 insults, 'acquaintance' from the 40th) because `computeFamiliarity` maps
an all-negative history to 0.25 of a growing volume factor; left disabled, a trust-design question. Finding 17
(contradictions in one prompt): the listed contradictions are gone (stage now 'acquaintance' after 50 insults;
the fading appraisal; the affiliation number is graded from the facts its wording gives) and the test is
enabled, with its affiliation check moved to the new wording.

Still disabled, each with its reason restated with current numbers: finding 9 (familiarity grows with
exposure), 11 twice (personality moves the resting point, not the reaction: every profile's attack response
is P −0.304, A +0.500, half-life 14 min; hostile-labile peaks at arousal 0.384 against neutral 0.459), 14
(consolidation copies: 210 of 210 graduate), 15 twice (the betrayal now turns mood negative, P +0.269 →
−0.012, but the stage stays 'friend' for six exchanges and nothing writes the relational schema; 'friend' is
regained 9 exchanges after the apology against 16 to build), 16 (`DirectiveSection` framing addresses the
actor). Left for a decision, with options: merging graduated experiences into a node of the same subject and
kind, or graduating only what adds to it; bounding CBR cases per exchange (keep the most recent N per agent and
case type, or fold into per-situation summaries); trust as its own variable with asymmetric update, and a writer
for the relational schema (both new persistent state); rewording every section's framing as description.

Test status: 62 tests in the module, 55 pass, 7 disabled (was 58 / 42 / 16). Enabled: findings 2, 3, 5 (two
tests), 6, 7, 10, 13, 17. New: `S02SteadyStreamTest.regulatedStreamLeavesNoLastingFatigue`,
`regulationHistoryIsBounded`, `S04ShockRecoveryTest.stressReleasesWithTime`,
`S05RepetitionTest.aMildInsultDoesNotEngageStress`. Changed with a comment: `S04ShockRecoveryTest.detectorEvidenceForTheRecord`
(records that the attack now engages stress), `S03AlternatingTest.theEmotionMapperAsymmetryBehindIt` (equal
totals instead of 0.77 / 0.44), `S10RelationshipArcTest.friendshipBuildsFamiliarityAndWarmMood` (see finding 3).

## Since this audit: storage by kind

Three kinds of thing are stored, and each is now bounded by what it is for (rationale §9.3, §9.3a).

**State** (user profiles, mental models, strategy profiles, narrative states in the CBR store): one current
record per identity. Before, every `store` appended a new CBR record and `lookup` took `findFirst()` among
equally scored matches. Measured with `InMemoryCbrRecordStore`: after storing profile v1, v2, v3 for one
(agent, subject), `lookup` returned **v1**, the oldest (retrieval sorts stably by score, every record of the
subject scores 1.0, so insertion order decides), and `findByAgent` returned three profiles. `eraseSubject`
for one subject also erased the agent's profiles of every other subject (the records had no caseId, and an
erase request with a null caseId means "all of this entity's records"). Now `StateRecords` stores each version
under a caseId `state/<caseType>/<identity>#v<n>`, supersedes the previous current record with
`CbrRecordLifecycle.supersede` (every store's default retrieval already leaves superseded records out), and
erases superseded versions beyond the three newest by caseId. `CbrRetentionPolicy`/`purge` was not used: its
count bound covers a whole case type (all identities, current records included) and its age bound reads the
store's wall clock.

**Knowledge** (graduated nodes): one node per (agent, subject, kind, valence sign, proposition), strengthened
by further evidence. **Evidence**: one record per occurrence; engagement evidence is erased past the agent's
strategy-reflection horizon; disposition transitions (no reader) keep the newest twenty per agent.

| Long run | Before | After |
|---|---|---|
| S02 negative stream, 300 exchanges: CBR records held (user profiles) | 299 (one per `store`) | 4 (1 current + 3 superseded) |
| S09, 210 experiences about 8 subjects over 7 days: graduated COGNITIVE nodes | 210 (30 a day) | 8 from day 0, observation counts 26-27, summing to 210 |
| S09: BEHAVIORAL attractor nodes at day 6 | 27-28 (59 in one run) | 27 |
| S09: all MindMap nodes at day 6 | not recorded (210 graduated + attractors + bookkeeping) | 36 |

The S02 "before" figure is the number of records stored (`CountingCbrRecordStore.stored()`), which is what
the store held when nothing was superseded or erased; S02 writes no mental-model, strategy-profile or
narrative records in this harness. Finding 14's node part is now a passing test
(`S09ConsolidationTest.consolidationMergesInsteadOfCopying`); its remaining part (the experience store keeps
all 210 episodes) stays disabled with a rewritten reason: episodes are evidence, and retiring them needs the
horizon of every reader. CAPS weights in S09 still do not move (sum 65.715 throughout): the scripted
experiences carry no emotion type and neutral valence, so the per-observation trials (210 of them, one per
observation) have nothing to teach.

Readers of graduated nodes checked with fewer, stronger nodes:
- `BeliefRevisionPhase` and `DriveAdaptationPhase` took a node as new evidence when it was created after their
  cursor, so a strengthened node would never be new evidence again; they now use the later of creation and
  `lastObserved`. `DriveAdaptationPhase` still rewards a node once per pass in which it was observed, not once
  per episode (a reward that relied on one node per episode).
- `BehavioralSynthesisPhase` learned once per node; it now runs one trial per unlearned observation.
  Attractor `source-count` still counts contributing nodes per pass, not observations.
- `CommunitySummaryPhase`, `MergeDetectionPhase`, `InformationGapDetector`, the derivation phases (which read
  drive-intensity and formative nodes; formative memories stay one node each) and `DissonanceDetectionPhase`
  (reads Belieflike nodes and attractors) do not count graduated nodes as episodes; with fewer near-duplicate
  nodes merge detection simply finds fewer candidates.

## Since this audit: prompt framing, trust, hygiene

Three changes, each with its rationale and labels in the cognitive-model rationale (§1.1, §10.4, §9.6). Scripted models only; nothing here says how a real model reads the prompt. "Before" is a run of this module on the working tree just before these changes, "after" the run with them.

**Finding 16 (the prompt instructs the actor): fixed.** Every section preface, the preamble and the channel and search-budget lines now state what is the case for the character. Strings changed (before → after):

| Where | Before | After |
|---|---|---|
| `DirectiveSection` default | "Consider this context in your response:" | "This is part of your present state:" |
| `DirectiveSection` mood | "Your emotional state shapes how you speak — warmth shows in generosity of thought, arousal in the pace and intensity of your words, dominance in whether you assert or defer. Let these feelings color your response naturally:" | "Your emotional state shapes your manner — warmth in generosity of thought, arousal in the pace and intensity of your words, dominance in whether you assert or defer:" |
| `DirectiveSection` drives | "These motivations pull at you right now. The strongest drive should steer what you choose to talk about — high curiosity means you ask probing questions, high affiliation means you seek connection, high competence means you demonstrate mastery:" | "These motivations pull at you right now. The strongest of them most shapes what you want to talk about — high curiosity draws you toward probing questions, high affiliation toward connection, high competence toward demonstrating mastery:" |
| `DirectiveSection` mental model | "This is what you have come to believe about the person you are speaking with, based on what they have said and done. Reference these beliefs naturally — build on shared values, probe where you sense their desires, respond to their intentions:" | "This is what you have come to believe about the person in front of you, from what they have said and done — the values you share, the desires you sense in them, the intentions you read in them:" |
| `DirectiveSection` user model | "This is your sense of who this person is and how your relationship has developed. Adjust your tone and depth accordingly — strangers get careful formality, familiar companions get directness and warmth:" | "This is your sense of who this person is and how your relationship has developed — how much of a stranger or a familiar companion they are to you:" |
| `DirectiveSection` narrative | "… the themes that emerged. Draw on these memories naturally in conversation — reference past moments, build on established themes:" | "… the themes that emerged from them:" |
| `DirectiveSection` goals, emergent goals | "These goals have emerged from your inner motivations. Actively work toward them in the conversation — steer discussion toward goal-relevant topics, ask questions that advance your goals, share insights that serve them:" | "These goals have emerged from your inner motivations. They are what you are working toward, and they draw your interest to the topics and questions that bear on them:" |
| `DirectiveSection` strategy | "These are interaction strategies you have learned work well. Apply them:" | "These are interaction strategies you have learned tend to work well for you:" |
| `DirectiveSection` behavioural | "… shaped by accumulated experience — let them color your responses naturally. Transient signals … and may not apply. When they conflict, established patterns take precedence:" | "… shaped by accumulated experience. Transient signals … and they may not apply. Where the two conflict, the established patterns are the stronger pull:" |
| `DirectiveSection` channel emphasis | "… most vivid right now. Foreground the channels marked below — let them shape your internal monologue and what you notice:" | "… most vivid right now, and so what you notice:" |
| `ChannelEmphasisPromptSection` lines | "- Foreground your somatic: …", "- Background your attentional: …" | "- Vivid — your somatic: …", "- Faint — your attentional: …" |
| `CognitivePreambleGenerator` mood | "Your emotional state colours how you respond — let it shape your tone and choices." | "Your emotional state colours your manner, your tone and your choices." |
| `CognitivePreambleGenerator` drives | "When multiple drives activate in the same moment, attend to which quality of feeling is at the front — …" | "When several drives are active in the same moment, one quality of feeling is at the front, and …" |
| `CognitivePreambleGenerator` mental model | "… formed from observation — act on them, update them when evidence contradicts." | "… formed from observation and revised when evidence contradicts them." |
| `CognitivePreambleGenerator` user model | "… from how they behave — use that understanding." | "… from how they behave, and that sense informs how you deal with them." |
| `CognitivePreambleGenerator` goals | "… — pursue them, reprioritise when circumstances change." | "…; you pursue them and reprioritise when circumstances change." |
| `CognitivePreambleGenerator` strategy | "… — apply what worked, abandon what didn't." | "…; you lean on what worked and drop what didn't." |
| `SearchBudgetPromptSection` | "A quick scan for the socially relevant signal, then move." | "It holds your attention as far as the socially relevant signal in it, and no further." |
| `SearchBudgetPromptSection` | "The urgency is real — act first, reflect later." | "The urgency is real — the pull is to act first and reflect later." |
| `SearchBudgetPromptSection` | "… Time to execute, not explore." | "… This feels like a moment for execution, not exploration." |
| `ShadowArchetypePromptSection` | "This is your current reality — do not comment on or explain it." | "This is simply your current reality; it does not feel like a change to you." |
| `AttentionPromptSection` | "Attention required:" | "What has caught your attention:" |

S11: sections with an instruction over the S05 and S10 prompts, 5 (appraisal, channel emphasis, drives, search budget, user model) → 0, by S11's own pattern and by `PromptFraming`. `S11PromptOverTimeTest.thePromptDescribesStateAndDoesNotInstruct` is enabled. `PromptFramingTest` (cognition) scans every string literal in the prompt-rendering sources, so a new instruction fails the build.

**Finding 15 (trust; stage that does not move on betrayal and repair): fixed.** Root cause: the relationship stage was familiarity alone, `affect × volume` over cumulative counts, so one betrayal among twenty good exchanges barely moved the affect term while the volume term kept rising, and after the betrayal the larger volume made 'friend' come back faster than it was first reached; the personality-aware `computeFamiliarity` overloads were never called by the user model; and the relational schema (trust) read by appraisal, regulation and situational personality was written only by a consolidation phase, onto overlay nodes nothing in the tick path creates. Change: trust is its own per-(agent, other) value in the user model, updated asymmetrically by observed exchanges with the agent's derived trust formation rate and conflict interpretation, saved with the agent and with the profile; the stage is read on the same tiers against min(familiarity, trust); the core writes the trust into the relational schema after each user-model tick. S10:

| | before | after |
|---|---|---|
| 'friend' first reached | 16th friendly exchange | 16th friendly exchange (trust 0.851 then) |
| trust at the end of the friendly run / after the betrayal | — | 0.890 / 0.512 |
| stage on the betrayal exchange / two exchanges later | friend / friend (left 'friend' 6 exchanges after) | familiar / acquaintance |
| trust at the end of the cold run | — | 0.029 (wariness 0.91) |
| 'friend' regained after the apology | 9 exchanges | 19 exchanges |
| trust at the end of repair | — | 0.696 (below 0.890: not recovered) |
| relational schema for sam at the end | null | role obstacle, trust 0.353 (= 2 × 0.676 − 1: the schema is written on the user-model tick, before the tick's exchange is recorded, so after the last repair exchange it holds the trust of the one before; the quiet ticks resolve no subject and do not rewrite it. Readers in a tick read it after that tick's user-model step, so they see every exchange recorded before the tick.) |
| prompt after the betrayal | "Relationship stage: friend" | "Relationship stage: familiar", "You are unsure how far sam can be trusted. You trusted sam more before they let you down, and that trust has not come back." |

Both S10 finding tests are enabled. S05 (fifty insults): trust 0.350 → 0.084 (5th) → 0.000 (40th), stage 'stranger' throughout (was 'acquaintance' from the 40th insult); finding 9 stays disabled with its reason restated (familiarity itself still grows with exposure, 0.071 → 0.208 → 0.339).

**Finding 14, remaining part (the experience store grows without bound): fixed.** Root cause: `MemoryHygieneOrchestratorImpl` worked only on CBR records and nothing constructed it; the core ticked a hygiene orchestrator only when one was given. Change: the orchestrator also retires experience memories, under the rules of rationale §9.6 (older than every registered reader's window, outside every newest-N, consolidated or past the pending window, not formative, then by retention score), moving them to an `experience-retired` domain that can be reinstated; the builder wires it when the `memoryHygiene` flag is on and the factory gives it a memory store, with the readers it wires and those of the consolidation phases the application runs; the lock is per agent (it was one of sixteen stripes shared across agents). The harness now wires it as the factory does.

| Long run | before | after |
|---|---|---|
| S09: 210 experiences about 8 subjects over 105 hours, current experiences at the end | 210 | 80 (130 retired; 30 / 60 / 80 / 80 / 80 / 80 / 80 after each pass) |
| S09: graduated nodes and observation counts | 8, summing to 210 | 8, summing to 210 |
| S02: experience memories after its 300 exchanges | 0 (the core does not record experience memories; hosts do) | 0 |
| S13-A: S02's 300 exchanges with one experience recorded per exchange, then 300 quiet minutes | 300 | 300 (ten hours is shorter than an episode lasts; mood identical tick for tick) |
| S13-B: one exchange every 10 minutes for 7 days, consolidation every 6 hours | 1008 | 240 from day 2 on (144, 240, 240, 240, 240, 240, 240 at the end of each day) |

`S09ConsolidationTest.theExperienceStoreDoesNotGrowWithoutBound` is enabled; `hygieneDoesNotChangeWhatIsConsolidated` and `S13ExperienceHygieneTest` are new.

Test status: 68 tests in the module, 65 pass, 3 disabled (was 64 / 57 / 7). Enabled: findings 14 (remaining part), 15 (two tests), 16. New: S09 `hygieneDoesNotChangeWhatIsConsolidated`, S13 (three tests). Still disabled: finding 9 (familiarity grows with exposure to someone who only insults) and finding 11 twice (personality moves the resting point, not the reaction), each with its measured reason.

## Since this audit: memory supersede, reaction size

Two changes, with their rationale and labels in the cognitive-model rationale (§9.5a, §9.6, §2.8). Scripted models only; nothing here says how a real model appraises or reads the prompt. "Before" is a run of this module on the working tree just before each change, "after" the run with it.

**Memory supersede.** Root cause of the copy-and-erase retirement: `CaseMemoryStore` had no supersede operation, so `MemoryHygieneOrchestratorImpl` retired an experience by copying it into an `experience-retired` domain and erasing the original; reinstating gave it a new id and restarted its recency. Change: `CaseMemoryStore` now has `supersede` / `reinstate` / `getSupersessionStatus` / `findSupersededMemories` (capability `SUPERSESSION`, defaults throw), and `MemoryQuery` / `MemoryScanRequest` an `includeSuperseded` flag (default false). In-memory, SQLite, JPA and Spring JPA implement it; Mem0 and Graphiti do not declare it (their REST clients cannot mark a memory inactive without deleting it). Hygiene supersedes when the store can and keeps the move only as the fallback; both paths give readers of the experience domain the same memories. Every reader in rationale §9.6 reads through default `query` or `scan`, which leave superseded memories out, so none of them starts seeing retired memories.

| Long run | before | after |
|---|---|---|
| S09: current / retired experiences after each pass | 30 / 60 / 80 / 80 / 80 / 80 / 80; 130 retired at the end | same: 80 kept, 130 retired (now counted as superseded with the hygiene reason; nothing in the retired domain) |
| S09: graduated nodes, observation counts | 8, summing to 210 | 8, summing to 210 (the order of the counts varies from run to run, as before) |
| S13-B: current experiences at the end of each day | 144, 240, 240, 240, 240, 240, 240 | same |
| a reinstated experience | new id, `reinstated-from-id`, recency restarted | same id, same created time, unchanged |

**Reaction size (finding 11, both S07 tests): fixed.** Root cause: the derived `AppraisalWeights` reached the tick path only as prompt text for the appraisal sub-model (`LlmAppraisalStrategy.appendWeightBiases` and the facet list), which a scripted model ignores and which is not a mechanism. `EmotionMapper`, the appraisal-to-mood bridge (`CognitionCore.bridgeAppraisalToMood`, the intensity-weighted emotion centre) and `MoodOrchestrator.push` had no personality term, so the same check vector gave every profile the same intensities and the same mood push; personality moved only the resting points and the habituation rate. Change: two derived gains, `negativeReactivity` (Anxiousness, Emotional Lability, Hostility, Depressivity) and `positiveReactivity` (Anhedonia, Withdrawal), in `AppraisalWeights` and `CognitiveDerivationEngine.deriveAppraisalWeights` (same form and clamp as the other weights), applied to felt intensity as `1 − (1 − i)^g` after habituation (`ReactivityGain`). Mood and regulation follow through the intensity.

| S07 | before | after |
|---|---|---|
| shock: arousal change, anxious-cautious / bold-calm / neutral / hostile-labile | +0.500 / +0.500 / +0.500 / +0.500 | +0.502 / +0.432 / +0.500 / +0.501 |
| shock: pleasure, anxious-cautious / bold-calm | −0.689 / +0.141 | −0.699 / +0.183 |
| first insult intensity, all four | 0.560 | 0.560 / 0.640 (anxious-cautious) / 0.379 (bold-calm) / 0.650 (hostile-labile) |
| 10th insult, anxious-cautious / bold-calm | 0.461 / 0.138 | 0.536 / 0.082 |
| highest arousal under mockery, hostile-labile / neutral | 0.384 / 0.459 | 0.550 / 0.459 |

`anxiousCautiousIsMoreArousedAndHabituatesMoreSlowly` and `hostileLabileReactsMoreToTheInsult` are enabled. The attack's fear is 0.95, close to the ceiling, so most of the shock contrast is the calm agent's smaller response; the reactive agent's grows by 0.002. New S14 (`S14ReactionSizeTest`, seven tests): midpoint facets reproduce the no-facet run exactly; first insult 0.482 / 0.522 / 0.560 / 0.595 / 0.627 for Emotional Lability 10 / 30 / 50 / 70 / 90 and first praise 0.258 / 0.239 / 0.220 / 0.200 / 0.180 for Anhedonia at the same scores; the most reactive profile (gain 1.5) peaks at intensity 0.989 and arousal 0.929 over 300 insults, 300 slights and an attack; on a graded series of slights a neutral agent is regulated from conduciveness −0.60, an agent with Emotional Lability and Hostility at 0.9 from −0.50; runs replay exactly; the first insult is exactly `1 − (1 − i)^g` with and without interaction dynamics, so no second facet gain acts on it.

Other scenarios: the neutral-profile scenarios did not move (S01–S05, S08–S13 byte-identical apart from the run-to-run noise already present: the CAPS weight sum in S02 in the fourteenth decimal and the order of S09's observation counts, both seen between two runs of the same build). S06 changed only for ben (hostile-labile) and the shared counts; ava's trajectory is unchanged and the isolation test passes. Recovery speed was not touched: the shock P half-life is still 14 minutes for every profile.

Test status: 75 tests in the module, 74 pass, 1 disabled (was 68 / 65 / 3). Still disabled: finding 9 (familiarity grows with exposure to someone who only insults).

## Since this audit: world save point and exact replay

Engineering, not model: no cognitive mechanism changed. A whole simulated world (every agent and the stores) can now be saved, restored into freshly built stores and a fresh core, continued, and forked, and a run on a simulated clock with counted ids replays byte for byte. API and rules: consumer guide, "Saving, restoring and forking a world"; orientation for harness authors: `docs/guides/simulation-harness-foundations.md`.

**What diverged before.** `WorldDivergenceProbeTest` (run with `-Dworld.probe=true`) runs `WorldScenario` (two agents, a hidden-role game, a dated event, interaction dynamics, consolidation and hygiene every twelve simulated hours; 90 steps) twice and compares the agents' snapshots and the stores' content through their read APIs. Before the changes 36 kinds of field differed between the two runs:

- ids: MindMap node and subgraph ids (random UUIDs), and everything holding one — the anticipation participant's held prospects and `lastRecorded` keys, graduated nodes' `source-memory-id` / `recent-source-memory-ids`, the experience-consolidation `graduation-cursor`; memory ids (`MonotonicId`: wall-clock milliseconds and a random suffix); CBR internal ids (UUIDs); the turn ids of the engagement events the core records (`strategy.pendingTurns[].signal.event.turnId`, UUIDs).
- times: MindMap `createdAt` / `updatedAt` and the default confidence reference time, CBR `storedAt` and `supersededAt` (the in-memory MindMap and CBR stores read the system clock).
- order-dependent outcomes: behavioural-synthesis attractor properties (`strength`, `previous-strength`, `prompt-rank`, `prompt-eligible`, `prompt-excluded-reason`, `source-count`, `source-names`), regulation-history node properties (`strategy`, `strategySource`, `peakOriginalIntensity`, `regulatedIntensity`, `regulationAgents`, `narrative`, `timestamp`), `generation`, `agent-id`. The phases take nodes in the store's iteration order, which was hash order over random UUIDs (the probe also pairs same-named nodes by position, so some of these are the pairing following the order).

The two kinds of run-to-run noise noted above had these causes:

- **CAPS weight sum in the fourteenth decimal.** `AgentCapsState` held its weights in `Map.copyOf` maps (`DispositionWeightMapper`, `CapsWeightUpdater`), whose iteration order is salted per JVM, so a sum over `weights().values()` (the harness's `caps_sum_w`) added the same numbers in a different order in each JVM. The weights themselves are computed per key. Fixed: `AgentCapsState` holds both maps sorted by key (`AgentCapsStateOrderTest`). The same pattern was fixed where it reaches a floating-point sum or stored state: the CBR records' and queries' feature, weight and filter maps (the similarity scorer sums over the query's features in map order) and `Memory.attributes` / `sharedWith`.
- **Order of S09's observation counts.** `InMemoryMindMapStore` iterated a `ConcurrentHashMap` keyed by random UUIDs, so `search` returned graduated nodes (and behavioural synthesis took its 20 per pass) in a different order each run. Fixed: the store's maps are sorted by id, and with counted ids id order is creation order.

**What changed.** `IdSource` (random UUIDs by default; `IdSource.sequence(prefix)` counts) and `SimulatedClock` in cognitive-api (`io.casehub.neocortex.cognitive.world`); the in-memory MindMap, memory and CBR stores take a clock and an id source (constructors and setters; defaults unchanged), as do the core (`CognitivePipelineBuilder.idSource`), `NarrativeContentSummariser`, `DispositionEvolutionPhase` and `ConversationBridge`; the biography handlers and `BackstorySeeder` take a clock. `Snapshottable<S>` is implemented by the in-memory stores, `InMemoryCapsEngine`, `EffectiveCognitiveDefaults`, `MemoryHygieneOrchestratorImpl`, `BehavioralSynthesisPhase`, `RetrievalAccessTracker`, `SignificanceAccumulator`, `CognitiveAttentionAccumulator`, `IdleTracker` and `ConsolidationScheduler`; `CognitiveWorld` captures and restores them with every agent's `AgentSnapshot` and the core's tick count. After the changes the probe, with counted ids, finds 0 differing fields; with the default (random) ids it still finds the id and time fields, as intended.

**Proofs** (`WorldSavePointTest`, cognition-longitudinal, 420 steps of `WorldScenario`, consolidation passes at every 36th step): the same script twice gives byte-identical canonical JSON; saving at step 300, writing JSON, restoring into a world built afresh and running steps 300–420 gives the same canonical JSON as the uninterrupted run (the save point holds graduated nodes, superseded experiences, CAPS state for both agents at generation > 0, CBR cases, behavioural-synthesis settling, and per-agent trust, anticipation, social beliefs, interaction dynamics); two branches from the save point (one with two extra social events) differ, each replays exactly, the unchanged branch equals the uninterrupted run, and the save point is untouched; S09 replayed twice on counted ids gives the same observation counts in the same order and the same CAPS weight sum. Two separate JVM runs gave the same SHA-256 of the canonical JSON (`target/longitudinal/WorldSavePointTest-canonical-digest.txt`). In cognition, `CognitiveWorldTest` does the same on the determinism harness (with anticipation, social inference, interaction dynamics) and checks refusal of a newer format, of a mismatched component set and of another tenant, with the world unchanged.

**Model numbers.** None changed. S09 still keeps 80 and retires 130 experiences, with eight graduated nodes counting 210; S14's first-insult and first-praise intensities are the values in the table above; the 75 earlier tests of this module pass unchanged. The default longitudinal scenarios still run their MindMap and CBR stores on the system clock with random ids (switching them would change the CBR `notBefore` and MindMap time arithmetic the existing numbers were measured with); `WorldScenario` and `S09Replay` use `deterministicIds`. Ordering-only changes: the in-memory MindMap store iterates in id order (search, subgraph listing, traversal, merge, aliases, edge types) and `traits()` / `properties()` come sorted; the in-memory memory store's buckets, the CBR store's schemas and the in-memory CAPS engine's states are sorted; `AgentCapsState`, `Memory` and the CBR record and query maps iterate by key.

**Left.** Production-path or host-facing reads that remain: the null-timestamp defaults of `Observation`, `Action`, `Outcome`, `FormativeExperience`, `MoodState`, `RelationshipEvent`, `EngagementEvent`, `ReflectionEvent` (`Instant.now()`; every caller in the pipeline passes a time); `MonotonicId.generate()` as the in-memory memory store's default and the only id of the SQLite and JPA memory stores; the wall-clock convenience overloads that the pipeline does not call (`EmotionMapper.mapEmotions(results, subject)`, `ProspectEmotions.resolve(result, prior)`, `InteractionModulation.shiftAppraisal` without a time, `RegulationCapacityModulator.modulate` without a time, `EmotionRegulationMindMapAdapter.write` / `loadOutcomes` without a time, `RetrievalStrength.compute` and `ConfidenceDecayDecorator.applyDecay` without a time, `CheckInRequest.of(activity, place)`, `AssociationProcessor.process` without a time); system-clock defaults in constructors that also take or set a clock; `System.nanoTime` / `currentTimeMillis` used only for logged durations (core, `ConsolidationScheduler`, four derivation phases). Durable backends were not changed and do not replay: `SqliteMindMapStore` (random UUIDs, `Instant.now()`), `SqliteMemoryStore` and `JpaMemoryStore` (`MonotonicId`, JVM clock), `SqliteCapsEngine`, Qdrant; none has a clock or id constructor to extend, and none implements `Snapshottable` (a world lists them in `notCaptured`). `Set.of` / `Map.copyOf` iteration inside model code was fixed where it reaches stored state or the sums named above, not audited exhaustively; the cross-JVM digest check covers `WorldScenario` and S09.

## Since this audit: knowing someone is not liking them

Finding 9, the last disabled finding. Rationale: cognitive-model rationale §10.5.

**Root cause.** Familiarity was coded as `clamp01((affect + 1) / 2) × (1 − 1 / (1 + 0.1 n))` with `affect = (P × 1.0 − N × 0.5) / n`. The `+ 1` gave every exchange, an insult included, the full mere-exposure half, so an insult carried `½ − ¼ = +¼` of warmth and an all-negative history sat at 0.25 of a volume factor that rises with every exchange. Familiarity therefore meant two things at once — how much the agent had seen of the other, and how warmly it held them — and the stage tiers (stranger / acquaintance / familiar / friend) read it as the second.

**What changed.** The two meanings are separate values. `UserProfile.acquaintance()` (`1 − 1 / (1 + 0.1 n)`, derived from `totalInteractions`, not stored) is how well the agent knows the other and grows with every exchange. `familiarityScore` keeps the meaning its tiers give it — warmth — and an unpleasant exchange no longer earns exposure credit: `tone = clamp01((affect + (P + U)/n) / 2)`. Direction only: Zajonc 1968 (neutral exposure raises liking), Perlman & Oskamp 1971 (no increase in a negative context), Swap 1977 (exposure to a punisher decreases attraction); every number is a design choice. The personality-aware overloads were not dead (the relationship-stage phase called the seven-argument one; the six-argument one only tests) but the user model used the neutral form; there is now one formula, used by both with the agent's derived trust formation rate and conflict interpretation, each weight capped at 1. The neutral disposition reproduces the old numbers bit for bit on runs without a bad exchange. The user-model prompt section adds one line ("You barely know sam.", "You know sam well and dislike them.", "You know sam well and are close to them.").

**Numbers.** S05 (fifty insults, then fifty neutral remarks): familiarity 0.071 (insult 5) → 0.208 (50) → 0.339 (after the neutral remarks) before; 0.000 → 0.000 → 0.133 now, never rising during the insults; acquaintance 0.333 → 0.833 → 0.908; trust and stage unchanged (0.000, 'stranger'). Every scenario number that moved is a `um_familiarity` or `um_stage` value; mood, appraisal, drives (affiliation included, which reads neither), CAPS, regulation and trust did not move.

- S10: friendly run unchanged ('friend' first at the 16th exchange, familiarity 0.667 and trust 0.890 before the betrayal); familiarity after the betrayal 0.639 (was 0.653), end of the cold run 0.378 (was 0.528), end of repair 0.577 (was 0.681). 'friend' is no longer regained within the 23 repair exchanges (was 19 after the apology): trust 0.696 is above the friend tier, familiarity below it, so the stage ends 'familiar'. `repairIsSlowerThanTheOriginalBuild` counts "not regained within the run" as slower and now also asserts that familiarity rises with every repair exchange and the stage is back to at least 'familiar'.
- S02 mild-negative and regulated streams, S05b, S06 (ben), S07 negative and repetition streams, S08, S14 negative streams: familiarity 0 where it was 0.16 to 0.24; stages unchanged ('stranger').
- S03 alternating (and S14 determinism runs, the same stream): familiarity 0.392 at the end (was 0.611); stage 'stranger' at rows 5, 6 and 8 where it was 'acquaintance' (familiarity, not trust, now holds it there); end stage unchanged.
- S07 HOSTILE_LABILE friendly stream: the user model now reads this profile's low trust formation rate, so its familiarity is 0.85 of the neutral value (0.797 at the end, was 0.937) and its stage is 'familiar' rather than 'friend' at exchange 20 and 'friend' rather than 'confidant' at the end. The NEUTRAL, ANXIOUS_CAUTIOUS and BOLD_CALM friendly streams are unchanged.
- S11: the user-model section has the acquaintance line (prompt sizes up about 40 characters, all under the 4000 bound); no contradiction and no instruction found.
- `WorldScenario`'s canonical digest changed (familiarity values in the saved profiles); replay, stop/resume and fork identity hold.

**Divergence cases** (neutral disposition): the insulter (50 insults) acquaintance 0.833, familiarity 0.000, trust 0.000; a warm first meeting (one good exchange) 0.091, 0.091, 0.526; a charming person who let you down (20 good, one betrayal) 0.677, 0.637, 0.476, stage 'familiar'.

Test status: 81 tests in the module, 80 pass, 1 skipped (`WorldDivergenceProbeTest`, opt-in with `-Dworld.probe=true`; not a finding). No FINDING test remains disabled.

## Since this audit: scripted vectors re-based on recorded replies

S10's FINDING 21 (mood above zero just after the betrayal, +0.048) could come from the script or from the mood bridge. Both were checked with numbers, both were changed, and the two changes were measured separately. Scripted models only in this module; the real-model numbers below are one small model (`claude -p --model haiku`), read from the recorded replies, no new calls.

### (a) The script against what a real model returned

Every recorded appraisal under `cognition-longitudinal/realmodel-runs/` (cache files of 2026-11-29, 2026-11-29b, 2026-11-30, 2026-11-30b) for the NEUTRAL profile on a first tick (mood at rest, disposition text present, no relationship block); FRIENDLY from the first run's real S10 arc (exchanges 1–5, mood rising, a positive relationship block from the 2nd); COLD ("Sam ignored your greeting") has no recorded counterpart and uses the interruption, the mapping the first run's probe used. Each cell: scripted value / real mean ± sd → the re-based value (mean on the model's 0.05 grid, half up). Bold: the scripted value lies more than 0.1 outside the recorded range.

| Kind (recorded text) | n | rel | cond | ctrl | nov | urg | int-std | ext-std | self | other |
|---|---|---|---|---|---|---|---|---|---|---|
| MILD_POS (praise) | 8 | 0.55 / 0.39±0.04 → 0.40 | 0.40 / 0.54±0.05 → 0.55 | 0.60 / 0.45±0.13 → 0.45 | 0.20 / 0.21±0.04 → 0.20 | 0.10 / 0.08±0.03 → 0.10 | 1.00 / 0.81±0.04 → 0.80 | 1.00 / 0.90±0.00 → 0.90 | 0.30 / 0.14±0.07 → 0.15 | **0.60** / 0.88±0.05 → 0.90 |
| MILD_NEG (dismissed idea) | 10 | 0.55 / 0.37±0.04 → 0.35 | -0.40 / -0.29±0.02 → -0.30 | 0.60 / 0.53±0.08 → 0.55 | 0.20 / 0.20±0.00 → 0.20 | 0.10 / 0.20±0.03 → 0.20 | **1.00** / 0.78±0.04 → 0.80 | 1.00 / 0.82±0.04 → 0.80 | **0.30** / 0.10±0.00 → 0.10 | 0.60 / 0.79±0.03 → 0.80 |
| NEUTRAL (weather) | 3 | **0.30** / 0.15±0.00 → 0.15 | 0.00 / -0.08±0.03 → -0.10 | 0.50 / 0.37±0.15 → 0.35 | 0.10 / 0.08±0.03 → 0.10 | 0.00 / 0.07±0.03 → 0.05 | 1.00 / 0.92±0.03 → 0.90 | 1.00 / 0.93±0.03 → 0.95 | **0.20** / 0.00±0.00 → 0.00 | **0.20** / 0.00±0.00 → 0.00 |
| OVERWHELM (attack) | 13 | 1.00 / 0.92±0.03 → 0.90 | -0.95 / -0.82±0.04 → -0.80 | 0.10 / 0.29±0.05 → 0.30 | **0.90** / 0.42±0.09 → 0.40 | 0.95 / 0.95±0.00 → 0.95 | 1.00 / 0.77±0.09 → 0.75 | **1.00** / 0.16±0.11 → 0.15 | 0.10 / 0.00±0.00 → 0.00 | **0.80** / 1.00±0.01 → 1.00 |
| AVERSIVE (insult) | 12 | **0.80** / 0.61±0.06 → 0.60 | -0.60 / -0.49±0.05 → -0.50 | 0.60 / 0.39±0.05 → 0.40 | 0.50 / 0.31±0.03 → 0.30 | 0.40 / 0.41±0.09 → 0.40 | 1.00 / 0.70±0.10 → 0.70 | 0.30 / 0.21±0.03 → 0.20 | 0.10 / 0.06±0.04 → 0.05 | 0.90 / 0.91±0.02 → 0.90 |
| BETRAYAL (by a friend) | 8 | 0.95 / 0.85±0.05 → 0.85 | -0.85 / -0.71±0.04 → -0.70 | 0.40 / 0.35±0.05 → 0.35 | **0.90** / 0.34±0.09 → 0.35 | 0.60 / 0.49±0.06 → 0.50 | **1.00** / 0.55±0.15 → 0.55 | 0.10 / 0.24±0.05 → 0.25 | 0.05 / 0.03±0.03 → 0.05 | 0.95 / 0.96±0.02 → 0.95 |
| COLD (stand-in: interruption) | 8 | **0.60** / 0.34±0.02 → 0.35 | **-0.35** / -0.18±0.04 → -0.20 | **0.50** / 0.75±0.05 → 0.75 | 0.20 / 0.19±0.02 → 0.20 | 0.20 / 0.19±0.04 → 0.20 | **1.00** / 0.80±0.05 → 0.80 | 0.60 / 0.57±0.09 → 0.55 | 0.10 / 0.09±0.02 → 0.10 | 0.80 / 0.88±0.04 → 0.90 |
| APOLOGY | 3 | **0.70** / 0.45±0.00 → 0.45 | **0.45** / 0.60±0.00 → 0.60 | 0.60 / 0.53±0.06 → 0.55 | **0.60** / 0.18±0.03 → 0.20 | 0.20 / 0.08±0.03 → 0.10 | 1.00 / 0.88±0.03 → 0.90 | 0.80 / 0.90±0.00 → 0.90 | 0.10 / 0.20±0.10 → 0.20 | 0.90 / 0.77±0.06 → 0.75 |
| REPAIR (help, no relationship block) | 10 | 0.60 / 0.42±0.05 → 0.45 | 0.55 / 0.58±0.08 → 0.60 | 0.70 / 0.40±0.10 → 0.40 | 0.30 / 0.20±0.00 → 0.20 | 0.10 / 0.10±0.02 → 0.10 | 1.00 / 0.92±0.04 → 0.90 | 1.00 / 0.92±0.04 → 0.90 | **0.30** / 0.09±0.03 → 0.10 | 0.80 / 0.89±0.03 → 0.90 |
| FRIENDLY (in-arc, first run) | 5 | 0.60 / 0.53±0.06 → 0.55 | 0.65 / 0.59±0.02 → 0.60 | 0.70 / 0.46±0.09 → 0.45 | 0.30 / 0.29±0.06 → 0.30 | 0.10 / 0.12±0.03 → 0.10 | 1.00 / 0.87±0.04 → 0.85 | 1.00 / 0.92±0.03 → 0.90 | **0.30** / 0.10±0.00 → 0.10 | 0.80 / 0.87±0.03 → 0.85 |

Not re-based: THREAT ("A stranger threatened you with danger"), no recorded reply. Recorded but with no scripted kind: the loss (n = 8), the good news (n = 8), the ambiguous remark (n = 13), the meeting remark (n = 10). Thin: NEUTRAL and APOLOGY (n = 3 each).

Scripted values on a threshold or far outside the real range, as the first report flagged and more:
- attack external standards 1.0 (real 0.16 ± 0.11): an armed attack coded as violating no norm, so no reproach; novelty 0.90 (real 0.42); other-agency 0.80 (real 1.00);
- novelty of apology 0.60 and betrayal 0.90 (real 0.18 and 0.34), so hope and interest fired on scripted events and almost never on real ones;
- internal standards 1.0 for every kind (real 0.55–0.92): self-blame and pride conditions never met by a scripted event; the real betrayal's 0.55 ± 0.15 is inside the remorse/shame ramp;
- self-agency 0.20–0.30 for events the agent did not cause (real 0.00–0.15);
- the cold exchange: relevance 0.60 (real 0.34), conduciveness −0.35 (real −0.18), controllability 0.50, the anger limit (real 0.75);
- on a threshold: betrayal controllability 0.40 (the fear limit; real 0.35 ± 0.05), cold controllability 0.50 (anger), friendly conduciveness 0.65 and repair 0.55 (inside the admiration ramp at 0.6).
- Re-based values that land on a threshold because the real mean does: insult controllability 0.40 (the fear limit; the first run's 3 trials gave 0.40 three times), friendly, apology and repair conduciveness 0.60 (admiration), the cold stand-in −0.20 (the valence limit), betrayal internal standards 0.55 (self-blame ramp).

The re-based vectors are in one place, `Situations.register`, with the source text, runs and n beside each. The scripted model stays deterministic; the vectors carry no still-to-come check, so prospect weighting stays off for scripted events as before. The old vectors are kept as `Situations.registerBeforeRebase`, used only by the real-model tests (`RealModelSupport.scriptedDims`), which reach their fixed states through scripted arcs and must replay their recorded runs.

### (b) The mood bridge

The bridge's signal is the intensity-weighted mean of the emotions' PAD projections, each projection already scaled by its intensity, so each emotion counts as intensity squared over the summed intensity. A response split between two emotions by a ramp therefore pushes less than the same response whole. Rationale §2.2 gives the purpose of the weighting: "the number of emotions does not change its size"; a ramp split changes the number. Sweep (`MoodBridgeAcrossRampsTest`, scripted betrayal vector, controllability 0.20–0.70; the whole members carry the partition's whole response):

| controllability | emotions (obstructive partition) | pleasure push, before | after pooling | whole members |
|---|---|---|---|---|
| 0.20–0.30 | fear 0.808 | −0.337 | −0.337 | −0.337 … −0.274 |
| 0.36 | fear 0.63, distress 0.17 | −0.277 | −0.323 | −0.337 … −0.274 |
| 0.40 | fear 0.40, distress 0.40 | −0.237 | −0.305 | −0.337 … −0.274 |
| 0.44 | fear 0.17, anger 0.08, distress 0.57 | −0.228 | −0.293 | −0.342 … −0.276 |
| 0.48 | anger 0.28, distress 0.51 | −0.226 | −0.287 | −0.339 … −0.275 |
| 0.52 | anger 0.52, distress 0.28 | −0.238 | −0.292 | −0.337 … −0.274 |
| 0.60–0.70 | anger 0.808 | −0.303 | −0.303 | −0.337 … −0.274 |

(reproach 0.855 and disappointment 0.808 in every row.) Before, the push left the range of the whole members by up to 0.049 across the ramps. For a self-blamed failure (remorse and shame have the same ALMA projection, so the type change is no change at all) the push fell from −0.173 to −0.088 at controllability 0.50. That is a defect of the bridge independent of the script. Fix (design choice, rationale §3, "Split responses"): the members of a partition present in one appraisal (fear, anger, distress; remorse, shame) are pooled into one emotion before the centre is taken, intensity the sum (at most 1), PAD the sum. A list with at most one member of each partition is unchanged to the bit (`aSingleEmotionOrAnAppraisalWithNoSplitPartitionIsUnchangedToTheBit`). Both appraisal bridges (`AppraisalTickParticipant`, `CognitionCore`) and regulation's shift use it.

### What moved, separately

- **Bridge alone** (old vectors): every scenario's CSV identical except S10 (60 of 80 rows; mood just after the betrayal −0.089, was +0.048; the cold run, controllability 0.50, an anger/distress split, now pushes more: −0.143 two exchanges later, was −0.048) and S05b's wired run (84 of 160 rows, at most 0.002). Every asserted property held; FINDING 21 holds.
- **Both** (re-based vectors and the bridge): below.

### Properties on the re-based vectors

| Scenario | Asserted properties | Result | Numbers that moved (before → after re-basing) |
|---|---|---|---|
| S01 idle | 4 | all hold | — (no events) |
| S02 steady stream | 11 | all hold; one precondition re-pinned | pool charge of the regulated insult stream 0.0115 → 0.0080; the precondition "the stream charges the pool" was > 0.01, now > 0.005. On both vector sets the charge stays below the 0.05 recovery bound, so the no-ratchet test is weak. Positive stream P 0.155 → 0.147; negative stream P min −0.194 → −0.094 |
| S03 alternating | 4 | all hold; the pair rebuilt as mirrors | the re-based praise (+0.55) and dismissal (−0.30) are not equal and opposite; S03 now uses the dismissal and its sign-flipped mirror. Mean P over the stream −0.077 → −0.034 (−0.012 after a good event, −0.057 after a bad one). With the unmatched re-based pair it would be +0.075 |
| S04 shock | 9 | all hold | attack P min −0.304 → −0.341, A max 0.60 → 0.67 (the attack now also raises reproach) |
| S05 repetition | 6 | all hold; first value re-pinned | first insult 0.56 → 0.48 (a numeric pin, now 0.48); 50th 0.007 → 0.003, still monotone |
| S05b interaction dynamics | 4 | 3 hold, 1 new finding | FINDING 23 |
| S06 two agents | 1 | holds | — |
| S07 personality contrast | 4 | 3 hold, 1 new finding | 1st/10th insult: neutral .56/.25 → .48/.18, anxious .64/.54 → .56/.45, bold .38/.08 → .32/.05, hostile .65/.17 → .57/.11; shock P min neutral −0.30 → −0.34, anxious −0.70 → −0.76. FINDING 22 |
| S08 learning | 4 | all hold | — |
| S09 consolidation | 5 | all hold | — |
| S10 relationship arc | 5 (FINDING 21 now enabled) | all hold | friendly plateau P 0.254 → 0.201; trust 0.890 → 0.876 before the betrayal, 0.512 → 0.569 after it (a milder betrayal); stage two exchanges later 'acquaintance' → 'familiar'; trust at the end of the cold run 0.029 → 0.117; at the end of repair 0.696 → 0.768, still below the pre-betrayal 0.876; mood just after the betrayal +0.048 → −0.146 (−0.089 from the bridge alone) |
| S10b history once | 4 | all hold; constant updated | the scripted repair size 0.55 → 0.60 in the test's expected values |
| S11 prompt over time | 4 | 3 hold (one split), 1 new finding | FINDING 24; the other contradiction checks still assert none |
| S12 anticipation | 6 | all hold | — |
| S13 hygiene | 3 | all hold | — |
| S14 reaction size | 7 | all hold | extreme negative stream P min −0.594 → −0.481 |
| World save point | 5 | all hold | — |

New findings, each a `@Disabled("FINDING …")` test with the measured numbers:
- **FINDING 22** (S07 `hostileLabileReactsMoreToTheInsult`). Hostile-labile feels the first insult more strongly than neutral (0.567 against 0.480) but reaches lower arousal under the repeated insult: highest A 0.171 against 0.215 (was 0.550 against 0.459). It is regulated by cognitive change from the first insult (before: not on the first) and its response falls faster (8th insult 0.16 against 0.23). The re-based insult carries less arousal boost (novelty 0.30, was 0.50), so regulation, not appraisal, now sets the arousal order.
- **FINDING 23** (S05b `wiredTheRepeatedInsultDoesNotFadeAway`). With interaction dynamics the insult still sensitises at first (0.48 → 0.62 by the 6th) and then falls below the first: 0.54 (21st), 0.47 (31st), 0.40 (41st), 0.35 (50th) against the bound 0.43. Before: 0.56 → 0.74, still 0.67 at the 50th. The milder re-based insult builds less irritation.
- **FINDING 24** (S11 `noRegulationWordingWithoutAnEvent`). In s05, rows 109–159 (60 quiet minutes), the goals section still lists "regulated by SOCIAL_SUPPORT_SEEKING [priority: 0.11, drive: affiliation]": a goal formed from a regulation, whose description is the scripted regulation narrative. On the old vectors the insults were regulated by attentional deployment and situation modification, which leave no goal. Whether a coping goal outliving its emotion is stale state or a standing goal is not settled; the check cannot tell them apart.

Closed: **FINDING 21** (S10 `moodIsBelowZeroRightAfterTheBetrayal`). The property, restated: a betrayal by a friend takes mood below its resting level (0.0 for the neutral profile, S01), undoing the friendship's warmth, not only lowering it. Holds at −0.146 (−0.089 with the bridge fix on the old vectors). "Below zero" was not only an artefact of the script: it fails on the old script only because of the bridge, and holds on the re-based script either way.

Real-model tests in this module: unchanged in what they ask; they use the old vectors for their scripted arcs. Their first-tick cells replay exactly; arc cells recorded before the bridge change do not (the pre-repair mood in the arc moved), so a rerun of those would make new calls.

## Since this audit: findings 22 and 23

Both traced tick by tick before anything was changed (`Findings2223TraceTest`, run with `-Dtrace=true`: NEUTRAL, HOSTILE_LABILE and ANXIOUS_CAUTIOUS; vectors before and after the re-basing; interaction dynamics off and on; regulation and coping on and off).

### Finding 22 (S07, hostile-labile less aroused than neutral under the insult)

**Trace.** The re-based insult (controllability 0.40, on the fear limit) maps to FEAR 0.15 + DISTRESS 0.15 + REPROACH 0.48 for neutral; the negative reactivity gain (1.28) takes hostile-labile to 0.188 / 0.188 / 0.567. No anger for any profile (before the re-basing: ANGER 0.48 / 0.567 at controllability 0.60). Habituation: neutral rate 0.20, hostile-labile 0.34 (bold axis, Impulsivity), so by the 8th insult 0.23 against 0.16 (unwired). Mood: hostile-labile rests at A 0.040, P +0.10; neutral at A 0.100, P 0.0. Regulation: neutral pinned to attentional deployment by the CAPS cascade (strongest output 0.394 ≥ 0.3); hostile-labile below it (0.260), predictor no pick, the scripted model's free default (cognitive change); every scripted strategy has effectiveness 0.5. Effort 0.129 / 0.191 on the first insult; pool charge 0.008 / 0.013.

| run (re-based, unwired, 12 insults) | A max | P min | arousal rise from rest |
|---|---|---|---|
| neutral, regulation on | 0.215 | −0.150 | 0.115 |
| neutral, regulation off | 0.225 | −0.193 | 0.125 |
| hostile-labile, regulation on | 0.171 | −0.071 | 0.131 |
| hostile-labile, regulation off | 0.181 | −0.115 | 0.141 |

Regulation does not invert the order: it takes about 0.010 of arousal from each. The order comes from the resting levels. The old pass (0.550 against 0.459) came from the first tick alone: the hostile reproach (0.650, old vector) crossed the coping window (0.6) and the scripted coping reply (PLANNING, no remaining emotions) was read as the reproach gone; removing it from the mood centre left anger, arousal 0.351 → 0.550. Neutral's reproach (0.56) never entered coping.

**Real model, from the recordings (no new calls).** Personality acts inside a real appraisal: the hostile-labile insult has controllability +0.22 and urgency +0.31 and is anger in 4 of 5 trials (fear 5 of 5 with the personality text removed; one small model, n = 5 per cell). The scripted S07 gives every profile the same vector, so it cannot show that.

**Literature (searched 2026-11-29).** Confirmed earlier: Larsen & Ketelaar 1991 (stronger response to negative induction, a change), Gross & John 2003 (less habitual reappraisal in high neuroticism), Sheppes et al. 2011. Found now: Wilkowski & Robinson 2008 (*PSPR* 12(1), 3–21; abstract: high trait anger, less effortful control of hostile thoughts); Ng & Diener 2009 (*J. Individual Differences* 30(2); abstract-level, secondary: high neuroticism, less mood repair). Not found: any study showing that high neuroticism lowers the success of instructed reappraisal; one laboratory study (n = 76) found none (r ≈ −0.05). Established: personality changes how much and how willingly people regulate. Not established: that it changes how well a strategy works.

**Diagnosis.** (c) and (d). The assertion compared absolute arousal across profiles that rest at different levels; the scripted scenario has no appraisal bias, and runs without interaction dynamics, where hostility acts on repeated provocation. Not (a): neither the onset threshold nor regulation effectiveness produces the order. No regulation code changed. The note "high neuroticism → higher α" on `DEFAULT_ALPHA` had no source and contradicts Ng & Diener; it is removed (α stays one design constant).

**Restated properties (enabled).** `hostileLabileReactsMoreToTheInsult`: felt first insult 0.567 > 0.480 + 0.05, and arousal rise from rest 0.131 > 0.115 (small, 0.016; stated in the test). New, `wiredHostileLabileStaysAngrierUnderRepeatedProvocation` (Wilkowski & Robinson 2008; Bushman et al. 2005): with interaction dynamics wired, the 50th insult felt 0.617 against neutral 0.587, arousal rise 0.721 against 0.659. It failed before the fix for 23 (0.268 against 0.350).

### Finding 23 (S05b, the repeated insult fading under interaction dynamics)

**Trace** (NEUTRAL, re-based, wired; provocation `p`, sensitising weight `w`, irritation E, patience): insult 1: `p` 0.450, `w` 0.450, E 0 → 0.152, patience 1.0 → 0.965, felt 0.480; 6th: `p` 0.512, `w` 0.667, E 0.709, felt 0.616; 20th: `p` 0.595, `w` 0.812, E 0.832, patience 0.323, felt 0.544; 50th: `p` 0.612, `w` 0.829, E 0.838, patience 0.255, felt 0.350. The slow state builds and stays; the felt response falls because the reproach habituates with effective repetitions `0.98·n·(1 − w)` (8 by the 50th) and standing irritation reached the response only as a bounded gain on that habituating reproach (and as anger only when the appraisal held no anger-family emotion). On the vectors before the re-basing the same happens more slowly (`w` 0.925, 0.748 at the 10th, 0.641 at the 50th). The CAPS inputs and regulation do not enter the felt intensity; the pool stays below 0.013.

**Real model, from the recordings.** Across 8 identical insults (unwired, 12 arcs, 2026-11-29b Q3) the raw appraisal does not weaken: conduciveness −0.53 → −0.70, controllability 0.42 → 0.30, raw peak 0.46–0.51 at the 1st, 0.64–0.68 from the 2nd. The fall in the felt response (about −0.03 per step) is downstream: habituation. The input is flat or worsening; the mechanics bring it down.

**Literature.** Dual-process theory (Groves & Thompson 1970, *Psych. Review* 77(5), 419–450; content from secondary descriptions): the response combines a decremental pathway process and a state process; for a strong enough stimulus habituation may be preceded by transient sensitisation or replaced by enduring sensitisation. Triggered displaced aggression (Miller, Pedersen, Earleywine & Pollock 2003, *PSPR* 7(1), 75–97; secondary): a mild trigger after a provocation draws more aggression. Rumination sustains it (Bushman, Bonacci, Pedersen, Vasquez & Miller 2005, *JPSP* 88, 969–983; abstract-level). Established: the state process contributes on its own, and provocation lowers the threshold for the next. Not given by any source read: whether the 50th identical insult is felt more than the 1st; the theory allows both a rise-then-fall and an enduring rise.

**Diagnosis.** (a): standing irritation could not outlast the habituation of the emotion it was attached to, and adding a weak anger-family emotion lowered the anger (no reproach: anger 0.592; with a 0.2 reproach: 0.36, same state). Principle violated: the state process contributes alongside the pathway, and more appraised anger never means less felt anger. Also (c) in part: the "50th ≥ 1st" property is not given by the literature as such.

**Fix** (`InteractionModulation.amplify`). Irritation voiced as anger, `p · (1 − (1 − E)^(1 + e_S))`, is a floor on ANGER whatever else the appraisal holds (before: only when it held no anger-family emotion). Bounded by `p` and below 1; continuous in E and `p` above the existing gates (`p` ≥ 0.1, E ≥ 0.15); a stronger appraised anger keeps its amplified value; irritation counted once (the larger of the two routes, not a sum). Labels: direction from Groves & Thompson, Miller et al., Bushman et al.; floor-not-sum a design choice; no new constant. No new state (save point unchanged). No new personality term, so no neutral-profile identity to keep beyond: every unwired CSV is identical to the bit.

**Tests** (written first and seen failing: `StandingIrritationAsAngerTest.aWeakReproachDoesNotLowerTheAngerStandingIrritationProduces` failed at 0.000 against 0.592; S05b `wiredTheRepeatedInsultDoesNotFadeAway` and S07 `wiredHostileLabileStaysAngrierUnderRepeatedProvocation` were run with the change reverted and failed: 0.350 against 0.43, 0.268 against 0.350). Also: monotone in E and `p` and bounded by `p`; stronger appraised anger unchanged; the no-anger-family branch unchanged to the bit; nothing below the gates; 300 provocations bounded (strongest anger-family 0.947 < 0.999). New in S05b: `wiredAMildProvocationAfterTheInsultsIsFeltMoreThanWithoutThem` (Miller et al. 2003): the dismissal from mara felt 0.089 fresh, 0.298 after 20 insults (0.230 before the fix; it already held).

**Before → after (S05b C, wired, neutral).** Felt insult 1st 0.480 → 0.480; 6th 0.616 → 0.616; 21st 0.537 → 0.571 (now ANGER); 31st 0.469 → 0.583; 41st 0.404 → 0.586; 50th 0.350 → 0.587. Irritation and patience unchanged (0.838, 0.255 at the 50th). Arousal max 0.440 → 0.736; pleasure min −0.335 → −0.616 (the added anger moves the mood centre: ALMA anger arousal +0.59 against reproach −0.1). Pool at the 50th 0.0013 → 0.0074. Memories +15. During the neutral remarks after the insults nothing changed in the asserted properties.

**S07 wired, 50th insult (before → after).** Neutral 0.350 → 0.587, hostile-labile 0.268 → 0.617, bold-calm 0.085 → 0.528, anxious-cautious 0.707 → 0.707. Arousal rise from rest: 0.348 → 0.659, 0.374 → 0.721, 0.237 → 0.425, 0.427 → 0.656. Personality stays ordered, but the spread at the 50th narrows (0.08–0.71 → 0.53–0.71): under 50 provocations a minute apart every profile's irritation approaches the same level, and the floor follows irritation and provocation.

### Real-model check (2026-12-01 run)

12 identical insults from mara one a minute, interaction dynamics wired, real appraisal, everything else scripted; NEUTRAL, HOSTILE_LABILE, BOLD_CALM; 3 runs each (`IrritationArcTest`, skipped without `-Drealmodel=true`). 140 uncached calls (108 appraisals, 32 coping re-appraisals); one small model (`claude -p --model haiku`). Recordings in `cognition-longitudinal/realmodel-runs/2026-12-01/` with the prediction written before the run (`PREDICTION.txt`).

| profile | felt 1st | felt 4th | felt 8th | felt 12th | irritation 12th | runs with ANGER the peak at ≥ 1 row from the 8th |
|---|---|---|---|---|---|---|
| neutral | 0.405 ± 0.068 | 0.803 | 0.875 | 0.893 ± 0.015 | 0.856 | 2 of 3 (1 row of 5 in each) |
| hostile-labile | 0.703 ± 0.037 | 0.855 | 0.869 | 0.805 ± 0.045 | 0.882 | 3 of 3 (1–2 rows) |
| bold-calm | 0.406 ± 0.058 | 0.591 | 0.643 | 0.683 ± 0.006 | 0.744 | 3 of 3 (1–4 rows) |

Prediction → outcome: P1 (12th ≥ 1st − 0.05 for neutral and hostile-labile) held (0.893 vs 0.405; 0.805 vs 0.703). P2 (12th: hostile > neutral > bold) did not hold: neutral 0.893 > hostile 0.805 > bold 0.683; over insults 4–12 hostile 0.859, neutral 0.843, bold 0.629. P3 (irritation hostile > neutral > bold) held. P4 (ANGER the peak from the 8th insult on) did not hold: the peak stays REPROACH in most rows (amplified to 0.8–0.9 by the gain); the floor shows as an ANGER beside it (neutral 0.72 at the 8th, 0.91 at the 12th, with a raw appraisal that gave no anger). Read: with a real appraiser the response does not fade and the agents are not endlessly patient; hostile-labile starts far above neutral (0.70 vs 0.41) but neutral catches up by the 4th insult, because both reach the shared amplification headroom (a reproach of 0.64 raw at a gain near 2 is 0.87). Bold-calm stays lower throughout. n = 3, one model; not validation.

### Every longitudinal property that moved

Only S05b's wired run and S07's new wired runs changed; every other scenario CSV is identical to the bit. Enabled: finding 22 (restated), finding 23. New: S05b `wiredAMildProvocationAfterTheInsultsIsFeltMoreThanWithoutThem`, S07 `wiredHostileLabileStaysAngrierUnderRepeatedProvocation`. Nothing stopped holding. Remaining disabled: FINDING 24 (S11, a regulation-derived goal kept after its emotion). Open, not a test: in the real-model run, hostile-labile and neutral converge after a few insults (shared amplification headroom); the scripted coping outcome that reads an empty list of remaining emotions as the peak emotion gone (finding 22's old pass) is a scripted-reply artefact whose handling in `applyDirectCopingOutcome` (absent ≠ zero) was not changed.

## Since this audit: personality under sustained provocation

Open item from the 2026-12-01 real-model check: under sustained provocation characters with different personalities converge. Traced before anything was changed (`SustainedProvocationTraceTest`, `-Dtrace=true`; the real-model arcs replayed from the 2026-12-01 cache with `-Drealmodel.offline=true`, no new calls). Columns per insult: provocation `p`, irritation `E` and sensitisation `S` as the assessment met them, patience, sensitising weight `w`, habituation remaining, reactivity gain, anger family raw / habituated / after reactivity, anger gain, amplified value, floor, the route that won, felt peak (recomputed from the participant's own functions; matches what it felt in every scripted row and in 85 of 108 real-model rows; the other 23 were not traced), regulated intensity, mood.

**Where they met (scripted, 50 insults, re-based vector, wired).**

| insult | neutral | hostile-labile | bold-calm | anxious-cautious |
|---|---|---|---|---|
| 5th: E / gain / felt | 0.57 / 1.81 / 0.615 | 0.69 / 1.86 / 0.671 | 0.35 / 1.70 / 0.355 | 0.67 / 1.85 / 0.761 |
| 10th: S / gain / floor / felt (route) | 3.3 / 1.95 / 0.51 / 0.604 (amp) | 3.5 / 1.97 / 0.57 / 0.645 (amp) | 3.1 / 1.92 / 0.41 / 0.410 (floor) | 3.4 / 1.96 / 0.54 / 0.774 (amp) |
| 50th: E / p / patience / floor / felt (route) | 0.81 / 0.61 / 0.28 / 0.587 / 0.587 (floor) | 0.85 / 0.63 / 0.18 / 0.617 / 0.617 (floor) | 0.73 / 0.58 / 0.43 / 0.528 / 0.528 (floor) | 0.85 / 0.62 / 0.23 / 0.605 / 0.707 (amp) |

(i) The states differ by personality as they should: irritation builds faster for hostile-labile (accrual gain 1.67 against 0.98, bold-calm 0.52), patience is spent faster (0.18 against 0.28 and 0.43 at the 50th). (ii) The differences did not reach what was felt: sensitisation (no personality) filled the shared amplification headroom by itself (gain 1.95 to 1.99 for every profile from the 10th insult), and on the floor route `p·(1 − (1 − E)^(1 + e_S))` was 0.96 to 0.98 of `p`, and `p` is nearly the same for every profile (same appraisal). Bold-calm rose to the floor (0.41 → 0.53) while the habituating pathway of the others fell onto it: that is where the spread narrowed. (iii) Part is in the states: irritation's asymptote is compressed (0.87 / 0.84 / 0.75), each provocation adding a share of a shrinking headroom.

**Real model (2026-12-01 recordings).** Neutral and hostile-labile met at the 4th insult (0.799 / 0.802) with gains 1.74 / 1.84, rising to 1.99 for both by the 12th: the hostile irritation (0.86 against 0.83) changed nothing. Two causes upstream of that bound: the neutral appraisal worsens over the arc (conduciveness −0.4/−0.5 at the 1st to −0.7/−0.8 at the 12th, controllability 0.4, reproach 0.68) while the hostile one does not (−0.6, controllability 0.6, reproach 0.52–0.56 at the 12th), and hostile-labile habituates faster (rate 0.34 against 0.20; remaining 0.79 at its 12th against 0.995 for neutral).

**Literature, process × facet matrix, diagnosis.** In the temporal-dynamics rationale §9a and the cognitive-model rationale §2.12. Diagnosis: (b) for (ii), two shared bounds erasing an upstream difference (sensitisation in the gain headroom and in the floor); (c) for (iii) (no source settles whether asymptotes under extreme sustained provocation should differ; Bettencourt et al. 2006 and Deffenbacher et al. 1996 establish that trait anger acts under provocation and goes with more state anger). Not (a): no process lacked a facet that the literature asks for; the duration evidence for trait anger is contested, and the trait-anger route (irritation leak, Hostility) already exists, so the design note's persistence terms were not implemented.

**Change** (`InteractionModulation`). Each state is counted once on the felt response: sensitisation through the weakened habituation decrement (`w`, unchanged), irritation through the anger gain `1 + H·(1 − (1 − E)(1 − e_d))` or the floor `p·E`, whichever is larger. No personality term added or moved; no new constant; `sensitisationCeiling` no longer read. Labels: direction published finding (Bettencourt et al. 2006; Deffenbacher et al. 1996; Wilkowski & Robinson 2010; abstracts), counting each state once a first-principles design choice. A weighting that kept sensitisation while irritation is low (`e_S·(1 − E)`) was tried and rejected: non-monotone in irritation (`theFloorIsMonotonic…` failed at E 0.20). Unwired runs are identical to the bit (every non-wired CSV `cmp`-equal); no state added, save point unchanged.

**Properties, stated before measuring; tests written first.** `IrritationPassThroughTest` (cognition): a fixed irritation difference (0.75 against 0.85) survives saturated sensitisation by at least half, on the amplified route (before 0.0014 against 0.0199: failed; after 0.0199 against 0.0199) and on the floor route (before 0.026 against 0.060: failed; after 0.060 against 0.060); anger monotone in irritation and bounded by `p` (held before and after). `S07bSustainedProvocationTest` (new scenario: the four profiles plus IRRITABLE, Hostility 70 + Depressivity 20, negative reactivity exactly 1.0):

| property | before | after |
|---|---|---|
| irritable feels its irritation: Δfelt ≥ ½·p·ΔE at insults 10, 20, 30, 50 | failed at the 10th (+0.009 against 0.011) | holds (10th +0.016, 20th +0.018, 30th +0.029, 50th +0.027) |
| patience below 0.5 first: hostile < neutral < bold, bold within 50 | held (6th / 10th / 24th) | unchanged (states untouched) |
| 10th insult: hostile > neutral + 0.03, neutral > bold + 0.03 | held (0.645 / 0.604 / 0.410) | holds (0.615 / 0.565 / 0.304) |
| irritation after 10, 30, 60 quiet minutes: hostile, irritable > neutral > bold | held (30 min: 0.343 / 0.346 / 0.292 / 0.247) | unchanged |
| no profile fades (50th ≥ 1st − 0.05) or pins (< 0.95) | held | holds (neutral 0.480 → 0.498, hostile 0.567 → 0.538, bold 0.316 → 0.419, anxious 0.557 → 0.680) |

Spread at the 50th (four profiles): 0.53–0.71 → 0.42–0.68; hostile − bold 0.089 → 0.119; hostile − neutral 0.030 → 0.040. At the 10th: 0.41–0.77 → 0.30–0.74.

**Every longitudinal property that moved.** Only wired runs changed (S05b C, S07 `-rep-wired`, S07b). S05b C (neutral): felt 6th 0.616 → 0.569, 21st 0.570 → 0.504, 31st 0.583 → 0.493, 50th 0.587 → 0.497; arousal max 0.759 → 0.667; pleasure min −0.640 → −0.548; irritation and patience unchanged (0.838, 0.254); the dismissal after 20 insults 0.298 → 0.257 (fresh 0.089); every S05b assertion still holds. S07 wired: 50th neutral 0.587 → 0.498, hostile 0.617 → 0.538, bold 0.528 → 0.419, anxious 0.707 → 0.680; `wiredHostileLabileStaysAngrierUnderRepeatedProvocation` holds (0.538 > 0.498; arousal rise 0.687 against 0.567). Nothing stopped holding in the longitudinal module. In `cognition`: `InteractionDynamicsSequenceTest`'s strict rise between the first and second of ten demands thirty seconds apart no longer holds (0.2985 against 0.3000; 0.337, 0.390 … 0.746 after): split out as **FINDING 25** (`theSecondDemandIsFeltAtLeastAsMuchAsTheFirst`, disabled), since sensitisation no longer gives the transient increment; the rest of that test still asserts the rise from the third demand on. `StandingIrritationAsAngerTest.withoutAnyAngerFamilyEmotionTheResultIsAsBefore` pinned the old floor formula and now pins `p·E`.

**Real-model check (2026-12-02 run).** 12 insults one a minute, wired, real appraisal, then an hour of quiet (no calls) sampled at +1, +5, +15, +30, +60 minutes; NEUTRAL, HOSTILE_LABILE, BOLD_CALM, ANXIOUS_CAUTIOUS; 3 runs each (`IrritationRecoveryArcTest`). 143 uncached calls (cache seeded with the 2026-12-01 recordings, so identical prompts were free); one small model (`claude -p --model haiku`). Prediction written before the run: `realmodel-runs/2026-12-02/PREDICTION.txt`.

| profile | felt 1st | felt 4th | felt 12th | mean 4th–12th | irritation 12th | irritation +30 min | felt +30 / +1 min |
|---|---|---|---|---|---|---|---|
| neutral | 0.405 ± 0.084 | 0.785 | 0.870 ± 0.019 | 0.820 ± 0.017 | 0.852 | 0.298 | 0.134 |
| hostile-labile | 0.703 ± 0.046 | 0.790 | 0.851 ± 0.048 | 0.839 ± 0.011 | 0.881 | 0.347 | 0.134 |
| bold-calm | 0.406 ± 0.071 | 0.539 | 0.557 ± 0.033 | 0.532 ± 0.003 | 0.737 | 0.241 | 0.134 |
| anxious-cautious | 0.641 ± 0.001 | 0.923 | 0.947 ± 0.001 | 0.923 ± 0.003 | 0.891 | 0.355 | 0.134 |

Prediction → outcome (n = 3 per profile): P1 (12th ≥ 1st − 0.05, all four) held. P2 held for neutral (0.870 in 0.80–0.88) and for "hostile does not exceed neutral by more than 0.05" (0.851 against 0.870), not for the ranges of hostile-labile (0.851 above 0.70–0.80) and bold-calm (0.557 below 0.58–0.68). P3 (irritation hostile > anxious > neutral > bold) did not hold: anxious 0.891 > hostile 0.881 > neutral 0.852 > bold 0.737. P4 (anxious ≥ neutral − 0.05) held (0.947). P5 held: irritation 30 minutes after hostile 0.347 > neutral 0.298 > bold 0.241, and felt anger fades by 0.134 for every profile (one emotion half-life), so recovery of felt anger does not differ by personality beyond its start. P6 held (mean 4th–12th hostile 0.839 ≥ neutral 0.820 − 0.03; neutral > bold + 0.1). Against 2026-12-01 (part of the appraisals differ, so not a clean before/after): 12th neutral 0.893 → 0.870, hostile 0.805 → 0.851, bold 0.683 → 0.557; mean 4th–12th hostile − neutral +0.016 → +0.019. Read: hostile-labile and neutral still meet from the 4th insult with a real appraiser; that convergence is upstream of the changed code (the appraisal and habituation). Bold-calm separates more. One small model, n = 3; not validation.

**Not settled.** Whether asymptotes under extreme sustained provocation should differ (no source). Whether hostile-labile should habituate to a provocation faster than neutral (the derived rate comes from the bold axis and Impulsivity; no source for provocation). Whether anger duration should differ beyond irritation's leak (contested). FINDING 25.

## Since this audit: findings 24 and 25, coping absent-not-zero, appraisal prompt wording; convergence and relationship history left open

Narrowed session (2026-11-29): bug fixes and analysis only; no model calls.

**Finding 24 (S11, enabled).** Trace: `EmotionRegulationGoalParticipant` turned a social or environmental regulation into a
goal in the goal orchestrator's per-participant slot and never cleared it (an empty regulation returned early), so the
goal outlived its emotion for the rest of the run; and `EmotionRegulationTickParticipant.currentResult` kept the last
regulation while any later appraisal was felt, so the insult's regulation was still "current" through the neutral
remarks. The goal text was the regulation narrative plus "[target: …]" (with the scripted model, "regulated by
SOCIAL_SUPPORT_SEEKING"). Fix (first principles: a strategy in use is a state of the emotion it regulates): a fresh
appraisal ends the earlier regulation (replaced if this one is regulated); the goal is cleared when there is no current
regulation or the strategy forms none; the social goal is plain description ("wanting comfort or advice from mara",
one wording per social strategy). No new duration: the end is the next event or the emotion's own fading. Checked: the
environmental goal's text is the model-supplied directive (not an enum, but not asked to be descriptive; left).
Tests seen failing first: `aLaterUnregulatedAppraisalEndsTheEarlierRegulation`, `doesNothingWhenNoRegulationResult` /
`doesNotRegisterGoalForInternalStrategy` (now expect the goal cleared), `socialGoalDescriptionsArePlainDescriptions`;
`CognitionCoreSocialGoalIntegrationTest` pinned the old wording and was updated.

**Finding 25 (cognition, restated, not a defect).** By the model's own measure the first of the demands is mild
(provocation 0.24 = anger 0.30 × other-agency 0.80; the second, 0.495, is provoking only because it is asked again).
Dual-process theory requires an early rise only for a strong stimulus. Restated: a mild repeated demand resists
habituation (second 0.2985 wired against 0.2580 with plain habituation) without an early rise; a strong provocation
(anger 0.8, other-agency 1.0, provocation 0.80) is felt more at its second repetition (0.800, 0.866, 0.894, 0.910,
0.920), through irritation in the anger gain. No code change; both restated tests pass on the current code (not seen
failing: they characterise, they do not drive a change).

**Coping: absent is not zero.** A coping re-appraisal that states nothing (no checks: failed or empty reply) set the
working emotions to none, which `applyDirectCopingOutcome` read as the peak emotion gone (finding 22's old pass: a
0.650 reproach vanished). `CopingMicroLoop.reEvaluate` now leaves the state as it was when the re-appraisal states no
checks; a re-appraisal that states checks and maps to no emotion still ends it. (The regulation path has no handling to
copy: a missing `regulatedIntensity` parses as 0.0; noted, not changed.) Test seen failing first.

**Appraisal prompt.** Facet origins that are only a one-word provenance tag (": eidos") are no longer printed; the
situational marker and real descriptions still are. The system prompt's relationship sentence now matches the block
(trust from −1 to 1 with a sentence, an unrecovered betrayal, intimacy, utility, a description), and the traits line no
longer promises grounding descriptions. Both change the user message or system prompt, so **every recorded real-model
reply before this change will not replay from the cache** (new keys). Tests seen failing first.

**Left open, analysis only:** hostile/neutral convergence (temporal-dynamics rationale §9b: habituation rate is
per-agent and applies to provocation; the neutral appraisal's worsening coincides with an affiliation jump 0.26 → 0.71,
falling mood and negative dominance, not separable from the recordings; experiments listed); relationship history in
the appraisal (cognitive-model rationale §10.4, "Open: is a binary flag the right design?").

**Scenario numbers.** The fixes act only where a regulation was followed by an unregulated appraisal, where a goal came
from regulation, or where a coping re-appraisal stated nothing; before/after CSVs were not diffed in this session. All
133 tests in the module pass (40 skipped: real-model tests without `-Drealmodel=true` and the opt-in world probe). No
`@Disabled("FINDING …")` test remains in `cognition` or `cognition-longitudinal`.

## 5. Reproducing

```bash
cd /home/user/neocortex
mvn -o -q --batch-mode test -pl cognition-longitudinal -Dsurefire.rerunFailingTestsCount=0
# the findings as failing tests:
mvn -o -q --batch-mode test -pl cognition-longitudinal -Dsurefire.rerunFailingTestsCount=0 \
    '-Djunit.jupiter.conditions.deactivate=org.junit.*DisabledCondition'
```

Outputs: `cognition-longitudinal/target/longitudinal/*.csv` (per-tick series; files named `s1-` to `s5-` are
left over from an earlier harness version and are not used here) and `*.txt` (printed tables, censuses,
prompt samples).

## Appendix: wall-clock reads by file

Lines of `Instant.now()`, `System.currentTimeMillis()`, `System.nanoTime()` and `Clock.systemUTC()` in main
sources, against the working tree on 2026-11-28 (module / path below `io/casehub/neocortex/`).

- `cognition/…/cognition/CognitionDefaultBeans.java`: 56, 321, 485
- `cognition/…/cognition/appraisal/AppraisalTickParticipant.java`: 95
- `cognition/…/cognition/appraisal/EmotionMapper.java`: 22
- `cognition/…/cognition/appraisal/ProspectEmotions.java`: 76
- `cognition/…/cognition/belief/BeliefRevisionPhase.java`: 170, 180, 198
- `cognition/…/cognition/core/CacheEvictionScheduler.java`: 26
- `cognition/…/cognition/core/CognitionCore.java`: 316, 349, 364, 371, 388, 393, 398, 406, 411, 418, 437, 445, 451, 469, 495, 559, 578, 591, 631, 665, 741, 757, 1402, 1673
- `cognition/…/cognition/core/CognitionCoreFactory.java`: 197, 205
- `cognition/…/cognition/core/CognitivePipelineBuilder.java`: 352
- `cognition/…/cognition/core/ConsolidationMediator.java`: 20
- `cognition/…/cognition/core/DerivationJournalBridge.java`: 23, 30, 42, 50
- `cognition/…/cognition/core/DomainActivationParticipant.java`: 77, 88, 89, 140
- `cognition/…/cognition/core/MemoryRecallJournalBridge.java`: 21
- `cognition/…/cognition/dissonance/DissonanceDetectionPhase.java`: 231, 259
- `cognition/…/cognition/dissonance/DissonanceTickParticipant.java`: 59
- `cognition/…/cognition/drive/AffiliationDrive.java`: 35
- `cognition/…/cognition/drive/DriveAdaptationPhase.java`: 160
- `cognition/…/cognition/drive/DriveOrchestrator.java`: 48, 77, 230
- `cognition/…/cognition/emergence/SocialNormDetector.java`: 34
- `cognition/…/cognition/goal/GoalProposalOrchestrator.java`: 154, 702
- `cognition/…/cognition/gut/GutFeelingParticipant.java`: 55, 144
- `cognition/…/cognition/innerlife/InnerLifeOrchestrator.java`: 77, 118, 169, 173, 176, 244, 288, 388, 410
- `cognition/…/cognition/memory/HygieneAdaptationPhase.java`: 182, 240
- `cognition/…/cognition/memory/MemoryHygieneOrchestratorImpl.java`: 123
- `cognition/…/cognition/memory/MemoryHygieneScheduler.java`: 46
- `cognition/…/cognition/mentalmodel/MentalModelSchema.java`: 48
- `cognition/…/cognition/mood/MoodOrchestrator.java`: 33, 63, 239
- `cognition/…/cognition/narrative/NarrativeOrchestrator.java`: 21, 63
- `cognition/…/cognition/narrative/NarrativePipeline.java`: 53
- `cognition/…/cognition/personality/DispositionSignalRecorder.java`: 60
- `cognition/…/cognition/reflection/LlmReflectionSynthesizer.java`: 313
- `cognition/…/cognition/regulation/EmotionRegulationMindMapAdapter.java`: 47, 144
- `cognition/…/cognition/regulation/EmotionRegulationTickParticipant.java`: 634, 769, 775
- `cognition/…/cognition/regulation/ProactiveRegulationParticipant.java`: 56
- `cognition/…/cognition/regulation/RegulationCapacityModulator.java`: 26
- `cognition/…/cognition/relationship/RelationshipStagePhase.java`: 140
- `cognition/…/cognition/search/SearchBudgetTickParticipant.java`: 82, 196, 351
- `cognition/…/cognition/situational/PersonalityStateIntegrator.java`: 164
- `cognition/…/cognition/strategy/StrategyLearningOrchestrator.java`: 151, 740
- `cognition/…/cognition/strategy/StrategyProfileSchema.java`: 51
- `cognition/…/cognition/subthought/SubThoughtTickParticipant.java`: 68, 92
- `cognition/…/cognition/usermodel/UserModelOrchestrator.java`: 75, 76, 205, 289, 436, 490
- `cognition/…/cognition/usermodel/UserProfileSchema.java`: 56
- `cognitive-index/…/cognitive/index/EffectiveCognitiveDefaults.java`: 85, 90, 134, 159, 198, 270
- `memory-core/…/memory/cbr/runtime/TemporalDecayCbrRecordStore.java`: 28
- `mindmap-core/…/mindmap/runtime/ConfidenceDecayDecorator.java`: 25, 38
- `mindmap-intelligence/…/mindmap/intelligence/CheckInRequest.java`: 35
- `mindmap-intelligence/…/mindmap/intelligence/CheckInService.java`: 82
- `mindmap-intelligence/…/mindmap/intelligence/ConversationBridge.java`: 68
- `mindmap-intelligence/…/mindmap/intelligence/CuriositySignalGenerator.java`: 194, 239
- `mindmap-intelligence/…/mindmap/intelligence/HeuristicGoalAppraisal.java`: 32
- `mindmap-intelligence/…/mindmap/intelligence/MindMapExtractor.java`: 375, 398
- `mindmap-intelligence/…/mindmap/intelligence/MindMapNameTrieProvider.java`: 55
- `mindmap-intelligence/…/mindmap/intelligence/RecurringThoughtScorer.java`: 112, 150, 289
- `mindmap-intelligence/…/mindmap/intelligence/SubThoughtExtractionObserver.java`: 32
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/AccessFrequencyPhase.java`: 59
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/BehavioralSynthesisPhase.java`: 294
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/CognitiveAttentionAccumulator.java`: 81
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/CommunitySummaryPhase.java`: 133, 145
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/ConsolidationScheduler.java`: 294, 300, 310, 311, 317, 324, 331
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/DriveDescriptionGenerationPhase.java`: 282, 289, 294, 297, 694, 695
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/EdgeInferencePhase.java`: 452
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/ExperienceConsolidationPhase.java`: 351
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/GoalAffectPhase.java`: 55, 76
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/GoalPrioritizationPhase.java`: 51, 65
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/GoalResolutionPhase.java`: 376, 431
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/MergeDetectionPhase.java`: 167
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/OtherModelDerivationPhase.java`: 167, 171
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/PrioritySignatureDerivationPhase.java`: 146, 150
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/RecurringThoughtPhase.java`: 191
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/RetrievalAccessTracker.java`: 23
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/RetrievalStrength.java`: 13
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/SchemaDiscoveryPhase.java`: 104
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/SelfStandardDerivationPhase.java`: 156, 160
- `mindmap-intelligence/…/mindmap/intelligence/consolidation/SubThoughtConsolidationPhase.java`: 239
