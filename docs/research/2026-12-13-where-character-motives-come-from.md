# Where an emergent character's motives come from

Date: 2026-12-13. Research only: no code was changed and nothing was built or run.

**The question.** A briefed character gets named motives with strengths from its author. An emergent
character gets none. What the pipeline computes by itself is four momentary levels (curiosity, competence,
affiliation, autonomy). For a hidden-role game the characters must want things (to survive, belong, win, be
trusted, dominate, protect allies) and must differ in how much. This document records what the code and
documents already hold (Part A), what the published literature offers (Part B), and which answers follow,
each with the provenance label it could carry today (Part C). It recommends no numbers.

**How to read the evidence marks.** Every source carries one mark for what was seen in this session:

- `FT` — full text read; the sections read are named.
- `ABS` — abstract only.
- `REC` — bibliographic record only (title, authors, year, DOI). Nothing may be claimed from it.
- `AUDIT` — not re-read today; recorded as seen in `2026-11-29-citation-audit.md` or
  `2026-12-12-citation-audit-2.md`, at the level stated there.

Text inside double quotes is copied from the source, with its place (abstract, section). A sample size or an
effect size appears only where it was seen. Nothing here is cited from memory.

## Short answers

1. The code claims one theory for the four axes (self-determination theory) but the axes are not that
   theory's list, and what each axis computes is a momentary shortfall, not a lasting motive.
2. The code knows 14 motive names, all invented for one demo; sources are given for four of them and none of
   those sources is recorded as seen. The needs pyramid rests on one name-only mention of a 1943 paper that
   is in neither citation audit.
3. No published taxonomy seen is agreed to be the list of human motives. One 2017 full text says so in
   terms: "little consensus exists concerning such a list".
4. The strict needs hierarchy (lower needs first) is the least supported part of the pyramid. Its need
   categories are better supported than their ordering.
5. Trait-to-motive links exist for several taxonomies, but every source seen that reports size says the
   links are modest, and one tradition (implicit motives) holds that motives and traits are unrelated. A
   motive profile computed wholly from traits would claim more than the literature does.
6. Published models that most closely match what the pipeline needs treat a motive as a lasting strength
   that is switched on by cues and by deprivation, and treat personality as differences in those strengths
   and sensitivities, not as a separate input.
7. Nothing was found, for people or for language-model agents, that tests which motives make a hidden-role
   game work. In every language-model study seen the wish to win comes from the game's rules.

---

## Part A — What the code and documents already contain

Read without building. Paths are relative to the repository root.

### A1. The four axes

`cognition-api/.../drive/DriveAxis.java` holds `CURIOSITY, COMPETENCE, AFFILIATION, AUTONOMY`.
`DriveProfile` holds one intensity per axis, a composite, the dominant axis and a time stamp.
`CognitionOrchestratorDefaults` wires one source per axis into `DriveOrchestrator`:

| Axis | What the source computes each tick | Basis stated in the code |
|---|---|---|
| Curiosity (`CuriosityDrive`) | Mean intensity of the five largest information gaps in the mind map, with a deprivation bias of 0.5 | Litman 2005, Loewenstein 1994, Berlyne 1960, Silvia 2006 named; formulas called design choices. Litman 2005 is `AUDIT`: principles supported, every number a design choice |
| Competence (`CompetenceDrive`) | Share of declining engagement trends minus half the share of improving ones | none |
| Affiliation (`AffiliationDrive`) | Unmet need to belong: absence and strain averaged over tracked relationships | "Baumeister & Leary 1995; published model for the principle"; forms and constants called design choices. Baumeister & Leary 1995 is listed in the 2026-11-29 audit as not checked |
| Autonomy (`AutonomyDrive`) | Pressure from other people's inferred intentions over their count plus a constant | none |

`DriveComposer` then adds mood, personality, appraisal and other modulation through a `tanh` and clamps.
The personality part maps each axis to one disposition axis (curiosity to risk appetite, competence to rule
following, affiliation to social orientation, autonomy to autonomy). `DriveProfile.allDrives()` hands the
four to appraisal as drives of category `BASELINE`.

**Theory claimed.** `DriveConfig` says the model "follows Self-Determination Theory's distinction between
intrinsic drives (curiosity, competence, autonomy) and social drives (affiliation)" and cites Deci & Ryan
(2000). The issue-923 design repeats it: "Deci & Ryan (2000) SDT — CURIOSITY, COMPETENCE, AFFILIATION,
AUTONOMY axes".

**What was seen of that source.** Deci & Ryan 2000 (`ABS`): "Self-determination theory (SDT) maintains that
an understanding of human motivation requires a consideration of innate psychological needs for competence,
autonomy, and relatedness." Three needs, not four; curiosity is not one of them in the abstract. The abstract
also defines needs as "necessary conditions for psychological growth, integrity, and well-being", which is a
claim about what people require, not about how strongly they want it. Deci & Ryan 2000 is listed in the
2026-11-29 audit as not checked. So the axis set is at present a relabelled version of a published list, and
the label it could carry is `unsourced` for curiosity as a fourth need and `published model` (abstract
only) for the other three names.

**What the axes are in practice.** Each is a state signal that rises when something is missing now (an
unanswered question, a slipping strategy, a neglected or strained relationship, outside pressure). None
stores a lasting difference between characters. The only lasting difference is the personality term in
`DriveComposer`.

### A2. Motive names the code knows

- The four axis names above.
- Fourteen names in `caps-api/.../DriveCompetitionDetector.java`: gallantry, proving-worth, protection,
  scheming, gloating, self-preservation, recognition, curiosity, social-harmony, adventure, greed, loyalty,
  suspicion, dominance. Each maps to situation-input nodes of the behaviour network (for example scheming to
  dominance, betrayal and agency granted). The Javadoc says the mappings are "sourced from research doc §2.3
  (literature-backed)".
- `docs/research/drive-expression-evaluation-research.md` (lines 1–200 read, rest searched by keyword) gives
  sources for four of the fourteen: gallantry (Batson 1991; Penner et al. 2005), proving-worth (McClelland
  1961), protection (George & Solomon 2008), scheming (Christie & Geis 1970). No source was found there for
  the other ten. In the audits, McClelland 1961 and Batson 1991 appear only as not checked or as a
  bibliographic record; Christie & Geis and Penner et al. do not appear; George & Solomon appears with the
  year 1999 in the not-checked list. None is recorded as seen.
- Five tier names in `cognition-api/.../need/NeedTier.java`: SAFETY, TASKS, SOCIAL, SELF_EXPRESSION,
  UNDERSTANDING.
- The demo's own plan (`examples/wacky-manor/docs/EMERGENT-PROFILE-PLAN.md`, question 4) already calls the
  named drives "briefing in numeric form".

The fourteen names are a cast list for one story. They are not a published set and nothing in the code
derives them.

### A3. The needs pyramid

`docs/research/pre-era-needs-pyramid-2026-09-19.md` is a diary entry. It says the five tiers were "adapted"
from Maslow 1943 with the physiological tier removed and a "Tasks" tier added, and that the aim was "Not to
build a faithful Maslow simulation." It has no reference list. Decay rates (safety fastest, understanding
slowest), resting levels and the 13-name tier map are justified by narrative only. It also states that "Maslow himself softened the strict hierarchy in later work", with no source.

Maslow appears in neither citation audit. In this session only the record and the first lines of the
abstract were seen (`REC`). A 2017 open paper read in full (Güss, Burger & Dörner, `FT`: motivation theories
sections) describes the published list as "five groups of needs (physiological, safety, love and belonging,
esteem, self-actualization)". Against that description, two of the code's tiers match by meaning (safety;
social), and three (tasks, self-expression, understanding) are the project's own. Label today: the tier
set, the decay rates, the resting levels and the tier map are all `unsourced`; being adapted from a paper
is not the same as having it as a source. What the literature says about the hierarchy itself is in B1.

`NeedsPyramidPromptSection` prints satisfaction bands per tier, but only for tiers reached through a
host-supplied map from the character's named drives; with no drive nodes it prints nothing.
`DriveAdaptationPhase` uses the mean satisfaction of all tiers as a brake on learning.

### A4. The writer that was assumed and does not exist

- The issue-923 design (`docs/specs/issue-923-personality-memory-drive-sources/`, status approved) says:
  "The consolidation pipeline already writes drive-intensity nodes per agent from personality + accumulated
  experience" and puts changes to consolidation out of scope for that reason. No production code writes
  `drive-intensity` nodes. `CognitionCore.capabilityManifest` lists them as host-supplied.
- `DriveAdaptationPhase` adjusts existing drive nodes only, and only with a host-supplied map from event
  types to drives. Without both it does nothing. Its rule (reward from pleasure or dominance scaled by
  arousal, divided by one plus the log of the event count, learning rate scaled by one minus mean tier
  satisfaction and by an associative-reach term) cites Cattell 1971 and Mednick 1962 in a comment; neither
  was checked here.
- `DriveProfileDerivationPhase` and `DriveDescriptionGenerationPhase` annotate and describe drives that
  already exist. They create none and set no strengths.
- `memory-seeding/.../CognitiveGraphGenerator.deriveDriveIntensities` turns disposition labels into
  strengths for the four axes (for example bold gives curiosity 0.7) and writes them as goal seeds, not as
  drive nodes. The numbers carry no provenance comment.
- `MindMapDriveSource` can read a per-axis drive node or fall back to disposition labels, but the default
  wiring does not use it.
- `docs/research/provenance-register.yaml` is named in the project instructions but is not in this
  checkout, so existing register entries could not be compared.

### A5. Where a trait already acts on wanting

This matters for the rule that a term is removable when it makes one trait act twice in one process.
Personality already enters: (a) the momentary axis level (`DriveComposer`); (b) the fallback in
`MindMapDriveSource`; (c) the goal seeds in `CognitiveGraphGenerator`; (d) the behaviour network, where
dispositions weight the same input nodes into which `BehavioralSynthesisPhase.mergeDriveIntensities` injects
motive strength; (e) appraisal, where `AppraisalTickParticipant` and `LlmAppraisalStrategy` receive the
disposition and where each drive node with a description becomes a concern.

---

## Part B — Literature

### B1. Published lists of motives, needs, goals and values

**Is there an agreed list?** No, on the evidence seen. Talevich, Read, Walsh, Iyer & Chopra 2017 (`FT`:
introduction, methods, results, discussion, limitations): "psychologists have not yet developed a
comprehensive, empirically based structure of human motives", and, citing earlier authors, "little consensus
exists concerning such a list". Wilkowski et al. 2020 (`ABS`): "existing taxonomies disagree on both the
number and content of goals."

| Taxonomy | The list as seen | How derived; evidence for structure | Criticism and limits seen |
|---|---|---|---|
| Needs hierarchy (Maslow 1943, `REC`) | As described in Güss et al. 2017 (`FT`): physiological, safety, love and belonging, esteem, self-actualization | Theoretical. See the paragraph on the hierarchy below the table | See below |
| Basic psychological needs (Deci & Ryan 2000, `ABS`) | competence, autonomy, relatedness | Theory plus well-being studies. Sheldon, Elliot, Kim & Kasser 2001 (`ABS`): of ten candidate needs, "autonomy, competence, and relatedness, were consistently among the top 4 needs", in U.S. and South Korean samples | The needs are defined as requirements for well-being, not as wants. Until 2009 "no SDT research has examined whether unmet needs have motivational force" (Sheldon & Gunz 2009, `ABS`). Three needs cannot name power, status or self-protection. The 2020 review of proposed extra needs (Vansteenkiste, Ryan & Soenens) is `REC` |
| Three social motives: achievement, affiliation, power (McClelland, Koestner & Weinberger 1989, `ABS`) | achievement, affiliation, power | Coded from stories told to pictures; scoring systems built from motive-arousal experiments (Köllner & Schultheiss 2014, `FT`: abstract, introduction, method) | Story-based and questionnaire measures of the same motive barely agree: 49 papers, 56 samples, 6151 subjects; ρ = 0.130 overall, 0.116 affiliation, 0.139 achievement, 0.038 for power with an interval that includes zero (Köllner & Schultheiss 2014, abstract). "Heterogeneous conceptualisations" of power "have produced inconsistent results" (Suessenbach et al. 2019, `ABS`), who split it into dominance, prestige and leadership |
| Fundamental social motives (Kenrick, Griskevicius, Neuberg & Schaller 2010, `FT`: pyramid, proximate level, implications, discussion; Neel, Kenrick, White & Neuberg 2016, `ABS`) | "Self-Protection, Disease Avoidance, Affiliation, Status, Mate Seeking, Mate Retention, and Kin Care" (Neel abstract). The inventory has 11 six-item subscales; affiliation splits into group, exclusion concern and independence (Pick et al. 2022, `FT`: background, methods, validation, usage) | Derived from evolutionary argument about recurring social problems. Measured in 42 countries, N = 15,915 in two waves (Pick et al.) | Kenrick et al. on their own account: "much of what we have suggested remains in the realm of speculation". The 42-country paper reports no test that the scales mean the same across countries in the sections read. Self-report only. Half the list (mating, kin) has no use in a parlour game |
| Sixteen basic desires (Reiss & Havercamp 1998, `ABS`; Reiss 2004, `ABS`) | Named in Olson & Weber 2004 (`ABS`): "Social Contact, Curiosity, Honor, Power, Order, Idealism, Independence, Status, Vengeance, Romance, Family, Activity, Saving, Acceptance, Eating, Tranquility" | Factor analysis of self-ratings: "7 studies ... N = 2,548. Each instrument was found to have a 15-factor solution" (1998 abstract); "largely unrelated to each other" (2004 abstract) | Fifteen factors in the 1998 abstract, sixteen desires in 2004; the step between was not seen. Self-report. Independent replication not seen |
| Basic values (Schwartz et al. 2012, `ABS`) | 19 values, listed in Talevich 2017 (`FT`): Self-Direction (Thought, Action), Stimulation, Hedonism, Achievement, Power (Dominance, Resources), Security (Personal, Societal), Tradition, Conformity (Rules, Interpersonal), Humility, Universalism (Concern, Tolerance), Benevolence (Caring, Dependability) | "15 samples from 10 countries (N = 6,059)"; factor and scaling analyses "support discrimination of the 19 values"; ordering "largely" supported (abstract). Values that conflict change in opposite directions over time (Bardi et al. 2009, `ABS`) | Values are not wants: "values are more descriptive of what 'should' motivate one while motives are what 'does'" (Talevich 2017, discussion) |
| Idiographic units: current concerns (Klinger 1975, `ABS`), personal strivings (Emmons 1986, `ABS`), personal projects (Little 1983, `ABS`) | No fixed list by design | A concern is "a continuing state ... with a definite onset (commitment) and offset (consummation or disengagement)" (Klinger). Strivings are "recurrent goals that a person is characteristically trying to accomplish" (Emmons) | Talevich 2017 (discussion): self-generated motives tend to be repetitive and tied to the current context, and miss motives a person does not think to name. People cannot be compared on them |
| Integrative taxonomies 2015–2026 | Talevich 2017: 161 motives from a review of the literature, sorted by 489 U.S. participants; three top clusters (Meaning, Communion, Agency), nine below them (Morality & Virtue, Religion & Spirituality, Self-Actualization, Avoidance, Social Relating, Family, Health, Mastery & Competence, Financial & Occupational Success), 44 at the lowest level. Wilkowski et al. 2020 (`ABS`): 1,060 goal words, four components "Prominence, Inclusiveness, Negativity Prevention, and Tradition" (total n = 1,026, then n = 1,396) | Talevich: similarity sorting and cluster analysis. Wilkowski: lexical approach and principal components | Talevich limits (own text): U.S. only; structure is by similarity, not importance; "Undoubtedly, there are more motives to be added"; power fell under Communion, which the authors call an anomaly. Others seen only as `ABS` or `REC`: Dweck 2017 (needs not listed in abstract), Bernard et al. 2005, Desmet & Fokkinga 2020 (13 needs chosen from six typologies; "rejects the hierarchical structure"), Del Giudice 2022, Schönbrodt & Gerstenberg 2012, Chulef, Read & Walsh 2001 |

Murray's need list was not seen; Talevich 2017 gives only its size (44 "variables of personality").

**The needs hierarchy: what is and is not supported.**

- *For the categories.* Tay & Diener 2011 (`ABS`): across "123 countries", "Need fulfillment was
  consistently associated with SWB across world regions." Taormina & Gao 2013 (`ABS`, 386 adults, one
  survey): "the satisfaction of each higher-level need was statistically predicted by the satisfaction of
  the need immediately below it in the hierarchy, as expected from Maslow's theory." This is a pattern of
  correlations at one time point; it does not show that one need must be met before the next appears.
- *Against the strict order.* Tay & Diener 2011: "the associations of SWB with the fulfillment of specific
  needs were largely independent of whether other needs were fulfilled." Kenrick et al. 2010 keep the idea
  of a pyramid but redraw it: "Rather than depicting the goals as stacked on top of one another, we instead
  depict them as overlapping", because "early developing motives are unlikely to be fully replaced by later
  goals". Talevich 2017: "Although Maslow's taxonomy is hierarchical, that hierarchy is not based on
  conceptual relationships. Rather it is based on a hierarchy of need satisfaction."
- *Against the top tier.* Kenrick et al. 2010: "we have removed self-actualization from its privileged
  place atop the pyramid". Sheldon et al. 2001: "self-actualization or meaning, physical thriving,
  popularity or influence, and money-luxury were less important" in people's most satisfying events.
- *Standing in the field.* Kenrick et al. 2010: "many behavioral scientists view Maslow's pyramid as a
  quaint visual artifact without much contemporary theoretical importance."
- *Not seen.* The standard review of the hierarchy's empirical record (Wahba & Bridwell 1976) is `REC`
  only; no claim is made from it.

### B2. Individual differences: links between motives and traits

| Motive set | Trait set | What was seen |
|---|---|---|
| Fundamental social motives | Big Five | Neel et al. 2016 (`ABS`): the motives "have explanatory value beyond that of the Big Five personality traits". Pick et al. 2022 (`FT`, background, citing Neel): "agreeableness is correlated with the motive to affiliate with groups, and neuroticism is correlated with the Self-Protection motive. At the same time, the motives demonstrate discriminant validity". n and coefficients: not seen |
| Fundamental social motives | Maladaptive traits (PID-5) | Zeigler-Hill & Hobbs 2017 (`ABS`, 311 community members): negative affectivity positive with self-protection and disease avoidance; detachment positive with disease avoidance and independence, negative with mate retention and kin care; antagonism positive with status seeking, negative with kin care; "Disinhibition and psychoticism shared a negative association with mate retention." Second study (213): detachment and status motive together predicted a dominance strategy. Effect sizes: not seen |
| Fundamental social motives | Dark traits | Jonason & Zeigler-Hill 2018 (`ABS`, two studies, N = 942): "Machiavellianism and psychopathy were negatively associated with motivations that involved developing and maintaining good relationships with others"; sex differences in dark traits ran partly through "the desire for status". Effect sizes: not seen |
| Sixteen basic desires | Big Five (NEO-PI-R) | Olson & Weber 2004 (`ABS`, 138 students): "The traits were significantly related with all the motives (adjusted R2=.06 to .43) except Physical Activity." Overall motive strength rose with Extraversion and Neuroticism and fell with Agreeableness |
| Schwartz values | Big Five | Parks-Leduc, Feldman & Bardi 2015 (`ABS`, meta-analysis of 60 studies): "consistent and theoretically meaningful relationships. However, these relationships were not generally large, demonstrating that traits and values are distinct constructs." More cognitive traits relate more strongly to values than emotional traits. Coefficients: not seen |
| Explicit achievement, affiliation, power | Big Five | Engeser & Langens 2010 (`ABS`): they "can be consistently mapped onto personality trait measures of the five-factor model", with "some exceptions". n and coefficients: not seen |
| Implicit achievement, affiliation, power | Traits | Winter et al. 1998 (`ABS`): traits and motives are "conceptually distinct and empirically unrelated"; "Traits channel the behavioral expression of motives". Pang & Schultheiss 2005 (`ABS`, n = 323): story-based motive measures "showed little or no overlap with questionnaire measures" |
| Power, status, money | Dark Triad, Honesty-Humility | Lee et al. 2013 (`ABS`, two student samples): the Dark Triad and Honesty-Humility strongly predicted desire for power and related outcomes "that were not well predicted by the dimensions of the Big Five". Suessenbach et al. 2019 (`ABS`): dominance motive with anger and verbal aggression; prestige motive with fear of losing reputation; leadership motive with emotional stability and helping |
| Lying for gain (behaviour, not a motive) | HEXACO, Big Five | Heck et al. 2018 (`ABS`, 16 studies, N = 5,002): Honesty-Humility odds ratio 0.53 for cheating; only Big Five Agreeableness also related, with no added value beyond Honesty-Humility |
| Need satisfaction | Big Five | A 2022 meta-analysis exists (Vukasović Hlupić et al., `REC`). It concerns how satisfied the three needs are, which is a different measure from how strongly a person wants them |

**Which taxonomy has the best-documented trait links?** On what was seen, two answers. By weight of
evidence: Schwartz values (one meta-analysis of 60 studies), but values are a different thing from wants and
the links are "not generally large". By breadth across trait families: the fundamental social motives, the
only set seen with links to the Big Five, to maladaptive traits and to dark traits; but all three were seen
as abstracts without effect sizes, each from a single paper, and its authors stress that the motives add to
the Big Five and do not reduce to them. No taxonomy was seen with trait links that are both large and
replicated.

**The null that matters most.** Every source that speaks to size (Reiss adjusted R² from .06 to .43; values
"not generally large"; social motives "beyond" the Big Five; implicit motives "empirically unrelated") says
traits leave most of the variation in motives unexplained.

### B3. Dynamics

- **Deprivation raises wanting.** Sheldon & Gunz 2009 (`ABS`, three studies): "felt deficits in autonomy,
  competence, and relatedness arouse corresponding desires to acquire the missing experiences." DeWall,
  Baumeister & Vohs 2008 (`FT`: abstract, general discussion, limitations; seven experiments): "thwarting
  the drive intensifies it, whereas satiating it leads to temporary reduction in drive." Maner et al. 2007
  (`AUDIT`, abstract): exclusion raises the wish to connect with new partners, not with those who excluded.
- **Satiation: two findings that disagree.** DeWall et al. found accepted participants put less effort
  into tasks framed as earning acceptance, and only those tasks. Sheldon & Gunz found "a positive surfeit of
  felt-need satisfaction did not predict reduced desires for the corresponding needs." Kenrick et al. 2010
  note that "higher or psychological needs are not typically deficit driven". Different measures (effort on
  a framed task; stated desire), so each counts only for its own measure; together they make any general
  satiation term `contested`.
- **Cues switch motives on.** Kenrick et al. 2010: "goal activation is highly sensitive to immediate
  contextual cues", and cues "dynamically interact with a person's developmental phase and recent
  deprivation or satisfaction of different needs". The same cue acts differently on different people:
  "Contextual cues connoting vulnerability to danger are likely to trigger self-protective motives most
  strongly among individuals who chronically perceive themselves to be vulnerable". Klinger 1975: while
  committed to an incentive, "an organism is especially responsive to incentive-related cues."
- **A replication failure for cue effects.** Shanks et al. 2015 (`ABS`): for mating primes and risk or
  spending, "a meta-analysis of this literature reveals strong evidence of either publication bias or
  p-hacking (or both)", and in "8 studies with a total sample of over 1,600 participants ... None of the
  studies, including one that was fully preregistered, was successful." Incidental cues shifting behaviour
  is therefore not a safe benchmark; cues that bear directly on the person's situation were not tested by
  that paper.
- **Frustration.** Klinger 1975: disengagement "follows frustration" and runs through "an
  incentive-disengagement cycle of invigoration, aggression, depression, and recovery." Vansteenkiste &
  Ryan 2013 (`ABS`): need frustration relates to "ill-being, pursuit of need substitutes, and various forms
  of maladaptive functioning." Sheldon 2011 (`ABS`): "motives and needs can become decoupled when chronic
  dissatisfaction of particular requirements warps or depresses the corresponding motives".
- **Long-term change with experience.** Denzinger & Brandstätter 2018 (`FT`: abstract, retest results,
  discussion): "Although the results are inconclusive concerning the direction of change, the reviewed
  studies suggest that implicit motives adapt to life circumstances much like other personality traits."
  They report, from an earlier meta-analysis, "a mathematically projected average stability coefficient of
  0.71 for a retest interval of one day, up to 0.25 for a retest interval of ten years" (second-hand
  figure). On deliberate training: "it might be difficult to strengthen them without accompanying
  affective experiences." Roberts, O'Donnell & Robins 2004 (`ABS`, N = 298, four years): "life goals
  demonstrated high levels of rank-order stability" while "the mean importance of most life goals
  decreased over time". Bardi et al. 2009 (`ABS`, four longitudinal studies): "the greater the extent of
  life-changing events, the greater the value change found". Neel et al. 2016 examine links "to recent life
  experiences" (result not in abstract). Kenrick et al. 2010 mention "people stressing different goals as a
  function of past reinforcement history" in a passage they mark as speculative.

**Bearing on `DriveAdaptationPhase`.** The direction (motive strength shifts slowly with affect-laden
experience) has support (`published finding`, direction only). Nothing seen supports the form of its rule: the
reward formula, the log-count divisor, or a brake taken from the mean satisfaction of all needs. Satiation
in the sources is specific to one motive and temporary, or absent.

### B4. From motive to concern in appraisal

- Shuman, Sander & Scherer 2013 (`FT`: multifaceted valence section): "The determinant of goal
  conduciveness is the functionality or efficiency of a situation to satisfy needs, achieve goals, or
  confirm values." And: "The degree of goal conduciveness is directly determined by the degree of need
  satisfaction or goal attainment." Relevance is appraised through "novelty, pleasantness, and goal
  relevance"; implications through "causal attribution, outcome probability, discrepancy from expectations,
  goal/need conduciveness, and urgency."
- Coutinho et al. 2018 (`FT`: introduction): in the component process model, "First, the relevance of the
  event for the individual is assessed. Second, the implications or consequences of the event, and how they
  affect the individuals well-being are inferred."
- Frijda 1988 (`ABS`) names a "law of concern" among the laws of emotion elicitation. Its wording was not
  seen.
- Scherer 2009 (`ABS`) claims for the model a "capacity ... to predict individual differences in emotional
  responding"; the evidence was not seen.

So needs, goals and values as the yardstick for relevance and conduciveness is a `published model`
statement, seen in full text. **Which concerns are appraised is not fixed by any source seen.** The one
empirical study found, Griner & Smith 2000 (`ABS`), shows a dispositional motive shaping appraisal before
an event: "high levels of affiliative orientation were related to emphasizing the affiliative relevance of
the situation". It also reports a null: "Posttask, very few effects of affiliative orientation on
appraisal, emotion, or the participants' behaviors during the task were observed." One motive, one task.

### B5. Computational precedents

| System | Drive list | How personality enters | What was evaluated | Seen |
|---|---|---|---|---|
| Virtual Personalities (Read, Miller and colleagues) | Specific motives nested under an approach and an avoidance system; the list is taken from evolutionary analyses and motive taxonomies, the Talevich taxonomy among them (2017 paper). No fixed list was printed in the parts read | "Traits are modeled in terms of differences in the sensitivities of the motivational systems, the baseline activation of specific motives, and inhibitory strength" (Read et al. 2010, `ABS`). Wanting "is a multiplicative function of the relevant Environment cues and Interoceptive cues"; motives "compete for activation"; behaviour feeds back: "hanging out with friends reduces loneliness" (Read et al. 2018, `FT`: model, satiation, individual differences, conclusion) | Simulated populations with randomly varied motive parameters, exposed to many situations, gave "something like the Big Five structure" on factor analysis (Read et al. 2017, `FT`: overview, discussion). The authors' own limit: "what we have provided thus far is more akin to plausible computational models." No fit to human data was seen | `FT` 2017, 2018; `ABS` 2010 |
| Cues–tendencies–actions model (Revelle & Condon 2015) | None fixed | "traits are seen as rates of change in states in response to environmental cues" | Examples only, per abstract | `ABS` |
| PSI theory (Dörner), as described by Güss, Burger & Dörner 2017 | "five basic human needs: the existential needs (thirst, hunger, and pain avoidance), the sexuality need, and the social need for affiliation (group binding), the need for certainty (predictability), and the need for competence (mastery)" | Not described in the part read; the authors rate the theory high on individual differences in their own comparison table. For MicroPsi, Bach 2012 (`ABS`) offers "a possible approach of using them to model personality traits" | A thinking-aloud protocol from one problem-solving task, used as illustration. The paper states seven predictions across three theories (three of them for PSI) and tests none of them in the parts read | `FT` (Güss 2017); `ABS` (Bach 2012); `REC` (Bach 2015) |
| CLARION (Sun) | Not seen | Not seen. The paper titled "A model of personality should be a cognitive architecture itself" (Sun & Wilson 2014) is `REC` only | Not seen | `REC`; chapter abstracts name a motivational subsystem and nothing more |
| Motive profiles for artificial agents (Merrick & Shafi 2011) | achievement, affiliation, power | A "motive profile" of three strengths | "three experiments ... compare the goal-selecting behavior of artificial agents with different motive profiles with that of humans with corresponding motive profiles"; results "statistically similar to behavioral trends observed experimentally in humans" (details not seen) | `ABS` |
| Desire-driven agent (Wang et al. 2024, arXiv:2412.06435) | Eleven dimensions indoors: hunger, thirst, sleepiness, cleanliness, comfort, health, safeness, social connectivity, joy, passion, spiritual satisfaction; three more in a party scene: recognition, sense of control, sense of superiority. "inspired by the Theory of Needs (Maslow, 1943; McClelland, 1987)" | Profile adjectives with adverbs of degree are looked up in a predefined map to expected desire values: "the expected social connectivity value for extremely sociable Alice is 9, while for slightly sociable Alice, it is 7" | Judged "more human-like" than three baselines on naturalness, coherence and plausibility by a language model and human annotators; in one test three human annotators did better than every agent. Own limits: "we heuristically consider the dimensions of desires based on the features of environments"; desire values fall linearly | `FT`: introduction, method, experiments, limitations |
| Humanoid Agents (Wang, Chiu & Chiu 2023, arXiv:2310.05418) | "Basic needs (e.g. hunger, health and energy), Emotion and Closeness in Relationships" | Not stated in abstract | "supported with empirical experiments" (not seen) | `ABS` |
| Sophia; GARP; MindForm | Sophia: curiosity, mastery, relatedness. GARP: six needs, four Big Five axes, trust | As recorded | As recorded | `AUDIT` (2026-12-12: Sophia and GARP full text; MindForm proposal only) |
| Value-injected language models (Kang et al. 2023, arXiv:2310.17857) | Schwartz-type value distributions | Fine-tuning toward a target value profile | Predicting people's stated opinions and behaviours | `ABS` |

Two things stand out. First, the psychological models (Virtual Personalities, the cues–tendencies–actions
model) put personality inside the motive system: traits are what you get when motive strengths and
sensitivities differ. That is the opposite direction from deriving motives from traits. Second, every
language-model system seen picked its need list by hand and said so or gave a loose "inspired by"; none
tested one list against another, and none derived strengths from a published trait link.

Four arXiv searches for language-model agents with psychological needs or motives returned nothing more on
topic.

### B6. Hidden-role and social deduction settings

**Language-model studies.** In every study seen the wish to win is given by the rules, not by the
character:

- Golechha & Garriga-Alonso 2025 (arXiv:2504.04072, `ABS`): agents "exhibit long-term, open-ended deception
  as a consequence of the game objectives"; across 18 models, those "trained with RL are comparatively much
  better at producing deception than detecting it".
- O'Gara 2023 (arXiv:2308.01404, `ABS`): "The killer often denies their crime and accuses others, leading
  to measurable effects on voting outcomes."
- Chi, Mao & Tang 2024 (arXiv:2407.16521, `FT`: abstract, introduction, results table): "LLMs comprehend
  and follow game rules but need better strategies for deception. Performance varies with assigned
  personalities." The personalities are written archetypes, that is, briefing.
- Curvo 2025 (arXiv:2505.12923, `ABS`; 10 runs per model): stronger models "demonstrate superior deceptive
  capabilities yet exhibit disproportionate vulnerability to others' falsehoods".
- Light et al. 2023 (arXiv:2310.05036, `ABS`): a language-model good player won 22.2% against rule-based
  evil bots where a rule-based good bot won 38.2%.
- Xu et al. 2023 (arXiv:2309.04658, `ABS`): "strategic behaviors begin to emerge"; Wang et al. 2023
  (arXiv:2310.01320, `ABS`): recursive perspective-taking helps against deception; Bailis, Friedhoff & Chen
  2024 (arXiv:2407.13943, `ABS`): agents bid for the right to speak.

None varies motives, and none says what agents must want for the game to work.

**Human players.** No study of players' motives in hidden-role games was found. What the repository already
records as seen (`AUDIT`, abstracts, in `2026-12-01-social-inference-evidence.md`) is about behaviour and
detection (for example, hidden-role players speaking more), not motives.

**One nearby human finding.** Billet, McCall & Schaller 2023 (`ABS`, four studies N = 1,502 plus one of
174): when meeting someone, people "most highly prioritized learning about kin care and mate retention
motives", and the motives they most wanted to know "were perceived to be stable across time and to be
especially diagnostic of a person's trustworthiness, warmth, competence, and dependability." This is about
strangers in ordinary life, not game players. It does say that people read trustworthiness from others'
lasting motives, which is the judgment a hidden-role game asks for.

**The owner's six wants against the lists seen.**

| Want | Where a matching name appears in a list seen |
|---|---|
| Survive | Self-Protection (social motives); safety (hierarchy); Security–Personal (values); pain avoidance (PSI) |
| Belong | Affiliation: group and exclusion concern (social motives); relatedness; Social Contact, Acceptance (basic desires); affiliation (PSI, three motives) |
| Win | Achievement (three motives; values); Mastery & Competence (Talevich). In the game studies it is a rule, not a trait |
| Be trusted | No list seen names it. Nearest: prestige motive, "wanting to obtain admiration and respect" (Suessenbach); Honor, Acceptance (basic desires); exclusion concern |
| Dominate | Status (social motives); power (three motives); dominance motive, "wanting to coerce others into adhering to one's will" (Suessenbach); Power–Dominance (values) |
| Protect allies | Kin Care (social motives, family only); Benevolence–Caring and –Dependability (values); leadership motive, "wanting to take responsibility in and for one's group" (Suessenbach) |

No single list covers all six by name.

---

## Part C — What follows

Each candidate lists what could carry which label today, what it needs from the code, where a trait would
act twice, and the published findings it would have to reproduce. No candidate is recommended and no number
is proposed. Under the project rule the choice is made by test, not by argument.

### (i) A fixed published list, strengths derived from personality

*What it is.* Adopt one list unchanged and compute each motive's lasting strength from the character's
traits.

*Labels available.*

- `published model`: the list itself, if taken whole from one source (the seven social motives with their
  eleven subscales; the three needs; the three social motives; the sixteen desires; the nineteen values).
  Dropping or renaming items makes the remainder a `first principles` or `engineering choice` decision that
  must be argued (for example, that mating and kin motives have no objects in this game).
- `published finding`, direction only: each trait-to-motive link in B2 that was seen. For the social
  motives that is today: neuroticism with self-protection; agreeableness with group affiliation; negative
  affectivity with self-protection; detachment with independence and against closeness motives; antagonism
  with status and against kin care; Machiavellianism and psychopathy against affiliative motives; the
  Dark Triad and Honesty-Humility with desire for power (the abstract does not state the sign for
  Honesty-Humility).
- `unsourced`: every size. No coefficient for the social motives was seen. Also unsourced: the strength of
  a motive for a character with average traits, and the translation from the code's disposition labels
  (risk appetite, rule following, social orientation, autonomy) to the trait scales the links are published
  in.

*What the literature says against it.* Traits leave most motive variation unexplained (B2). A profile that
is a pure function of traits makes motives carry no information the traits did not already carry, which
contradicts "explanatory value beyond that of the Big Five" and "distinct constructs". The same point as a
test: in a simulated cast, motive scores must not be fully predictable from trait scores.

*Needs from the code.* A writer for `drive-intensity` nodes (none exists, A4); the node type, prompt
section, concern builder and behaviour-network injection already read them. A situation-input mapping for
each new motive name in `DriveCompetitionDetector` (today keyed by the demo's fourteen names, with a
language-model fallback on the description). A decision on the tier map, which is host-supplied.

*Where a trait would act twice.* If a trait sets a motive's strength, the same trait must not also push the
same wanting by another road in the same process. The roads that exist today are listed in A5: the
personality term in `DriveComposer` for the matching axis (social orientation would raise both an
affiliation motive and the affiliation axis); disposition weights on the behaviour-network inputs that the
motive also feeds; the disposition passed to appraisal alongside the motive-derived concern; the goal seeds
in `CognitiveGraphGenerator`; the fallback in `MindMapDriveSource`. Each pair needs a decision on which
term carries the trait, with the other removed under the first-principles rule.

*Benchmark findings to reproduce.* The directions above; discriminant structure (status and affiliation
separate; affiliation's three parts separate); motives adding to traits in predicting behaviour (Neel
abstract); dominance, prestige and leadership behaving differently (Suessenbach abstract).

### (ii) The same, with strengths adapted by experience

*What it adds.* Strengths start as in (i) and move with what happens to the character. This is what
`DriveAdaptationPhase` was built for.

*Labels available.*

- `published finding`, direction only: motive strength changes with life circumstances and affect-laden
  experience (Denzinger & Brandstätter); rank order is stable over short spans and less so over long ones
  (same source, second-hand figures; Roberts et al.); larger life events bring larger change, and conflicting
  motives move in opposite directions for values (Bardi et al.); deprivation raises wanting (Sheldon & Gunz;
  DeWall et al.).
- `contested`: satiation (B3).
- `unsourced`: the form and rate of the update rule; the event-to-motive map, which is host-supplied today
  and is the place where an author's taste would re-enter; the all-needs satisfaction brake.
- This candidate also answers the objection to (i): experience supplies the variation traits do not. That
  argument is `first principles`; the experience share of motive variation was not seen quantified.

*Needs from the code.* Everything in (i), plus an event-to-motive map that is not written per character.
The published handle for it is the definition of a motivational system as starting from "a template for
recognizing a particular class of relevant environmental threats or opportunities" (Kenrick et al. 2010):
the map would be per motive, the same for every character.

*Where something would act twice.* Here the risk is one experience acting twice. Rejection already raises
the affiliation axis through relationship strain in `AffiliationDrive`; if it also raises a lasting
affiliation motive in the same tick, one event moves wanting by two roads. The published models separate
the two by time scale (state now; strength slowly), which is a way to argue the split, not a licence for
both.

*Benchmark findings.* Deficit raises the matching desire; surplus does not lower stated desire but does
lower effort on tasks framed as earning what is already had (the two satiation findings, each on its own
measure); exclusion raises interest in new partners and not in the excluders (`AUDIT`); rank order of
strengths across a cast stays high across a short run and drifts over a long one; frustration followed by
the sequence invigoration, aggression, depression, recovery (Klinger, abstract only). As a guard against
over-reaction: incidental cues alone should not produce large behaviour shifts (Shanks et al.).

### (iii) Motives formed purely from experience, no fixed list

*What it is.* The character has no named motives at the start; concerns arise from commitments it makes.

*Labels available.* `published model` for the unit (current concern with onset at commitment and offset at
consummation or disengagement; personal striving; personal project) and for heightened response to
concern-related cues. `unsourced` for what makes anything worth committing to in the first place: the
abstracts seen describe the life of a concern, not where an incentive gets its pull.

*What the literature says against it.* The Talevich critique (repetitive, context-bound, incomplete, not
comparable across people). And a first-principles gap: with no prior source of value, the language model's
own tendencies choose the concerns, which is an unlabelled source.

*Needs from the code.* Least new machinery: active goals already become appraisal concerns
(`AppraisalTickParticipant.buildActiveConcerns`). Missing is a published rule for commitment and
disengagement.

*Where a trait would act twice.* Nowhere new, since traits are not used to set motives.

*Benchmark findings.* Striving value and past fulfilment go with positive affect; "striving ambivalence and
between-striving conflict" go with negative affect (Emmons 1986, 84 reports over three weeks; n of people
not in abstract); the disengagement cycle after frustration; cue sensitivity while a concern is live.

### (iv) Keep only the four axes

*What it is.* No lasting motives; characters differ only through the personality term on four state
signals.

*Labels available.* `published finding`, direction only, for a felt deficit raising the matching desire
on competence, relatedness and autonomy (Sheldon & Gunz), which is what three of the axes compute in
spirit. `published model` (abstract only) for those three names. `unsourced` for curiosity as a fourth
member of that set and for every formula.

*What the literature says against it as a full answer.* People differ in which motives are "chronically
prioritized" (Kenrick et al. 2010, citing others). The three needs are requirements for well-being and
were not offered as a list of what people want; they have no place for status, power or self-protection,
which the target game needs. With (iv) alone the six wants in B6 can only come from the game's rules, and
then all characters want them equally.

*Where a trait would act twice.* Nothing new; the existing pairs in A5 remain.

*Benchmark findings.* The deficit findings above. It cannot reproduce any finding about lasting
differences in status, power or self-protection motives, because it has no such variable.

### (v) What else the literature suggests

**(v-a) Two levels, not two kinds.** A lasting strength per motive, and a momentary level produced by that
strength together with cues and deprivation. `published model` for the shape: wanting as "a multiplicative
function" of cue and internal state, with competition between motives (Read et al. 2018); cue sensitivity
depending on the person (Kenrick et al. 2010); traits as "rates of change in states in response to
environmental cues" (Revelle & Condon, abstract). In code terms the four axes and the character drives stop
being categories (`BASELINE`, `CHARACTER`) and become the momentary and the lasting side of one variable;
the affiliation axis would be the momentary side of an affiliation motive. The authors' own caveat applies:
these are "plausible computational models", not fitted ones. A scripted check exists for the shape: with
zero cue, a strong motive produces no wanting, and the reverse.

**(v-b) Personality as motive parameters.** Reverse the direction of (i): the character's lasting
differences *are* its motive strengths, sensitivities and restraint, and trait descriptions are read off
them. `published model` (Read et al. 2010 abstract; 2017 and 2018 full text). The published check is
specific: vary the motive parameters at random across a large simulated cast, run them through many
situations, factor the behaviour, and "something like the Big Five structure" should appear. This removes
the double-action problem by construction, because a trait is no longer a second input. Its cost is that
the repository's personality model is trait-first. The paper whose title makes this claim for cognitive
architectures in general (Sun & Wilson 2014) was not seen.

**(v-c) What a character says it wants and what moves it may differ.** `published finding`: story-based
and self-reported motives correlate at about 0.13 overall, and for power the interval includes zero
(Köllner & Schultheiss); the two "relate to different classes of behavior" (McClelland et al. 1989).
`CharacterDrivePromptSection` prints each motive with a percentage into the prompt, which is the
self-report channel; the behaviour network and appraisal are the other channel. Whether the same number
should feed both is an open design question the literature raises and does not settle for artificial
characters. In a hidden-role game a gap between stated and operating motives is part of the game.

**(v-d) Role goals from the game, character motives as the manner.** In every language-model study seen,
the objective comes from the rules and produces deception without any motive model (B6). Winter et al.
1998: "Traits channel the behavioral expression of motives". On this reading "win" and "survive" are
scenario facts every player holds, and the character's own motives (status, belonging, self-protection)
decide how it pursues them and what it risks for them. Whether rule-given objectives count as briefing is
the owner's call, not a literature question.

*Owner's decision, 2026-12-13:* rule-given aims are not briefing. Aims that the rules give every player alike
(win, survive) are scenario facts; a character's own motives decide how it pursues them.

**(v-e) Wants and oughts.** Values come with a tested conflict structure (compatible values move together,
conflicting ones apart) that motive lists lack. `DriveCompetitionDetector` currently infers competition
from overlapping situation inputs; the values circle is a `published model` of which aims oppose each
other. It is a model of what people think important, so it could carry the label only for a term that
means that.

### Testing order, following the project process

1. *Name the human measure for each term.* For a lasting motive strength: a subscale of the chosen
   inventory. For a momentary level: state desire or effort on a framed task. For what a character says it wants: a
   self-report item. A source about need satisfaction or about values counts neither for nor against a term
   about wanting.
2. *Read what is still unread* (see the section *Not confirmed*): above all the Big Five table in Neel et al. 2016, the
   effect sizes in the two maladaptive and dark trait papers, and Sun & Wilson 2014.
3. *Benchmark findings, each with what was seen:* collected in the candidate sections above. Those seen in
   full text are the cue-by-state shape, the satiation result on framed tasks, the implicit–explicit
   correlations and the stability review. The rest are abstracts and give direction only.
4. *Scripted pipeline, predictions written first.* What can be tested without a model call: sign of each
   trait-to-motive link; motive scores not fully predictable from traits across a generated cast; the
   zero-cue and zero-strength cases; deficit raises level; rank-order stability over short and long runs;
   one event not moving wanting by two roads (a census of A5); for (v-b), factor structure of simulated
   behaviour.
5. *Small real-model run, exact n, blind judges, predictions first.* No published human finding was found
   that links a motive profile to behaviour in a hidden-role game. Any prediction there is `first
   principles` at best, and any result is `own experiment`: it can show that a term has an effect or that
   judges find the play more believable, not how people differ.

---

## Not confirmed

- **CLARION.** Its drive list, how personality enters, and the argument of Sun & Wilson 2014: record only.
- **Wahba & Bridwell 1976**, the review of the hierarchy's empirical record: record only.
- **Maslow 1943**: record and first lines of abstract only. The diary's claim that the hierarchy was later
  softened by its author was not checked.
- **Neel et al. 2016**: full text not reachable. No n, no Big Five coefficients, no reliability figures.
- **Effect sizes** in Zeigler-Hill & Hobbs 2017, Jonason & Zeigler-Hill 2018, Engeser & Langens 2010,
  Parks-Leduc et al. 2015, Lee et al. 2013: not seen. Jonason & Ferrell 2016 and Kajonius, Persson &
  Jonason 2015: titles only.
- **Vukasović Hlupić et al. 2022** (needs and Big Five meta-analysis), **Vansteenkiste, Ryan & Soenens
  2020** (extra candidate needs), **Chen et al. 2015** (need strength across cultures): record only.
- **Murray's need list; full definitions of the sixteen desires; the step from fifteen factors to sixteen
  desires**: not seen.
- **Frijda's law of concern** (wording); Lazarus 1991; Scherer 2001; Smith & Kirby 2009; Smith & Pope 1992:
  not seen. Griner & Smith 2000 is abstract only.
- **Stability figures 0.71 and 0.25** are second-hand (reported in a review from a book chapter).
- **MicroPsi's own drive list and its personality mechanism; FAtiMA-PSI (Lim et al.); details of Merrick &
  Shafi's human comparison; Humanoid Agents' experiments; whether AgentSociety models needs**: not seen.
- **A 2026 preprint on twelve-month stability of the social motives** (Bazaz et al.): record only.
- **Human hidden-role play and motives**: nothing found. This is an absence in a limited search, not a
  finding that no such work exists.
- **Measurement invariance of the social motives inventory across countries**: not reported in the sections
  read of the 42-country paper; the paper has supplementary material that was not read.
- **The repository's provenance register** is absent from this checkout, so current labels for the terms
  in Part A could not be checked against it.
- **Sources behind ten of the fourteen named motives** were not found in the research document parts read.
- Google Scholar was not used.

## Blocked hosts that would have helped

Refused by the session proxy, or reachable only through a refused host. None was retried.

| Host | Effect | What it would have given |
|---|---|---|
| `www.google.com`, `www.gstatic.com` | PubMed Central pages in the browser stop at a reCAPTCHA check. Full texts were taken from the NCBI E-utilities service instead | Nothing lost in the end |
| `api.osf.io` | OSF pages render as "Page Not Found"; direct download returned an error | Neel et al. 2016 (open copy); Thielmann et al. 2020 |
| `idp.springer.com` | Springer article pages redirect there and fail | Vansteenkiste et al. 2020; Chen et al. 2015; Vukasović Hlupić et al. 2022; Sun 2009; Chulef et al. 2001; Bach 2015 |
| `sdfestaticassets-us-east-1.sciencedirectassets.com` | ScienceDirect pages load without their content | Sun & Wilson 2014; Wahba & Bridwell 1976; Revelle & Condon 2015 (open); Li & Benson 2022 (open); Jonason & Zeigler-Hill 2018; Jonason & Ferrell 2016; Kajonius et al. 2015; Del Giudice 2022; Schönbrodt & Gerstenberg 2012 |
| `challenges.cloudflare.com` | CORE search stops at a browser check | Open copies of several closed papers |
| `www.mdpi.com` (allowed, but answered with an access-denied page) | Article not shown | Desmet & Fokkinga 2020 full text |
| `static.arxiv.org`, `use.typekit.net` | Styling only; arXiv pages were readable | Nothing lost |

Open copies were located on hosts outside the allowed list and were not attempted:
`pure.ed.ac.uk` (Suessenbach et al. 2019), `epub.ub.uni-muenchen.de` (Schönbrodt & Gerstenberg 2012),
`cupola.gettysburg.edu` (Wilkowski et al. 2020), `biblio.ugent.be` (Moors et al. 2013; Vansteenkiste & Ryan
2013), `archive-ouverte.unige.ch` (Scherer 2009), `kclpure.kcl.ac.uk` (Shanks et al. 2015),
`repository.ceibs.cn` (Read et al. 2010), `avesis.tedu.edu.tr` (Schwartz et al. 2012), `dipot.ulb.ac.be`
(Chen et al. 2015), `scholarworks.gvsu.edu` (Schwartz 2012 overview), `www.cambridge.org` (Heck et al.
2018), `psychclassics.yorku.ca` (Maslow 1943).

## Sources and what was seen

Read on 2026-12-13. Full texts came from NCBI E-utilities, Europe PMC or arXiv HTML; abstracts from
OpenAlex, Semantic Scholar or the arXiv API. Saved copies stay outside the repository.

**Full text (sections named in the text above)**

- Kenrick, Griskevicius, Neuberg & Schaller (2010). Renovating the pyramid of needs. *Perspectives on
  Psychological Science*. doi:10.1177/1745691610369469
- Talevich, Read, Walsh, Iyer & Chopra (2017). Toward a comprehensive taxonomy of human motives. *PLOS
  ONE*. doi:10.1371/journal.pone.0172279
- Köllner & Schultheiss (2014). Meta-analytic evidence of low convergence between implicit and explicit
  measures of the needs for achievement, affiliation, and power. *Frontiers in Psychology*.
  doi:10.3389/fpsyg.2014.00826
- Pick et al. (2022). Fundamental social motives measured across forty-two cultures in two waves.
  *Scientific Data*. doi:10.1038/s41597-022-01579-w
- DeWall, Baumeister & Vohs (2008). Satiated with belongingness? *Journal of Personality and Social
  Psychology*. doi:10.1037/a0012632
- Denzinger & Brandstätter (2018). Stability of and changes in implicit motives. *Frontiers in
  Psychology*. doi:10.3389/fpsyg.2018.00777
- Read, Smith, Droutman & Miller (2017). Virtual personalities: using computational modeling to understand
  within-person variability. *Journal of Research in Personality*. doi:10.1016/j.jrp.2016.10.005
- Read, Brown, Wang & Miller (2018). The Virtual Personalities neural network model: neurobiological
  underpinnings. *Personality Neuroscience*. doi:10.1017/pen.2018.6
- Güss, Burger & Dörner (2017). The role of motivation in complex problem solving. *Frontiers in
  Psychology*. doi:10.3389/fpsyg.2017.00851
- Shuman, Sander & Scherer (2013). Levels of valence. *Frontiers in Psychology*.
  doi:10.3389/fpsyg.2013.00261
- Coutinho, Gentsch, van Peer, Scherer & Schuller (2018). Evidence of emotion-antecedent appraisal checks
  in electroencephalography and facial electromyography. *PLOS ONE*. doi:10.1371/journal.pone.0189367
- Wang et al. (2024). Simulating human-like daily activities with desire-driven autonomy. arXiv:2412.06435
- Chi, Mao & Tang (2024). AmongAgents. arXiv:2407.16521

**Abstract only**

Baumeister & Leary 1995 (doi:10.1037/0033-2909.117.3.497); Bardi et al. 2009 (doi:10.1037/a0016617);
Bernard et al. 2005 (doi:10.3200/mono.131.2.129-184); Billet, McCall & Schaller 2023
(doi:10.1177/01461672211069468); Deci & Ryan 2000 (doi:10.1207/s15327965pli1104_01); Desmet & Fokkinga
2020 (doi:10.3390/mti4030038); Dweck 2017 (doi:10.1037/rev0000082); Emmons 1986
(doi:10.1037/0022-3514.51.5.1058); Engeser & Langens 2010 (doi:10.1111/j.1467-9450.2009.00773.x); Frijda
1988 (doi:10.1037/0003-066x.43.5.349); Griner & Smith 2000 (doi:10.1177/0146167200268007); Heck et al.
2018 (doi:10.1017/s1930297500009232); Jonason & Zeigler-Hill 2018 (doi:10.1016/j.paid.2018.05.031);
Klinger 1975 (doi:10.1037/h0076171); Lee et al. 2013 (doi:10.1002/per.1860); Little 1983
(doi:10.1177/0013916583153002); McClelland, Koestner & Weinberger 1989 (doi:10.1037/0033-295x.96.4.690);
Merrick & Shafi 2011 (doi:10.1177/1059712310395953); Neel et al. 2016 (doi:10.1037/pspp0000068); Olson &
Weber 2004 (doi:10.2466/pr0.95.3.795-802); Pang & Schultheiss 2005 (*Journal of Personality Assessment*
85(3)); Parks-Leduc, Feldman & Bardi 2015 (doi:10.1177/1088868314538548); Read et al. 2010
(doi:10.1037/a0018131); Reiss & Havercamp 1998 (doi:10.1037/1040-3590.10.2.97); Reiss 2004
(doi:10.1037/1089-2680.8.3.179); Revelle & Condon 2015 (doi:10.1016/j.jrp.2014.12.006); Roberts, O'Donnell
& Robins 2004 (doi:10.1037/0022-3514.87.4.541); Scherer 2009 (doi:10.1080/02699930902928969); Schwartz et
al. 2012 (doi:10.1037/a0029393); Shanks et al. 2015 (doi:10.1037/xge0000116); Sheldon et al. 2001
(doi:10.1037/0022-3514.80.2.325); Sheldon & Gunz 2009 (doi:10.1111/j.1467-6494.2009.00589.x); Sheldon 2011
(doi:10.1037/a0024758); Suessenbach et al. 2019 (doi:10.1002/per.2184); Taormina & Gao 2013
(doi:10.5406/amerjpsyc.126.2.0155); Tay & Diener 2011 (doi:10.1037/a0023779); Thielmann, Spadaro & Balliet
2020 (doi:10.1037/bul0000217); Vansteenkiste & Ryan 2013 (doi:10.1037/a0032359); Wilkowski et al. 2020
(doi:10.1037/pspp0000268); Winter et al. 1998 (doi:10.1037/0033-295x.105.2.230); Zeigler-Hill & Hobbs 2017
(doi:10.1521/jscp.2017.36.2.87); Bach 2012 (doi:10.4018/jse.2012010104); arXiv:2310.05418, 2310.17857,
2502.08691, 2504.04072, 2308.01404, 2505.12923, 2310.05036, 2309.04658, 2310.01320, 2407.13943.

**Record only (no claim rests on these)**

Maslow 1943 (doi:10.1037/h0054346); Wahba & Bridwell 1976 (doi:10.1016/0030-5073(76)90038-6); Sun & Wilson
2014 (doi:10.1016/j.cogsys.2014.02.001); Sun 2009 (doi:10.1007/s12559-009-9005-z); Bach 2015
(doi:10.1007/978-3-319-21365-1_1); Vansteenkiste, Ryan & Soenens 2020 (doi:10.1007/s11031-019-09818-1);
Chen et al. 2015 (doi:10.1007/s11031-014-9450-1); Vukasović Hlupić et al. 2022
(doi:10.1007/s12144-022-04158-9); Chulef, Read & Walsh 2001 (doi:10.1023/a:1012225223418); Schönbrodt &
Gerstenberg 2012 (doi:10.1016/j.jrp.2012.08.010); Del Giudice 2022 (doi:10.1016/j.neubiorev.2022.104967);
Jonason & Ferrell 2016 (doi:10.1016/j.paid.2016.01.039); Kajonius, Persson & Jonason 2015
(doi:10.1016/j.paid.2014.12.055); Lim et al. 2010 (doi:10.1007/s10458-010-9161-2); Bazaz et al. 2026
(doi:10.2139/ssrn.6175180).
