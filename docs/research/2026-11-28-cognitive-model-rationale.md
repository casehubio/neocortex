# The cognitive model as built: what each mechanism does and why

Date: 2026-11-28. Describes the code on branch `claude/magical-sagan-5e2uum`.

This document is the current reference for the cognitive model. For each mechanism it states the rule the code implements, the source the rule comes from, and which numbers are design choices. Earlier research and design documents in this tree record how the model was arrived at; where they disagree with this document about what the code does, this document is right and the older one carries a note saying so.

**How to read the "basis" lines.** Three labels are used.

- **Published model**: the rule is a direct implementation of a named model. The citation is one I am confident of.
- **Published finding**: the direction of an effect is from the literature; its size here is a design choice.
- **Design choice**: no published value exists, or none was used. These are the parameters the evaluation programme should treat as free.

Citations already in the code were spot-checked; section 12 lists what was corrected and what was not checked.

Nothing in this document has been validated against behaviour. It says why the code is built this way, not that it works.

---

## 1. The tick

`CognitionCore.tick(agentId, tenantId, descriptor, resolver, observation, targetAgentId, regulationContext)` runs one cognitive step for one agent.

| Phase | What runs |
|---|---|
| Entry | Drain attention briefing and consolidation artifacts; store them in the agent's own immutable view |
| Foundation | Temporal focus, mood decay and pending mood signals, memory hygiene, proactive regulation |
| Source | Drives, reflection retrieval, per-subject user model and mental model |
| Derived | Appraisal → prospect emotions → habituation → regulation or coping → dissonance → situational personality → search budget → gut feeling |
| After derived | Theory-of-mind inference for the interaction partner |
| Terminal | Goals, regulation goals |

Three rules hold across the tick.

- **One event, one effect.** Anything that acts on an appraisal uses `AppraisalTickParticipant.freshResult`, which is present only on the tick that produced it. A tick with no observation appraises nothing, regulates nothing and infers nothing. The last appraisal stays available for display through `currentResult`.
- **One agent, one state.** Each agent's tick state is an immutable `AgentView`. Prompt assembly for an agent reads that agent's view, whichever agent ticked last and whichever thread asks.
- **One composition.** `CognitivePipelineBuilder` is the only assembly path. `CognitionCoreFactory` uses it, and `CognitionOrchestratorDefaults` supplies every orchestrator as a default bean, so the module builds a complete pipeline without host wiring.

Basis: design choice. These are engineering invariants, not psychology.

---

## 2. Appraisal

### 2.1 Stimulus evaluation checks

The appraisal strategy scores an observation on Scherer's stimulus evaluation checks: relevance, novelty, urgency, conduciveness, controllability, adjustability, internal standards, external standards. Two causal-attribution checks were added: `self-agency` and `other-agency`, each 0 to 1.

Basis: published model. Scherer (2001), component process model; the causal-attribution check is part of Scherer's implication assessment and of Roseman's (1996) agency dimension.

### 2.2 From checks to emotions

`EmotionMapper` maps the check vector to OCC emotion types (Ortony, Clore & Collins 1988).

| Emotion | Condition | Why |
|---|---|---|
| Fear | Obstructive and low control | OCC prospect emotion; low coping potential (Scherer) |
| Anger | Obstructive, high control, not self-blame, not "nobody caused it" | Other-accountability (Roseman 1996; Lazarus 1991) |
| Distress | Obstructive with neither fear nor anger | OCC well-being emotion |
| Joy | Conducive | OCC well-being emotion |
| Hope, interest | Novel and not obstructive | OCC prospect emotion; interest as a knowledge emotion (Silvia 2006) |
| Shame, remorse | Internal standards violated; remorse when controllable | OCC attribution emotions |
| Reproach | External standards violated by someone | OCC attribution emotion |
| Pride | Standards met, clearly conducive, and self-caused | OCC: approving of one's own praiseworthy act |
| Gratitude | Clearly conducive and other-caused | OCC compound emotion |
| Admiration | External standards met, conducive, and other-caused | OCC attribution emotion |

When an appraisal supplies no agency values, the older conditions apply (standards and control stand in for attribution), so existing callers behave as before.

The thresholds on each condition are design choices.

### 2.3 Prospect emotions

Relief, fears-confirmed, satisfaction and disappointment are reactions to an event that confirms or disconfirms something already feared or hoped for. `ProspectEmotions` settles them from the agent's previous appraisal.

| Held before | Outcome good | Outcome bad |
|---|---|---|
| Fear | Relief | Fears confirmed |
| Hope | Satisfaction | Disappointment |

Intensity is the strength of the prospect that was held, times relevance, times the size of the outcome (relief omits the last term). A prospect weaker than 0.2 is not held, and an event with relevance below 0.2 settles nothing.

Basis: published model for the structure (OCC 1988, prospect-based emotions). The 0.2 thresholds and the intensity products are design choices.

### 2.4 Habituation

The same stimulus met again draws a weaker response. `HabituationResponse` applies, per emotion:

    remaining = (1 − rate × (1 − intensity)) ^ repetitions
    repetitions = priorCount × 0.5 ^ (timeSinceLastSeen / 30 min)

- The response falls exponentially with repetition.
- Weak responses habituate faster than strong ones; a response at full intensity does not habituate.
- The response recovers when the stimulus is withheld.

`rate` is the agent's derived habituation rate. The appraisal participant keeps the count itself, keyed by a normalised hash of the stimulus text, so it applies to every appraisal strategy.

Basis: published findings. Thompson & Spencer (1966) set out these properties of habituation; Rankin et al. (2009) restate them. The functional form, the rule that a maximal response is immune, and the 30-minute recovery half-life are design choices.

Limit: a stimulus is "the same" only if its normalised text matches. Two descriptions of one event do not habituate each other.

**Bounded by what it is for.** A stimulus whose remaining repetitions have recovered below 0.01 carries no habituation (the response to it is within about one per cent of the unhabituated one) and its entry is dropped; past 512 stimuli per agent the least recently seen are dropped (`AppraisalTickParticipant.boundHabituation`, `RECOVERED_REPETITIONS`, `MAX_TRACKED_STIMULI`). With the 30-minute half-life a stimulus seen once is dropped after about 3.3 hours. Both values are design choices. The long-run audit found one entry per distinct observation text kept for ever (301 after 300 exchanges); at one new stimulus a minute the map now holds about 200, and never more than 512.

### 2.5 Anticipation

An agent feels something now about dated events that have not happened. `Anticipation` derives a prospect from each upcoming event the agent knows about.

    proximity = 1 / (1 + timeUntil / scale)
    intensity = |expected valence| × certainty × proximity

- **Kind.** A dreaded event is a fear, a welcome one a hope. Expected valence is the event's own affect, or, for an event known only as threatening or aspirational, a fixed value of that sign.
- **Growth.** The feeling grows as the event nears. Dread uses a shorter scale than hope (3.5 days against 7), so it rises more steeply close in.
- **Persistence.** Prospects are derived from the knowledge graph and the clock on each read. A prospect is held for exactly as long as its event is ahead and needs no state of its own.
- **History.** Each time a prospect's intensity moves by 0.05 the feeling is written against the event as anticipatory affect, separate from how the event itself is regarded. The build-up is then a trajectory that can be read back.
- **Settling.** An outcome settles a prospect only when the observation is about that event.
- **Waiting for the outcome.** The event's time passing does not tell the agent how it went. The prospect is held at full nearness for a day after the event's time, or until news of it is appraised. News after the event's time ends it whichever way it went. Before the event's time only news that removes the prospect ends it: relief ends a dread, disappointment ends a hope; a dread confirmed or a hope encouraged is still ahead. Once settled for an agent it is not felt again by that agent. The day, and the rule for early news, are design choices. The long-run audit found the earlier behaviour (dropped at the event's own instant) made news an hour later read as fresh fear.
- **Mood.** Prospects project through the ALMA table, averaged by intensity and scaled by the strongest, so many weak prospects do not add up to one strong one.
- **In the tick.** `AnticipationTickParticipant` runs in the foundation phase when the `anticipation` flag is on and a knowledge graph is present (`CognitivePipelineBuilder.anticipation`, wired by `CognitionCoreFactory`). Each tick it reads the agent's prospects and records their build-up.
  - *Mood.* Half of the mood pull is held as a standing bias named `anticipation`, replaced each tick and removed when nothing is ahead. It moves where mood settles; it is not added on every tick. The half share is a design choice, so that a single dreaded event cannot hold mood at the floor by itself.
  - *Outcome.* When an observation names a held event, that prospect is the prior the appraisal settles: a good outcome for a dreaded event is relief, a bad one fears-confirmed, and likewise satisfaction and disappointment for a hoped-for one. The stronger of this prior and the one left by the previous appraisal is used. Good news about something else does not settle it.
  - *Appraisal.* The same description is given to the appraisal alongside each observation (`AppraisalContext.standingContext`), so it can judge news in the light of what the agent was dreading or hoping for. Whether a language model uses it has not been measured.
  - *Prompt.* `AnticipationPromptSection` describes up to three prospects of intensity 0.15 or more: what is coming, how far off, and how it feels, with wording steps at 0.45 and 0.7. The steps are design choices.

Basis: published findings. Emotion about the future is felt in the present (Gilbert & Wilson 2007; Loewenstein 1987). The hyperbolic form is the standard description of how value changes with delay (Mazur 1987). The steeper rise for dread follows the direction of Miller's (1944) approach and avoidance gradients. The scales, the product form and the 0.05 step are design choices.

Status: implemented and tested in `cognitive-index` (`prospect` package). It is not yet called from the tick. Until it is, the prospect emotions of 2.3 still read only the previous appraisal, and mood does not feel an approaching event.

### 2.6 Personality weights on appraisal

`CognitiveDerivationEngine.deriveAppraisalWeights` produces five weights. Each is `1 + Σ coefficient × (facet − 0.5)` plus small disposition-axis terms, clamped to [0.5, 1.5]. A neutral profile gives 1.0 on all five.

| Weight | Leading terms | Basis |
|---|---|---|
| Fear threshold (lower fires sooner) | Anxiousness −0.5, Emotional Lability −0.15, Depressivity −0.15, Risk Taking +0.2 | Threat sensitivity belongs to negative affectivity and the behavioural inhibition system (Gray & McNaughton 2000; Krueger et al. 2012 for the PID-5 facets) |
| Urgency | Emotional Lability +0.4, Impulsivity +0.3, Anxiousness +0.2 | PID-5 facet definitions |
| Relationship weight | Callousness −0.5, Separation Insecurity +0.2, Withdrawal −0.1 | PID-5 antagonism and detachment |
| Self-standards strictness | Rigid Perfectionism +0.5, Irresponsibility −0.2 | PID-5 facet definitions |
| Other-standards strictness | Hostility +0.4, Rigid Perfectionism +0.2, Suspiciousness +0.1 | PID-5 antagonism |

Basis: published finding for the direction and for which trait leads each weight. Every coefficient is a design choice; only their order follows the cited effect sizes. The Jungian cognitive-function terms (±0.05 on fear and urgency, ±0.075 on the relationship weight) have no literature basis and are labelled so in the code. Before this pass the fear threshold was led by a Sensing/Intuition term spanning 0.1 to 2.5.

---

### 2.7 What an appraisal leaves behind

An appraisal is of a moment. What it left is felt less as time passes.

    remaining = 0.5 ^ (time since the appraisal / half-life)

- Each emotion's intensity, and the situation inputs the appraisal gave the CAPS network, are scaled by what remains. An emotion below 0.05 is no longer felt. When none is left the agent has no current appraisal, and nothing is being regulated.
- The wording written for the moment (the appraisal's narrative, and the regulated wording) is used only while at least half remains. After that the state is described from the faded intensities.
- The fear or hope the previous appraisal contributes as a prior (§2.3) is what remains of it, so a fear from hours ago does not turn the next piece of good news into relief.
- The tick that produced an appraisal still acts on it in full (`freshResult`).

Status: that emotion is the short-lived state and mood the longer one is the ALMA layering (Gebhard 2005). The half-life of ten minutes and the floor are design choices; the half-life is set below the time mood takes to recover (`AppraisalTickParticipant.setEmotionHalfLife`). The long-run audit found that without this the last appraisal stayed the agent's current emotion indefinitely: ten hours after an attack the agent was still at fear 0.95, its search was still narrowed and its prompt still described regulating.

## 3. Mood

Mood is a point in pleasure–arousal–dominance space (Mehrabian 1996). Emotions project to PAD through the ALMA table (Gebhard 2005).

- **Decay.** Mood decays exponentially toward the agent's baseline in wall-clock time, before new signals are applied.
- **Signals.** An appraised emotion moves mood once (`DirectShift`), by the intensity-weighted centre of its emotions' PAD projections (`EmotionCentre`). A regulated emotion moves it back by the change regulation makes to that same centre (`RegulatedShift`), so regulation takes back at most what the appraisal added. (The earlier signal was the regulated emotion's whole PAD change; for one emotion among several that removed more than the appraisal had added, and a run of regulated insults moved pleasure up.)
- **One tick, one push.** The signals of a tick are summed and applied once, so a regulation that undoes part of an appraisal is netted against it before any bound applies.
- **Each event has a position of its own.** A push away from the settling point moves mood toward the event's own position, `room·(1 − exp(−δ / (0.5·room)))` beyond the settling point, where `δ` is the step the event takes from rest and `room` the distance to the edge of the axis (the PAD cube and the baseline's maximum displacement): about `2δ` for a mild event, approaching but never reaching the edge for a strong one. From rest an event moves mood by exactly `δ`; mood never passes the event's position, and mood already beyond it is left alone. A steady stream therefore settles at a point set by the strength of its events and the decay between them. A push toward the settling point is applied in full. (`MoodOrchestrator.push`, `EVENT_REACH = 0.5`.)
- **Standing biases.** A condition that persists moves the point mood settles toward for as long as it lasts. Each source (goal emotions, dissonance, anticipation, irritation, social suspicion) has one bias that is replaced, not added, each time it reports, and removed when the condition ends. Several biases share the room on each side of the baseline: pulls in one direction combine as `span·(1 − Π(1 − b_i/span))`, so one bias is applied as it is and several approach the edge together without reaching it.
- **One input per event.** When appraisal is live, the separate post-turn mood appraisal does not run.
- **History.** The factory's mood persister is handed a mood only when it has moved at least 0.02 (Euclidean, in PAD) from the last mood handed to it (`CognitionCore.MOOD_HISTORY_STEP`); exponential decay never lands exactly on the baseline, and the earlier rule wrote one memory a tick for ever after a single event.

Basis: published model for the PAD space and the ALMA projection. Treating persistent conditions as a shift of the settling point follows the reading of dissonance as an aversive state that lasts until resolved (Festinger 1957; Elliot & Devine 1994). ALMA (Gebhard 2005) also moves mood toward the centre of the active emotions; it additionally pushes mood further when mood is already beyond that centre, which this model deliberately does not do. The decay rate, `EVENT_REACH`, the exponential form, the composition rule for biases, the summing of one tick's signals and the 0.02 history step are design choices.

Measured (long-run audit, scripted appraisals, one mild positive exchange a minute for 300 minutes): mood settled at P +0.854, A 0.914, D −0.615 before, and settles at P +0.347, A 0.382, D −0.129 now; the anxious-cautious profile reached A 1.000 and D −1.000 before and peaks at A 0.539, D −0.509 now; the bold-calm profile reached P 1.000 before and 0.745 now. A single attack still moves a rested mood by P −0.304. The mood memories written over 600 minutes after one attack went from 302 to 21.

**Interaction quality.** An exchange is positive or negative by the sign of its valence; arousal says how strongly it was felt. A hostile exchange is unpleasant and arousing, and is negative. Basis: the circumplex reading of affect (Russell 1980). The 0.05 neutral band is a design choice.

---

## 4. The CAPS network

CAPS is a network of situation features (inputs), cognitive-affective units (mediators) and behavioural tendencies (outputs). The same situation activates different outputs in different people because their weights differ.

Basis: published model. Mischel & Shoda (1995), cognitive-affective personality system.

### 4.1 Settling

Activation is a tanh of net input: rectified for unipolar nodes, so no input gives no activation, and `tanh(net − threshold)` for bipolar nodes. Inputs are clamped; mediators and outputs are updated synchronously until the state stops moving.

- **Resting activation as accessibility.** A node's resting value multiplies its input by (1 + r). Chronically accessible constructs respond more to the same input; they do not fire without one. Basis: published finding (Higgins, King & Mavin 1982, chronic accessibility). The gain form is a design choice.
- **Distortions.** Cognitive distortions scale a node's activation behind a smooth gate that opens over a width of 0.7 above its threshold. Settled activation is continuous in the input. Basis: the distortions are from Beck's cognitive model; the gate shape and width are design choices, picked by sweep so that no value of the input produces a jump.

### 4.2 Competition

Outputs that cannot be enacted together compete. The topology declares competition groups; within a group each active member inhibits the others by `inhibition × Σ other positive activations`.

| Group | Members | Basis |
|---|---|---|
| Defensive direction | approach, cautious approach, withdraw, fight, flight, freeze, fawn | Gray & McNaughton (2000): approach, the defensive responses, and risk assessment are alternative outputs |
| Motivational conflict | approach system, defence system | Gray & McNaughton (2000); Corr (2004) |
| Paired opposites | assert/submit, trust/distrust, seek/distance, persist/abandon, comply/rebel, self-direct/depend, explore/consolidate | Design choice; each pair is an opposition named in its own literature |

**Conflict raises inhibition.** Co-activation of the approach and defence systems feeds the behavioural inhibition system. This is the defining function of that system in the revised theory: it detects and resolves goal conflict.

Basis: published model for competition by lateral inhibition (McClelland & Rumelhart 1981) and for conflict as the trigger of the inhibition system (Gray & McNaughton 2000). Using the product of the two activations as the conflict signal follows conflict monitoring (Botvinick et al. 2001); the gain of 2.0 and the inhibition strengths of 0.3 and 0.4 are design choices.

Regulation and coping outputs are in no group, because people use several strategies at once.

### 4.3 Attractor strength

An attractor's strength is its settled activation minus what the same agent settles to with no input. Zero input gives zero attractors for every disposition.

Basis: design choice. Strength should measure what the situation did.

### 4.4 Learning

Each episode states which nodes it is evidence about and at what level. For each such node:

    error  = target net input − delivered net input
    Δw_i   = η × a_i × error / max(1, Σ a_j²)
    η      = min(1, α / precision × β × schedule)

- `delivered net input` is taken from the settled activation, so the error is measured against what the network actually did, distortions included.
- Only sources that were active are credited.
- Weights are bounded at ±2; targets and observed activations saturate at 0.95.
- Precision rises when a connection predicts well and falls when it does not, so well-established weights change slowly.

This gives the standard properties, each pinned by a test: acquisition, convergence on the target, blocking of a redundant cue, extinction without the weight going negative, and no change from a neutral episode.

Basis: published model. The update is the delta rule (Widrow & Hoff 1960), which is the Rescorla–Wagner (1972) rule with a per-outcome asymptote. Blocking is Kamin (1969). The normalisation is normalised least-mean-squares. The precision term is a simplified form of associability (Pearce & Hall 1980).

**Where targets come from.**

| Caller | Target | Basis |
|---|---|---|
| Consolidation, emotion node | The systems the emotion engages, at its intensity: fear → defence and inhibition systems and punishment expectation; reward emotions → approach system and reward expectation; loss → inhibition, punishment expectation, lower reward expectation | Published model for the affect systems (Gray & McNaughton 2000). The self-model and other-model entries are design choices. |
| Consolidation, other node | Signed outcome mapped onto reward and punishment expectation | Design choice |
| Regulation and coping | The output node of the strategy that was used, at its effectiveness | Instrumental learning: an action is strengthened in the context where it worked |
| Biography seeding | None | A recurring pattern records no outcome, so there is nothing to learn from |

**Extinction.** A good outcome teaches zero to the punishment expectation, the inhibition system and the fear system. Only cues active in the episode are credited, so a threat met repeatedly with good outcomes loses the fear it had acquired, and other cues are untouched. This is extinction as the Rescorla–Wagner rule has it: the weight falls when the predicted outcome is absent. It is not extinction as new inhibitory learning that leaves the original association in place (Bouton 2004), so the model shows no spontaneous recovery, renewal or reinstatement. Nor is there a floor at the weight the topology starts with: in the long-run scenario 300 safe episodes took the response to a physical threat from 0.80 after acquisition to 0.004, below the 0.51 an agent with no history shows. Enough safe experience removes the unlearned response as well as the learned one. The long-run audit found that before the fear system was named in the safety signal, 300 safe episodes left the acquired fear weight exactly where it was.

**Precision has a ceiling.** Precision rises by a fixed step each time a connection predicts well and the learning rate is divided by it. Without a ceiling 300 confirming episodes took it from 10 to 26.6 and the weight could no longer be unlearned. It is now capped at twice the highest starting precision (20 with the defaults). The ceiling is a design choice.

**Threat cues can carry a punishment expectation.** Physical, social and psychological threat each have a connection to punishment expectation, starting at 0.20 (design heuristic; direction from Gray & McNaughton 2000, fear as the response to cues of punishment). Before, punishment expectation was a teaching target of every fear episode with no active source to credit, so it stayed at zero. A learned expectation of harm strengthens pulling back, which competes with fleeing (§4.2); the two together rise with repeated fear, while flight alone can fall a little.

Limits: learning only adjusts existing connections. Regulation effectiveness is reported by the model that chose the strategy.

### 4.5 Situation classification cache

Classifying a situation into CAPS inputs costs a model call. The result is cached in the CBR store and reused for a sufficiently similar description from an agent with the same personality. Personality is matched through one field, `personality-key`, a hash of the agent's facets and appraisal weights, so two different personalities never share an entry.

Basis: design choice. This is an engineering cache, not a psychological mechanism.

### 4.6 Topology integrity

Every mediating and output node must be reachable from an input and must feed something; a test fails otherwise. Six nodes that could never activate, or never fed anything, are now wired.

| Node | Driven by | Basis |
|---|---|---|
| World predictability | Lowered by unpredictable danger, physical threat, betrayal; raised by secure attachment | Shattered assumptions (Janoff-Bulman 1992) |
| Future outlook | Lowered by powerlessness and failure; raised by mastery | Learned helplessness (Seligman 1975) |
| Escape assessment | Raised by available choice and removal of the aversive; lowered by powerlessness and being controlled. It raises flight and lowers freeze | Defensive distance: flight when escape is open, freezing when it is not (Blanchard & Blanchard 1989; Gray & McNaughton 2000) |
| Autonomic activation | Physical threat, unpredictable danger, punishment | Design choice |
| Vicarious learning | Observed success and failure of others | Social learning (Bandura 1977) |
| Social comparison | Feeds assertion | Design choice |

Basis: published finding for each direction. Every weight is a design choice, marked `provenance: estimated` in the topology. With these in place an escapable threat settles on flight and an inescapable one on freezing.

### 4.7 Disposition

Disposition axes set weights and accessibility at initialisation. One vocabulary (`DispositionVocabulary`) serves the derivation engine and the CAPS network. Each ordered axis has a neutral midpoint (principled, measured, semi-autonomous, compromising); unknown terms are logged and treated as neutral. Compromising is the midpoint of conflict mode because it is moderate on both assertiveness and cooperativeness in the Thomas–Kilmann scheme. Threat sensitivity is a gain on incoming threat weights, larger for conservative agents.

Basis: design choice for every modifier size. The direction of each follows the trait it stands for.

---

## 5. Emotion regulation and coping

### 5.1 When regulation happens

Regulation effort is proportional to how far the strongest non-positive emotion is above the intensity regulation aims for (0.3), reduced by fatigue: `effort = 0.5·(1 − depletion)·max(0, intensity − 0.3) / 0.7`. An emotion at or below 0.3 needs no effort and is not regulated.

Basis: published model. Bosse, Pontier & Treur (2010), a computational form of Gross's process model, gives effort proportional to the discrepancy from a desired level, and the 0.3 level. In that model the discrepancy is signed and the desired level is pursued from both sides; counting only the excess above it (regulation turns a felt emotion down; up-regulating a faint negative emotion is not modelled) is a design choice. The long-run audit found that with the absolute discrepancy effort rose as a repeated insult habituated (0.064 at intensity 0.39, 0.210 at 0.007) and every faint repetition was regulated and charged the pool; now effort is 0.186 at 0.56, 0.064 at 0.39 and zero once the emotion has faded to 0.3 or below (all 50 repetitions regulated before, 7 now).

### 5.2 Choosing a strategy

Strategies are Gross's (1998) five families plus social strategies. The choice is a cascade.

1. **Safety gate.** High fatigue or overwhelming intensity pins attentional deployment. Basis: published finding (Sheppes et al. 2011: people prefer distraction at high intensity).
2. **CAPS cascade.** The network settles on the situation and the social context. If one regulation output is at least 0.3 strong and ahead of the next by 0.10, it is chosen.
3. **Predictor.** Disposition-derived capacities choose when one clearly dominates.
4. **Model.** Otherwise the language model chooses.

The CAPS cascade receives the appraisal's classification of the situation, the agent's reading of the other person's distress and its trajectory, its trust in them, and its own felt dominance. Every one of these is something the agent has observed or feels.

Basis: the cascade order is a design choice. The 0.3 and 0.10 thresholds were set against the engine's own output (leader strength 0.29 to 0.87, lead 0.01 to 0.14 across reference dispositions and situations) and are design choices.

### 5.3 Coping

When an emotion is strong enough to work on but not overwhelming (above 0.6, up to 0.75), the coping loop takes the episode: choose a strategy, apply it, re-appraise, repeat up to three times. Strategies that change the emotion route to regulation; problem-focused strategies change goals, drives and attention, and their re-interpretation becomes the felt state.

If coping finds nothing to act on, ordinary regulation applies.

Basis: published model. Lazarus & Folkman (1984): coping is a cycle of appraisal, action and re-appraisal. The strategy list follows Carver, Scheier & Weintraub (1989). The 0.6 to 0.75 window and the limit of three iterations are design choices.

### 5.4 Effects of regulation

A successful regulation records the outcome, replaces the felt-state wording, charges the shared resource pool, writes history, shifts mood by the change it makes to the appraisal's emotion centre (§3), and teaches the CAPS network.

Basis: published model for effort drawing on a limited resource (Hockey 1997, compensatory control). That regulation changes the emotion itself, and therefore mood, is Gross (1998).

---

**The effort pool recovers with the clock.** Effort spent on regulation and on intense search accumulates in one pool (motivated by Hockey's 1997 compensatory-control framework; the single shared pool is a design choice). The pool restores `recoveryRate` units per minute of clock time, default 0.5, so a fully spent pool of 10 is restored in twenty minutes. Recovery does not depend on how often the host ticks or on which code path a tick takes. The minute as the unit is a design choice. The long-run audit found the earlier per-call recovery never ran for some agents: fatigue of 0.44 was unchanged after 300 quiet minutes.

## 6. Cognitive dissonance

Consolidation detects contradictions between beliefs, or between beliefs and behavioural patterns, and stores them as tensions.

- While a tension exists it biases mood: raised arousal, lowered pleasure and dominance, capped.
- A tension at or above 0.5 is brought to the agent's attention once.
- The bias ends when the tension is resolved.

Basis: published model. Festinger (1957); dissonance as measurable discomfort (Elliot & Devine 1994). Bias sizes and the 0.5 threshold are design choices.

---

## 7. Situational personality

A situation pulls trait expression away from its baseline while it lasts.

    displacement ← displacement + (1 − (1 − α)^(Δt / interval)) × (target − displacement)

With α = 0.30 per one-minute interval, displacement is halfway to target after about two minutes of sustained evidence and at target within the ten-minute hold. The result does not depend on how often the host ticks.

Basis: published finding. Within-person variation in trait expression across occasions is as large as between-person variation (Fleeson 2001). No time constant is published; the rate and interval are design choices.

---

## 8. Theory of mind

Two sources feed an agent's reading of another's emotional state.

- **Observation.** When the host reports that an agent saw another act (`observeCharacterState`), a Bayesian network updates on the behaviour and the threat the other is under. This reading rests on evidence about that person.
- **Impression.** With no observation, the tick infers a reading for the interaction partner from the agent's own appraisal of the exchange. It is made once per exchange and never overwrites an observed reading.

Basis: published model for inferring mental states by Bayesian inversion of observed behaviour (Baker, Saxe & Tenenbaum 2009). The impression path is egocentric inference (Epley et al. 2004), labelled as such in the code. Personality modulation of the evidence (suspiciousness shifting ambiguous behaviour toward threat) follows Combs et al. (2007).

Limit: the impression path is weak evidence. An agent that must reason about hidden roles needs the observation path fed by the host.

---

**A reading goes stale.** The agent's reading of how someone feels is of the moment it was made. With no new observation it relaxes toward not knowing, a third on each of the three states:

    p(now) = 1/3 + (p(then) − 1/3) × 0.5 ^ (elapsed / 30 minutes)

This is the prediction step of a hidden-state filter with a symmetric chance of change. The thirty minutes is a design choice, longer than the agent's own felt emotion because another person's mood is assumed to outlast one exchange. Relaxing to equal weights, not to the personality-shifted prior the engine starts from, is a simplification.

## 9. Memory and knowledge

### 9.1 Forgetting memories

    retention = recency ^ (1 − 0.9 × importance) × trust

Importance slows the fade; it does not gate retention. With the default threshold of 0.1 a neutral memory lasts about four half-lives and an important one several times longer. A forgotten memory is superseded, not erased: it leaves retrieval, keeps an audit trail, and can be reinstated.

Basis: published findings. Availability follows recency and use (Anderson & Schooler 1991). Emotional arousal slows forgetting (McGaugh 2004). Forgetting as loss of access with storage intact is Bjork & Bjork (1992). The protection factor of 0.9 is a design choice.

Open: nothing in neocortex or agency constructs the hygiene orchestrator. See `CLOSING-THE-GAPS.md`.

### 9.2 Confidence decay in the knowledge graph

A node's confidence decays from the latest of its decay reference, last observation, last retrieval and last progress.

    half-life = base × originFactor × (1 + ln(1 + storageStrength))

Re-observing a node resets the clock; repeated use slows later decay; stated facts outlast inferences and speculation.

Basis: published model for the two strengths (Bjork & Bjork 1992: retrieval strength decays, storage strength grows with use and slows the decay). Ebbinghaus (1885) for the exponential form. The origin factors and the logarithmic scaling are design choices.

### 9.3 Graduation of experience into belief

An experience becomes a node in the knowledge graph when it is corroborated by other memories from the same agent about the same subject. The memory does not corroborate itself, and other agents' memories do not count. A memory waiting for corroboration is held in a pending set and re-checked when new evidence about its subject arrives.

Below the corroboration gate (default 2) the score is zero. At or above it:

    score = (1 − (1 − c) × 0.75ⁿ) × (0.5 + 0.5 × capacity)

where `c` is the memory's confidence (0.5 when absent), `n` the number of corroborations, and `capacity` the agent's relational complexity. An ordinary observation with two corroborations graduates; with one it does not. Formative memories, and memories with no entity that could be corroborated, are exempt from the gate.

Basis: the combination of independent pieces of evidence is noisy-OR (Pearl 1988). That repeated, consistent experience consolidates into semantic knowledge is complementary learning systems (McClelland, McNaughton & O'Reilly 1995). The gate of 2, the 0.75 retention of doubt per corroboration and the capacity term are design choices.

### 9.4 Reflection and temporal focus

- The agent's stored reflections are retrieved by salience each tick, up to five. Basis: published model (Park et al. 2023, generative agents, where reflections are retrieved with observations).
- Temporal focus ranks what is coming up and what changed in the last week, up to seven items, using the agent's derived subgraph weights. Basis: design choice; the cap follows the working-memory span (Miller 1956).

### 9.5 Strategy learning

Reflection on what worked uses the agent's own evidence, newest first, within three of its derived decay half-lives.

Basis: design choice. The half-life is personality-derived; the cut at three half-lives is where weight falls under an eighth.

---

## 10. Curiosity and recurring thought

### 10.1 Curiosity

Curiosity is a response to a gap in what one knows that one is aware of.

- **Gap intensity** = partial knowledge × salience × goal boost. Partial knowledge is highest when a node is half-known: the entropy of how complete its expected structure is, or of its confidence. Salience rises with connectivity.
- **Focus** is specific when one gap is at least twice the next, otherwise diversive.
- **Hedonic tone** shifts toward deprivation when the dominant gap is goal-relevant or on the tip of the tongue.
- **Comprehension** is the intensity-weighted completeness of the top gaps.
- **Per agent.** Curiosity signals are computed for each agent with that agent's derived category and subgraph weights.

Basis: published models. Loewenstein (1994), information-gap theory: curiosity peaks with partial knowledge. Berlyne (1960), specific versus diversive exploration. Litman (2005), interest-type versus deprivation-type curiosity. Silvia (2006), novelty with comprehensibility. The dominance ratio of 2, the salience floor of 0.3 and the weights are design choices.

### 10.2 Recurring thought

    composite = recurrence × (0.5 + 0.5 × severity)

Recurrence is how often the topic has come up in the window. Severity is the weighted mean of the symptoms that could be measured: failure to habituate, resistance to closure, attentional capture, arousal, negative valence, avoidant action tendency. A symptom with nothing to measure it is left out, not counted as zero.

A topic that does not recur is not a recurring thought, however dark. A topic that recurs without distress stops at fixation. Distress scales a recurring topic to obsession and rumination.

Basis: published models. Perseverative cognition (Brosschot, Gerin & Thayer 2006); rumination as passive, repetitive focus on distress (Nolen-Hoeksema 1991). The multiplicative form, the 0.5 ceiling and the thresholds (0.3, 0.6, 0.8) are design choices.

---

## 11. Goals

- **Attention signals.** A goal that becomes urgent, or decays, is signalled when the condition starts and again only after it has cleared.
- **Merging.** Sibling goals merge only when their names overlap on content words and neither carries a word the other lacks.
- **Prompt selection.** Consolidation ranks crystallised attractors and keeps the top five, never two from one competition group.
- **Recognition and decomposition.** Goals are recognised from experience and broken into sub-goals by a language model, given only the task and an output schema. With no model both return nothing.

Basis: design choices. The cap of five is loosely motivated by the capacity of the focus of attention (Cowan 2001).

---

## 12. Citations in the code: what was checked

Citations that earlier work or sub-agents put in Javadoc and comments were checked against search results for the papers' abstracts. Full texts were not read.

**Checked and corrected in the code.**

| Citation as it stood | What the paper reports | Change |
|---|---|---|
| Blackford et al. 2011, slower habituation in anxiety | The 2011 paper reports sustained amygdala response to newly familiar faces. Failure to habituate in inhibited temperament is Blackford et al. 2013. | Citation changed to 2013 |
| Pulcu et al. 2014, anhedonia and delay discounting | Steeper discounting in current major depression, tracking hopelessness. Not a study of anhedonia. | Comment now says so; applying it to the Anhedonia facet is labelled a design choice |
| Joormann & Gotlib 2010, "working-memory updating deficit impairs reappraisal" | Reduced inhibition of negative material in depression goes with more rumination and less reappraisal | Comment reworded to the finding |
| Preece 2022, alexithymia | The strategies paper is Preece et al. 2023 (N=501, cross-sectional): less reappraisal, more suppression | Year and finding corrected |
| "Vois 2026 (3-wave, N=454)", perfectionism predicts suppression | A 2026 three-wave study in *Journal of Personality* finds group-level relations between perfectionistic concerns and suppression and no within-person effect. Authorship was not confirmed. | Comment reworded; author removed |

**Checked and found consistent.** Manning et al. 2014 (lower conscientiousness, more short-term impatience).

**Not checked.** These are well-known works and are probably cited correctly for the idea they are attached to, but nobody verified them in this pass.

- Avery & Blackford (2016), habituation in social fear
- Rimé (2009), social sharing of emotion
- Thomas (1992), conflict modes
- Fenigstein & Vanable (1992), paranoia and self-consciousness
- Wiggins (1979), Bowlby (1969), Brehm (1966), Deci & Ryan (1985), March (1991), Cohen, McClure & Yu (2007), Carver & Scheier (1998), cited for the paired competition groups
- Janoff-Bulman (1992), Seligman (1975), Blanchard & Blanchard (1989), Bandura (1977), cited for topology nodes

**Not a research source.** Walker (2013), cited for the fawn response, is a clinical self-help book. The fawn response has no standing in the experimental literature on defensive behaviour; its place in the defensive competition group is a design choice.

Older documents in this tree cite many more papers. Those were not audited.

---

## 13. References

Anderson, J. R., & Schooler, L. J. (1991). Reflections of the environment in memory. *Psychological Science*, 2, 396–408.

Baker, C. L., Saxe, R., & Tenenbaum, J. B. (2009). Action understanding as inverse planning. *Cognition*, 113, 329–349.

Blackford, J. U., Allen, A. H., Cowan, R. L., & Avery, S. N. (2013). Amygdala and hippocampus fail to habituate to faces in individuals with an inhibited temperament. *Social Cognitive and Affective Neuroscience*, 8, 143–150.

Berlyne, D. E. (1960). *Conflict, Arousal, and Curiosity*. McGraw-Hill.

Bjork, R. A., & Bjork, E. L. (1992). A new theory of disuse and an old theory of stimulus fluctuation. In *From Learning Processes to Cognitive Processes*. Erlbaum.

Bosse, T., Pontier, M., & Treur, J. (2010). A computational model based on Gross' emotion regulation theory. *Cognitive Systems Research*, 11, 211–230.

Botvinick, M. M., Braver, T. S., Barch, D. M., Carter, C. S., & Cohen, J. D. (2001). Conflict monitoring and cognitive control. *Psychological Review*, 108, 624–652.

Brosschot, J. F., Gerin, W., & Thayer, J. F. (2006). The perseverative cognition hypothesis. *Journal of Psychosomatic Research*, 60, 113–124.

Bouton, M. E. (2004). Context and behavioral processes in extinction. *Learning & Memory*, 11, 485–494. (Given from memory; not checked against the source in this revision.)

Carver, C. S., Scheier, M. F., & Weintraub, J. K. (1989). Assessing coping strategies. *Journal of Personality and Social Psychology*, 56, 267–283.

Combs, D. R., Penn, D. L., Wicher, M., & Waldheter, E. (2007). The Ambiguous Intentions Hostility Questionnaire. *Cognitive Neuropsychiatry*, 12, 128–143.

Corr, P. J. (2004). Reinforcement sensitivity theory and personality. *Neuroscience and Biobehavioral Reviews*, 28, 317–332.

Cowan, N. (2001). The magical number 4 in short-term memory. *Behavioral and Brain Sciences*, 24, 87–114.

Ebbinghaus, H. (1885). *Über das Gedächtnis*. Duncker & Humblot.

Elliot, A. J., & Devine, P. G. (1994). On the motivational nature of cognitive dissonance. *Journal of Personality and Social Psychology*, 67, 382–394.

Epley, N., Keysar, B., Van Boven, L., & Gilovich, T. (2004). Perspective taking as egocentric anchoring and adjustment. *Journal of Personality and Social Psychology*, 87, 327–339.

Festinger, L. (1957). *A Theory of Cognitive Dissonance*. Stanford University Press.

Fleeson, W. (2001). Toward a structure- and process-integrated view of personality. *Journal of Personality and Social Psychology*, 80, 1011–1027.

Gebhard, P. (2005). ALMA: a layered model of affect. *Proceedings of AAMAS 2005*.

Gilbert, D. T., & Wilson, T. D. (2007). Prospection: experiencing the future. *Science*, 317, 1351–1354.

Gray, J. A., & McNaughton, N. (2000). *The Neuropsychology of Anxiety* (2nd ed.). Oxford University Press.

Gross, J. J. (1998). The emerging field of emotion regulation. *Review of General Psychology*, 2, 271–299.

Higgins, E. T., King, G. A., & Mavin, G. H. (1982). Individual construct accessibility and subjective impressions and recall. *Journal of Personality and Social Psychology*, 43, 35–47.

Hockey, G. R. J. (1997). Compensatory control in the regulation of human performance under stress and high workload. *Biological Psychology*, 45, 73–93.

Joormann, J., & Gotlib, I. H. (2010). Emotion regulation in depression: relation to cognitive inhibition. *Cognition and Emotion*, 24, 281–298.

Kamin, L. J. (1969). Predictability, surprise, attention, and conditioning. In *Punishment and Aversive Behavior*. Appleton-Century-Crofts.

Krueger, R. F., Derringer, J., Markon, K. E., Watson, D., & Skodol, A. E. (2012). Initial construction of a maladaptive personality trait model and inventory for DSM-5. *Psychological Medicine*, 42, 1879–1890.

Lazarus, R. S. (1991). *Emotion and Adaptation*. Oxford University Press.

Lazarus, R. S., & Folkman, S. (1984). *Stress, Appraisal, and Coping*. Springer.

Litman, J. A. (2005). Curiosity and the pleasures of learning. *Cognition and Emotion*, 19, 793–814.

Loewenstein, G. (1987). Anticipation and the valuation of delayed consumption. *The Economic Journal*, 97, 666–684.

Loewenstein, G. (1994). The psychology of curiosity. *Psychological Bulletin*, 116, 75–98.

Manning, J., et al. (2014). Personality influences temporal discounting preferences: behavioral and brain evidence. *NeuroImage*, 98, 42–49.

Mazur, J. E. (1987). An adjusting procedure for studying delayed reinforcement. In *Quantitative Analyses of Behavior, Vol. 5*. Erlbaum.

McClelland, J. L., McNaughton, B. L., & O'Reilly, R. C. (1995). Why there are complementary learning systems in the hippocampus and neocortex. *Psychological Review*, 102, 419–457.

McClelland, J. L., & Rumelhart, D. E. (1981). An interactive activation model of context effects in letter perception. *Psychological Review*, 88, 375–407.

McGaugh, J. L. (2004). The amygdala modulates the consolidation of memories of emotionally arousing experiences. *Annual Review of Neuroscience*, 27, 1–28.

Mehrabian, A. (1996). Pleasure-arousal-dominance: a general framework for describing and measuring individual differences in temperament. *Current Psychology*, 14, 261–292.

Miller, G. A. (1956). The magical number seven, plus or minus two. *Psychological Review*, 63, 81–97.

Miller, N. E. (1944). Experimental studies of conflict. In *Personality and the Behavior Disorders*. Ronald Press.

Mischel, W., & Shoda, Y. (1995). A cognitive-affective system theory of personality. *Psychological Review*, 102, 246–268.

Nolen-Hoeksema, S. (1991). Responses to depression and their effects on the duration of depressive episodes. *Journal of Abnormal Psychology*, 100, 569–582.

Ortony, A., Clore, G. L., & Collins, A. (1988). *The Cognitive Structure of Emotions*. Cambridge University Press.

Park, J. S., O'Brien, J. C., Cai, C. J., Morris, M. R., Liang, P., & Bernstein, M. S. (2023). Generative agents: interactive simulacra of human behavior. *Proceedings of UIST 2023*.

Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems*. Morgan Kaufmann.

Pearce, J. M., & Hall, G. (1980). A model for Pavlovian learning. *Psychological Review*, 87, 532–552.

Pulcu, E., et al. (2014). Temporal discounting in major depressive disorder. *Psychological Medicine*, 44, 1825–1834.

Rankin, C. H., et al. (2009). Habituation revisited: an updated and revised description of the behavioral characteristics of habituation. *Neurobiology of Learning and Memory*, 92, 135–138.

Rescorla, R. A., & Wagner, A. R. (1972). A theory of Pavlovian conditioning. In *Classical Conditioning II*. Appleton-Century-Crofts.

Roseman, I. J. (1996). Appraisal determinants of emotions. *Cognition and Emotion*, 10, 241–277.

Russell, J. A. (1980). A circumplex model of affect. *Journal of Personality and Social Psychology*, 39, 1161–1178.

Scherer, K. R. (2001). Appraisal considered as a process of multilevel sequential checking. In *Appraisal Processes in Emotion*. Oxford University Press.

Sheppes, G., Scheibe, S., Suri, G., & Gross, J. J. (2011). Emotion-regulation choice. *Psychological Science*, 22, 1391–1396.

Silvia, P. J. (2006). *Exploring the Psychology of Interest*. Oxford University Press.

Thompson, R. F., & Spencer, W. A. (1966). Habituation: a model phenomenon for the study of neuronal substrates of behavior. *Psychological Review*, 73, 16–43.

Widrow, B., & Hoff, M. E. (1960). Adaptive switching circuits. *IRE WESCON Convention Record*, 4, 96–104.
