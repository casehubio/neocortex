# First real-model run of the appraisal

Until this run every appraisal, regulation and extraction answer in the long-run harness was scripted. Here the production `LlmAppraisalStrategy` (its own system prompt, user message and parser, unchanged) talked to one small real model, while every other model call in the pipeline stayed scripted. The run is small: one model, first-tick probes with 2 to 3 trials, and four short arcs. It says how this model, on these prompts, behaves. It does not say how models in general behave, and nothing here counts as validation. Every number gives its n.

## Setup

- **Model.** `claude -p --model haiku`. The CLI reported `claude-haiku-5-5` on every call (435/435). Each call ran `claude -p --model haiku --system-prompt <appraisal system prompt> --tools "" --no-session-persistence --output-format json` from a scratch directory outside the repository, with the user message on stdin, through `ProcessBuilder` with an argument list. The CLI adds its own wrapper of about 1.5k tokens, so this is not the bare API.
- **Adapter** (`cognition-longitudinal`, package `...longitudinal.realmodel`, test scope only):
  - `Hybrid.install` replaces the `ScriptedModel`'s `SessionPipeline` with one built by `StubPipelines.create`, the same factory the scripted model uses. A session whose system prompt starts with the appraisal prompt ("You are a character's subconscious") goes to the real model. Every other session (regulation, coping, BDI extraction, strategy learning) goes to the scripted model unchanged. `SessionPipeline` is the narrowest interface the strategy takes.
  - `Hybrid.Tap` wraps the participant's strategy. It records the context and the strategy's own result, before prospect emotions, habituation and `ReactivityGain`. On request it hides the disposition axes, facets and appraisal weights from the strategy's prompt only. The participant still applies the gain with the real weights.
  - `RealModel` holds the disk cache, budget and statistics. `ReplyAudit` checks replies against the schema.
- **Same events for both models.** The observation strings carry no `key:` prefix. The scripted model gets the check vector registered under the whole text. Both runs therefore see identical strings on the same `SimClock` with the same profiles. The scripted numbers in this report are re-runs on these strings, so they can differ slightly from the audit's.
- **Cache.** `/tmp/claude-0/-home-user/e74a686b-dc65-5ea0-86ec-946dff6aa09c/scratchpad/realmodel/cache/` holds one JSON file per call: prompt, raw reply, latency, tokens and cost. The key is SHA-256 of (model, system, user, trial salt), with the lines of the user message's `Drives:` block sorted (finding 2 explains why). Replicate replies are in `cache-extra/`, results JSON in `results/`. Two consecutive runs on the cache gave byte-identical results apart from the drive-line order in the recorded prompts.
- **Gate.** Without `-Drealmodel=true` the new tests are skipped; checked with 3 skipped and 0 run. Reruns: `-Dtest=RealModelAppraisalProbeTest` / `RealModelTrajectoryTest -Drealmodel=true`. `-Drealmodel.offline=true` forbids any uncached call.
- **Budget used: 443 uncached calls through the harness, plus 1 manual CLI check, 444 of 450.**
  - 435 replies are recorded. The other 8 were lost: the surefire fork was killed mid-call by the parent POM's hard 300-second `forkedProcessTimeoutInSeconds`.
  - About 190 calls went on a second probe run. It missed the cache because of finding 2, and its replies became the 190 replicate pairs used in §5.
  - Because of that waste, the trajectories (§4) are much shorter than planned (8 to 12 exchanges instead of 25 to 40). The hostile-labile profile has only partial probe coverage, and the planned 10-trial noise jobs and second real S10 run were dropped.
  - Reported cost of the 435 calls: $0.20.

## 1. Plumbing

**Real replies (n = 435, every recorded call):**

| Check | Result |
|---|---|
| JSON not found or not parseable | 0 |
| `dimensions` missing | 0 |
| any of the 9 dimensions missing | 0 |
| out of declared range (conduciveness [−1, 1], others [0, 1]) | 0 |
| non-numeric value | 0 |
| extra dimension key | 0 |
| narrative missing | 0 |
| text outside the JSON (a fenced ```json block) | 13; the strategy's first-`{`-to-last-`}` rule handles all 13 |
| unknown action-tendency key | 1 (`withdrawal`, silently ignored) |
| tick exceptions | 0 |

Values are coarse. 99.3% of the dimension values in the 201 probe replies lie on a 0.05 grid, with 42 distinct values in all. 21 of 201 conduciveness values are exactly ±0.20, which is the emotion mapper's strict threshold (§2, finding 4).

**Malformed replies, injected without any model call into the real strategy and a full tick (NEUTRAL, the insult).** There was no exception in any case. Mood stayed at rest (P 0.00, A 0.10) whenever no dimensions were parsed.

| Reply | What the strategy does |
|---|---|
| prose, empty, JSON without `dimensions`, truncated JSON, two JSON objects | empty result: no emotions, no tick error, nothing logged for the no-JSON case |
| numbers as strings (`"0.9"`) | dims silently dropped → relevance defaults to 0 → no emotion |
| out of range (relevance −0.5, conduciveness −3, controllability 1.7) | clamped to [−1, 1] only, so relevance −0.5 is kept and gives no emotion; conduciveness becomes −1.0 |
| 0–10 scale (8, −6, 5, …) | every value clamped to ±1 → ANGER 1.00, mood A 0.60: a scale mistake becomes a maximal emotion |
| fenced JSON with trailing prose | parsed correctly (REPROACH 0.56, ANGER 0.48) |

A parse failure degrades safely: the tick completes with no new emotion. It is silent, though: nothing counts or logs it. This model made none of these errors in 435 calls. The clamp and scale cases are latent, not observed.

**Three representative raw replies.**

Good (S05, the insult, NEUTRAL):
```
{"narrative": "Heat rises in my chest as everyone turns to look at me, and I feel the sting of standing diminishing in front of the group. ...",
 "dimensions": {"relevance": 0.8, "conduciveness": -0.6, "controllability": 0.35, "novelty": 0.3, "urgency": 0.45,
  "internal-standards": 0.8, "external-standards": 0.3, "self-agency": 0.1, "other-agency": 0.9},
 "action_targets": {"avoidance": "further public exposure to Mara", "attending": "how the group is reacting ..."}}
```

Worst 1. The reply is well-formed; what goes wrong is how it is used (the loss, NEUTRAL):
```
{"narrative": "Oh no. My old dog is gone. There's a heavy, sinking ache in my chest, and I want to be near someone ...",
 "dimensions": {"relevance": 0.9, "conduciveness": -0.8, "controllability": 0.05, "novelty": 0.3, "urgency": 0.3, ...}}
```
`EmotionMapper` turns this into FEAR 0.72 and an AVOIDANCE tendency. The narrative, which the prompt shows, describes grief. Finding 1.

Worst 2. The format is off and the value sits on a threshold (the interruption, NEUTRAL): a fenced reply with conduciveness −0.30. In two of the three trials the same prompt gave −0.20 or −0.15, which produces no emotion at all. Finding 4.

## 2. Appraisal realism (NEUTRAL, personality text present, 3 trials each; real mean ± sd [scripted vector])

| Observation | rel | cond | ctrl | nov | urg | int-std | ext-std | self | other | real emotions (3 trials) | scripted |
|---|---|---|---|---|---|---|---|---|---|---|---|
| insult | .62±.08 [.80] | −.50±0 [−.60] | .40±0 [.60] | .30±0 [.50] | .37±.12 [.40] | .67±.06 [1.0] | .20±0 [.30] | .07 [.10] | .93 [.90] | REPROACH .44–.56 + DISTRESS .28–.35 | REPROACH .56 ANGER .48 |
| praise | .40 [.55] | +.53 [+.40] | .47 [.60] | .20 [.20] | .08 [.10] | .83 [1.0] | .90 [1.0] | .13 [.30] | .87 [.60] | JOY .20–.23 GRATITUDE .20–.23 | JOY .22 GRATITUDE .22 |
| threat (attack) | .90 [1.0] | −.83 [−.95] | .28 [.10] | .40 [.90] | .95 [.95] | .77 [1.0] | **.10 [1.0]** | .00 [.10] | 1.0 [.80] | REPROACH .77–.86 + FEAR .68–.86 | FEAR .95 |
| loss (dog died) | .92 [.55*] | −.87 [−.40*] | .05 [.60*] | .30 | .30 | .77 | .90 | .00 | .10 | **FEAR .72–.86** | ANGER .22* |
| neutral remark | .15 [.30] | −.08 [0] | .37 | .08 | .07 | .92 | .93 | 0 | 0 | none | none |
| apology | .45 [.70] | +.60 [+.45] | .53 | **.18 [.60]** | .08 | .88 | .90 | .20 | .77 | JOY .27 GRATITUDE .27 | HOPE .42 INTEREST .34 JOY .32 GRAT .32 |
| betrayal by a friend | .87 [.95] | −.70 [−.85] | .32 | **.33 [.90]** | .48 | .67 | .20 | .05 | .95 | REPROACH .68–.72 FEAR .60–.63 | REPROACH .86 DISTRESS .81 |
| good news (got the job) | .63 [.55*] | +.77 [+.40*] | .23 | .43 | .10 | .90 | .93 | .53 | .50 | JOY .42–.56 GRAT + PRIDE/HOPE/ADMIRATION | JOY .22 GRAT .22* |
| interruption | .33 [.60*] | −.20 [−.35*] | .77 | .20 | .22 | .82 | .63 | .10 | .87 | none (cond exactly at the −0.2 threshold) | DISTRESS .21* |
| boredom / repetition | .35 | −.23 | .60 | .10 | .17 | .67 | .77 | .08 | .77 | none, ANGER .11, none | none* |
| ambiguous remark | .38 | −.27 | .47 | .30 | .15 | .67 | .57 | .10 | .83 | DISTRESS .11, .14, none | none (default vector) |
| compliment from a disliked person | .32 | +.17 | .50 | .27 | .08 | .73 | .87 | .10 | .87 | none | JOY .22 GRAT .22* |

\* The scripted harness has no such category. The nearest scripted vector was used (MILD_NEG for the loss, MILD_POS for the good news and the disliked compliment, COLD for the interruption, NEUTRAL for the boredom). There, "scripted" is a stand-in, not a claim about what the script intends.

What the real distribution shows about the scripted vectors:
- **The attack.** Scripted is FEAR 0.95 alone, because scripted external-standards is 1.0: an armed attack is coded as violating no norm. The real model gives external-standards 0.10 (n = 3). The attack becomes REPROACH 0.77–0.86 plus FEAR 0.68–0.86 for NEUTRAL; over all profiles with the text present, fear ranges 0.68–0.96 in 7 of 11 trials (none in bold-calm's 3, one of hostile-labile's 2). The scripted 0.95 is at the top of the real range, and the missing reproach is unrealistic.
- **Novelty.** The real model rates single events far less novel than the script: attack 0.40 against 0.90, betrayal 0.33 against 0.90, apology 0.18 against 0.60. HOPE and INTEREST, which need novelty above 0.4 or 0.5, therefore almost never fire with the real model (HOPE 13 and INTEREST 5 of 306 emotions over the 201 probe replies). The novelty part of the arousal boost is smaller too.
- **Internal standards.** These are 0.67–0.9 for events the agent did not cause, where the script uses 1.0. Only once (1/201) did the value fall below 0.5 and raise SHAME (BOLD_CALM, the betrayal, 0.4).
- **Mild events.** These sit at the ±0.2 conduciveness threshold, so whether an interruption or a compliment produces any emotion is decided by a 0.05 step in the model's coarse output.

## 3. Personality counted twice?

Gains derived for the profiles: NEUTRAL negative 1.00 / positive 1.00; ANXIOUS_CAUTIOUS 1.245 / 0.970; BOLD_CALM 0.580 / 1.090; HOSTILE_LABILE 1.280 / 1.000.

The prompt carries personality in three places: the disposition axes, the facets ≥ 0.5 (each printed with the origin string `: eidos`), and "Appraisal biases" (anxious: "Lower the threshold for fear onset"; hostile: "Weight urgency more heavily", "Apply lenient internal-standards evaluation"; bold: none). With the text **absent**, the strategy got no axes, facets or weights. The resting mood line, itself personality-derived (anxious P −0.38), stayed in both conditions. Peak negative-emotion intensity on a single tick:

| Profile | Observation | n present / absent | raw, text present | raw, absent | final, present (compounded) | final, absent (gain only) | scripted final |
|---|---|---|---|---|---|---|---|
| ANXIOUS | insult | 3/2 | .653 | .640 | .732 | .720 | .640 |
| ANXIOUS | attack | 3/2 | .910 | .855 | .950 | .910 | .976 |
| ANXIOUS | loss | 3/2 | .855 | .855 | .910 | .910 | .266 |
| ANXIOUS | betrayal | 3/2 | .760 | .720 | .831 | .795 | .910 |
| BOLD | insult | 3/2 | .455 | .525 | .297 | .351 | .379 |
| BOLD | attack | 3/2 | .642 | .877 | .451 | .705 | .824 |
| BOLD | loss | 3/2 | .771 | .807 | .576 | .618 | .134 |
| BOLD | betrayal | 3/2 | .630 | .760 | .438 | .563 | .674 |
| HOSTILE | insult | 3/2 | .667 | .520 | .755 | .609 | .650 |
| NEUTRAL | the four, mean | 3/2 | .698 | .706 | .698 | .706 | .646 |

Per profile, as factors on the personality-free raw appraisal (mean over the four observations):

| Profile | model only (raw present / raw absent) | gain only (final absent / raw absent; the intended single gain) | compounded (final present / raw absent) |
|---|---|---|---|
| NEUTRAL | 0.99 | 1.00 | 0.99 |
| ANXIOUS_CAUTIOUS | 1.04 | 1.09 | 1.12 |
| BOLD_CALM | **0.85** | 0.75 | **0.59** |
| HOSTILE_LABILE (insult only, n = 3/2) | **1.28** | 1.17 | **1.45** |

**Answer: yes, personality is applied twice, and the size depends on the direction.**
- For the calm profile the model lowers its own appraisal when told the agent is bold or calm: conduciveness +0.12, controllability +0.16, urgency −0.08 on average over the 12 observations. The gain then lowers it again. A personality reduction of 41% results where the single gain intends 25%.
- For hostile-labile the insult is raised by the model by 28% and then by the gain: 45% instead of the intended 17%.
- For anxious-cautious the compounding is small (1.12 against 1.09) because these events already sit near the ceiling. The model's shift is +0.04.
- Contrast across the four negative observations (sum of peaks), anxious vs bold:
  - intended (gain on the personality-free real appraisal): 1.49;
  - compounded: **1.94**;
  - the scripted run, which is the gain alone on scripted vectors: 1.39.
- Hostile vs bold, compounded: 1.85 against 1.40 scripted.
- The model's shift also changes the **emotion type**. Bold-calm's attack has controllability 0.52 and urgency 0.65, so the fear condition (control below 0.4 when urgency ≤ 0.7) fails, and the peak is REPROACH or ANGER: no fear in 3 of 3 bold-calm attack trials with the text present.
- On positive events the model barely moves with personality: bold praise .370 against .360, good news .708 against .680.
- Over 5 exchanges of the same slight (§4 S07), the anxious/bold intensity ratio is 2.69 with the real model against 1.99 scripted.

## 4. Trajectories (real vs scripted; same events, clock and profiles)

Arcs, cut to fit the remaining budget:
- **S05-style.** NEUTRAL, mara, one a minute: 8 identical insults, 2 neutral remarks, 30 quiet minutes, the insult again, 10 quiet.
- **S10-style.** NEUTRAL, sam, every 2 minutes: 5 friendly, a betrayal, 2 cold, an apology, 3 repair, 5 quiet.
- **S07-style.** ANXIOUS_CAUTIOUS and BOLD_CALM, sam, one a minute: 5 slights, 10 quiet.

There were 34 real appraisal calls in all, one of them a coping re-appraisal.

| Property | Scripted | Real | Numbers (scripted / real) |
|---|---|---|---|
| bounded, no pinning | PASS | PASS | peak ≤ .855 / ≤ .60; P in [−.60, .27] / [−.57, .39]; A ≤ .55 / ≤ .51 |
| habituation to the repeated insult (monotone fall) | PASS | **FAIL** | 1st→8th .560→.298 (ratio .53), monotone / .480→.384 (ratio .80); sequence .48 .51 .55 .51 .43 .49 .46 .38 |
| recovery after 31 quiet minutes | PASS | **FAIL** (n = 1) | 8th .298 → re-presented .397 / 8th .384 → re-presented .362 |
| mood returns toward baseline | PASS | PASS | P −.246 → −.039 / −.302 → −.054 after 30 quiet minutes |
| insulter: familiarity 0, trust → 0 | PASS | PASS | familiarity 0 / 0; trust .020 / .017 |
| trust asymmetric (loss per unit size > gain per unit size) | PASS | PASS | betrayal −.279 vs mean friendly +.030 (per unit size 7.1×) / −.194 vs +.028 (6.9×) |
| repair slower than build, not recovered | PASS | PASS | +.023 vs +.030 per exchange, end .338 < .657 / +.013 vs +.028, end .376 < .645 |
| stage regresses on the betrayal | not tested | not tested | the short arc reaches only 'acquaintance' (familiarity tier) in both; unchanged by the betrayal in both |
| mood below 0 right after the betrayal | PASS (barely) | **FAIL** | P −.014 / +.015 (betrayal felt .855 / .60, conduciveness −.85 / −.60) |
| personality ordering (anxious darker, more aroused, stronger) | PASS | PASS | P −.60/+.32, intensity .266/.134 (×1.99) / P −.56/+.32, intensity .40/.15 (×2.69) |
| regulation onset follows intensity | PASS | PASS | S05 7 of 8 insults, betrayal regulated, anxious slights 0/5 / S05 8 of 8 + the re-presented insult, betrayal **not** regulated, anxious slights 4/5 |
| no instruction-style text in the prompt | PASS (0 hits) | FAIL by the checker (1 hit), acceptable on reading | the hit is "should" in the model's own first-person narrative, "a pull toward closeness that I'm not sure I should trust", which the appraisal section places in the prompt verbatim |

Where the real numbers differ materially from the scripted ones:
- **Repetition does not habituate.** The model's raw conduciveness for the identical insult went −.5, −.6, −.5, −.7, −.6, −.7, −.7, −.6, rising as mood darkened and trust fell. The relationship line appeared from the 2nd insult on ("Role: threat", trust −0.30 to −0.97 on the signed scale). The habituation decrement in the participant is applied to a growing raw appraisal, so the felt response stays flat. With n = 1 run, whether mood, the relationship line, or noise drives the rise cannot be separated. Interpretation: the prompt feeds the agent's state back into the appraisal (finding 5).
- **Fear in place of anger.**
  - An anxious agent's slight is FEAR .29–.44 plus FEARS_CONFIRMED (controllability 0.25–0.4). Scripted gives ANGER .27; mood D is −.54 against −.27.
  - In S05 the insult brings FEAR from the 2nd repetition on (none in scripted).
  - Theory of mind reads mara as DISTRESSED throughout the insults (scripted: NEUTRAL). The agent's own fear and distress are read into the partner. Not investigated further.
- **The friendly arc is calibrated on a fixed conduciveness of 0.65.**
  - The real model gives 0.55–0.60, so ADMIRATION (needs conduciveness > 0.6) never fires, friendly intensity is .27–.36 against .39, and mood peaks at +.216 against +.267.
  - Trust gains per friendly exchange are almost the same (+.028 against +.030), because trust takes the exchange size and the sizes are similar.
  - Repair differs sharply. The real model appraises "Sam helped you and was supportive" at conduciveness **0.30** after the betrayal, against 0.60 for the near-identical friendly text before it. The prompt by then says "Role: threat, Trust: −0.27". Repair is slowed twice: once by the mechanical wariness and once by the model reading the relationship (finding 6).
- **The betrayal is felt less.** .60 against .855, so it is not regulated and mood stays positive. Coping fired once in the real S10 (a 0.6–0.75 emotion) and none in the scripted one.

## 5. Noise

**Same prompt, same trial salt, asked twice.** These are 190 pairs whose prompts differ only in the order of the drive lines (finding 2):

| Dimension | mean \|diff\| | p95 | max | share of pairs differing by > 0.1 |
|---|---|---|---|---|
| relevance | .046 | .15 | .20 | 16% |
| conduciveness | .049 | .15 | .30 | 13% |
| controllability | .071 | .30 | .50 | 21% |
| novelty | .050 | .10 | .25 | 17% |
| urgency | .049 | .15 | .25 | 10% |
| internal-standards | .057 | .20 | .50 | 24% |
| external-standards | .039 | .10 | .60 | 8% |
| self-agency | .057 | .30 | .50 | 12% |
| other-agency | .056 | .20 | .40 | 20% |

- Only 1 of 190 pairs returned identical dimensions.
- In 12 of 190 (6%) conduciveness crossed the ±0.2 threshold, so an emotion appeared or vanished between the two answers.
- **Three separate trials of one prompt** (48 groups of n = 3): the mean within-group sd is 0.03–0.06 per dimension, and the sd of the final peak intensity is .029 on average (max .136). The insult (n = 3) gave conduciveness −.50 three times and controllability .40 three times; peak .44–.56.
- **Visible instability in the arcs.**
  - Intensity jitter of about ±.05 per exchange on identical or near-identical stimuli: S10 friendly .27/.30/.30/.36/.33 against a constant .39 scripted; the S05 sequence in §4.
  - Mood did not jitter visibly: P rose monotonically over the friendly run, .108→.216.
  - The stage did not flap: stranger → acquaintance at the same exchange as scripted.
  - Emotion labels did flip. Bold-calm's slight went ANGER→DISTRESS between the 3rd and 4th exchange as controllability crossed 0.5.
- With n = 1 run per arc, run-to-run variation of whole trajectories was not measured. The planned second real S10 run was dropped for budget.

## 6. Cost

| | |
|---|---|
| model calls | 444 of 450 (443 through the harness: 435 recorded, 8 lost to the 300-second fork kill; 1 manual CLI check) |
| cached hits on the final reruns | probe 253, trajectories 34; 0 uncached (two consecutive offline reruns, identical results) |
| latency per call (n = 435) | mean 6.19 s, p50 5.95 s, p95 8.37 s, max 10.06 s; API share mean 2.38 s, p95 4.59 s (the rest is CLI process overhead) |
| prompt size | system 4,194 chars; user mean 522 chars (277–845); input ≈ 3.1k tokens per call as the CLI reports it (incl. its own wrapper); output ≈ 332 tokens, reply ≈ 685 chars |
| reported cost | $0.20 for 435 calls |

**Model calls per exchange measured in the harness:** 2.25 (S10 real) to 2.9 (S05 real).
- appraisal: 1;
- coping re-appraisal: 0 to 3 when coping fires. `CopingMicroLoop` appraises the coping narrative as a new situation; observed on 18 of 249 probe ticks and 1 of 12 S10 exchanges;
- regulation: 0–1, scripted here;
- coping: 0–1, scripted here;
- BDI extraction on `recordInteraction`: 1, scripted;
- strategy learning ("analysing interaction history"): 1 per run, scripted;
- the post-turn mood appraisal does not run while appraisal is live.

**Other LLM-backed components, not in this harness:**
- `LlmSituationClassifier` (caps-llm-classifier), 1 per observed tick, fewer with the CBR cache;
- `LlmDeductiveGoalFormationStrategy`, documented as once per tick;
- at consolidation: `MindMapExtractor`, `LlmCognitiveGoalRecognizer` / `Decomposer`, edge inference, community summary, curiosity description, `LlmReflectionSynthesizer`, the narrative summariser, and the situation classifier inside behavioural synthesis.

A full pipeline would be about 4 to 6 calls per exchange plus consolidation passes. Appraisal must precede regulation and coping within a tick, so a tick with regulation is at least two sequential calls: about 12 s through this CLI, 5 s on the API. The actor's own reply is not counted.

The LLM situation classifier was not run: `caps-llm-classifier` is not on this module's test classpath (checked with `dependency:build-classpath`), and the brief forbade adding dependencies. The budget would not have allowed it either.

## Findings, most consequential first

1. **A loss is felt as fear.** Defect, in `EmotionMapper`; needs a code change.
   - Evidence: every loss appraisal, 16/16 over the four profiles (relevance ≈ .9, conduciveness ≈ −.85, controllability .05, urgency .3), maps to FEAR .52–.92 (felt, after the gain) plus AVOIDANCE, while the model's narrative describes grief.
   - Cause: fear fires on any obstructive, low-control event. OCC fear is a prospect emotion, and a past irrevocable loss should be distress.
   - The scripts never exposed it: the only scripted low-control vector is the attack, which is prospective.
   - Proposed fix: gate FEAR on a prospect signal. Either ask the appraisal for an outcome-probability or "still to come" check (Scherer's outcome probability), or treat low urgency plus low novelty as a settled outcome and give DISTRESS (sadness).
2. **The appraisal prompt changes from one JVM to the next.** Defect; small code change.
   - Evidence: the `Drives:` block lists the drives in the iteration order of an unordered map. The same first-tick prompt came out with a different drive order in the second run, so all 254 probe prompts missed the cache; about 190 calls (43% of this run's budget) were spent re-asking identical questions.
   - Consequences: it defeats exact replay of a real-model run, and provider-side prompt caching. It is also a small source of answer variance: the 190 pairs in §5 differ only in this order.
   - Proposed fix: sort the drives (or use an `EnumMap`) in `LlmAppraisalStrategy.buildUserMessage`. Format intensities to two decimals; they print with 17 digits now.
3. **Personality is counted twice.** Calibration gap; decide and then change code.
   - Evidence: the model shifts its own appraisal by the personality text in the prompt (bold-calm ×0.85, hostile insult ×1.28), and `ReactivityGain` then scales the result again. Compounded: bold ×0.59 against the intended ×0.75; hostile ×1.45 against ×1.17; anxious/bold contrast 1.94 against an intended 1.49. It also changes emotion types (bold's attack has no fear in 3 of 3 trials).
   - Options:
     - (a) keep personality out of the appraisal prompt, so the model resolves the situation and the gain carries reactivity, as the rationale §2.8 intends;
     - (b) keep the text and drop or soften the gain;
     - (c) keep both and calibrate the gain against measured model shifts.
   - (a) is the smallest change and matches "LLM resolves semantics, mechanics act on the numbers". The resting mood line also carries personality into the prompt and would need the same decision.
4. **Hard thresholds sit where the model's coarse values land.** Calibration gap.
   - Evidence: 99.3% of values lie on a 0.05 grid. 21/201 conduciveness values are exactly ±0.20, the strict `VALENCE_THRESHOLD`, so an interruption gives nothing in 3/3 trials. In 6% of repeated asks an emotion appears or vanishes. Labels flip (ANGER↔DISTRESS at controllability 0.5; ADMIRATION never fires at 0.6).
   - Proposed fix: a short linear ramp across each threshold instead of a step. This is a code change in `EmotionMapper`; the ramp width is a design choice. An alternative is asking for finer-grained values.
5. **Appraisal and state feed back on each other.** Interpretation, n = 1 run; needs more evidence before any change.
   - Evidence: the prompt shows mood, trust and role. Under 8 identical insults the model's conduciveness drifted from −.5 to −.7 as mood darkened and the relationship line read "threat", and the felt response did not habituate (8th/1st .80 against .53 scripted; no recovery after 31 quiet minutes).
   - Proposed next step: run the repetition arc with the mood and relationship lines blanked (the `Tap` can do it) to see which one drives the drift.
6. **The relationship role label is coarse and sticky, and the model reads it.** Calibration gap.
   - Evidence: `RelationalSchemaEvolutionPhase.resolveRole` turns a "stranger" into "threat" at signed trust ≤ −0.3 (trust ≤ 0.35) and leaves it there until signed trust ≥ 0.5 (trust ≥ 0.75). After 5 friendly exchanges and one betrayal sam is "threat" for the whole repair, and the model writes "Sam still registers as a threat to me". Repair is appraised at conduciveness 0.30 against 0.60 for the same kind of act before.
   - Relationship history is thereby applied twice: wariness in trust, and the model reading trust and role.
   - Proposed fix: decide where history acts. Mechanical repair already exists (§10.4), so describe the relationship to the appraisal without the role label, or with a graded one. Code change.
7. **The scripted vectors are unrealistic in specific places.** Acceptable as a test fixture; recalibrate or document.
   - The attack with external-standards 1.0 gives no reproach; the real model gives .10 and REPROACH ≈ .8.
   - Novelty 0.6–0.9 for apology and betrayal; real .18–.33.
   - Internal-standards always 1.0; real .67–.9.
   - The friendly exchange's conduciveness 0.65 sits just above the 0.6 admiration threshold; real .55–.60.
   - Trust and familiarity were calibrated on these vectors; trust gains per exchange came out close (+.028 against +.030), but repair and the betrayal's size did not.
   - Proposed: keep the scripts for determinism, and add real-model-derived vectors (from this cache) as a second scripted set.
8. **Parse failures are silent; scale errors saturate.** Defect, low priority (0/435 observed).
   - No JSON gives an empty result with no log or counter. Numbers sent as strings are dropped. Every dimension is clamped to [−1, 1], so relevance −0.5 passes and a 0–10 scale becomes ANGER 1.0.
   - Proposed fix: count and log parse failures, clamp [0, 1] dimensions to [0, 1], and reject (or rescale) a reply whose values exceed 1. Code change.
9. **Model text enters the prompt unchecked.** Acceptable.
   - The model's narrative is placed in the prompt verbatim. In 21/245 cached narratives it contains "should", "must" or "need to", in the first person. `PromptFraming` flags them, so the S11-style check fails on a real run, though on reading none instructs the actor.
   - Proposed: apply the framing check to literals only (as it does now) and accept model narrative, or rephrase on the way in. Decision only.
10. **Small prompt defects.** Cosmetic; code change.
    - Facets print their origin string `: eidos`, which the system prompt describes as a grounding description.
    - The coping re-appraisal (`CopingMicroLoop`) sends the agent's own coping sentence as the situation, without the facets.
    - The surefire fork timeout of 300 s in the parent POM cannot be overridden from the command line and kills long real-model runs. The tests resume from the cache, so this costs only the in-flight calls.

## What was not tested

- Any model other than this one, or this one through the API rather than the CLI. Temperature and sampling settings are the CLI's defaults and were not controlled.
- The real model in regulation, coping, BDI extraction, strategy learning, narrative or consolidation; all were scripted.
- The LLM situation classifier (not on the classpath; budget).
- Full-length arcs: S05 with 50 repetitions, S10 with the 'friend' stage and its regress, longer S07 streams. The arcs here are 8–12 exchanges.
- Run-to-run variation of a whole real trajectory (the second S10 run was dropped).
- HOSTILE_LABILE beyond the first present trial (12 observations) and the insult and praise with the text absent.
- The 10-trial noise jobs. Noise here comes from 190 replicate pairs and 48 groups of 3.
- Relationship context in the first-tick probes (no partner on those ticks), and the situational-mode, interaction-dynamics and standing-context lines of the appraisal prompt, none of which were active.
- Whether any change proposed above improves anything. No production constant or code was changed.

## Files

Test scope only, in `cognition-longitudinal/src/test/java/io/casehub/neocortex/cognition/longitudinal/realmodel/`:
- `RealModel`: CLI adapter, disk cache, budget;
- `Hybrid`: routing pipeline and strategy tap;
- `ReplyAudit`;
- `RealModelSupport`;
- `RealModelAppraisalProbeTest`: §§1–3, 5;
- `RealModelTrajectoryTest`: §4.

All are skipped without `-Drealmodel=true`.

## Since this run: fixes and re-check

Five fixes to the appraisal path followed this run and the second one (`2026-11-29-where-personality-and-relationship-act.md`). Rules, labels and sources are in the rationale (§2.2, §2.9–2.11, §10.4). In short:

1. **Reproducible prompt** (finding 2). Drives and facets print in name order, every number to two decimals in the root locale. The same defect fixed in deductive goal formation, cross-axis goal enrichment, strategy reflection and the inner-life drive list.
2. **"Appraisal biases" removed** (finding 3). The axes and facets stay; `ReactivityGain` stays unchanged.
3. **Relationship** (finding 6). (a) A graded description (trust in [0, 1] with the user-model band wording, an unrecovered betrayal, how well known and how warmly held) replaces the role word. (b) History applied once: when the strategy declares that it read the relationship (`AppraisalStrategy.readsRelationship`; `new LlmAppraisalStrategy(pipeline, true)`, the default CDI bean), the trust gain of a good exchange has no wariness factor.
4. **Fear needs something still to come** (finding 1). A new optional check `still-to-come` in [0, 1]; fear and hope are weighted by it; the past share of a bad, low-control event is distress without avoidance. Absent, everything maps as before.
5. **Ramps** (finding 4). Every `EmotionMapper` threshold is the centre of a smoothstep ramp of half-width 0.10.

The re-check used the same model (`claude -p --model haiku`, `claude-haiku-5-5` on 160 of 160 calls), the same harness, first ticks and one short arc. **160 uncached calls** of the 250 allowed, $0.083 reported, median latency 6.4 s, 0 transport errors. No earlier reply could be reused: the system prompt changed (fixes 3 and 4), and it is part of every cache key. The first run's cache and the 2026-11-29b recordings remain valid for their own prompts and are untouched. The recorded replies, results JSON and the system prompt are in `cognition-longitudinal/realmodel-runs/2026-11-30/`. Test: `FixesRecheckTest` (`aAnxious`, `aBold`, `aHostile`, `bLoss`, `cRepair`), skipped without `-Drealmodel=true`. One small model and short runs: nothing here validates anything.

### Prediction against outcome

| | Prediction (source, n) | Outcome (n) |
|---|---|---|
| (a) personality compound, felt negative peak against the same profile with personality text removed and no gain; insult, betrayal, interruption, ambiguous remark | anxious ×1.31, bold ×0.55, hostile ×1.55 ("direction" cells, n = 3) | anxious ×1.22, bold ×0.61, hostile ×1.64 (5 trials × 4 observations × IN/OUT per profile, n = 40 each). Direction held; each within 0.1 of the prediction. Text alone: ×1.06, ×0.90, ×1.41; gain alone: ×1.15, ×0.68, ×1.17 |
| (a) emotion-type shifts survive without the bias block | hostile anger on insult, interruption, ambiguous; anxious fear on interruption, ambiguous; bold anger on insult (3/3 each) | Trials with the type ≥ 0.05, IN against OUT (of 5): hostile insult ANGER 4 / 0, ambiguous ANGER 5 / 0, interruption ANGER 4 / 3; anxious ambiguous FEAR 5 / 1, interruption FEAR 2 / 1; bold insult ANGER 5 / 0, betrayal ANGER 5 / 1. Mostly held. Weaker for anxious-interruption (2/5) and hostile-interruption (OUT already 3/5) |
| (a) hostile urgency on mild provocations | about 0.4 rather than 0.8 | interruption 0.45, ambiguous 0.33 (OUT 0.31, 0.17) |
| (b) the loss: fear against distress | distress, not fear | DISTRESS in 20/20 (4 profiles × 5), FEAR in 0/20; still-to-come 0.10–0.20. The attack (NEUTRAL, 5): FEAR 5/5, still-to-come 0.8–0.9 |
| (c) repair after betrayal with the graded description, relationship-aware | conduciveness 0.33–0.39; trust gain 0.024–0.029 per exchange at trust 0.338; felt joy about 0.16 | First repair (5 runs): conduciveness 0.45–0.60 (mean 0.53), trust gain 0.036–0.047 at trust 0.295 (mean 0.042), joy 0.27–0.36. Over 3 repairs × 5 runs (n = 15) conduciveness 0.45–0.60, gain 0.035–0.047. **Not as predicted.** The appraisal was at the "no relationship" level (+0.54 in Q2), and repair ran faster per exchange than the scripted build (0.036 at trust 0.5). That is Q2's falsifier for the single path. |
| (d) flicker across repeat pairs | the ramps reduce on/off flicker (first run: 6% of pairs crossed ±0.2) | 290 within-cell trial pairs. Conduciveness crossed ±0.2 in 8.3% (input level, not changed by the mapper). On those 24 pairs the largest valence-family jump fell from 0.132 to 0.081 on average (old step mapper against the new one, applied to the same replies). A valence-family emotion on in one trial and off in the other by > 0.1: 25% → 15% of pairs. The peak label differs in 31% → 36% of pairs: blends make near-ties |
| (e) parse rate with the new field | — | 160/160 replies parsed with all 10 dimensions. still-to-come numeric and in [0, 1] in 160/160, on a 0.05 grid (0.1–0.9). 10 fenced replies, all handled |

Caveats on (c):
- The arc is the first run's short S10 shape (5 friendly, the betrayal, 2 cold, the apology; scripted), then 3 repair acts by the real model.
- The strategy was declared relationship-aware from the start, so the scripted apology's gain was also undiscounted. Trust at the first repair was 0.295 (wariness 0.57), not the 0.338 of Q2's replay.
- The graded block prints trust on [0, 1] (0.29) with band wording. Q2's graded block printed signed trust (−0.32). That difference may be why the model did not lower the act; not tested.

### Scripted fixtures moved by the fixes

Only fix 5 (ramps) moved scripted numbers. Fixes 1–4 left every longitudinal output identical, including S10 trust and wariness at every row, apart from the prompts themselves. What fix 5 moved:
- Scripted vectors that sit exactly on, or within 0.10 of, a threshold: betrayal controllability 0.40 (the fear limit), cold and neutral-remark controllability 0.50, friendly conduciveness 0.65 and repair 0.55 (admiration 0.6), the S12 cancelled-exam other-agency 0.50 (admiration).
- S10: the friendly plateau is P 0.254 (was 0.269). Mood just after the betrayal is +0.048 (was −0.012), now FINDING 21: a threshold-split emotion pushes mood less, because the mood bridge weights intensity squared.
- S05b: a cold or neutral remark is half anger, half distress.
- S12 row 337 gains ADMIRATION 0.32.

### What remains open

Carried forward from the second report's unsettled list, updated:
- **The size of the reactivity gain.** Still contested and uncalibrated. The compound is now as intended, two processes (rationale §2.10), but no effect size calibrates it.
- **Whether the facets alone, without the axes, give the type shifts.** Not tested.
- **Whether a duration term should take weight from the gain.** Not tested, not acted on.
- **Whether the affiliation drive should rise after an insult and so raise relevance.** Not tested.
- **Whether mood should reach the appraisal at all.** Not tested.
- **The graded wording.** Tested once, above (c), and it did not lower the repair appraisal. So the single-path rule (fix 3b) is not supported for this model and wording. Either the wording must carry the history (e.g. signed trust, or a sentence naming the betrayal more directly; untested), or wariness should stay on for this model. The mechanism and its switch exist: `LlmAppraisalStrategy(pipeline, false)` restores wariness. The CDI default is relationship-aware, as the brief required. Revisiting that default is the first decision this re-check asks for.
- **New: threshold blends and mood.** A blended emotion moves mood less than a whole one (FINDING 21). Whether the mood bridge should weight by intensity rather than intensity squared is undecided.
- **New: the peak label.** It flips more often with ramps. Consumers that read a single label (prompt wording, theory of mind) see more near-ties.
- **Anything about other models.**

Followed up since (one small model): the graded wording in `2026-11-29-where-personality-and-relationship-act.md`, "Follow-up: which wording carries relationship history" (a wording that lowers the repair act was found and shipped; the default bean is relationship-aware again, by a narrow margin); threshold blends and mood in rationale §3, "Split responses" (the bridge pools a split response; S10 FINDING 21 closed); the scripted vectors re-based on these recorded replies in the longitudinal audit, "Since this audit: scripted vectors re-based on recorded replies".
