# Hidden-role inference: what each rule does and why

Date: 2026-11-28. Describes the module `social-inference` (`io.casehub.neocortex.social.inference`) on branch `claude/magical-sagan-5e2uum`.

This document follows the form of `2026-11-28-cognitive-model-rationale.md`. For each rule it states the equation the code implements, the source of the rule, and which numbers are design choices. The module extends §8 of that document ("theory of mind as built and its limit"): the existing engine infers one transient property (another's emotional state) from one observation. This module infers persistent hidden properties (role and allegiance) from a stream of perceived acts, and keeps beliefs about other players' beliefs.

**Basis labels**, as in the main document:

- **Published model**: a direct implementation of a named model.
- **Published finding**: the direction of the effect comes from the literature; its size here is a design choice.
- **Design choice**: no published value exists, or none was used. Treat these as free parameters.

Nothing here has been validated against behaviour, and nothing has been run with a language model. The tests show the rules do what is written below. They do not show that agents using these beliefs play well or seem human.

---

## 0. Shape of the module

One `SocialMind` per observer. It holds:

| State | What it is |
|---|---|
| Own joint | Exact posterior over role assignments consistent with the constraints and the observer's own knowledge, updated by events this observer perceived |
| Public joint | The same over public events only, with no private knowledge and no bias: the common ground a faithful onlooker would hold |
| Act offsets | Log-odds shifts on each other player's displayed belief about each player, from their acts |
| Trust ledger | Directed dyadic trust with co-operation streaks and betrayals |
| Vote and statement history | For blocs, side changes and say/do mismatches |
| Claim ledger | Everyone's claims, their listeners, and which listeners saw something that contradicts them |

All of it is a deterministic function of `(GameSetup, ObserverKnowledge, InferenceParameters, perceived-event log)`. `snapshot()` returns exactly those four; `restore()` replays the log. No clock is read; time arrives as `round` and `time` on each event.

Basis: design choice (engineering invariants).

---

## 1. The joint over role assignments

The hypothesis space is every set *h* of players of size *k* that agrees with what the observer knows for certain:

- a faithful observer *o*: *o* ∉ *h*;
- a traitor observer: every known traitor ∈ *h*, and if all *k* are known, *h* is fixed.

The prior is uniform over that set. Each assignment carries a log-weight and a count of hard constraints it violates:

  log *w*(*h*) = Σ_e log *L*_e(*h*), with *w*(*h*) = 0 if any hard factor rules *h* out.

The marginal for a player is P(*i* ∈ *h*) = Σ_{h ∋ i} *w*(*h*) / Σ_h *w*(*h*). Pairwise marginals P(*i*, *j* ∈ *h*) come from the same sum. Because marginals are read from the joint, learning that one player is a traitor fills a slot and lowers everyone else. Revealed roles also re-read the past: a factor such as "Bob defended Carol" has weight 2.0 in assignments where both are traitors. When Carol is revealed, only assignments containing Carol survive, and Bob's marginal rises with no new event about Bob (`JointBeliefTest.revealPropagatesBackward…`).

Basis: published model for the update itself, which is exact Bayesian conditioning over a discrete hypothesis space. Bayesian models of action understanding infer hidden mental states by inverting a model of how a rational agent would act (Baker, Saxe & Tenenbaum 2009; Baker, Jara-Ettinger, Saxe & Tenenbaum 2017). This module shares their Bayesian framing but not their method: it does not invert a planner, and its likelihoods are the fixed tables of rule 2, which are design choices. Reasoning about joint beliefs over role assignments, with deduction from what is observed, is part of DeepRole, an agent for the hidden-role game Avalon (Serrino, Kleiman-Weiner, Parkes & Tenenbaum 2019). That work couples it with counterfactual regret minimisation and learned value networks; this module does not.

**Why enumeration and not a junction tree.** The constraint "exactly *k* traitors" links every role variable, so any junction tree contains a clique over all *n* role variables. Enumerating the constrained support costs C(*n*−1, *k*) for a faithful observer and C(*n*, *k*) for the public joint. That is 10,626 and 12,650 at *n* = 25, *k* = 4, which is less than the 2^25 table a junction tree over that clique would need. `inference-bayes` is used in one test, `JunctionTreeCrossCheckTest`, which builds the same small game with the constraint as a deterministic child node. The enumeration agrees with junction-tree inference to 1e-9.

**Limit.** `InferenceParameters.maxHypotheses`, default 250,000; construction fails beyond it. C(40, 8) = 76.9 million is refused. Up to 63 players fit in a long bit mask. Per update the cost is O(H) for most events and O(H·n) for a murder. Measured in two runs on a shared machine at *n* = 25, *k* = 4 with the default (biased) parameters, over 199 mixed events: mean 0.57–1.0 ms per update, worst 3–21 ms. One full query set (role beliefs, second-order beliefs, exposure, alliances) took 5–10 ms. One explanation took 19–40 ms. Replaying 199 events from a snapshot took 74–92 ms.

---

## 2. Evidence from observed acts

Each soft act contributes a factor *L*_e(*h*) that depends on the roles of the players involved. Only ratios between cells matter. Dyadic acts use a 2×2 table indexed by (actor role, target role); single-player acts use a 2-vector. Values are in table L below.

| Event | Factor |
|---|---|
| ACCUSED(X, Y) | accused[X, Y] |
| DEFENDED(X, Y) | defended[X, Y] |
| VOTED(X, Y) | voted[X, Y], or votedForced if the majority was already decided |
| CONFERRED(X, Y) | conferred[X, Y] (symmetric) |
| VOTE_CHANGED(X → T after S spoke) | voteChangedAfter[X, S] |
| SILENT(X) | silent[X] |
| CLAIM(X, "Y is a traitor/faithful") | accused[X, Y] / defended[X, Y]: a role claim is an accusation or defence made in speech |
| CLAIM_RESOLVED(X's act claim, false/true) | claimFalse[X] / claimTrue[X] |
| CLAIM_RESOLVED(X's role claim "S is R", false/true) | hard: S holds the other role / R. What it says about X is already in the joint through the accusation or defence the claim made |
| BANISHED_REVEALED(Y, R) | hard: Y's role is R |
| MURDERED(V) | hard: V ∉ *h*, and V not known (to the observer) to hold a shield; soft: victim choice, below |
| SHIELDED(X, night r) | no factor of its own; changes how the nights of round *r* are read (rule 2a) |
| CLAIM(X, "X holds a shield") | no factor (a claim about oneself); a shield of probability *q* on the nights of its round until resolved |
| CLAIM_RESOLVED of a shield claim | the shield's probability becomes 1 or 0 and the round's nights are re-read; no factor about the speaker |
| NO_MURDER(night r) | rule 2a: hard when abstention is not allowed and the known shields explain it, soft otherwise |

**Murder.** The traitors pick the victim from the living faithful. A player who has accused, voted against, or named as a traitor anyone in *h* carries weight 1 + β:

  *L*(*h*) = *ω*_V(*h*) / Σ_{u alive, u ∉ h} *ω*_u(*h*),  *ω*_u(*h*) = 1 + β·[u has accused some member of *h*].

So "Dan accused Carol, then Dan was murdered" is evidence that Carol is a traitor. Basis: design choice. It is a plausible strategy assumption, not a measured one.

**The observer's own acts are not evidence to itself.** An event whose actor is the observer adds nothing to the observer's own joint, because it knows why it acted. "X accused me" does count: a faithful observer knows the accusation is mistaken or malicious, and with the default table that raises P(X is a traitor) (`JointBeliefTest.accusingAnInnocentObserver…`). Basis: design choice.

**Retroactive re-reading** needs no separate machinery. It follows from keeping the joint (rule 1).

### 2a. Shields and nights with no murder

The rules as modelled: each night the traitors aim at one living faithful player (traitors never aim at a traitor). A player holding a shield that night survives, and no one dies. The traitors never aim at a player whose real shield they know of, since that wastes the night. A shield is known to the traitors when it was public before the night, or when any player who knew of it is a traitor in the assignment (so this, too, is read per assignment). An unproved claim is not treated as known to them. Rule variant `GameSetup.traitorsMayAbstain`: whether the traitors may also let a night pass without trying.

With *C*(*h*) the candidates (living faithful in *h*, minus shields the traitors know of in *h*), *ω* the victim-choice weights of rule 2, and σ_u the observer's probability that u held a shield that night (1 known, *q* claimed, 0 otherwise):

- MURDERED(V): *L*(*h*) = *ω*_V / Σ_{C(h)} *ω*. A private shield keeps its holder in the denominator (the traitors could have aimed at it); a public one removes it. With no shields this is the earlier factor exactly.
- NO_MURDER: *K*(*h*) = Σ_{u ∈ C(h)} *ω*_u σ_u / Σ_{C(h)} *ω*; *L* = *K* without abstention, *a* + (1 − *a*)·*K* with it.
- NO_MURDER seen by the traitors with the target T: hard T ∉ *h*, *L* = *ω*_T / Σ_{C(h)} *ω*.

What follows, derived from these rules with no free number:

- **A shield the observer knows of, unknown to the traitors, one shield in play, no abstention**: *K* = 0 wherever the holder is a traitor, so the holder is faithful with certainty. The rest of the joint moves through *ω* (who the traitors would rather have hit).
- **Several shields**: *K* is a sum, so the night is a disjunction over the holders, computed in the joint.
- **A traitor's shield is never the cause**: it is outside *C*(*h*).
- **A public shield explains nothing**: the traitors would not have aimed at it.
- **Holder's view vs others'**: the holder knows its own shield; a player who knows of no shield is in the next case.
- **No known shield can explain the night** in any surviving assignment (and no abstention): the shield was one the observer did not know of. Held independently of role, its holder is a uniform candidate, so the factor is constant: no evidence. Formally this is the limit where an unknown shield is far less likely than a known one. A later event that rules out every known-shield explanation (for example the holder revealed a traitor) switches the night to this reading instead of being rejected; with several such nights the switch is made greedily in log order.
- **A shield claim**: the claim's truth matters only through a faithful claimer (a traitor is not aimed at), so with one possible shield and no abstention *q* cancels and the claimer is faithful. A later resolution re-reads the night exactly: the factor depends on shield probabilities linearly (one target per night), so replacing *q* by 1 or 0 is exact conditioning.
- **Shields do not touch the biases**: nights are structural, applied without the exponents of rule 5.

| Constant | Default | Basis |
|---|---|---|
| `traitorsMayAbstain` | true | Rule variant. A search (2026-11-29) confirmed that a murder aimed at a shielded player fails with no one dying (US series 2: the attempt on a shielded Bergie; series 3: a shielded Leanne could not be murdered), and that a night can pass without murder when the traitors recruit instead (US series 2), but found no rulebook saying whether they may simply skip a murder. Default to the setting that makes fewer things certain |
| abstention rate *a* | 0.1 | design choice — unfitted; range (0, 1). Used only when abstention is allowed |
| shield-claim credence *q* | 0.5 | design choice — unfitted; range (0, 1]. P(an unproved shield claim by a faithful player is true). Matters only with several possible shields or abstention |

A recruitment night (out of scope) must not be reported as NO_MURDER under `traitorsMayAbstain = false`. `SHIELDED`'s audience means who knew before the traitors chose; a shield shown only after the night is a shield claim proved true.

### Table L: likelihood defaults and reasons

No row is fitted to game data. Each cell is labelled in `2026-12-01-social-inference-evidence.md` §2 as **bounded** (a design choice inside a range a confirmed finding allows), **direction** (the sign has published support, the size does not) or **unfitted** (no evidence). That document also lists the sources as confirmed, the events not represented, and the fitting plan. Cells: FF = faithful actor, faithful target; FT = faithful actor, traitor target; TF; TT.

| Row | FF | FT | TF | TT | Reason |
|---|---|---|---|---|---|
| accused | 1.0 | 1.2 | 1.2 | 0.3 | A faithful accusation is a lie judgement. Bond & DePaulo (2006) found lies judged deceptive 47% of the time and truths judged truthful 61%, so a "deceptive" judgement has LR about 0.47/0.39 = 1.21: FT is **bounded** at 1.2 (was 1.4). Traitors accuse faithful players to deflect (1.2, **unfitted**) and rarely accuse each other (0.3, **direction**, size unfitted). |
| defended | 1.0 | 0.87 | 0.8 | 2.0 | FT **bounded** by the same finding the other way: a "truthful" judgement has LR 0.61/0.53 = 1.15, and 0.87 = 1/1.15 (was 0.7). Traitors protect each other (2.0) and spend their voice on deflection rather than defending faithful players (0.8): both **unfitted**. |
| voted | 1.0 | 1.2 | 1.0 | 0.15 | FT **bounded** (was 1.5); Kramer (2025, commentary) also reports faithful votes falling almost indiscriminately. Traitors almost never vote out a fellow traitor unless forced: **direction** (Kramer 2025: 95% of 76 votes against traitors came from faithful players), size unfitted. |
| votedForced | 1.0 | 1.2 | 1.0 | 0.7 | With the outcome decided, a traitor voting out a fellow traitor is cheap cover, so TT is only mildly unlikely. FT **bounded**; TT **unfitted**. |
| conferred | 1.0 | 1.0 | 1.0 | 1.8 | Traitors meet. Symmetric; mixed pairs at baseline. **Unfitted**. |
| voteChangedAfter (actor, speaker) | 1.0 | 1.2 | 1.0 | 1.5 | A faithful player swayed by a traitor's speech is slightly more likely; a traitor following a fellow traitor's lead more likely again. **Unfitted**. |
| silent | f 1.0 | | | t 0.9 | Was 1.3 ("traitors keep a low profile"), which contradicts the one confirmed finding: in text Mafia the hidden team spoke more (Ibraheem, Gates, DeNero & Griffiths 2020). **Direction**, size unfitted (range 0.75–1.0). |
| claimFalse (act claims) | f 0.10 | | | t 0.35 | Faithful players are sometimes mistaken; traitors lie. LR 3.5. **Unfitted**. A role claim's resolution no longer uses this row (see the event table above). |
| claimTrue (act claims) | f 0.90 | | | t 0.65 | The complement of the row above (LR 0.72). **Unfitted**. |
| murderAccuserBoost β | 1.0 | | | | An accuser of a traitor is twice as likely as another faithful player to be the night's victim. **Unfitted**. |

Why the faithful-actor cells are held near 1: the evidence says human detection of deceit is close to chance, so a human-like faithful player's accusation carries little about its target. How far a particular character departs from that is the job of the biases (rule 5), not of a sharper table. A host that has logged games supplies its own table through `DyadLikelihood.fromCounts` and `MonadLikelihood.fromCounts` (Jeffreys posterior means of each act's rate per opportunity), passed in `InferenceParameters`.

The convergence test generates acts by rejection-sampling from this same table. That shows the ideal observer converges when the table is correct (`ConvergenceTest`: after 600 acts both traitors are above 0.9 and every faithful player below 0.1). It says nothing about whether the table matches real play.

---

## 3. Evidence is perceived, not global

An observer's joint is updated only by `witness(event)` or `hear(teller, event)`. A private event (conferring, a claim to named listeners) reaches only the observers the host passes it to. Two observers with different perceptions hold different joints (`PerceptionTest.observersWhoSawDifferentThingsDisagree`). The SPI keys every query by observer; no query reads another observer's state.

**Testimony.** A reported soft event enters as a tempered factor. The exponent depends on the teller's role *in each assignment*:

  log *L*′(*h*) = *w*(*h*) · log *L*(*h*),  *w*(*h*) = τ·*φ* if the teller is faithful in *h*, −τ·*ι* if the teller is a traitor in *h*,

where τ is the observer's current trust in the teller (rule 6), *φ* = `faithfulWeight` and *ι* = `traitorInversion`. The observer's uncertainty about the teller sits in the joint, so a report from a likely traitor is averaged mostly over assignments where it is inverted, and counts for little or for the opposite. With τ = 0.5 at the start, an unvetted report from a faithful-looking teller counts about half as much as seeing the act (`PerceptionTest.testimonyFromASuspectedTellerCountsForLess`).

Basis: design choice. A Bayesian reading of witness reliability is standard in Bayesian epistemology (Bovens & Hartmann 2003). Tempering a likelihood by an exponent to discount a less trusted source is the device of the power prior (Ibrahim & Chen 2000). The inversion for traitor tellers, and every constant, is a design choice.

Hard events (reveals, murders) are applied as hard evidence even when reported, because in this game they are public facts. A host for a game where deaths can be hidden should send them as witnessed only when they were.

| Constant | Default | Basis |
|---|---|---|
| faithfulWeight *φ* | 1.0 | design choice |
| traitorInversion *ι* | 0.5 | design choice |

---

## 4. Second-order beliefs

For each living holder X ≠ *o* and each player Y, the observer keeps an estimate of P(X believes Y is a traitor). It has two branches, mixed by the observer's own P(X is a traitor):

  B̂_X(Y) = (1 − P_o(X ∈ *h*)) · D_X(Y) + P_o(X ∈ *h*) · P_o(Y ∈ *h* | X ∈ *h*).

- **If X is a traitor, X knows.** The observer's best estimate of what X knows about Y is its own pairwise conditional from the joint. For Y = *o*, a faithful observer gets 0 here: a traitor X knows *o* is faithful.
- **If X is faithful, X shows a displayed belief.**

  D_X(Y) = σ( logit P_pub(Y ∈ *h* | X ∉ *h*) + *a*_X(Y) ).

  P_pub is the public joint, the common ground from public events, conditioned on X being faithful. *a*_X(Y) is a log-odds offset accumulated from X's acts toward Y: accusations and role claims of "traitor" (+1.0), votes to banish (+1.5), defences and "faithful" claims (−1.0), conferring (−0.3, both ways), and seeing a claim by Y that contradicts what X witnessed (+1.5). Reported acts are weighted by the observer's trust in the teller.

A traitor observer reads its exposure as B̂_X(*o*) for each living faithful X; a faithful observer gets the same quantity for every living X. The tests check that the estimate starts at the holder's constraint prior, rises with each vote X casts against Y, and leaves X's view of others nearly unchanged (`SecondOrderTest`).

Basis: published finding that people attribute second-order beliefs: children from about age six can say what John thinks Mary thinks (Perner & Wimmer 1985). That study does not concern reading beliefs from acts; inferring beliefs from observed action is the Bayesian theory-of-mind approach of Baker et al. (2017). The decomposition into a knowing branch and a displayed branch, the use of a public common-ground joint, and every offset are design choices.

**What is approximated.** Each holder is modelled as an ideal reader of public events plus act offsets, with marginals only and no joint per holder. The public joint stands in for every faithful holder's view, conditioned on that holder alone. Holders' private observations, biases and own second-order reasoning are not modelled, and a third order (what X thinks I think) is not kept. A traitor holder's acts are strategic. The mixture handles that by trusting the knowing branch in proportion to P(X is a traitor), but the displayed branch still reads a traitor's votes as sincere.

| Constant | Default | Basis |
|---|---|---|
| accuse | +1.0 | design choice |
| vote | +1.5 | design choice |
| defend | −1.0 | design choice |
| confer | −0.3 | design choice |
| contradictionSeen | +1.5 | design choice |

---

## 5. Personality and bias in inference

Each bias is a bounded departure from the ideal observer, set by one parameter in [0, 1] in the plain record `InferenceBias`. `InferenceBias.IDEAL` (all zero) is the ideal observer; `InferenceParameters.ideal()` uses it.

**Suspicion and truth bias** act inside each assignment, on the part of a factor that depends on the actor's role. For a dyadic factor write the actor part as Δ(*h*) = log *L*(*a*_h, *t*_h) − log *L*(F, *t*_h), which is zero when the actor is faithful in *h*. Then

  log *L*′(*h*) = log *L*(F, *t*_h) + *g*(Δ) · Δ(*h*),  *g* = *u* if Δ > 0 (incriminating), *d* if Δ < 0 (exculpatory),

  *u* = 1 + *k*_s·*s* − *k*_t·*t*,  *d* = 1 − *k*_s·*s* + *k*_t·*t*  (clamped to [0.1, 3]).

The tilt lives inside each assignment, so its direction follows what an act means once roles are settled. Take a suspicious observer who sees Bob accuse Dan and later sees Dan revealed faithful. The surviving assignments read the accusation as incriminating Bob, and those are the ones weighted up. A first version weighted each whole event by the direction it had when it arrived. That got the sign wrong after reveals, and was replaced before any test passed with it.

**Confirmation and primacy** act on the whole factor when it arrives, because that is what they are. The *focal* player is the one whose odds the event moves most under the current posterior (predictive likelihood ratio E[*L* | *i* traitor] / E[*L* | *i* faithful]):

  α = [1 ± *k*_c·*c* if the focal marginal is more than 0.02 from its prior: + if the event agrees with that lean, − if not] × [1 + *k*_p·*p*·exp(−*n*_focal / τ_p)],

clamped to [0.1, 3]. Here *n*_focal counts earlier evidence about the focal player. The factor enters the joint as α·log *L*′. The exponent is computed once, stored with the factor, and replayed exactly, so a biased observer is still deterministic.

Basis:

- *Exponent on the likelihood*: published finding for the idea that people weight evidence other than as Bayes's rule prescribes: Edwards (1968) documented conservatism, revising beliefs less than Bayes's rule requires. Grether (1980) tested Bayes's rule as a descriptive model of belief revision; that he did so by weighting the log likelihood ratio and log prior odds with separate coefficients was not checked against the paper. The exponent form, and applying it per factor, are design choices.
- *Suspicion*: published finding. People higher in paranoia attribute more hostility to others' acts, most consistently in ambiguous situations (Combs et al. 2007, the paper introducing the Ambiguous Intentions Hostility Questionnaire; already used by the existing `TomPersonalityModulation`). Treating that measure of paranoia as "suspicion" is a design choice.
- *Truth bias*: published finding. People judge others as honest more often than not, and lie-detection accuracy is about 54% (Bond & DePaulo 2006). Truth-default theory explains the default (Levine 2014).
- *Confirmation*: published finding (Nickerson 1998). Rabin & Schrag (1999) model it as an agent who sometimes misreads a signal against the current hypothesis as a signal for it, so first impressions persist. The form here, in which evidence against the current lean is down-weighted rather than misread, is a design choice motivated by that model, not their model.
- *Primacy*: published finding (Asch 1946, primacy in impression formation).
- All gains and the default levels: design choices.

The tests show that a suspicious observer (*s* = 0.8) and a trusting one (*t* = 0.8), fed the same events, end above and below the ideal observer on the subject (`BiasTest`). A confirmatory observer's belief falls less than the ideal observer's when disconfirming evidence follows a first impression. Primacy raises the weight of the first act seen.

| Constant | Default | Basis |
|---|---|---|
| suspicionGain *k*_s | 0.6 | design choice |
| truthBiasGain *k*_t | 0.5 | design choice |
| confirmationGain *k*_c | 0.5 | design choice |
| primacyGain *k*_p | 0.5 | design choice |
| primacyTau τ_p | 3 events | design choice |
| beliefMargin | 0.02 | design choice |
| alpha bounds | [0.1, 3.0] | design choice |
| `HUMAN_DEFAULT` | *s* = 0, *t* = 0.3, *c* = 0.2, *p* = 0.2 | design choice; its direction (truth-biased, mildly confirmatory) follows the findings above |

**Mapping from existing derived values** (for the host; this module does not read them):

| Parameter | Suggested source | Status |
|---|---|---|
| suspicion | PID-5 Suspiciousness facet, as in `CognitionCore.tomModulation` → `TomPersonalityModulation.suspiciousness`; Hostility could add to it | Same source the existing ToM path uses |
| truthBias | No direct facet. Suggest 0.3·(1 − suspiciousness), raised by `SocialCognitionDefaults.trustFormationRate` | Design suggestion |
| confirmation | Rigid Perfectionism or Perseveration facet | Design suggestion; no published mapping checked |
| primacy | none; keep the default | — |
| `TrustParameters.gainUp` | proportional to `SocialCognitionDefaults.trustFormationRate` (e.g. 0.2 × rate) | Design suggestion |
| `TrustParameters.betrayalMultiplier` | lower for `ConflictInterpretation.REPAIR`, higher for `DISENGAGE` | Design suggestion |

---

## 6. Trust and alliance structure over time

Directed trust *T*[a][b] ∈ [0, 1] is how much reason a has to trust b, from b's acts toward a, as this observer saw them. Witnessed events only.

- Co-operation (b defends a; a and b confer; a and b vote for the same target in a round; b claims a is faithful): *T* += *γ*₊·(1 − *T*).
- Hostility (b accuses a, votes against a, or claims a is a traitor): *T* −= *r*·*T*, with *r* = *γ*₋, or *r* = min(0.95, *γ*₋·*m*) when b had co-operated with a at least *N* times since b's last hostile act (a **betrayal**).

With the defaults, four co-operative acts raise trust from 0.5 to 0.67. One betrayal then removes 62.5% of it, falling to 0.25: far more than the alliance built (`TrustAndAllianceTest`).

Basis: published finding. Trust is destroyed more easily than it is built (the asymmetry principle, Slovic 1993). The functional form and every constant are design choices.

Queryable structures, each carrying its supporting events (`EventRef` = log index + event):

| Structure | Rule |
|---|---|
| `DyadTrust` | trust, co-operation and hostility counts for every ordered pair |
| `Alliance` | both directions ≥ 0.65 and ≥ 3 co-operative events; supporting = the co-operative events |
| `Betrayal` | the defection, the run of co-operation before it, trust before and after |
| `VotingBloc` | union of pairs whose final votes agree in ≥ 75% of ≥ 2 shared rounds; supporting = the agreeing votes |
| `VoteSwitch` | each VOTE_CHANGED, with the speaker it followed |
| `SayDoMismatch` | in one round: defended Y then voted Y; or accused Y then voted someone they had not accused |

Basis: design choice (pattern definitions). A bloc is a connected component, not a clique.

| Constant | Default |
|---|---|
| initial trust | 0.5 |
| *γ*₊ gainUp | 0.10 |
| *γ*₋ gainDown | 0.25 |
| betrayal streak *N* | 3 |
| betrayal multiplier *m* | 2.5 |
| alliance threshold / min events | 0.65 / 3 |
| bloc agreement / min rounds | 0.75 / 2 |

All design choices.

---

## 7. Deception from the inside

Claims are structured (`Proposition`) so that they can be checked against what a listener saw:

- **ROLE**: "S is R". Contradicted by a reveal of S with another role, or by S's murder when R = traitor.
- **ACT**: "X did / did not do A to Y". A negative claim is contradicted when a listener witnessed a matching act; conferring matches in either order. A positive claim can be contradicted only by `CLAIM_RESOLVED(false)`, since absence is never witnessed.

For every claim the ledger records its listeners and the subset known to have seen a contradiction. "Known to have seen" means every living player for a public event, and actor ∪ target ∪ audience for a private one. Each fresh contradiction adds `contradictionSeen` to that listener's offset on the speaker (rule 4), unless the public joint already carries it. When the contradicted listener is the observer itself and the claim is an ACT claim, the observer also applies the false-claim factor to the speaker in its own joint. That happens once per claim, and is skipped if `CLAIM_RESOLVED` has already counted.

For the observer's own claims, `ExposureReport.story` reports the claims, the (claim, listener) pairs, the contradicted pairs, own claims that contradict each other, consistency = 1 − contradicted/pairs, and strain = contradicted + conflicting. Strain only accumulates: lying has a cost that stays with the agent (`SecondOrderTest.traitorExposureRises…`, `lyingCostAccumulates`).

Basis: design choice. The module records state; it does not choose what to say.

---

## 8. Explanations

For a belief about player *p*, each factor's contribution is

  *c*_e = log odds(*p* | all evidence) − log odds(*p* | all evidence with *e*'s soft part divided out).

Hard constraints stay in place, so a defence of Carol is credited with what it means given that Carol was revealed. Hard factors are treated separately:

- one that settles *p* itself (a murder of *p*, a reveal of *p*) is divided out entirely and reported as decisive when it alone settled the role;
- those that settle *other* players are gathered into one item, "N other players have been murdered or banished, narrowing who the traitors can be". That item is the change in odds when all of them are lifted at once. Without this, each elimination of another candidate showed up as if it were evidence about *p*.

Contributions are sorted by |*c*|. `BeliefExplanation.render()` writes second-person prose from the top three contributions in the direction of the belief and the largest one against it. It names each contributing event with what is now known about its target ("who was revealed a traitor", "who was murdered"). Contributions are conditional on everything else, so they need not add up to the total log-odds change.

Basis: design choice. Leave-one-out influence, conditional on the remaining evidence.

---

## 9. Save, fork, replay

`SocialMindSnapshot(formatVersion, setup, knowledge, parameters, events)` holds only records, enums, lists and sets, and round-trips through a plain Jackson `ObjectMapper`. `restore` replays the events; biased exponents are recomputed exactly because they depend only on the replayed state. The fork test restores one snapshot twice and applies two different next events (Bob banished as a traitor; Bob murdered). The two continuations disagree about Carol, and the original's beliefs and snapshot are unchanged.

Basis: design choice.

---

## 10. Mapping to the existing emotional theory-of-mind path

Recording a witnessed event returns `CharacterStateSignal`s for `observeCharacterState(characterId, BehaviorType, ThreatLevel)`. The enum constant names match, so the host maps them with `valueOf(name())`. The threat on a character is the number of hostile acts against them seen this round: 0 → NONE, 1 → MILD, ≥ 2 → SEVERE.

| Event | Signals |
|---|---|
| ACCUSED / VOTED (X → Y) | X: APPROACH, threat(X); Y: NEUTRAL, threat(Y) after counting this act |
| DEFENDED | X: APPROACH |
| CONFERRED | both: APPROACH |
| VOTE_CHANGED | X: AVOIDANT (yielding) |
| SILENT | X: AVOIDANT |
| CLAIM | speaker: APPROACH; for "Y is a traitor", Y: NEUTRAL with threat counted |
| CLAIM_RESOLVED false | speaker: NEUTRAL, SEVERE |
| BANISHED, MURDERED, CLAIM_RESOLVED true | none |

The observer is never signalled about itself. Testimony yields no signals, because the path is for acts that were seen. Basis: design choice. It is a coarse mapping onto a three-state behaviour variable.

---

## 11. What is approximated or missing

- **Two roles only**, one hidden team. No seers or other special roles. Shields are modelled (rule 2a); several unknown-shield nights after a contradicting reveal are switched greedily, not jointly.
- **Recruitment** (a faithful player turned traitor mid-game) is not modelled: roles are fixed for the game. Supporting it needs a hypothesis space over role histories, or a reset at each recruitment.
- **No coalition reasoning.** Traitors are not modelled as coordinating as a team beyond the TT cells and the murder rule.
- **No strategic signalling.** Acts are read through fixed likelihoods, not by inverting a planner that knows it is being watched. A traitor who learns to defend faithful players fools the table.
- **No deliberate framing** model: a traitor engineering suspicion of an innocent is visible only through the ordinary accusation and vote rows.
- **Second-order beliefs** are marginal and approximate (rule 4), and there is no third order.
- **Positive act claims** are contradicted only by explicit resolution.
- **Testimony about hard events** is treated as fact.
- **Trust** is driven by witnessed events only, and its asymmetry constants are not fitted.
- **Every likelihood is unfitted.** Some are now bounded or signed by evidence (table L). The fitting plan, with what to log, the estimator, sample sizes and a calibration check, is in `2026-12-01-social-inference-evidence.md` §6.
- **Unrepresented Traitors events** (shields, recruitment, an unknown number of traitors, tally-derived forced votes) and a recommendation for each: same document, §5.

---

## 12. Connection to the agent's tick

`SocialBeliefs` (module `cognition`, package `social`) joins this module to the cognitive pipeline. It acts while the `socialInference` flag is on, for agents registered with it (`CognitivePipelineBuilder.socialInference`, then `core.socialBeliefs().register(...)`). One `SocialInference` serves one group; an agent is known to it by its agent id.

The host reports each event once, with `witness` or `hear`. That call updates the role beliefs and, through the readings callback, passes the character-state signals of §10 to the emotional theory-of-mind path. The two paths therefore see the same events.

On each tick the agent's position is read once and used in four places.

| Consumer | What it receives | Rule | Status |
|---|---|---|---|
| Mood | A standing fear named `exposure`, replaced each tick, removed below 0.05 | felt = ½·max + ½·mean over living players of (suspicion of me − base rate) / (1 − base rate); bias = ALMA fear at half that intensity | Design choice. Equal weight to the strongest accuser and to the room: one accuser is a worry, a room of them is a vote |
| Regulation (CAPS inputs) | `social_threat` = felt exposure; `betrayal` = trust lost in a betrayal of this agent | A betrayal is an input in the round it happens and the next | Design choice. After that it persists in trust and in belief |
| Regulation (trust) | Trust from what the person has done (§6) | Used alongside the standing trust in the relationship; the higher is taken, as for several partners | Design choice |
| Prompt | `SocialBeliefsPromptSection` | Known traitors; up to three suspects with up to two distinct pieces of evidence each; up to two players thought safe; up to three who seem to suspect the agent; fresh betrayals; for a traitor, whether its account has been contradicted | Words, not probabilities. Describes belief and grounds; says nothing about what to do |

`SocialBiasDerivation` sets the inference biases of §5 from the PID-5 facets: suspicion is Suspiciousness above its midpoint; truth bias is the default scaled by 2·(1 − Suspiciousness); confirmation is the default scaled by the mean of Rigid Perfectionism and Perseveration; primacy is unchanged. A neutral profile gives `HUMAN_DEFAULT`. All four are design choices.

Not connected:

- The appraisal is given the prompt description of the position alongside each observation (`AppraisalContext.standingContext`), so an appraisal that reads it can take a fresh betrayal or standing suspicion into account. Whether a language model does so has not been measured. Nothing maps the position to emotions by rule.
- Earned trust does not change the relationship record in the knowledge graph.
- Belief state is in memory. `SocialBeliefs.snapshot` and `restore` give a save point for one agent's beliefs, and a restored agent can be played on a different way (`aSavedGameCanBePlayedOnTwoWays`). Nothing writes the save anywhere: the host keeps it. The rest of the agent's state (mood, habituation, regulation history) is not part of it.
- `TrustParameters` are not yet set from personality.

`SocialBeliefsSequenceTest` follows a faithful player for four rounds with a scripted table. No language model is involved.

---

## 13. Changes on 2026-11-29

- Role-claim resolution made structural. "S is a traitor" proving false is the fact that S is faithful, applied as hard evidence about S. The old speaker-level factor counted the same fact twice when S was also revealed, and read a self-claim "I am faithful" proved false as a 3.5-fold rise instead of certainty (`EvidenceBasisTest`).
- Faithful-actor cells bounded by Bond & DePaulo (2006): accused FT 1.4 → 1.2, voted FT 1.5 → 1.2, defended FT 0.7 → 0.87.
- Silence reversed to match Ibraheem et al. (2020): silent t 1.3 → 0.9.
- Fitting hook added: `DyadLikelihood.fromCounts`, `MonadLikelihood.fromCounts`. No record shape, enum or snapshot field changed.
- An independent brute-force enumeration now checks murder (hard and victim-choice parts), reveal, accusation, vote and defence factors to 1e-12.

## 14. Changes on 2026-11-29 (shields)

- New event types `SHIELDED` and `NO_MURDER`, proposition kind `SHIELD`, factories `shielded`, `shieldedPrivately`, `noMurder`, `noMurderAfterTargeting`, `Proposition.shield`. Rule 2a.
- Serialised shape: `GameSetup` gains `traitorsMayAbstain` (absent or null reads as true); `InferenceParameters` gains `night` (`NightParameters`: `abstentionRate`, `shieldClaimCredence`; absent reads as the defaults). The old constructors are kept. A snapshot written before the change restores to the same state (`ShieldNightTest.aSnapshotFromBeforeTheChangeRestores`). New enum constants appear only in new logs.
- The murder factor is generalised to the night factor; with no shields it is the same number.
- `ShieldNightTest`: 17 tests, brute-force enumeration to 1e-12.

---

## References

Asch, S. E. (1946). Forming impressions of personality. *Journal of Abnormal and Social Psychology*, 41, 258–290.

Baker, C. L., Jara-Ettinger, J., Saxe, R., & Tenenbaum, J. B. (2017). Rational quantitative attribution of beliefs, desires and percepts in human mentalizing. *Nature Human Behaviour*, 1, 0064.

Baker, C. L., Saxe, R., & Tenenbaum, J. B. (2009). Action understanding as inverse planning. *Cognition*, 113, 329–349.

Bond, C. F., Jr., & DePaulo, B. M. (2006). Accuracy of deception judgments. *Personality and Social Psychology Review*, 10, 214–234. (54% overall; lies judged deceptive 47%, truths judged truthful 61%.)

Bovens, L., & Hartmann, S. (2003). *Bayesian Epistemology*. Oxford University Press.

Combs, D. R., Penn, D. L., Wicher, M., & Waldheter, E. (2007). The Ambiguous Intentions Hostility Questionnaire (AIHQ): a new measure for evaluating hostile social-cognitive biases in paranoia. *Cognitive Neuropsychiatry*, 12, 128–143.

Edwards, W. (1968). Conservatism in human information processing. In B. Kleinmuntz (Ed.), *Formal Representation of Human Judgment*. Wiley.

Grether, D. M. (1980). Bayes rule as a descriptive model: the representativeness heuristic. *Quarterly Journal of Economics*, 95, 537–557.

Ibraheem, S., Gates, V., DeNero, J., & Griffiths, T. (2020). Investigating the behavior of malicious actors through the game of Mafia. *Proceedings of the Annual Meeting of the Cognitive Science Society*.

Ibrahim, J. G., & Chen, M.-H. (2000). Power prior distributions for regression models. *Statistical Science*, 15, 46–60.

Kramer, R. (2025). Voting in *The Traitors* (commentary). *The Conversation*. Not peer reviewed.

Levine, T. R. (2014). Truth-default theory (TDT): a theory of human deception and deception detection. *Journal of Language and Social Psychology*, 33, 378–392.

Nickerson, R. S. (1998). Confirmation bias: a ubiquitous phenomenon in many guises. *Review of General Psychology*, 2, 175–220.

Perner, J., & Wimmer, H. (1985). "John thinks that Mary thinks that…": attribution of second-order beliefs by 5- to 10-year-old children. *Journal of Experimental Child Psychology*, 39, 437–471.

Rabin, M., & Schrag, J. L. (1999). First impressions matter: a model of confirmatory bias. *Quarterly Journal of Economics*, 114, 37–82.

Serrino, J., Kleiman-Weiner, M., Parkes, D. C., & Tenenbaum, J. B. (2019). Finding friend and foe in multi-agent games. *Advances in Neural Information Processing Systems 32* (NeurIPS 2019), 1251–1261.

Slovic, P. (1993). Perceived risk, trust, and democracy. *Risk Analysis*, 13, 675–682.

---

## Citation checks

The citations in this document were checked by web search on 2026-11-28, and again, with the code and the other rationale documents, on 2026-11-29. The sources added for table L (Bond & DePaulo's lie/truth split, Ibraheem et al. 2020, Kramer 2025) were confirmed by search on 2026-11-29 and are listed, with what was seen of each, in `2026-12-01-social-inference-evidence.md` §3. The results, the corrections made and what could not be checked are recorded once, in `2026-11-29-citation-audit.md`.
