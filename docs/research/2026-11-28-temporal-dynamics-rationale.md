# Temporal dynamics of an interaction: what each mechanism does and why

Date: 2026-11-28. Describes the code on branch `claude/magical-sagan-5e2uum`, package
`io.casehub.neocortex.cognition.interaction` in `cognition`, plus the hooks it adds to appraisal,
regulation, mood, the prompt and the core.

Companion to `2026-11-28-cognitive-model-rationale.md`, and written to the same standard. Each
rule is labelled **published model**, **published finding** (direction from the literature, size a
design choice) or **design choice**. Every number in `InteractionDynamicsConfig` and every
`static final` constant in `InteractionDynamics` and `InteractionModulation` is a design choice;
none is a published value. Nothing here has been run with a language model or validated against
behaviour.

---

## 0. The problem and the shape of the answer

Before this change the only mechanism that reacted to repetition was habituation, which lowers the
response every time. That suits a dripping tap and not being nagged. The new subsystem keeps a
history per (agent, partner) and four stores that build up over time, and feeds them into the
places where the existing model decides how an event feels and what the agent does about it.

| Store | Scope | Rises with | Falls with |
|---|---|---|---|
| Partner irritation `I` | agent × partner | provocations from that partner | time; positive exchanges; repair |
| General irritability `G` | agent | a share of every provocation | time (faster); positive exchanges; repair |
| Patience `P` | agent × partner | fair, relevant, responsive turns; time; repair | repeated asks, being asked again after answering, tangents, interruption, aversive acts |
| Sensitisation `S` | agent × partner, per turn | provoking turns | time |
| Boredom `B` | agent | low-novelty, low-relevance exchange; the agent repeating itself | time |

It is off unless the `interactionDynamics` flag (`CognitionConfig.Subsystem.INTERACTION_DYNAMICS`)
is on and an `InteractionDynamics` instance is wired (builder `.interactionDynamics(...)`; the CDI
factory wires one when the flag is on). It acts only on ticks that carry an observation and a
`targetAgentId` other than the agent itself, and on `recordInteraction` calls that name a subject.

---

## 1. Interaction history

`InteractionDynamics` keeps, per (agent, tenant), a ledger; per partner, a bounded deque of
`ExchangeRecord` (24 entries, both speakers). A record holds plain values only: time, speaker,
whether it opened an exchange (first turn, or the first after 10 minutes of silence), coarse act,
normalised text, highest similarity to an earlier turn by the same speaker, how many times this
request has been made, whether an earlier copy was already answered, whether it was off the point,
relevance, whether the agent has since answered, appraised valence, provocation, sensitising
weight, and (for the agent's own turns) its effective irritation when it spoke.

- **Near-duplicates without a model.** Jaccard overlap of content-word unigrams and bigrams
  (w-shingling) over normalised text with function words removed; two turns are "the same" at
  similarity ≥ 0.6. An injected similarity function (for example embedding cosine) is used
  alongside and the larger value wins. Basis: published model for the measure (Broder 1997,
  resemblance of documents by shingles); the threshold and the stop list are design choices.
- **Speech act.** Lexical: an apology or concession cue makes a `REPAIR`; a question mark or a
  request opener makes a `REQUEST`; anything else is a `STATEMENT`. Design choice.
- **Answered.** When the agent speaks to a partner (`recordInteraction`), every request that
  partner made since the agent last spoke is marked answered. "You have answered N times" counts
  the agent's turns that followed an unanswered copy of the request.
- **Relevance and tangents.** Relevance is the share of a turn's content words found in the topic:
  the conversation topic set by the host (`setConversationTopic`), the agent's active concerns
  (drive descriptions and active goal names the appraisal participant already gathers), and the
  salience strategy's concern salience when present. A turn is off the point at relevance < 0.15.
  With nothing to compare against, relevance is unknown and nothing counts as a tangent. Basis:
  Grice's (1975) maxim of relation for the idea that hearers track whether a contribution is to
  the point; the measure and threshold are design choices.
- State is per agent and tenant, read through the injected `Clock`, evicted after `maxIdle`
  without activity (registered with `CacheEvictionScheduler`), and readable through `history`,
  `pattern`, `patterns`, `generalIrritability`, `boredom`, `ownRepetitions`.

## 2. Provocation

The appraisal of a partner turn gives its aversiveness `v` (the strongest negative emotion's
intensity, or −conduciveness when larger) and agency `c` (the appraisal's `other-agency` when
supplied, otherwise 1: a partner's act is someone's doing). The turn's provocation is

    p = clamp01( (v·c + 0.25·min(3, asked−1)·[request] + 0.15·[already answered]
                  + 0.10·min(3, tangentRun)·m_t·[off topic, m_t > 0] + 0.25·[interrupted])
                 · (1 + 0.5·(1 − P)) )

and 0 for a repair. `m_t` is the tangent multiplier (section 6). `v` is read from the appraisal as
made, before patience reshapes it (section 5): impatience already raises `p` through its own boost,
and reading the reshaped appraisal counted it twice, so that a neutral remark heard by an impatient
agent counted as an aversive provocation and fed irritation and patience in a loop (the long-run
audit: a neutral weather remark repeated after 50 insults was ANGER 1.000 on all 50 repetitions).
Basis: published finding for the
direction: frustration, i.e. obstruction of a goal, and aversive events instigate anger and
aggression (Berkowitz 1989, reformulated frustration–aggression); repeated unwanted demands are
treated as repeated obstruction. All weights, the cap of three and the impatience boost are design
choices.

## 3. Sensitisation alongside habituation

Dual-process theory (Groves & Thompson 1970): a repeated stimulus engages a stimulus-specific
decremental process (habituation) and a non-specific state process (sensitisation) at once; the
observed response is their combination. Strong stimuli recruit the state process; weak ones
mainly habituate. Sensitisation is transient and, being a general state, not specific to the exact
stimulus. (The theory speaks of stimulus strength, not of aversiveness; treating a provoking act
as a "strong" stimulus is this document's reading.)

The code keeps the existing habituation rule (`HabituationResponse`, `remaining = (1 − rate(1 −
intensity))^repetitions`) and adds two things.

1. **Weakened decrement for provoking acts.** For a partner turn, the effective repetition count
   is multiplied by `1 − w`, with the sensitising weight `w = 1 − (1 − p)(1 − σ·p)` and
   `σ = 1 − exp(−0.5·S)` the bounded sensitisation state below: a provoking act resists
   habituation by its own provocation and, the more the partner's earlier provocations have
   sensitised the agent, by more. A neutral turn (`p = 0`) habituates as before whatever the
   state; a fully provoking one does not habituate. With the subsystem live, the
   habituation key includes who the turn came from, so the same words from a second person are
   not a repetition of the first person's act.
2. **Sensitisation state.** Before a turn,

       S = Σ_k p_k · (0.5 + 0.5·sim_k) · exp(−Δt_k / 15 min)

   over the partner's earlier turns (their provocations, not their sensitising weights, so the
   state does not feed itself). The similarity term makes it generalise: a dissimilar act
   from the same source still receives half. It decays with time away (spontaneous recovery).
   It enters the anger-family gain (section 4).

Basis: published model for the two processes and their properties (Groves & Thompson 1970;
Thompson & Spencer 1966 and Rankin et al. 2009 for habituation). Using `1 − w` to weaken the
decrement, the form of `w`, the half-weight generalisation, the 15-minute time constant and keying
habituation by source are design choices.

Neutral background (no partner) and neutral small talk from a partner still habituate, and so does
a neutral remark repeated straight after a run of provocations (at most a mild distress, 0.065 in
the long-run scenario, fading to nothing within ten repetitions); tests pin all three.

## 4. Irritation: accumulation, spill-over, recovery

A leaky integrator per partner and one general store. Motivation: in the General Aggression Model,
situational inputs such as provocation act on aggression through internal states of affect,
arousal and cognition (Anderson & Bushman 2002); that review does not itself model how long those
states carry over. Residual arousal from one source intensifies the reaction to a later one
(Zillmann 1971, excitation transfer). Holding the state in a leaky integrator is a design choice.

Between turns, `I ← I·exp(−Δt/τ_I)` with `τ_I = 30 min × leak`, and `G ← G·exp(−Δt/10 min)`.
On a partner turn:

    g = clamp(0.30 · gain · (1 + 0.8·depletion) / slack, 0, 0.95)
    I ← I + g·p·(1 − I)²
    G ← G + g·0.35·p·(1 − G)²
    I ← I·(1 − 0.30·q),  G ← G·(1 − 0.15·q)       q = max(0, valence)
    repair: I ← 0.5·I,  G ← 0.75·G

Effective irritation toward partner X: `E_X = 1 − (1 − I_X)(1 − 0.5·G)`. The partner who
provoked is affected most; a third party only through `G` (displaced irritation); after a break
`G` has gone (10-minute time constant), so a third party is unaffected.

- Saturating updates keep `I, G` in [0, 1] for any number of provocations. Each provocation adds a
  share of the remaining headroom, and that share shrinks with what has built up (the square): a
  single provocation's effect is unchanged, later ones add less and less. With the earlier
  `(1 − I)` form, one moderate insult a minute against the 30-minute constant settled near 0.95
  within ten insults; now effective irritation goes 0.18 (1st), 0.60 (5th), 0.74 (10th), 0.81 (50th)
  in the long-run scenario. The exponent 2 is a design choice.
- **Repair releases a good part, not all.** Half of partner irritation and a quarter of general
  irritability. Basis: published finding that apology reduces the victim's anger and aggression
  (Ohbuchi, Kameda & Agarie 1989); the fractions are design choices.
- **Displacement.** Basis: published finding (Marcus-Newhall, Pedersen, Carlson & Miller 2000,
  meta-analysis of displaced aggression). The share 0.35, the reach 0.5 and the faster decay of
  `G` are design choices.

**Personality.** From the agent's PID-5 facets (Hostility `h`, Emotional Lability `l`) and the
already derived regulation capacity (`regulationDefaults().reappraisalCapacity()`, `c`), all
neutral at 0.5:

    gain = clamp(1 + 1.2(h − 0.5) + 0.8(l − 0.5) − 0.4(c − 0.5), 0.3, 2.5)
    leak = clamp(1 + 0.8(h − 0.5) − 0.4(l − 0.5) − 0.4(c − 0.5), 0.5, 2.0)

Hostile agents gain irritation faster and hold it longer; labile ones gain it faster and lose it
faster; better reappraisers gain less and lose it faster. Basis: published finding for the
directions (PID-5 facet definitions, Krueger et al. 2012; reappraisal lowered reported disgust
during a disgust-eliciting film, Gross 1998). Coefficients and clamps are design choices. No new derived field was needed.

**Depletion.** The shared `CognitiveResourcePool` depletion `d` raises the gain (`× (1 + 0.8d)`),
raises the anger-family gain under provocation, draws patience faster, and lowers the
short-temper threshold. Basis: published finding that depleted self-control increases aggressive
responding to provocation (DeWall, Baumeister, Stillman & Gailliot 2007), with the caution that
the general ego-depletion effect failed a multi-lab replication (Hagger et al. 2016: d = 0.04,
confidence interval including zero). The shared pool is a design choice motivated by Hockey's
(1997) compensatory-control framework, in which keeping performance up under load costs effort;
Hockey does not specify a single depletable pool. All sizes are design choices.

**Short-tempered.** `E ≥ 0.45·(1 − 0.4d)`, or patience ≤ 0.2 with `E` at half that threshold.
Design choice.

## 5. Patience

Patience `P ∈ [0, 1]` per partner, starting at 1 and relaxing back toward 1 with a 30-minute time
constant. On a partner turn:

    cost = 0.08·min(3, asked − 1)·[request] + 0.10·[already answered]
         + 0.06·min(3, tangentRun)·m_t·[off topic] + 0.12·[interrupted] + 0.08·v·c
    P ← P − min(0.9, cost · gain · (1 + 0.6d) / slack) · P   (cost > 0)
    P ← P − cost                                          (cost < 0: a welcome tangent)
    P ← P + 0.10·(1 + q)·(1 − P)                          (fair turn: no cost, on the point, first ask, non-negative, unprovoking)
    repair: P ← P + 0.30·(1 − P)

Each cost takes a share of the patience that is left, so patience approaches zero with
diminishing steps instead of being clamped there (the long-run audit: 0 from the 15th insult on;
now 0.76 at the 5th, 0.59 at the 10th, 0.31 at the 50th). The share form and its cap of 0.9 are
design choices.

**Patience changes the appraisal, not only its strength.** When the appraisal carries its check
vector, with impatience `u = 1 − P`:

    conduciveness ← conduciveness − 0.4u
    other-agency  ← max(other-agency, 0.5 + 0.5u)
    urgency       ← urgency + 0.3u

The emotions are re-derived from the shifted checks through `EmotionMapper`; any anger-family or
distress emotion that the shift strengthens or creates is merged in. Design choice for every size;
the direction (an impatient listener reads the same act as more obstructive, more someone's fault
and more pressing) is a design choice motivated by the appraisal dimensions of anger (Roseman
1996; Lazarus 1991: other-accountability).

**Slack for liked and trusted partners.** `slack = clamp(1 + 0.6·trust + 0.3·intimacy +
0.4·balance, 0.4, 2.5)` divides both the irritation gain and the patience draw. Trust and intimacy
come from the agent's relational schema of the partner (MindMap overlay, already resolved by the
appraisal participant) or from a `StandingSource`; `balance` is (positive − negative) / (total + 1)
from the user model's counts for that partner. Basis: published finding, from married couples,
that satisfied spouses explain a partner's negative behaviour more benignly than dissatisfied
spouses do (Bradbury & Fincham 1990, a review of mostly correlational studies); extending it to
trust and intimacy with any partner, and every size, are design choices.

## 6. Relevance and tangents

A run of off-topic turns is treated as obstruction of the agent's goal for the conversation
(Grice 1975, relation). The tangent multiplier `m_t` reads the agent's curiosity channel
(`CuriosityDrive.lastChannel`, Berlyne 1960; Litman 2005):

| Curiosity state | m_t | Effect |
|---|---|---|
| No channel known | 1.0 | minds tangents |
| Specific focus | 1.3 | minds them more |
| Diversive, deprivation or blended | 0.0 | does not mind them |
| Diversive, interest-type | −0.3 | enjoys them: a small patience restore, no provocation |

`m_t` (when positive) is raised by up to half by the urgency of the agent's previous appraisal
(time pressure). A welcome tangent also counts only 30 % toward boredom. All values are design
choices; the direction follows Berlyne's specific versus diversive exploration.

## 7. The agent's own repetition and boredom

**Own repetition.** Before speaking, `ownRepetition(agent, tenant, partner, draft)` returns how many
earlier turns to that partner carried the same content and a reluctance

    W = Σ 0.5^(Δt / 30 min) over matching earlier turns,   reluctance = 1 − exp(−0.5·W)

One earlier saying gives 0.39, two give 0.63; reluctance is described at ≥ 0.5, so it appears the
third time. A new partner has no history and no reluctance. Saying something again also raises
boredom. Basis: Grice's (1975) maxim of quantity for the idea that repeating what the hearer
already has is a conversational cost; the form and every number are design choices.

**Boredom.** `B ← B + 0.3·(b − B)` per partner turn, `b = (1 − novelty)(1 − relevance)` (novelty
from the appraisal's novelty check, otherwise 1 − repeat similarity; unknown relevance counts as
0.5), decaying with a 20-minute time constant. Boredom lowers the relevance check (up to 40 %) and
damps interest and joy (up to 50 %). Basis: published finding for the definition (Eastwood,
Frischen, Fenske & Smilek 2012: boredom is the aversive state of wanting but being unable to engage
in satisfying activity, tied to failures of attention); the integrator and every size are design
choices.

## 8. Trajectories and structure

Read over the last six partner turns of the provocation series:

- **Escalating / de-escalating / steady:** least-squares slope above 0.04, below −0.04, or between.
- **Oscillating:** at least two direction reversals of steps larger than 0.15 (four or more turns).
- **Run of the same act:** consecutive partner turns, ending with the latest, that repeat one another;
  and "the N-th time asked" for requests.
- **Reciprocity:** the partner's latest turn provoked (p ≥ 0.3) directly after an agent turn spoken
  with effective irritation ≥ 0.3. Basis: published finding of negative-affect reciprocity in
  conflict (Gottman 1979; the norm of reciprocity, Gouldner 1960); thresholds are design choices.
- **Repair:** the latest partner act is an apology or concession (section 4).

Design choice for every threshold.

## 9. Anger-family amplification

After habituation, for anger, reproach, hate and resentment:

    e_S = 1.0·(1 − exp(−0.5·S)),  e_E = 1.0·E,  e_d = 0.5·d·p
    gain = 1 + H·(1 − (1 − e_S/H)(1 − e_E/H)(1 − e_d/H)),   H = 1
    intensity ← 1 − (1 − intensity)^gain

The three sources share one extra gain of at most `H`: one alone gives its own extra, several
together approach `H` without passing it. The earlier form multiplied them,
`(1 + e_S)(1 + e_E)(1 + e_d)`, which three moderate states compounded to a gain near six and which
took a 0.56 reproach to 0.99. The raise form scales an emotion relative to its own intensity, so at
the largest gain a 0.56 emotion becomes at most 0.81 and a faint one stays faint. When a provoking
act (`p ≥ 0.1`) meets standing irritation (`E ≥ 0.15`) and the appraisal produced no anger-family
emotion, irritation is voiced as anger at `p · (1 − (1 − E)^(1 + e_S))`: never stronger than the
act's own provocation. The headroom `H = 1` and the composition rule are design choices. Basis: published finding for the direction
(an angry internal state makes aggressive responding more likely, Anderson & Bushman 2002;
residual arousal intensifies the next reaction, Zillmann 1971; sensitisation raises the response
to later stimuli, Groves & Thompson 1970); the form and constants are design choices.

## 10. Regulation

Accumulated irritation is a load on regulation through the existing effort and resource path:

- **Effort and safety gate.** Regulation's depletion becomes `1 − (1 − d)(1 − 0.5·E)`: less
  willingness to regulate (`α = 0.5(1 − depletion)`), and the fatigue safety gate is reached
  sooner.
- **Suppression harder.** In the predictor path, suppression capacity is multiplied by `1 − 0.5·E`.
- **Response modulation fails more.** A `RESPONSE_MODULATION` result loses `0.5·E` of its
  effectiveness and the regulated intensity is recomputed from what is left.

Basis: published findings that suppression reduces expression more than experience and is
effortful (Gross & Levenson 1993; Richards & Gross 2000) and that depleted self-control lets more
aggression through (DeWall et al. 2007, with the replication caution above). Sizes are design
choices.

## 11. Mood

- **Through the existing emotion path.** The amplified anger reaches mood through the core's
  appraisal-to-mood bridge, unchanged.
- **Standing bias for the persisting condition.** Source `interaction-irritation`; bias
  `0.4 × M × (−0.51, +0.59, +0.25)` (given as the ALMA direction of anger, Gebhard 2005; these
  three values were not checked against the paper), with `M` the
  strongest current effective irritation or `0.5·G`; refreshed every tick by a foundation-phase
  participant and after every partner turn, cleared below 0.05. Replaced, not added, like the
  existing goal and dissonance biases.
- **Biases share the range.** Several standing biases (irritation, anticipation, social suspicion,
  goals, dissonance) combine on each side of the baseline as `span·(1 − Π(1 − b_i/span))` instead
  of adding and being clamped; and each appraised event moves mood toward a position of its own
  rather than by a share of the headroom to the cube edge (cognitive-model rationale §3). Under 50
  insults a minute with the subsystem wired arousal peaked at 0.99 before and 0.89 now; pleasure
  stayed between −0.45 and −0.63 over the insults instead of the earlier −0.59 to −0.80.
- **An earlier fix in `MoodOrchestrator`.** When a standing bias has moved the settling point, the
  asymptotic dampening measured its headroom to a point `maxDisplacement` beyond the shifted
  settling point, which can lie outside the PAD cube, so repeated pushes reached the clamp and mood
  pinned at ±1. With a bias present, headroom is now measured to the actual clamp limit. With no
  bias the formula is unchanged (all existing mood tests pass).

## 12. Relationship and user model

`RelationshipSink` (wired to `UserModelOrchestrator.record`) receives a NEGATIVE signal when a
partner makes the same request a third time and when patience with the partner runs out (the
short-tempered transition), and a POSITIVE one on repair. These feed the familiarity and
relationship-stage computation that already exists. The balance of those counts feeds slack
(section 5). Design choice.

## 13. Rendering

`InteractionDynamicsPromptSection` (block `SOCIAL`, tier `CORE`) renders second-person statements
of state, for example: "This is the fourth time bob has asked this. You have answered twice.
Things with bob have been getting more heated. You are angry with bob. Your patience with bob is
nearly gone. You are short-tempered." It never says what to do or how to speak. A test renders it
across pestering, answering, repair, a third party, a long break, welcome tangents and a hostile
profile, and checks every sentence opens with a subject and contains none of a list of imperative
and instruction phrases. The same partner description is handed to the appraisal as
`AppraisalContext.interactionContext`, which `LlmAppraisalStrategy` appends to its prompt.

`TierFilterCustomizer.tierOf` now honours a section's declared `sectionTier()` before its class
table; no existing section declared one.

---

## 14. Signals: source and consumers

| Signal | Source | Consumers (each changes something; test) |
|---|---|---|
| Exchange history | `InteractionDynamics.assess/commit/recordOwnTurn` | repeat, answered, tangent and run detection; prompt; appraisal context (`historyIsBounded…`, `theAppraisalIsToldWhatHasBeenBuildingUp`) |
| Sensitising weight `w` | `provocation` | habituation decrement (`AppraisalTickParticipant`), anger gain (`pesteredTenTimes…`, `neutralBackground…`) |
| Sensitisation `S` | partner history | anger gain (`sensitisationGeneralises…`) |
| Partner irritation `I`, effective `E` | `commit` | anger gain and injection; regulation load, suppression capacity and leak; CAPS `punishment`; mood bias; prompt; journal (`irritationMakesSuppressionLeak…`, `persistingIrritationHoldsMood…`, `eachAppraisedPartnerTurnIsJournalled`) |
| General irritability `G` | `commit` | effective irritation toward everyone (displacement); mood bias; prompt (`thePesteringPartnerIsAffectedMost…`) |
| Patience `P` | `commit` | SEC shift and re-derived emotions; provocation boost; short-temper rule; CAPS `controlled`; prompt (`lowPatienceShiftsTheAppraisal…`, `aHostileLabileAgentLosesPatience…`) |
| Slack | relational schema, user model | irritation gain, patience draw (`aTrustedPartnerGetsMoreSlack…`) |
| Tangent multiplier | curiosity channel, prior urgency | provocation, patience, boredom (`repeatedTangentsWear…`) |
| Already answered / times answered | history | provocation, patience, CAPS `neglect`, prompt (`theThirdTimeTheAgentWouldSay…`) |
| Interruption | host `noteInterruption` | provocation, patience, CAPS `controlled` (`interruptionsDrawPatience`) |
| Repair | lexical act | release of `I` and `G`, patience restore, CAPS `perceived_responsiveness`, POSITIVE relationship signal, prompt (`irritationIsMostlyGone…`, `repeatedAsksAndRunningOutOfPatience…`) |
| Trajectory, run, reciprocity | history | prompt, appraisal context, journal (`anEscalatingRunIsRead…`, `trajectoryReadsTheShape…`) |
| Own repetition / reluctance | `recordOwnTurn`, `ownRepetition` | boredom, prompt (`theThirdTimeTheAgentWouldSay…`) |
| Boredom `B` | `commit`, `recordOwnTurn` | relevance check, interest/joy damping, prompt (`sustainedLowNovelty…`) |
| Short-tempered | `pattern` | prompt, journal, NEGATIVE relationship signal |
| Capability | `CognitionCore.capabilityManifest` | `interaction-dynamics` entry, live only when wired (`manifestListsTheCapability…`) |

## 14a. Situation inputs to the personality network

Three input nodes in the CAPS topology stand for what builds up in an exchange. `InteractionDynamics.capsInputs` sets them; regulation merges them with the appraisal's own situation classification.

| Input | Set to | Connections | Status |
|---|---|---|---|
| `goal_obstruction` | 0.2 × min(3, run of unwelcome tangents) × (1 + 0.5 × (1 − patience)) | BAS +0.25, assert +0.30, arousal +0.25, reward expectation −0.20 | Directions: thwarting inclines toward pushing back (Dollard et al. 1939; Berkowitz 1989), anger is approach-related (Carver & Harmon-Jones 2009), an expected reward that does not come is arousing and lowers reward expectation (Amsel 1958). These four citations were given from memory and are not in section 16's checks. All magnitudes are design choices |
| `monotony` | the agent's boredom, when 0.2 or more | reward expectation −0.25, arousal −0.20, withdraw +0.25 | Directions: boredom as wanting and being unable to engage (Eastwood et al. 2012), and as a push to leave the activity (Bench & Lench 2013); also from memory, not checked. Lower arousal is a design choice: boredom can also be restless, which this does not capture |
| `interrupted` | 0.6 on the turn the partner cut in | assert +0.25, other's reliability −0.15, arousal +0.15 | Design choice throughout; no source checked |

## 15. What is not here

- History lives in memory only. `InteractionDynamics.snapshot` and `restore` give a host a
  save point for it; nothing writes it anywhere, and it is evicted when idle.
- Act classification and relevance are lexical. Paraphrase is caught only through an injected
  similarity function.
- No experiment has measured any of these magnitudes. Section 4's depletion effect rests on a
  literature with a failed large replication.

## 16. References

Anderson, C. A., & Bushman, B. J. (2002). Human aggression. *Annual Review of Psychology*, 53, 27–51.

Berkowitz, L. (1989). Frustration-aggression hypothesis: examination and reformulation. *Psychological Bulletin*, 106, 59–73.

Berlyne, D. E. (1960). *Conflict, Arousal, and Curiosity*. McGraw-Hill.

Bradbury, T. N., & Fincham, F. D. (1990). Attributions in marriage: review and critique. *Psychological Bulletin*, 107, 3–33.

Broder, A. Z. (1997). On the resemblance and containment of documents. *Proceedings of Compression and Complexity of Sequences 1997*, 21–29. IEEE Computer Society.

DeWall, C. N., Baumeister, R. F., Stillman, T. F., & Gailliot, M. T. (2007). Violence restrained: effects of self-regulation and its depletion on aggression. *Journal of Experimental Social Psychology*, 43, 62–76.

Eastwood, J. D., Frischen, A., Fenske, M. J., & Smilek, D. (2012). The unengaged mind: defining boredom in terms of attention. *Perspectives on Psychological Science*, 7, 482–495.

Gebhard, P. (2005). ALMA: a layered model of affect. *Proceedings of AAMAS 2005*, 29–36. ACM.

Gottman, J. M. (1979). *Marital Interaction: Experimental Investigations*. Academic Press.

Gouldner, A. W. (1960). The norm of reciprocity: a preliminary statement. *American Sociological Review*, 25, 161–178.

Grice, H. P. (1975). Logic and conversation. In P. Cole & J. L. Morgan (Eds.), *Syntax and Semantics 3: Speech Acts* (pp. 41–58). Academic Press.

Gross, J. J. (1998). Antecedent- and response-focused emotion regulation: divergent consequences for experience, expression, and physiology. *Journal of Personality and Social Psychology*, 74, 224–237.

Gross, J. J., & Levenson, R. W. (1993). Emotional suppression: physiology, self-report, and expressive behavior. *Journal of Personality and Social Psychology*, 64, 970–986.

Groves, P. M., & Thompson, R. F. (1970). Habituation: a dual-process theory. *Psychological Review*, 77, 419–450.

Hagger, M. S., Chatzisarantis, N. L. D., et al. (2016). A multilab preregistered replication of the ego-depletion effect. *Perspectives on Psychological Science*, 11, 546–573.

Hockey, G. R. J. (1997). Compensatory control in the regulation of human performance under stress and high workload: a cognitive-energetical framework. *Biological Psychology*, 45, 73–93.

Krueger, R. F., Derringer, J., Markon, K. E., Watson, D., & Skodol, A. E. (2012). Initial construction of a maladaptive personality trait model and inventory for DSM-5. *Psychological Medicine*, 42, 1879–1890.

Lazarus, R. S. (1991). *Emotion and Adaptation*. Oxford University Press.

Litman, J. A. (2005). Curiosity and the pleasures of learning: wanting and liking new information. *Cognition and Emotion*, 19, 793–814.

Marcus-Newhall, A., Pedersen, W. C., Carlson, M., & Miller, N. (2000). Displaced aggression is alive and well: a meta-analytic review. *Journal of Personality and Social Psychology*, 78, 670–689.

Ohbuchi, K., Kameda, M., & Agarie, N. (1989). Apology as aggression control: its role in mediating appraisal of and response to harm. *Journal of Personality and Social Psychology*, 56, 219–227.

Rankin, C. H., et al. (2009). Habituation revisited: an updated and revised description of the behavioral characteristics of habituation. *Neurobiology of Learning and Memory*, 92, 135–138.

Richards, J. M., & Gross, J. J. (2000). Emotion regulation and memory: the cognitive costs of keeping one's cool. *Journal of Personality and Social Psychology*, 79, 410–424.

Roseman, I. J. (1996). Appraisal determinants of emotions: constructing a more accurate and comprehensive theory. *Cognition and Emotion*, 10, 241–277.

Thompson, R. F., & Spencer, W. A. (1966). Habituation: a model phenomenon for the study of neuronal substrates of behavior. *Psychological Review*, 73, 16–43.

Zillmann, D. (1971). Excitation transfer in communication-mediated aggressive behavior. *Journal of Experimental Social Psychology*, 7, 419–434.

## 17. Citation checks

Checked on 2026-11-28 by web search against publisher, PubMed, repository and author records. Direct
page fetches were not available in the checking environment, so claims were checked against the
abstracts as returned by those searches; where a work has no abstract (books, Zillmann 1971) the
claim was checked against consistent secondary descriptions and is marked so. No citation was
read in full text.

**Confirmed as stated** (bibliographic details and the claim made here): Berkowitz 1989 (aversive
events and aggression; cognitive-neoassociationistic reformulation); Berlyne 1960 (specific versus
diversive exploration; book, secondary descriptions); DeWall et al. 2007 (depletion raised
aggression, and only when participants were insulted); Eastwood et al. 2012 (definition quoted in
the abstract); Gottman 1979 (negative-affect reciprocity in dissatisfied couples; book, secondary
descriptions); Gouldner 1960 (includes a negative norm of reciprocity, return of injuries;
secondary descriptions); Gross & Levenson 1993 (suppression reduced expressive behaviour and raised
sympathetic activation; no effect on reported disgust per later citing papers); Krueger et al.
2012; Lazarus 1991 (other-accountability in anger; book, secondary descriptions); Litman 2005
(interest- and deprivation-type curiosity; secondary descriptions); Marcus-Newhall et al. 2000
(robust displaced aggression in provoked participants, mean effect about +0.54); Ohbuchi et al.
1989 (apology reduced aggression via impression and emotional mitigation; weaker for severe harm);
Rankin et al. 2009; Richards & Gross 2000 (suppression, not reappraisal, impaired memory); Roseman
1996 (other-person agency differentiates other-directed emotions such as anger); Thompson & Spencer
1966; Zillmann 1971 (bibliographic details confirmed; the article has no abstract, claim checked
against secondary descriptions of excitation transfer only).

**Corrected:**
- Anderson & Bushman 2002: the review does not say affect and arousal "persist into the next
  encounter"; restated as GAM's mediation by affect, arousal and cognition, with persistence
  labelled a design choice (sections 4 and 9).
- Bradbury & Fincham 1990: restated as a finding about satisfied versus dissatisfied spouses,
  mostly correlational; extension to any partner labelled a design choice.
- Groves & Thompson 1970: the theory concerns stimulus strength; "intense, aversive" changed to
  "strong", with the reading of provocation as a strong stimulus marked as ours.
- Gross 1998: the reference pointed to the *Review of General Psychology* review; the finding
  that reappraisal lowers reported negative emotion is reported in Gross (1998) *JPSP* 74,
  224–237 (verified), which now replaces it, and the claim is stated for that study (disgust).
- Hockey 1997: "the shared pool follows Hockey" overstated it; now a design choice motivated by
  compensatory control. Full title added.
- Hagger et al. 2016: second author added; effect size (d = 0.04) stated.
- Broder 1997: pages 21–29 added.
- Grice 1975: pages 41–58 added.
- Gebhard 2005: pages 29–36 added.
- Litman 2005, Rankin et al. 2009, Roseman 1996: full titles restored (no change to claims).

**Removed:** none.

**Not checked:** the ALMA anger PAD values (−0.51, +0.59, +0.25) attributed to Gebhard 2005 — the
paper exists as cited, but the table could not be reached.
