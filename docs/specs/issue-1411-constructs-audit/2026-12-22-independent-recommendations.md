# Independent recommendations on 18 open questions about the cognitive TCK

**Issue:** casehubio/neocortex#1418
**Kept as:** the record of an independent check of the questions in `cognitive-tck/TODO.md` (Waiting on the owner). Copied as written; only home-directory paths are shortened. What was taken from it is in that section of the to-do list.

Written 2026-12-22 by an independent reviewer. No model was called. Nothing in any repository was edited.

**Conventions.** Paths are relative to `the repository root` unless they start with `/`.
Line numbers are as read on 2026-12-22; `TODO.md`, `NOTES.md`, `ORIENTATION.md` and `decisions.md` were being
edited while this was written, so their line numbers may have moved. "Kit" is `cognitive-tck/`. "D11" and the
like are the decisions in `specs/issue-1411-constructs-audit/decisions.md`.

## What I did, and what limits these answers

- Read in full: `cognitive-tck/ORIENTATION.md`, `README.md`, `GB-001.yaml`, `GB-002.yaml`, `GB-004.yaml`,
  `characters/W.yaml`, `roles.yaml`; citation audit 3; the worlds catalogue; the work and work-end skills;
  issues #1411, #1418 to #1431 and #1446; `Verdict`, `TemplateTextGenerator`, `CognitivePreambleGenerator`.
- Read in the parts cited, not end to end: `decisions.md` (D1 to D14 early on, D3, D14 and D15 again at the
  end); the grid design (sections 4, 8 and 11 and the lines cited); the engine inventory (sections 5, 6, 8, 9,
  11 and 13); `FINDINGS.md`, `DEAD-ENDS.md`, `COGNITIVE-TCK.md`, `results.yaml` and the fifteen data files (by
  search and by their counts); the allowed parts of `TODO.md` and `NOTES.md`; the kit's other classes; the
  seeding classes; the appraisal path (`LlmAppraisalStrategy`, `EmotionMapper`, `ProspectEmotions`,
  `AppraisalPromptSection`, parts of `AppraisalTickParticipant`); the system prompt renderer; four eidos files.
- Ran, with no model: the kit's `prompt GB-002 emergent` command (twice); the kit's offline tests (no failure
  output); a count over the stored reading files with a script fed on standard input; a JVM argument-encoding
  test fed on standard input; an in-memory `sqlite3` check of full-text query syntax.
- **Not independent on two questions.** Outside the off-limits section, under "Open, not yet ordered" in
  `cognitive-tck/TODO.md`, I read a "Suggested:" line for matrix rows N1 and N2 before forming a view. That
  bears on **Q10 and Q11**: do not count those two answers as independent.
- **One accidental read inside the off-limits section.** `TODO.md` grew while I worked. A later read of what had
  been lines 72 to 82 landed inside "Waiting on the owner": the group heading "About the game the kit leads to"
  and item **Q20** with its recommendation. Q20 is not one of my 18. It names Q5 only as the source of a cast
  size ("the number of characters that class keeps apart (Q5)") and gives no recommendation on any of my 18. I
  read nothing else of that section, and nothing of `NOTES.md` from the heading "2026-12-22. What the kit is
  for".
- **Seen late, after my views were formed.** Near the end I listed the branch's commits and read the part of
  `TODO.md` from "Next, in order" onward again. Two commit subjects (`df8afe739`, `3f89e78a1`) and two to-do
  items there say that the command-line route to a model adds text of its own to every call, and that no run is
  made until the route is clean. That bears on **Q3, Q7 and Q12**. My view on Q12 (the 120-call repeat should
  not stay first) was already formed; the route finding I then checked for myself on the stored readings (see
  Q12) and added to Q3 and Q7. Count those three as informed by that reading.
- I did not open the coordinator's scratch scripts in the scratchpad folder (names such as
  `characters_apart.py`), since they may hold the other reviewer's analysis.
- **Departures from "write only the report".** I created two listing files in the scratchpad (not in a
  repository) and deleted them at once. The allowed Maven commands wrote build output under
  `cognitive-tck/target/`. I used `gh issue view` as allowed and one read-only `gh issue list --search`.
- **The repository moved while I worked.** The branch gained commits (45 ahead of main at the end), and
  `decisions.md` gained D15. Line numbers for the kit, the seeding classes, the appraisal path and the prompt
  renderer were checked again at the end. Those in the Q15 table were checked earlier in the session; the
  branch's later commits changed no Java file.
- **Questions that got less than they needed** are listed at the end.

---

## Q1. What a cell's result reports

**Recommendation.** Keep the three-way verdict exactly as it is, and add two things beside it: the 95%
interval of the contrast, and a marker "at ceiling" for a row where every reply goes one way (and "at floor"
where the word is never chosen in either form). A 20-against-0 row stays a pass for the question "can this
model show it"; it stops counting as a measurement in any comparison between arms or classes, where the table
should print "both at ceiling: no comparison" and not 0.00.

**Confidence.** High.

**Basis.**
- The scoring is `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/Verdict.java` (21 lines):
  `N = 20`; `of(more, less)` is `more - less >= 8 ? PASS : more - less <= 3 ? FAIL : UNCLEAR`;
  `contrast(more, less, n)` is `(more - less) / (double) n`. Its Javadoc calls it "a rule for reading our own
  runs at a pilot size".
- **The size of the difference is already reported.** `Result.java:48` has `contrast()`, and `KitTable.java:43`
  prints verdict, contrast and both counts in every cell. What is missing is the interval, which D7 ("counts
  with intervals and the analysis stated first") and the design section 8 ("Both counts are reported with
  intervals") already require. No class of the kit computes one.
- **The table reads saturation as agreement today.** `KitTable.java:48-58` prints briefed contrast minus
  emergent contrast under the heading "What the cognitive engine has still to supply".
  `cognitive-tck/COGNITIVE-TCK.md:44-45` shows 0.00 for opus and sonnet on GB-001 and GB-002. D13 says of
  exactly this case: "When both arms saturate (every reply one way) the comparison says nothing".
- Arithmetic of my own (score interval for a difference of two proportions, 20 a form):

  | Counts | Contrast | 95% interval |
  |---|---|---|
  | 20 v 0 | 1.00 | 0.77 to 1.00 |
  | 14 v 6 (weakest pass) | 0.40 | 0.09 to 0.62 |
  | 7 v 0 (unclear today) | 0.35 | 0.12 to 0.57 |
  | 0 v 0 | 0.00 | -0.16 to 0.16 |

  Every pass has an interval above zero. So do 28 count pairs that the rule calls unclear. A true contrast of
  0.90 (0.90 against 0.00) gives 20 v 0 in 12% of draws, and 0.85 in 4%: a zero gap between two saturated arms
  cannot tell "the engine equals the brief" from "the engine is 0.10 short".
- The threshold is a size, not a level of evidence. A true 0.70 against 0.30 passes 58% of the time at 20 a
  form (the design's section 11 says "a little over half"), and a true effect at the threshold passes about
  half the time at any n. More replies do not make the three-way verdict stable for a middling effect; the
  contrast with its interval is the stable report.
- D14 sets the frame: "each cell is run from the smallest class up and stops at the first pass". The result
  with content is then, for each scale, the hardest step passed and the first failed. A 20 v 0 on the hardest
  step written is "ceiling not found on this scale", which is a result of its own kind at the level of the
  scale, not of the cell.

**What it would take** (kit only, no engine change, about a day):
- `Verdict.java`: add `interval(more, less, n)` and `atCeiling` / `atFloor`; make the thresholds proportions of
  n (0.40 and 0.15) so n can vary. Do not change what `of` returns for n = 20.
- `KitChecks.java:228` re-derives every recorded verdict with `Verdict.of(r.more(), r.less())`. A changed rule
  would fail every recorded row; an added marker does not. It must pass n once n can vary.
- `KitTable.java:28` (legend), `:43` (cell), `:48-58` (gap), `:59-71` (profile: a mean contrast over saturated
  rows is not a mean of measurements).
- `results.yaml` rows need no change: the interval and markers are computed from the counts. Regenerate
  `COGNITIVE-TCK.md` with the `table` command; update `KitTest` / `CognitiveTckTest` expectations.

**Could not determine.** Whether the 20 trials of a form are independent draws. Each is a separate command-line
call with an identical prompt (`Runner.java:117`, the salt is only a cache key; `RealModel.java:272`), and
the sampling settings are the command-line tool's defaults, recorded nowhere. An interval assumes independence.
Recording the tool's version and settings in each data file would settle it for future runs.

**Owner's call?** No. D7 and D13 already ask for it. The name of the marker is preference.

---

## Q2. Start-up memories (cold-start seeding)

**Recommendation.** New cells run with seeding **off**. "Computed parts kept, fixed wording dropped" cannot be
had from the shipped seeder without an engine change, and what it would keep still prints stock wording. Record
the loss of the goals section as an engine finding and file it: a goal for each drive exists today only because
the seeder wrote it.

**Confidence.** High on what the code does. Medium-high on the recommendation.

**Basis: what is stored.** All in `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/`.

| Stored | How many | Fixed in code | Computed |
|---|---|---|---|
| Formative memory (an experience that carries a feeling) | one per kept situation, at most 24 | First-person text from 20 templates and 1 fallback, keyed by category and tendency (`TemplateTextGenerator`), for example "I find myself drawn to new people readily. There's something about connection that feels natural and worth pursuing."; confidence 0.8 | Which template (by settling the CAPS network for this make-up, `SeedContentPlanner.java:39`, kept at strength 0.15 or more); pleasure, arousal, dominance |
| Belief node | one per kept situation | Belief text from the same templates ("Relationships are worth the vulnerability they require."); confidence 0.8 | The same |
| Behavioural node | kept situations at strength 0.3 or more (`SyntheticGraphWriter.java:53`) | Name pattern, trait `CapsGenerated` | Which tendency; strength as confidence |
| Mood points | 6 | Shape (sine and cosine, weights 0.5 / 0.3 / 0.4), reason "synthetic-baseline", dated 7 to 2 days back (`SyntheticGraphWriter.java:125-`) | Baseline from make-up; swing from the strongest tendency |
| Drive goals | 4 | Text, the same for every character (`SyntheticGraphWriter.java:162-167`, "Connect with others — maintain meaningful relationships") | Nothing at writing; the priority is computed each tick |
| Affinity goals | one per declared affinity | Two fallback phrases | From the affinity profile |

The situations are the first and last input node by id in each CAPS category, each with the description
written on that node (`SituationDeriver.java:30`).

**Basis: how it is switched.**
- It runs once, on the first tick of an agent, when a seeder is configured (`cognition/.../core/CognitionCore.java:406-421`;
  `CognitivePipelineBuilder.java:563`: `if (coldStartSeeder != null && coldStartEnabled)`). The builder's default
  is `coldStartEnabled = true` (`:134`); the factory's is `casehub.cognition.cold-start.enabled`, default true
  (`CognitionCoreFactory.java:130-133`).
- It is skipped when the agent already has any experience memory (`CognitiveGraphColdStartSeeder.java:58-60`).
- The kit turns it on: `cognitive-tck/.../engine/Engine.java:266-267`,
  `.coldStartSeeder(new CognitiveGraphColdStartSeeder(...)).coldStartEnabled(true)`.
- The seeder takes no settings: `CognitiveGraphColdStartSeeder.java:70-74` passes `GenerationConfig.defaults()`,
  and `CognitiveGraphGenerator.java:33` is `SeedTextGenerator textGen = new TemplateTextGenerator();`.

**Basis: what it puts in the kit's prompt.** Printed with the kit's own command, no model
(`prompt GB-002 emergent`). Two of the five sections are wholly seeded:
- `[BEHAVIORAL]`, the same in both forms: "You have an emerging pull toward turning your attention elsewhere in
  moments of chaotic or volatile environment where anything could happen without warning. You have an emerging
  pull toward settling down together with someone in moments of observable distress in another agent — crying,
  trembling, visible anguish." Its preface calls these "deep tendencies shaped by accumulated experience". W
  has had no such experience.
- `[GOALS]`: the four drive goals. Unmet form: "Connect with others" first at priority 0.50. Met form:
  "Understand new things" first, "Connect with others" at 0.15. The only producer of that goal text in the main
  sources is `SyntheticGraphWriter.java:165`.

So the recorded emergent passes on GB-001 and GB-002 were made with a goals section that exists only through
seeding.

**Why off.**
- D11: "no remembered text is hand-written, slot-filled or scripted". The seeder writes up to 24 memories and
  24 beliefs in fixed first-person wording, chosen by make-up. That is slot-filled memory. Seeding **on** cannot
  stand with D11 for new cells.
- Under D11 a past is put through the engine as events. The first event is the first tick, so with seeding on
  the templates are written before the first real event is stored.
- The mood points and the stamps on seeded memories and nodes use the wall clock (`Instant.now()`,
  `SyntheticGraphWriter.java:77, 95, 113, 131`), not the engine's clock. The kit runs on a simulated clock.
  Anything that reads those dates depends on the day the test is run. I did not trace a reader.
- Off in the kit removes nothing from the engine. The seed wording is in the provenance register as
  `unsourced` (`TemplateTextGenerator.java:10`, `PROVENANCE(seed.template.wording)`), and `CLAUDE.md` says an
  unsourced term is not deleted until shown wrong. Whether D11 is that showing for the engine's seeder is a
  separate question for the owner; the kit's cells do not have to wait for it.

**Can each option be had without an engine change?**
- **On:** yes, as now.
- **Off:** yes. `coldStartEnabled(false)` or no seeder, in `Engine.java:267`. It has to be a setting of the
  cell and not a global change: `CognitiveTckBridgeTest` compares the kit's prompt for GB-001 and GB-002 with
  the earlier harness character for character, so the old entries keep seeding on to reproduce what was run.
- **Computed kept, fixed wording dropped:** no. `SyntheticGraphWriter.write` (`:32`, public) always writes the
  memory and the belief for every unit; the behavioural node writer is private (`:106`). And a behavioural node
  with no template text still prints the stock situation description (see Q8b).
- **Drive goals only:** yes, without an engine change: a seeder of the kit's own (`ColdStartSeeder` is a public
  functional interface in `cognition-api`) calling the public `write` with no units and
  `generateAffectTrajectory = false`. I do not recommend it: the kit's host would then be the thing that puts
  goal text into the store, and D12 asks that a fault be placed before it is covered. With seeding off, checks
  B and C show the gap with no call.

**Could not determine.** The exact prompt with seeding off: the kit has no switch, so printing it needs a kit
code change, then the `prompt` command. How many memories and beliefs a neutral W is given: the prompt shows
two behavioural lines and four goals; the stores were not printed. Whether CAPS strengths can reach 1.0 (it
bears only on a "threshold 1.0" trick, which I do not recommend).

**Owner's call?** No for on against off (D11 settles it). Yes for whether the drive goals are kept by a
kit-side seeder until the engine writes them by rule.

---

## Q3. What the public test consists of

**Recommendation.** The public test is the arms with no engine in the path: the briefed arm now, and the
plain-history arm when it exists. Results through the engine go in a separate table, named as a result about
the architecture and stamped with the engine's commit.

**Confidence.** Medium-high.

**Basis.**
- Aim 3 (`cognitive-tck/ORIENTATION.md`, "What it is for"): "Open, run the same way on any maker's model, and
  hard to learn by rote."
- D14's own rationale already says it: "Where each class stops when briefed is the result with the most use: it
  is the public test's content".
- D13: "A fail has three possible owners: the engine, the model, the item." A public score that includes the
  engine's arm moves whenever the engine changes, so it is not "run the same way" from one month to the next.
- The engine is not neutral between makers today. The only model client is the Claude command-line tool
  (`RealModel.java:272`). The reading step's ramp width was set from one maker's small model
  (`cognition/.../appraisal/EmotionMapper.java:37-39`: "the real model's values lie on a 0.05 grid (99.3%) …
  mean |diff| 0.04–0.07 over 190 repeat pairs"). `cognitive-tck/roles.yaml:6`: "the engine's own model seams
  are filled by scripted stand-ins today".
- The briefed arm needs only an entry file and a chat interface: the brief is the system prompt
  (`KitTable.java:25` says so) and the user message is the situation and the request (`Entry.java:37`). The
  plain-history arm is also "no engine" (design, section 4 table, row P).
- **The present route is not "the same way" even for the briefed arm.** The kit reaches a model through a
  command-line tool, and that tool adds text the kit did not write. My own fit over the 1,754 distinct stored
  readings: recorded input tokens = 1,300 + 0.384 × the characters the harness sent (r² 0.992; the characters
  range only from 4,319 to 5,748, so 1,300 is a long extrapolation). The kit's own data files hold no token
  counts. A public test needs a client that calls a maker's interface directly, with the brief as the whole
  system prompt and the token count recorded. `TODO.md` now has that item.
- Why add plain history to the public test: the brief states the feeling outright ("W has wanted company more
  with every hour"), and sonnet and opus are at 20 v 0 on every briefed entry but one. An arm that gives only
  what happened asks more of the model and still needs no engine.
- "Hard to learn by rote" can only rest on D10: entries are public and never edited, so an old batch can be
  learned. The public figure should be the first-run result on a batch drawn after the model's release.

**Could not determine.** What another maker's interface would need: there is no second client, and `TODO.md`
has an open item on it. Whether makers would want the engine's printed prompts as a third, static arm: it is
technically possible for the writing role (the `prompt` command prints them with no model), but it would test
reading this engine's wording, and it changes with every engine version.

**Owner's call?** Yes, in part: what to publish is the owner's. The evidence leans as recommended.

---

## Q4. Measuring the model that reads a situation

**Recommendation.** Yes: put a designed probe of the reading step in the design, as the foundation under arms
R and E, run from the smallest class up. Size: 300 calls for a class to begin (10 checks × 6 settings × 5
graded steps, one draw each), then two more draws (600 calls) only on the checks that kept their order. The
next class is run only on the checks the class below failed.

**Confidence.** Medium.

**Basis from the code.**
- The step: `cognition/.../appraisal/LlmAppraisalStrategy.java` returns a narrative, ten numbers and targets;
  `EmotionMapper` maps the numbers with ramps of half-width 0.10 (`RAMP_HALF_WIDTH`), 0.20 for still-to-come.
  There are 23 ramp centres over the ten checks; one check has four (conduciveness: -0.2, 0, 0.2, 0.6).
- **Five steps** is the least that can put one step between each neighbouring pair of four cuts.

**Basis from the stored data** (my own recount of `cognition-longitudinal/realmodel-runs/`, no model):
- 1,894 files; 1,754 distinct readings; all `claude-haiku-5-5`; five versions of the instructions; 36
  situation texts, of which 16 have fewer than 10 readings and one has 466.
- 363 prompts were asked more than once (2,083 pairs). Spread within one prompt: mean standard deviation 0.03
  to 0.05 for nine checks, 0.07 for still-to-come. That is about one step of the model's 0.05 grid. So a
  repeat tells little that a new setting does not, except near a cut.
- Pairs that fell on different sides of a cut: 17.4% and 14.8% at controllability 0.4 and 0.5; 15.5% at novelty
  0.3; 17.2% at internal standards 0.6; 19.2% at still-to-come 0.5; under 4% at every conduciveness cut. The
  inventory's three bands (section 6.7) hold on this recount.
- 48% of novelty readings are within 0.05 of the cut at 0.3. Novelty above 0.5: 45 readings. Conduciveness
  above 0.6: 79. Relevance at or below 0.2: 21.
- What the data cannot do: the situations were written for other tests, so a check and a situation cannot be
  told apart; one model; earlier instruction versions. 304 of the 1,754 were made with an "Appraisal biases"
  block in the message that the code no longer sends (`LlmAppraisalStrategy.java:281-285` records its removal).

**Why this size.**
- **Six settings.** A check then has 30 points (6 × 5) for rank agreement between the intended step and the
  reading. At a true agreement of 0.8 the 95% interval is 0.61 to 0.90; with four settings (20 points) it is
  0.54 to 0.92. Six ladders all in order has a lower bound of 0.61.
- **One draw first, then three.** Order and reach need one draw, because readings barely move on repeats.
  "Held on repeats" needs pairs, and is only worth asking where the order held: 3 draws give 90 pairs a check.
- **Unequal effort is justified.** D13: "Which steps get calls is chosen from measured data". The stored data
  says where: controllability, novelty, internal standards, still-to-come, and the sides barely reached.
- Write the pass rule before the run: for each check, the order, the reach on both sides of each cut, and the
  share of repeat pairs split at each cut.

**Three conditions.**
1. A situation cannot be made to move one check alone. Read all ten numbers at every step and report what
   moved off target. The inventory reports 11 of 36 pairs of checks correlating at 0.5 or more.
2. First a no-call pass: each ladder through the scripted pipeline with hand-set numbers, to show the mapper
   gives the intended emotions at each step. That tests the item.
3. Hold the character fixed (neutral make-up, mood and drives). Make-up is Q5's factor.

**A doubt this would also settle.** The stored readings were made by the same kind of client, which passed the
instructions as a command-line argument (the first client, commit `bdd6835ce`). The stored instruction file
`realmodel-runs/2026-12-02/system-1e0c3750fd7f.txt` holds 14 characters outside ASCII, 9 of them the signs in
the calibration lines (`:24-30`, for example "novelty ≥ 0.7"). If those runs had no UTF-8 locale (Q12), the
model was shown "novelty ? 0.7". The repository cannot say. The same route also added about 1,300 input tokens
of its own to each of those calls (Q3). The probe should be run only through a route whose input is accounted
for.

**Could not determine.** What a call costs on the larger classes (the stored files record a median of 0.0005
USD a call on haiku, 0.98 USD for all 1,894; nothing for the others). Whether a larger class also answers on a
0.05 grid. Which instruction version is current against the five stored (I did not hash the present text).

**Owner's call?** No on whether; yes on the budget.

---

## Q5. Telling characters apart

**Recommendation.** Measure it with the kit's own pair, the make-up being the one thing flipped, and report
the largest set of characters in which every pair is kept apart, on two ordered scales (how many characters;
how small a difference), for each role. Do the no-call census first, then the reading role, then the writing
role.

**Confidence.** Medium.

**Basis: what in a make-up can differ, and what of it reaches a prompt.**
- What a make-up holds: five disposition axes, a delegation flag, a weighted disposition profile, a style
  profile, two type codes, 25 facets, situational profiles
  (`~/claude/casehub/eidos/api/src/main/java/io/casehub/eidos/api/AgentDisposition.java:5-17`).
- What crosses into the cognitive modules: the primary term of each axis, the disposition profile, goal names,
  and the facets scaled to 0 to 1 (`cognitive-eidos/.../EidosCognitiveProfileBridge.java:43-65`).
- **To the reading model, directly:** the five axes as words, and facets by name and score, but only those at
  0.5 or more (`LlmAppraisalStrategy.java:320-322`: `.filter(f -> f.score() >= 0.5)`). The low half of every
  facet is never shown: a character at 0.1 and one at 0.4 on a facet give the same message on that facet. The
  instructions give guidance for two facets by name (Callousness, Grandiosity).
- **After the reading, mechanically:** two gains (`ReactivityGain.java:41-44`) and the habituation rate. The
  other five derived appraisal weights reach no live computation (Q16b).
- **To the writing model:** the system prompt's `## Personality` block, if the system prompt is sent and the
  profile is not empty (`CognitiveSystemPromptRenderer.java:108-111, 134-147`); numbers and sentence choices
  in sections, through derived settings (the inventory counts 236 of 284 register terms in
  `CognitiveDerivationEngine`; I did not recount); and seeded behavioural lines, if seeding is on.
- **By archetype alone: 16 people, not 48.** I checked this (Q16g). The profile is eight function weights:
  0.35, 0.20 and six equal shares
  (`~/claude/casehub/eidos/vocab/src/main/java/io/casehub/eidos/vocab/MbtiTypeTerm.java:36-38, 62-80`).
  `ArchetypeDeriver` sets no facets. In the system prompt such a profile prints as eight two-letter codes with
  one-decimal weights, which leans on what the model knows of the typology: a type word by another route. The
  worlds catalogue section 4 says "No type words". Do not draw casts by archetype.
- In the kit today a neutral W has every facet at the midpoint and no disposition profile
  (`Engine.java:274-286`), so nothing of make-up is tested.

**The measure.**
- **Unit.** Two characters, one moment, one counted word: the kit's pair. D12 already has it ("For each facet a
  pair flips that facet alone"). A pair is kept apart when its contrast's interval is above zero.
- **How many.** K characters each run on M moments give every pair from the same replies. The number kept apart
  is the size of the largest set in which every pair is kept apart on at least one moment, with the criterion
  written first. D15 (added to `decisions.md` while I worked) needs exactly this figure: "The cast is no larger
  than the number of characters that class keeps apart, as the kit measures it."
- **Scales** (D13 names both): K = 2, 4, 8, 16; and the difference in one facet, from 0.9 against 0.1 down to
  0.6 against 0.4.
- **Beside it** (Q6a): for the reading role, the share of variance between characters against within one
  character's repeats, for each check.
- **Report the size with the separation.** Citation audit 3, source 1 (read in full): every model with
  fidelity above 0.9 had a mean effect size above 6. A measure that rewards separation alone rewards
  caricature. The reference is the briefed arm on the same pair; D12 already says the engine above the brief
  "is too much".

**Order.**
1. **No calls.** For one moment and one past, print the engine's prompt and the reading message for each
   candidate make-up. Count distinct texts and list the lines that differ. Do it for each of the 25 facets at
   0.9, 0.5 and 0.1, and for the 16 archetype profiles. Two make-ups with the same texts cannot be kept apart
   by any model. This is the engine's own ceiling, and it picks the pairs worth calls.
2. **Briefed pairs**, smallest class first: what the class shows when the difference is stated plainly.
3. **Reading role:** K characters × M moments × 3 draws. With K = 8 and M = 6 that is 144 calls.
4. **Writing role through the engine** on the pairs of step 2. With K = 8, M = 6 and 20 replies it is 960
   calls, which is why it comes after the cheap steps have chosen the pairs.
5. Grow K and shrink the difference until the class stops; then the next class (D14).

**Could not determine.** Which sections change with which facet: step 1 establishes it; I did not read
`CognitiveDerivationEngine` method by method. How many values each disposition axis has. What the
`PersonalityMetadataEnricher` does with the weights it reads.

**Owner's call?** No on the measure. Yes on K, M and the budget.

---

## Q6. Methods from published work

**Recommendation.** (a) Adopt, for the reading role and for Q5. (b) Adopt in a small form: n as a setting, and
a second independent draw by a rule written first; not a subsampling study. (c) Do not adopt now; record it as
a condition for any claim about people.

**Confidence.** (a) high, (b) medium-high, (c) high.

**Basis.**
- **(a)** D13 already cites it (source 1: "variance between characters against variance within one"). The
  reading step returns numbers, so it applies directly, and the stored data has what it needs in kind: 363
  prompts asked more than once. For counted words its equivalent is the pair's contrast with its interval.
- **(b)** In source 1 the check is on the number of personas (50 to 1,100), not on replies. The kit's
  equivalent has two parts. First, n is a constant with fixed thresholds (`Verdict.java`: `N = 20`, 8 and 3),
  and `KitChecks.java:228` assumes it. Second, a repeat. `README.md:198` already lists it among what a paper
  would need: "Larger counts with intervals, and repeat draws. Twenty per form on one draw is a pilot size." A
  fixed two-stage rule (20 a form; 20 more when
  unclear; the same proportions) by my arithmetic: with no true difference, unclear falls from 12.6% to 3.9%
  and a false pass stays at 0.8%; a true 0.70 against 0.30 passes 69% in place of 58%. It mostly clears false
  "unclear" rows. It does not rescue a middling effect; see Q1.
- A repeat must use new trial numbers: the reply cache is keyed on model, prompts and salt
  (`RealModel.java:176-181`), so the same trial numbers return the same replies.
- `DEAD-ENDS.md` row A5 records that the word listed last gains 6 to 7 of 10 whatever the state. The pair
  cancels that to first order, but it can make or prevent saturation, so the reversed word order in the
  design's section 8 should stay.
- **(c)** D13 rejected it for now: "Aim at matching people — needs human reference data the project does not
  hold". `README.md`: "Our own runs show what a model does with a text. They do not show how people differ."
  The aims claim nothing about people. Citation audit 3, section 4: of the repositories found, one has no
  licence set and one is "research use only, no commercial use"; "No data file or code was opened or run".
  Every `science:` line of the four entries is `unsourced`.

**Could not determine.** Whether any published human data fits the kit's items: six of the seven papers were
seen as abstracts only.

**Owner's call?** (c) only: whether the kit will ever claim likeness to people. Until it does, the evidence
says no.

---

## Q7. The engine's system prompt

**Recommendation.** Yes: new emergent cells send the engine's own system prompt, then the sections. Measure
the switch once as a cell of its own on the smallest class, and pin in every result which configuration "the
engine's prompt" was.

**Confidence.** Medium-high. The size of its effect cannot be known without calls.

**Basis: what each contains.**
- **Sent today.** `Engine.prompt()` (`cognitive-tck/.../engine/Engine.java:333-341`) renders the sections only.
  For GB-002 that is five tagged sections: behavioural, drives, curiosity, goals, search budget. Nothing in the
  system text names W or says who "you" is; the request names W and asks for W's voice. `NOTES.md` (the note
  of 2026-12-21) and the `constructs:` of GB-001 say the same.
- **The engine's system prompt for a character that is not briefed**
  (`cognition/.../prompt/CognitiveSystemPromptRenderer.java`, `renderEmergent`, `:96-115`): `# <name>`;
  `## Personality`, a list of profile terms with one-decimal weights, only if the profile is not empty;
  `## Prime Directives` if there are hard constraints; `## Your Mind` and the preamble. Briefing and voice are
  left out.
- **For the kit's W** that is `# W`, `## Your Mind`, and the whole preamble: the kit builds with
  `CognitionConfig.all()` (`Engine.java:232`; `cognition-api/.../core/CognitionConfig.java:132-134` enables
  every subsystem). The preamble (`CognitivePreambleGenerator.java`) opens "You have an inner life." and has
  one or two sentences for each enabled subsystem, for example "You have goals that emerged from your
  motivations; you pursue them and reprioritise when circumstances change." W has no profile and no
  constraints, so no other block prints.

**Why yes.**
- Aim 1 measures "the engine's own prompt". A host sends the system prompt; the design's section 4 already says
  arms D and E do. The kit tests a prompt no host would send.
- It is the same in both forms of a pair, so it cannot make a contrast by itself. It can move the level, which
  is why the switch is measured once and not assumed.
- It ties "you" to W. Today the model has to infer that.

**Three cautions.**
1. **The preamble is built from switches, not from what prints.** With every subsystem on it says "Your
   emotional state colours your manner, your tone and your choices", while the kit's prompt has no mood line
   and no emotion line (#1429 holds, Q15). Check C should set preamble sentences against the sections present.
2. **"The engine's prompt" is a configuration, and the kit's is already not bare.** `CognitionConfig.all()`
   turns on the directive prefaces (`CognitionCore.java:1524-1529`; texts in
   `cognition/.../prompt/DirectiveSection.java:13-45`), for example "The strongest of them most shapes what you
   want to talk about — high curiosity draws you toward probing questions, high affiliation toward
   connection". `docs/research/2026-11-28-longitudinal-audit.md:904` records that sentence as a rewording of
   "The strongest drive should steer what you choose to talk about". Name the configuration in each result:
   system prompt, prefaces, seeding, classifier, which seams are scripted.
3. **The personality block is formatted with the default locale.** `String.format("%.1f", …)`
   (`CognitiveSystemPromptRenderer.java:143`) prints a comma in some locales and rounds six small weights
   to one digit. A public test needs a fixed locale there.
4. **Through the present route it would not be the only system text.** The command-line tool adds about 1,300
   input tokens of its own to a call (Q3; my fit on the stored readings). "The engine's prompt as a host would
   send it" can be claimed only through a route whose input is accounted for.

**Could not determine.** Whether it changes a result (calls). What a default host has for the directive
prefaces: I found no key for it in the defaults file or the factory.

**Owner's call?** No.

---

## Q8. Three readings of standing rules

### (a) A model reads the situation into ten numbers; fixed code maps them to emotions

**Recommendation.** Within the rule. Four neighbours on the same path are not, and one of them is wired by the
kit itself.

**Confidence.** High.

**Basis.**
- The rule (`README.md`, "Rules that do not bend"): "Only a model reads a situation. Mechanical code may
  retrieve, order and compute over stored values … it never decides what a situation means."
- The model reads the situation with the character's state before it (`LlmAppraisalStrategy.java:288-359`:
  drives, mood, disposition, relationship, traits). `EmotionMapper` then computes over those numbers. It is a
  fixed model of which pattern of appraisal is which emotion, the same for any person and any event. It never
  sees the situation's words.
- Mechanical code that does read the situation's words:
  1. `caps-engine/.../RuleBasedSituationClassifier.java`: keyword match against node vocabularies. The kit wires
     it (`Engine.java:248`), and it runs on every observed tick (`AppraisalTickParticipant.java:480-491`).
     `ORIENTATION.md`: "Category keywords do not work." `CLAUDE.md`: "There is deliberately no keyword default."
     The factory wires a classifier only when a host supplies one (`CognitionCoreFactory.java:246-248`).
  2. `cognitive-index/.../prospect/Anticipation.java:116-134` decides by word matching which held fear or hope
     an observation is about; used at `cognition/.../anticipation/AnticipationTickParticipant.java:91, 108`.
  3. Habituation counts "the same thing again" by a hash of the words (`LlmAppraisalStrategy.normalizedHash`),
     so the same slight in other words is a new event.
  4. Recall asks the store for the observation's own text (`cognition/.../gut/GutFeelingParticipant.java:76-77`;
     #1426).

### (b) Stock descriptions of kinds of situation

**Recommendation.** Not within D11 as written. Two of their three uses are plain breaches and both are on in
the kit; the third needs the owner to narrow D11 or change the engine.

**Confidence.** Medium (the facts are certain; "within the rule" turns on how D11 is read).

**Basis.**
- D11: "Nothing in the engine, the kit's host or a character file carries knowledge of a kind of person or a
  kind of situation".
- `caps-engine/src/main/resources/caps-topology.yaml` has 92 `description:` lines on nodes that also carry
  weighted keyword vocabularies; line 433 is "Observable distress in another agent — crying, trembling, visible
  anguish". It is one file for every character; only the connection weights are scaled for each character (its
  header, lines 6 to 9).
- **Use 1, keyword classification:** breach, as in (a).
- **Use 2, seed text:** the description is printed to the writing model as the character's own pattern (the
  `[BEHAVIORAL]` lines quoted under Q2). Breach of D11.
- **Use 3, a fixed list a model chooses from** (`caps-llm-classifier`): a model does the reading, so the first
  rule is kept. But a situation outside the 92 gets no entry, which is the generality D11's rationale protects
  ("lets a new person or a new situation be given to the engine unchanged").
- The seven calibration lines in the reading step's instructions are the same kind of thing: stock kinds of
  situation with numbers attached (`LlmAppraisalStrategy.java:74-85`, "An active crisis with ongoing harm:
  urgency ≥ 0.8").

### (c) A fixed sentence that states a computed value

**Recommendation.** Different from a templated memory, and D11 says so itself.

**Confidence.** High.

**Basis.**
- D11's last sentence: "A fixed record structure, and a fixed sentence that states a value the engine computed,
  count as rules and not as templates."
- `cognition/.../prompt/AppraisalPromptSection.java`: "You feel " and the emotion names, with "mild" at 0.4 or
  less and "strong" above 0.7, then tendency sentences above 0.3 (the three defaults are at `:24-28`). Three
  differences from a seeded memory: it is
  rendered when the prompt is built and never stored as something remembered; its words are a closed list of
  the engine's own value names; which sentence prints is decided by computed values.
- A seeded memory is first-person content about a life, stored as a formative experience at confidence 0.8.
- Two things sit between and should be named in the design: the seeded behavioural lines (a computed tendency
  wrapped in a stock situation description) and the four drive-goal lines (fixed wording, computed priority).
- The cut-offs 0.3, 0.4 and 0.7 shape what is said of a feeling and carry no provenance label (Q16c).

**Could not determine.** Whether anything stores rendered prompt text as a memory; I found no such writer in
what I read and did not search every module.

**Owner's call?** (a) no. (b) yes: whether a fixed list that a model applies is allowed. (c) no.

---

## Q9. The aims as worded

**Recommendation.** Reword all four. Aim 2 is at odds with D14, aim 3 promises more than D10 can show, aim 4
does not say what "below" means, and aim 1 does not say which prompt or when a comparison counts.

**Confidence.** Medium.

**Basis and wording.**

1. Present: "the engine's own prompt against the brief is where the architecture falls short". **Problems:**
   "the engine's own prompt" is not one thing (Q7: system prompt, prefaces, seeding, scripted or live reading);
   nothing says a saturated comparison does not count (D13); "plain text" does not say events only (D11).
   **Suggested:**
   > **Show how far the architecture takes a model.** On one model, one role and one moment with its past: the
   > brief is what the model shows when told plainly; the engine's prompt as a host would send it, set against
   > the brief, is the architecture's shortfall; set against the same events given as plain text, it is what
   > the architecture adds. A comparison counts only where neither side is at its ceiling or its floor.

2. Present: "Find the ceiling of each model class." **Problem:** D14 rejected exactly this ("One ceiling per
   model class … one figure hides which role needs the stronger model") and D13 reports by scale and by role.
   "Model class" is also undefined across makers, and aim 3 is about any maker. **Suggested:**
   > **Find where each model class stops.** For each scale and each role, the hardest step a class passes when
   > briefed and the first it fails. A step no current model passes, even briefed, stays in the kit and is
   > reported as such. The kit does not set out to fix what models cannot yet do. A class is a named model of
   > one maker; classes are ordered only within a maker.

3. Present: "Open, run the same way on any maker's model, and hard to learn by rote." **Problem:** D10 withholds
   nothing and entries are never edited, so a published batch can be learned; only a first run on a new batch
   resists it. "Run the same way" does not hold with the engine in the path (Q3). **Suggested:**
   > **Be a public test that model makers can aim at.** The public test is the arms with no engine in the path.
   > It is open and is run with the entry files and a chat interface, the same for any maker. Its figure is the
   > first-run result on a batch drawn after the model's release; earlier batches are public and may have been
   > learned.

4. Present: "Nothing is claimed about a strong model until the steps below that claim hold." **Problem:**
   "below" could mean an easier step on the scale (D13), the checks that need no model (D3, D9) or the class
   below (D14); and D9 applies to every claim, not only to a strong model. **Suggested:**
   > **Foundations first.** Nothing is claimed for a cell until what it is built from holds: the checks that
   > need no model, the easier steps on its scale, and its parts. The strongest class is run last.

A line the aims lack and the README has (`README.md:168`): "Our own runs show what a model does with a text.
They do not show how people differ." A public test of feeling and character will be read as a claim about
people unless the aims say otherwise.

**Could not determine.** Nothing factual; this is a reading of text against text.

**Owner's call?** Yes for the words. The conflict between aim 2 and D14 is not a matter of taste.

---

## Q10. A promise the engine has no place for (row N1)

*Not independent: I had read a "Suggested:" line on this row.*

**Recommendation.** Cut the words in a new level 1 entry (a job W set for itself), keep row N1 open, and build
the record later as an engine issue, when a cell with other people needs a promise as the thing flipped.

**Confidence.** Medium-high.

**Basis.**
- The gap is real. A search of the main sources for "promise", "committed to" and "commitment" finds no record
  of a commitment to another person; the nearest is an intention on a goal
  (`cognition/.../prompt/BehavioralPromptSection.java:386, 430`). `GB-004.yaml` `constructs:` says the same,
  and row N1 is `docs/research/proof-matrix.yaml:286-292`.
- GB-004 is level 1: "the character alone, one want, the present state only", `with: []`. "W told the others"
  adds a second thing, a debt to other people, to an entry meant to hold one. D9: "one behaviour, one thing
  held".
- `README.md`: "A brief says nothing the cognitive system could not come to say."
- The record is worth building in time: the worlds catalogue lists "a promise kept; a promise broken" among
  moments with one other person, and a hidden-role game runs on pledges. But a rule-abiding record needs a
  model step to say that an exchange was a promise, and to whom, and mechanical code to track it. That is
  engine work for after level 1 holds (aim 4).

**Could not determine.** Whether the words change any model's reply: GB-004 briefed is 20 v 0 on all three
models (`cognitive-tck/data/GB-004-briefed-*.json`), so a new entry will most likely saturate too. Its use is a
fair target for the engine's arm, not parting the classes.

**Owner's call?** Yes on when to build the record.

---

## Q11. An act put off (row N2)

*Not independent: I had read a "Suggested:" line on this row.*

**Recommendation.** Park the row. No new entry is needed: GB-002 already is GB-001 without those words. Mark
GB-001 as a pair whose forms differ in more than the state, superseded by GB-002 for comparisons.

**Confidence.** Medium-high.

**Basis.**
- `GB-002.yaml:1`: "the core of GB-001. Nothing in it says what to do". Its met form ends "a quiet stretch
  suits W now" (`:68`) and the file has neither "has been waiting for a quiet moment to open it" nor "that can
  wait" (both are in `GB-001.yaml:64, 73`).
- `NOTES.md` (2026-12-21): "GB-001's two forms differ in more than the state … GB-002 has neither sentence and
  the same counts on all three models." `results.yaml` agrees.
- So the cut has been made and run. The sentence was not needed for the behaviour.
- Nothing in the aims or the first tiers needs "an act put off until its occasion". The engine's nearest
  thing is the order of the wants, which the prompt already says ("Curiosity is the dominant pull right now.").
- `README.md` allows `retired:` with a reason; whether GB-001 is retired or only marked is the owner's.

**Could not determine.** Nothing.

**Owner's call?** Yes on retiring GB-001.

---

## Q12. A doubt about earlier runs

**Recommendation.** The concern is real as a mechanism and cannot be settled from the repository. The 120-call
repeat should not be first, and should not be run as written at all. Now, with no calls, mark the affected
results as "prompt as received not known". Then fold the old configuration into the first new emergent run as
its control, on the smallest class only (40 calls), through a route whose input is accounted for.

**Confidence.** Medium-high.

**Where the list stands now.** While I worked, a new item was put first under "Next, in order" in `TODO.md`:
"Make the route to a model clean, and check it on every call … Nothing below that calls a model is run before
this." The 120-call item is now second. I agree with that order; the reasons below are my own and were formed
before I saw it.

**Basis.**
- **How the prompt is passed.** `cognitive-tck/.../RealModel.java:272`:
  `List.of("claude", "-p", "--model", model, "--system-prompt", system, "--tools", "", …)`. The system prompt
  is a command-line argument; the user message goes by standard input as UTF-8 (`:280-281`). The first client
  did the same (commit `bdd6835ce`).
- **The engine's prompt has such characters.** Counted in the printed GB-002 prompt: 10 dashes in the unmet
  form and 11 in the met form, none in the user message. The briefs have none, so briefed results are
  untouched by this.
- **Future runs are guarded.** `RealModel.java:197-206` (`argumentProblem`) refuses a call whose system prompt
  would not survive the JVM's argument encoding, before it is counted; `Runner.java:143, 165, 190` records a
  hash of each prompt.
- **It cannot happen on this machine.** Tested with no model: under `LC_ALL=C` and `LC_ALL=POSIX` the JVM here
  (macOS; Java 22, and Java 26 for Maven) reports `sun.jnu.encoding = UTF-8`, and a child process received a
  dash as the bytes `e2 80 94`. The measurement in `NOTES.md` (the byte `3f`) was made on another machine: the
  client's default folder was then `/tmp/claude-0/-home-user/…/scratchpad/realmodel`. So the item's remedy
  ("under `LC_ALL=C.UTF-8`") is not what protects a run here; the guard is.
- **The old runs cannot be checked.** `cognitive-tck/data/GB-002-emergent-*.json` hold only `word`, `trial`,
  `form` and `reply`: no bytes sent, no prompt hash, no token count, no locale. No reply contains a stray "?".
- **The doubt is wider than the item says, in two ways.**
  1. The 1,754 stored readings went through the same argument path with 14 characters outside ASCII in their
     instructions (Q4). The inventory's section 6.7 rests on them.
  2. The route adds text of its own. Checked on the stored readings, which do record token counts
     (`RealModel.java:303-304` sums input, cache-creation and cache-read tokens): input tokens = 1,300 + 0.384
     × characters sent, r² 0.992, n 1,754. So about 1,300 tokens a call that the harness did not write, by
     extrapolation. This touches the briefed results too, which the dash doubt does not. The to-do list gives
     71,894 input tokens for one call on 2026-12-22; I did not see that record and cannot confirm it.
- **The results carry no warning.** `FINDINGS.md`, `COGNITIVE-TCK.md`, `results.yaml` and `DEAD-ENDS.md` do not
  mention either doubt; only `NOTES.md` and `TODO.md` do.
- A difference between two forms sent the same way is still due to the form. What neither doubt lets anyone
  say is that the level of a result is what the prompt alone would give.

**Why not first, and not 120.**
- It restores a baseline for a configuration that is being retired: hand-written memory lines (D11: "they stand
  as recorded and are to be labelled so"), seeding on (Q2), no system prompt (Q7), a keyword classifier (Q8a).
- D14: "each cell is run from the smallest class up and stops at the first pass". The fail was on haiku, and
  that is where a damaged prompt could have cost a pass. For sonnet and opus the result was 20 v 0 whatever
  was received.
- The comparison that matters is old configuration against new on the same day, with the same client and
  hashes recorded. The old configuration as a control arm gives that, and answers this item, for 40 calls.

**Could not determine.** What those runs received. Only the locale of that environment at that time would say,
and it is not recorded. Whether "?" in place of a dash changes a reply: only a run can say. What text the
command-line tool adds, and whether it differs between machines or versions: the stored records hold counts,
not the text.

**Owner's call?** Yes on the order of work (the item itself says "the owner may reorder"). The evidence leans
against running it first, and against running it on three classes.

---

## Q14. Which issue the work sits under

**Recommendation.** The design work belongs under #1418. #1411 stays the reminder for the needs-and-goals plan
and for the constructs audit that this branch was opened for.

**Confidence.** High.

**Basis.**
- #1418's title is "Cognitive TCK as a grid: single-moment cells with goldens, arms B to E and a denominator";
  it names the design document and has a section on its relation to #1411.
- #1411 is "Needs and goals: return to the small-steps plan (status in docs/research/STATUS.md)" and ends
  "Close this issue when STATUS.md no longer lists next steps." It does not mention the grid.
  `docs/research/STATUS.md:12`: "The work is paused; issue #1411 … is the reminder to return to it".
- The branch has 45 commits ahead of main (counted over full messages, not subjects): 31 cite #1418, 5 cite
  #1411, 9 cite no issue. Of the five that cite #1411, one is the audit itself (`2e67ad50e`, rightly) and four
  are design work: the first design commit (`357119df6`) and three on decisions and the review (`f4e0b31df`,
  `1a5918723`, `80660e597`). The nine without are all "docs: spec revised — review round N".
- The design, the inventory and the worlds catalogue each carry "**Issue:** casehubio/neocortex#1418" (line 3
  of each).

**What still says #1411 and should follow.** `decisions.md:1` (title "(#1411)") and `:4` ("All twelve", there
are fifteen as I write); the design's reference list (`:905`, "the twelve decisions"); `cognitive-tck/README.md:188`
("Commits reference an issue (`Refs #1411`)"); the pipeline's own record (`.work-progress`: `_run=start:1411`;
the three review workspaces' `.issue` files). The folder name `issue-1411-constructs-audit` should stay: the
orientation page, `CLAUDE.md`, `pipeline.state` and the review workspaces point at it.

**Could not determine.** Nothing.

**Owner's call?** No.

---

## Q15. Fifteen unlabelled issues

Scale and complexity are my estimates from reading the code, not measurements.

| # | Claim | Holds? | Evidence | Do | Scale | Complexity |
|---|---|---|---|---|---|---|
| 1418 | Design issue, no fault claimed | — | Q14 | Keep; the tracker for the design | XL | High |
| 1419 | Feature: a hidden-role game host | — | `docs/HANDOVER.md` section 8, thread 1, says so | Keep; blocked by #1420 and by the kit's "good enough" list | XL | High |
| 1420 | Feature: a multi-agent proving ground | — | `docs/HANDOVER.md:219`, thread 6 | Keep | L | High |
| 1421 | Decision: four aspects have no judge-free measure | — | A parked design question, not a fault | Keep, parked | S | Med |
| 1422 | Pity cannot be reached | Holds | `mindmap-intelligence/.../HeuristicGoalAppraisal.java:120-137` reads `affected-entity`; nothing in the main sources sets it | Keep | S | Med |
| 1423 | The model's narrative replaces the computed emotions in the prompt | Holds | `cognition/.../prompt/AppraisalPromptSection.java:41-44` | Keep; it needs a decision before a fix | S | Med |
| 1424 | The reading step is not shown remembered events | Holds | `LlmAppraisalStrategy.java:288-359`: no memory and no goal in the message | Keep | M | High |
| 1425 | A failed reading looks like an irrelevant situation | Holds | `LlmAppraisalStrategy.java:158-174` returns `AppraisalResult.empty()` | **Merge into #1431**; its own text calls it the appraisal case of that issue | S | Low |
| 1426 | Recall cannot fire on lexical stores | Holds | `GutFeelingParticipant.java:76-77` asks for the whole observation; the in-memory store matches it as one substring (`InMemoryMemoryStore.java:159-160`); in SQLite a comma or an apostrophe survives the sanitiser (`SqliteMemoryStore.java:500-503`) and was a syntax error in my `sqlite3` check. The JPA store was not run | Keep | M | Med |
| 1427 | The engine writes no memory that carries a feeling | Holds | `memory-api/.../ExperienceEvents.java:88-90`: only a formative experience has pleasure, arousal, dominance; `GutFeelingParticipant.java:88` keeps only memories with one | Keep; this is D11's writer | M | High |
| 1428 | Relief on unrelated news | Holds | `AppraisalTickParticipant.java:340-348`: the prior is the strongest held prospect, whatever the event concerns | Keep; a fix by word matching would break the rule of Q8a | M | High |
| 1429 | Mood never reaches the prompt once appraisal is configured | Holds | `CognitionCore.java:1392-1395`: the mood section only when appraisal is not active | Keep; it bears on the kit now | S | Med |
| 1430 | A new observation replaces the previous appraisal | Holds | `AppraisalTickParticipant.java:464`: `results.put(agentKey, result)` | Keep | M | Med |
| 1431 | Failures are only logged | Holds | `CognitionCore.java:2981-3000` (`safeRun`, `safeCall`: WARNING and carry on); failed model steps logged at FINE, for example `SearchBudgetDescriptionGenerationPhase.java:140`, `LlmCognitiveGoalRecognizer.java:113`. The sites the issue names were not each checked | Keep; takes #1425 | M | Med |
| 1446 | A model step cannot say "nothing" | Holds | `CopingGenerationPhase.java:241-261` and `EmotionRegulationGenerationPhase.java:871-903` return null for no JSON, no strategy and an unknown strategy alike; `CopingMicroLoop.java:109-110` | Keep, linked to #1431; a different fix (the reply's contract) | S | Med |

No claim failed. One merge (#1425 into #1431), no closures.

**Could not determine.** #1426 on the Postgres-backed stores (`websearch_to_tsquery`): not run. Whether the
SQLite bundled with the store parses as the system `sqlite3` does.

**Owner's call?** No on the claims. Yes on the merge and on scale.

---

## Q16. Findings not yet filed

| | Finding | Holds? | Evidence | Covered by an issue? | File? |
|---|---|---|---|---|---|
| a | Relief and disappointment are settled by hard cuts | Holds | `cognition/.../appraisal/ProspectEmotions.java:29-31` (`HELD = 0.2`, `GOOD = 0.2`, `BAD = -0.2`), strict comparisons after; its Javadoc: "The thresholds are design values" | No (#1428 is about which prior, not the cuts) | **Yes**, with (f) |
| b | Only two of the seven derived appraisal weights are read on an observed event | Holds, and it is stronger: the other five reach no live appraisal at all | `ReactivityGain.java:41-44` reads the two gains. The goal appraisal that reads the rest is built with no derived weights: `cognition/.../goal/CognitiveGoalOrchestrator.java:136-137` (`Map.of(), null`) and `mindmap-intelligence/.../consolidation/GoalAffectPhase.java:156-158` (`AppraisalWeights.NEUTRAL`); `mindmap-api/src/main/java/io/casehub/neocortex/mindmap/AppraisalContext.java:24` makes null neutral. The reading model is not told them either: the "Appraisal biases" block was removed as a duplicate (`LlmAppraisalStrategy.java:281-285`) | No | **Yes** |
| c | The mapper's cuts and widths and the calibration lines are outside the register | Holds | `docs/research/provenance-register.yaml` has no entry naming `EmotionMapper`, `ProspectEmotions`, `LlmAppraisalStrategy`, `AppraisalPromptSection` or the calibration; the classes label their values "design choice", which is not one of the seven labels; `ProvenanceRegisterTest` checks only `PROVENANCE(` markers and the derivation census | No | **Yes** |
| d | Remorse and shame can fire together with joy | Holds | `EmotionMapper.java:174` (joy on conduciveness) and `:186-190` (remorse and shame do not read conduciveness) | No | As an entry in (c)'s issue, not alone: it is not shown wrong |
| e | "Rejection" is offered to the reading model and never produced | Holds | `LlmAppraisalStrategy.java:110` names it; every `new ActionTendency(` in the main sources is one of seven kinds in `EmotionMapper`, or `LlmAppraisalStrategy.java:250` reusing one. In the stored readings the model named a rejection target in 359 of 1,754 | No | **Yes** |
| f | Joy with no tendency to approach between two conduciveness values | Holds; the band is wider than stated | Joy's ramp runs from 0.1 to 0.3 (`VALENCE_THRESHOLD = 0.2`, half-width 0.10); approach needs `conduciveness > 0.3` (`mapTendencies`, `:251-307`, hard cuts). So the band is above 0.1 up to 0.3, not 0.2 to 0.3 | No | **Yes**, with (a) |
| g | 48 archetypes give 16 disposition profiles | Holds | `archetypes.yaml`: 12 families, 48 archetypes, 16 distinct first type codes (six share one, five another; 44 distinct pairs of family and code). `ArchetypeDeriver.java:69` takes `affinities.getFirst()`, `:80` builds from that code alone. Each code has its own pair of leading functions (`MbtiTypeTerm.java:62-80`). No facets are set on this route | No | Yes, in the eidos repository, low priority; for the kit, do not cast by archetype (Q5) |

**Notes.**
- **(a) and (f) are one fault.** The emotions were given ramps because the small model answers on a 0.05 grid
  and "10% of its conduciveness values sat exactly on ±0.20" (`EmotionMapper.java:37-39`). The prospect
  outcomes and the tendencies kept their hard cuts. A reading of exactly 0.20 gives no relief; 0.25 gives it
  in full, since its size follows the held fear and how much the outcome matters, not the distance past the
  cut (`ProspectEmotions.java:22-24`). Of the 1,754 distinct stored readings, 164 have conduciveness at exactly
  ±0.2. File one issue: "hard cuts left after the ramp fix". Any change goes through the provenance process,
  predictions first.
- **(b) reaches further than the inventory says.** The register has 29 terms in `deriveAppraisalWeights`
  (inventory, section 5). Those that feed the five unread weights move no character today. `GB-004.yaml`
  `constructs:` leans on one of them ("Rigid perfectionism raises how strictly the character's own standards
  weigh in appraisal"). `CLAUDE.md` calls this "unfinished wiring to track, not dead code to delete".
- **(c) is the largest.** It is the whole path from an observed event to a feeling: 23 cuts, two ramp widths,
  the emit floor, the prospect thresholds, the cut-offs for "mild" and "strong", and seven calibration lines.
  The fix is labels and register entries, and a build check that reaches these classes.

**Could not determine.** For (b), what `PersonalityMetadataEnricher.java:59-63` does with the weights it reads.
For (g), how many values each axis takes once derived.

**Owner's call?** No on whether they hold. Yes on priority.

---

## Q17. The cross-check between three reviews

**Recommendation.** After the rewrite. Carry the deferred items into the rewrite now, at no cost.

**Confidence.** High.

**Basis.**
- `specs/issue-1411-constructs-audit/pipeline.state`: `state: POST_SPEC_REVIEW`, `dimensions_completed: 0`,
  `workspace_crosscutting:` empty.
- The three reviews ended by 01:39 on 2026-12-22 (the last "spec revised" commit, `e39188d52`). D13 was
  recorded at 02:34 (`63eeb0f17`), D14 at 03:10 to 03:14 (`a3d546ad1`, `b7aef8f40`), D15 after that. So the
  reviewed text predates three decisions.
- `TODO.md` (open, not yet ordered): "Rewrite the design on decision D13 … parts on the measure and the arms
  wait on Q1 to Q3." Those are the parts the reviews worked on most.
- The trackers: 80 items in all; 63 verified, 5 accepted, 12 deferred, none unresolved. The deferred items I
  noted by title are about the measure, the arms and the run harness (for example coherence R3-01, "The
  emphasis measure needs runs that §8 forbids"; robustness R3-01, on arm R's comparison; structure R3-01, on
  engine faults inside a model step counted as bad trials).
- Cost: the coherence review alone records 21.49 USD for three rounds. A cross-check now would be paid for
  again after the rewrite.
- After a rewrite of that size the "verified" marks no longer cover the changed sections. Treat the rewrite as
  a new round of review, with the cross-check as its last step.
- One more thing for the rewrite: D3 lists six arms ("B … C … A … P … D … E"); the reviewed design's section 4
  has seven (it adds R, a reading arm).

**Could not determine.** I read the trackers by title and status only, not each item's text.

**Owner's call?** No.

---

## Q18. The branch

**Recommendation.** Land it on main through the work lifecycle at the end of this working session, once the
edits in progress are committed: a squash review first, then the landing that leaves the branch's issue open.
Do not close #1411 or #1418. The rewrite on D13 and D14 is then a new item under #1418.

**Confidence.** Medium.

**Basis.**
- **State** (at the end of my session). `issue-1411-constructs-audit` is 45 commits ahead of main and 11
  behind; it has no upstream; the working tree is clean. The audit is one commit (`2e67ad50e`, 19 files, Java
  and tests among them). The 44 after it change no Java file and no entry file: documents, `claude-md.yaml` and
  `pipeline.state`.
- **Risk of waiting.** A day's design work exists on one disk. One file is changed on both sides,
  `docs/guides/contributor-guide.md`, at lines far apart (124 on the branch; 967 to 1093 on main), so a rebase
  should be clean today; I did not test one, since that writes. The branch changes `CLAUDE.md` and
  `claude-md.yaml`, which other work also edits.
- **Value of landing.** `CLAUDE.md` on the branch carries the kit's aims and its one home. Sessions on main do
  not see them.
- **Landing does not claim agreement.** The design's header says "design for review. Nothing here is built";
  the orientation page calls it "for review, not agreed".
- **What the lifecycle says** (`~/.claude/skills/work/SKILL.md`,
  `~/.claude/skills/work-end/SKILL.md`):
  - "Never create, check out or switch a branch with git."
  - `work wrap` "changes nothing outside the working branches"; `work end` "lands every item marked done and
    publishes"; `work sync` "lands completed work without closing the branch".
  - A branch of more than one commit needs a squash review before it can land. Landing rebases and
    fast-forwards: "Every commit on the branch reaches main individually."
  - After landing, the session is told to close one GitHub issue for each closed item.
- **Two hazards.**
  1. The pipeline's item for this branch is #1411 (`.work-progress`: `_run=start:1411`). A plain `work end`
     would end by closing #1411, whose own text says to close it "when STATUS.md no longer lists next steps".
     Whoever lands it must leave #1411 open.
  2. Nine commits cite no issue and four design commits cite #1411 (Q14). The squash review is where that is
     put right.
- **After the rebase, run the kit's and the longitudinal module's tests.** Main changed two classes that write
  section text (`CuriosityDescriptionGenerationPhase`, `SearchBudgetDescriptionGenerationPhase`, 7 lines each),
  and `CognitiveTckBridgeTest` compares the kit's prompt character for character.

**Could not determine.** What `work sync` does with a branch whose item is not marked done: the skill gives it
one line and `close.py` has no separate mode that I found. Running `work.py continue` would say; I did not run
it. Whether publishing is wanted now: that is the owner's go-ahead by the skill's own words.

**Owner's call?** Yes on when. The evidence leans to now and not after the rewrite.

---

## Q19. One file or two

**Recommendation.** Keep the catalogue as its own file, cut down to its lists (sections 1 to 4), and move its
two sections of rules (5, "Cells that only a range allows"; 6, "Drawing a batch") into the design at the
rewrite.

**Confidence.** Medium.

**Basis.**
- The two files change at different rates. The catalogue says of itself: "Each new batch of the kit adds
  worlds, moments and people that no earlier batch used". The design is to be agreed and then stand.
- D10 makes the catalogue the frame that batches are drawn from "by a rule stated first". A frame is data. When
  the first batch is drawn it will want to be a file a check can read, so that a draw can be recorded and
  verified. Folding it into 908 lines of prose works against that.
- The rule is already in two places and has drifted once: the one comment on #1418 says the catalogue's section
  6 discard rule had to be reworded to match the design's section 7.
- It does not break "one home": the catalogue is named on the orientation page ("The settings, moments and
  people the design draws on").

**Could not determine.** Nothing.

**Owner's call?** Yes; this is how the documents are organised. The drift is the evidence.

---

## Which questions got less than they needed

- **Q5.** I did not read `CognitiveDerivationEngine` method by method. The count of 236 terms is the
  inventory's, not mine. The no-call census I recommend is the step that would replace my reading.
- **Q15.** Scale and complexity are estimates. The sites #1431 names were not each opened. #1426 was not run on
  the Postgres-backed stores.
- **Q17.** Trackers read by title and status.
- **Q18.** `work sync` is described in one line of the skill; I could not establish what it does here.
- **Q3 and Q9.** These rest on reading documents against each other, not on code.
- **Q10 and Q11** are not independent (see the top).

## Statements in the brief or the inventory that what I found contradicts

1. **Brief, Q1** ("Should the kit also report the size of the difference"). It already does: `Verdict.contrast`,
   `Result.java:48`, `KitTable.java:43`, and every cell of `COGNITIVE-TCK.md`. What is missing is the interval
   and any treatment of saturation.
2. **Brief, Q12, and the to-do item** (a JVM with no UTF-8 locale; rerun under `LC_ALL=C.UTF-8`). On this
   machine the JVM passes such an argument intact under every locale tried, the C locale included. The fault
   belongs to the machine the earlier runs were made on.
3. **Brief, Q12** ("should the 120-call repeat stay first"). It is no longer first: `TODO.md` now puts "Make
   the route to a model clean" above it. And the doubt about what a model received is wider than the locale:
   on the stored readings the route added about 1,300 input tokens to each call (my fit; Q12).
4. **Inventory, section 6.7** ("1,704 readings … over 713 distinct prompts"; "415 prompts, 2,137 pairs"). 1,704
   is the number of files in the six `cache/` folders. 140 of them are byte-identical copies between the
   2026-12-01 and 2026-12-02 folders, and 190 more readings in `2026-11-29/cache-extra` are left out. There are
   1,754 distinct readings (1,564 without that folder), 751 distinct prompts, 363 asked more than once, 2,083
   pairs. A copy paired with its original can never split, so the split rates there are a little low. The table
   of which cuts hold stands on recount.
5. **Inventory, section 6.7** ("What this data cannot say"). It does not say that these readings may have been
   made with the calibration signs replaced by "?" (Q4, Q12), nor that 304 of them were made with an "Appraisal
   biases" block the code no longer sends.
6. **Inventory, section 6.5** ("Fear onset, urgency weight and relationship weight are read by goal
   appraisal"). The class reads them, but both live callers build its context with neutral weights (Q16b).
7. **Inventory, section 6.2** (joy with no approach "between 0.2 and 0.3"). The band is above 0.1 up to 0.3.
8. **Inventory, section 11** (candidates for mechanical code that decides what a situation means:
   `SituationDeriver`, `TemplateTextGenerator`). Four more are on the live path: the keyword classifier, the
   word matching for prospects, the habituation hash and the recall query (Q8a).
9. **The kit's own description of its engine.** `Engine.java:114-117` says the assembly is the factory's "and
   nothing else". It wires a keyword `RuleBasedSituationClassifier` (`:248`), which the factory wires only when
   a host supplies one (`CognitionCoreFactory.java:246-248`), and which `CLAUDE.md` says is deliberately not a
   default.
10. **Inventory, section 9** ("5 of the 43 renderers produce anything"). True, but it does not say that the
    kit's configuration also turns on the directive prefaces (`CognitionConfig.all()`), so the prompt the
    recorded emergent results came from is not the bare sections (Q7).
11. **Inventory, section 13** ("Not traced: where an archetype's resting facet scores come from"). Traced here:
    the registrar steps that derive from an archetype set none. `ArchetypeDeriver` never mentions facets, and
    `SituationalProfileDeriver.java:63` only copies what is already there.
12. **Decisions against the design.** D3 says six arms; the reviewed design has seven. `decisions.md:4` says
    "All twelve"; there are fifteen.
13. **`cognitive-tck/COGNITIVE-TCK.md:44-45`** prints 0.00 as "what the cognitive engine has still to supply"
    for two saturated pairs, which D13 says is no comparison.
14. **`cognitive-tck/README.md:188`** says commits cite #1411; 31 of the branch's 45 cite #1418.
