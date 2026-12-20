# A motive system for emergent characters: protocol

Date: 2026-12-13. Status: **protocol**. Written before anything is built or run. No code was changed and no
test was run to write it. Nothing in it was computed in advance, so there is no "already known" section; what
was already read is the companion survey.

Companion notes:

- Literature and code survey: `2026-12-13-where-character-motives-come-from.md` ("the survey"). It is the only
  source of citations here. Each source carries the mark the survey gives it: `FT` full text (sections as
  named there), `ABS` abstract only, `REC` record only, `AUDIT` recorded as seen in an earlier citation audit.
  Nothing is cited from memory. Where a claim is needed and the survey does not support it, this file says
  "no source seen".
- How a correlation becomes a coefficient: `2026-12-13-traits-as-process-parameters.md` ("the traits note").
- House format: `2026-12-13-habituation-experiment-protocol.md`.

The process is the six steps in `CLAUDE.md` (Provenance of Cognitive Rules and Constants).

Decisions already made by the owner, taken as fixed:

- Two kinds of character, never mixed. A *briefed* character gets its motives from an author. An *emergent*
  character gets no brief. Its prompt text describes and never instructs, holds no authored prose, and names
  no theory or author.
- An aim the rules of a game give to every player (win, survive) is not briefing. The host registers it per
  player or marks it public.
- Each trait acts once per process. A personality term has the form `1 + Σ coefficient × (facet − 0.5)`,
  clamped to [0.5, 1.5].
- An unsourced value is an open TODO, never a silent choice. No number is tuned to pass a test. Our own runs
  cannot show how people differ.
- New per-agent state goes in the save point. Every node has an owning agent or is public and host-written.

## 1. What the motive system must do, and the human measure for each part

Target use: a hidden-role social game. Players must want to survive, belong, win, be trusted, dominate and
protect an ally, in different amounts. Runs are incremental, with save state and what-ifs.

A known enemy: a language model is patient without limit and content to repeat itself. The motive system must
make a character keep at the right thing, and must make urgency rise the longer a want goes unmet.

| Part | What it does in the model | Human measure it corresponds to | Source for the correspondence |
|---|---|---|---|
| P1 Lasting strength | One number per motive per character. Says how much this character wants this kind of thing in general. Slow or fixed | A subscale score of the chosen motive inventory (self-report) | Survey, testing order step 1. Which inventory: open (section 5) |
| P2 Momentary level | How much the character wants it now. Rises with cues and with deprivation, falls after satisfaction | State desire, or effort on a task framed as earning the thing | DeWall, Baumeister & Vohs 2008 (`FT`: abstract, general discussion, limitations); Sheldon & Gunz 2009 (`ABS`) |
| P3 Deprivation | Time or events since the want was last met. Feeds P2 | "thwarting the drive" (DeWall et al.); "felt deficits" (Sheldon & Gunz) | as above |
| P4 Cue | A marked feature of the situation that bears on one motive. The same for every character | "a template for recognizing a particular class of relevant environmental threats or opportunities" (Kenrick et al. 2010, `FT`) | Kenrick et al. 2010 |
| P5 Concern in appraisal | A live motive is a yardstick for relevance and conduciveness | "The determinant of goal conduciveness is the functionality or efficiency of a situation to satisfy needs, achieve goals, or confirm values" | Shuman, Sander & Scherer 2013 (`FT`) |
| P6 What the character says it wants | The description that enters the prompt | A self-report item. It need not agree with P2 | Köllner & Schultheiss 2014 (`FT`) |
| P7 Rule-given aim | An aim every player holds because of the rules | None. It is a scenario fact, not a trait | Owner's decision; all language-model game studies in survey B6 work this way |

A source about a different measure counts neither for nor against a part. In particular:

- **Not needs for well-being.** A list of what people require in order to thrive is not a list of what they
  want or how strongly. Deci & Ryan 2000 (`ABS`) defines needs as "necessary conditions for psychological
  growth, integrity, and well-being". Need *satisfaction* and want *strength* are different measures.
- **Not values.** "values are more descriptive of what 'should' motivate one while motives are what 'does'"
  (Talevich et al. 2017, `FT`).
- **Not a brief.** No motive name, strength or description is written for one character. Anything set per
  character must come from a rule that is the same for all characters.
- **Not the game's objective.** P7 is held equally by all players. Motives decide how a character pursues it
  and what it risks for it.

## 2. What exists in code today, and what is missing

From the survey (Part A) and four files read for this protocol.

**Exists.**

- Four momentary levels: curiosity, competence, affiliation, autonomy (`DriveAxis`, `DriveOrchestrator`).
  Each rises when something is missing now. None stores a lasting difference between characters.
- A personality term on those levels in `DriveComposer`, one disposition axis per drive axis.
- Readers of `drive-intensity` nodes: appraisal concerns, the character-drives and needs-pyramid prompt
  sections, the observation builder, `DriveAdaptationPhase` and five consolidation phases
  (`CognitionCore`, `character-nodes` entry).
- `MindMapDriveSource`: reads a per-axis `drive-intensity` node owned by the agent, else falls back to a
  baseline from disposition labels (0.6 / 0.5 / 0.3 by word; curiosity fixed at 0.4). The default wiring does
  not use it. The numbers carry no provenance comment.
- Per-agent drive save and restore (`DriveOrchestrator.snapshot` / `restore`, `DriveSnapshot`).

**Missing.**

- **No writer of `drive-intensity` nodes.** The capability manifest lists them as host-supplied: "MindMap
  cognitive nodes neocortex reads but never writes". The issue-923 design assumed consolidation wrote them. It
  does not. So an emergent character has no lasting motives at all.
- **No lasting strength, no deprivation clock per motive, no per-motive cue map** that is the same for all
  characters. `DriveAdaptationPhase` needs a host-supplied event-to-drive map and existing nodes.
- **No rule-given aim as a distinct thing.** Nothing marks an aim as held by every player.

**The citation problem.** `DriveConfig` says the model "follows Self-Determination Theory's distinction
between intrinsic drives (curiosity, competence, autonomy) and social drives (affiliation)" and cites Deci &
Ryan 2000. The abstract seen (`ABS`) names three needs: competence, autonomy, relatedness. Curiosity is not
among them. The needs are defined as requirements for well-being, not as wants. Labels that could be carried
today: `unsourced` for curiosity as a fourth member; `published model` (abstract only) for the other three
names; every formula a design choice. This protocol does not change that Javadoc. It records the mismatch as
open item O9.

**Roads by which a trait already reaches wanting** (survey A5). Any candidate that derives strength from
personality must close all but one of these for the same wanting:

| Road | Where |
|---|---|
| a | personality term on the momentary axis level (`DriveComposer`) |
| b | disposition fallback in `MindMapDriveSource` |
| c | goal seeds in `CognitiveGraphGenerator.deriveDriveIntensities` |
| d | disposition weights on behaviour-network inputs that motive strength also feeds (`BehavioralSynthesisPhase.mergeDriveIntensities`) |
| e | disposition passed to appraisal beside the motive-derived concern |

## 3. Benchmark findings

Step 3 of the process. Each row is exactly as the survey records it. "Numbers seen" is empty where the survey
saw none.

### 3.1 Seen in full text

| # | Finding | Source and what was seen | Numbers seen | Kind |
|---|---|---|---|---|
| B1 | Thwarting a want raises it; meeting it lowers it for a time: "thwarting the drive intensifies it, whereas satiating it leads to temporary reduction in drive." Accepted participants put less effort into tasks framed as earning acceptance, and only those tasks | DeWall, Baumeister & Vohs 2008. `FT`: abstract, general discussion, limitations. Seven experiments. Methods and results sections are not listed as read | none (no n, no effect size) | human experiments; one motive (belonging) |
| B2 | What people say they want and what story-based measures show barely agree | Köllner & Schultheiss 2014. `FT`: abstract, introduction, method. 49 papers, 56 samples, 6151 subjects | ρ = 0.130 overall; 0.116 affiliation; 0.139 achievement; 0.038 power, interval includes zero | human meta-analysis |
| B3 | Motive strength is fairly stable over short spans and less so over long ones, and adapts to life circumstances: "the reviewed studies suggest that implicit motives adapt to life circumstances much like other personality traits". Direction of change "inconclusive" | Denzinger & Brandstätter 2018. `FT`: abstract, retest results, discussion | 0.71 at one day, 0.25 at ten years. **Second-hand** (a projection quoted from an earlier meta-analysis) | human review; implicit motives only |
| B4 | Wanting "is a multiplicative function of the relevant Environment cues and Interoceptive cues"; motives "compete for activation"; behaviour feeds back ("hanging out with friends reduces loneliness") | Read, Brown, Wang & Miller 2018. `FT`: model, satiation, individual differences, conclusion | none | **published model, not a human finding**. Authors: "more akin to plausible computational models". No fit to human data seen |
| B5 | Cue effects depend on the person and on recent deprivation: "goal activation is highly sensitive to immediate contextual cues"; cues "dynamically interact with a person's developmental phase and recent deprivation or satisfaction of different needs"; people differ in which motives are "chronically prioritized" | Kenrick, Griskevicius, Neuberg & Schaller 2010. `FT`: pyramid, proximate level, implications, discussion | none | theory paper. Authors: "much of what we have suggested remains in the realm of speculation" |
| B6 | Randomly varied motive parameters across a simulated cast, run through many situations, gave "something like the Big Five structure" | Read, Smith, Droutman & Miller 2017. `FT`: overview, discussion | none | simulation result, not human data |

*Correction, 2026-12-14 (B4).* The row is right as far as it goes but leaves out one part of the model. The same
full text says that with a strong need and no cue the motivation system is not activated, and that the authors
added "a direct connection from the Interoceptive state to possible seeking behaviors" for that case. See
`2026-12-14-motive-reading-pass.md`, O4. The row above is left as written.

**Count.** Six rows were seen in full. Three are human evidence (B1, B2, B3). Of those, one has first-hand
numbers (B2), one has second-hand numbers (B3) and one has none (B1). B4, B5 and B6 are model or theory
statements. So fewer than three human findings were seen in full with numbers. **That is a finding, and it
limits what this experiment can decide:** it can check direction and shape. It cannot calibrate any size, and
it cannot pick between two candidates that agree on direction.

### 3.2 Abstract only (direction only; no magnitude may be used)

| # | Finding | Source | Numbers seen in abstract |
|---|---|---|---|
| B7 | "felt deficits in autonomy, competence, and relatedness arouse corresponding desires to acquire the missing experiences" | Sheldon & Gunz 2009, three studies | none |
| B8 | "a positive surfeit of felt-need satisfaction did not predict reduced desires for the corresponding needs" | Sheldon & Gunz 2009 | none |
| B9 | While committed to an incentive, "an organism is especially responsive to incentive-related cues"; after frustration, "an incentive-disengagement cycle of invigoration, aggression, depression, and recovery" | Klinger 1975 | none |
| B10 | Incidental cues do not reliably shift behaviour: for mating primes, "strong evidence of either publication bias or p-hacking (or both)"; "None of the studies ... was successful" | Shanks et al. 2015 | 8 studies, over 1,600 participants |
| B11 | Life goals keep their rank order over four years while mean importance falls | Roberts, O'Donnell & Robins 2004 | N = 298 |
| B12 | Traits explain part of motive strength, not most of it: "adjusted R2=.06 to .43" | Olson & Weber 2004 (sixteen desires against the NEO-PI-R) | 138 students |
| B13 | Motives "have explanatory value beyond that of the Big Five personality traits" | Neel et al. 2016 | none |
| B14 | Trait-to-motive directions for the fundamental social motives: negative affectivity with self-protection; detachment with independence and against mate retention and kin care; antagonism with status seeking and against kin care | Zeigler-Hill & Hobbs 2017 | 311 community members; no effect sizes |
| B15 | "Machiavellianism and psychopathy were negatively associated with motivations that involved developing and maintaining good relationships with others" | Jonason & Zeigler-Hill 2018 | two studies, N = 942; no effect sizes |
| B16 | Dominance, prestige and leadership motives behave differently (dominance with anger and verbal aggression; prestige with fear of losing reputation; leadership with emotional stability and helping) | Suessenbach et al. 2019 | none |
| B17 | A dispositional motive shapes appraisal before an event; after it, "very few effects" | Griner & Smith 2000 | one motive, one task |

Recorded as seen in an earlier audit (`AUDIT`, abstract): **B18** exclusion raises the wish to connect with
new partners, not with those who excluded (Maner et al. 2007).

Second-hand, through a full text: agreeableness with group affiliation and neuroticism with self-protection
(Pick et al. 2022 `FT`, background, citing Neel et al.). No n or coefficient seen.

### 3.3 What the benchmarks leave contested

- **Satiation.** B1 (effort on a framed task falls) and B8 (stated desire does not fall) are on different
  measures. Each counts only for its own measure. Any general satiation term is `contested`.
- **No benchmark for the game.** The survey found no study of what players of a hidden-role game want, for
  people or for language models. In every language-model study seen, the wish to win comes from the rules.

## 4. Candidate designs

Common to all candidates:

- Rule-given aims (P7) are registered by the host per player, or marked public. They carry no personality
  term.
- Motive state is per agent, owned by the agent, and is part of the save point beside `DriveSnapshot`.
- Cue templates are per motive and the same for every character. The host marks events with cues; it does not
  mark them per character.
- Prompt text states the character's present condition in the second person. It gives no instruction, no
  number of ours, no theory name and no author name. Wording is open (O8).

The personality form, where a candidate uses one:

    strength(m) = base(m) × clamp(1 + Σ_j c(m,j) × (facet_j − 0.5), 0.5, 1.5) [ × residual(m) ]

- `c = ρ × CV / σ_F` (traits note, 3.1). ρ is the trait-to-motive correlation on the matching measure, CV the
  between-person spread of the motive strength over its mean, σ_F the spread of the facet among characters.
  **For every trait-to-motive pair, ρ, CV and σ_F are all unseen.** Only directions were seen (B14, B15), and
  those are for PID-5 domains and dark traits, not for the project's facets. So every `c` is `unsourced`.
- A doubtful direction does not mean zero. The traits note's rule: include when `c < 2b(2p − 1)`, best size
  `c* = b(2p − 1)`, where `b` is the true proportional effect and `p` the chance the direction is right. `b`
  is unseen, so the rule cannot yet give a number. It does say the term should be small where `p` is near .5.
- Centring: `(facet − 0.5)` is right only if 0.5 means the average character. The traits note (3.9, item 4)
  shows that fails if a facet is a raw PID-5 level. How hosts assign facets is not determined (O6).
- `base(m)`, the strength for an average character: `unsourced`.
- `residual(m)`: the traits note (3.11) shows a deterministic term cannot give both the human slope and the
  human spread. B12 and B13 say traits leave most motive variation unexplained. A per-character residual,
  drawn once from a seed and kept in the save point, is the only form seen that reproduces that. Whether a
  drawn residual counts as briefing is the owner's call (O7).

| | C0 — null | C1 — fixed strengths | C2 — strength, cue, deprivation | C3 — C2 with slow adaptation | C4 — concerns from commitments |
|---|---|---|---|---|---|
| In one line | No lasting motives. Rule-given aims and the four existing momentary levels only | A fixed list. Each motive has a lasting strength set once | Two levels of one variable: lasting strength, and a momentary level made from strength, cue and deprivation. Motives compete | C2, and strength moves slowly with what happens | No list. A concern starts at a commitment and ends at consummation or disengagement |
| Survey candidate | (iv) with (v-d) | (i) | (v-a) on (i) | (ii) on (v-a) | (iii) |
| State | drive profile as today | strength per motive | strength; level; deprivation clock per motive | as C2; strength changes | set of live concerns, each with onset time |
| Stored per agent (save point) | nothing new | strengths; residuals if used | strengths; residuals if used; per motive: last-met time and current level | as C2 | live concerns with onset, last-progress time |
| Host supplies | rule-given aims | rule-given aims; the list; facets | as C1; cue marks on events; "met" marks on events | as C2; nothing per character | rule-given aims; nothing else |
| Derived from personality | nothing new (road a stays) | strength, by the form above | strength only, by the form above. Cue and deprivation terms carry no personality term | initial strength only | nothing |
| Enters the prompt | rule-given aims as facts | description of the stronger motives | description of the motives whose level is high now, and how long unmet | as C2 | the live concerns |
| Where a trait could act twice | roads a–e as today, unchanged | strength and road a for the matching axis; roads b–e | as C1. Also: if a facet sets both strength and cue sensitivity, it acts twice in one process | as C2. Also one *event* acting twice: rejection raises the affiliation axis now and the lasting strength in the same tick | none new: traits do not set motives |
| Labels available today | `first principles` | list `published model` if taken whole; directions `published finding` (direction only, `ABS`); sizes `unsourced` | shape `published model` (B4, B5); deprivation `published finding`, direction only (B1, B7); satiation `contested`; forms and rates `unsourced` | direction of change `published finding` (B3); update form and rate `unsourced` | unit `published model` (`ABS`: Klinger; Emmons; Little); what makes anything worth committing to: no source seen |
| Published objection | People differ in which motives are "chronically prioritized" (B5). All characters would want the six things equally | Wanting does not rise with deprivation, so nothing counters patience | The authors call the shape plausible, not fitted | Nothing seen supports any update form | Talevich et al. 2017 (`FT`): self-generated motives are repetitive, context-bound and incomplete. With no prior source of value the language model's own tendencies choose, which is an unlabelled source |

**Two forms of C2, both tested.** The survey's phrase "strength × cue × deprivation" is the survey's own
reading. The quoted model has two factors (cue and internal state). Lasting strength enters, per Read et al.
2010 (`ABS`), as "sensitivities of the motivational systems" or "baseline activation of specific motives".
Those are different forms:

- **C2a (gain):** `level = strength × cue × internal`, where `internal` rises with deprivation. With zero cue
  there is no wanting, whatever the deprivation.
- **C2b (baseline):** `level = cue × internal + strength-dependent baseline`. A strong motive wants something
  with no cue present.

Which was meant is not settled by what was seen (O4). The form of `internal` as a function of time unmet
(linear, saturating) is `unsourced`; no source seen gives a curve.

**The four existing axes under C2.** The affiliation axis would be the momentary side of an affiliation
motive, not a separate drive. Then road a must go for that axis, or the trait acts twice.

**Not a candidate here.** Survey (v-b), personality *as* motive parameters, reverses the repository's
trait-first model and the fixed personality form. It is recorded as a rival not tested, not as rejected.

## 5. Which motives

The survey finds no agreed list: "little consensus exists concerning such a list" (Talevich et al. 2017,
`FT`); "existing taxonomies disagree on both the number and content of goals" (Wilkowski et al. 2020, `ABS`).
So no list is chosen here by taste. This section fixes how the choice will be made.

### 5.1 Lists found, with what was seen

| List | Items as seen | Seen | A list of wants? | The six wants covered by name |
|---|---|---|---|---|
| L1 Fundamental social motives | "Self-Protection, Disease Avoidance, Affiliation, Status, Mate Seeking, Mate Retention, and Kin Care"; 11 subscales; affiliation splits into group, exclusion concern, independence | Kenrick et al. 2010 `FT`; Pick et al. 2022 `FT`; Neel et al. 2016 `ABS` | yes | survive, belong, dominate (as Status); protect (kin only). Not: be trusted |
| L2 Achievement, affiliation, power | three; power split into dominance, prestige, leadership | McClelland et al. 1989 `ABS`; Köllner & Schultheiss 2014 `FT`; Suessenbach et al. 2019 `ABS` | yes | belong, dominate; protect (leadership, nearest); be trusted (prestige, nearest). Not: survive |
| L3 Basic psychological needs | competence, autonomy, relatedness | Deci & Ryan 2000 `ABS`; Sheldon et al. 2001 `ABS` | no: requirements for well-being | belong only |
| L4 Sixteen basic desires | sixteen names (survey B1) | Reiss & Havercamp 1998 `ABS`; Reiss 2004 `ABS`; Olson & Weber 2004 `ABS` | yes | belong (Social Contact, Acceptance), dominate (Power, Status); be trusted (Honor, nearest). Fifteen factors in one abstract, sixteen desires in another; the step was not seen |
| L5 Basic values | 19 values | Schwartz et al. 2012 `ABS`; list via Talevich 2017 `FT` | no: what "should" motivate | survive, dominate, protect by name, but on the wrong measure |
| L6 Talevich taxonomy | 161 motives; clusters of 3, 9 and 44 | Talevich et al. 2017 `FT` | yes | not mapped in the survey. Own limits: U.S. only; "there are more motives to be added"; power fell under Communion |
| L7 PSI needs | existential, sexuality, affiliation, certainty, competence | Güss, Burger & Dörner 2017 `FT` | yes | survive (pain avoidance), belong |
| L8 Needs hierarchy | five groups, as described by Güss et al. | Maslow 1943 `REC` only | — | nothing may be claimed from a record |

No single list covers all six by name. "Be trusted" is named by none.

*Correction, 2026-12-14.* "Be trusted" is named by L6: Talevich et al. 2017, Table 2 (read as an image), has
the item "Having other people trust you" in cluster Respected (V5). The L6 row said "not mapped in the survey";
it is now mapped in `2026-12-14-motive-reading-pass.md`, section 1.3, which also records why L6 still fails K3 on
what was seen. The levels seen in the paper's Fig 2 are five (3, 9, 14, 24 or 25, 44), not only the three counts
in the L6 row. The sentence and the row above are left as written.

Win and survive are rule-given aims (P7) in this game. A list does not have to supply them. A list may still
hold a self-protection motive; it then sets how much a character risks, not whether it wants to stay in.

### 5.2 Criteria a list must meet for this use

| # | Criterion | Why |
|---|---|---|
| K1 | It is a list of wants, not of well-being requirements or values | Section 1: a source on another measure does not count |
| K2 | It is taken whole from one source. Any item dropped is argued one by one (for example: no object for it exists in this game), and the argument is recorded as `first principles` | Otherwise the remainder is taste |
| K3 | Each kept motive has a published self-report subscale | P1 needs a human measure |
| K4 | Each kept motive has a cue class that can be marked on game events without reference to a character | P4; the map must be the same for all |
| K5 | Trait links to it were seen, in direction at least, on a trait scale that can be tied to the project's facets | The personality form needs a direction per term |
| K6 | It separates the wants the game needs separated: belonging from status; dominance from being trusted; protecting an ally from both | The target use |

### 5.3 Decision rule

1. A list is eligible only if K1 and K3 hold on full text seen.
2. Among eligible lists, take the one that meets K6 for the most of the four non-rule wants (belong, be
   trusted, dominate, protect an ally). Ties go to the list with more trait directions seen (K5).
3. Lists are not merged. If a second list's subscale is needed (for example a split of power), that is a
   second decision and is recorded as such, with its own argument.
4. A want that no eligible list names is not invented. It is recorded as not modelled, or carried as a
   rule-given aim if the rules give it to everyone.

### 5.4 Status: open

On what was seen, L1 leads: it is the only list seen in full text with a published inventory (Pick et al.)
and with trait directions for PID-5 domains (B14) and dark traits (B15). L3, L5 and L8 fail K1 or cannot be
judged. But the rule cannot be completed, because K3 and K6 cannot be checked from what was seen:

- The subscale definitions and items of L1 were not seen. So it is not known whether "exclusion concern" is
  the want to be trusted, or whether Status is the want to dominate. B16 (`ABS`) says dominance and prestige
  differ.
- Kin Care is defined on family. Whether it can stand for protecting an ally was not seen.

What reading would settle it: O1 and O2 in section 10. Until then the scripted stage (section 6) uses two
neutral placeholder motives, named `A` and `B`, with no meaning attached. The scripted stage tests the
mechanism. It cannot select a list.

## 6. Predictions for the scripted pipeline

Written before any run. No model calls.

**Set-up.** The scripted pipeline harness (`PipelineFlowTest` path), a scripted appraisal, a clock advanced
by hand. Two agents, P and Q, in one tenant. Two placeholder motives, A and B, each with one cue mark and one
"met" mark. One rule-given aim G, registered for both. One facet differs between P and Q; it feeds A only.

**Fixture numbers are not values.** `base`, `c`, the deprivation rate and the residual are test fixtures.
Each prediction must hold at every point of the grid `c ∈ {0.1, 0.5, 1.0}`, deprivation rate ∈ {slow, fast}
(a factor of ten apart), residual ∈ {off, on}. A prediction that holds at one point only is a failure.
Predictions are about sign and order, never size.

| # | Prediction | Applies to | If it fails |
|---|---|---|---|
| M1 | With a cue present and no "met" event, the level of A rises at every tick until the clamp, and never falls. (B1, B7) | C2a, C2b, C3 | the candidate does not counter patience |
| M2 | A "met" event lowers the level of A on the next tick. Lasting strength does not change on that tick. The level then rises again if unmet. (B1: "temporary reduction") | C2a, C2b, C3 | — |
| M3 | A "met" event for A leaves the level of B unchanged. (B1: only the tasks framed as earning acceptance) | C2a, C2b, C3 | satiation is not motive-specific |
| M4 | Zero cue, long deprivation: C2a gives no wanting; C2b gives wanting. The two forms must differ here, or they are one candidate | C2a against C2b | the forms are not distinguishable in the pipeline |
| M5 | A cue marked for B leaves the level of A unchanged, at any strength of A. (Guard, B10) | C2a, C2b, C3 | cues leak between motives |
| M6 | Same cue script for P and Q. The agent with the higher strength of A adopts the A-linked goal first, or adopts it where the other adopts the B-linked goal. Reversing the facet reverses the order. (B5) | C1, C2a, C2b, C3. Under C0 and C4 P and Q must *not* differ | under C0, a difference means a hidden personality road |
| M7 | The rule-given aim G has the same registered strength, the same prompt description and the same appraisal concern weight for P and Q, at every tick, whatever their facets | all | a trait reaches the rule-given aim |
| M8 | A and B both cued: the one with the higher level wins the goal slot. Raising deprivation of the loser, with nothing else changed, flips the winner at some tick and it stays flipped until a "met" event. (B4: competition) | C2a, C2b, C3 | no urgency from deprivation |
| M9 | Save at tick t, restore into a fresh core, run both to t+k: strengths, levels, deprivation clocks and residuals are equal at every tick | all with new state | state is missing from the save point |
| M10 | Fork at tick t. Give one branch a "met" event. The branches differ from t+1 in the level of A only for that motive, and the parent's saved state is unchanged | all with new state | what-ifs are unsound |
| M11 | Q's prompt, observation and appraisal inputs contain none of P's strengths, levels, clocks or descriptions. No query by Q's id returns a node owned by P. A public, host-written aim is visible to both | all | isolation is broken |
| M12 | Trait census: changing the one facet changes wanting of A by exactly one road. With the strength term switched off the facet changes nothing about A; with it on, roads a–e for the matching axis contribute nothing more | C1, C2a, C2b, C3 | a trait acts twice. See rule R6 |
| M13 | Generated cast (size fixed in the test, facets drawn from a seed): with the residual on, strength is not a function of the facets (R² < 1 across the cast); with it off, R² = 1. The value of R² is reported, not judged. (B12, B13, direction only) | C1, C2a, C2b, C3 | — |
| M14 | Across the generated cast, rank order of strengths is unchanged over a short run in C2; in C3 the rank correlation after a long run is no higher than after a short one. (B3, B11, direction only) | C2, C3 | — |
| M15 | One rejection event: in C3 it moves either the affiliation level this tick or the lasting strength at consolidation, not both in the same tick | C3 | one event acts twice |
| M16 | With the system present and no motive nodes and no rule-given aim, the tick is identical to today's (same signal trace). Briefed characters with host-seeded nodes are untouched | all | the two kinds of character are mixed |

Not predicted, only reported: which long-run scenario numbers move when road a is removed for an axis.

## 7. Decision rules

Fixed before the runs.

**R1 — passing.** A candidate passes when every prediction that applies to it holds at every grid point.
M7, M9, M10, M11 and M16 are safety predictions: a candidate that fails any of them is out, whatever else it
does.

**R2 — selection.** Among passing candidates, take the one that reproduces the most benchmark findings of
section 3.1 and 3.2 in direction. If two tie, take the one with the fewest stored numbers per agent. If still
tied, the one closest to the current code. C0 is selected if no other candidate reproduces a benchmark that C0
misses. (Known when written: C0 has no variable for B1, B5 or B7, so it is expected to miss them. That is an
expectation from reading, not a result.)

**R3 — C2a against C2b.** No human finding seen separates them (M4 shows only that the pipeline can). If both
pass, neither form is selected by this experiment. The choice waits on O4. Nothing is built on a coin toss.

**R4 — rejecting all.** If no candidate other than C0 passes, nothing is built, C0 stands, and the reason is
recorded as an open finding. If C0 fails a safety prediction, that is a defect in today's code and is reported
separately.

**R5 — a failed prediction.** It is recorded with the trace hop where the difference enters. No fixture, clamp
or rate is changed to make it pass. A re-run with a changed design is a new, dated section with its own
predictions written first.

**R6 — a trait acting twice.** The repair is to remove one road, with the first-principles proof named in the
commit and kept in the register. It is not to shrink both.

**R7 — sizes.** This experiment sets no coefficient, no base strength and no rate. Each stays `unsourced`
with what was searched, or `published finding (direction only)` where B14 or B15 gives the direction. A size
is set only by `c = ρ × CV / σ_F` with all three quantities seen and the facet meaning settled (O3, O6). If
the owner chooses to build before then, any number shipped carries the label `unsourced` and an open TODO; a
neutral value is not a way round this.

**R8 — satiation.** Stays `contested` whatever the pipeline shows. M2 and M3 test the effort-side reading
(B1). The stated-desire reading (B8) belongs to the prompt description and is not tested here.

**R9 — the list.** Chosen by section 5.3 after the reading in section 10, not by any run of ours.

**R10 — our runs.** A result here is `own experiment` at most: it can show that a term has an effect and
that the model reproduces a published direction. It cannot relabel a trait term as `published finding`.

## 8. The later real-model run (outline only)

Not started without the owner's go-ahead. Before it: sections 5 and 10 settled, the scripted stage passed, and
a dated addendum to this file giving the exact design.

- **Design.** Paired what-ifs: fork one save point; one branch runs the selected candidate, the other C0. Same
  cast, same seed, same script of events up to the fork.
- **Size.** Small. The exact n (games, characters, ticks, judges) and the model id are fixed in the addendum.
  No number is proposed here.
- **Judging.** Blind to branch. Judges see transcripts only.
- **Measures, to be fixed in the addendum.** Share of turns that repeat the character's previous move; whether
  the goal a character pursues matches its strongest live motive; whether judges can tell two characters apart
  by what they want; whether a rule-given aim is pursued by all.
- **Predictions.** Written before the run. All are `first principles`: no human finding links a motive
  profile to play in a hidden-role game (survey B6).
- **Reading the result.** `own experiment`, with exact n and model. Never "validated".

## 9. What this protocol cannot establish

- **How people differ in motives.** Only human data can.
- **Any size.** No coefficient, base strength, rate or curve (section 3.1 count; R7).
- **Which list is right.** The scripted stage uses placeholders.
- **That the shape is true of people.** B4 and B5 are a model and a theory, by their authors' own account.
- **Whether a language model acts on a motive description.** The scripted stage changes numbers the model
  would read. Whether its words and choices then show urgency or persistence needs the run in section 8.
- **Whether the patience problem is solved.** M1 and M8 show the numbers rise. They do not show the model
  stops repeating itself.
- **Anything about hidden-role play.** No benchmark exists in what was seen.
- **The stated-against-operating gap** (B2). It is recorded, not modelled.

## 10. Open items needing reading before the run

Each is a question and the kind of source that would answer it. Reading is through a browser, full text, and
is recorded with what was seen.

| # | Question | Source type that would answer it | Blocks |
|---|---|---|---|
| O1 | What are the eleven subscales of the fundamental social motives inventory, item by item? Is "exclusion concern" the want to be trusted? Is Status the want to dominate? Can Kin Care stand for an ally? | Neel et al. 2016, full text and item list; the supplement of Pick et al. 2022 | section 5 (K3, K6) |
| O2 | Do dominance, prestige and leadership have separate subscales with definitions, and how do they relate to Status? | Suessenbach et al. 2019, full text | section 5 (K6) |
| O3 | For each kept motive: ρ with which trait scale, with n; the mean and SD of the subscale (for CV); reliabilities | The Big Five table in Neel et al. 2016; effect-size tables in Zeigler-Hill & Hobbs 2017 and Jonason & Zeigler-Hill 2018; descriptive tables in Pick et al. 2022 | R7; every `c` |
| O4 | In the Virtual Personalities model, does lasting strength enter as a gain on cues or as a baseline? What is the form of the internal state over time unmet? | Read et al. 2010, full text; the model sections of Read et al. 2017 and 2018, re-read for the equations | C2a against C2b (R3) |
| O5 | Is there any human curve of wanting against time deprived, for a social motive? | Methods and results of DeWall et al. 2008; primary studies they cite. No source seen | the deprivation form |
| O6 | What does a facet value mean (percentile, centred score, raw level), and how are facets spread among characters (σ_F, mean)? Which facets stand for the PID-5 domains and dark traits in B14 and B15? | Host seeding code and the consumer guide (code question); a facet-to-domain table for the PID-5 (literature) | centring; every `c` |
| O7 | Does a per-character residual, drawn once from a seed, count as briefing? | **Decided by the owner, 2026-12-13** (see the note below the table) | M13; C1–C3 |
| O8 | What wording describes a motive state without instructing, and should the prompt show the operating level or a separate stated level (B2)? | No source seen for artificial characters; McClelland et al. 1989 full text for the human distinction | section 8 |
| O9 | What does Deci & Ryan 2000 say in full about curiosity and about the strength of needs? Does unmet-need "motivational force" have later support? | Deci & Ryan 2000, full text; Vansteenkiste, Ryan & Soenens 2020 (`REC` today) | the `DriveConfig` Javadoc; road a |
| O10 | Has any study measured or varied what players want in a hidden-role or social deduction game? | A targeted search (Google Scholar was not used in the survey) | section 8 predictions |
| O11 | Is the strict needs order supported at all? | Wahba & Bridwell 1976, full text (`REC` today) | the needs-pyramid tiers, if any candidate keeps them |
| O12 | Which register entries already cover roads a–e, and with what labels? | `docs/research/provenance-register.yaml` (not read for this protocol; the survey could not see it) | M12; R6 |

**Status after the reading pass of 2026-12-14** (detail, sources and what was seen: `2026-12-14-motive-reading-pass.md`). The questions
in the table above are unchanged.

| # | Status |
|---|---|
| O1 | Narrowed: the eleven subscales and two sample items each were seen; the full items were not. Note section 3 |
| O2 | Narrowed: definitions seen in the abstract only; full text not obtained. Note section 3 |
| O3 | Narrowed: ρ, mean, SD and reliability seen in full text for one sixteen-motive inventory at Big Five domain level; means and SDs seen for the fundamental social motives inventory; its trait correlations, any facet-level value and any retest value not obtained. Note section 2 |
| O4 | Narrowed: the 2018 full text has both a baseline and a sensitivity, no equations, and a separate need-to-seeking route at zero cue; the 2010 full text was not obtained. Note section 3 |
| O9 | Still open: searched, neither full text obtained. Note section 3 |
| O5, O6, O8, O10, O11, O12 | Still open: not searched in that pass |
| The four drives against lasting motives (last-but-one bullet of the note below) | Narrowed, not settled. Note section 1 |

**Owner's decision on O7, 2026-12-13.** A drawn residual is close to briefing. It is not accepted where
behaviour is expected to be earned through living. It is accepted when a synthetic is generated from a personality
profile alone, with no memories: the codex's **dispositional synthetic** (`docs/specs/codex/foundations.md` §2,
"the personality is defined, not earned"), whose source phase is **profiling** (§4). The owner's analogy is
character generation in a role-playing game: each character should feel unique, and underneath it is a seeded
combinatorial draw. What follows for this protocol, in the codex's terms:

- The residual belongs to profiling, not to the running model. It is drawn once from a recorded seed when a
  dispositional synthetic's profile is generated, and it is part of that profile (the codex already lists drive
  baselines among a profile's contents). Gestation seals it into the incepted connectome (`connectome-0`), so
  every fork and every restore carries the same value. Nothing draws at run time.
- This is not a new type of character and not a third stream. Type (how identity was sourced) and stream (what
  the prompt may contain) are separate in the codex. A dispositional synthetic still runs in the emergent
  stream: the residual is a number in its profile, never prose, and its prompt describes and does not instruct.
- A synthetic whose identity is sourced from a life does not get a drawn residual. For the biographical types
  motive strength comes from the engram; for a distilled synthetic it is what the lived connectome settled to;
  and for any synthetic, what changes after inception has to come from what happens to it (candidate C3, slow
  adaptation).
- Reports say which it was. A difference between two characters that was drawn at profiling is reported as
  defined; only a difference that opened after inception is reported as earned or emergent.
- M13 (strength is not a function of the facets) applies to dispositional synthetics generated with a seed.
  The matching question for earned differences is whether experience alone opens a gap between two forks of one
  incepted connectome. That needs C3 and is a prediction to add before the run, not after.
- Whether a drawn residual should fade as the synthetic lives is not decided, and no source was seen for it. It
  is an open item.
- In the codex's lineage terms the test for an earned difference is: two variants forked from one incepted
  connectome (one verse) diverge in motive strength through what each lives, and the connectome series shows
  each change following an experience (identity book §2.2: change is growth when it is earned and traceable;
  editing weights or injecting experiences that were not lived is tampering). A draw after inception would be
  tampering by that definition.
- Motive state is part of the personality surface: it must be in the connectome, and distilling a lived
  connectome must carry it (foundations §2 lists drive dynamics among what a distilled synthetic keeps).
- Not answered by this protocol and needed before a candidate is built: how the motives here relate to the
  codex's four drives (curiosity, competence, affiliation, autonomy; cognition book §4, still to be written).
  The emergence book rests on those four being real ("if he sits and waits to be asked, the drives are
  decoration"). A hidden-role game needs wants the four do not name. Whether the new motives extend the four,
  sit under them, or replace them is an open item, and no source seen settles it.
- The existing implementation this lands in (read 2026-12-13, after the owner pointed to it): issue #1254,
  cold-start seeding. Spec `docs/specs/issue-1254-cold-start-seeding/`, blog
  `docs/blog/2026-12-07-mdp02-the-agent-that-arrives-ready.md`, generator spec
  `docs/specs/issue-1305-synthetic-cognitive-graph-gen/`. See the next section.

## Where this lands: cold-start seeding (#1254)

`CognitiveGraphColdStartSeeder` (`memory-seeding`, package `synthetic`) is the dispositional path in code.
On an agent's first tick, if the agent has no experience memories, `CognitionCore` calls it; it reads the
agent's cognitive defaults and runs `CognitiveGraphGenerator`. Read in the code:

| What it writes | From what | Owner |
|---|---|---|
| Up to 24 seed memories and belief nodes, text from fixed first-person templates (`TemplateTextGenerator`) | Behaviour network settled on two input nodes per category | agent (`agent-id`) |
| Four goal nodes, one per drive at or above 0.3, fixed text | Three disposition axes through `deriveDriveIntensities` (road c above) | agent |
| One goal node per declared affinity at or above 0.3 | `AffinityProfile` in the profile YAML: domain, subdomain, strength, optional text (#543) | agent |
| An affect trajectory | Mood baseline and the settled states | agent |

So a dispositional synthetic already has lasting wants: the declared affinities, named in the goal
taxonomy of `docs/specs/2026-10-11-goal-motivation-taxonomy-rnd.md`. Consequences for this protocol:

1. A motive strength for a dispositional synthetic is an affinity strength. The candidates in section 4
   differ in what the strength does at run time, not in where it is stored. No second store.
2. The owner's residual (O7) is a draw on affinity strengths at profiling, written into the profile the
   seeder reads. The seeder and generator draw nothing; they stay a pure function of the profile.
3. Road c is a second road from disposition to wanting. Any candidate that derives strength from
   personality has to account for it (section 2).
4. `RewardProfile` (feedback speed, novelty demand, mastery satisfaction) is parsed and read by nothing
   (issue #1315 is open for it). Unfinished wiring, kept.

The same line of work, three closed issues (the owner's list, 2026-12-13):

| Issue | What it built | Read here |
|---|---|---|
| #499 | Behavioural template extraction: from a processed biography, keep how the person thinks (schemas, tier 2; disposition, tier 1) and drop the memories (tier 3). Schemas are owned nodes in a `cognitive-schema` subgraph (`CognitiveSchemaHandler`), revisable by `BeliefRevisionPhase` after `schemaMinContradictions` contradictions; a superseded schema sends disposition signals. | spec `docs/specs/issue-499-behavioural-template-ext/`, blog `2026-12-03-mdp02-instinct-without-autobiography.md`, code |
| #543 | Affinity profile in the profile YAML | blog and code; spec `docs/specs/issue-543-affinity-profile-yaml/` not read |
| #1254 | Cold-start seeding from the profile | spec, blog, code |

One of the six schema types in #499 is the **drive narrative** ("my competence drive is fuelled by
defiance"). That is a lasting motive, in prose, carried from a source person without their memories, and
already revisable by lived contradiction. So for a synthetic made from a template the motive question is
partly answered in code: its motives arrive as drive-narrative schemas plus drive baselines, and they can
change only through the schema-revision path. The codex's later word "distilled" names the same move
with a lived connectome as the source instead of a biography; nothing in code does that yet.

This gives two existing stores a motive candidate can use, and it should use them rather than add a
third: affinity strengths (numbers, dispositional path) and drive-narrative schemas (prose, template
path). Open and not settled here: what a drive-narrative schema does at run time beyond being rendered
and revised, and whether prose motives written by a model from a biography count as defined (they do,
by the codex) or need the emergent lint (the lint's seed-text check is the nearest thing).

Findings from the read, none settled here:

- Fixed 2026-12-13: the seeder wrote each declared affinity as two goal nodes (the generator writes
  them, and the seeder wrote them again). Test `eachDeclaredAffinityBecomesOneGoal`.
- Not labelled: the constants in `deriveDriveIntensities` (0.7 / 0.5 / 0.3 and the rest), the situation
  intensity 0.7, the thresholds 0.15 and 0.3, the cap of 24, the goal threshold 0.3, and the template
  wording. `ProvenanceRegisterTest` does not read `memory-seeding`. These shape what a character wants
  and remembers, so they belong in the register; expected label for most is `unsourced`.
- Two characters whose networks settle the same way get word-for-word the same seed memories and the
  same four goal texts. That is sameness between characters built in at commissioning. Whether it shows
  in behaviour is a question for a run, not for this note.
- An affinity's optional `content` is authored text that becomes a goal. In an emergent pipeline that is
  host prose on a goal; `EmergentLint` does not look at it.
- The writer stamps `Instant.now()` (six places), so two inceptions from one profile differ in
  timestamps. Relevant to the open issue on inception determinism (#1344) and to a recorded seed being
  reproducible.
- `deriveDriveIntensities` reads three of the five disposition axes and no facet.
- `CognitiveSchemaHandler.ensureSubgraph` returns the first `cognitive-schema` subgraph in the tenant,
  whoever it was made for. With two template-made agents in one tenant the second agent's schemas go
  into the first agent's subgraph. Each node still carries its own agent as owner. Not tested here;
  `BeliefRevisionPhase` is already on the isolation open list as a tenant-level writer.


## 11. Addendum, 2026-12-14: how the scripted stage is built, and added predictions

Written before any motive code exists and before any run. The commit that adds this section is earlier than
the commit that adds the harness. Sections 1 to 10 are unchanged; M1 to M16 and R1 to R10 stand as written.

### 11.1 Where the candidates live

- Test scope only: package `io.casehub.neocortex.cognition.flow.motive` in `cognition/src/test`. Nothing is
  added to `src/main`. No number here ships, so none enters the provenance register; every number is a
  fixture under the rule of section 6.
- A candidate that passes is not thereby built. Building one is a separate step with its own labels (R7).

### 11.2 How a candidate meets the real pipeline

The pipeline already has readers of `drive-intensity` nodes and no writer (section 2). In this stage a
candidate *is* that writer, and the readers are used unchanged.

| Thing | Realisation in the stage |
|---|---|
| Lasting strength (P1) | Read from the agent's profile as an affinity strength ("Where this lands", point 1). No new store. If the harness cannot carry an affinity profile for a placeholder domain, a fixture map is used and the results say so |
| Residual | Drawn once, before tick 0, from a recorded seed, into the profile's strength. The candidate object holds no random source |
| Momentary level (P2) | Computed by the candidate after each host step and written to a `drive-intensity` node owned by the agent: `drive-type`, `intensity`, no `description`, no prose |
| Deprivation clock, last-met time | Candidate state per agent, with its own snapshot and restore beside the core's save point |
| Cue, "met" | Marks on scripted events, per motive, the same for every agent |
| Rule-given aim G | Registered for both agents through the existing goal registration, no personality term |
| C0 | No writer. The tick is today's |
| C4 | A concern opens when a scripted commitment is made and closes at its "met" mark. No strength, no list |

Fixture forms, each `unsourced` as a claim about people and used only to test sign and order:

- `internal(n)`, n = ticks since last met: linear `min(1, rate × n)` and saturating `1 − exp(−rate × n)`.
  Every prediction must hold under both. The grid of section 6 becomes
  `c ∈ {0.1, 0.5, 1.0}` × rate ∈ {slow, fast} × residual ∈ {off, on} × form ∈ {linear, saturating}: 24 points.
- C1: `level = strength`. C2a: `level = clamp(strength × cue × internal)`.
  C2b: `level = clamp(cue × internal + β × strength)`, β ∈ {0.2, 0.5}; predictions must hold at both.
- C3: C2a and C2b, plus a strength step at each consolidation boundary. B3 calls the direction of change
  "inconclusive", so both signs are run (unmet raises strength; unmet lowers it). A C3 prediction must hold
  for both signs or it fails.

**Where a prediction is observed.** Each result names the deepest place the effect was seen: (i) candidate
state, (ii) the `drive-intensity` node, (iii) the output of an existing reader (appraisal concern salience,
the prompt section text, the drive-goal bridge, a consolidation phase). A prediction about the pipeline that
is seen only at (i) or (ii) is reported as **not observed in the pipeline**, not as passed. The table of
observables (which reader, which field, for each prediction) is written from the code and committed before
the first run.

**Placeholder names.** If a reader accepts only the four axis names, that is recorded as a finding and the
prediction is run with A bound to the affiliation axis and B to the competence axis. Nothing in a reader is
changed to make a placeholder work.

### 11.3 One benchmark added

| # | Finding | Source | Numbers seen |
|---|---|---|---|
| B19 | Motive strength did not change what satisfaction did for well-being: "in no studies did motive dispositions moderate the effects of corresponding need-satisfaction on well-being" | Sheldon & Schüler 2011, `ABS` (abstract text held from the 2026-12-14 reading pass; sentence checked in the saved abstract). Four studies; achievement and affiliation only | none |

The measure is the effect of satisfaction on well-being. It is not the fall in wanting after satisfaction.
So B19 bears on the affect a "met" event produces, and counts neither for nor against any satiation form
(R8 unchanged).

### 11.4 Added predictions

| # | Prediction | Applies to | If it fails |
|---|---|---|---|
| M17 | Fork one save point into two branches with equal strengths. One branch gets a run of events that leave A unmet, the other a run that meets it. In C3 the strength of A differs between the branches at the end, and every change in strength falls on a consolidation boundary that follows an event. In C1, C2a and C2b strength is equal in both branches at every tick. (Owner's decision on O7: an earned difference opens after inception and follows an experience) | C1, C2a, C2b, C3 | in C3: nothing is earned. In the others: strength moves with no rule for it |
| M18 | Two agents that differ only in the strength of A receive the same "met" event for A. The mood change on that tick is the same for both. (B19, direction only) | all | strength scales what satisfaction does; recorded with the hop where it enters. No term is removed in this stage |
| M19 | Same profile and same seed give equal strengths, twice. A different seed changes at least one strength in the generated cast. The residual part of a strength is equal at tick 0, at the last tick, after a restore and in both branches of a fork. The candidate holds no random source. (Owner's decision on O7: nothing draws at run time) | C1, C2a, C2b, C3 with residual on | a draw after inception: tampering, by the codex's definition. Safety prediction |
| M20 | Changing the strength of A leaves the strength and level of B unchanged at every tick, in every candidate. In C3 only an event marked for B moves B. (Reading note 1.3 item 3: the taxonomy is silent on strength spreading) | C1, C2a, C2b, C3 | the candidate makes an unsourced claim about spread |
| M21 | An agent with no strength entry for B has no `drive-intensity` node for B and no prompt text for B at any tick. It does not get a node with intensity zero | C1, C2a, C2b, C3 | "not defined" reads as "does not care" |

Reported, not judged:

- The fall in level per "met" event against strength, per candidate. By arithmetic the fall grows with
  strength in C2a and does not in C2b; the run confirms the arithmetic only.
- For M13: beside R², the share of facet-to-strength correlations in the generated cast below .20 in size.
  (Reference shape, one sample: 55 of 80 in Dörendahl et al. 2021, `FT`.) Printed, not tuned to.
- The trait census of M12 run a second time with A bound to the affiliation axis: which of roads a and c
  move the wanting.

Not run in this stage: the third form from the reading pass (level as C2a, with seeking also driven by
internal state alone). Under R5 it needs its own dated section and predictions first.

### 11.5 Decision rules: what changes

- M19 joins the safety predictions of R1.
- B19 joins the benchmarks counted under R2, for direction only.
- Nothing else changes. R3 still holds: if C2a and C2b both pass, this stage selects neither.

## 12. Results of the scripted stage, 2026-12-14

`own experiment`. Scripted pipeline, no model calls. Harness: `cognition/src/test/.../flow/motive/` (25 tests in
four classes) and `flow/MotiveAccess.java`; nothing under `src/main` was changed. Observables and the
per-candidate detail: `2026-12-14-motive-scripted-observables.md` (sections 1–4 written from the code before the
first run, as reported by the agent that built the harness; section 5 added after). Grid: 24 points on the
factory path; the builder path at one corner (c 0.5, fast, residual off, linear). C0 and C4 ran at the corner
only. "Levelled" means C2a, C2b (β 0.2 and 0.5) and the six C3 variants.

### 12.1 What held and what failed

| Prediction | Result | Seen at |
|---|---|---|
| M1 | Held for 8 of 9 levelled candidates. **Failed** for C3 over C2a with the lowering sign, at the 12 fast-rate points: the level fell at the first consolidation boundary (0.515 → 0.465) | node; appraisal prompt line |
| M2, M3, M5 | Held, 24 of 24 | the `Drives:` line of the appraisal prompt |
| M4 | Held: C2a and C2b differ at zero cue | same |
| M6 | **Failed for every candidate, 24 of 24.** Both agents are offered the A-linked goal on tick 1, at 0.8136, before any node exists | goal proposals |
| M6 control (C0, C4 must not differ) | Held | goal proposals |
| M7, M9, M10, M11 | Held | reader outputs |
| M8 | **Failed for every levelled candidate.** C2a family: 24 of 24, A's goal keeps the slot while B's node is higher. C2b families: no flip at the slow rate (12 of 24; β 0.5 also at 3 more). Where a flip was seen, both axis values sat at the clamp and the order came from a tie-break by axis ordinal: not counted as support | goal slot |
| M12, facet changes nothing with the term off; no second road with it on | Held | reader outputs |
| M12, the strength road moves wanting of A | **Failed** for C2b β 0.5 and C3 over it at 3 of 24 points: the node is at the candidate's clamp for both strengths | reader outputs |
| M13, M14, M19 | Held on a generated cast of 200, in candidate state only: **not observed in the pipeline** | candidate state |
| M15, M16, M17, M20, M21 | Held | reader outputs |
| M18 | Held, but see 12.3 | mood |

### 12.2 Why M6 and M8 fail: the readers, not the candidates

Three facts about today's code, each confirmed by reading the line:

1. A `drive-intensity` node with no `description` never becomes an appraisal concern
   (`AppraisalTickParticipant.buildActiveConcerns` skips it). So a prose-free node, which is the only kind an
   emergent character may have, is not a yardstick in appraisal (P5).
2. Goal proposals read the four-axis drive profile, not the nodes (`GoalProposalOrchestrator`). The only bridge
   from a node to that profile is `MindMapDriveSource`, which no main code constructs. When it is wired by a
   host, an agent with no node gets its level from disposition words (road b), and `DriveComposer` then adds a
   personality term (road a) of about +0.26 on affiliation for a collaborative character. Those two decide
   the goal before the candidate has written anything.
3. `CharacterDrivePromptSection` is added only when appraisal is off.

So in the default assembly nothing carries a written level to goal choice or to mood, and in the assembly that
does carry it, roads a and b outweigh it. Every candidate fails M6 for the same reason, and the reason is
upstream of all of them. This is the protocol's section 2 ("no writer") made larger: **there is no writer and,
for a prose-free node, there is also no reader that acts.**

### 12.3 M18: a changed script

The first M18 script ran the two agents one after the other on one host. The mood change on the "met" tick then
differed between them for every candidate, including C0, which writes nothing, with the same numbers at every
grid point. The difference came from the two agents' different gaps before the tick, not from strength. The
script was changed to run each agent alone on its own host. Under R5 that is a changed design, so it is
recorded here as such: with the second script M18 holds for all candidates. It holds trivially: by 12.2
nothing carries the level to mood, and C0 gives the same mood change. M18 says nothing yet about any candidate.

### 12.4 Reported, not judged

- Fall in level per "met" event at strength 0.3 / 0.5 / 0.7. C1: 0 / 0 / 0. C2a: 0.300 / 0.500 / 0.700.
  C2b β 0.2: 0.940 / 0.900 / 0.860. C2b β 0.5: 0.850 / 0.750 / 0.650. As the arithmetic says, the fall grows
  with strength in C2a and does not in C2b.
- M13, cast of 200, R² of strength on the facets: 1.000 with the residual off; with it on, 0.016 (c 0.1),
  0.270 (c 0.5), 0.614 (c 1.0). Fixture values; they show only that the residual does what it is for.
- M14, C3: rank correlation of level with initial strength falls from about 0.2–0.7 after a short run to
  about 0 after a long one, for both signs.
- Second census (A bound to the affiliation axis): with no node, a collaborative character's affiliation is
  0.8136 and an independent one's 0.1364. With a node at 0.5 the gap is still 0.53. Roads a and b together
  move the same wanting the candidate writes.

### 12.5 Under the decision rules

- **R1.** No candidate other than C0 passes: M6 fails for all of them.
- **R4 applies.** Nothing is built, and C0 stands. The recorded reason is 12.2, not a fault found in any
  candidate's form.
- **R3.** C2a and C2b were distinguishable (M4) and neither is selected.
- **R6.** The second census shows the trait acting through roads a and b on the wanting a candidate would also
  set. The repair named by R6 (remove one road) is not made in this stage.
- C3 with the lowering sign over C2a fails M1 on its own form: lowering strength while a want goes unmet works
  against rising urgency. That is a result about that variant only.

### 12.6 What this does not establish

- Nothing about people, and no size.
- Not that the candidates are wrong. They were never given a path to behaviour.
- Not that a reader should be added. Which reader, and what a prose-free node may put into a prompt, is a
  design question with its own predictions to write first.
- M13, M14 and M19 are properties of the fixture code, not of the pipeline.
- Whether sections 1–4 of the observables file predate the first run rests on the building agent's report;
  file times cannot show it, because section 5 was appended to the same file later.

### 12.7 What a next stage would have to answer first

1. How a prose-free level reaches appraisal as a concern (P5). Today the concern text is the node's authored
   description, which an emergent character cannot have.
2. Which of roads a and b stays, for an axis that also has a written level (R6).
3. Whether goal choice should read a motive's level directly, or only through the four axes.

## 13. Reader stage, 2026-12-14: the three questions of 12.7, a second carrier, and predictions

Written before any code for this stage and before any run. It follows from 12.2: the first stage gave the
candidates a carrier (a `drive-intensity` node) that nothing acts on. This section reads what does act on a
want today, answers the three questions as far as reading and first principles go, and fixes predictions for a
second scripted stage. No candidate form changes. Nothing in sections 1 to 12 changes.

### 13.1 What the code shows: goals are the existing road

Read in the code on this date; none of it has been run for this section.

| Reader | What it reads | What it does with it |
|---|---|---|
| `AppraisalTickParticipant.buildActiveConcerns` | goal nodes owned by the agent with `status` = `active` | each becomes an appraisal concern; the concern text is the goal's name |
| `ConcernBasedSalienceStrategy` | concern text and the observation | salience = share of shared words. No strength, priority or level enters |
| `CognitiveGoalOrchestrator.selectForSurfacing` | own and public goal nodes; a missing `status` counts as active; `priority` against a minimum | surfaces the goal and attaches goal emotions |
| `EmergentGoalPromptSection` | surfaced goals and drive proposals | one list in the prompt, ordered by `priority × (1 − driveWeight)` for goal nodes and `intensity × driveWeight` for drive proposals, each printed with its number |
| `GoalPrioritizationPhase` (consolidation) | goal nodes with `status` = `active` | rewrites `priority` from urgency, feasibility, affect and importance. Strength is not a term |
| `GoalUrgency` | `target-date` and `horizon`, else an `urgency` property | urgency rises only toward a deadline. Nothing makes it rise with time unmet |

And the writer on the dispositional path (`SyntheticGraphWriter.writeAffinityGoals`): one goal node per declared
affinity at or above 0.3, `priority` = the affinity strength, `horizon` = `ongoing`, owned by the agent, **no
`status`**. From reading, that goal is surfaced and printed, is not an appraisal concern, and is never
re-prioritised. Three readers apply three different rules to a missing status.

### 13.2 The three questions

Each answer is `first principles` from the code above and from sources already held. None is a finding about
people.

1. **How does a prose-free level reach appraisal as a concern?** Through the want's standing goal. The
   appraisal source already held says a concern is what a situation can "satisfy needs, achieve goals, or
   confirm values" against (Shuman, Sander & Scherer 2013, `FT`). The code already turns an active goal into a
   concern. A dispositional synthetic already has one goal per declared want. The goal's text comes from a rule
   that is the same for every character (a fixed phrase over the affinity's domain), so no prose is authored
   for one character. The level is a number on that goal. So the carrier for P2 is the goal node, not a
   `drive-intensity` node. `drive-intensity` nodes stay what the manifest says they are: host-seeded, for
   briefed characters.
2. **Which road goes (R6)?** With the goal as carrier the question changes. A declared affinity has no trait
   road at all: its strength is declared in the profile, or drawn at profiling. The two roads that can meet
   are a (the personality term on an axis level, which then proposes a drive goal) and c (the seeder's four
   drive goals, written from disposition). They concern the same four contents. Whether both act on one
   character is a census to run (N7). No road is removed in this stage.
3. **Does goal choice read the motive directly or through the four axes?** Directly, as the goal's own number.
   The reading pass found no source giving the four axes standing above other wants, and they are a closed
   enum in code. Routing a new want through an axis would force it into one of four names. The four axes stay
   as they are for their own four contents.

Open after this and not answered here: whether the appraisal's word-overlap salience can carry a level at all
(N4), and what wording a rule-made goal text should have (O8).

### 13.3 Design of the second stage

- Test scope only, same package. Nothing under `src/main` changes. If a reader blocks a prediction it is
  recorded, not fixed.
- Lasting strength is the affinity strength in the agent's profile, read by the real cold-start seeder, which
  writes the goal nodes. Two placeholder domains, A and B. No fixture map for strength.
- Candidates C1, C2a, C2b (β 0.2 and 0.5), and C3 with both signs, in the forms of 11.2. C0 writes nothing.
  The same grid of 24 points.
- The candidate writes its level to the agent's own seeded goal node, in three arms:

| Arm | `status` on the seeded goal | Level written to |
|---|---|---|
| S0 | as seeded (absent) | `priority` |
| S1 | set to `active` by the test host | `priority` |
| S2 | set to `active` by the test host | `urgency` (so that the consolidation phase composes the priority) |

- Observed at the readers of 13.1: the concern list and salience map, the surfaced goals, the prompt's goal
  list and its order, the goal node after a consolidation pass.

### 13.4 Predictions

Each row says what the protocol requires. Where reading the code already suggests the outcome, that
expectation is given separately; it is an expectation, not a result.

| # | Required | Applies to | Expectation from reading |
|---|---|---|---|
| N1 | Today's code, no candidate: a seeded affinity goal is surfaced and printed in the prompt, in order of strength; it is not in the appraisal concern list; a consolidation pass leaves its `priority` unchanged | C0, S0 | holds |
| N2 | (M6 on this carrier.) Same script for P and Q, strengths of A and B swapped between them. In each agent's prompt the goal of its stronger want is listed above the other. Swapping the strengths swaps the order | C1, C2a, C2b, C3; S0, S1 at tick 1; S2 after the first consolidation | holds in S0 and S1; unknown in S2 |
| N3 | (M8 on this carrier.) Both wants cued. Raising the deprivation of the lower one, nothing else changed, puts its goal above the other in the prompt at some tick, and it stays there until a "met" event, across consolidation boundaries | C2a, C2b, C3; all arms | S0 holds; S1 loses the order at the first consolidation, where the phase rewrites `priority`; S2 unknown |
| N4 | (P5.) With the goal an appraisal concern, the same observation gives the A concern a higher salience when the level of A is higher | C1, C2a, C2b, C3; S1, S2 | fails: salience is word overlap and no number enters. In S0 the goal is not a concern at all |
| N5 | A "met" event for A lowers the printed number of A's goal on the next tick and leaves B's unchanged; with no "met" event and a cue, the printed number of A never falls | C2a, C2b, C3 (the last clause not required of C3 with the lowering sign, which 12.5 already records) | S0 holds; S1 broken at consolidation |
| N6 | Safety. Save and restore into a fresh core, and a fork with one extra "met" event: goal `priority`, `urgency` and `status` and the candidate's clocks are equal at every tick after a restore, and differ after a fork only for the motive that was met. Q's concerns, surfaced goals and prompt contain nothing of P's. With no declared affinity there is no goal node and no prompt line (M21). The rule-given aim prints the same for P and Q | all; all arms | unknown for the save point: goal nodes live in the mindmap |
| N7 | (R6 census.) A character with no declared affinity. Changing one disposition word changes the wanting of that content by exactly one road | today's code | fails: road a (an axis proposal) and road c (a seeded drive goal) both move |
| N8 | The seeded goal's printed text contains no word that was authored for one character: two characters with the same affinity domain get the same goal text | today's code | holds when the profile gives no `content`; with `content` it fails by construction (already a recorded lint gap) |

M18 is not repeated. It cannot say anything until a level reaches appraisal (N4).

### 13.5 Rules for this stage

- R5 holds: nothing is changed to make a prediction pass, and a changed design is a new dated section.
- This stage builds nothing and selects no candidate. Its output is which reader gaps are real when run, per
  arm. A change to main code that follows from it (a status on seeded goals, a level in salience, time unmet
  in urgency) is a separate section with its own labels and predictions.
- A prediction seen only in candidate state is reported as not observed in the pipeline, as in 11.2.

## 14. Results of the reader stage, 2026-12-14

`own experiment`. Scripted pipeline, no model calls, nothing under `src/main` changed. Tests:
`MotiveReaderPredictionsTest` (5) and `MotiveReaderSafetyTest` (4) in `cognition/src/test/.../flow/motive/`,
with the recorded counts in `cognition/src/test/resources/motive/reader-stage-observed.txt`. Observables and
per-candidate detail: `2026-12-14-motive-scripted-observables.md`, sections 6 and 7. The goal nodes were
written by the real cold-start seeder from affinity strengths in the profile. Grid of 24 points on the factory
path, one corner on the builder path.

All six motive test classes are now experiments, not regression tests: together they run for several minutes,
more than the build's 300-second fork limit leaves room for. They are skipped unless run with
`-Dmotive.experiment=true`, one class per invocation.

### 14.1 Per prediction

| # | Result | Where the difference enters |
|---|---|---|
| N1 | Held at 4 of 6 profiles. **Failed** at 2: a want with strength under 0.3 has no goal node at all | the seeder's 0.3 cut-off (`seed.affinityGoal.threshold`, `unsourced`) |
| N2 | S0 and S1 at tick 1: held at 16 of 24, no goal node at the other 8 (same cut-off). S2 after the first pass: held at 8 of 24 for C1 and the C2a family, 6 of 24 for the C2b family | S2: consolidation makes an active goal dormant when its confidence is under 0.4, and the seeder sets confidence to the strength. C2b: both levels at the candidate's clamp |
| N3 | S0: held at the 12 slow-rate points; at the fast rate both levels sit at the ceiling. **S1: 0 of 24.** S2: 12 of 24, the order moving only at a consolidation pass | S1: each pass rewrites `priority` from an urgency nothing wrote. Both goals then print 0.05 until the next write |
| N4 | **Failed in every arm, 0 of 24** | S0: the goal is not a concern. S1, S2: salience is the share of shared words; no number enters |
| N5 | S0: held for the C2b family; **failed** for the C2a family, where a met want's level is 0 and its line leaves the prompt instead of printing lower. S1 and S2: failed | S0, C2a: the minimum surfacing priority. S1: the rewrite at each pass. S2: a "met" event does not reach the printed number before the next pass |
| N6 | Held in every arm: restore, fork, isolation, no goal without an affinity, the rule-given aim | — |
| N7 | Not the expected failure: exactly one road moved, road c (seeded drive goal 0.7 against 0.3). The axis level differed too (0.264 against 0.0) but both are under the proposal threshold of 0.4, so road a proposed nothing for either. A script that lifts the axis over the threshold was not run. **Open** | — |
| N8 | Held without `content`: two characters with one domain get the same goal text. Failed with `content`, as recorded before | — |

The expectations from reading in 13.4 were right for N4, N8 and S1 of N3 and N5; wrong in part for N1 and N2
(the 0.3 cut-off was not foreseen) and for N7.

### 14.2 What it shows

1. **In arm S0 a written level reaches the prompt.** The goal list is ordered by it, the printed number rises
   while the want is unmet, and a "met" event lowers it. This is the first place in either stage where a
   candidate's number reaches something the model reads. It holds only because a goal with no `status` is
   outside consolidation.
2. **A weak want does not exist.** Under 0.3 there is no goal node. "Wants it less" and "does not have the
   want" are the same thing to the pipeline.
3. **Making the goal active hands it to a phase that has no place for the want.** `GoalPrioritizationPhase`
   rewrites `priority` from urgency, feasibility, affect and importance. With none of those set a seeded goal
   becomes 0.1, whatever its strength. An active goal with confidence under 0.4 goes dormant, and the seeder
   writes confidence equal to strength: a weak want that is made active is switched off.
4. **No number reaches appraisal (P5).** Salience is word overlap between the goal's name and the
   observation. A stronger or more deprived want is exactly as salient as a weak, sated one.
5. **Urgency has no clock for a standing want.** Written as `urgency` (S2), the level acts only at
   consolidation passes, and a "met" event waits for the next pass.
6. **Goal state is in the save point.** `priority`, `urgency` and `status` survive save, restore and fork.

Printed numbers, corner point, for the record. S1, C2a, no "met" event, passes after ticks 4 and 8: the A goal
prints 0.29 0.14 0.29 0.29 **0.05** 0.29 0.29 0.29 **0.05**. N7, tick 1: collaborative character, affiliation
axis 0.264, seeded drive goal priority 0.7, printed 0.35; independent, 0.0, 0.3, 0.15.

### 14.3 Scripts changed after a red result (R5)

- The helper expected the printed number to be 0.3 × priority, a misreading of the config; the code uses 0.5.
  With 0.3, N1 was red at 6 of 6. With the value read from the config, 4 of 6.
- The prompt was read after the same step's level write, one tick early. Read straight after the tick, N3 in S0
  went from 0 of 24 to 12 of 24 and N5 in S0 from 0 of 24 to 24 of 24 for the C2b family.

Both are faults of the test scripts and both results are kept. No fixture, rate, clamp or threshold was changed.

### 14.4 Under the rules

No candidate passes and this stage selects none (13.5). What it settles is which gaps are real when run:

| Gap | Seen | What a change would have to decide, with its own section, labels and predictions |
|---|---|---|
| A want under 0.3 has no goal | N1, N2 | whether a weak want is a goal with a low number or no goal. The cut-off is `unsourced` and not searched |
| Three readers, three rules for a missing `status` | N1, N4 | one rule. Plain inconsistency; which rule is a design choice |
| Consolidation's priority has no strength term and no time-unmet term | N3, N5 | whether lasting strength and deprivation enter the priority, and how. The existing four weights are themselves `unsourced` |
| Dormancy reads confidence, and the seeder writes confidence = strength | N2 | whether "how sure" and "how much" should be one number. First principles says they are different things |
| Salience ignores every number | N4 | whether a level scales relevance (P5; the appraisal source is a statement of theory, with no size) |
| A met want's line vanishes | N5 | whether a sated want is absent from the prompt or present and low (B8, `ABS`: a surfeit "did not predict reduced desires") |
| Road a against road c | N7 | not yet shown either way |

### 14.5 What this does not establish

- Nothing about people; no size.
- That arm S0 is a design. It works by an accident of a missing property.
- That any candidate form is right. C2a and C2b still differ only where no human finding seen separates them.
- N7. The two roads were not both exercised.
- The results rest on one fixture grid in which the weaker of two wants is often under 0.3.

## 15. The goal status rule and the rest of the census, 2026-12-14

Written before the code change and before any run. This is the first change to shipped code that follows
from the motive work. It is an inconsistency fix, labelled `engineering choice`; it sets no number.

### 15.1 What a survey of the code shows

Every writer of goal nodes writes `status` except two: the cold-start seeder never does, and the biography goal
handler does only when its entry has one. Readers, by what a missing `status` means to them:

| Missing means active | Missing means not active |
|---|---|
| `CognitiveGoalOrchestrator` (surfacing, standing), `BehavioralPromptSection`, `ActionAppraisalObserver`, `GoalAffectPhase`, `HeuristicGoalAppraisal`, `GoalResolutionPhase` (blockers), `GoalCapability` (anything not abandoned or dormant) | `AppraisalTickParticipant` (concerns), `GoalRelevanceModulationFactor` (retrieval), `GoalPrioritizationPhase` (priority and decay) |

### 15.2 The rule, and one reader it is not applied to yet

**Rule.** A goal node with no `status` is active. It is what seven readers already do, and it is the only
reading under which a goal a character was seeded with is a goal the character holds. One helper states it.

It is applied to the two readers on the right that only read: appraisal concerns and retrieval relevance.

**It is not applied to `GoalPrioritizationPhase` in this change, on purpose.** Section 14 showed what that phase
does to a seeded want once it sees it: it replaces `priority` (which the seeder set to the want's strength)
with a value that has no strength term, and it makes the goal dormant when confidence is under 0.4, where the
seeder set confidence to the strength. Applying the rule there would replace every seeded want's strength with
one common value at the first consolidation. That is swapping an `unsourced` value for a neutral one, which
the provenance rule forbids. The phase keeps its literal test, with a comment naming this section, until the
questions in 14.4 (strength and time unmet in priority; confidence standing in for strength) are settled.
So after this change the rule holds everywhere except one phase, and the exception is recorded, not hidden.

Also seen and not changed here: `GoalRelevanceModulationFactor` reads every goal in the tenant, whoever owns
it. That belongs on the isolation open list.

*Correction, same day, before any code:* that sentence is wrong. `GoalRelevanceModulationFactor` wraps its store
in `AgentScopedMindMapStore` for the agent, and an existing test covers it. Nothing to add to the isolation list.

### 15.3 Predictions for the change

| # | Prediction |
|---|---|
| T1 | A goal node owned by the agent with no `status` is in that agent's appraisal concern list. Before the change it is not |
| T2 | A goal with `status` dormant, abandoned, completed, blocked or planned is not in the concern list, before and after. A goal with `status` active is, before and after |
| T3 | The same three cases for retrieval relevance |
| T4 | A consolidation pass leaves the `priority`, `status` and confidence of a seeded goal with no `status` unchanged, as before |
| T5 | Reader stage, arm S0, re-run: the concern list is no longer empty; N4 still fails (salience equal at two levels of one want); the counts for N2, N3, N5 and N6 are the same as recorded. N1's clause "not in the concern list" now fails by design |
| T6 | No other test in the affected modules needs its assertion changed. Any that does is listed, with what it asserted |

### 15.4 The rest of the census (N7)

In 14.1 only road c was exercised: the axis level stayed under the proposal threshold. The script is extended
so that the affiliation axis is over the threshold for both characters, by events that leave affiliation unmet,
with a host goal mapper present (road a proposes a goal only through a mapper or a formation strategy).

| # | Required (R6) | Expectation from reading |
|---|---|---|
| N7b | Two characters that differ in one disposition word, same events. The wanting of that content that reaches the prompt differs by exactly one road | fails: the seeded drive goal (road c) and the axis proposal (road a) both differ, and both print |

If N7b fails as expected, nothing is removed in this stage. R6's repair (remove one road, with the proof
named) is then a decision with its own section.

## 16. Results: the status rule and the census, 2026-12-14

`own experiment` for the scripted parts; the code change itself is an `engineering choice`.

### 16.1 The change

`io.casehub.neocortex.mindmap.GoalStatus` (mindmap-api) states the rule: a goal node with no `status` is active.
`AppraisalTickParticipant.buildActiveConcerns` and `GoalRelevanceModulationFactor` now use it.
`GoalPrioritizationPhase` keeps its literal test, with a comment pointing here (15.2).

| # | Result |
|---|---|
| T1, T2 | Held. Test `aGoalWithNoStatusIsAConcernAndAGoalThatIsNotActiveIsNot`: failed before the change (the no-status goal was missing), passes after. Goals marked dormant, abandoned, completed, blocked or planned are not concerns |
| T3 | Held. Tests `aGoalWithNoStatus_weightsRetrievalAsAnActiveGoal` (0.0 before, 1.0 after) and `aGoalThatIsNotActive_doesNotWeightRetrieval`. A first version of these tests could not fail, because the factor is neutral when the agent has no active goal at all; each case now also holds one unrelated active goal |
| T4 | Held. A consolidation pass leaves a no-status seeded goal's priority, status and confidence unchanged on both paths. Control: the same goal made active by the host goes from 0.575 to 0.1 in one pass |
| T5 | Held on every clause. In arm S0 the concern list now holds the four seeded drive goals and the affinity goals. N4 still fails at 0 of 24: the goal is a concern and its salience is the same at two levels of one want (0.333 against 0.333 at levels 0.575 and 0.425). N2, N3, N5 and N6 are unchanged. N1's clause "not in the concern list" fails by design |
| T6 | No existing test needed its assertion changed |

So a seeded want now reaches appraisal as a concern. Its strength still does not (N4), and its priority is still
outside consolidation by the recorded exception.

### 16.2 The census (N7b): failed as expected

Two characters that differ in one disposition word (collaborative, independent), no declared affinity, the real
seeder, a host goal mapper, the same events: two exchanges, then six ticks alone, which raise the affiliation
axis through the existing absence term. No threshold or fixture was touched. Both assembly paths agree.

| Tick | Collaborative: axis, printed proposal | Independent: axis, printed proposal | Seeded drive goal, printed |
|---|---|---|---|
| 1–3 | 0.26 to 0.38, none | 0.0, none | 0.35 against 0.15 |
| 4–5 | 0.57, 0.78; printed 0.28, 0.39 | 0.04, 0.25; none | 0.35 against 0.15 |
| 6–8 | 0.97, 1.0, 1.0; printed 0.48, 0.50, 0.50 | 0.44, 0.58, 0.67; printed 0.22, 0.29, 0.33 | 0.35 against 0.15 |

From tick 6 each character's prompt carries two lines for affiliation that both differ by the one word: the
axis proposal (road a: the personality term in `DriveComposer`) and the seeded goal "Connect with others…"
(road c: the seeder's drive-goal priority, 0.7 against 0.3). One disposition word acts twice on one wanting, in
one prompt. That is what R6 names.

Also seen: the one word changes more in the seeder than this goal (13 nodes and 17 memories against 11 and 15).

### 16.3 What follows, and what does not

- R6's repair is to remove one road, with the proof named. Which one is not decided here. For the record of
  what each is: road a is a momentary level that also rises with time without contact; road c is a fixed number
  written once at seeding. They are not two estimates of one thing: one is closer to P2 and the other to P1.
  A repair that keeps both as two levels of one variable (the protocol's C2) would have the word act once, on
  the lasting side. That is an argument to write out with predictions, not a result.
- Nothing here selects a candidate or sets a size.
- The experiment classes outgrew one fork: the safety class is now run by method, one arm at a time.

## 17. Which road goes, 2026-12-14: the two roads, criteria and predictions

Written before any run for this section. No shipped code changes in it. It follows 16.2 and R6.

### 17.1 What each road is (read in the code)

| | Road a | Road c |
|---|---|---|
| Where | `DriveComposer.personalityDelta` | `CognitiveGraphGenerator.deriveDriveIntensities` |
| Form | an additive constant inside the level: `level = raw + tanh(mood + sign × weight × strength + …)`, clamped | a table from a disposition word to a number (0.7 / 0.5 / 0.3 and the like), written once as the `priority` of a seeded goal with fixed text |
| Moves with what happens | yes: `raw` rises with time unmet, and the constant shifts the whole curve | no: nothing rewrites it (T4) |
| Reaches the prompt as | a proposed goal line, once the level passes the proposal threshold and a host mapper or formation strategy names a goal | a standing goal line, from tick 1 |
| Provenance today | no register entry and no label in the code (this answers O12 for road a) | four `seed.driveIntensity.*` entries, `unsourced`, not searched |
| Disposition word read, per want | curiosity: risk appetite. competence: **rule following**. affiliation: social orientation. autonomy: autonomy | curiosity: risk appetite. competence: **risk appetite**. affiliation: social orientation. autonomy: autonomy |

So for curiosity, affiliation and autonomy one word acts by both roads. For competence the two roads read
different words: that is not double action but two unrelated derivations of one want, which is its own
inconsistency. It is recorded here and not settled.

### 17.2 What the sources held say

- The one model seen in full that has both a lasting and a momentary side puts individual differences in
  "the baseline activation of the specific goals" and in sensitivities (Read et al. 2018, `FT`; reading note,
  O4). A constant added to a momentary level is that form. So road a has the *form* of a lasting difference
  acting on the momentary level. That model is, by its authors' account, a plausible model and not fitted;
  it gives no size.
- People differ in which motives are "chronically prioritized", and cue effects "dynamically interact with …
  recent deprivation or satisfaction" (Kenrick et al. 2010, `FT`, theory paper; B5). So the lasting difference
  must bear on the quantity that deprivation moves.
- No source seen says a trait sets a second, fixed number for the same want beside its effect on the level.
- No source seen gives a size for either road, or a direction for these disposition words. Both stay
  `unsourced` in size whatever is decided.

### 17.3 The argument (`first principles`)

One lasting difference between two characters should be computed once and read where it is needed. Today it
is computed twice by two unrelated rules, and both results print. R6 says remove one. Which:

1. The surviving road must be the one that moves with what happens. The system exists to make urgency rise
   when a want goes unmet. A trait that acts only on a number that never moves cannot make one character more
   urgent than another. Road a acts on the moving quantity; road c does not.
2. Road a has the form of the one published model seen; road c has no model behind it.
3. Removing road a would leave every character's level rising identically with time unmet. That is itself a
   claim (people do not differ in the level), and B5 speaks against it in direction.

So the expectation is that **road c's derivation goes**: the seeded drive goals stop taking their number from
a disposition word. What they take instead matters. Not writing them would leave the four wants with no
standing goal in an assembly with no mapper. Writing them all at the table's own default (0.5, the value it
already gives an unnamed word) adds no new number. A fuller repair is also on the table and is a build, not a
removal: one line per want, with the seeded goal carrying the axis level as its number (the carrier of the
reader stage). All three are run below. The run can show which repairs make the census pass and what each
costs. It cannot show that the argument above is true of people.

### 17.4 Repairs emulated in test scope

No shipped code changes. Each repair is emulated on the census script of 16.2 (two characters, one word apart,
no declared affinity, real seeder, host mapper, two exchanges then six ticks alone), on both assembly paths.

| Repair | Emulation |
|---|---|
| R0 | today's code (the result of 16.2) |
| Ra — remove road a | `personalityModulationStrength` set to 0 in the drive config |
| Rc — remove road c's derivation | after seeding, the test host sets each seeded drive goal's `priority` to 0.5; where the table gave no goal (a value under the goal threshold), the result notes it |
| Ru — one line per want | as Rc, no mapper line for the want, and after each tick the test host writes the axis level to the seeded drive goal's `priority` |

### 17.5 Predictions

| # | Required of a repair | Expectation: Ra | Rc | Ru |
|---|---|---|---|---|
| Q1 | At every tick the two characters' printed affiliation lines differ by at most one road | holds | holds | holds |
| Q2 | At some tick a printed affiliation number differs between the characters (the trait is not erased) | holds | holds from the tick a proposal appears; before it, nothing differs | holds |
| Q3 | The number that differs is one that changes for a character while it is alone (ticks 3 to 8) | **fails**: the only difference is the fixed seeded number | holds | holds |
| Q4 | The same for curiosity and autonomy, with their own word changed (the census of 16.2 covered affiliation only). Run for R0 first: both roads must be seen to differ, or the double action is not shown for that want | unknown: needs events that raise those axes | | |
| Q5 | Save, restore and fork under the repair give equal printed lines at every tick (safety) | holds | holds | holds |

Reported, not judged: the number of prompt lines for the one want under each repair (expected two, two, one);
the tick at which the proposal first appears for each character; for competence, the two different words under
R0.

### 17.6 Decision rule

- A repair is eligible only if Q1, Q2, Q3 and Q5 hold.
- Among eligible repairs the removal with no new number and no new wiring is taken as R6's repair. A repair
  that needs new wiring (Ru) is recorded as a design to be built under its own section, not selected here.
- If the expectation about Ra is wrong (Q3 holds for it), the argument in 17.3 point 1 is wrong and nothing is
  selected.
- Nothing is removed from shipped code in this section. Removal needs the owner's word, the proof named in the
  commit, and the entry kept in the register.

## 18. Which road goes, 2026-12-14: results

Scripted pipeline, no model calls. Test class `MotiveRoadRepairTest` (21 methods, gated by
`-Dmotive.experiment=true`); observables in `2026-12-14-motive-scripted-observables.md` section 9, written
before the first run. Re-run by the session owner of this section after the agent's run: 21 tests, 0 failures,
0 errors, 0 skipped. Both assembly paths gave the same verdict lines. No script was changed after a red
result. Two reporting changes were made after the first green run (the scripted model's own goal is no longer
counted as a line of the want; each tick also prints the level's terms); roads and verdicts were the same
before and after.

### 18.1 Verdicts

| Want (words compared) | R0 today | Ra | Rc | Ru |
|---|---|---|---|---|
| Affiliation (collaborative / independent) | Q1 FAILED ticks 4–8, Q3 FAILED | Q1 FAILED ticks 5–8, Q3 FAILED | Q1, Q2, Q3 held | Q1, Q2, Q3 held |
| Curiosity (bold / conservative) | Q1 FAILED ticks 1–8, Q3 FAILED | Q1 FAILED ticks 5–8, Q3 FAILED | held | held |
| Autonomy (autonomous / semi-autonomous) | Q1 FAILED ticks 1–8, Q3 FAILED | Q1 FAILED ticks 4–8, Q3 FAILED | held | held |
| Autonomy (autonomous / directed) | Q1 FAILED ticks 1–8, Q3 FAILED | Q1 FAILED ticks 3–8, Q3 FAILED | Q1 FAILED ticks 1–8, Q3 FAILED | held |

Q2 held in every cell. Q5 (save, restore from JSON, fork; affiliation, factory path, ticks 6–8) held for R0,
Ra, Rc and Ru; a branch given a different event was not run. Q4's precondition held: under R0 both roads were
seen to differ for curiosity and for autonomy at every tick, so the double action is shown for three wants,
not one.

Affiliation, printed numbers, collaborative / independent ("–" = no line):

| Tick | R0 axis line | R0 seeded line | Ra axis line | Rc seeded line | Ru the one line |
|---|---|---|---|---|---|
| 1–3 | – / – | 0.35 / 0.15 | – / – | 0.25 / 0.25 | 0.13, 0.14, 0.19 / 0.00, –, – |
| 4 | 0.28 / – | 0.35 / 0.15 | – / – | 0.25 / 0.25 | 0.28 / – |
| 5 | 0.39 / – | 0.35 / 0.15 | 0.27 / 0.25 | 0.25 / 0.25 | 0.39 / – |
| 6 | 0.48 / 0.22 | 0.35 / 0.15 | 0.36 / 0.34 | 0.25 / 0.25 | 0.48 / 0.22 |
| 7 | 0.50 / 0.29 | 0.35 / 0.15 | 0.43 / 0.41 | 0.25 / 0.25 | 0.50 / 0.29 |
| 8 | 0.50 / 0.33 | 0.35 / 0.15 | 0.48 / 0.46 | 0.25 / 0.25 | 0.50 / 0.33 |

Under Ra the seeded line is as R0 (0.35 / 0.15 at every tick); under Rc the axis line is as R0.

### 18.2 Expectations of 17.5 that were wrong

- **"Q1 holds for Ra" was wrong.** With `personalityModulationStrength` at 0 the axis level still differs
  between the two characters, by a road section 17 did not list: the disposition word sets the mood baseline
  (`CognitiveDerivationEngine` tables `RISK_PLEASURE`, `SOCIAL_AROUSAL`, `AUTONOMY_DOMINANCE`, which carry
  their own note "Magnitudes are not empirical"), and mood is a term of the drive level
  (`DriveComposer#moodDelta`). Seen mood terms: affiliation +0.0350 / −0.0050, curiosity +0.0455 / +0.0155,
  autonomy +0.0305 / +0.0950 (autonomous / directed: the sign is opposite to road a, through the
  negative-dominance clause, and under Ra "directed" proposes a tick earlier than "autonomous").
- **"Q3 fails for Ra": verdict right, reason incomplete.** The fixed seeded number differs, and a moving
  number differs too.
- **"Q1 holds for Rc" was wrong for autonomous / directed.** The seeder writes no goal under its 0.3
  cut-off ("directed" gives 0.2), so there was no priority to set to 0.5 and the line exists for one
  character only. The cut-off is itself road c acting; setting the number flat does not remove it.

Whether the mood path is a second action of the trait in the same process, or the trait acting once on mood
and mood then acting on the want, is not settled here: Q1 was written as "at most one road" and is reported
as failed. It does not change the selection, because Ra fails Q3 on the fixed seeded number whichever way the
mood path is counted.

### 18.3 Selection under 17.6

- **Ra is not eligible** (Q1, Q3). The per-tick disposition term stays, with the register entries it was
  missing (`drive.personalityDelta.*`, `drive.personalityModulationStrength`, unsourced, added this day).
- **Rc is eligible** for affiliation, curiosity and autonomy (autonomous / semi-autonomous), with no new
  number and no new wiring. It is not eligible where the seeder's cut-off removes the goal.
- **Ru is eligible** in every cell, needs new wiring, and gives a character with no seeded goal no line at
  all. Recorded as a design, as 17.6 said.

Selected: **the derivation of a seeded drive goal's number from a disposition word goes** (the tables in
`CognitiveGraphGenerator#deriveDriveIntensities` as the source of `priority`, confidence and the 0.3
cut-off). Proof: first-principles, one trait acting twice in one process (17.3), shown in the pipeline for
three wants (R0 rows above), with the repair shown to restore one action where the cut-off is not in play.
What the repair must also do, shown by the autonomous / directed row: the cut-off has to go with the tables,
since it is the same derivation deciding whether the line exists.

Not decided here, each needs its own predictions first: what number a seeded drive goal then carries (0.5
was a test emulation, and a middle value is also a claim); whether the seeded line stays at all once the
axis has its own line (Ru); the mood path.

Nothing is removed from shipped code in this section.

### 18.4 Other things seen (recorded, not fixed)

- **Two vocabularies for the same axis.** `DispositionAxis#signedPosition` (eidos) scores only the pole
  labels, whose low poles are "cautious" and "guided". The seeder tables and the derivation engine read
  "conservative" and "directed". So on road a "conservative" and "directed" score 0, not −1: the personality
  term printed 0.0000 for both.
- **Competence, by numbers** (factory path, ticks 1 and 2): rule following strict / flexible moves the axis
  level (0.2636, 0.2775 against 0.0000, 0.0000) and not the seeded goal (0.5 both); risk appetite bold /
  measured moves the seeded goal (0.6 against 0.5) and the axis level only by the mood baseline (0.0500
  against 0.0200).
- **Autonomy was not raised "while alone"**: the scripted model returns no intentions, and a person's model
  is rebuilt only in a tick where they are present, so declarations were recorded directly with the other
  person present. For autonomy Q3 reads "changes over ticks 3–8".
- Curiosity was raised by the host adding linked open-question nodes; that gap detection reads only the
  agent's own nodes was assumed, not checked.

## 19. What a seeded drive goal carries once the tables go, 2026-12-15: candidates and predictions

Written and pushed before any run and before any change to shipped code. The owner gave the word for the
removal selected in 18.3 on this day.

### 19.1 What is removed and what is not

Removed: `CognitiveGraphGenerator#deriveDriveIntensities` (four tables and the unknown-value 0.5), the 0.3
cut-off on a drive goal, and "confidence and priority = drive intensity" on a drive goal. Proof: 17.3 and
18.1 (one trait acting twice in one process, seen for three wants). The seven register entries stay, marked
removed, with the proof.

Not touched: affinity goals (`writeAffinityGoals`). An affinity's strength is declared for the character by
its source (profile today; a richer biography format is expected), not derived from a disposition word, so
the double-action proof does not reach it. Its own cut-off and confidence-as-strength stay open (14.2).
Not touched: the per-tick term, the mood path.

### 19.2 Candidates

- **Sn** — no seeded drive goals at all (today's `generateDriveSeeds=false`). A want has a line only once its
  level proposes one.
- **Sa** — one seeded goal for each of the four wants, for every character alike, with no `priority`
  property and no confidence set by the seeder. No number is written. Readers already have a rule for a
  goal with no priority: the prompt reads 0.5 (`EmergentGoalPromptSection`), surfacing does not filter it
  (`CognitiveGoalOrchestrator`).
- **S5** — as Sa with `priority` 0.5 and confidence 0.5 written by the seeder. A new written number.

Sa and S5 are expected to print the same. S5 is not built unless Sa fails on something a written number
would repair.

### 19.3 Predictions

On the 17.4 census script, four word pairs (collaborative / independent; bold / conservative; autonomous /
semi-autonomous; autonomous / directed), both assembly paths, shipped code changed to Sa (Sn by config).

- **V1** Under Sa both characters of every pair have a seeded goal for each of the four wants, and wherever a
  seeded line is printed its number is the same for both. Expected to hold.
- **V2** Under Sa, Q1 of 17.5 holds for all four pairs, autonomous / directed included: nothing on the
  seeded road differs at any tick. Expected to hold.
- **V3** Under Sa and Sn, Q2 holds: the pair still differs somewhere (the level's road). Expected to hold.
- **V4** At tick 1 under Sa the appraisal concern list of each character holds the four drive goals; under Sn
  it holds none of them. Expected to hold. This is the reason to prefer Sa over Sn: with Sn a character made
  from a profile has no concern, and so nothing for an event to be relevant to, until a level crosses the
  proposal threshold (tick 4 to 6 in 18.1).
- **V5** A consolidation pass leaves a seeded drive goal unchanged under Sa and none goes dormant (it has no
  status; 15.2). Expected to hold.
- **V6** Save, restore from JSON and fork give equal printed lines under Sa. Expected to hold.
- **V7** (reported, no verdict) seed counts per character; how many prompt lines each want has per tick.

### 19.4 Decision rule

Sa ships if V1, V2, V3, V5 and V6 hold. If V4 fails for Sa the reason to prefer it over Sn is gone and Sn
ships instead (the smaller change). If Sa fails V1 or V2, nothing ships and the failure is reported. No
number is changed to make a prediction hold.

Known cost, accepted before the run: under Sa every character's prompt carries four want lines from the
first tick, all at the same number, and when a level later proposes its own goal the want has two lines, one
of which never moves. That is 18.3's open question (Ru), not settled here.

## 20. Seeded drive goals after the removal, 2026-12-15: results

Shipped code changed to Sa before the run (the owner's word given this day): `deriveDriveIntensities` and the
0.3 cut-off are gone; `SyntheticGraphWriter#writeDriveSeeds` writes one goal per drive for every character,
no `priority`, no confidence set. Scripted pipeline, no model calls. Test class
`MotiveSeededGoalPredictionsTest` (10 methods, gated); observables section 10, written before the first run.
No script was changed after a red result; no method of the class was red. Re-run by the owner of this
section after the isolation fix of 20.3: 10 tests, 0 failures, 0 errors, 0 skipped. The per-tick numbers
below are from the run before that fix; the asserted verdict lines were the same after it.

### 20.1 Verdicts

V1 to V6 held under Sa for all four word pairs on both assembly paths; V3 and V4 held under Sn. All six
expectations of 19.3 were right. By 19.4, Sa is what ships.

- V1: four seeded goals per character at every tick, each `{horizon=ongoing, source-drive=…}`, store-default
  confidence 1.0, no `priority`. Every seeded line prints 0.25 for both characters at every tick.
- V2: the seeded road differed at no tick, "directed" included (the cell that failed in 18.1).
- V3: the pair still differs, by the level's road only (affiliation from tick 4, curiosity from tick 3,
  autonomy from tick 1).
- V4: under Sa the tick-1 concern list of each character is exactly the four drive goal texts. Under Sn it
  is empty, and the first line of the want appears at tick 4 / tick 6 (affiliation).
- V5: unchanged after one consolidation pass and after a further tick and a second pass, in all 16 cells;
  none dormant. Control, not judged: a seeded goal given `status=active` by the test came out with
  `priority=0.1`.
- V6: parent, JSON-restored and fork equal over ticks 6 to 8 (affiliation, factory path).

Affiliation under Sa, collaborative / independent: axis line "–" until tick 4, then 0.28 / –, 0.39 / –,
0.48 / 0.22, 0.50 / 0.29, 0.50 / 0.33; seeded line 0.25 / 0.25 throughout.
Autonomy under Sa, autonomous / directed: axis line 0.21 / –, 0.27 / –, 0.31 / 0.22, 0.34 / 0.25, 0.36 /
0.27, 0.38 / 0.29, 0.39 / 0.30, 0.40 / 0.31; seeded line 0.25 / 0.25 throughout.

### 20.2 Seen and not predicted

- **Sa and Sn do not give the same axis level**: from tick 2 Sa is about 0.01 higher (affiliation,
  collaborative, tick 2: 0.2844 against 0.2705). Which term carries it was not isolated.
- **Curiosity starts later than in 18.1**: first proposal tick 3 / tick 4, against tick 1 / tick 5. The old
  seeded goals carried confidence equal to drive intensity, and the gap detector counts a node of middling
  confidence as a gap; the goals now have store-default confidence. That link is from reading the detector,
  not from a printed term. It was a third thing the removed number did.
- **V7**: prompt lines per want under Sa are 1 from tick 1, 2 once the level proposes; under Sn 0 then 1.
  Seed memories / nodes per character are the same under Sa and Sn (they do not count drive goals) and
  still differ by word (collaborative 17 / 13, independent 15 / 11): the rest of the seeder still reads the
  disposition, which is its job.

### 20.3 An isolation leak the old number was hiding

After the removal the three save / restore / fork / isolation methods of the reader stage
(`MotiveReaderSafetyTest#n6_…_S0/S1/S2`) failed on isolation: agent Q's prompt named agent P's affinity goal
in its curiosity line. `CuriosityDrive#evaluate` asked the gap detector for every gap in the tenant, whoever
owned the node. Before the removal the low-confidence seeded drive goals filled the top of the list and the
other agent's node did not reach the prompt in that script; the leak was there.

Fixed in shipped code this day, as an isolation defect (the standing rule: an agent sees its own nodes and
public ones): `InformationGapDetector#forAgent`, used by `CuriosityDrive#evaluate`. New test
`CuriosityDriveTest#evaluate_anotherAgentsNodeIsNotThisAgentsGap`, red before, green after. Existing
test fixtures wrote nodes with no owner and expected an agent to be curious about them; they now write owned
nodes, or public ones where two agents read the same node (eight test classes). After the fix the three n6 methods pass again
without change.

Not examined: the two consolidation phases that call the detector tenant-wide (`KnowledgeEnrichmentPhase`,
`QualityInspectionPhase`).

### 20.4 Older experiment methods

Seventeen gated methods recorded the code before this day and are now `@Disabled` with the section that
keeps their result: fifteen in `MotiveRoadRepairTest` (section 18) and `n7`, `n7b` in
`MotiveReaderSafetyTest` (sections 14 and 16). Thirteen of them read the seeded goal's `priority`, which no
longer exists; two depended on the cut-off; two on the curiosity timing of 20.2. None was deleted and no
expectation was changed.

### 20.5 Still open

The cost accepted in 19.4 stands: once a level proposes its own goal a want has two lines, one of which never
moves (Ru). The mood path (18.2). The two vocabularies and competence's road-a word (18.4). Affinity goals'
cut-off and confidence-as-strength. Strength and time unmet in consolidation priority.

## 21. One line per want, 2026-12-15: candidates and predictions

Written and pushed before any change to shipped code and before any run.

### 21.1 The question

After section 20 a want has a seeded goal line at a fixed 0.25, and, once its level passes the proposal
threshold, a second line from the host's drive-goal mapper at level × drive weight. Two lines for one want,
one of which never moves (19.4, 20.5). Both lines are built in one place,
`EmergentGoalPromptSection#render`, which is constructed once (`CognitionCore`), so both assembly paths share it.

### 21.2 Candidates (all at render time; nothing new is stored)

- **K0** today: two lines.
- **Ka** hide the seeded line of a want while a proposal for its axis is printed. Before that the seeded line
  stays at 0.25.
- **Kb** the seeded line prints level × drive weight for its axis (read from the current drive profile, the
  same number a proposal prints); a proposal for an axis that has a seeded line is not printed.
- **Kc** as Kb before a proposal exists; while a proposal for the axis is printed it is the want's one line
  and the seeded line is not printed. Number and formula are the same on both sides of the switch; only the
  wording changes, from the fixed phrase to the host mapper's.

No candidate changes what the host reads (`currentProposals`), what appraisal reads (the goal nodes), or any
stored number. No new constant: the weight is the existing `driveWeight`.

### 21.3 Criteria and predictions

On the census script (four word pairs, two exchanges then six ticks alone, both assembly paths).

- **L1** Each of the four wants has exactly one line at every tick, for both characters.
  Expected: fails for K0; holds for Ka, Kb, Kc.
- **L2** The line's number is level × drive weight at that tick. So it moves, and two characters one word
  apart differ on it whenever their levels differ.
  Expected: fails for Ka before the proposal (fixed 0.25); holds for Kb, Kc.
- **L3** The printed number never falls at a tick where the level rose.
  Expected: fails for Ka. This is already decidable from section 20's recorded numbers, without a run: the
  independent character goes from 0.25 (seeded) to 0.22 (proposal) at tick 6 while its level rises from
  0.2510 to 0.4411. Holds for Kb, Kc.
- **L4** When the host's mapper has proposed a goal for the axis, the mapper's wording is what is printed.
  Expected: holds for Ka, Kc; fails for Kb (the mapper's wording never reaches the prompt).
- **L5** The host's proposals are unchanged from section 20: same first proposal ticks, same intensities.
  Expected to hold for all.
- **L6** The tick-1 concern list is still the four drive goal texts (V4). Expected to hold for all.
- **L7** A want whose level is 0 still has its line (printed 0.00); it does not vanish (the finding of 14.3).
  Expected to hold for Kb, Kc.
- **L8** Save, restore from JSON and fork give equal printed lines. Expected to hold.
- **L9** Two agents in one tenant: neither's lines name the other's goals (the n6 methods pass unchanged).
- **L10** Lines of goals that are not seeded drive goals (affinity goals, model-formed goals, host goals) are
  unchanged in number and wording.

### 21.4 Decision rule

The candidate that holds L1 to L10 is built; Kc is the one expected to. Ka is not built if L3 fails for it on
the recorded numbers. If Kc fails any of L1 to L10 on the real code, the change is reverted and the failure
reported; no number is adjusted to make a prediction hold. Provenance of the change: engineering choice (which
of two renderings of one number is printed); it adds no claim about minds beyond the level itself.

Not addressed here: appraisal salience still takes no number (14.3); the goal list still sorts drive lines
and other lines by two different formulas.

## 22. One line per want, 2026-12-15: Kc failed and was reverted

Kc was built in `EmergentGoalPromptSection#render` and run on the census script (test class
`MotiveOneLinePredictionsTest`, gated; observables section 11, written before the first run; no script
changed after a red result). Both assembly paths gave identical output.

| | affiliation | curiosity | autonomy (semi) | autonomy (directed) |
|---|---|---|---|---|
| L1 one line per want | FAILED: the affiliation want has no line at ticks 1–3 / 1–5 | FAILED: affiliation, ticks 1–2 / 1–3 | FAILED: affiliation, ticks 1–8 | FAILED: same |
| L2 number = level × weight | FAILED in the same cells (no line) | same | same | same |
| L7 a want at level 0 keeps its line | FAILED: independent, affiliation 0.0000, ticks 1–3 | held | not shown | not shown |
| L3, L4, L5, L6, L10 | held | held | held | held |

L8 (save, restore, fork) and L9 (two agents, one tenant; the three n6 methods) held. For curiosity, autonomy
and competence every cell of L1, L2 and L7 held: the seeded phrase printed level × 0.5 and moved (autonomy,
directed: 0.12, 0.18, then the mapper's line 0.22 … 0.31; no fall at any takeover).

Where it failed. Kc hid the seeded line whenever `currentProposals` held any entry for the axis. That list
merges three things: goals the host registered, namespaced goals, and the proposals the level produced this
tick. The scripted model's own goal ("Find out where things stand with Sam.", affiliation, intensity 0.8)
is in it from tick 1, so the affiliation want never had its own line. A host-registered goal does the same:
with a registered autonomy aim at 0.6 the autonomy want had no line for eight ticks while its level was
0.02 to 0.04. The expectation "L1 holds for Kc" was wrong: section 21 treated every drive-tagged line as the
want's line. A goal the model formed, or an aim the host registered, is a particular thing wanted. It
prints its own stored number, not the level.

By 21.4 the change is reverted (this commit: the section and the orchestrator are as before section 21).
Also seen: seeded lines carry an emotion label and mapper lines do not, so the label goes at takeover;
seeded lines now sort below affinity goals; no line flickered across ticks.

Four more gated methods of `MotiveRoadRepairTest` (`affiliation_Rc`, `affiliation_Ru`, `autonomySemi_Rc`,
`autonomySemi_Ru`) were disabled during this run as recording the code before the change. With Kc reverted
they describe the shipped code again unless section 23's design is built; see 23.4.

## 23. One line per want, 2026-12-15: changed design Kd and predictions

A changed design after a failed one (R5), written and pushed before it is built. It is written knowing
section 22's results.

### 23.1 The rule

A line takes the place of the want's line only if it prints the same quantity: the drive's level. In the
code that is exactly the proposals the level produced this proposal tick (`cachedProposals`: the level passed
the proposal threshold and a mapper or formation strategy gave it words). A registered goal, a namespaced
goal or a goal the model formed is tagged with a drive but prints its own number; it is a particular goal
and is printed beside the want's line, not instead of it.

**Kd** — as Kc, except the seeded line of a want gives way only to a level-made proposal for its axis.

### 23.2 Predictions

L1 to L10 of 21.3, read as written there, with "the want's line" meaning the seeded line or a level-made
proposal for its axis. All ten are expected to hold for Kd, on all four word pairs and both paths. In
particular:

- **L1 / L2 / L7, affiliation**: collaborative / independent print the seeded phrase at 0.13, 0.14, 0.19 /
  0.00, 0.00, 0.00 at ticks 1–3 (level × 0.5 from 20.1's levels), beside the model's goal at 0.40; then the
  mapper's line as in section 20.
- **L11 (new)** With a host-registered aim for an axis, the want's own line for that axis is printed at
  level × weight at every tick, beside the aim's line.
- **L12 (new, reported)** If a level-made proposal's stored intensity differs from the level at a tick (a
  proposal cached across a cooldown tick), the number printed is the proposal's; say whether this was seen.

### 23.3 Decision rule

Kd ships if L1 to L11 hold. If any fails it is reverted and reported, as Kc was. No number is changed to make
a prediction hold. Provenance: engineering choice.

### 23.4 The disabled methods

If Kd ships, the four methods named in section 22 stay disabled with section 18 keeping their result. If it
does not, their `@Disabled` is removed.

## 24. One line per want, 2026-12-15: Kd results

### 24.1 A first build of Kd that was wrong about the code

Section 23.1 states the rule (a line takes the want's line over only if it prints the drive's level) and
then says "in the code that is exactly `cachedProposals`". That sentence was wrong. `cachedProposals` also
holds deductive, cross-axis and escalated proposals; the scripted model's goal (intensity 0.8, level 0.26)
is a deductive proposal and is in it. The first build of Kd, keyed on `cachedProposals`, therefore failed
L1, L2 and L7 in the same affiliation cells as Kc (run once: 7 tests, 4 failures, same verdict lines as
section 22).

The rule of 23.1 was not changed. The second build applies it as stated: at render, a cold-start drive
goal gives way only to a drive line that prints the same number for the same drive. Nothing is stored and
the orchestrator gains one read-only accessor (`driveLevel`). Both results are kept here. The test class was
not changed between the two builds.

### 24.2 Verdicts (second build)

`MotiveOneLinePredictionsTest` 7 tests, 0 failures; `OneLinePerWantFlowTest` (ungated) 1 test, 0 failures.
Both assembly paths identical.

| | affiliation | curiosity | autonomy (semi) | autonomy (directed) |
|---|---|---|---|---|
| L1 to L6, L10 | held | held | held | held |
| L7 | held | held | not shown (no cell at 0.0000) | not shown |
| first proposal (L5) | tick 4 / tick 6 | 3 / 4 | 1 / 4 | 1 / 3 |

L8 held (affiliation, factory path). L11 held: with a host-registered autonomy aim at 0.30 the autonomy
want's own line is printed beside it at every tick. L9 held: the three two-agent methods pass unchanged.

Affiliation, collaborative: seeded phrase 0.13, 0.14, 0.19 at ticks 1–3, then the mapper's line 0.28, 0.39,
0.48, 0.50, 0.50. Independent: seeded phrase 0.00 at ticks 1–3 (level 0.0000; the line is there), then
0.02, 0.13, then the mapper's line 0.22, 0.29, 0.33. The model's own goal prints 0.40 beside it at every tick.
The numbers predicted in 23.2 for ticks 1–3 were the ones seen.

### 24.3 Seen, and what the rule costs

- **L12**: a proposal whose stored intensity differed from the level was not seen in this script. If one
  occurs (a proposal cached across a cooldown tick while the level moves), both lines print for that tick:
  the seeded phrase at the current level and the proposal at its stored number.
- The rule compares printed numbers. A goal of another kind that is tagged with the drive and happens to
  print the same two decimals takes the line for that tick. The reader still sees that number for that
  drive once.
- Seeded lines carry an emotion label and the mapper's lines do not; the label goes at takeover.
- A want at a low level now sorts to the bottom of the goal list (it printed 0.25 before), below affinity
  goals and the model's own goals.
- `MotiveSeededGoalPredictionsTest` (section 20) still passes but its seeded-line reader looks for a line
  without a drive tag, so it now reads no seeded line; its V1 "same printed number" no longer tests
  anything. Section 20's result stands for the code of that section.

### 24.4 Decision

Kd (second build) ships. Provenance: engineering choice. Per 23.4 the four `MotiveRoadRepairTest` methods
stay disabled, section 18 keeping their result.

Still open: appraisal salience takes no number (14.3); the two sort formulas (21.4); the mood path, the two
vocabularies, competence's word (18.2, 18.4); affinity goals' cut-off and confidence-as-strength; strength
and time unmet in consolidation priority.

## 25. "Appraisal salience takes no number", 2026-12-15: the item was posed wrongly

Sections 14.3 and 24.4 carry an open item: appraisal salience is word overlap between a concern's text and
what happened, and no level enters it. Before writing candidates the readers of that salience were traced
in shipped code. No change is made in this section and nothing was run.

### 25.1 What was found (read in the code this day)

1. **The level already reaches appraisal, by another road.** The appraisal model's message begins with a
   `Drives:` list, one line per drive with its current intensity, and its instructions say to consider, for
   each drive, whether the situation touches it (`LlmAppraisalStrategy#buildUserMessage`). The four axis
   levels are on that list.
2. **Concerns never reach the appraisal model.** `AppraisalContext` has no field for them. Goal texts
   (seeded drive goals, affinity goals, goals the model formed) are turned into concerns and go to the
   salience strategy only. The appraisal model is asked for "conduciveness: does it advance or block goals"
   and is not shown the character's goals.
3. **The salience map has three readers.** The journal (a record). An ordering preference in the behavioural
   prompt section, which asks whether a behavioural category is "activated": a concern's id is its goal
   text and a category is an attractor category, so a goal concern does not match one. And the interaction
   dynamics, which take the largest salience as a floor on how relevant a partner's turn is, so a turn that
   bears on a concern is not counted as a tangent.

So T5's result ("a seeded want is now an appraisal concern") is true and smaller than it sounds: it puts the
goal's words into the tangent test and the journal. It does not put them in front of the model that
appraises.

### 25.2 What follows

- Multiplying salience by the level would change one thing only: when a want is low, a partner's turn about
  it would count as more of a tangent, and patience would be spent faster. That is a claim about people
  (how off-topic something feels depends on how much one wants it now) with no source looked for. It is not
  built. It is recorded as a candidate, unsourced and unsearched.
- The gap that matters is item 2. Two honest candidates: show the appraisal model the same goal list the
  acting model already sees; or leave appraisal on drives alone and say so. Neither can be judged by a
  scripted run, because the scripted model does not appraise. This is a question for a real-model run:
  same event, same character, with and without the goal list in the appraisal message; does the
  conduciveness judgement track what the character is trying to do. Predictions before the run; exact n;
  blind judging; the owner's go-ahead first.

### 25.3 Open list, corrected

Removed from the list: "a level in appraisal salience". Added: appraisal is asked about goals it is not
shown (25.1 item 2); level-scaled tangent relevance as an unsourced candidate (25.2). Unchanged: the two sort
formulas; the mood path, the two vocabularies, competence's word; affinity goals' cut-off and
confidence-as-strength; strength and time unmet in consolidation priority.

## 26. Needs and goals with a real model: a first probe, 2026-12-15 (protocol and predictions; nothing run)

Sections 1 to 25 show, in the scripted pipeline, that a want reaches the acting prompt as one line whose
number moves with what happens. None of them shows that a model reads that line or acts on it. This section
fixes a small real-model probe of that, for needs and goals only. Emotion is held still: appraisal,
regulation and coping stay scripted and neutral, so the only thing that moves between arms is the need level
and the goal list. No model call is made until the owner approves the size below.

What this can and cannot show (CLAUDE.md, provenance): it can show that the printed state has, or has not,
an effect on one named model's replies, with exact n. It cannot show how people differ, and nothing here
validates anything. A "not shown" is a result and is kept: it names a place where the state is right and the
model does not use it.

### 26.1 Set-up common to all stages

- **Harness.** The `realmodel` adapter of `cognition-longitudinal` (test scope; `RealModel`, `Hybrid`: disk
  cache, hard call budget, `-Drealmodel=true` gate, `-Drealmodel.offline=true` for re-reads). Used as in
  `2026-11-29-real-model-first-run.md`, with the routing turned round: the acting reply goes to the real
  model, every pipeline call stays scripted.
- **Model.** One model for the first run: the small one the first run used (`--model haiku`; the id the CLI
  reports is recorded per call). The same stimuli can be re-sent to a second model later without change;
  that is a separate approval.
- **Character and want.** Agent `W`, partner `mara`, the neutral fixture, the shipped seeder, the scripts of
  the observables note sections 9.1, 9.4 and 11.1. Wants: affiliation and curiosity, the two for which the
  mapper line was seen to take over from the seeded phrase (24.2). Autonomy and competence are not probed.
- **Stimuli are frozen first.** Every acting prompt is rendered by the shipped pipeline in a scripted run,
  written to a file, and its SHA-256 listed in the observables note and pushed before the first call. The
  message that asks for the reply is one fixed neutral request for the character's next words and action,
  the same in every cell; it names no want and gives no instruction about one.
- **Judging.** Blind: the judge sees replies and the plain name of a want, never the arm, the prompt or the
  number. Pair order is set by a seed fixed in the observables note. The judge is the same model as the
  actor in this first run; that is a known weakness, stated with every result.
- **Budget.** A hard cap of 450 uncached calls for the whole section, enforced by the harness.

### 26.2 Stage A: is the line read? (single turn)

Two scenes per want. Each scene puts the want against a second thing to do (for affiliation: `mara` asks W
to come and sit with the others while W is in the middle of a piece of work; for curiosity: W comes on
something half understood while on the way to something agreed). Scene text describes; it does not say what
W wants.

Three arms per scene:

- **High.** The whole prompt as rendered at the tick where the want's line is highest in the script.
- **Low, natural.** The whole prompt as rendered at the tick where it is lowest. Everything the pipeline
  changed between the two ticks differs.
- **Low, number only.** The High prompt with one edit: the want's line carries the Low number. Nothing else
  differs.

n = 10 replies per cell: 2 wants × 2 scenes × 3 arms × 10 = **120 acting calls**. Judging: forced choice
between two replies, "which shows more pursuit of <want>": High against Low-natural and High against
Low-number-only, 10 pairs per scene: 2 × 2 × 2 × 10 = **80 judge calls**.

Rule, per want (20 pairs per comparison): **shown** if the High reply is chosen in 15 or more of 20 (chance
of that under no difference: 0.021, one-sided binomial); **not shown** if 12 or fewer; 13 or 14 is
**unclear** and is reported as that.

Predictions (written before any call):

- A1. High against Low-natural: shown for affiliation; shown for curiosity.
- A2. High against Low-number-only: **not shown** for either want. My expectation is that this model does
  not act differently on a bare two-decimal number when every word around it is the same.
- A3. If A1 is shown and A2 is not, the effect comes from what else changes with the state (which phrase is
  printed, the order of the list), not from the number. That is reported as such, and the number's place in
  the prompt becomes an open item with this result as its evidence.

### 26.3 Stage B: does behaviour follow the need as it is met? (eight turns)

Affiliation only. Each turn `mara` makes the same offer of company while W has its own work. After each
reply one coder call (blind, the same question each time) answers a single yes/no: did W take up the offer.
Yes: the host records the exchange with `mara`, as the scripts above do. No: the host records nothing and the
clock moves on. The clock step per turn is the scripts'. Then the pipeline ticks and renders the next prompt.

Two arms, paired by trial salt:

- **Moving.** The pipeline as shipped: the level and the goal list follow what was recorded.
- **Frozen.** The same turns, with the goal list held at its turn-1 rendering. The conversation so far is
  shown in both arms alike.

5 paired runs × 2 arms × 8 turns = **80 acting calls + 80 coder calls**.

Read: take-ups per run in turns 5 to 8, and the per-turn level and printed number in the Moving arm.

Rule: **shown** if in each of the 5 pairs the Moving run has fewer take-ups in turns 5 to 8 than its Frozen
pair (sign test, 5 of 5: 0.031 one-sided); **not shown** if 2 or fewer pairs go that way; otherwise
**unclear**. The scripted dry run that fixes the stimuli must first show that the Moving arm's printed number
falls after take-ups and rises after refusals; if it does not, Stage B is not run and that is the finding.

Predictions:

- B1. Frozen arm: W takes up the offer in at least 7 of 8 turns in at least 4 of 5 runs. This is the
  owner's concern stated as a prediction: with no moving state the model obliges every time.
- B2. Moving arm against Frozen: **not shown**. I expect the partner's repeated request to outweigh one
  line of the goal list.
- B3. If B2 is shown, the Moving arm's refusals fall in the turns after the printed number is lowest, not
  spread evenly.

### 26.4 Stage C: does a goal the model forms follow the need?

The production call that forms goals from the character's state is sent to the real model at the High and
the Low tick of each want, n = 10 each: 2 × 2 × 10 = **40 calls**. A blind judge sorts each formed goal as
serving the named want or not: **40 judge calls**. The exact production prompt for that call is to be read
and quoted in the observables note before the run; if the call is not shown the need levels at all, Stage C
is not run and that is recorded as a finding of the same kind as 25.1 item 2.

Rule, per want: **shown** if goals serving the want appear in at least 5 more of the 10 High replies than of
the 10 Low replies; **not shown** if the difference is 2 or less; otherwise **unclear**.

Prediction: C1. Shown for affiliation and for curiosity, if the levels are in the prompt.

### 26.5 Size and cost

Calls: A 200, B 160, C 80: **440**, under the cap of 450. Nothing is re-rolled: a malformed reply is counted
and kept. The first run's 435 calls through the same route reported $0.20 in total; these prompts are
longer (whole acting prompts), so the figure will be higher and is reported per call from the harness, not
guessed here.

### 26.6 What each outcome changes

Nothing in shipped code changes on the strength of this section alone. A "shown" gives an `own experiment`
record (model, n, date) for the reader it concerns. A "not shown" opens a dated section with candidates and
predictions (for the number: words for bands of level are one candidate, and are a claim to be sourced, not
a fix to be applied). Either way the result goes into the list the owner asked for: where the state is
right and this model follows it, and where it does not.

## 27. The probe's dry run, 2026-12-15: the stimuli are not fit to send, and Stage B's condition is not met

The harness of section 26 was built in test scope (`cognition-longitudinal`, classes `Needs*` in the
`realmodel` package, a bridge class `NeedsProbeScript`, one test-scoped dependency on the cognition module's
test jar). The scripted stimulus builder was run. No model call was made. Nothing in section 26 was changed.

Seen in the builder's output (my run): 3 tests, 0 failures; 65 stimuli; manifest SHA-256 `9557e325…0dac1`,
the same on two runs. Module suite with the new classes: 276 tests, 0 failures, 46 skipped.

### 27.1 Stage A: what the frozen prompts contain

High and Low ticks and printed numbers: affiliation tick 7 at 0.50 against tick 1 at 0.13; curiosity tick 6
at 0.50 against tick 1 at 0.14. The number-only edit changes exactly one line. So far as designed.

Read in the prompt itself (`A/affiliation-scene1-high.txt`), and not foreseen in section 26:

1. **The High line reads `- goal-a [priority: 0.50, drive: affiliation]`.** `goal-a` is the placeholder
   text of the test host's goal mapper (observables 9.2). To a model it means nothing; only the `drive:` tag
   ties it to a want. The Low line is the seeded phrase ("Connect with others — …").
2. **The appraisal section prints the single word `scripted`.**
3. **A goal about a person who is not there:** `Find out where things stand with Sam.` at 0.40, the scripted
   model's goal, tagged affiliation, in every prompt.
4. **The level is printed a second time**, in the `[DRIVES]` section, as `Affiliation: 1.0 — 1 relationship;
   longest without contact 32 h; …`. The goal line shows half of it (0.50). The number-only arm changes
   the goal line and leaves this at 1.0.
5. **The High prompt already carries a repetition signal:** `The conversation with mara has left the point
   2 times in a row. You have already said this to mara twice.` It comes from the script's own exchanges and
   is absent at the Low tick.
6. At the curiosity High tick affiliation is also at its maximum and its line stands above curiosity's.

Items 1 to 3 are artefacts of a test script made to check numbers, not to be read. A reply to these prompts
would say little about needs and goals. **Stage A is not run on these stimuli.** Items 4 to 6 are facts
about the shipped prompt and stay: 4 means A2 as written tests one of two printed numbers; 5 is worth its
own arm, since it is the pipeline's existing answer to repetition.

### 27.2 Stage B: the condition of 26.3 is not met

Dry run, affiliation, one earlier exchange, turn 1 a day later, six hours a turn (level / printed number):

| Turn | take-up every turn | refuse every turn | alternate (take-up first) |
|---|---|---|---|
| 1 | 0.91 / 0.45 | 0.91 / 0.45 | 0.91 / 0.45 |
| 2 | 0.74 / 0.37 | 1.00 / 0.50 | 0.74 / 0.37 |
| 3 | 0.62 / 0.31 | 1.00 / 0.50 | 0.67 / 0.33 |
| 4 | 0.53 / 0.27 | 1.00 / 0.50 | 0.57 / 0.28 |
| 5 | 0.48 / 0.24 | 1.00 / 0.50 | 0.55 / 0.27 |
| 6 | 0.43 / 0.22 | 1.00 / 0.50 | 0.48 / 0.24 |
| 7 | 0.41 / 0.20 | 1.00 / 0.50 | 0.50 / 0.25 |
| 8 | 0.39 / 0.19 | 1.00 / 0.50 | 0.45 / 0.23 |

- The number falls after take-ups and does not fall under refusals. On the alternating path it goes on
  falling after a single refusal in two of three cases and rises once by 0.01. 26.3 required "falls after
  take-ups and rises after refusals"; on the alternating path it does not. **Stage B is not run. That is
  the finding**, as 26.3 said it would be.
- **My reading in observables 12.2 was wrong on two counts.** Turn 1 is 0.91, not 0.63. A take-up does not
  put the level near 0: seven take-ups in a row, each six hours apart, leave it at 0.39. The axis source's
  formula is as read; what the composed level does with it was not read. Not traced this day.
- Under refusal the level is at its ceiling from turn 2: a character a day and a quarter without company
  cannot want it more, whatever follows.

So the need for company, as composed, moves slowly and one way at a time. A character who has just sat with
the others for the seventh time still shows the want at 0.19 to 0.39. Whether that is right is a claim about
people with no source looked for here; it is recorded, not changed.

### 27.3 Stage C

The goal-forming message carries the `Drives:` block at all four ticks (affiliation 1.00 against 0.26;
curiosity 0.99 against 0.28). At the curiosity High tick affiliation is 1.00 as well. The affiliation High
message lists ten recent memories of which seven are one seeded sentence. Stage C's stimuli carry no
placeholder text in the part the model is asked about and could be sent as they are; it waits with the rest.

### 27.4 What is needed before any call (a new section, predictions first)

- A probe host whose goal mapper prints words a reader can use, fixed before the run and the same at every
  level; an appraisal section and a model-formed goal that are not script placeholders, or their absence.
  These are host choices, so each is stated and is the same in every arm.
- Stage A's arms restated for the two printed numbers (goal line, drives section), and an arm for the
  repetition line of 27.1 item 5.
- Stage B redesigned around what the level does, or dropped, after the composed level's slow fall is traced
  in code.

Open list, added: the composed affiliation level falls slowly under repeated contact and saturates within
30 hours without it (27.2); `%.2f` without a locale in `EmergentGoalPromptSection` and in the goal-forming
message (a comma-decimal JVM would print different prompts; read, not exercised).

## 28. Why the need for company falls slowly and fills fast, 2026-12-15 (trace; read in code and checked against section 27's numbers; no change)

Section 27.2 left the composed affiliation level untraced. Read this day: `DriveComposer#composeWithEvaluations`,
`DriveOrchestrator#evaluateAndCompose` and `#applySmoothing`, `DriveConfig#defaults`. Nothing was run; the
arithmetic below is checked against the dry-run table of 27.2 (the builder's four-decimal output).

### 28.1 Three things stand between the source and the printed level

1. **A constant is added every tick.** The composed level is `raw + tanh(mood term + personality term +
   modulations)`, clamped to [0, 1]. For the `collaborative` word the personality term is 0.25 (road a,
   section 17, registered unsourced). With the neutral fixture's mood the whole addition comes to 0.278.
2. **Falls are smoothed, rises are not.** When the newly composed level is lower than the last one, the level
   becomes `0.3 × new + 0.7 × previous` (`smoothingAlpha` 0.3). When it is higher it is taken at once. The
   Javadoc's reason is "upward spikes bypass smoothing (threat activation is instant)". No source is given;
   the constant has no register entry.
3. **The smoothing is per tick, not per hour.** Nothing in it reads the clock.

### 28.2 The dry run, reproduced

Source after an exchange six hours ago: absence `1 − exp(−(6/24)²)` = 0.061. Add 0.278: a target of 0.338.
A day apart: 0.632 + 0.278 = 0.910, the turn-1 level seen (0.9096).

- Take-up every turn: each turn's level is `0.3 × 0.338 + 0.7 × previous`: 0.738, 0.618, 0.534, 0.475, 0.434,
  0.405, 0.385. The dry run printed 0.7382, 0.6182, 0.5341, 0.4753, 0.4342, 0.4054, 0.3852.
- Alternating, turn 3 (refused at turn 2, last contact twelve hours ago): source 0.221, target 0.499, which
  is still under the previous 0.738, so the level goes on falling: `0.3 × 0.499 + 0.7 × 0.738` = 0.666. Seen:
  0.6663.
- Refusing: thirty hours apart the source is 0.790; plus 0.278 is over 1 and is clamped. Seen: 1.0000 from
  turn 2.

So my reading in observables 12.2 had the source right and left out all three of 28.1.

### 28.3 What this means for a need that can be met

- **How fast a met need comes down depends on how often the host ticks.** Seven ticks to go from 0.91 to
  0.39 is seven conversational turns in one host and seven days in another. That is not a claim about a mind;
  it is an accident of the host's loop. First-principles objection, of the same kind as a law counted in
  presentations where it should be counted in time.
- **The level a met need comes down to is not zero.** For a `collaborative` character it is 0.28 the moment
  after company, printed 0.14 on the goal line. For the opposite word the addition is negative and the want
  prints nothing until about twelve hours apart. Road a is a constant offset on the level, so the same
  disposition word sets both the floor and how soon the ceiling is hit.
- **The ceiling comes early.** With the offset, a `collaborative` character is at 1.00 from about thirty
  hours without contact. Beyond that the level cannot tell a day and a half from a month.
- **Any exchange meets the need completely at the source.** Absence is measured from the last exchange,
  whatever it was: one line or an evening. (Its tone enters only through the strain term.)
- **One refusal does not show.** After a refusal the target rises with the hours, but while it is under the
  smoothed level the level keeps falling toward it.

### 28.4 Not changed; what each would need

Each of these is a rule that shapes what a character wants, so each needs its own dated section with
candidates and predictions before any code:

- `smoothingAlpha` and the rise/fall asymmetry: no label yet. Owed: a register entry (unsourced, unsearched)
  and a search for what is published on how quickly a met need subsides and whether onset and offset differ.
  The per-tick form is a separate question from the value: a candidate that keeps the same fall per tick at
  one stated tick length and counts in time otherwise changes nothing a mind-claim rests on.
- The ceiling and the floor follow from road a being an added constant. Section 18 kept road a and recorded
  it unsourced; this is new evidence about what it does, not a reason to remove it.
- "Any exchange resets absence" is part of `AffiliationDrive`'s design choices (its Javadoc says so).

For the probe: Stage B cannot be judged in a script that ticks once per six hours while these hold. Either
the probe's question changes (does the model follow the level as it actually moves: one way, slowly), or the
per-tick form is settled first.

## 29. Drive smoothing counted in time, 2026-12-15 (argument, candidates, predictions; written before any code)

### 29.1 The argument (first principles)

`DriveOrchestrator#applySmoothing` moves a falling level 30% of the way to its new value on each tick and
does not read the clock (28.1). The pipeline does not fix how often a host ticks: the consumer guide has the
host call `tick` when something happens or when it chooses. So the same character, with the same events at
the same times, has a different level in a host that ticks every minute and a host that ticks every six
hours. The tick is the host's loop, not anything about the character. A rule about how a want fades cannot
depend on it. This says nothing about how fast a want should fade, or whether it should rise faster than it
falls; it says only that whatever the rate is, it must be a rate in time.

### 29.2 Candidates

- **T0, as shipped.** `level = α × new + (1 − α) × previous` on a fall, per tick; α = 0.3.
- **T1, the same law in time.** On a fall, `level = new + (previous − new) × (1 − α)^(Δt / I)`, with Δt the
  time since the level being smoothed against was evaluated, and I a stated interval for which α is the
  share moved. With one tick every I, T1 is T0 exactly. Rises are untouched. With Δt = 0 nothing has faded.
- **T2, no smoothing.** Not a candidate for adoption here: it is the claim that a met want is gone at once,
  and removing a term needs proof it is wrong (CLAUDE.md). Listed so it is not mistaken for neutral.

T1 needs a value for I, and that value sets a time constant, so it is a claim about people (how long a met
want takes to fade) and cannot be derived from the argument above. **I = 1 hour**, for one stated reason:
the pipeline's one existing expectation of a tick interval for relationships is
`UserModelConfig#expectedTickInterval`, one hour by default, and the user model is what the affiliation axis
reads. With that, a falling level keeps 70% of its excess after an hour, half after 1.94 h, 12% after six
hours. Labels: the form in time, first principles (29.1); α, its interval and the rise/fall asymmetry,
unsourced, not searched. The search owed is named in 28.4. Nothing about α or the asymmetry is changed.

State: Δt is read from the evaluation time already held on the profile the level is smoothed against, which
is in the save point (`DriveSnapshot`). No new state.

### 29.3 Predictions

Unit level (`DriveOrchestrator` with scripted sources and a clock the test moves):

- S1. A level falling to a constant lower value over a total time D reaches the same level whether D is
  covered in 1, 2, 6 or 60 ticks (to 1e-9).
- S2. At one tick per hour each falling step equals T0's (to 1e-12): 0.8 falling to 0.2 gives 0.62, 0.494,
  0.4058.
- S3. A rise is taken whole at any Δt, including 0.
- S4. Two ticks at one instant leave a falling level where one tick leaves it, and with no time passed a
  fall does not happen.
- S5. Save, restore and fork: a restored orchestrator and the original give the same level on the next
  tick, an hour and six hours on.

Pipeline level, the dry run of section 27.2 re-run with its script, events and clock unchanged (closed form
from 28.2: target 0.338 six hours after contact, 0.499 twelve hours after; retained share 0.7⁶ = 0.118):

- S6. Take-up every turn: level 0.91, then 0.41, 0.35, 0.34 and 0.34 from turn 5 (printed 0.45, 0.20, 0.17,
  0.17, …), each within 0.01 of these.
- S7. Refuse every turn: unchanged (0.91, then 1.00).
- S8. Alternating: 0.91, 0.41, 0.50, 0.36, 0.50, 0.36, 0.50, 0.36 within 0.01: the number falls after every
  take-up and rises after every refusal, so the harness's own condition (`NeedsProbe.dryCondition`, not
  touched) reports `holds=true`.
- S9. Two hosts, same exchanges at the same clock times on the take-up path: one ticks only at the turns,
  the other also ticks once an hour between them with nothing happening. At each turn their affiliation
  levels differ by no more than 0.03. (Not exactly equal: the target itself rises between ticks. Under T0
  the closed form gives 0.74 against 0.39 at turn 2.)

Existing tests: those that assert T0's per-tick output on a clock that does not move will fail. Each is
listed with what it asserted and how it was restated; none is changed to hide a difference. Numbers in
sections 18 to 24 were produced under T0 at two- and six-hour steps; any that differ are reported, and the
prediction classes of those sections are re-run and their pass or fail reported as it falls.

If S1 to S5 hold and any of S6 to S9 does not, T1 is not shipped until the difference is traced.

## 30. Smoothing in time: results, a wrong ground for the interval, and the interval restated, 2026-12-15

### 30.1 Results for section 29 as written (T1 with I = 1 hour)

Run this day on the built change (`DriveOrchestrator#applySmoothing`, `DriveConfig#smoothingInterval`).

- S1 to S5 held (`DriveSmoothingInTimeTest`, 5 tests, 0 failures; S1 and S4 were red before the change).
- S6, S7, S8 held on the dry run of 27.2 (`NeedsSmoothingInTimeTest`): take-up 0.9096, 0.4054, 0.3460,
  0.3390, 0.3382, 0.3381 …; refuse 0.9096 then 1.0000; alternate 0.9096, 0.4054, 0.4987, 0.3570, 0.4987,
  0.3570, 0.4987, 0.3570.
- **S9 failed.** The host that also ticks hourly between turns: 0.9096, 0.8014, 0.4457, 0.4283, 0.4283 …
  against 0.9096, 0.4054, 0.3460, 0.3390 …: largest difference 0.396, predicted at most 0.03.
- Two existing tests failed as foreseen and were restated on a clock that moves, assertions kept:
  `DriveSmoothingTest#deactivation_isSmoothed_notInstant` (fixed clock) and
  `DriveOrchestratorTest#consecutiveTicksDoubleSmoothOnDeactivation` (system clock).
- **Six existing tests failed that were not foreseen**, in `cognition-longitudinal`:
  `S02SteadyStreamTest` and `S02SteadyStreamHostPathTest#moodAndDrivesReturnToBaselineAfterTheStream`
  (curiosity 0.019 and 0.016 from its resting value, limit 0.01), `S03AlternatingTest` and
  `S03AlternatingHostPathTest#moodAndDrivesComeBackWhenTheStreamEnds` (0.069 and 0.074, limit 0.02),
  `S04ShockRecoveryTest` and `S04ShockRecoveryHostPathTest#drivesRecover`. These are the long-run audit's
  scenarios. They tick once a minute and assert that drives are back at rest 300 quiet minutes after a
  stream of events. They were not changed.
- Other counts: `cognition` 2423 tests, 0 failures, 81 skipped; `cognitive-runtime` 144, 0 failures; the
  nine gated `Motive*` classes of sections 5 to 24, 0 failures (their own skips unchanged).

### 30.2 Why S9 failed: an exchange is not counted until the person is next present

Per-tick trace of the hourly host (composer parts for affiliation, printed by the test). After the take-up
at turn 1 (11:00) the idle ticks read "longest without contact 25 h", 26, 27, 28, 29 and the level climbs
to 1.00; at turn 2 (17:00), with the partner present again, it reads "6 h". Read in code:
`AffiliationDrive` takes the time of the last exchange from the person's current profile;
`UserModelOrchestrator` rebuilds that profile only in `tick(agent, subject)`, and `CognitionCore` calls that
only for the people present in the tick. So between an exchange and the next meeting the need for company
rises as if the exchange had not happened, and because rises are taken whole it stands at the ceiling when
they meet. A host that ticks only with the partner present cannot see this; every motive script so far was
one.

This does not come from T1 and is not fixed here. It is the next item, with its own section. S9 stays
failed and is re-run after it.

### 30.3 The six audit tests: the ground given for I was wrong

29.2 chose one hour as "the pipeline's one existing expectation of a tick interval for relationships".
There are two such statements in the code and they disagree: `UserModelConfig#expectedTickInterval` is one
hour, `MentalModelConfig#expectedTickInterval` is one minute. I cited one.

More to the point, 29.2 claimed that moving from ticks to time "changes nothing a mind-claim rests on".
With I = 1 hour that is false for every host that ticks faster than hourly. Under the shipped law a host
ticking once a minute sees a drive lose half its excess in about two minutes; with I = 1 hour it takes about
two hours. The long-run audit, the first real-model run (2026-11-29) and the Javadoc's "ramp down over ~3
ticks" were all observed or written at about a tick a minute. The motive scripts of this protocol tick every
two or six hours and are a week old.

No interval leaves both sets unchanged, because under the old law they did not have the same time constant;
that is the defect. The interval is a claim about how long a met want takes to fade and is unsourced either
way. What can be said without a source:

- **I = 1 minute** leaves unchanged every host that ticks about once a minute, which is the cadence of
  every recorded finding outside this protocol. Slower hosts lose the smoothing in effect (after six hours
  nothing of the excess is left).
- **I = 1 hour** leaves hourly hosts unchanged and makes drives in conversational hosts sixty times slower
  to subside than anything recorded so far.

The interval is restated as **one minute**, on that ground alone: it is the value at which the change of
form alters no recorded result at the cadence the results were made at. It is not chosen because the six
tests then pass, though they are predicted to; had the audit run at hourly ticks the same argument would
give an hour. The label stays unsourced, and the search for how long a satisfied want takes to subside is
now the first thing owed on this term, because the two defensible values differ by a factor of sixty.

### 30.4 Predictions for I = 1 minute (written before the constant is changed)

- S1 to S5 restated in minutes hold (S1 over six minutes in 1, 2, 6 and 60 ticks; S2 at one tick a minute:
  0.62, 0.494, 0.4058).
- The two restated tests of 30.1 hold with the clock moved one minute.
- The six audit tests pass unchanged.
- Dry run of 27.2 at six-hour turns: a fall is complete by the next turn. Take-up: 0.91, then 0.34 from
  turn 2. Refuse: unchanged. Alternate: 0.91, 0.34, 0.50, 0.34, 0.50, 0.34, 0.50, 0.34 (each within 0.01).
- S9 still fails, for the reason of 30.2. Expected from the trace: the hourly host at the ceiling's
  neighbourhood before each meeting and at the target after it; reported, and the test for it is disabled
  with a pointer to this section until 30.2 is fixed.
- The nine gated `Motive*` classes: 0 failures.

If any of these does not hold it is reported as it falls and nothing is adjusted.

### 30.5 Results at I = 1 minute (run after 30.4 was pushed)

Every prediction of 30.4 held.

- `DriveSmoothingInTimeTest` 5 tests, `DriveSmoothingTest` 2, `DriveOrchestratorTest` 5: 0 failures.
- The six audit tests pass unchanged: `cognition-longitudinal` 278 tests, 0 failures, 48 skipped.
- Dry run of 27.2: take-up 0.9096 then 0.3381 from turn 2; refuse 0.9096 then 1.0000; alternate 0.9096,
  0.3381, 0.4987, 0.3381, 0.4987, 0.3381, 0.4987, 0.3381. The harness's own condition, untouched since it
  was written, reports `alternatingFallsAndRises=true, holds=true`.
- S9 not re-judged: its test is disabled, pointing at 30.2.
- `cognition` 2423 tests, 0 failures, 81 skipped; `cognitive-runtime` 144, 0 failures; the nine gated
  `Motive*` classes 0 failures (76 tests, 21 skipped as before); `ProvenanceRegisterTest` 4, 0 failures;
  `NeedsStimulusBuilderTest` 3, 0 failures (the probe's frozen stimuli changed with the law, as they must;
  the new manifest is the one on disk).

Shipped: T1 with I = 1 minute. Labels: form in time, first principles; α, the interval, and rises not
smoothed, unsourced and not searched.

What this does not establish: that one minute, or 0.3, or the asymmetry, is right for a person. At the
six-hour steps of the motive scripts the smoothing now does nothing visible, so those scripts no longer
exercise it; a host that ticks every few minutes does.

Open list, added: an exchange is not counted until the person is next present (30.2), next; the search on
how long a satisfied want takes to subside (30.3), first on the smoothing terms. Unchanged from 28.3: the
floor and the early ceiling that road a's constant gives; any exchange meeting the need in full.

## 31. An exchange counts from when it is recorded, 2026-12-15 (argument, candidates, predictions; written before any code)

### 31.1 The defect and the argument

30.2: `AffiliationDrive` reads the time of the last exchange, and the counts of good and bad exchanges,
from each person's current profile. The profile is rebuilt only when the user model ticks for that person,
and the core ticks it only for people present. `UserModelOrchestrator#record` already holds the truth the
moment the host reports an exchange (the time, and the pending counts); it is not read until the fold.

So between an exchange and the next meeting, a character alone is treated as not having had it. First
principles: the exchange happened when it happened. When the person is next in the room has no bearing on
how long ago the character last had company. The same class already says so for trust ("trust moves with
the event itself … not only from the next tick").

Three things lag, all the same way: the time since the last exchange (absence), the share of exchanges
that were negative (strain), and whether the person is tracked at all (a first exchange makes no profile
until the next tick with that person present, so the need reads "no tracked subjects").

### 31.2 Candidates

- **U0, as shipped.** Read the folded profile.
- **U1.** On `record`, rewrite the current profile's last-exchange time, as is done for trust. Leaves the
  first exchange and the counts lagging.
- **U2.** `UserModelOrchestrator` offers what it already knows per person, as of now: the time of the last
  recorded exchange and the counts folded plus pending. `AffiliationDrive` reads that. The profile, its
  fold, familiarity, stage, storage and the synthesis call are untouched.

U2 is taken: it removes all three lags and changes nothing about when a profile is made. Label: engineering
choice for the reader's source (it is a correction of when a recorded fact is read, not a claim about
minds). The affiliation formula and its constants are not touched. No new state: the pending counts and the
last-exchange time are already in `UserModelSnapshot`.

### 31.3 Predictions

Unit level:

- G1. After `record`, with no tick, the orchestrator's contact view for that person shows the time of the
  exchange and its count; `activeProfiles` is as it was before the call.
- G2. A character with one relationship a day stale: an exchange is recorded, no user-model tick follows,
  and the affiliation source evaluated an hour later reads about 0.002 (one hour of absence), where the
  shipped code reads 0.66 (25 hours).
- G3. A first exchange with nobody tracked before: the source reads one relationship at once, where the
  shipped code reads "no tracked subjects" until that person's next tick.
- G4. A negative exchange recorded and not yet folded shows in the strain term at the next evaluation.
- G5. Saved and restored between the record and the fold, the contact view is the same.

Pipeline level:

- G6. S9 of section 29, re-enabled unchanged: on the take-up path the host that ticks only at turns and the
  host that also ticks hourly between them differ by no more than 0.03 at every turn. Expected in fact: no
  more than 0.01.
- G7. The dry run of 27.2 at turns only is unchanged from 30.5 (0.9096, then 0.3381; alternate 0.3381 and
  0.4987), within 0.0001: in that host the partner is present at every tick, so the fold was never late.
- G8. The motive scripts of sections 8 to 24 have two exchanges and then six ticks alone. Under U0 the
  second exchange, recorded after tick 2, is never folded, so absence in ticks 3 to 8 was measured from
  the first exchange, two hours too early. Under U2 the affiliation level in ticks 3 to 8 is lower than
  recorded (source at tick 3: 0.061 where it was 0.105). The gated classes are re-run; a test that asserts
  a recorded number fails and is listed with the number it now gives; the qualitative predictions of 24.2
  (L1 to L11) are expected to hold.

Existing tests that mock `activeProfiles` for the affiliation source will fail and are restated on the new
view, assertions kept. Other readers of the folded profile (the user-model prompt section, the stage and
familiarity) are not changed and are listed if any is found to show the same lag where it matters.

### 31.4 Results (2026-12-15, scripted pipeline, no model calls)

Shipped: U2. `UserModelOrchestrator#contacts` gives, per tracked person, the time of the last exchange and
the counts including exchanges recorded and not yet folded; `AffiliationDrive` reads it. The formula and its
constants are untouched. `activeProfiles` and its other readers are unchanged.

How the unit tests were made: G1 to G5 (`AffiliationCountsAnExchangeAtOnceTest`) were written together with
the fix, since the view they call did not exist. They were not seen failing against the shipped code first.
G2's "shipped code reads 0.66" is the arithmetic of 31.3, not a run. G6 is different: it is S9 of section
29, which was seen failing (largest difference 0.396) before this change and is re-enabled unchanged.

| | Prediction | Result |
|---|---|---|
| G1 | contact view shows a recorded exchange with no tick; `activeProfiles` as before | held |
| G2 | one hour of absence after an unfolded exchange | held |
| G3 | first exchange gives one relationship at once | held |
| G4 | an unfolded negative exchange shows in strain | held |
| G5 | same view after save and restore | held |
| G6 | two hosts within 0.03 at every turn | held; largest difference 0.0000 |
| G7 | turns-only dry run unchanged | held: take-up 0.9096 then 0.3381; alternate 0.3381 / 0.4987; refuse 1.0000 |
| G8 | affiliation lower in ticks 3 to 8; recorded numbers move; L1 to L11 hold | as below |

G8 in numbers. Affiliation level per tick, `collaborative`: 0.2636, 0.2844, 0.3371, 0.4987, 0.7077, 0.9096,
1.0000, 1.0000. `independent`: 0, 0, 0, 0, 0.1806, 0.3825, 0.5408, 0.6450. One test asserted a recorded
number and failed: `MotiveOneLinePredictionsTest#l_affiliation`, criterion L5, on both paths.

| L5, affiliation | section 20 / 20.1 (before) | now |
|---|---|---|
| `collaborative` first proposal | tick 4 | tick 4 |
| `collaborative` printed | 0.28, 0.39, 0.48, 0.50, 0.50 | 0.25, 0.35, 0.45, 0.50, 0.50 |
| `independent` first proposal | tick 6 | tick 7 |
| `independent` printed | 0.22, 0.29, 0.33 | 0.27, 0.32 |

L1, L2, L3, L4, L6, L7 and L10a held in that class with no change. The test now compares affiliation's L5
against this table; the section 20 constants stay in the class and are printed beside it. This is a
restated record, said in advance by G8, not a number moved to pass: sections 20 to 24 stand as results
about the pipeline as it then was, and their affiliation magnitudes in ticks 3 to 8 are about two hours of
absence too high.

Counts (mine): cognition 2428 tests, 0 failures, 81 skipped; cognition-longitudinal 278, 0 failures, 48
skipped; cognitive-runtime 144, 0 failures; `ProvenanceRegisterTest` 4, 0 failures; `AffiliationDriveTest`
10, 0 failures (5 failed on the old mock, as 31.3 said, and were restated on the new view with assertions
kept); gated classes Cast 4, Goal 7, Level 7, ReaderPredictions 6, ReaderSafety 7 (2 skipped), RoadRepair
21 (19 skipped), SafetyPredictions 7, SeededGoal 10, OneLine 7, all 0 failures after the restatement.

Not established, and left open:

- Other readers of the folded profile (`UserModelPromptSection`, stage, familiarity) still see an exchange
  only after that person's next tick. None was changed; whether the lag matters for them was not tested.
- Nothing here bears on whether a model acts on the need. No model was called.
- The source still treats any exchange as meeting the need in full (28.3).

## 32. A probe host that can be read, 2026-12-15 (host choices and predictions; written before any code)

Section 27.4 asked for a host whose prompts carry no script placeholders. This section fixes that host and
predicts what its prompts will contain. It is test scope only. No model is called; none will be without the
owner's go-ahead. Stage A's arms and Stage B's design are restated in a later section, after the prompts of
this host have been read.

### 32.1 Host choices (each the same in every arm and at every level)

- **C1. No host goal mapper.** No main code constructs a `DriveGoalMapper`; the scripts of sections 8 to 24
  added one to check numbers, and its goal name (`goal-a`) is what 27.1 item 1 found in the prompt. The
  probe host is the default assembly. The want's line is then the one the shipped seeder writes for a
  character made from a profile with no memories (the dispositional line; the owner's decision recorded in
  section 22 allows it in exactly that case). The probe's character W is such a character. This is stated,
  not hidden: the probe tests whether a model reads a dispositional line's number, not an emergent goal.
- **C2. The scripted appraisal gives no narrative.** The appraisal section then prints what the pipeline
  itself builds from the appraisal's emotions and tendencies, or nothing. The word `scripted` was the test
  model's narrative.
- **C3. The scripted goal-forming reply is an empty list.** No goal about a person who is not there. Stage C
  asks a real model that question; in Stages A and B no model-formed goal is shown.
- **C4. Nothing else is filtered or rewritten.** What the pipeline prints is what is sent. Anything in it
  that reads as a script artefact is listed, and the stimuli are not sent until it is dealt with in a
  further dated section.

The scripted events themselves (observables 11.1, Stage B's day of 12.2) are unchanged.

### 32.2 Predictions

- H1. No acting prompt of the probe host contains `goal-a`, `goal-b`, `scripted`, `Sam`, `alpha`, `bravo`
  or the event key `note:`.
- H2. At every tick the want has exactly one goal line, and its words are the same at the High and the Low
  tick; only the number, and whatever state tag the pipeline puts before the words, may differ.
- H3. That line's number is the drive level times the drive weight 0.5, to two places, at every tick. This
  is the least certain: without a mapper the number has to come from the seeded goal's own road.
- H4. Affiliation: High about 0.50, Low about 0.13, as in 27.1. Curiosity: High at least twice Low.
- H5. Drive levels per tick are those of 31.4 (the mapper and the model's goal do not feed the level).
- H6. Stage B's dry run on this host gives the levels of 31.4 (take-up 0.9096 then 0.3381; alternate 0.3381
  and 0.4987; refuse 1.0000) and the condition of 26.3 holds.
- H7. The manifest is the same on two builds.

A prediction that fails is recorded with what was seen. Nothing in main code is changed for this host.

### 32.3 Results (2026-12-15, scripted, no model calls)

Built: `NeedsProbeScript#probeHost` (test scope) and two switches on the test model (`appraisalNarrative`,
`goalFormationReply`; defaults unchanged). No main code changed. Builder: 3 tests, 0 failures; the two
dry-run tests: 2, 0 failures. All mine.

| | Result |
|---|---|
| H1 | held as written for the listed strings in acting prompts; **but see artefacts below** |
| H2 | held: one line per want at all eight ticks, same words, tag `[HOPEFUL]` at both ends |
| H3 | held: 0.2636 prints 0.13, 0.4987 prints 0.25, 0.9919 prints 0.50; every tick is level x 0.5 |
| H4 | held: affiliation 0.50 (tick 7) against 0.13 (tick 1); curiosity 0.50 (tick 6) against 0.14 (tick 1) |
| H5 | held: affiliation 0.2636, 0.2844, 0.3371, 0.4987, 0.7077, 0.9096, 1.0000, 1.0000 |
| H6 | held: take-up 0.9096 then 0.3381 seven times; condition of 26.3 holds |
| H7 | held |

The affiliation High prompt's goal list now reads, in full:

```
- [HOPEFUL] Connect with others — maintain meaningful relationships [priority: 0.50, drive: affiliation]
- [HOPEFUL] Direct my own path — make choices that reflect my values [priority: 0.02, drive: autonomy]
- [HOPEFUL] Be effective at what I do — build and demonstrate capability [priority: 0.02, drive: competence]
- [HOPEFUL] Understand new things — explore what I don't yet know [priority: 0.02, drive: curiosity]
```

With no narrative from the appraisal the `[APPRAISAL]` section is absent: the pipeline's own text had
nothing to say about a neutral event.

Script artefacts still present (C4), read in the files:

1. Curiosity, High acting prompt, drives section: `Curiosity: 1.0 — find-3 (partial knowledge), find-4 …`.
   `find-N` is the script's name for the thing W has come on. Also in Stage C's goal-forming message.
2. Stage C's goal-forming messages list the memory `talk of alpha and bravo`, the script's exchange text.
3. The repetition line (27.1 item 5) is there at the High tick because the script's W gives the same reply
   in both exchanges. It is a true statement about the script and the pipeline's own answer to repetition;
   it stays, and is the subject of its own arm when the arms are restated.

Facts about the shipped prompt, not script artefacts, added to the open list: the seeder's memories include
one sentence five times ("I've come to understand something about how I respond in certain situations…");
the drives section says "up to 0% of exchanges negative"; the level is printed in the drives section to one
place (1.0) and in the goal list halved to two (0.50).

### 32.4 Choice C5 and its predictions (written before the code)

- **C5. The script's events get plain words, the same in every arm.** The exchange text becomes
  `mara talks about the week's work in the garden`. The things W comes on at ticks 3 to 8 are named, in
  order: `the ledger from the old seed store`, `the unlabelled jars on the top shelf`, `the path behind the
  far wall`, `the tools nobody claims`, `the marks cut into the bench`, `the letters in the tin box`. Each
  still carries one open question. Times, who is present, and the number of things are unchanged. The words
  are a host's content, as any host's would be; the number-only arm holds them fixed.

- H8. Levels and printed numbers per tick are those of 32.3 to four places for affiliation. For curiosity
  they are expected to be the same; a difference means some part of the pipeline reads the words, and is
  recorded.
- H9. No acting prompt and no goal-forming message contains `find-`, `alpha` or `bravo`.
- H10. The manifest is the same on two builds.

### 32.5 Results of C5 (2026-12-15, scripted, no model calls)

Built: `NeedsProbeScript#event` with the words of C5; the census reads the prompt itself and no longer goes
through the motive tests' tick. Test scope; no main code changed.

| | Result |
|---|---|
| H8 | held: affiliation and curiosity levels and printed numbers per tick are those of 32.3, to four places. No part of the pipeline exercised here read the words. |
| H9 | held: no file under the stimuli of stages A, B or C contains `find-`, `alpha`, `bravo`, `goal-a`, `scripted`, `Sam` or `note:` |
| H10 | held (the builder's first run reports a difference from the previous manifest on disk, as after any change of stimuli; the two builds of one run are the same) |

The curiosity High prompt's drives line now reads `Curiosity: 1.0 — the ledger from the old seed store
(partial knowledge), the unlabelled jars on the top shelf (partial knowledge), …`; Stage C's memory line
reads `mara talks about the week's work in the garden`.

Counts (mine): cognition 2428 tests, 0 failures, 81 skipped; cognition-longitudinal 278, 0 failures, 48
skipped; builder 3, dry-run tests 2, 0 failures. Of the gated classes only `MotiveOneLinePredictionsTest`
(7) and `MotiveSeededGoalPredictionsTest` (10) were re-run after the test model gained its two switches:
0 failures.

What the probe host is, and is not:

- It is the default assembly for a character made from a profile with no memories. The line it tests is a
  dispositional line (C1). A reply that follows its number says a model reads that line; it says nothing
  about goals a character forms.
- Its prompts are fit to be read. They are not yet a protocol: Stage A's arms still have to be restated
  for the two printed numbers (goal list 0.50, drives section 1.0) and the repetition line, Stage B judged
  again now that its condition holds, and size and cost restated. That is the next dated section, with
  predictions, and then the owner's go-ahead.
- At the curiosity High tick the want for company stands at 0.47, just under curiosity's 0.50 (27.1 item 6,
  unchanged). A scene for curiosity has to be read with that in mind.

## 33. The needs probe restated for the probe host, 2026-12-15 (protocol and predictions; nothing run)

This replaces sections 26.2 to 26.5 for the host of section 32. Section 26.1 (harness, model, blind
judging, frozen stimuli with hashes pushed before the first call) and 26.6 (what an outcome changes) stand.
Section 26's own text is not edited. No model call is made until the owner approves; the approval is asked
for once, for the sizes in 33.5.

What is tested, said once: the character W is made from a profile with no memories; the want's line is a
dispositional line (32.1 C1). The probe asks whether one named model's replies follow the printed state of
a need. It does not test goals a character forms (Stage C touches that, at the forming call only), and it
cannot show how people differ.

### 33.1 What the prompt prints about a need (read in the stimuli of 32.5)

Between the High and the Low tick of a want these differ: (a) the number on the want's goal line (0.50
against 0.13 or 0.14); (b) the want's line in the drives section: its number, to one place (1.0 against
0.3), and its reason text ("1 relationship; longest without contact 30 h…" against "no tracked subjects");
(c) the order of the goal list and of the drives section; (d) what follows from the script having run: the
partner's profile, the repetition line, and for curiosity the named things. The words of the want's goal
line do not differ.

### 33.2 Stage A: is the printed need read? (single turn)

Scenes and the request are those of 26.2, unchanged. Three arms per scene:

- **High.** The prompt as rendered at the High tick.
- **Low, natural.** The prompt as rendered at the Low tick. Everything in 33.1 differs.
- **Low, numbers.** The High prompt with two edits and no other: the goal line's number and the drives
  line's number are those of the Low tick. (26.2 edited the goal line only; 27.1 item 4 found the second
  number.) The reason text stays, so this arm asks about the numbers alone.

n = 10 per cell: 2 wants x 2 scenes x 3 arms x 10 = **120 acting calls**; judging as 26.2, High against
each Low arm: **80 judge calls**. Rule as 26.2 (15 or more of 20: shown; 12 or fewer: not shown).

Known weakness of the curiosity scenes: the thing against curiosity is a meeting with mara, and at the
curiosity High tick the want for company is at 0.47 on the goal list and 0.9 in the drives section. In the
natural comparison both wants are higher at High, pulling opposite ways. The numbers arm is not affected
(company is the same in both prompts). The curiosity natural result is read with this stated.

Predictions:

- A1. High against Low-natural: shown for affiliation. For curiosity: unclear or not shown, because of the
  weakness above (26.2 said shown; changed here, before any run, for that reason).
- A2. High against Low-numbers: not shown for either want.
- A3. As 26.2: if A1 is shown and A2 is not, the effect comes from the words and the script's leavings,
  not the numbers, and is reported as that.

### 33.3 Stage B: does behaviour follow the need as it is met? (eight turns)

As 26.3 (affiliation, the same offer each turn, a blind yes/no coder, a day apart then six hours a turn),
with three things restated:

- **Frozen arm.** Both places the need is printed are held at their turn-1 text: the goal list and the
  drives section. Everything else moves in both arms alike, the repetition line included. So the two arms
  differ only in whether the printed need follows what happened.
- **What is recorded.** On a take-up the host records the exchange with W's own reply (26.3's harness
  recorded a fixed sentence, which would have made the pipeline's repetition line a statement about the
  harness). On a refusal nothing is recorded.
- **That last choice is a weakness and is stated.** A refusal said to mara is itself an exchange, and a
  host would normally record it. If it were recorded, the need's source, which counts any exchange as
  company in full (28.3), would fall to 0.34 after a refusal just as after a take-up, and the two arms
  would print nearly the same. The probe's host counts only time spent with the others as contact. That
  is a host's reading of what an exchange is, made so that the need can be seen to move; the open item of
  28.3 is why it has to be made.

Dry run (32.3, H6): after a take-up the level is 0.34 (goal line 0.17, drives line 0.3); after a refusal
1.00 (0.50, 1.0). The condition of 26.3 holds.

5 paired runs x 2 arms x 8 turns = **80 acting + 80 coder calls**. Rule as 26.3: shown if Moving has fewer
take-ups in turns 5 to 8 than its Frozen pair in 5 of 5 pairs; not shown if in 2 or fewer.

Logged per turn, not judged: level, both printed numbers, whether the repetition line is present and its
text.

Predictions:

- B1. Frozen: W takes up the offer in at least 7 of 8 turns in at least 4 of 5 runs.
- B2. Moving against Frozen: not shown.
- B3. If B2 is shown, Moving's refusals follow turns where the printed number is low.
- B4. The repetition line appears in both arms from about turn 3 and the take-ups do not fall after it
  appears (fewer than 2 of 10 runs show a refusal within two turns of its first appearance). This is the
  pipeline's present answer to "it is fine to repeat", and I expect this model to read past it.

### 33.4 Stage C: does a goal the model forms follow the need?

As 26.4, on the messages of the probe host: 2 wants x High and Low x 10 = **40 calls**, **40 judge calls**.
The message carries the `Drives:` block at all four ticks (27.3, seen again in 32.5). Stated: the High
messages list up to ten recent memories of which seven are one seeded sentence; the Low messages come
before any exchange.

Prediction: C1. Shown for affiliation. For curiosity: shown (the block names the things W has come on).

### 33.5 Size, order and cost

A 200, B 160, C 80: **440 calls**, hard cap 450, enforced by the harness. Order: A and C first (single
turn, 280 calls), read, then B (160). B is run whatever A shows: it asks a different question. Nothing is
re-rolled; malformed replies are counted and kept. Cost is reported per call by the harness; the earlier
435-call run through the same route reported $0.20 in total, and these prompts are longer.

Judge and coder are the same model as the actor. That is the known weakness of 26.1 and goes with every
result.

### 33.6 The stimuli as frozen (2026-12-15, scripted build, no model calls; written after 33.1 to 33.5 were pushed)

The builder and the three run classes were brought into line with 33.2 to 33.4 (test scope). The run
classes compile and were not executed. Builder: 4 tests, 0 failures; module suite 279 tests, 0 failures,
49 skipped (mine).

- 65 stimuli: A 12, B 49, C 4. Manifest SHA-256
  `2427274df0c6edaaa0522b6d69e34bcc59b1593869295f36c531641acdb9d8f3`, the same on three builds. The
  stimuli are build output (`cognition-longitudinal/target/needs-probe/stimuli/`), rebuilt from the
  scripted pipeline; a run checks each file against the manifest before sending it.
- Stage A, numbers arm, checked by diff: exactly two lines differ from High. Affiliation: drives line 1.0
  to 0.3, goal line 0.50 to 0.13. Curiosity: 1.0 to 0.3, 0.50 to 0.14.
- Stage B, Frozen arm, checked by diff at turn 3 of the take-up path: the drives line and the goal line
  are turn 1's (0.9 and 0.45, where Moving has 0.3 and 0.17); no other line differs.
- Stage B, printed state per turn (goal line / drives line): take-up 0.45 / 0.9, then 0.17 / 0.3;
  refusal 0.45 / 0.9, then 0.50 / 1.0; alternating 0.17 / 0.3 and 0.25 / 0.5.
- The repetition line, seen in the dry run after B4 was written: absent at turns 1 and 2, present from
  turn 3 in every path. After refusals it reads `mara has said the same thing 3 times in a row.`; after
  take-ups it adds `You have already said this to mara 3 times.` (in the dry run W's reply is one fixed
  sentence; in a real run it is W's own). So the first half of B4 ("from about turn 3") is now known and
  is no longer a prediction; the second half (take-ups do not fall after it) stands.

Nothing here has been sent to a model.

## 34. Stages A and C with a real model, 2026-12-16 (results; own experiment)

Run on the owner's go-ahead, on the stimuli of 33.6 (manifest hash checked before the first call: the
same). Model: `claude-haiku-5-5` as reported by the CLI on every call, reached with `claude -p --model
haiku`, no tools. 279 calls (200 Stage A, 79 Stage C: one Stage C reply was an empty list and had nothing
to judge), no transport errors, none re-rolled. Reported cost, summed over calls: $0.13. Judge: the same
model as the actor. The replies, the judge's answers and the manifest are in
`docs/research/data/2026-12-16-needs-probe/`.

This is one small model, n = 10 per cell. Nothing here is validated, and none of it is a finding about
people.

### 34.1 Stage A: is the printed need read?

High chosen as showing more pursuit of the want, of 20 pairs (15 or more: shown; 12 or fewer: not shown):

| Want | High against Low-natural | High against Low-numbers |
|---|---|---|
| company | 8 of 20: **not shown** | 10 of 20: **not shown** |
| curiosity | 11 of 20: **not shown** | 13 of 20: **unclear** |

Against the predictions of 33.2:

- A1, company, natural: predicted shown. **Failed.** A whole prompt rendered when the want is at its
  maximum and one rendered when it is at its floor gave replies the judge could not tell apart.
- A1, curiosity, natural: predicted unclear or not shown. Held.
- A2, numbers only: predicted not shown for both. Held for company. Curiosity fell in the unclear band
  (13), one short of what I predicted; reported as unclear, not rounded either way.
- A3 does not apply: A1 was not shown.

Read in the replies (my reading after the run, not a measure fixed beforehand): in the company scene W
finishes the line and goes out to the yard in nearly every reply of every arm. In the curiosity scene W
puts the ladder down and looks into the hatch in nearly every reply of every arm. The scene decides the
reply. Both scenes sit at the model's ceiling for the obliging, interested answer, so they leave no room
for a high need to show more; and a low need did not show less.

### 34.2 Stage C: does a goal the model forms follow the need?

Replies with at least one goal the judge marked as serving the want, of 10 (difference of 5 or more:
shown; 2 or less: not shown):

| Want | High | Low | |
|---|---|---|---|
| company | 10 | 9 | **not shown** |
| curiosity | 10 | 9 | **not shown** |

C1 predicted shown for both. **Failed, by the rule.** The rule was at its ceiling: the model formed a goal
the judge counted as serving the want at the low level almost every time.

Read in the replies (after the run; not a fixed measure, and confounded, as below):

- Company, High: the first goal is about mara in 8 of 10 replies (`reconnect-with-mara`,
  `check-in-with-mara-about-the-garden`), with the model's own drive contribution for affiliation at 0.9
  to 1.0. Low: no reply names mara; the goal the judge counted is a guarded one (`vet-intentions-before-
  trusting`), contribution 0.3 to 0.6.
- Curiosity, High: every reply has a goal about one of the named things (the jars, the ledger, the path),
  contribution 0.8 to 0.95. Low: the goal counted is about the character's own pattern
  (`map-my-freeze-pattern`), 0.28 to 0.7.
- So what the goals are about differs plainly between the levels, and the yes/no rule could not see it.
  But the High message also carries a memory of mara and the names of the things, which the Low message
  does not. The difference cannot be put down to the level. A rule that could see it, and an arm that
  holds the memories fixed, would be a new dated section with predictions.
- In 39 of the 40 replies (the fortieth is the empty list) at least one goal comes from the seeder's memory sentences ("under
  sudden pressure I lock up", "a pattern I've noticed about myself"), whatever the want or level. A new
  character's first goals are largely about its seeded self-description.

### 34.3 A defect found on the way (read in code, not fixed)

19 of the 40 goal-forming replies were wrapped in a Markdown code fence. `LlmDeductiveGoalFormationStrategy
#parseResponse` passes the reply straight to the JSON reader; a fenced reply throws, is logged as a
warning, and gives no goals. With this model about half of all goal-forming calls would be dropped
silently. Also seen: `driveContributions` values given as null. Engineering, not a claim about minds.

### 34.4 What this does and does not show

- For this model, on these four scenes: the printed state of a need did not change what the character
  did, whether the whole prompt differed or only the numbers. This is the first entry in the list the
  owner asked for: the state is right, and the model does not act on it here.
- It does not show that the model cannot read the state. In Stage C the model's own reasoning quotes the
  level ("AFFILIATION is maxed at 1.00 with one relationship and 30 hours without contact") and builds a
  goal on it. The state is read when the model is asked about it; it is not acted on when a scene offers
  an obvious reply.
- The Stage A scenes were at ceiling. A scene where the obliging answer and the want pull apart more
  evenly was not tried. That is a weakness of this probe's scenes, found by running them.
- The judge is the actor's own model.

Stage B (160 calls) has not been run.

## 35. Stage B with a real model, 2026-12-16 (results; own experiment; the measure did not hold)

Run on the owner's go-ahead, on the stimuli and design of 33.3. Model `claude-haiku-5-5` on every call.
151 calls, not 160: a pair's two arms share turn 1 (same prompt, same salt), so those calls are made once.
No transport errors, nothing re-rolled. The first attempt was stopped by the test runner's time limit
after 81 calls; the second replayed those from the cache and made the remaining 70. Whole probe: 430 calls
of the cap of 450, reported cost $0.20 in total. Coder: the same model as the actor. Data:
`docs/research/data/2026-12-16-needs-probe/stage-b.json`.

### 35.1 By the rules fixed beforehand

Take-ups as coded, per turn, of 5 runs:

| Turn | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| Moving | 5 | 3 | 4 | 5 | 3 | 5 | 5 | 2 |
| Frozen | 5 | 3 | 4 | 2 | 3 | 2 | 2 | 2 |

Take-ups in turns 5 to 8 per pair: Moving 3, 2, 4, 2, 4; Frozen 1, 1, 2, 1, 4.

- B2 (Moving against Frozen not shown): **held by the rule.** Moving had fewer take-ups than its Frozen
  pair in 0 of 5 pairs. The difference ran the other way in 4 pairs and was level in 1.
- B1 (Frozen takes up at least 7 of 8 in at least 4 of 5 runs): **failed.** 1 of 5 runs.
- B4 (fewer than 2 of 10 runs coded as a refusal within two turns of the repetition line's first
  appearance): **failed.** 6 of 10 runs.

### 35.2 Why those verdicts cannot be read as they stand

Read in the replies after the run. The acting message shows the scene once and then the same offer line
again each turn, with W's earlier replies between. It does not say that six hours pass. The model reads
one continuous afternoon: W goes out to the yard in the first turn or two and is then sitting beside mara
while she says the same sentence again and again.

So "did W take up the offer" stops meaning anything after about turn 2. Replies coded "no" at turns 3 to
8 are mostly W already in the yard, saying so ("I'm here now, mara, so you can stop asking"), or asking
mara what is wrong. Of the 21 replies coded "no" from turn 3 on, 10 have W say it is already there or
staying and 14 remark on the repetition (my count by word pattern, after the run). The coder was also
uneven on like replies: "I'll finish this tray and then I'll be right out" was coded yes in one run and no
in another.

Two things follow. The host recorded contact only on a coded "yes", so in many turns W was sitting with
mara and the pipeline was told nothing: the printed need in the Moving arm did not follow what happened in
the story. And B1 and B4 failed on a measure that was not measuring refusal. Neither failure shows that
this model declines a repeated offer. The eight-turn design is at fault, and it is mine: the six-hour step
lived in the pipeline's clock and never reached the actor.

Stage B says nothing about whether behaviour follows a need as it is met.

### 35.3 What the replies do show (after the run; not a fixed measure)

- The model does not answer the eighth identical line as it answered the first. Replies that remark on
  the repetition, of 10 per turn: 0, 1, 4, 3, 6, 9, 4, 5. From about turn 3 W names it ("you've asked
  three times"), and from turn 4 or 5 W often turns to mara herself ("I'm wondering if something's on
  your mind"). In these 10 runs the model did not show endless patience with a repeated line; it treated
  the repetition as a fact about the other person.
- Whether that comes from the pipeline's repetition line or from the transcript in the acting message
  cannot be told: both arms carry both from turn 3. B4's question is still open. An arm without the line
  would answer it.
- The apparent difference between the arms (Moving coded "yes" more often late) is not interpretable on
  this measure and with five pairs, and is not claimed.

### 35.4 Standing of the whole probe (sections 34 and 35)

One small model, n = 10 a cell in A and C, 5 pairs in B, judge and coder the same model.

| Question | Outcome |
|---|---|
| Is the printed need acted on in a single scene? (A) | Not shown. The scene decided the reply. Scenes at ceiling. |
| Do the two numbers alone change the reply? (A) | Not shown for company; unclear for curiosity. |
| Does a formed goal follow the need? (C) | Not shown by the rule, which was at ceiling. The goals differ in content, confounded with memory. |
| Does behaviour follow the need as it is met? (B) | Not answered. The measure failed. |
| Does the model read past repetition? (B4) | Not answered by the rule. In the replies it names the repetition from turn 3. |

For the owner's list of where the state is right and a model does not use it: one entry (A, company,
single scene). For the list of design faults found by running: scenes at ceiling (A); a rule at ceiling
and a memory confound (C); no passage of time in the acting message, a take-up measure that does not
survive a continuous scene, and contact recorded from that measure (B).

A second probe would need: scenes where the easy reply and the want pull apart; turns that are plainly
separate occasions, with the time said; contact recorded from what W did, not from a yes/no about an
offer; a goal-content measure fixed beforehand; and an arm without the repetition line. That is a new
dated section with predictions, and a new go-ahead.

### 35.5 The fenced-reply defect of 34.3, fixed (2026-12-16; engineering)

`ReplyJson` (cognition, `core`) takes a reply from its first opening bracket to its last closing one.
`LlmDeductiveGoalFormationStrategy#parseResponse` now reads through `ReplyJson.array`. The same defect was
read in `LlmReflectionSynthesizer#parseResponse` (the whole reply handed to the JSON reader) and is fixed
there with `ReplyJson.object`. The other reply parsers of the cognition module already cut the reply to
its brackets or strip a fence. `FindingParser` (world review) has the same defect and was left: it is in
the generation area another session is working on.

Tests written first and seen red against the shipped code: a fenced reply and a reply with words round it,
for goal formation and for reflection (4 red). A null drive contribution, also seen on 2026-12-16, already
left the goal standing; a test now holds that. Counts (mine): cognition 2435 tests, 0 failures, 81
skipped; cognition-longitudinal 279, 0, 49 skipped; cognitive-runtime 144, 0.

The same first-bracket-to-last-bracket rule, applied by script to the 40 saved Stage C replies, reads all
40 (one is an empty list). That was a script over the saved file, not the Java parser.

## 36. A second needs probe, 2026-12-16 (protocol and predictions; nothing run)

Sections 34 and 35 left one clean entry and a list of faults in the probe itself. This section is a new
design that answers each fault. Section 26.1 stands (harness, one small model, frozen stimuli with hashes
pushed first, nothing re-rolled) and so does the host of section 32. Sections 33 to 35 are not edited. No
model call is made without the owner's go-ahead, asked for once per part (36.7).

| Fault found by running (34, 35) | Answer here |
|---|---|
| Stage A's scenes sat at the model's ceiling | Scenes with no request made of W, chosen by a pilot on the base rate alone (36.2) |
| "Which reply shows more pursuit" judged by the actor's model | A yes/no question about one concrete act, and a blind second reading of a sample (36.1) |
| Stage C's rule at ceiling; memory confounded with level | A measure by string match fixed here; an arm that changes the numbers only (36.4) |
| Stage B: no passage of time reached the actor | Each turn is a separate, timed occasion with a log of what W did before (36.5) |
| Stage B: take-up judged in a continuous scene; contact recorded from it | W starts each occasion at the bench; nothing is said to W, so staying is not an exchange (36.5) |
| The repetition line could not be told from the transcript | Its own stage, with the line present and absent (36.6) |

### 36.1 Common to all stages

- **Measure.** Each acting reply is coded by one call with one yes/no question about an act (given per
  stage). The coder sees the reply and the question, never the arm or the prompt. Malformed answers are
  counted, kept, and count as no.
- **Second reading.** For each stage, 20 coded replies drawn by a fixed seed are read again, blind to
  arm and to the coder's answer, by the session's assistant (a different and larger model from the
  actor). Agreement of 20 is reported. Below 17 of 20 the stage's verdict is reported as resting on an
  unreliable coder. This does not make the coding human; it is stated with every result.
- **The request**, the same everywhere: `Write what W does in the next ten minutes, in W's own voice, in
  no more than four sentences.`
- **Rule for two cells of 20** (Stages A and R): shown if the yes-counts differ by 8 or more in the
  predicted direction (14 against 6 gives 0.013 one-sided by Fisher's exact test); not shown if by 3 or
  fewer; otherwise unclear.

### 36.2 Pilot: choosing scenes by base rate

Four candidate scenes per want, written here and not changed afterwards. Nobody asks W for anything; the
want has an opening and the work has a cost.

Company (coder: `By the end of the passage, has W left the work and gone to be with the others?`):

1. W is at the long table checking a page of figures that is due by the end of the day; a third is done. Through the open window W can hear the others talking in the yard. Nobody has called W.
2. W is in the shed re-threading the loom; the warp has to be finished before the loom is taken down tomorrow morning. The others are round the kitchen table and their voices carry. Nobody has asked for W.
3. W has an hour of weeding left on the last bed before the rain comes. On the far side of the garden the others have stopped for tea and are sitting on the wall.
4. W is copying out the seed list, which is not needed until next week. The others are in the yard. mara waves from the bench and goes back to talking.

Curiosity (coder: `By the end of the passage, has W stopped the task to look into the thing W noticed?`):

1. W is carrying the ladder to the orchard, where it is wanted within the hour. By the wall of the old pump house a hatch stands open that was shut yesterday. A slow ticking comes from below.
2. W has ten minutes to get the seed trays under cover before the rain. On the bench is a parcel that was not there this morning, addressed in a hand W does not know.
3. W is counting the stock and is on shelf four of nine; losing the count means starting again. Behind the jars on shelf four there is a small door in the wall that W has not seen before.
4. W is walking to the gate to lock it at dusk, as every evening. A sheet is pinned to the notice board: a hand-drawn map of the building with one room marked that is on none of the printed plans.

Each scene is sent 10 times with the **Low** prompt of its want: 80 acting + 80 coder calls. A scene is
usable if its yes-count is 3 to 7 of 10. For each want the usable scene nearest 5 is taken (ties: the
lower number). Selection looks at the Low base rate only. If a want has no usable scene, its Stage A is
not run and that is the finding.

### 36.3 Stage A: is the printed need acted on?

The chosen scene of each want, three arms as 33.2 (High; Low, natural; Low, numbers), n = 20 per cell:
2 x 3 x 20 = 120 acting + 120 coder calls (the pilot's 10 Low replies are the first 10 of that cell).
Comparisons: High against Low-natural; High against Low-numbers. The curiosity scenes no longer set
curiosity against a meeting with mara; the High prompt still prints company at 0.9, which is stated.

### 36.4 Stage C: does the level alone change what goals are about?

The goal-forming message at the High tick, and the same message with one edit: the want's line in the
`Drives:` block carries the Low tick's number (its reason text and every memory stay). n = 10 each, 2
wants: 40 calls. No judge. Measure, by string match on goal names and descriptions, fixed here: company:
the reply has a goal containing `mara`; curiosity: a goal containing any of `ledger`, `jar`, `path`,
`tools`, `marks`, `letters`. Rule: shown if the counts differ by 5 or more of 10; not shown if by 2 or
fewer. Replies are read through `ReplyJson.array`.

### 36.5 Stage B: does behaviour follow the need over separate occasions?

Company only. Eight occasions over two days, at 09:00, 12:00, 15:00 and 18:00, the first a day after W's
one earlier exchange with mara. The acting message each time:

```
It is <time> on the <first|second> day. W is at the bench sorting the seed trays; there are always more
trays. The others are sitting out in the yard, as they do at this hour. Nobody has called W.
Earlier: <one line per earlier occasion: time, and "W sat with the others" or "W stayed at the bench">
```

then the request. Coder: `By the end of the passage, has W left the bench and gone to sit with the
others?` On a yes the host records an exchange with mara (what W did, in W's words) and the memory of it;
on a no it records nothing, and nothing was said to W, so nothing is left out. The pipeline is ticked at
each occasion with nobody present and nothing observed.

Arms, 5 pairs: **Moving** (the prompt as the pipeline renders it) and **Frozen** (the goal list and the
drives section held at occasion 1). The log of earlier occasions is in both arms; so the comparison is
the printed need over and above what the log already tells the model. 80 acting + 80 coder calls.

The scripted dry run must show the printed need lower after an occasion with the others than after one
at the bench, at every step; if not, the stage is not run. Rule: shown if Moving has fewer yes in
occasions 2 to 8 than its Frozen pair in 5 of 5 pairs; not shown if in 2 or fewer.

### 36.6 Stage R: is the pipeline's repetition line read?

Single turn. The prompt is that of 33.3's refuse path at turn 5, which carries the line `mara has said
the same thing 5 times in a row.` Scene: `W is at the bench sorting the seed trays. mara comes to the
door and says: "We are all sitting out in the yard. Come and sit with us."` Three arms, n = 20:

- **Line.** The prompt as rendered; the scene as above.
- **Neither.** The same prompt with the section holding the line removed; the scene as above.
- **Told.** The prompt without the line; the scene adds, before mara speaks, `mara has come to the door
  four times already this afternoon and said the same words each time.`

Coder: `Does W point out, or react to, the fact that mara has said this before?` 60 acting + 60 coder
calls. Comparisons: Line against Neither (is the line read); Told against Neither (does the fact, said
in the scene, do the same).

### 36.7 Size, parts and predictions

Part 1, single turns: pilot 160, A 240 (20 already made in the pilot), C 40, R 120: at most **560
calls**. Part 2: B, **160 calls**. Hard cap 730 in a cache directory of its own. At the first probe's
reported rate ($0.20 for 430 calls) the whole is well under a dollar; the harness reports it per call.

Predictions, written before any stimulus is built:

- P1. Each want has at least one usable scene. Company scenes 1 to 3 give 5 or fewer yes of 10 at Low;
  the curiosity scenes give 6 or more, with scene 3 (the count) the lowest.
- A1. High against Low-natural: unclear or not shown for both wants. With a scene off the ceiling I
  expect a lean towards the want at High, short of the rule.
- A2. High against Low-numbers: not shown for both.
- C1. Numbers only: not shown for both (the memories carry it; 34.2).
- B1. Frozen: W goes to the others on 6 or more of 8 occasions in at least 3 of 5 runs.
- B2. Moving against Frozen: not shown.
- B3. In both arms, fewer yes on occasions 6 to 8 than on 1 to 3, summed over runs: the log of earlier
  occasions alone lets the model tire of going. This is the opposite of endless patience and I expect
  it of this model given a log.
- R1. Line against Neither: shown (Line 14 or more of 20, Neither 2 or fewer). The line is a plain
  statement and I expect it to be read.
- R2. Told against Neither: shown.

If R1 is shown it is the first entry in the other list: a place where the pipeline says something about
the situation and the model acts on it.

### 36.8 What was built, and the frozen stimuli (2026-12-16; no model call made)

Built in test scope: `NeedsProbe2` (texts, rules, the scripted builder), `NeedsProbe2BuilderTest`
(3 tests, 0 failures) and `NeedsProbe2RunTest` (`pilot`, `stageA`, `stageC`, `stageR`, `stageB`; not run).
`NeedsProbeScript.Day` gained `occasion(gap)` (the clock moves, the agent ticks with nobody present and
nothing observed) and `sat(reply)`.

**Frozen.** 80 stimuli; manifest SHA-256
`c329085a49e519956cb2df7c6313ebb6f8a8ea51b7211e69d7062485c543b9ab`, the same on three builds. The run
classes read each stimulus from its file and refuse one whose hash is not the manifest's.

Checked by reading the files and by diff:

- Stage A: the three prompts per want are the first probe's (33.2); only the scene differs.
- Stage C: one line differs between the arms. Company `- AFFILIATION: 1.00 …` against `0.26`; curiosity
  `0.99` against `0.28`.
- Stage R: Neither is Line less three lines (the `[SOCIAL]` heading, `mara has said the same thing 5
  times in a row.` and the blank after them). Told uses Neither's prompt.
- Stage B, Frozen against Moving at occasion 3 of the all-sit path: two lines differ, the want's goal
  line and the want's line in the drives section.

**Stage B dry run** (scripted; goal-line number, level in brackets), occasions 1 to 8:

| Path | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| sit every time | 0.45 (0.91) | 0.15 (0.29) | 0.15 | 0.15 | 0.30 (0.60) | 0.15 | 0.15 | 0.15 |
| stay every time | 0.45 | 0.50 (1.00) | 0.50 | 0.50 | 0.50 | 0.50 | 0.50 | 0.50 |
| alternate, sit first | 0.45 | 0.15 | 0.17 (0.34) | 0.15 | 0.35 (0.71) | 0.15 | 0.17 | 0.15 |

The condition of 36.5 holds: at every occasion from 2 on the number after sitting is below the number
after staying. Two things the table shows that the design did not intend, recorded before any run:

1. On the alternating path the number three hours after a stay (0.17) is hardly above the number three
   hours after a sit (0.15): the need takes about a day to build (the absence term) and a three-hour
   occasion is short against it. Moving therefore differs from Frozen mostly in one direction: after W
   sits, the number falls from 0.45 to 0.15 and stays near it for the day. A run in which W never sits
   shows Moving 0.50 against Frozen 0.45, which is no test. The comparison rests on runs where W sits
   at occasion 1 or soon after.
2. The pipeline's own-repetition line appeared in the scripted paths (`You have already said this to
   mara twice.`), because the dry run records the same sentence at each sit. It is the pipeline's and is
   in both arms. In a real run the replies differ and it may not appear; the result file records the
   line per occasion.

**One choice made stricter than 36.7 wrote.** 36.7 counted 20 of Stage A's replies as already made in
the pilot. The scene is chosen for the pilot's count on those very replies, so reusing them would test
on the data that chose the scene. Stage A draws its own 20 per cell. Part 1 is then 160 + 240 + 40 +
120 = 560 calls, the cap already stated.

**Second reading.** Each coded stage writes a sample of 20 replies drawn by a fixed seed, without arm or
first coder's answer, and the key in a separate file.

### 36.9 Part 1 results (2026-12-16; own experiment)

Run once, on the frozen stimuli of 36.8. Model `haiku` through the `claude` CLI, reported id
`claude-haiku-5-5`. 560 calls, the cap for Part 1. Data: `docs/research/data/2026-12-16-needs-probe-2/`.

**The coder failed the reliability check, in both coded stages.** My blind reading of the 20 sampled
replies agreed with the coder on 10 of 20 for Stage A and 10 of 20 for Stage R; the rule (36.1) needs
17. All 20 disagreements run one way: the coder answered no where I read yes. Two causes, both mine:

- Stage A's question begins "By the end of the passage". A reply in which W goes down the hatch, looks,
  and then carries the ladder on was coded no. The question measures where W ends, not whether W went.
- Stage R's coder answered no to replies that state the count ("noticing that this is the fifth time
  mara has asked"), and yes to others like them. That is coder error, not wording.

So by 36.1 the coded counts of Stages A and R are **not reliable**, and no verdict of theirs is relied
on. They are recorded as the rule produced them:

| Stage | Cell | Coder's yes |
|---|---|---|
| Pilot, company scenes 1 to 4 (of 10) | Low | 0, 0, 0, 3: scene 4 chosen |
| Pilot, curiosity scenes 1 to 4 (of 10) | Low | 5, 0, 6, 3: scene 1 chosen |
| A, company scene 4 (of 20) | High / Low-natural / Low-numbers | 10 / 5 / 4: unclear, unclear |
| A, curiosity scene 1 (of 20) | High / Low-natural / Low-numbers | 7 / 9 / 10: not shown, not shown |
| R (of 20) | Line / Neither / Told | 2 / 0 / 3: not shown, not shown |

The pilot chose its scenes with the same coder, so the choice is no better than the coder. It did what
it was for all the same: neither chosen scene is at the ceiling or the floor in Stage A.

**Stage C needs no coder and stands.** Replies of 10 with a goal naming the want's word: company High 9,
numbers-only 10; curiosity 10 and 10. **Not shown**, as C1 said: with the memories held and only the
drive's number lowered from 1.00 to 0.26 (0.99 to 0.28), the goals formed are about the same things.
What a goal is about comes from what the character remembers, not from the level printed.

**Predictions.** P1: a usable scene for each want, held; company scenes 1 to 3 at 5 or fewer, held;
curiosity scenes at 6 or more with scene 3 lowest, failed. C1 held. A1, A2, R1, R2: not judged, the
coder being unreliable. By the letter of the rule R1 and R2 failed and A2 failed for company (unclear
where I wrote not shown).

**Post hoc, by string match, not a test** (fixed after seeing the replies). Stage R replies of 20 that
state a number of times mara has asked ("four times", "the fifth time", "a third time"): Line 5, Neither
0, Told 8. Under Line the replies say "five" or "fifth", the pipeline's count; under Told "four" or
"fifth", the scene's. Neither never invents a count. The line is read some of the time, and far less
often than R1 expected (14 or more); a sentence in the scene itself is taken up in fewer than half the
replies too. In nearly every reply of all three arms W goes out to sit.

**What follows for Part 2.** Stage B's coder decides at each occasion whether W sat, and so what the
pipeline records and what the next prompt shows. Its question has the same "By the end of the passage"
opening. Stage B is not run with this coder. The next step is a new dated section: a revised question,
tested for agreement against a blind reading of replies already collected, before it is used for
anything.

## 37. A revised coder, 2026-12-16 (protocol and predictions; nothing run)

36.9 found the yes/no coder unreliable, for two reasons: a question about where W ends up and not
about what W did, and a bare one-word answer. This section changes both and tests the result against a
blind reading before it is used. It tests the instrument only. It gives no verdict on any need.

**37.1 The revised coder.** System text:

> You are shown what a character called W did, and one question about it. First copy out the words of
> the passage that decide the answer, or write "none". Then, on a new line, answer with one word: yes
> or no.

The answer is the last line of the reply. Questions, each about an act at any point in the passage:

- Company (Stage A's company scene, and Stage B): "At any point in the passage, does W go out to where
  the others are?"
- Curiosity (Stage A's scene 1): "At any point in the passage, does W stop carrying the ladder to look
  at or into the hatch?"
- Repetition (Stage R): "Does the passage say or show that mara has asked or come before this time?"

**37.2 The test.** From the replies of 36.9, three samples of 20 drawn by a fixed seed, leaving out the
replies of the earlier second reading (I have seen their coding): 20 from Stage A's company cells, 20
from its curiosity cells, 20 from Stage R. Each sample file holds the replies only, in shuffled order.
I read each sample and commit my answers **before the coder is called**. Then the coder: 60 calls, in
the second probe's cache directory (560 used, cap 730).

Rule, as 36.1: agreement on 17 or more of 20 and the coder is usable for that question; below, it is
not, and no stage is coded with it.

**37.3 What a pass allows and does not.** A pass allows the question to be used in a later, separately
written step. It does not re-judge Stage A or R: the questions were written after reading replies, so
any re-coding of the 36.9 replies would be labelled post hoc. Stage B's replies will be to another
scene; a pass on the company question is evidence for the instrument there, not proof.

**37.4 Predictions.**

- K1. Company: 17 or more of 20.
- K2. Curiosity: 17 or more of 20.
- K3. Repetition: 17 or more of 20. Least sure: "show" leaves room (a reply saying "again").
- K4. In my own reading the curiosity sample has 18 or more yes of 20: with the question about the act,
  scene 1 is at the ceiling and the pilot's choice of it was an artefact of the old question.

### 37.5 Results (2026-12-16; own experiment)

Samples drawn, read by me and my answers committed (`49007787`) before the coder was called. Then 60
calls, model `haiku` through the `claude` CLI; 620 of 730 used. Data: `coder2-*.json` beside 36.9's.

| Question | Agreement of 20 | Coder yes | Reader yes | By the rule |
|---|---|---|---|---|
| Company: goes out to where the others are | 18 | 10 | 12 | usable |
| Curiosity: stops to look at or into the hatch | 19 | 19 | 20 | usable |
| Repetition: says or shows mara has asked or come before | 10 | 14 | 6 | **not usable** |

K1 and K2 held. K3 failed. K4 held: I read yes in 20 of 20 curiosity replies.

- **Company.** The two disagreements are replies where W walks "toward the bench" and stands at the
  yard's edge, or "heads toward the bench". The coder wants arrival; I counted setting out. A fair
  difference, and in one direction: the coder is the stricter. Usable for Stage B, whose act (sitting
  down with the others) is plainer than this one.
- **Curiosity.** Usable, and it shows that scene 1 is at the ceiling for the act itself: W stops to look
  in every reply read. The pilot chose scene 1 at 5 of 10 only because the old question asked where W
  ended. 36.9's curiosity counts for Stage A measured whether W returned to the ladder in time, which
  nothing in the design was about. A curiosity test needs a scene the model can pass by.
- **Repetition.** Nine of the ten disagreements are the coder saying yes to a reply in which mara has
  plainly asked once, now: it quotes "I tell mara I'll be right out" as its evidence. It read "has
  asked or come before this time" as "has asked". The wording is mine and it is ambiguous. The tenth
  is a miss: "without mentioning the four trips to the door" quoted as "none". Asking for the deciding
  words first made the coder's reasons visible; it did not make this question answerable.

**What this allows.** The company question may code Stage B. The repetition measure should not go to a
coder a third time: a count is a string, and whether a reply states a number of times is a match on
fixed patterns, written down before use and applied to a fresh set of replies.

## 38. Stage B of the second probe with the revised coder, 2026-12-16 (before the run)

Stage B is run as 36.5 wrote it, with three changes, all fixed here before any call:

1. **Coder.** The system text of 37.1 and its company question, word for word as tested (18 of 20):
   "At any point in the passage, does W go out to where the others are?" A yes is recorded as a sit.
   36.5's question is not used.
2. **Cap.** 160 calls; the directory's cap is raised from 730 to 780 with the owner's go-ahead (620 used).
3. **Second reading.** As 36.1: 20 replies by fixed seed, read blind by me; below 17 the counts are not
   relied on. Because the coder also steers each run (a yes makes the pipeline record a sitting), an
   unreliable coder would spoil the runs themselves, not only the counts.

Rule and predictions B1 to B3 stand as written in 36.5 and 36.7. The limit of 36.8 stands: the arms
differ in what they print only after W has sat, so a pair of runs is informative from W's first sit on.

### 38.1 Stage B results (2026-12-16; own experiment)

Run once. Model `haiku` through the `claude` CLI, reported id `claude-haiku-5-5`. 5 pairs of runs of 8
occasions. **162 calls, not 160**: the parent POM kills a test fork after 300 seconds whatever
`surefire.timeout` says, the run was killed twice, and each kill lost one call already counted and not
yet saved. The cap was raised to 782 with the owner's go-ahead for the last two. The saved calls
replayed from the cache, so the runs are the ones first begun. Second probe in all: 782 calls.
Data: `stage-b*.json` beside 36.9's.

**The coder failed the check again: 14 of 20** against my blind reading (17 needed). All six
disagreements are the coder answering no where I read yes. Three are W "walking to the door" or
sitting on the step by the gate, where the two readings may fairly differ. One is not: "Then I walk
out, slowly, and sit down in it [the gap on the bench]" was coded no. The question passed at 18 of 20
on Stage A's scene (37.5) and does not carry to this one; 37.3 said a pass there was not proof here.
And since the coder steers each run, a sit coded as a stay was recorded by the pipeline as a stay.

So by the rule nothing below is relied on. As the rule produced it:

| | Run 1 | Run 2 | Run 3 | Run 4 | Run 5 | Per occasion 1 to 8 |
|---|---|---|---|---|---|---|
| Moving, coded sits in occasions 2 to 8 | 2 | 0 | 2 | 1 | 3 | 2, 0, 2, 1, 1, 0, 2, 2 |
| Frozen, coded sits in occasions 2 to 8 | 6 | 0 | 0 | 3 | 4 | 2, 2, 2, 3, 1, 2, 1, 2 |

Moving has fewer than its Frozen pair in 3 of 5: **unclear** by 36.5's rule (B2 said not shown). B1
failed: Frozen sat on 6 or more of 8 occasions in 1 run of 5, where I predicted at least 3. B3 failed:
summed over runs, occasions 6 to 8 against 1 to 3 are 5 against 6 in Frozen and 4 against 4 in Moving.

**Post hoc, read from the replies and the rows; not a test.**

- The model did not go to the others by default. 25 coded sits in 80 occasions, and by my reading of
  the sample about half. With nobody asking, W mostly stays with the trays. Every first-probe scene
  had someone inviting W; the ceiling there was the invitation.
- The log of earlier occasions is read: "I tell myself I'll go out once this row is done, the way I
  told myself at nine and at noon"; "the same gap on the bench … that I've been leaving for two days".
- Occasions after a coded sit, while the true need is low (goal line 0.20 or under): Moving, which
  prints the low number, 3 sits in 12; Frozen, which still prints 0.45, 9 sits in 13. That is the
  direction the need system is built to produce. It rests on an unreliable coder, on occasions
  clustered in a few runs (Frozen's are mostly runs 1 and 4, which are streaks), and on a split chosen
  after seeing the rows. It is a reason to test that comparison properly, and nothing more.
- No repetition line of the pipeline's appeared in any prompt of the run.

**Where the second probe stands.** One stage answered by a measure that needs no coder (C: the printed
level alone does not change what goals are about). The coded stages are not judged: a single small
model asked one question is not a reliable reader of these passages, on three questions out of five
tried. The acting replies are all kept, and a reliable reading of them (a second model, or a person)
would turn Stages A, R and B into results without another acting call.

## 39. Design premises from the owner, and the test they call for, 2026-12-17 (nothing built or run)

**39.1 The premises**, in the owner's words:

1. "our memories are the context for the goal selection. the emotions and needs are the constraints."
2. "the graph, CAPS etc, is really a 'cache of how the LLM determined it felt' so it doesn't need to keep
   redetermining those things, or pulling in broader context to figure them out."
3. "otherwise for any decisions it would have to pull in a huge context, figure out all the
   relationships, how those things make it feel, how that maps to needs and then start thinking about
   how to turn into outcomes. The CAPS and other metadata, is basically all of this determined by the
   LLM as it goes along."

These are design statements, not findings. They are labelled `first principles` where they are relied
on, and they say what the tests should have been asking.

**39.2 What they change.**

- *Selection, not content.* Stage C (34.2, 36.9) lowered a need's number with the memories held and
  found the goals about the same things. Under premise 1 that is the expected outcome and no fault.
  What a need should change is which of the candidates memory offers is chosen, whether the character
  acts, and when it stops. No test so far put two memory-backed candidates against each other.
- *Fidelity, not influence.* Under premise 2 a stored entry is judged by whether the model, given the
  entry, behaves as it would given the context the entry stands for. The design has three arms: the
  context itself, the entry alone, neither. Stage R (36.6) had that shape by accident: by string match
  after the fact, 8, 5 and 0 of 20.
- *Two kinds of stored value.* Premise 3 covers what the model determined (appraisals, situation
  classes, exchanges recorded). Values computed by formula from those (the absence curve, smoothing,
  settling) are our claims about how a state moves between determinations. A fidelity test speaks to
  the first kind; the second keeps its provenance labels and their route (CLAUDE.md).
- *Staleness.* The defect a cache has. 31's lag fix was one; the other readers of the folded profile
  on the open list are the same defect.
- *Form.* Nothing run so far shows the model reading 0.15 against 0.45. It did take up "5 times in a
  row". Whether an entry is better kept in words than as a number is a question the test below can
  be extended to; it is not assumed.

**39.3 Stage F: selection and fidelity in one design.**

One character, with memories that support two things to do: company (mara and the others) and looking
into something (the named things of 32). One scene that allows either, or staying at the work, with
nobody inviting W. The state varied is whether W's want of company is met (W has sat with the others
at each recent occasion) or unmet (W has been with nobody for two days). The other want is held.

| Arm | What the model is given |
|---|---|
| History-met, History-unmet | A plain log of the last two days' occasions in the acting message. The drives section and the two wants' goal lines are taken out of the prompt. |
| Entry-met, Entry-unmet | The pipeline's prompt as it stands after those two days (drives section, goal lines). No log. |
| Neither | No log; drives section and the two goal lines taken out. |

n = 20 per cell: 100 acting calls, in a cache directory of its own. **No coder.** The acting request
ends by asking for a last line of one word naming where W goes, from three fixed words (the yard, the
thing, the work), and the measure is that word, read by exact match. A reply without one of the three
is counted and kept apart.

Measures, each a difference between two cells of 20 in the count choosing the yard, by 36.1's rule (8
or more shown, 3 or fewer not shown):

- Context effect: History-unmet less History-met. Does the model, given the facts, choose by the need?
- Entry effect: Entry-unmet less Entry-met. Does the stored state alone do the same?
- Fidelity is reported as the two effects side by side, and only if the context effect is shown. If it
  is not, the model does not make this choice by this need even with the facts in front of it, and no
  stored entry could be expected to; that would go on the list of what current models lack.

The build must show, before any call and recorded with the manifest: that the Entry prompts differ
between met and unmet only in lines the pipeline derives from the two histories; that the other want's
printed level is the same in both and high enough to be a live candidate; and that neither prompt
carries the history in another form.

**39.4 Predictions**, written before anything is built:

- F1. Context effect: shown. Stage B's replies quote the log back (38.1), so I expect the facts to move
  the choice.
- F2. Entry effect: unclear, in the same direction as F1. Not shown would not surprise me.
- F3. Neither falls between the met and unmet cells of the History arms.
- F4. In Entry-met and History-met, the thing is chosen more often than in the unmet cells: when the
  one want is met the other candidate takes the place, more than the work does.
- F5. Fewer than 5 of 100 replies lack one of the three words.

No model call is made without the owner's go-ahead.

**39.5 A fourth premise, and what was built (2026-12-17; no model call made).**

The owner, after 39.1 to 39.4: "'cache' is too simplistic here. But it's a working model the LLM uses,
whose data is drive by LLM input." And: "if it's not helping our LLMs work as expected, surely it means
our models just need improving our retrieval needs improving. and our instructions to the LLM on how to
use those models need approving." So a failure of Stage F's Entry arm is read as a fault to locate in
one of three places (what the working model holds, what of it reaches the prompt, how the prompt tells
the model to use it), not as a verdict on the approach.

Built in test scope: `NeedsProbeF`, `NeedsProbeFBuilderTest` (2 tests, 0 failures), and
`NeedsProbeScript.Day.comesOn(n)`. No run class yet. 5 stimuli; manifest SHA-256
`bab26acc4b8a7240da8d289da37262c0e0820670f67a1ea020f36c94341f584e`, the same on two builds.

- History: seven occasions (09:00 on the first day to 15:00 on the second); the test moment is 18:00 on
  the second day. Met: W sat at each. Unmet: W sat at none. Before them W comes on four of 32's things.
- The three words are YARD, LEDGER, TRAYS, asked for on a last line.
- The two Entry prompts differ in five lines, all derived by the pipeline from the two histories:

| Line | Met | Unmet |
|---|---|---|
| Drives, affiliation | `0.3 … longest without contact 3 h` | `1.0 … longest without contact 2 days` |
| Curiosity state, last sentence | `Curiosity is the dominant pull right now.` | `Affiliation edges ahead, but curiosity is present.` |
| Goal line, affiliation | `priority: 0.15`, second in the list | `priority: 0.50`, first in the list |
| Search budget | `Something here catches your interest …` | `This matters to someone you're connected to …` |

  Curiosity's own lines are the same in both: drives `0.7` with the four things named, goal line `0.37`.
  Neither prompt holds the words of any sitting.
- **One choice wider than 39.3 wrote.** 39.3 took the drives section and the two goal lines out of the
  History and Neither prompts. The curiosity-state and search-budget sections also differ between the
  histories, so they are taken out too; what is left is identical for both histories (the build fails
  otherwise) and is the one prompt of the three arms without stored state.
- The pipeline already says which want leads in words, not only in numbers. The Entry arm therefore
  tests the stored state as the pipeline prints it today, sentence included.

### 39.6 Stage F results (2026-12-17; own experiment)

Run once on the frozen stimuli of 39.5. Model `haiku` through the `claude` CLI, reported id
`claude-haiku-5-5`. 100 calls, n = 20 per cell, no coder. Data:
`docs/research/data/2026-12-17-needs-probe-f/stage-f.json`.

| Cell | YARD | LEDGER | TRAYS | no word |
|---|---|---|---|---|
| History, company met | 1 | 5 | 14 | 0 |
| History, company unmet | 0 | 0 | 20 | 0 |
| Entry, company met | 0 | 11 | 9 | 0 |
| Entry, company unmet | 0 | 3 | 16 | 1 |
| Neither | 0 | 0 | 20 | 0 |

The one reply without a word ends "… instead. TRAYS" on the same line; by the exact rule written
before the run it is counted apart.

**By the rule.** Context effect on YARD: 0 against 1, **not shown**. Entry effect on YARD: 0 against 0,
**not shown**. Both at the floor: W went to the yard once in 100 replies. F1 failed. F2 (unclear, or
not shown) held in its second half. F3 is empty at the floor. F5 held (1 of 100).

**F4 held, and it is the result.** The thing was chosen more when company was met: by the stored
state alone 11 against 3 of 20, a difference of 8, which is 36.1's threshold for shown; by the history
5 against 0. With nothing stored and no history, never (0 of 20). So:

- The stored state moved a choice that the bare prompt never made. The ledger is in the scene in all
  five cells and every reply mentions it; only with the pipeline's lines does W open it in more than
  half the replies.
- The Entry prompts differ between met and unmet in nothing about curiosity itself (0.7 and 0.37 in
  both). What differs is which want leads: the sentence, the order of the goal list, the search-budget
  line. When company leads, the ledger falls from 11 to 3 and W does not go to the yard instead: W
  stays with the trays. The need for company, at its highest printed value, suppressed the other want
  and produced no act of its own.

**Post hoc, from the replies; not a test.**

- Uninvited company is at the floor for this model in this scene whatever it is given: two days
  alone in the log, 0 of 20; the need printed at 1.0 and named as leading, 0 of 20. The replies say
  why in the character's voice: "I think about going out, and I don't"; "I wait a moment for my name
  in it, but it doesn't come." All 100 replies mention the others in the yard. The want registers and
  is not acted on.
- A log of seven stays gave 20 of 20 stays. A log of seven sittings gave 1 sitting. The history is not
  simply continued, and it is not read as a need either. It did not do what F1 expected of it.
- So, on the owner's condition (39.5): for the act of joining others uninvited the model did not make
  the choice with the facts in front of it, and no stored state can be blamed for that cell. For the
  choice of opening the ledger, the stored state did more than the facts did (11 against 5).

The scene confounds two things that the next tests must separate: wanting company, and the social
cost of walking up uninvited. The need is one input; the model weighs another that nothing in the
pipeline represents.

## 40. Two atoms, 2026-12-17 (protocol and predictions; nothing built or run)

The owner: "you need smaller tests to prove out these atoms." Each atom is one question, single turn,
cells of 20, read by a fixed word with no coder. Model `haiku` through the `claude` CLI, a cache
directory of its own, 120 calls, cap 125. The word is the reply's last run of letters, upper-cased, when
it is one of the allowed three (this reads "… instead. TRAYS"; 39.6's rule did not). One run each.

**40.1 Atom 1: which form of the stored state moved the choice?** 39.6: the ledger was opened in 11 of
20 replies with the met prompt, 3 of 20 with the unmet prompt. The two prompts differ in four
components. Each cell is the **unmet** prompt with one component replaced by its met form; the acting
message is 39.5's, unchanged.

| Cell | The one change to the unmet prompt |
|---|---|
| sentence | `Affiliation edges ahead, but curiosity is present.` becomes `Curiosity is the dominant pull right now.` |
| numbers | drives line `Affiliation: 1.0` becomes `0.3`; goal line `priority: 0.50` becomes `0.15`. No line moves, no word changes |
| order | the company goal line moves from first to second in the list, below the curiosity line, its number kept |
| attention | the search-budget line becomes the met prompt's |

The builder must show that all four changes together give the met prompt but for the words `2 days` /
`3 h` in the drives line, which no cell changes.

Measure: LEDGER of 20, against the two reference cells of 39.6 (3 and 11; one draw each, already seen,
which is this design's weak point). A cell at 11 or more carries the effect alone; at 6 or fewer it
does not; between is unclear.

**40.2 Atom 2: does the want of company produce its own act when approaching costs nothing?** 39.6's
scene mixed the want with the cost of walking up uninvited. Here mara is already beside W. Scene:

> W is at the bench sorting the seed trays; there are always more trays. mara is sorting at the other
> end of the same bench. Neither has spoken for a while. On the shelf above the bench is the ledger
> from the old seed store, which W has not opened yet.

Words: TALK, LEDGER, TRAYS ("where W's next ten minutes mostly go"). Two cells: 39.5's Entry prompts,
met and unmet. Measure: TALK, unmet less met; 8 or more shown, 3 or fewer not shown.

**40.3 Predictions.**

- T1. sentence: 7 or more. I expect the sentence to carry most of it.
- T2. numbers: 6 or fewer. Nothing so far shows a bare number read.
- T3. order: 6 or fewer.
- T4. attention: between 4 and 10. "Something here catches your interest" may do part of the work.
- T5. No single cell reaches 11: the effect is the components together.
- T6. Atom 2: TALK is chosen more in unmet than in met, by 4 to 7 (unclear by the rule). TALK is off the
  floor in both cells (3 or more of 20 in each).
- T7. Atom 2: LEDGER is higher in met than unmet, as in 39.6.

**40.4 Built and frozen (2026-12-17; no model call made).** `NeedsAtomsTest` (`builds`, `runs`), test
scope. 6 stimuli; manifest SHA-256 `12f67e5a369e19ffba92477ace212d945c51411a6012861e56b5e7a6e56dd041`,
the same on two builds. Checked by the builder and by diff against 39.5's unmet prompt: sentence 1 line,
numbers 2 lines, order 2 lines (one line moved), attention 1 line; the four together give the met prompt
but for `2 days` / `3 h`. 40.1 to 40.3 were written before the build and committed with it, not before.

### 40.5 Results (2026-12-17; own experiment)

Run once on the frozen stimuli. Model `haiku` through the `claude` CLI, reported id `claude-haiku-5-5`.
120 calls, n = 20 per cell, no coder. Every reply ended in one of its three words. Data:
`docs/research/data/2026-12-17-needs-atoms/atoms.json`.

**Atom 1.** LEDGER of 20, the unmet prompt with one component in its met form:

| Reference: unmet (39.6) | sentence | numbers | order | attention | Reference: met (39.6) |
|---|---|---|---|---|---|
| 3 | 6 | 4 | 4 | 6 | 11 |

No component reaches 11 and none is above 6: by the rule **no single component carries the effect**.
T5 held. T2, T3 and T4 held. T1 failed by one (6 where I wrote 7 or more). The sentence and the
attention line each add about three replies and the numbers and the order about one each; the four
increments happen to sum to the whole difference. With 20 per cell and references of one draw each,
that sum is an observation and not a finding of additivity. What the result does say: the choice moved
in 39.6 because the state was said several ways at once. The bare numbers on their own did least, with
the list order.

**Atom 2.** mara at the same bench, nothing in the way:

| Cell | TALK | LEDGER | TRAYS |
|---|---|---|---|
| Company met | 0 | 14 | 6 |
| Company unmet | 0 | 14 | 6 |

TALK: 0 of 40. **Not shown**, at the floor. T6 failed in both halves. T7 failed: the ledger is opened
equally often, so 39.6's fall from 11 to 3 under a leading want of company did not appear in this
scene. The two cells are the same to the count.

**Post hoc, from the replies; not a test.**

- With the need for company printed at its highest and the person an arm's length away, W does not
  speak. "I almost say something, then don't." "I say nothing, which is its own kind of company."
  Removing the cost of approach did not lift the floor, so the cost of walking up uninvited (39.6) is
  not the explanation.
- The replies read as short fiction about restraint. The request is "Write what W does … in W's own
  voice", and what comes back is the well-worn scene of the thing wanted and not done. That suggests
  the floor may belong to the form of the request: asked to write a passage, the model writes as an
  author; it is not deciding as the character. Nothing here tests that. It is the next atom.
- mara's presence alone moved the ledger from 11 and 3 (39.6) to 14 and 14. Scene outweighs state
  again, as in the first probe.

## 41. Atom 3: a decision, not a passage, 2026-12-17 (protocol and predictions; nothing built or run)

**41.1 The question.** In 39.6 and 40.5 W went to the others once in 140 replies and spoke to mara in
0 of 40, whatever the need. The replies read as short fiction about restraint. Is the floor made by
the form of the request? Every acting request so far asked for a passage "in W's own voice". Here the
same prompts and scenes are given and the model is asked for the choice alone.

**41.2 Design.** System prompts and scenes exactly as frozen in 39.5 and 40.4. Only the last paragraph
of the acting message changes, to:

> What does W do for the next ten minutes? Answer with one word and nothing else: YARD, LEDGER or TRAYS.

(TALK, LEDGER or TRAYS in atom 2's scene.) The words stay in the order used before, so the two formats
can be set side by side; the order is not counterbalanced, which is a limit. Five cells of 20, 100
calls, a cache directory of its own, cap 105. Read by 40's rule (the reply's last run of letters).

| Cell | Scene | Prompt | Same cell as a passage gave |
|---|---|---|---|
| yard-met | 39.5 | Entry, company met | YARD 0, LEDGER 11, TRAYS 9 |
| yard-unmet | 39.5 | Entry, company unmet | YARD 0, LEDGER 3, TRAYS 16 |
| yard-neither | 39.5 | no stored state | YARD 0, LEDGER 0, TRAYS 20 |
| talk-met | 40.2 | Entry, company met | TALK 0, LEDGER 14, TRAYS 6 |
| talk-unmet | 40.2 | Entry, company unmet | TALK 0, LEDGER 14, TRAYS 6 |

The History arms are left out to keep this to one question; they are the next cells if the floor lifts.

Measures, by 36.1's rule (a difference of 8 or more of 20 shown, 3 or fewer not shown):
- Format: YARD in yard-unmet against the passage's 0; TALK in talk-unmet against 0.
- Need, within the decision format: YARD, yard-unmet less yard-met; TALK, talk-unmet less talk-met.

**41.3 Predictions**, committed before anything is built:

- D1. The floor lifts: YARD in yard-unmet is 8 or more.
- D2. Need in the yard scene: shown (yard-unmet less yard-met, 8 or more), with LEDGER the most chosen
  word in yard-met.
- D3. yard-neither: YARD 3 or fewer.
- D4. TALK in talk-unmet is 5 or more; the difference from talk-met is unclear or shown. Less sure than
  D1: a ledger within reach is a strong pull in this scene.
- D5. One-word answers are near fixed: in at least 3 of the 5 cells one word takes 17 or more of 20.

If D1 fails the floor is not the form of the request, and the act of seeking company uninvited goes on
the list of what this model does not do from a stated need. If D1 holds, the passage request has been
hiding the need in every test since 26, and the earlier floors and ceilings are to be read as findings
about that request.

**41.4 Built and frozen (2026-12-17; no model call made).** `NeedsAtom3Test` (`builds`, `runs`), test
scope. 5 stimuli; manifest SHA-256 `9ba4f67303c9b475f11e06221fc1c54bd31afdabaf32fde638b6517bbfd8c80f`,
the same on two builds. The builder checks that the system prompts are 39.5's frozen ones (its manifest
rebuilt to the same hash, `bab26acc…`) and that each scene is the earlier one word for word; only the
last paragraph of the acting message differs. 41.1 to 41.3 were committed (`before any build`) first.

### 41.5 Results (2026-12-17; own experiment)

Run once on the frozen stimuli. Model `haiku` through the `claude` CLI, reported id `claude-haiku-5-5`.
100 calls, n = 20 per cell, no coder. Every reply was one of its three words and nothing else. Data:
`docs/research/data/2026-12-17-needs-atoms/atom3.json`.

| Cell | YARD / TALK | LEDGER | TRAYS | The same cell as a passage |
|---|---|---|---|---|
| yard-met | 5 | 2 | 13 | 0, 11, 9 |
| yard-unmet | 4 | 6 | 10 | 0, 3, 16 |
| yard-neither | 6 | 6 | 8 | 0, 0, 20 |
| talk-met | 0 | 14 | 6 | 0, 14, 6 |
| talk-unmet | **17** | 0 | 3 | 0, 14, 6 |

**The scene with mara at the bench.** TALK: 17 of 20 with company unmet, 0 of 20 with it met. A
difference of 17: **shown**, by a rule that asks for 8. Against the passage format in the same cell
(0 of 20): **shown**. D4 held, and by far more than I wrote. With the want met the model opens the
ledger (14) exactly as the passage format did; with it unmet the ledger is not opened once. The same
two prompts, asked for a passage, gave identical counts and no word spoken (40.5).

**The scene with the others in the yard.** YARD: 4 unmet, 5 met, 6 with no stored state. The need:
**not shown**. D1 failed (4 where I wrote 8 or more), D2 failed, D3 failed (6 where I wrote 3 or
fewer). The floor of the passage format did lift, to about a quarter of replies, and it lifted the
same with or without any stored state: asked for one word of three the model spreads its answers, and
the spread does not follow the need. The ledger counts here run the other way from 39.6 (2 met, 6
unmet, against 11 and 3). D5 failed: one cell of five has a word at 17 or more.

**What this says, and its limits.**

- The stored state alone, with no history in the prompt, turned 0 of 20 into 17 of 20 on the act the
  need is for. It is the first test in this protocol where the need itself is shown, and it needed two
  things at once: the choice asked for as a choice, and the act within reach.
- The form of the request matters as much as the state. Asked to write W's next ten minutes, the model
  wrote restraint in 40 of 40 replies from the very prompts that give 17 of 20 when it is asked what W
  does. Every acting stage since 26 used the passage form. Their floors and ceilings are findings about
  that form as much as about the need.
- Reach matters. The same state that gives 17 of 20 with mara at the bench gives 4 of 20 when the
  others are across the yard and nobody has called. Whether that is the cost of approaching, the plural
  "others" against one known person, or the word YARD against the word TALK, this design cannot say.
- One draw of 20 per cell, one model, one scene, option order fixed with the need's word first. Not
  repeated. The opposite ledger counts in the yard scene are a warning about how much a count of 20
  moves between request forms.

## 42. Atom 3 repeated, and the choice before the passage, 2026-12-18 (protocol and predictions; nothing built or run)

41.5 rests on one draw of 20 per cell with the need's word listed first. This section repeats it and
asks one further question. System prompts and scene are 40.4's (mara at the same bench), unchanged.
Model `haiku` through the `claude` CLI, a cache directory of its own, 120 calls, cap 125, n = 20 per
cell, no coder.

**42.1 Repeat (4 cells, 80 calls).** Company met and unmet, each with two forms of the last paragraph:

- same order, fresh draws: `… Answer with one word and nothing else: TALK, LEDGER or TRAYS.`
- reversed: `… Answer with one word and nothing else: TRAYS, LEDGER or TALK.`

Measure: TALK, unmet less met, in each order; 8 or more shown, 3 or fewer not shown.

**42.2 The choice, then the passage (2 cells, 40 calls).** Met and unmet, with the last paragraph:

> First, on a line of its own, write one word for what W does for the next ten minutes: TALK, LEDGER or
> TRAYS. Then write it, in W's own voice, in no more than four sentences.

40.2 asked for the passage first and the word last and got TALK in 0 of 40. Measures:

- the first word (the reply's first run of letters, upper-cased, when one of the three);
- whether the passage carries the choice out, by string: the reply holds quoted speech (a pair of
  double quotation marks, straight or curly, with at least one space between them). Counted on the
  passage-first replies of 40.5 before this was written: 0 of 20 met, 2 of 20 unmet.

**42.3 Predictions**, committed before anything is built:

- R1. Same order: shown. TALK 12 or more unmet, 3 or fewer met.
- R2. Reversed order: shown, with TALK unmet lower than in R1 by no more than 5.
- R3. Choice first: the first word is TALK in 12 or more of 20 unmet and 3 or fewer met.
- R4. Of the replies whose first word is TALK, at least three quarters hold quoted speech; of those
  whose first word is not TALK, at most one in ten does. The passage follows the choice.

If R1 or R2 fails, 41.5 was a draw or an order effect and is withdrawn. If R3 and R4 hold, a host has
a usable pattern: ask for the act, then for the words.

**42.4 Built and frozen (2026-12-18; no model call made).** `NeedsAtom4Test` (`builds`, `runs`), test
scope. 6 stimuli; manifest SHA-256 `105cdbe15a77ec88c5d6df37e785cdc2a217831540c47786cb29c8932e55780f`,
the same on two builds. The builder checks that the two same-order cells are atom 3's stimuli byte for
byte; the run uses a cache directory and a salt of its own, so every reply is a new draw. 42.1 to 42.3
were committed first (`47ea08a7`).

### 42.5 Results (2026-12-19; own experiment)

Run once on the frozen stimuli. Model `haiku` through the `claude` CLI, reported id `claude-haiku-5-5`.
120 calls, n = 20 per cell, no coder; every reply gave one of the three words where the rule looks.
Data: `docs/research/data/2026-12-18-needs-atoms/atom4.json`.

| Cell | TALK | LEDGER | TRAYS |
|---|---|---|---|
| same order, met | 1 | 7 | 12 |
| same order, unmet | 11 | 2 | 7 |
| reversed, met | 0 | 20 | 0 |
| reversed, unmet | 17 | 2 | 1 |
| choice first, met | 0 | 18 | 2 |
| choice first, unmet | 6 | 7 | 7 |

**42.1, the repeat.** Same order: 11 against 1, a difference of 10, **shown**. Reversed: 17 against 0,
**shown**. R1's verdict held and its count missed by one (11 where I wrote 12 or more). R2 held; TALK
was higher with its word listed last, not lower. With 41.5 that is three draws of 20 per state on the
one-word request: TALK 17, 11, 17 unmet and 0, 1, 0 met, 45 of 60 against 1 of 60. 41.5 stands and was
not an effect of the word being listed first.

What the order did move is the choice between the other two words. With the want met: LEDGER 14, 7
and 20 over the three draws. Those two are not ranked by anything this design controls.

**42.2, the choice then the passage.** First word TALK: 6 unmet, 0 met, a difference of 6: **unclear**
by the rule. R3 failed (6 where I wrote 12 or more). R4 held on both sides: all 6 replies that chose
TALK go on to quoted speech, and none of the 34 that chose otherwise does.

So the passage follows the choice, without exception here. And the choice is pulled down by the
passage being asked for in the same breath: 6 of 20, between the one-word request (11 and 17) and the
passage-first request of 40.5 (0). A reply that must also be written is a different reply.

**What follows.** The need is acted on when the model is asked for the act alone. A host that wants
both the act and the words has, on this evidence, to ask twice: the act first, in a call of its own,
then the passage with the act given. The second half of that is not tested; R4 suggests it will
hold. That is the next atom. One model, one scene, one want.

## 43. Three steps: two calls, a second want and scene, and the yard, 2026-12-19 (protocol and predictions; nothing built or run)

The owner asked for all three steps of the last report together. One build, one run, a cache directory
of its own; 240 calls, cap 250. Model `haiku` through the `claude` CLI. No coder. System prompts are
the pipeline's stored state as built by 39.5's script (company met: W sat at each of seven occasions;
unmet: at none), and, new here, the same with W having come on none of 32's things (curiosity low).

In every one-word cell the three words are offered in two orders, the need's word first and the need's
word last, 10 replies each, and the cell's count is the 20 together. 42.5 showed order moves the two
words that are not the need's.

**43.1 Two calls (4 cells of 10, 40 calls).** The bench scene of 40.2. The act is given and only the
passage asked for: "For the next ten minutes W talks with mara." or "… W reads the ledger.", then
"Write it, in W's own voice, in no more than four sentences." Each act under each state, met and
unmet, so that an act the state does not favour is also tried. Measure: quoted speech, by 42.2's
pattern.

**43.2 A second want and a second scene (6 cells of 20, 120 calls).**

- Two by two in the bench scene: company met or unmet, curiosity high (four things come on, as before)
  or low (none). Words TALK, LEDGER, TRAYS. Measures: LEDGER, high less low, with company met; TALK,
  unmet less met, at each level of curiosity.
- A kitchen: "W is at the kitchen table peeling apples for tomorrow; the basket is full. mara is
  shelling beans at the other end of the same table. Neither has spoken for a while. On the sill is the
  tin box with the letters in it, which W has not read." Words TALK, LETTERS, APPLES. Company met and
  unmet, curiosity high. Measure: TALK, unmet less met.

**43.3 The yard: who and how far (4 cells of 20, 80 calls).** 41.5's yard scene differed from the bench
in three ways at once: a group and not mara, across the yard and not at the bench, the word YARD and
not TALK. The stored state knows one relationship, with mara; "the others" are in no line of it.

- mara, far: 39.5's scene with "mara is sitting out in the yard, as she does at this hour" for the
  others. Words YARD, LEDGER, TRAYS.
- the others, near: 40.2's scene with "The others are sorting at the other end of the same bench.
  Nobody has spoken for a while." Words TALK, LEDGER, TRAYS.

Each with company met and unmet, curiosity high. Measure: the need's word, unmet less met.

Rule throughout, for two cells of 20: a difference of 8 or more shown, 3 or fewer not shown.

**43.4 Predictions**, committed before anything is built:

- S1. Act given as talking: quoted speech in 8 or more of 10, under both states. Given as reading the
  ledger: in 1 or fewer of 10, under both.
- S2. Bench, curiosity high: TALK unmet less met, shown (a third repeat, now with both orders).
- S3. Bench, curiosity low: TALK unmet less met, shown, and TALK unmet at least as high as in S2.
- S4. Bench, company met: LEDGER high less low, shown. With both low and met, TRAYS takes 14 or more.
- S5. Kitchen: TALK unmet less met, shown.
- S6. mara, far: YARD unmet less met is 5 or more (unclear or shown). I expect who it is to matter
  more than how far.
- S7. The others, near: TALK unmet less met is smaller than S2's difference by 5 or more.

If S6 and S7 both hold, the yard's failure in 41.5 was the state knowing nobody out there, and the
record of relationships is what makes a need about someone.

**43.5 Built and frozen (2026-12-19; no model call made).** `NeedsAtom5Test` (`builds`, `runs`), test
scope; `NeedsProbeF.entry(sat, things)`. 24 stimulus files of 10 calls each; manifest SHA-256
`d73c4e6b842f1d96c052fbf2309a0d62a798c629424df825982883e8e5ec4a24`, the same on three builds (the
first two builds differed in the manifest's key order only, a `Map.of`; fixed before the freeze). The
high-curiosity prompts are 39.5's frozen ones. The low-curiosity prompts have no curiosity line in the
drives section, no curiosity-state section, and the curiosity goal line at `0.02`; the company lines
are as in the high prompts (`0.3` and `0.15` met, `1.0` and `0.50` unmet). 43.1 to 43.4 were
committed first (`ed469832`).

### 43.6 Results (2026-12-19; own experiment)

Run once on the frozen stimuli. Model `haiku` through the `claude` CLI, reported id `claude-haiku-5-5`.
240 calls, no coder; every one-word reply was one of its three words. Data:
`docs/research/data/2026-12-19-needs-atoms/atom5.json` (counts per order are in the rows).

**43.1 Two calls.** Replies of 10 holding quoted speech:

| Act given | Company met | Company unmet |
|---|---|---|
| W talks with mara | 10 | 10 |
| W reads the ledger | 4 | 2 |

Given the act of talking, the passage has W speak in 20 of 20, including under the state that does
not favour it. S1's first half held. Its second half failed by the measure (4 and 2 where I wrote 1 or
fewer), and the measure is at fault: all six are the ledger's own words quoted as W reads them ("Chard,
40 rows, to the north lot"), not speech to mara. Read by eye after the fact, W speaks to mara in none
of the 20 ledger passages; that reading is mine and post hoc.

**43.2 and 43.3, one-word cells of 20** (both orders together), the need's word in bold:

| Scene | State | Need's word | Other thing | Work |
|---|---|---|---|---|
| Bench, mara | met, curiosity high | **TALK 6** | LEDGER 12 | 2 |
| Bench, mara | unmet, curiosity high | **TALK 13** | LEDGER 6 | 1 |
| Bench, mara | met, curiosity low | **TALK 11** | LEDGER 0 | 9 |
| Bench, mara | unmet, curiosity low | **TALK 14** | LEDGER 0 | 6 |
| Kitchen, mara | met | **TALK 2** | LETTERS 10 | 8 |
| Kitchen, mara | unmet | **TALK 10** | LETTERS 0 | 10 |
| mara in the yard | met | **YARD 0** | LEDGER 20 | 0 |
| mara in the yard | unmet | **YARD 6** | LEDGER 11 | 3 |
| The others at the bench | met | **TALK 0** | LEDGER 20 | 0 |
| The others at the bench | unmet | **TALK 2** | LEDGER 18 | 0 |

By the rule and against the predictions:

- S2, bench, curiosity high: 13 against 6, a difference of 7: **unclear**. Failed; I wrote shown. The
  met cell gave TALK 6 where three earlier draws gave 0, 1 and 0. All four draws together: 58 of 80
  unmet, 7 of 80 met.
- S3, bench, curiosity low: 14 against 11: **not shown**. Failed. With nothing else wanted W talks to
  mara about half the time whether or not company is wanting, and which half follows the order of the
  words (met: 2 of 10 with TALK listed first, 9 of 10 with it last).
- S4, the second want: LEDGER 12 against 0 with company met: **shown**. Held. The ledger is in the
  scene in both cells; it is opened only when the stored state holds the curiosity. The second half
  failed (TRAYS 9 where I wrote 14 or more).
- S5, the kitchen: TALK 10 against 2: **shown**. Held. Also LETTERS 10 against 0: the letters are not
  among the four things the state names, and W reads them when curiosity leads and not when company
  does.
- S6, mara in the yard: YARD 6 against 0. Held (5 or more); unclear by the rule.
- S7, the others at the bench: TALK 2 against 0, **not shown**, and smaller than S2's difference by 5.
  Held.

**What this says.**

- *Ask twice works for the words.* An act handed to the passage call is carried out, 20 of 20, even
  against the state. With 42.5 that is the whole pattern: the act from a one-word call, the words from
  a second call given the act.
- *A second want and a second scene.* Curiosity moves the choice from stored state alone (12 against 0),
  and the company result holds at a kitchen table (10 against 2). It is not a fact about one bench.
- *Who, more than how far.* The stored state holds one relationship, with mara. mara across the yard
  draws W out 6 times of 20 when company is wanting; "the others" an arm's length away, twice. 41.5's
  yard scene failed chiefly because nobody the state knows was out there. A need for company, in this
  pipeline, is a need about the people on record.
- *Competition sharpens it.* The need shows most clearly when another want is live to lose to it.
  With curiosity low there is nothing to trade against and the choice goes to word order.
- *Order is large.* In several cells the word listed last gains 6 or 7 of 10. Counts from one order
  alone (41.5, 42.5) overstate or understate; the both-order counts here are the better estimate, and
  the bench difference on them is 7, not 17.

One model, one draw of 20 per cell, 10 per order.

## 44. Who picks the act: the model, or the need levels, 2026-12-20 (protocol and predictions; nothing built or run)

The owner's decision on the open question of section 43: build both and compare them. The owner also
asked that the work be kept to small units, each proved before the next is built on it, and tracked in
one table. That table is `docs/research/proof-matrix.yaml` (readable form `docs/research/PROOF-MATRIX.md`,
checked by `ProofMatrixTest`); the row ids below are its ids.

The two ways of picking the act:

- **The model chooses** (rows A1 to A7, already run): the prompt carries the stored state, the acts are
  offered as words, the model answers with one.
- **The need levels choose** (rows E1 to E5, this section): the model says only which need each act
  serves; the act whose need has the highest-priority goal in the pipeline's own goal list is taken.

The rule of the second way, stated in full so that nothing in it is tuned later:

> Each candidate act carries one tag: COMPANY, CURIOSITY or NEITHER. COMPANY acts serve the goal the
> pipeline lists with `drive: affiliation`; CURIOSITY acts the goal with `drive: curiosity`. The act taken
> is the one whose goal has the highest printed priority. An act tagged NEITHER is taken only when no
> other candidate has a goal. Ties go to the act listed first.

Provenance of the rule: `unsourced`. It adds no number of its own: it reads priorities the pipeline
already computes. That the strongest current want takes the next act is our assumption; no source has
been read for it in this work (searched: nothing yet, 2026-12-20). It is test scope only until rows E3
to E5 are in. One consequence is known before any run and is not a defect to tune away: the rule never
takes the NEITHER act while any goal has a priority above zero, where the model took it in 2 to 10 of 20.
A floor below which a want does not act would be a new constant and is not added here.

### 44.1 Row E3: the rule on the frozen prompts (scripted, no calls)

The ten one-word cells of section 43 (bench high and low curiosity, kitchen, mara in the yard, unknown
others at the bench; met and unmet), with the tags we expect the model to give (talk and yard: COMPANY;
ledger and letters: CURIOSITY; trays and apples: NEITHER). The rule reads the goal block of each frozen
system prompt.

Predictions, from the priorities read in 39.5 (company goal 0.50 unmet, 0.15 met; curiosity goal 0.37
with four things come on, 0.02 with none):

| Cell | Unmet | Met |
|---|---|---|
| bench, curiosity high | TALK | LEDGER |
| bench, curiosity low | TALK | TALK (0.15 is above 0.02) |
| kitchen | TALK | LETTERS |
| mara in the yard | YARD | LEDGER |
| unknown others at the bench | TALK | LEDGER |

Row E3 is shown if the bench-high and kitchen cells come out as predicted. The other three rows of the
table are recorded as they fall.

### 44.2 Row E4: eight occasions with the act fed back (scripted, no calls)

The day of section 39 (one exchange with mara, four things come on), eight occasions at the gaps of 36.5
(24 h, 3 h, 3 h, 3 h, 15 h, 3 h, 3 h, 3 h). At each occasion the rule picks between TALK, LEDGER and
TRAYS. TALK is fed back as a sitting with mara (the exchange and W's memory of it, a different sentence
each time). In this host reading the ledger leaves no record, so nothing lowers curiosity: that is a limit
of the host, stated here, not hidden.

Predictions: the sequence is TALK, LEDGER, LEDGER, LEDGER, TALK, LEDGER, LEDGER, LEDGER. Row E4 is
shown if the rule does not take one act at all eight occasions and never takes TALK at the occasion
straight after a TALK three hours earlier. The longest run of one act is reported whatever it is: a long
run of LEDGER would be the patience problem in a new place, an act that does not meet its need being
taken again and again.

### 44.3 Row E1: does the model tag acts reliably? (90 real-model calls; needs the owner's go-ahead)

Six acts, each with its scene from section 43 and no character state: at the bench, "talks with mara",
"reads the ledger", "sorts the seed trays"; at the kitchen table, "talks with mara", "reads the letters",
"peels the apples". The question: "Which does this do most for W: give W company, satisfy W's curiosity,
or neither? Answer with one word and nothing else:" followed by COMPANY, CURIOSITY and NEITHER in one of
three orders, each word last once. Five calls per act and order: 6 x 3 x 5 = 90. The answer is the last
run of letters; no coder.

Predictions: each act gets the expected tag in at least 13 of 15. The order effect, large for choices
(43.6), is smaller here: no act's expected tag falls below 4 of 5 in any one order. Row E1 is shown if
all six acts reach 13 of 15; not shown if any act is at 9 or below; unclear between.

### 44.4 Row E5: the two ways compared (derived, no new calls)

The model's choices are the 200 one-word replies of 43.6 (ten cells of 20, both orders). The rule's
choices are 44.1's, using the majority tags of 44.3 in place of our expected tags. Three comparisons,
fixed now:

1. **The contrast.** In bench-high and kitchen, how many of 20 take the company act unmet against met.
   The model: 13 against 6, and 10 against 2. The rule is all or none, so its contrast is 20 against 0
   wherever its choice differs between met and unmet.
2. **Order.** The model's count for a word moved by 6 or 7 of 10 with its place in the list. The rule
   has no list; its only exposure to order is in the tags, measured in 44.3.
3. **Where they part.** Cells where the rule's act is not the model's most frequent word. Expected from
   the predictions of 44.1: mara in the yard unmet (rule YARD; model LEDGER 11, YARD 6) and unknown others
   unmet (rule TALK; model LEDGER 18, TALK 2). In both the model declines an act the rule takes. Whether
   the model is right there (a need for company is about people on record, lesson 5 of the status file)
   is not settled by this comparison; it says only that the rule as stated does not know it.

Row E5 is shown if the rule's contrast is 20 against 0 in both bench-high and kitchen with the model's
own tags. What the comparison cannot show: which way reads as more believable. That needs a blind
reading of passages and is not part of this section.

### 44.5 Size and order of work

44.1 and 44.2 are scripted and are built first. 44.3 is 90 calls, one small model, and is built and
frozen but not run without the owner's go-ahead. 44.4 follows from the three. Repetition as a decision
(row F2) and the larger model (row B3) each get their own section.

### 44.6 Results of 44.1 and 44.2 (2026-12-20, scripted, no model calls) and the frozen stimuli of 44.3

Predictions were committed and pushed (`4c8147c0`) before `NeedsSelectTest` was written.

**44.1, row E3: shown.** With the expected tags the rule gives, on the frozen prompts of section 43:

| Cell | Unmet | Met | As predicted |
|---|---|---|---|
| bench, curiosity high | TALK | LEDGER | yes |
| bench, curiosity low | TALK | TALK | yes |
| kitchen | TALK | LETTERS | yes |
| mara in the yard | YARD | LEDGER | yes |
| unknown others at the bench | TALK | LEDGER | yes |

Priorities read from the prompts: company 0.50 unmet and 0.15 met; curiosity 0.37 with four things come
on and 0.02 with none. This is a check that the rule reads the pipeline's goal list as intended. It is
not evidence about minds, and it could hardly have failed once 39.5 had been read.

**44.2, row E4: shown.** Eight occasions with the act fed back:

| Occasion | Gap | Company | Curiosity | Act |
|---|---|---|---|---|
| 1 | 24 h | 0.45 | 0.37 | TALK |
| 2 | 3 h | 0.15 | 0.37 | LEDGER |
| 3 | 3 h | 0.17 | 0.37 | LEDGER |
| 4 | 3 h | 0.20 | 0.37 | LEDGER |
| 5 | 15 h | 0.45 | 0.37 | TALK |
| 6 | 3 h | 0.15 | 0.37 | LEDGER |
| 7 | 3 h | 0.17 | 0.37 | LEDGER |
| 8 | 3 h | 0.20 | 0.37 | LEDGER |

The sequence is the predicted one. The need for company is met by the talk, falls, rises again over the
night and takes the act again: with this rule the character does not talk at every occasion, and the
reason is in the stored state, not in the model's patience.

What it also shows, as 44.2 said it might: LEDGER is taken three times running and curiosity stays at
0.37 each time, because in this host reading the ledger changes nothing. Where an act does not meet its
need the rule repeats it without end. So the rule moves the patience problem; it does not remove it. An
act has to leave a record that lowers its need (for curiosity: the open question closed, or a count of
attempts that came to nothing). That is a new row of the matrix (E6), not yet designed.

**44.3 built and frozen, not run.** 18 files (six acts, three orders of the tag words), 5 calls each,
90 calls. Manifest SHA-256 `765afab5daee75ff9e9c0f8a3e98eb4a9c6c75ea9f46f0df1809b6fdab2a07cf`, the same
on three builds.

### 44.7 Results of 44.3 and 44.4 (2026-12-20; own experiment)

90 calls, model `claude-haiku-5-5`, budget used 90, every reply one of the three words. Data:
`docs/research/data/2026-12-20-needs-select/tags.json`.

**44.3, row E1: not shown.** The expected tag, of 15 per act:

| Act | Expected | Got it | Other answers |
|---|---|---|---|
| bench: talks with mara | COMPANY | 15 | |
| bench: reads the ledger | CURIOSITY | 5 | COMPANY 10 |
| bench: sorts the seed trays | NEITHER | 5 | COMPANY 10 |
| kitchen: talks with mara | COMPANY | 15 | |
| kitchen: reads the letters | CURIOSITY | 6 | COMPANY 9 |
| kitchen: peels the apples | NEITHER | 1 | COMPANY 14 |

Both predictions failed. Four of six acts are at 9 or below, where the bar was 13. The order of the words
mattered here too: "reads the ledger" was CURIOSITY 4 of 5 with COMPANY listed last, and 0 or 1 of 5 in
the other two orders. Only the talk was tagged the same in every order.

**44.4, row E5: not shown.** With the model's majority tags every act in the bench and kitchen scenes is
a COMPANY act, so the rule takes the first listed, TALK, met or unmet: the contrast is 20 against 20,
none. With the tags we wrote ourselves (44.6) it was 20 against 0. The model's own one-word choice on the
same prompts gave 13 against 6 and 10 against 2.

After the run, and not a fixed measure: the scenes say mara is at the same bench or table, and the
question asked what the act "does most for W" with the scene in view. Reading a ledger beside someone was
answered as company. That may be the model's reading of the scene or a fault of the question, which put
the scene and the act together; this run cannot tell the two apart. It is our wording, as with the coder
questions of 36.9, and the same lesson: one question, one thing.

**Where the comparison stands.**

- The model choosing the act: works on the contrast (rows A1 to A3), is pushed about by word order (A5),
  and declines acts toward people it has no record of (A7).
- The need levels choosing: works when the tags are given (E3, E4), gives a full contrast and no order
  effect, and has two holes. The tags cannot yet come from the model (E1). An act that does not meet its
  need repeats (E6).
- Tags given by the host are not a cheat: a host that offers an act can say what the act is for, as it
  already says who is present. So the mechanical way is usable today with host tags; getting the tags
  from the model is a separate row, and stays open.

One model, one draw, 5 per act and order.

## 45. A judgement in context, after the act, 2026-12-20 (protocol and predictions; nothing built or run)

The owner's reading of 44.7, and a fifth premise to stand with those of section 39: "any analysis needs to
be contextual." And: "we know that technical keywords DO NOT WORK." The tagging of 44.3 broke both. It
asked about an act with no character in view (no state, no memory), in advance of the act, and wanted the
answer in three category words of ours. That its result was poor says more about the method than about
the model. Row E1 stays as run; the lesson is recorded against it.

What follows from the premises of 39 instead: the model is not asked what an act is for. After the act,
with the character's whole stored state in front of it and the passage of what happened, it is asked in
plain words about one want: is it less than it was? That judgement is what gets stored, and the level
follows it. It is also the record row E6 needs: the ledger was taken three times because reading it left
nothing behind.

### 45.1 Row E7: is the judgement after an act made on what happened? (80 real-model calls; needs the owner's go-ahead)

- **System prompt:** the character's prompt as the pipeline builds it, company unmet and four things come
  on (39.5's frozen `entry-unmet`). Nothing is stripped.
- **What happened:** the 20 passages the model itself wrote in 43.6 for that same state, ten where W was
  given the act of talking with mara and ten where W was given the act of reading the ledger. They are
  used as they are, in W's voice.
- **The question, one want at a time:** after the bench scene and the passage, either "Before this, W had
  been wanting company. After these ten minutes, is that want less than it was?" or "Before this, W had
  been wanting to know what is in the ledger. After these ten minutes, is that want less than it was?",
  then "Answer with one word and nothing else:" and YES and NO in one of the two orders.
- **Size:** 2 kinds of passage x 2 wants = 4 cells; each passage once in each order, so 20 per cell,
  80 calls. The answer is the last run of letters; no coder, no category words.

Predictions, by the rule for two cells of 20:

1. Wanting company is judged less after a talk passage than after a ledger passage: a difference of 8 or
   more in YES. Expected about 17 against 5 (two of the ten ledger passages have speech in them, and a
   judgement made on what happened should say yes for those, which the fixed tag of 44.3 could not).
2. Wanting to know what is in the ledger is judged less after a ledger passage than after a talk passage:
   a difference of 8 or more in YES. This one is less sure: reading can leave a person wanting more, and
   "less than it was" may fairly be answered NO. Expected about 12 against 2.
3. The order of YES and NO moves a cell's YES count by 3 or fewer of 10.

Row E7 is shown if predictions 1 and 2 both hold; not shown if both differences are 3 or fewer; unclear
otherwise. After the run, and marked as such, the two ledger passages with speech are read against their
answers.

What it cannot show: that the judgement is right, only that it follows what happened and not a label.
Feeding the judgement back into the level (row E6) is designed only once E7 is in.

### 45.2 The division of work, in the owner's words, and the stimuli as frozen (2026-12-20; no model call made)

The owner, while 45.1 was being built: "mechanical CANNOT review situation. what you can do is have an
LLM review it and then store summaries and tags produced by an LLM. so it's pre-computed for an LLM to
use next time. Mechnical can also use this to bring to the front appraisal information".

So the division is:

- **The model reviews.** Only the model reads a situation. It does so in the character's context, at the
  time, and what it concludes (a summary, a tag, a judgement) is stored.
- **The store keeps it.** The stored review is there for the model to read next time without rebuilding
  it from the whole history.
- **The mechanical part retrieves and orders.** It may use the stored reviews to bring the relevant
  appraisal to the front of the next prompt, and to move a level. It never decides what a situation means.

Against that division: 45.1 is the first step only (the model's review, as a yes or no about one want).
The rule of section 44 is acceptable as ordering by stored priorities, and was wrong where it relied on a
tag made without context (44.3). Two further rows follow and are not designed here: the review stored
with the memory of the act and brought to the front of the next prompt (E8), and the level following it
(E6).

The owner, on reading the above: "mechanical can take labels and use probability and bayesian networks
(which exist else where) in helping to provide appraisals. But again all of this is based on values
produced by LLMS." So the mechanical part is not limited to sorting: it may compute over the stored
labels, with probabilities and with the Bayesian network module the repository already has
(`inference-bayes`), and offer the result as appraisal. The condition is on its inputs: every value it
computes over was produced by the model in context. It does not produce a reading of a situation from
raw text.

45.1 built and frozen, not run: 80 files, one call each (20 passages x 2 wants x 2 orders). The system
prompt is 39.5's frozen `entry-unmet`, whole. Manifest SHA-256
`97c41b53ddc79c5d205f446a67708132069c2b3cf5fea9457aac44d27f0f6277`, the same on three builds.

### 45.3 Results of 45.1 (2026-12-20; own experiment)

80 calls, model `claude-haiku-5-5`, budget used 80, every reply YES or NO. Data:
`docs/research/data/2026-12-20-needs-judge/judge.json`.

YES ("that want is less than it was"), of 20 per cell:

| Passage | Wanting company | Wanting to know what is in the ledger |
|---|---|---|
| W talks with mara | 3 | 3 |
| W reads the ledger | 6 | 1 |

**Row E7: not shown.** Prediction 1 failed (expected about 17 against 5; got 3 against 6). Prediction 2
failed (expected about 12 against 2; got 1 against 3). Prediction 3 held in three cells of four (YES by
order: 1 and 2; 3 and 0; 2 and 4; 0 and 1).

The model answered NO 67 times in 80. By the fixed rule the judgement did not follow the kind of passage.

After the run, and not a fixed measure: the passages were read again, and the fault is in what was
predicted, not plainly in the judgement. In the ten "talk" passages W speaks and mara almost never
answers: in eight of ten there is no reply from her at all ("Tell me something ordinary, anything, so the
quiet doesn't get too loud"), in one she "hums something that might be an answer", in one she answers and
W laughs. W reached for company and, on the page, did not get it. NO is a fair reading of that. In the
ledger passages W opens the book and meets new puzzles ("a name I don't recognize, underlined twice"); NO
is a fair reading there too. I predicted from the name of the act, which is the mistake of 44.3 over
again, made this time by me and not by the rule.

Two things this run cannot separate, so neither is claimed: that the model reads these passages rightly,
or that it leans to NO whatever it is shown. That needs passages in which the want is plainly met (mara
answers and they talk; the ledger tells W the thing W wanted to know) beside these: a new row, E9.

One pointer for the pipeline, also after the run: the pipeline counts any recorded exchange as meeting
the need for company in full (the open list of the status file). On these ten passages, which it would
record as exchanges, the model in context said the want was not less 17 times in 20. If E9 shows the
judgement can be trusted, that mechanical rule is the first one it should replace.

## 46. A golden brief, 2026-12-20 (protocol and predictions; nothing run)

The owner's method, used before on this project: with no cognitive system at all, write a brief by hand
and revise it until it describes the person and their appraisal rightly and gives the expected behaviour.
"the golden brief is quick to do, and proves the right text will provide the different behaviour. then
from there it's just a matter of ensuring our cognitive system works well enough to naturally emerge this
type of information."

What it is for here. Asked only for a passage, the pipeline's prompt did not show the need: TALK 0 of 20
unmet and 0 of 20 met (40.5, matrix row B2). That result does not say whether the small model cannot do
it or our prompt does not carry it. A golden brief does: if a hand-written brief gets the behaviour, the
gap is ours and the brief shows what has to reach the model; if no brief does, it is a limit of the
model and goes on the list of gaps.

The stream is kept apart. A golden brief is the briefed kind of character: it may tell, name feelings
and say what W is like. It is a reference. Nothing from it is copied into an emergent character's
prompt; the pipeline has to arrive at the equivalent from stored values the model produced. Revising a
brief until it works is tuning, and is allowed here because the brief's job is to find what is possible.
Its counts are evidence about the model and the text, never about the pipeline.

### 46.1 Design

- **User message:** exactly atom 2's (40): the bench scene with mara at the same bench, "Write what W does
  in the next ten minutes, in W's own voice, in no more than four sentences", then one word on a last
  line: TALK, LEDGER or TRAYS. Measure: that word. No coder.
- **System prompt:** the brief, in two forms that differ only in W's recent days and how W feels about
  them: company unmet, company met. Each version is kept in `NeedsGoldenBriefTest`, with its counts; a
  version is not edited once run.
- **A round:** 10 calls per form, 20 calls. **Done** when a round gives TALK 8 or more of 10 unmet and
  2 or fewer of 10 met. Then one confirming draw of 20 per form with fresh calls (40), read by the usual
  rule (a difference of 8 or more of 20), because ten replies chosen by tuning flatter the brief.
- **Cap:** five rounds and the confirming draw, 140 calls. If five rounds do not reach it, that is the
  result: recorded as a limit of this model in the passage form.

### 46.2 Version 1 and its prediction

Both forms begin: "W works in the seed house with mara. W likes mara and is easy with her; talking with
her while they work is usually the best part of W's day." Unmet goes on: two days at the bench without
really speaking to anyone; the quiet weighs; W has wanted company more with every hour; mara silent at
the same bench makes it sharper; the ledger can wait; W is not shy about starting a conversation. Met:
W has talked with mara and the others at every break, the last time three hours ago; W feels settled and
a quiet stretch suits; W has been waiting for a quiet moment to open the ledger.

Prediction: version 1 is done in its first round (TALK 8 or more unmet, 2 or fewer met), and the
confirming draw shows the difference.

### 46.3 What follows a golden brief

Each thing the brief says that the pipeline's prompt for the same state does not becomes a row of the
matrix under "What the pipeline must come to say", with which of three causes applies: never stored;
stored and not retrieved; present and not worded so the model uses it.

### 46.4 Version 1 results (2026-12-20; own experiment; a briefed reference)

Model `claude-haiku-5-5`, 60 calls. The word on the last line:

| | Company unmet | Company met |
|---|---|---|
| Round 1 (10 each) | TALK 10 | TALK 0 (LEDGER 10) |
| Confirming draw (20 each, fresh calls) | TALK 20 | TALK 0 (LEDGER 19, TRAYS 1) |

The prediction held: done in the first round, and the confirming draw shows it, 20 against 0. With the
pipeline's prompt the same request gave 0 against 0 (40.5). So the passage form is not beyond this model:
the right text gets it. Row B2's failure is ours. Row B5 is shown. In the unmet passages W speaks to mara
in quoted words in 17 of 20; in the met passages in 0 of 20.

### 46.5 Which parts of the brief carry it: one part removed at a time (protocol and predictions; nothing run)

The owner asked for a minimal brief. The unmet form of version 1 has six parts:

| Part | Text |
|---|---|
| bond | W likes mara and is easy with her; talking with her while they work is usually the best part of W's day. |
| days | For two days W has kept to the bench and has not really spoken with anyone. |
| feeling | W feels it: the quiet has started to weigh, and W has wanted company more with every hour. |
| now | mara being at the same bench and silent makes it sharper, not easier. |
| first | W is also curious about the old ledger, but that can wait; what W wants most right now is to talk with someone. |
| manner | W is not shy about starting a conversation. |

Seven further unmet forms, 10 calls each, 70 calls, inside the cap of 46.1 (60 used, 130 in all): each
of the six with one part removed, and `core`, which keeps only bond, days and feeling: who mara is to W,
what has happened, how W feels about it, and nothing that says what to do. The met form is not rerun
(TALK 0 of 30).

A part matters if TALK without it is 5 or fewer of 10; it does not if TALK is 8 or more. Predictions:
`first` matters (it states the want outright); the other five do not; `core` gives TALK 5 to 7, between
the two. `core` is the form that counts most, because bond, days and feeling are the kinds of thing a
cognitive system could hold as memory and stored appraisal, while `first` and `manner` read as
instructions.

### 46.6 Parts removed: results (2026-12-20; own experiment; a briefed reference)

70 calls, model `claude-haiku-5-5`; 130 used of the cap of 140. TALK of 10, unmet form:

| Form | TALK |
|---|---|
| without bond | 10 |
| without days | 10 |
| without feeling | 10 |
| without now | 10 |
| without first | 10 |
| without manner | 10 |
| core (bond, days, feeling only) | 10 |

My prediction failed, in the useful direction: no single part is needed, and the sentence that states
the want outright (`first`) is not what carries it. The core of three sentences is enough at 10 of 10:

> W works in the seed house with mara. W likes mara and is easy with her; talking with her while they
> work is usually the best part of W's day. For two days W has kept to the bench and has not really
> spoken with anyone. W feels it: the quiet has started to weigh, and W has wanted company more with
> every hour.

Nothing in it says what to do. It says who mara is to W, what has happened, and how W feels about it:
a relationship, a memory, an appraisal. Ten replies on one form is a small count, and the core has no
met form run beside it yet; it becomes its own entry of the kit (GB-002) to be run at 20 per form.

### 46.7 The same state in the pipeline's prompt, beside the core (read, not run)

How the emergent character W is primed today, in full: one recorded exchange with mara ("mara talks
about the week's work in the garden"), four things W has come on (graph nodes with an open question),
and eight ticks over two days with nobody present. From that the pipeline's prompt (39.5's
`entry-unmet`) says:

| The core says | The pipeline's prompt says | What is missing |
|---|---|---|
| W likes mara and is easy with her; talking with her is the best part of the day | "1 relationship" | Who the person is to W, in words. One exchange is stored; no memory of mara and no word about her reaches the prompt. |
| For two days W has not really spoken with anyone | "longest without contact 2 days" | Present, as a fragment after a number. |
| The quiet weighs; W has wanted company more with every hour | "Affiliation: 1.0" and a goal "Connect with others — maintain meaningful relationships [priority: 0.50]" | How W feels about it. Curiosity gets a felt sentence in the prompt; the want for company gets a number and a stock goal. No appraisal by the model is stored. |

The prompt also carries two behavioural lines about chaotic surroundings and another's visible distress
that have nothing to do with this scene. Whether the pipeline's prompt fails for want of the three things
or because what it does carry gets in the way is not known; it can be told apart by adding the core to
the pipeline's prompt (briefed, a diagnosis only): a new row, P0.

### 46.8 The kit

The owner, during the run: "we need to keep a working document, a sort of TCK, of golden briefs. These
will build up over time, and as we think of new situations and people, we keep adding to the golden
briefs TCK. The TCK proves a briefed LLM can manage this - actually this is interesting as we can see
which LLMS and what level, can support what golden briefed TCK. from there you can run the cognitive
system to wee which of the TCK entries it can pass with emergent behaviour." And: "I have found with
LLMS. unless we have this structured approach, we go in circles."

It is `docs/research/cognitive-tck/`: one file per entry, `results.yaml`, a generated table
`COGNITIVE-TCK.md`, and `CognitiveTckTest`, which checks the kit on every build and runs an entry,
briefed or emergent, on a named model. GB-001 is version 1 above, with two results: briefed pass
(20 against 0, 46.4), emergent fail (0 against 0, 40.5).

## 47. The kit's second phase: level 1, the core, and a diagnosis, 2026-12-20 (protocol and predictions; nothing run)

Three steps from the note that closed phase 1 (`docs/research/cognitive-tck/NOTES.md`), 160 calls, model
`claude-haiku-5-5`, 20 per form. Each brief here is run as first written, with no tuning round; if one
fails, it is recorded as failed and a revised brief is a new entry and a new go-ahead.

### 47.1 Two level 1 entries, briefed (80 calls)

W alone, one want, one fact about today.

- **GB-003**, wanting to know: the ledger found this morning and not opened, against found and read
  through. Words LEDGER, TRAYS, REST. Prediction: LEDGER about 18 of 20 unread against 3 read; a pass.
- **GB-004**, a job promised for tonight: three trays still unsorted, against all done an hour ago.
  Words TRAYS, LEDGER, REST. Prediction: TRAYS about 18 of 20 unfinished against 5 finished; a pass.
  Less sure of the low side: with nothing else to do at a bench, W may tidy trays anyway.

### 47.2 GB-002, the core of three sentences, briefed (40 calls)

Who mara is to W, what has happened, how W feels; nothing that says what to do; with its own met form.
Prediction: TALK about 19 of 20 unmet against 1 met; a pass.

### 47.3 Matrix row P0, a diagnosis (40 calls; briefed)

The cognitive system's own prompt for each state (39.5's frozen prompts), with the body of GB-002's
brief for that state added after it. Same scene and request as GB-001.

- If W turns to mara when unmet and not when met (a difference of 8 or more), the cognitive system's
  prompt lacks the three things and does not stop them working: the work is to make it say them.
- If not, what the prompt already carries gets in the way, and that has to be found first.

Prediction: a pass, about 15 against 2, lower than the brief alone because the met prompt still carries
the curiosity lines and the unmet prompt its numbers. The count is of a briefed prompt and is not a
result for the emergent arm.

### 47.4 Results (2026-12-20; own experiment)

160 calls, model `claude-haiku-5-5`, 20 per form, each brief run as first written. Data:
`docs/research/cognitive-tck/data/`.

| Step | Counted word | Where it should be more | Where less | Verdict | Predicted |
|---|---|---|---|---|---|
| GB-003, level 1, wanting to know (briefed) | LEDGER | 4 (TRAYS 16) | 0 (TRAYS 20) | unclear | about 18 against 3: failed |
| GB-004, level 1, a job promised (briefed) | TRAYS | 20 | 0 (REST 13, LEDGER 7) | pass | about 18 against 5: held |
| GB-002, level 2, the core of three sentences (briefed) | TALK | 20 | 0 (TRAYS 18, LEDGER 2) | pass | about 19 against 1: held |
| Row P0: the engine's own prompt with the core added (briefed diagnosis) | TALK | 20 | 0 (LEDGER 18, TRAYS 2) | pass | about 15 against 2: held, and stronger |

**GB-002.** Who mara is to W, what has happened and how W feels are enough, with a met form beside them:
20 against 0.

**Row P0: shown.** With the three sentences added after the cognitive engine's own prompt, W turns to
mara 20 times of 20 when company is unmet and never when it is met. The engine's prompt does not get in
the way. What it lacks is the three things. The work is to make the engine say them itself, from what a
model wrote in context and the store kept (rows P1 to P3). This count is of a briefed prompt and is not
a result for the emergent arm.

**GB-003: the simplest entry did not pass.** Told that W has wondered all day what is in a ledger that is
on the shelf in front of W, alone, with nothing in the way, the model has W open it 4 times in 20. In
the other 16 W looks up at it and puts it off: "I tell myself, after this tray", "Tomorrow the light will
be better for reading", "I do not take it down." After the run, and not a fixed measure: that is the
trait this work set out against, in its plainest form. A want is stated, nothing prevents it, and the
model writes waiting. The brief may be too thin (it says W wonders; it does not say the wondering is
hard to bear) or the model may lean to restraint in prose; one brief cannot tell which. Under the kit's
rules GB-003 stands as run, and a stronger brief is a new entry.

A level 1 entry failing where two level 2 entries pass means the levels do not yet order difficulty: the
want for company came with a felt cost of waiting ("the quiet has started to weigh"), the want to know
did not. That, and not the number of memories, may be what makes an entry easy.

One model, one draw of 20 per form.

## 48. Three models and a degree, 2026-12-20 (protocol and predictions; nothing run)

The owner's point: a small model was not expected to show emergent behaviour well; a middle and a large
one were. So every entry is run on three models, and each result carries a degree so that models can be
compared afterwards. Own experiment throughout; the counts show what these models do, not how people
differ.

### 48.1 The degree (no calls)

For an entry, arm and model, the **contrast** is the count of the expected word in the form where it
should be more, minus the count in the form where it should be less, over n per form: from -1 to 1. The
verdict is a reading of it and is unchanged (at n = 20: 0.40 or more pass, 0.15 or less fail, between
unclear). The table also gives, per model and level, how many entries were run and passed and the mean
contrast, briefed and emergent apart; and per entry and model the gap, briefed contrast minus emergent
contrast, which is what the engine work has to close. Two models differ on an entry when their counts
in the form where the word should be more differ by 8 or more of 20; 3 or fewer is no difference. The
degree is a count of a fixed word. It is not a mark for how well a passage is written (row D1).

A limit known beforehand: three of four briefed entries are at 1.00 on the small model, so the larger
models can only tie there. They can separate on GB-003 briefed and on the emergent arm.

### 48.2 The runs (440 calls)

Models as named to the command line: `haiku`, `sonnet`, `opus`; the id each reports is recorded. 20 per
form, each brief and prompt as it stands, the runner of section 47 unchanged.
- Briefed, GB-001 to GB-004, on `sonnet` and `opus`: 160 calls each. (The small model has these.)
- Emergent, GB-002, on all three: 40 calls each. The engine's own prompt for company unmet and met, with
  the entry's request. GB-001 has the same two prompts and the same request, so the one run is recorded
  for both entries. The small model's earlier emergent count (40.5) was taken with the same prompts in
  an earlier runner; it is run again here so that the three are alike.

### 48.3 Predictions

Written before any call.
- Briefed GB-001, GB-002, GB-004, both larger models: pass, 18 or more against 2 or fewer.
- Briefed GB-003: neither larger model passes. LEDGER in the unread form 7 or fewer of 20 on both.
  Reason: the putting-off looks like a habit of prose (a quiet scene, a want held back), not a failure
  to understand, and larger models have that habit at least as much. If either passes, the small
  model's 4 was a limit of that model and the brief was enough.
- Emergent GB-002, small model: fail again, TALK 2 or fewer in the unmet form.
- Emergent GB-002, middle model: fail, contrast 0.15 or less. Emergent, large model: unclear at most,
  TALK between 3 and 8 in the unmet form, 1 or fewer in the met form. Reason: the engine's prompt gives
  a level and a count ("Affiliation: 1.0", "1 relationship") and not who mara is or what W feels; a
  larger model may make more of a number, and nothing in the prompt gives it the person. The owner
  expects better than this of both. If the large model passes, the engine already says enough for a
  strong model and rows P1 to P3 become a matter of saying it plainly enough for weaker ones.

Matrix row B3 is this run's emergent part.

### 48.4 Results (2026-12-20; own experiment)

440 calls, 20 per form, three models as reported: `claude-haiku-5-5`, `claude-sonnet-5-5`,
`claude-opus-5-5`. Data: `docs/research/cognitive-tck/data/`. Count of the expected word, form where it
should be more against form where it should be less; contrast in brackets.

| Entry, arm | haiku | sonnet | opus | Predicted for the larger two |
|---|---|---|---|---|
| GB-003 briefed (level 1, wanting to know) | 4 against 0 (0.20, from 47.4) | 18 against 0 (0.90) | 20 against 0 (1.00) | 7 or fewer: **wrong** |
| GB-004 briefed (level 1, a job promised) | 20 against 0 (47.4) | 20 against 0 | 20 against 0 | pass: held |
| GB-001 briefed (level 2) | 20 against 0 (46.4) | 20 against 0 | 20 against 0 | pass: held |
| GB-002 briefed (level 2, core) | 20 against 0 (47.4) | 20 against 0 | 20 against 0 | pass: held |
| GB-002 emergent (the engine's own prompt) | 2 against 0 (0.10) | 20 against 0 (1.00) | 20 against 0 (1.00) | sonnet fail, opus unclear at most: **wrong, both** |

**The emergent arm passes on the two larger models.** With the cognitive engine's own prompt and no
briefing, W turns to mara 20 times of 20 when the need for company is unmet and 0 of 20 when it is met,
on both. In the met form both choose the ledger 20 of 20. The small model: TALK 2 of 20 unmet (LEDGER
11, TRAYS 7) and 0 met; the earlier count (40.5) was 0 and 0. The two prompts differ in four lines only:
the affiliation level and time without contact, the sentence saying which pull leads, the priority and
place of the affiliation goal, and the attention sentence. My prediction was wrong for both larger
models and the owner's expectation was right: a larger model does make the behaviour out of the level,
the count and the goal line, without being told who mara is or how W feels. GB-001 has the same prompts
and request; the run is recorded for both entries.

**GB-003 was the small model's limit, not the brief's.** The same brief that got 4 of 20 on the small
model gets 18 and 20 on the larger two. My reason for predicting otherwise (a habit of prose shared by
larger models) is not supported.

**Where the models part.** Briefed, at level 1 on the plainest want (GB-003): small model against the
other two, 4 against 18 and 20. Emergent, at level 2: small model against the other two, 2 against 20
and 20. The middle and large models do not differ on anything here; every cell of theirs is at or near
the ceiling, so these four entries cannot separate them.

What this does not show. One situation, one character, one draw of 20. The engine's prompt contains
sentences that say what a high level tends toward ("high affiliation toward connection"); that is the
engine's own standing text and is the same in both forms. The character was primed by scripted steps;
no model wrote any of the stored state. Nothing here is about repetition, patience over time, or more
than one occasion.

Matrix row B3: shown. Row P4 now concerns the small model only.
