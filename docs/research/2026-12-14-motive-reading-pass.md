# Motive system: reading pass on the protocol's open items

Date: 2026-12-14. Status: **reading note**. No code was changed, nothing was run in the pipeline, and no
prediction, candidate or decision in the protocol was altered.

Companion: [`2026-12-13-motive-system-protocol.md`](2026-12-13-motive-system-protocol.md) ("the protocol").
Item numbers (O1–O12), candidates (C0–C4), predictions (M1–M16), benchmarks (B1–B18), lists (L1–L8) and
criteria (K1–K6) are the protocol's.

## Method and what "seen" means

- Pages were opened in a browser (Playwright, Chromium) in this session. Bibliographic records and abstracts
  came from api.openalex.org. Only bibliographic terms were sent.
- Marks, as in the protocol: `FT` full text seen in this session (the parts read are named), `ABS` abstract
  only, `REC` bibliographic record only. "Second-hand" means a number or claim seen quoted inside another
  paper's full text.
- A number is given only where it was seen, with its table or section. Anything we computed from seen numbers,
  and every inference, is marked **ours** (`first principles`).
- Blocked in this session, so not readable: osf.io (HTTP 403), core.ac.uk and journals.sagepub.com (bot
  challenge), pmc.ncbi.nlm.nih.gov (bot challenge) and pubmed.ncbi.nlm.nih.gov (403), link.springer.com
  (redirects to a sign-in host the network refuses). No challenge was worked around. Europe PMC's full-text
  service worked for some papers and returned server errors for others.

### Sources read

| Key | Citation | URL fetched | Seen |
|---|---|---|---|
| S1 | Talevich, Read, Walsh, Iyer & Chopra (2017). Toward a comprehensive taxonomy of human motives. *PLoS ONE* 12(2): e0172279 | `https://journals.plos.org/plosone/article?id=10.1371/journal.pone.0172279`; Table 2 and Fig 2 as images from the same page | `FT`: abstract, introduction, methods, results, discussion, limitations, conclusion. Table 2 (the 161 items by cluster) and Fig 2 (the five levels) read as images, Table 2 at reduced resolution. Table 1 and Fig 1 not read |
| S2 | Pick, Ko, Kenrick, Wiezel, Wormley, Awad et al. (2022). Fundamental social motives measured across forty-two cultures in two waves. *Scientific Data* 9 | `https://www.ebi.ac.uk/europepmc/webservices/rest/PMC9380674/fullTextXML` | `FT`: background, Table 1 (motive descriptions and sample items), Tables 3 and 4 (means and SDs by country and overall), data records, technical validation. Supplement not seen |
| S3 | Dörendahl, Greiff & Niepel (2021). Assessing 16 fundamental motives with fewer than 50 items: development and validation of the German 16 Motives Research Scales (16mrs). *Frontiers in Psychology* 12: 562371 | `https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2021.562371/full` | `FT`: abstract, introduction (parts), Study 3 method and results, Tables 3, 4 and 5, discussion (parts). Studies 1–2 and the supplement not read |
| S4 | Read, Brown, Wang & Miller (2018). The Virtual Personalities neural network model: neurobiological underpinnings. *Personality Neuroscience* 1 | `https://www.ebi.ac.uk/europepmc/webservices/rest/PMC6223645/fullTextXML` | `FT`: overview, model structure, motivation system, satiation and consummation, individual differences, conclusion. Re-read for O4 (the survey had already read it) |
| S5 | Neel, Kenrick, White & Neuberg (2016). Individual differences in fundamental social motives. *JPSP* 110(6), 887–907 | `https://api.openalex.org/works/https://doi.org/10.1037/pspp0000068` | `ABS` |
| S6 | Suessenbach, Loughnan, Schönbrodt & Moore (2019). The dominance, prestige, and leadership account of social power motives. *European Journal of Personality* 33(1), 7–33 | `https://api.openalex.org/works/https://doi.org/10.1002/per.2184` | `ABS` |
| S7 | Sheldon & Schüler (2011). Wanting, having, and needing: integrating motive disposition theory and self-determination theory. *JPSP* 101(5), 1106–1123 | `https://api.openalex.org/works/https://doi.org/10.1037/a0024952` | `ABS` |
| S8 | Schüler, Baumann, Chasiotis, Bender & Baum (2018). Implicit motives and basic psychological needs. *Journal of Personality* 87(1), 37–55 | `https://api.openalex.org/works/https://doi.org/10.1111/jopy.12431` | `ABS` |
| S9 | Wilkowski, Fetterman, Lappi, Williamson, Leki, Rivera & Meier (2020). Lexical derivation of the PINT taxonomy of goals. *JPSP* 119(5), 1153–1187 | `https://api.openalex.org/works/https://doi.org/10.1037/pspp0000268` | `ABS` (the protocol already had it as `ABS`) |
| S10 | Engeser & Langens (2010). Mapping explicit social motives of achievement, power, and affiliation onto the five-factor model of personality. *Scandinavian Journal of Psychology* 51(4), 309–318 | `https://api.openalex.org/works/https://doi.org/10.1111/j.1467-9450.2009.00773.x` | `ABS` (no numbers in it) |
| S11 | Dweck (2017). From needs to goals and representations. *Psychological Review* 124(6), 689–719 | `https://api.openalex.org/works/https://doi.org/10.1037/rev0000082` | `ABS` |
| S12 | Read, Monroe, Brownstein, Yang, Chopra & Miller (2010). A neural network model of the structure and dynamics of human personality. *Psychological Review* 117(1), 61–92 | `https://api.openalex.org/works/https://doi.org/10.1037/a0018131` | `ABS` (as before) |
| S13 | Zeigler-Hill & Hobbs (2017). The darker aspects of motivation. *J. Social and Clinical Psychology* 36(2), 87–107 | `https://api.openalex.org/works/https://doi.org/10.1521/jscp.2017.36.2.87` | `ABS` (as before; no effect sizes in it) |

Second-hand only: Olson & Weber (2004), through S3's introduction.
Record only (`REC`), nothing may be claimed from them: Chen et al. (2015) *Motivation and Emotion* 39(2);
Vansteenkiste, Ryan & Soenens (2020) *Motivation and Emotion* 44(1); Schönbrodt & Gerstenberg (2012) *J.
Research in Personality*; Jonason & Zeigler-Hill (2018) *Personality and Individual Differences*.
Fetched and set aside as a different measure: the Bernese Motive and Goal Inventory paper (*Frontiers in
Psychology* 2019, doi 10.3389/fpsyg.2018.02785; motives for doing sport; `https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2018.02785/full`).
It counts neither for nor against anything here.

Count: 4 full text; 9 abstract only (S7, S8, S10 and S11 are new to the project; S5, S6, S9, S12 and S13 were
already held as `ABS` and were re-fetched); 4 record only.

---

## 1. Lasting motives, the four drives, and the Talevich taxonomy

**Question** (protocol, last bullet but one of the owner's-decision note). How do lasting motives relate to
(a) the four momentary drives (curiosity, competence, affiliation, autonomy) and (b) the goal taxonomy already
used for affinity domains? Do they extend the four, sit under them, or replace them? Is a small set of basic
needs the same construct as a large motive list, seen at another level?

### 1.1 What the sources show

**S1 (`FT`). What the taxonomy's hierarchy is made of.**

- The hierarchy is built from *similarity* sorts, on purpose not from importance ratings. 489 U.S. residents
  each sorted 161 motive statements into groups (methods; sample demographics); Ward clustering on
  co-occurrence counts (results). The introduction ("Selecting a basis for structure: importance vs.
  similarity") says the two give different information: similarity gives "a conceptual, meaning based
  structure", importance gives how strength is allocated, and "our work will focus on measuring the similarity
  between motives and not on their importance."
- Five levels. Fig 2's column headers read "V-level (44 clusters)", "W (24)", "X (14)", "Y (9)", "Z(3)". The
  W labels in the same figure run W1 to W25, so the header count and the labels disagree in the source.
  The intermediate levels were found by drawing vertical lines across the dendrogram at even intervals and
  keeping the cuts the three senior authors found coherent (results, "Overall solution"). So V and the cuts
  for W, X and Y carry author judgement; the paper says so.
- What it says about higher-level groupings: the top is Meaning (Z1), Communion (Z2), Agency (Z3); "This
  discovery of meaning motivations as being distinct from agency and communion is unique to this work."
  Power (X9) falls under Communion, which the authors call "an anomaly".
- What it says about basic needs. Results ("Agency & communion motives in theory"): "Relatedness is akin to
  Communion while Competence and Autonomy are aspects of Agency", pointing to Confidence & Autonomy (V36) and
  Self-Regulation (V37) under Mastery & Competence (Y8). Discussion ("Self-determination theory"): autonomy
  "is also strongly represented, particularly within some aspects of our Meaning (Z1) cluster." **The paper
  places autonomy in two different branches in two sections.** The correspondence with the three needs is
  called "at least roughly" similar; no data link the two.
- Hierarchy kind. On Maslow (discussion): that hierarchy "is not based on conceptual relationships. Rather it
  is based on a hierarchy of need satisfaction … In contrast, our hierarchy is based on conceptual
  relationships". So a level in S1 is a level of abstraction of meaning. It is not an order of priority and
  not a statement that a parent's strength produces its children's.
- Motives against values (discussion, Schwartz): after the sentence the protocol quotes, the paper goes on:
  "Motives are more reflective of the situation, in adaptive response to it, whereas values are supposed to be
  more reflective of the person". The source the protocol uses to separate motives from values describes
  motives as the *more situational* of the two.
- How the authors use it for strength (discussion, "Use of the taxonomy in predicting behavior"): pick a level
  (the 44-cluster level or the 14-cluster level are the two named), have participants Q-sort the motives by
  importance into a forced quasi-normal distribution, then rate how a choice helps or hinders each. No
  subscale statistics (means, SDs, reliabilities, retest) appear in the paper.
- Where the model's four drive names fall, from Table 2 (item texts read from the table image):
  "Being curious" is one item of Exploration V12 (→ W9 → Openness to Experience X5 → Self-Actualization Y3 →
  **Meaning**). "Being self-sufficient, independent", "Being in full control of ones life" and "Setting and
  following my own guidelines" are in Confidence & Autonomy V36 (→ Self-Efficacy W21 → X12 → Y8 → **Agency**).
  "Mastering what I set out to do", "Being highly competent" are in Mastery & Perseverance V34 (→ Achievement
  W20 → X12 → Y8 → **Agency**). "Being part of a social group", "Having close friends" are in Social Life &
  Friendship V22 (→ Relate & Belong W13 → Security & Belonging X8 → Social Relating Y5 → **Communion**).

**S7 (`ABS`). Wants and needs measured side by side.** Four studies. Motive dispositions toward achievement
and affiliation ("wanting") predicted the matching feelings of competence and relatedness ("having"), and
those predicted well-being. "in no studies did motive dispositions moderate the effects of corresponding
need-satisfaction on well-being." The authors' reading: needs are "both motives that instigate and outcomes
that reward behavior". Measures: explicit motive dispositions (Study 4 also an implicit one), felt need
satisfaction, well-being. No numbers in the abstract.

**S8 (`ABS`). Where the two traditions do not line up.** A review. It names three places where
self-determination theory and motive disposition theory are "still decoupled or even contradictory": the
implicit power motive and the need for autonomy are "noncorresponding concepts"; motive disposition theory
splits each motive into hope and fear parts and the other theory does not; and only one of the two separates
an implicit from an explicit system.

**S3 (`FT`). A sixteen-motive want inventory against the three-motive one**, same German sample (Table 5,
Spearman, n = 174; 16mrs scales against the Unified Motive Scales, UMS-6):

- Near-identity for some pairs: Affiliation with Social Participation .78; Power with Dominance .76 and with
  Status .64.
- Achievement spreads over several: Curiosity .62, Status .52, Dominance .50.
- Some of the sixteen are almost unrelated to all five UMS scales: Retention (largest .12), Structure (largest
  .12), Autonomy (largest .26, with Achievement).
- The authors' conclusion (discussion): the sixteen "cannot be completely reduced" to the UMS motives.
- In this inventory **Curiosity, Autonomy and Social Participation are lasting motive scales** on which
  people differ (Table 3: M and SD on a 0–5 scale: Curiosity 3.52, 0.97; Autonomy 3.47, 0.77; Social
  Participation 2.74, 1.00). There is no scale named competence. Autonomy has α = 0.55 (Table 3), which the
  authors flag as too low.

**S9 (`ABS`). A top level derived from strength instead of meaning.** 1,060 goal words; two samples (total
n = 1,026) rated *commitment* to each; principal components gave four: Prominence, Inclusiveness, Negativity
Prevention, Tradition. That is a different top level from S1's three, obtained from a different kind of
judgement (how much I want it, against what goes with what).

**S11 (`ABS`).** A theory in which basic needs come first and people build goals and mental representations
in pursuing them. The abstract does not name the needs. Theory, not a finding.

**S4 (`FT`) and S12 (`ABS`).** In this published model specific motives are "nested" in two broad systems,
Approach and Avoidance (S4 names "dominance, social affiliation, mating" and "avoid physical harm, avoid
social rejection"). People differ in "the baseline sensitivities of the two broad systems, as well as in the
baseline activation of the specific goals". A model's structure, not a human finding.

### 1.2 What they do not show

- No source seen tests whether the three basic needs and a large motive list are one construct at two levels.
  S1 asserts a rough likeness from the cluster picture; S7 measures wants and need satisfaction as two
  variables joined by a path.
- No source seen gives the *strength* structure of the S1 motives: whether people who want one V-cluster
  strongly also want its siblings. S1 states its structure is not that. S9 is the nearest (strength-based) and
  it yields different top-level groups; only its abstract was seen.
- Nothing seen treats curiosity as a fourth basic need. In S1 it is one item of 161; in S3 it is one of
  sixteen wants.
- Nothing seen is about momentary levels of these motives. All of the above is about lasting self-report.
- S1 is one U.S. sample; the authors say "there are more motives to be added".

### 1.3 Consequences (ours, `first principles`, from the findings above)

1. **The four drives are not a level of the taxonomy, and not its top.** On the items seen they sit at the
   V level in three different Z branches (curiosity under Meaning; competence and autonomy under Agency;
   affiliation under Communion), and S1 itself is inconsistent about autonomy. So "the new motives sit under
   the four" has no support in what was seen: the four do not partition the taxonomy. "The new motives extend
   the four" (the four are particular members of a larger set of wants) is the reading that agrees with S1
   Table 2 and with S3, where curiosity, autonomy and social participation are three wants among sixteen.
   This narrows the open question; it does not settle it, because no source seen gives these four any special
   standing *as wants*. Three of them are given special standing as *needs for well-being*, which the
   protocol already rules a different measure.
2. **Wants and needs are two measures with a published path between them** (S7, `ABS`, direction only):
   wanting → having → well-being, and the strength of the want did not change what having did for well-being.
   For the model this says a lasting motive strength (P1) should feed how much of a thing a character seeks
   and gets, and should *not* be a multiplier on what satisfaction does to the character afterwards. That is
   a constraint for any candidate that lets strength scale satiation. It is one abstract, on achievement and
   affiliation only.
3. **The taxonomy answers "which content", not "how strongly".** S1's levels tell what an affinity domain
   contains. They license grouping and naming. They do not license deriving a child's strength from a
   parent's, or spreading an affinity strength over its siblings; that would be an unsourced claim about
   strength covariance, on which S1 is silent by design.
4. **A reading that needs no third store** (consistent with the protocol's "Where this lands"): an affinity
   strength is P1 for a content area named in the taxonomy; a drive axis is P2, the momentary level, for the
   few content areas that have one today. Under that reading each existing axis has a home in the taxonomy
   (affiliation ↔ Relate & Belong W13 / V22; competence ↔ Achievement W20 / V34; autonomy ↔ Confidence &
   Autonomy V36; curiosity ↔ Exploration V12, a single item). This mapping is ours, made from item texts; no
   source makes it. It also makes road a and road c visible as two roads to the same wanting for those four.
5. **The six wants of the target game, against S1 Table 2** (the survey had not mapped L6). Items seen:
   belong — "Being part of a social group" (V22); be trusted — "Having other people trust you" (Respected
   V5, under Highly Regarded W4, Meaning); dominate — "Controlling others" (Control of Others V29) and,
   separately, lead — "Being a leader, being in charge" (Leadership V30); win — "Beat people in a
   competition" (Better than Others V28); survive — "Feeling safe and secure" (V27), "Avoiding physical harm"
   (V16). Protect an ally — no item seen (nearest: "Being loyal" V2, "Helping others" V3, "Providing for ones
   family" V42). So L6 names five of the six, including "be trusted", which the protocol says no list names.
   A dated correction line was added under the protocol's section 5.1.
6. **But L6 still fails K3 on what was seen.** S1 offers a Q-sort importance procedure, not subscales with
   published statistics. Under decision rule 5.3 step 1, L6 is not eligible. Whether a forced-distribution
   Q-sort at a chosen level counts as "a published self-report subscale" is the owner's call; if it does, L6
   would lead on K6. Note that a forced distribution fixes every person's mean and spread, so it yields ranks
   within a person and no between-person CV; `c = ρ × CV / σ_F` could not be computed from it.

### 1.4 A discrepancy in the existing taxonomy spec

`docs/specs/2026-10-11-goal-motivation-taxonomy-rnd.md` lists level W and X labels that differ from S1 Fig 2
as read here:

| Code | Spec | S1 Fig 2 (seen) |
|---|---|---|
| X1 | Social Values & Morals | Morals & Values |
| X2 | Help Others & Highly Regarded | Virtues |
| X6 | Avoid Harm/Stress/Rejection/Conflict | Self-protect |
| W7 | Self-knowledge & Happiness | Self-knowledge & Contentment |
| W9 | Exploration & Passions | Embrace & Explore Life (V12, V13, V14) |
| W10 | Enjoy Life | Avoid Instability (V15, V16) |
| W11 | Avoid Stress/Harm/Rejection/Conflict | Avoid Rejection & Conflict (V17, V18) |
| W12 | Avoid Hassles | Avoid Hassle (V19, V20) |
| W16 | Better than/Control Others | Dominate Others (V28, V29) |

The Z, Y and remaining labels agree. The spec's W9–W12 split does not match the figure: the figure has no
"Enjoy Life" W cluster (Enjoy Life is V14, inside W9) and it has two avoidance W clusters before Avoid Hassle.
The spec was not edited (it is outside this task). If any code or profile uses W codes 9–12, they point at
different content than the paper's.

---

## 2. Trait-to-motive effect sizes, spread, and reliability (O3; bears on C1/C2 and the residual)

**Question.** How strongly do traits relate to motive strengths, and what are the mean, SD and reliability of
motive subscales? This decides whether strength may be derived from personality alone or needs a residual.

### 2.1 What was seen

**S3 (`FT`), Table 4: Spearman correlations of sixteen motive scales with the Big Five domains, n = 187.**
Measure: the German 16mrs (three items per motive, 0–5 scale) against the German BFI-2 domain scores. General
population sample recruited by a survey institute (Study 3: 999 participants aged 16–69; 76 flagged as
outliers; the Big Five were completed by a subsample).

| Motive scale | E | A | C | N | O |
|---|---|---|---|---|---|
| Curiosity | .22 | .08 | .15 | −.19 | .57 |
| Social Acceptance | −.13 | −.10 | −.04 | .34 | −.10 |
| Dominance | .32 | −.20 | .02 | .05 | .09 |
| Status | .25 | −.11 | .01 | .08 | .11 |
| Autonomy | .19 | −.08 | .15 | −.05 | .23 |
| Social Participation | .47 | .34 | .05 | −.14 | .13 |
| Safety | −.23 | .07 | .22 | .08 | −.13 |
| Revenge | .10 | −.33 | −.06 | .24 | −.03 |

(Eight of the sixteen rows, the ones nearest the game's wants and the model's drives. The other eight are in
the source table: Retention, Morality, Idealism, Structure, Physical Exercise, Food Enjoyment, Family, Sex.)
The largest value in the whole table is Structure with Conscientiousness, .65.

Counted by us over all 80 cells of Table 4: 2 cells at or above .50 in absolute value; 11 at or above .30; 55
below .20; mean absolute value .16.

**S3, Table 3: descriptives and reliabilities** (0–5 scale; M, SD, α): Curiosity 3.52, 0.97, .84; Social
Acceptance 2.53, 0.97, .64; Dominance 2.39, 1.13, .82; Status 2.17, 1.09, .79; Autonomy 3.47, 0.77, .55;
Social Participation 2.74, 1.00, .78; Safety 3.16, 0.96, .76; Revenge 2.11, 1.19, .75. Range of α over all
sixteen: .55 to .89 (results text). Dominance and Status correlate .73 and failed a discriminant check
(results; limitations).

**Second-hand, through S3's introduction:** for the Reiss Profile against the NEO (Olson & Weber 2004), "only
three out of 80 correlations" exceeded r = .50. S3 also reports that its own pattern "differed from" Olson &
Weber's (for example which traits go with the social-contact motive), which the authors put down to
redefined constructs.

**S2 (`FT`), Tables 3 and 4: Fundamental Social Motives Inventory, means (SDs) on a 1–7 scale**, "Overall"
row across countries:

| Wave | SPO | DIS | AFG | AFI | AFX | STA | MAT | MRB | MRT | KCF | KCC |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 (32 societies; N = 8,998 in the wave 1 clustering figure caption) | 4.59 (1.24) | 4.02 (1.22) | 4.98 (1.04) | 4.32 (1.25) | 4.47 (1.26) | 4.60 (1.16) | 3.41 (1.46) | 3.60 (1.59) | 5.69 (1.06) | 5.66 (1.19) | 5.37 (1.50) |
| 2 (29 societies; N = 6,917 in the wave 2 clustering figure caption) | 4.79 (1.22) | 4.61 (1.24) | 5.05 (1.05) | 4.40 (1.32) | 4.44 (1.32) | 4.56 (1.18) | 3.23 (1.53) | 3.23 (1.65) | 5.73 (1.07) | 5.70 (1.18) | 5.76 (1.37) |

United States rows, for scale: wave 1 Status 4.37 (1.11), Group 4.63 (1.12); wave 2 Status 3.70 (1.20), Group
4.43 (1.24). S2 gives no reliabilities; it says the inventory has "established reliability and validity
indicators" and points to S5. S2 repeats, without numbers, that agreeableness goes with group affiliation and
neuroticism with self-protection.

**S5 (`ABS`).** The motives "have explanatory value beyond that of the Big Five personality traits" and are
"linked to recent life experiences". No numbers. **S10 (`ABS`):** explicit achievement, power and affiliation
motives "can be consistently mapped onto" five-factor measures; no numbers. **S13 (`ABS`):** directions only,
as B14.

### 2.2 What was not seen

- **No trait correlation for the fundamental social motives inventory itself** (L1). S5's Big Five table is
  the wanted source and its full text could not be had.
- **No facet-level correlation.** Everything seen is at the level of five broad domains. The project's
  personality form uses facets.
- **No test-retest figure for any explicit motive scale.** Searched this session (OpenAlex, three phrasings;
  Europe PMC full-text search for the inventory name with "test-retest": no hits). B3 remains the only
  stability number, and it is second-hand and about implicit motives.
- **Nothing new on implicit against explicit measures.** B2 stands as the only finding.
- S3's coefficients are raw: not corrected for the unreliability of three-item scales, one German sample,
  n = 187.

### 2.3 Consequences

1. **A residual is needed if the cast is to look like people on this measure** (finding plus our arithmetic).
   With the largest single trait link seen at .65 and most below .20, traits at domain level leave most
   between-person variation in stated motive strength unaccounted for. As a crude bound that ignores overlap
   between the five traits, the sum of squared Table 4 coefficients per motive (ours) runs from .05 (Sex) to
   .46 (Structure); for Dominance .15, Status .09, Social Participation .38, Curiosity .44. This is the same
   picture as B12's abstract ("adjusted R2=.06 to .43"), now from a table seen first-hand on a different
   inventory. It supports the direction of M13 and the protocol's reasoning for `residual(m)`. It does not
   set the residual's size: unreliability inflates the unexplained share, and facets may explain more than
   domains.
2. **C1 and C2 without a residual are not ruled out by this; they are shown to under-disperse.** Strength as
   a pure function of personality would give R² = 1 across a cast where people show a fraction of that. The
   owner's decision on O7 already confines a drawn residual to dispositional synthetics at profiling; this
   reading gives that decision a human reference point.
3. **Two of the three quantities in `c = ρ × CV / σ_F` are now seen for one inventory**, with caveats.
   ρ: Table 4. CV (ours, SD over M on the 0–5 scale): Dominance 0.47, Status 0.50, Social Participation 0.36,
   Curiosity 0.28, Autonomy 0.22, Safety 0.30, Revenge 0.56. For the fundamental social motives (S2, wave 1
   overall, 1–7 scale; ours): Status 0.25, Group 0.21, Exclusion Concern 0.28, Independence 0.29,
   Self-Protection 0.27, Kin Care (Family) 0.21. **Caveat that matters:** these are Likert scales with an
   arbitrary zero. CV changes with the scale's origin (Status on S2 recomputed from a 0–6 origin is 0.32, not
   0.25), so a CV from a rating scale is not the between-person spread of a ratio quantity that the traits
   note's formula assumes. The S2 "Overall" SD also mixes within- and between-country spread. σ_F remains
   unseen (O6). So R7 stands: no coefficient can be set. What is new is that the binding unknowns are now
   σ_F and the scale-origin problem, not ρ.
4. **Directions now seen with sizes, for an inventory that is not L1**: extraversion with dominance (.32),
   status (.25) and social participation (.47); agreeableness with social participation (.34) and against
   revenge (−.33) and dominance (−.20); negative emotionality with social acceptance (.34); open-mindedness
   with curiosity (.57). These are Big Five domains (BFI-2), not PID-5 domains and not the project's facets;
   K5 asks for a scale that can be tied to the facets, so they count as direction for broad traits only.
5. **K6 warning for any list that has both dominance and status.** S3 could not separate them (r = .73).
   S6 (`ABS`) reports that dominance, prestige and leadership were measured "reliably and distinctively" yet
   "strongly related to a common power desire". The two agree that the split of power is fine-grained and
   that its parts move together.

---

## 3. Other open items touched

### O1 — the fundamental social motives subscales

Seen (S2 Table 1): the seven motives, the eleven six-item subscales, and **two sample items each**. Exclusion
Concern: "I would be extremely hurt if a friend excluded me."; "It bothers me when groups of people I know do
things without me." Status: "It's important to me that others respect my rank or position."; "I do things to
ensure that I don't lose the status I have." Kin Care (Family): "Caring for family members is important to
me." Group: "Getting along with the people around me is a high priority." Scores are "concern for or
importance of the motive" (table note). Mate Retention, Breakup Concern and Kin Care (Children) were answered
only by people with a partner or children.

Reading (ours): on the sample items, Exclusion Concern is hurt at being left out. It is not the want to be
trusted. Status is respect for one's standing and keeping it; neither sample item is about making others
comply, which is how S6's abstract defines dominance ("wanting to coerce others into adhering to one's
will"). Kin Care is worded on family; nothing seen lets it stand for an ally. Three subscales are undefined
for a character with no partner or children. **Narrowed, not settled:** the full 66 items were not seen
(S5 full text and the S2 supplement not obtained).

### O2 — dominance, prestige, leadership

S6 `ABS` only (the preprint host refused the request). Definitions seen in the abstract: dominance "wanting
to coerce others into adhering to one's will"; prestige "wanting to obtain admiration and respect";
leadership "wanting to take responsibility in and for one's group". Their relation to the Status subscale of
L1 was not seen. From S3 (`FT`), a different inventory: Dominance and Status correlate .73. **Narrowed.**

### O4 — gain or baseline in the Virtual Personalities model

S4 re-read in full; it contains no equations, only prose. Three statements bear on C2a against C2b:

- Individual differences enter in **both** ways: "Individuals differ in the baseline sensitivities of the two
  broad systems, as well as in the baseline activation of the specific goals". The individual-differences
  section says the importance of different rewards is simulated "by manipulating their baseline activations",
  and adds that "The sensitivities of these systems to their inputs may vary." S12's abstract lists the same
  two plus inhibitory strength.
- Zero cue: "if there is a strong need, but no cues to rewards then there will not be an activation of the
  Motivation system." That is C2a's behaviour for *wanting*.
- But: "to capture cases where there is strong need but no cues to the reward, we have implemented a direct
  connection from the Interoceptive state to possible seeking behaviors." A strong unmet need with no cue
  produces seeking, by a route that bypasses the wanting variable.

Consequence (ours): the published model is neither C2a nor C2b as the protocol writes them. It is C2a for the
level, plus a separate need-to-seeking route, with lasting strength available both as a per-motive baseline
and as a system-wide sensitivity. M4 still separates C2a from C2b in the pipeline as written. A third form
("level as C2a; seeking also driven by internal state alone") is a new candidate and, under R5, would need
its own dated section and predictions before any run. R3 is unchanged: no *human* finding seen separates the
forms; S4 calls its own solutions "plausible computational solutions". The form of the internal state over
time unmet is still not given. S12 full text not obtained. **Narrowed.**

### O9 — the Deci & Ryan citation and need strength

Neither target was obtained (Vansteenkiste et al. 2020 sits behind a sign-in redirect the network refuses;
Deci & Ryan 2000 not attempted beyond its record). What this pass adds from elsewhere: S1 (`FT`) restates the
theory as three needs, competence, relatedness and autonomy, with no curiosity; S7 (`ABS`) separates wanting
from having and finds motive strength did not moderate the effect of satisfaction. Both agree with the
protocol's reading of the `DriveConfig` Javadoc mismatch. **Still open.**

### Not touched

O5, O6, O8, O10, O11, O12 were not searched or read in this pass. O7 was decided by the owner.

---

## 4. Where this bears on the protocol

Nothing below changes a prediction, a candidate or a decision rule. Predictions stay as written.

| Protocol element | What this pass adds |
|---|---|
| Section 1, "Not values" (quote from S1) | The same passage calls motives "more reflective of the situation" than values. It does not undercut P1 (people do differ on motive scales: S2, S3), but S1 is not a source for motives being lasting |
| Section 5.1, "'Be trusted' is named by none" | S1 Table 2 has the item "Having other people trust you". Correction line added in the protocol |
| Section 5.1, L6 "clusters of 3, 9 and 44" | Seen: five levels, 3 / 9 / 14 / 24-or-25 / 44 (Fig 2; header and labels disagree on W) |
| Section 5.1, L4 | A second, published sixteen-motive inventory exists with open items, descriptives, reliabilities and a Big Five table (S3). It is German; its English items "need to be validated before use" (abstract). Its constructs were redefined and differ from Reiss's |
| Section 5.3 | L1 still cannot be completed (items and trait table unseen). L6 names more of the six wants but has no subscale statistics seen. S3's inventory meets K1, K3 and, for broad traits only, K5 on full text; it has Dominance, Status, Social Participation, Social Acceptance, Safety, Revenge, Idealism; it has no "be trusted" and no "protect"; and it fails to separate dominance from status. Under rule 3 lists are not merged; this is recorded, not decided |
| B12 | Unchanged. S3 gives a first-hand table on another inventory pointing the same way, and a second-hand line on Olson & Weber (3 of 80 above .50) |
| B13 | Unchanged (`ABS`); S5 full text still not seen |
| B4 | The description is right as far as it goes. S4 also has the direct need-to-seeking route (O4 above), which the row does not mention. Correction line added in the protocol |
| C2a / C2b, M4, R3 | See O4. No change to M4 or R3 |
| M13 | Direction supported first-hand on one inventory (2.3 item 1) |
| R7 | Stands. ρ and a scale-bound CV are seen for S3's inventory; σ_F and the scale-origin problem remain |
| "Where this lands", point 1 (a motive strength is an affinity strength) | Consistent with S1: the taxonomy names content, and S1's own strength procedure is an importance sort over a chosen level. S1 gives no support for moving strength up or down the hierarchy |
| Existing drive design (four axes as "intrinsic and social drives") | No source seen groups these four as wants. In S1 they fall in three branches; curiosity is a single item. This agrees with O9's recorded mismatch and adds nothing against the axes as momentary levels |

## 5. Open items after this pass

| # | Status | Where |
|---|---|---|
| Four drives against lasting motives and the taxonomy (unnumbered item in the owner's-decision note) | **Narrowed.** "Sit under the four" unsupported; "the four are members of a larger set" fits S1 and S3; no source gives the four special standing as wants. Needs/wants identity: not tested in anything seen | section 1 |
| O1 | **Narrowed** (sample items seen; full items not) | section 3 |
| O2 | **Narrowed** (definitions from abstract; dominance–status overlap seen on another inventory) | section 3 |
| O3 | **Narrowed.** Settled by a source for one inventory at domain level (ρ, M, SD, α: S3). Means and SDs seen for L1 (S2). Trait correlations for L1, any facet-level value, any retest value: searched, nothing obtained | section 2 |
| O4 | **Narrowed.** Both gain and baseline are in the model; zero-cue behaviour seen. No equations exist in S4; S12 full text not obtained | section 3 |
| O5 | Still open, not searched | — |
| O6 | Still open, not searched (code question) | — |
| O7 | Decided by the owner, 2026-12-13 | protocol |
| O8 | Still open, not searched | — |
| O9 | **Still open.** Searched; both target full texts not obtained | section 3 |
| O10 | Still open, not searched | — |
| O11 | Still open, not searched | — |
| O12 | Still open, not read | — |
| Test-retest of explicit motive scales (part of the stability question behind B3, M14) | Searched, nothing found | section 2.2 |
| Implicit against explicit measures | Nothing new; B2 stands | section 2.2 |

## 6. What the scripted experiment can now test

All of these are checks of sign, order or structure. None sets a size. Each would need to be written as a
dated addendum to the protocol, with its prediction, before a run.

1. **Residual on and off, against a human reference shape.** M13 as written. The reading adds what to report
   beside R²: the share of trait-to-strength links in the generated cast that are small. In S3, 55 of 80
   domain-level links are below .20. This is a description to print, not a target to tune to.
2. **Strength must not scale what satisfaction does.** From S7 (`ABS`, direction only): hold the "met" event
   fixed and vary lasting strength; the drop in level per "met" event should not grow with strength in any
   candidate that claims to follow that finding. Today no prediction covers it. It discriminates between a
   C2 in which strength multiplies the whole level (so satiation removes more from a strong motive) and one
   in which it does not.
3. **Zero cue, long deprivation, three outcomes instead of two.** M4 stays. A further candidate form from S4
   (level zero, seeking non-zero) can be distinguished in the pipeline by whether a goal to change situation
   is adopted while the motive's level reads zero.
4. **Two roads for the four existing axes.** Under the reading in 1.3 item 4, for affiliation, competence,
   autonomy and curiosity there are an affinity strength and an axis level for the same content. M12's trait
   census can be run with the placeholder motive A bound to an existing axis as well as unbound, to show
   whether road a and road c both move the same wanting.
5. **No spreading along the hierarchy.** A structural check: setting the strength of one affinity leaves
   sibling and parent domains' strengths unchanged in every candidate (1.3 item 3). A candidate that spreads
   is making an unsourced claim and should say so.
6. **A character with no partner, children or family.** If L1 is later chosen, three of its eleven subscales
   have no object for such a character (O1). The scripted cast can include one to confirm that an undefined
   motive yields no level and no prompt text, not a zero that reads as "does not care".

Still not testable in the scripted stage: anything about which list is right, any size, and whether a
language model acts on the description (protocol section 9).

## 7. Sources wanted and not obtained

| Source | Wanted for | Reason not obtained |
|---|---|---|
| Neel et al. 2016, full text and item list | O1, O3 (the Big Five table, reliabilities, any retest), B13 | The open copy is on osf.io, which returned 403; core.ac.uk showed a bot challenge. Abstract only |
| Pick et al. 2022, supplement | O1 (all 66 items) | Not linked from the full-text XML; the data host was not on the allowed list |
| Suessenbach et al. 2019, full text | O2 | Preprint on osf.io (403); the journal page is on a host behind a bot challenge. Abstract only |
| Vansteenkiste, Ryan & Soenens 2020 | O9, section 1 | link.springer.com redirects to a sign-in host the network refuses. Record only |
| Chen et al. 2015 (need satisfaction, frustration and need strength) | section 1 (need strength as a measured variable) | Same host. Record only; no abstract in the index |
| Deci & Ryan 2000, full text | O9 | Not attempted beyond the record; no open copy known on an allowed host |
| Sheldon & Schüler 2011, full text | section 1 (sizes; which motive measures) | Open copy is on a university repository not on the allowed list. Abstract only |
| Schüler et al. 2018, full text | section 1 | Same. Abstract only |
| Wilkowski et al. 2020, full text | section 1 (relations of the four components to need satisfaction and the Big Five) | Open copies on osf.io (403) and a college repository not on the allowed list. Abstract only |
| Read et al. 2010, full text | O4 (equations) | No open copy on an allowed host. Abstract only |
| Read et al. 2017, full text re-read | O4 | Europe PMC full-text service returned a server error for it in this session |
| Schönbrodt & Gerstenberg 2012 (Unified Motive Scales) | O3 (reliabilities, item-level analysis of explicit motive scales) | Open copy on a university repository not on the allowed list. Record only |
| Engeser & Langens 2010, full text | O3 (trait-to-motive sizes for achievement, power, affiliation) | Closed. Abstract only, no numbers |
| Olson & Weber 2004, full text | B12 | Not attempted this pass; seen second-hand through S3 |
| Zeigler-Hill & Hobbs 2017; Jonason & Zeigler-Hill 2018, full texts | O3 (effect-size tables for PID-5 and dark traits) | Closed; publisher hosts not on the allowed list or no open copy |
| Any test-retest study of an explicit motive inventory | M14, stability | Searched; nothing found on an allowed host |
