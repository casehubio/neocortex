# Social inference: the evidence behind each constant

Date: 2026-11-29. Module `social-inference` (`io.casehub.neocortex.social.inference`). Companion to `2026-11-28-hidden-role-inference-rationale.md`, which explains what each rule does. This document says which numbers follow from the rules of the game, which have published support, and which are free choices, and how to fit the free ones later.

## 1. Two kinds of evidence

A belief about who the traitors are moves for two different reasons.

**Structural evidence** follows from the rules alone. A traitor never murders a traitor, so the murdered player is faithful. A revealed role is certain. "Exactly *k* traitors" is a constraint on every assignment. These need no data: the only question is whether the code computes them exactly. The module enumerates every role assignment and conditions on these facts, so the posterior is exact Bayes given the rest of the model. Three tests check this: `JunctionTreeCrossCheckTest` (agreement with junction-tree inference), `EvidenceBasisTest.murderRevealAndVotesMatchABruteForceEnumeration` (agreement with a separate hand-written enumeration of murder, reveal, accusation, vote and defence factors), and the role-claim tests below.

**Behavioural evidence** is how often each kind of player does each act: how much more often a traitor accuses a faithful player than a faithful player does. That needs data from real or simulated play. No such data has been fitted. The evidence below bounds some of these numbers and gives the direction of others.

## 2. Inventory

LR means a likelihood ratio, P(event | X is a traitor) / P(event | X is faithful), with the other player's role held fixed as stated. Labels:

- **Derived from rules**: follows from the game's rules; no free number.
- **Bounded**: a design choice kept inside the range a confirmed finding allows (source given).
- **Direction**: a design choice whose sign has published support; its size does not.
- **Unfitted**: a design choice with no published evidence. Range given where evidence restricts it at all.

### 2.1 Structural (no free numbers)

| Item | What it implies | Where | Label |
|---|---|---|---|
| Exactly *k* traitors | Every assignment has *k* traitors; marginals sum to *k* | `HypothesisSpace` | Derived from rules |
| Uniform prior over assignments | Each consistent assignment equally likely at the start | `RoleJoint` | Derived from rules **if** roles are dealt at random. In the TV show producers choose the traitors, so for real transcripts this is an assumption |
| Faithful observer is not a traitor; a traitor knows the other traitors | Fixes bits in every assignment | `SocialMind` constructor | Derived from rules |
| MURDERED(V), hard part | V faithful with probability 1; everyone else renormalises | `Evidence.Murder.consistent` | Derived from rules |
| BANISHED_REVEALED(Y, R) | Y holds R with probability 1; every earlier act involving Y is re-read through the joint | `Evidence.HardRole` | Derived from rules |
| CLAIM_RESOLVED of a role claim "S is R" | S holds R (if true) or the other role (if false) with probability 1 | `Evidence.HardRole`, since this change | Derived from rules (was a speaker-level likelihood; see §4) |
| NO_MURDER with a known shield, no abstention | Every assignment in which no candidate of the traitors held a known shield is impossible (one shield: its holder is faithful) | `Evidence.Night` | Derived from rules |
| Observer's own acts | No evidence to itself | `ownEvidence` | Derived (first principles: it knows why it acted) |
| Who voted for or defended a later-revealed traitor | Re-read exactly by the joint: the vote and defence factors are evaluated only in assignments that agree with the reveal | `RoleJoint` | Derived (consequence of the exact joint) |

### 2.2 Behavioural: table L (`LikelihoodTable.defaults()`)

Cells are relative rates for (actor role, target role): FF, FT, TF, TT. Three LRs per row: about the target when the actor is faithful (FT/FF), about the actor when the target is faithful (TF/FF), about the actor when the target is a traitor (TT/FT).

| Row | Cells FF, FT, TF, TT | FT/FF | TF/FF | TT/FT | Label |
|---|---|---|---|---|---|
| accused | 1.0, **1.2** (was 1.4), 1.2, 0.3 | 1.2 | 1.2 | 0.25 | FT/FF bounded (Bond & DePaulo 2006). TF/FF unfitted. TT/FT direction (traitors rarely target each other, Kramer 2025 for votes); size unfitted |
| defended | 1.0, **0.87** (was 0.7), 0.8, 2.0 | 0.87 | 0.8 | 2.30 | FF/FT bounded (Bond & DePaulo 2006: 0.61/0.53 = 1.15, so 0.87 = 1/1.15). TF/FF and TT/FT unfitted |
| voted | 1.0, **1.2** (was 1.5), 1.0, 0.15 | 1.2 | 1.0 | 0.125 | FT/FF bounded (Bond & DePaulo 2006; Kramer 2025: faithful "vote for anyone"). TT/FT direction (Kramer 2025: 95% of 76 votes for traitors were cast by faithful players); size unfitted, roughly 0.1–0.6 consistent (§3.3) |
| votedForced | 1.0, 1.2, 1.0, 0.7 | 1.2 | 1.0 | 0.58 | FT/FF bounded. TT unfitted (joining a decided vote is cheap cover; Kramer 2025 reports traitors joining banishment majorities, but gives no rate) |
| conferred | 1.0, 1.0, 1.0, 1.8 | 1.0 | 1.0 | 1.8 | Unfitted |
| voteChangedAfter (actor, speaker) | 1.0, 1.2, 1.0, 1.5 | 1.2 | 1.0 | 1.25 | Unfitted |
| silent (f, t) | 1.0, **0.9** (was 1.3) | — | 0.9 (t/f) | — | Direction (Ibraheem et al. 2020: in text Mafia the hidden team spoke more); size unfitted, range 0.75–1.0 |
| claimFalse, act claims (f, t) | 0.10, 0.35 | — | 3.5 | — | Unfitted. Role claims no longer use it (§4) |
| claimTrue, act claims (f, t) | 0.90, 0.65 | — | 0.72 | — | Unfitted (complement of the row above) |
| murderAccuserBoost β | 1.0 | — | — | — | Unfitted: an accuser of a traitor is (1 + β) = 2 times as likely to be the night's victim. No source measures traitors' victim choice |

### 2.3 Behavioural: everything else

| Constant | Default | Label |
|---|---|---|
| Testimony `faithfulWeight` φ, `traitorInversion` ι | 1.0, 0.5 | Unfitted. Framing (Bayesian witness reliability; power-prior tempering) as in the rationale, §3 |
| Second-order offsets: accuse, vote, defend, confer, contradictionSeen | +1.0, +1.5, −1.0, −0.3, +1.5 log-odds | Unfitted |
| `InferenceBias.HUMAN_DEFAULT` (suspicion, truthBias, confirmation, primacy) | 0, 0.3, 0.2, 0.2 | Direction: truth bias (Bond & DePaulo 2006; Levine, Park & McCornack 1999; Levine 2014), confirmation (Nickerson 1998; Rabin & Schrag 1999), primacy (Asch 1946, secondary sources only). Levels unfitted |
| `BiasGains` (0.6, 0.5, 0.5, 0.5, τ 3, margin 0.02, α in [0.1, 3]) | | Unfitted |
| Trust: initial 0.5, gainUp 0.10, gainDown 0.25, streak 3, betrayal ×2.5, alliance 0.65/3, bloc 0.75/2 | | Direction for the gain/loss asymmetry (Slovic 1993); values unfitted |
| `maxHypotheses` | 250,000 | Engineering limit |

## 3. Literature, as confirmed in this task

Every source below was found by web search on 2026-11-29. Full texts could not be opened (the session's network blocked the publisher and repository hosts), so each entry says what level was seen: **abstract** (the abstract or an abstract-level summary), **secondary** (a later source's description), **metadata** (citation details only).

### 3.1 Deception detection and truth bias

| Source | Seen | What it supports | Population |
|---|---|---|---|
| Bond, C. F., & DePaulo, B. M. (2006). Accuracy of deception judgments. *Personality and Social Psychology Review*, 10, 214–234 | Abstract-level summary | A **number**: 54% overall accuracy; lies classified deceptive 47%, truths classified truthful 61%; 206 documents, 24,483 judges. From these, a "deceptive" judgement has LR 0.47/0.39 ≈ 1.21 and a "truthful" judgement LR 0.61/0.53 ≈ 1.15. Truth bias: about 57% of messages judged honest when half were lies (secondary, Sage *Encyclopedia of Deception*) | Lab judges, real-time judgements of single statements, no aids |
| Levine, T. R., Park, H. S., & McCornack, S. A. (1999). Accuracy in detecting truths and lies: documenting the "veracity effect". *Communication Monographs* | Abstract-level and secondary | A **direction and number** for truth bias: truth accuracy 75–82%, lie accuracy 31–39% across four experiments; accuracy rises with the share of truthful messages | Lab |
| Levine, T. R. (2014). Truth-default theory. *Journal of Language and Social Psychology*, 33(4), 378–392 | Metadata and abstract fragment | A **direction**: people default to believing others | Theory |

What this settles: a faithful player's accusation, vote or defence is a judgement of whether someone is lying. Unless the game supplies better cues than demeanour, its LR for the target's role should be near 1, about 1.2 at most. Individual differences belong in the bias parameters, not in a sharper table. This is why three cells moved (§4). It does not settle the traitor rows: those describe strategy, not detection.

### 3.2 Belief updating

| Source | Seen | What it supports |
|---|---|---|
| Edwards, W. (1968). Conservatism in human information processing. In B. Kleinmuntz (Ed.), *Formal Representation of Human Judgment*. Wiley | Metadata and secondary | **Direction**: people revise beliefs less than Bayes's rule requires; a main cause is misaggregation of data |
| Phillips, L. D., & Edwards, W. (1966). Conservatism in a simple probability inference task. *Journal of Experimental Psychology*, 72(3), 346–354 | Abstract | **Direction and form**: conservatism was unaffected by prior probabilities, constant over the amount of data, and *smaller* when each datum was less diagnostic; estimates were most nearly Bayesian on a log-odds scale. Implication: humans read weak cues (LR near 1) almost as Bayes would and under-weight strong ones. The module has no strength-dependent conservatism; this is a candidate parameter, not added |
| Nickerson, R. S. (1998). Confirmation bias: a ubiquitous phenomenon in many guises. *Review of General Psychology*, 2(2), 175–220 | Abstract | **Direction**: evidence is sought and read in ways partial to the belief held |
| Rabin, M., & Schrag, J. L. (1999). First impressions matter: a model of confirmatory bias. *Quarterly Journal of Economics*, 114(1), 37–82 | Abstract | **Form** (theirs, not used): ambiguous evidence misread as confirming; can lead to near-certain false belief |
| Asch, S. E. (1946). Forming impressions of personality. *Journal of Abnormal and Social Psychology*, 41(3), 258–290. DOI 10.1037/h0055756 (OpenAlex bibliographic record, seen 2026-12-12) | Secondary only (record seen; text not read) | **Direction**: order of trait words changes the impression (primacy). The paper itself was not returned |
| Combs, D. R., Penn, D. L., Wicher, M., & Waldheter, E. (2007). The Ambiguous Intentions Hostility Questionnaire (AIHQ). DOI 10.1080/13546800600787854 | Abstract-level | **Direction**: hostile attributions relate to paranoia most consistently for ambiguous situations |
| Slovic, P. (1993). Perceived risk, trust, and democracy. *Risk Analysis*, 13(6), 675–682 | Metadata and abstract; the asymmetry principle via a secondary source (Poortinga & Pidgeon 2004) | **Direction**: trust is easier to destroy than to build |

### 3.3 Social-deduction games

| Source | Seen | What it supports |
|---|---|---|
| Kramer, R. (2025). Commentary in *The Conversation* on voting in *The Traitors* (UK, US, Australia, Canada, New Zealand). Not peer reviewed | Secondary (republished article text in search results) | **Direction, rough number**: of 76 votes cast against players who were traitors at the time (rounds restricting traitors' options excluded), 95% came from faithful players. Faithful players "have little to go on, so they end up voting for anyone"; traitors join the majority in the round a traitor is banished. Supports TT ≪ FT in `voted` and FT/FF near 1. Denominators (votes per round, players alive, traitors alive) are not given, so no cell can be fitted from it. Illustration only: with 20 players and 3 traitors, FT/FF = 1.2 and TF/FF = 1, a pooled traitor-to-traitor share of 5% needs TT ≈ 0.5; the default splits this into unforced 0.15 and forced 0.7, which is not contradicted |
| Knight, V. (2026). The Vote-Left Equilibrium: a deterministic coordination strategy for the Faithful in *The Traitors*. arXiv:2605.10233. Preprint | Abstract-level | **Structure**: random voting is the natural baseline for the faithful; a coordinated rule raises their win probability about threefold under collusion; traitors' best response changes when *n* ≤ 2*m* + 2. Game theory, no human data |
| Ibraheem, S., Gates, V., DeNero, J., & Griffiths, T. (2020). Investigating the behavior of malicious actors through the game of Mafia. *Proceedings of the Cognitive Science Society* | Abstract | **Direction**: the mafia spoke more to win bystanders' votes, though verbose speakers tended to be eliminated; a classifier separated roles at 70.3%, better than the human players (their accuracy is not in the abstract). Supports silence not being incriminating |
| Ibraheem, S., Zhou, G., & DeNero, J. (2022). Putting the con in context. arXiv:2207.02253 | Abstract | A dataset from 460 human subjects; role classifiers not reliable enough to identify deceivers in a game. **Data source** for fitting |
| de Ruiter, B., & Kachergis, G. (2018). The Mafiascum dataset. arXiv:1811.07851 | Metadata | Large forum-Mafia corpus. **Data source** |
| Lai, B., Zhang, H., Liu, M., Pariani, A., Ryan, F., et al. (2023). Werewolf Among Us. *Findings of ACL 2023*, 6570–6588 | Abstract | 199 recorded games (One Night Ultimate Werewolf, Avalon), 26,647 utterance-level persuasion-strategy labels, game outcomes. **Data source** for accusation and defence rates by role |
| Serrino, J., Kleiman-Weiner, M., Parkes, D. C., & Tenenbaum, J. B. (2019). Finding friend and foe in multi-agent games. NeurIPS 2019 | Abstract and press | **Method**: joint belief over role assignments with deduction; the agent beat humans over 4,000+ online Avalon rounds. No human likelihoods |
| Braverman, M., Etesami, O., & Mossel, E. (2008). Mafia: a theoretical study of players and coalitions in a partial information environment. *Annals of Applied Probability*, 18(3), 825–846 | Abstract | **Structure**: with random elimination votes, a mafia of order √R in a population of R has a fair chance; with one detective the mafia must be a linear fraction. A later preprint (arXiv:0804.0071) argues the main theorem fails under the stated conditions. Game balance, not likelihoods |
| O'Gara, A. (2023). Hoodwinked. arXiv:2308.01404 | Abstract | Language-model agents: killers lie and deflect; discussion helps identify the killer. Not human data |
| Light, J., Cai, M., Shen, S., & Hu, Z. (2023). AvalonBench. arXiv:2310.05036 | Abstract | Language-model agents underperform rule bots as good players. Not human data |

### 3.4 Not confirmed, not cited for any number

- An analysis reported in *The Guardian* (via inkl) that Traitors contestants' decisions were "statistically indistinguishable from chance": the analysis is not named. Not cited.
- A Substack Bayesian analysis of every council vote in the Norwegian series (Lindgren): paywalled, not read.
- A JSAI 2017 log analysis of One Night Werewolf (100 games, 10 participants): found, in Japanese, not read.
- An LLM Werewolf paper reporting non-seer roles "roughly 50%" correct: language models, not humans; not used.
- In-group trust and hostile-attribution literature beyond Combs et al.: not searched in this task.
- Grether (1980) as a source for separate weights on likelihood and prior: the paper exists (Grether, D. M. (1980). Bayes rule as a descriptive model: the representativeness heuristic. *Quarterly Journal of Economics*, 95(3), 537ff. DOI 10.2307/1885092; bibliographic record only). The claim was not checked against its text.

## 4. What changed

| Change | Old | New | Why |
|---|---|---|---|
| `accused` FT | 1.4 | 1.2 | A faithful accusation is a lie judgement; Bond & DePaulo allow LR ≈ 1.21 |
| `voted` FT | 1.5 | 1.2 | Same bound; Kramer 2025 reports faithful voting close to indiscriminate |
| `defended` FT | 0.7 | 0.87 | Same bound in the other direction: 1/1.15 |
| `silent` t | 1.3 | 0.9 | The old value said traitors go quiet; the one confirmed finding (Ibraheem et al. 2020) says the hidden team talks more |
| Resolution of a role claim | Speaker-level factor claimFalse/claimTrue (LR 3.5 / 0.72) | Hard fact about the claim's subject | Structural defect. "S is a traitor" proving false *is* S being faithful. Applying a speaker factor as well counted the same fact twice when S's role was also revealed, and a self-claim "I am faithful" proved false only raised the speaker's odds 3.5-fold instead of making them a traitor. The speaker's evidence is already in the joint through the accusation or defence the claim made |
| `DyadLikelihood.fromCounts`, `MonadLikelihood.fromCounts` | — | New static factories | The fitting hook (§6). Defaults untouched; no serialised shape changed |

Shapes kept: no record component, enum constant or snapshot field changed. A restored snapshot carries its own parameter values, so replay of soft evidence is unchanged; replay of a snapshot that contains the resolution of a role claim now gives the structural reading.

## 5. Traitors events with no representation

| Event | Recommendation |
|---|---|
| Shield won or used; "no murder tonight" | **Done** (rationale, rule 2a). Structural, exact through the joint. Remaining free numbers: abstention rate (only if abstention is allowed) and the credence of an unproved shield claim; both unfitted. Not done: shields passed between players, and victim choice that depends on claims |
| Recruitment (a faithful player turned traitor) | **Out of scope for the current joint.** Roles are fixed per game. Needs a hypothesis space over role histories, or a re-enumeration at each recruitment with *k* + 1 and the recruit's earlier acts re-read as faithful acts |
| Unknown number of traitors | **Represent later (structural).** A mixture over *k* with a prior from the format; exact by enumerating each *k* |
| "Forced" vote determined from the tally | **Represent now possible, structural.** Given vote order and the count needed, whether a vote joined an already-decided majority is arithmetic. The host sets the flag today; the module could derive it from the round's votes |
| Victim choice beyond "accused a traitor" (strong players, cover, murder in plain sight) | **Needs data.** β and any further victim features must be fitted from murders logged with the traitors' knowledge |
| Bussing (a traitor voting out a fellow traitor) | Represented by `voted` TT and `votedForced` TT. **Needs data** for the sizes |
| Late bandwagoning by faithful players | Partly represented by `votedForced`. **Needs data**: the FT/FF of a late vote should be closer to 1 than of an early one |
| Vote blocs as evidence | Reported, not used as evidence: pairwise agreement is a function of the individual votes, which already enter. **Out of scope** (would double-count) |
| Revealed role ⇒ who voted for, against or defended | Represented exactly through the joint (§2.1) |
| Defending vs accusing | Represented |
| Silence | Represented (direction now evidence-consistent) |
| Endgame vote to end or banish again | **Out of scope** until the endgame rules are fixed for the host's format |
| Missions, money, special twists (seer, dagger, secret traitor) | **Out of scope** |

## 6. Fitting plan

**Where fitted values go.** `InferenceParameters.likelihoods()` is the one place. Build each row with `DyadLikelihood.fromCounts(ffActs, ffChances, ftActs, ftChances, tfActs, tfChances, ttActs, ttChances)` or `MonadLikelihood.fromCounts(...)`, assemble a `LikelihoodTable`, and pass it in. No code change is needed.

**What to log per event** (from a simulation or annotated transcripts, with the true roles known afterwards):

- game id, round, a sequence number within the round, public/private and the witnesses;
- event type, actor, target, speaker (for vote changes), claim content and resolution;
- every player's true role at that moment (after recruitment, the role then);
- the living players and the number of traitors alive;
- for votes: the vote order, the tally before the vote and the count needed to banish (to derive "forced");
- for murders: the living faithful, shield holders, and who had accused or voted against each traitor;
- the **opportunities**: for each act type in each discussion, every (actor, target) pair that could have done it. Without opportunities the rates cannot be estimated, only the acts.

**Estimator.** For each row and role pair, *a* = acts, *c* = opportunities. The rate's posterior is Beta(*a* + ½, *c* − *a* + ½). The cell is its mean, (*a* + ½)/(*c* + 1), which is what `fromCounts` computes. A likelihood ratio between two cells has standard error on the log scale of about √(1/*a*₁ + 1/*a*₂) (for rare acts); report a 95% interval by sampling the two Beta posteriors. Fit the victim-choice weight β by maximum likelihood over logged murders using the formula in the rationale, §2.

**Sample sizes.** To tell an LR of 1.2 from 1.0 at the 5% level, the log-ratio standard error must be about 0.09, which needs roughly 250 acts in each of the two cells. To pin an LR to ±25% (95% interval) needs about 150 per cell. Traitor–traitor cells are the rarest: in a 20-player game with 3 traitors, about 1 in 10 of a traitor's possible targets is another traitor, and those acts are deliberately rare, so expect dozens of games before the TT cells of `voted` and `accused` have usable intervals. Kramer's 76 votes against traitors across several series show the scale: real broadcast data is enough for a direction, not for a cell.

**Two targets, kept apart.** Acts given true roles fit the table (how players behave). Faithful players' votes and stated suspicions given what they saw fit the biases (how humans read the evidence). Fitting the table to human beliefs instead of to truth would bake human error into the likelihoods and then add the biases on top.

**Calibration check.** Hold out whole games. Replay each held-out game through a faithful observer with the fitted table and the ideal (unbiased) parameters. At the end of each round, record every living player's P(traitor) and their true role. Bin the predictions (for example into ten bins), and compare the mean prediction with the observed share of traitors in each bin (a reliability diagram). Report the Brier score and the log score against the prior-only baseline (*k*/(*n* − 1) for every player). A fitted table is better only if it improves the held-out log score; a table whose bins sit off the diagonal is miscalibrated even if it ranks players well.

## 7. Downstream

`cognition`'s `SocialBeliefs` builds on `InferenceParameters.defaults()`. The lower faithful-actor ratios make an observer's beliefs move more slowly. Measured here on the four-round scenario of `SocialBeliefsSequenceTest` (Alice's view after three rounds): P(Bob is a traitor) 0.746 → 0.574, still above the test's 0.5; maximum suspicion of Alice 0.742 → 0.707. That test, `CognitiveWorldTest`, `AgentSnapshotTest`, `WorldSnapshotCompletenessTest` and the `cognition-longitudinal` world tests must be re-run after the next install.
