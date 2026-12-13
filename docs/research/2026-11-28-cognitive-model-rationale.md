# The cognitive model as built: what each mechanism does and why

Date: 2026-11-28. Describes the code on branch `claude/magical-sagan-5e2uum`.

This document is the current reference for the cognitive model. For each mechanism it states the rule the code implements, the source the rule comes from, and which numbers are design choices. Earlier research and design documents in this tree record how the model was arrived at; where they disagree with this document about what the code does, this document is right and the older one carries a note saying so.

**How to read the "basis" lines.** Three labels are used.

- **Published model**: the rule is a direct implementation of a named model. The citation is one I am confident of.
- **Published finding**: the direction of an effect is from the literature; its size here is a design choice.
- **Design choice**: no published value exists, or none was used. These are the parameters the evaluation programme should treat as free.

Citations already in the code were spot-checked; section 12 lists what was corrected and what was not checked.

Nothing in this document has been validated against behaviour. It says why the code is built this way, not that it works.

**Scripted numbers.** Numbers given as measured in the long-run harness with scripted appraisals were measured on the scripted check vectors as they were before they were re-based on recorded real-model replies (now `Situations.registerBeforeRebase`), unless a passage says otherwise. Which properties still hold on the re-based vectors, and the new numbers, are in the longitudinal audit, "Since this audit: scripted vectors re-based on recorded replies".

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

### 1.1 Prompt framing

Every prompt section, the preamble (`CognitivePreambleGenerator`) and every section preface (`DirectiveSection`) states what is the case for the character. Second person describing the character ("You feel strong fear", "You trust sam deeply") is description; nothing addresses the actor or the model with what to do ("Consider this context in your response", "The strongest drive should steer…", "Adjust your tone…", "Foreground the channels…", "let it shape your tone", "apply what worked", "do not comment on or explain it"). A section without a preface of its own is introduced as "This is part of your present state:". What the actor does with the state is the actor's business. `PromptFraming.instructionsIn` is the check: modal instructions anywhere ("should", "must", "make sure", "in your response") and an imperative verb at the start of a sentence, a clause after a dash, semicolon or colon, or a bullet. `PromptFramingTest` applies it to every preface, the preamble, the channel lines and every string literal in the prompt-rendering sources; S11 applies it to the prompts rendered over S05 and S10. It is a pattern check and finds only the forms it lists. Prompts that instruct a sub-model to do a task (the appraisal, synthesis, summarisation and classification calls) are task prompts, not character state, and are not covered.

Basis: design choice. Whether a described state steers a real model better or worse than an instructed one was not checked: all models in these runs are scripted.

`cognitive-runtime`'s capability sections (goals, temporal, memory, entity knowledge, disposition, needs, consolidation, appraisal, inner thoughts) are held to the same standard. `PromptFramingGuardTest` renders every capability with state that makes its section appear and scans every string literal in the module's main sources; the module does not depend on `cognition`, so the check is a test-scope copy of `PromptFraming`'s patterns (`PromptFramingChecker`) that must be kept in step with it. The briefing section is the exception, and the only one: `cognitive-runtime` is the briefed stream (§1.2), and a brief tells the character who it is. The shipped persona briefings instruct in their grounding and echo layers ("Draw on…", "Think and respond as…", "Be direct."), and `briefingSectionsAreTheOnePlaceInstructionIsAllowed` states the rule: instruction in the briefing section, description everywhere else.

### 1.2 Two kinds of character

There are two kinds of character, and the two are not mixed.

- **Emergent** (`cognition`: `CognitionCore`, `CognitivePipelineBuilder`). No briefing. The character comes from its memories, its emotions and its personality facets. Nothing the author wrote to tell it who it is or how to behave reaches any prompt, or any sub-model prompt, that the module builds.
- **Briefed** (`cognitive-runtime`: `CognitiveAvatar`). A written brief and its echo give the character; the cognitive models drive its goals and motivation and let it learn over time (goals, drives, memories, entity knowledge, temporal focus, consolidation). It leaves out emergent emotion (per-turn appraisal, mood, regulation and coping, CAPS-driven emotional reaction) because that costs a sub-model call per turn and a lot of state; a brief plus echo is good enough for day-to-day tasks such as mentoring or coaching, including in the persona of a fictional or real person.

The emergent pipeline carries the switch, `CharacterSource { EMERGENT, BRIEFED }`, default EMERGENT (`CognitivePipelineBuilder.characterSource`, or `casehub.cognition.character-source` through `CognitionCoreFactory`). BRIEFED restores exactly what the pipeline rendered before the switch existed. A briefing on a descriptor in EMERGENT mode is not an error (hosts share descriptors with other systems): it is left out and logged once per agent at INFO. The capability manifest lists `character-source` and `emergent-lint`.

How author text is classified:

| Source of text | Where it reached a prompt before | Kind | EMERGENT | BRIEFED |
|---|---|---|---|---|
| `AgentDescriptor.briefing()` | `CognitiveSystemPromptRenderer` (both branches); inner-life sub-model prompt (`"Personality: <name> — <briefing>"`) | briefing | left out | as before |
| `AgentDescriptor.voice()` (description, register, accent, catchphrases, speech patterns, vocabulary uses / avoids, quirks, personas) | `CognitiveSystemPromptRenderer` voice block | voice / style (author-scripted manner); ambiguous, excluded by default | left out | as before |
| `AgentDescriptor.archetype()`, `archetypeAdjectives()` | not rendered by this module | identity label | not rendered | not rendered |
| Soft constraints (`ConstraintSeverity.SOFT`) | `ConstraintPromptSection` in `CognitionCore.promptSections` | briefing (an author rule for how the character behaves) | left out | as before |
| Hard constraints | system prompt "Prime Directives" | hard constraint: a guardrail on the agent as software, not character | kept | kept |
| `AgentDescriptor.name()` | system prompt heading; inner-life prompt | identity (name) | kept (`Name: <name>` in the inner-life prompt) | kept |
| Disposition profile terms and axes | system prompt personality block (only when a voice was present); inner-life prompt; deductive goal formation | personality facets, as description | kept (personality block rendered whenever there is a profile) | as before |
| Declared goals (`AgentGoal`) | names only: deductive goal formation sub-model as "existing goals", goal counting; descriptions never rendered | author objectives; ambiguous, unchanged | unchanged | unchanged |
| Templates (`TemplateRef`) | never rendered by this module (the eidos renderer renders them) | author prompt fragments | not rendered | not rendered |
| Seeded memories and biography (`memory-seeding`) | memory, reflection, belief and goal sections | memory: the emergent input | kept | kept |
| Seeded personality-profile archetype family (`archetype-1-family`) | `ShadowArchetypePromptSection` as "You are a <Family>." | personality label from a seed; ambiguous | reworded as description ("Your personality has the shape of the <Family> archetype") | same |
| Derived state (mood, appraisal, drives, CAPS attractors, beliefs) | every section | derived state | kept | kept |

**The lint.** `EmergentLint` checks for briefing and scripting where an emergent character must not have them: on inputs before a run (`check(AgentDescriptor…)`, `check(CognitiveDefaults)`), on the text a host contributes at run time (`EmergentLintGate`: sections added through a section customizer, standing-context sources, the inner-life prompt's channel context and extra sections; policy OFF / WARN / FAIL, default WARN, FAIL in this repository's tests; not applied in BRIEFED mode), and from a host's own test (`EmergentLint.check(…).assertClean()`). It reuses `PromptFraming` for instruction forms and adds identity scripting ("You are a/an/the …", "You are <Name>", "Your personality is…", "You always / never…", "As <Name>, you…", "stay in character", "respond / speak / talk as or like…", "speak in…") and reuse of six or more consecutive words of the descriptor's briefing, voice, archetype or soft-constraint text. Sub-model task prompts may instruct their sub-model and give it a task role; they are linted for briefing and scripting only. Seeded memories are linted at report level only. The module's own sections are fixed wording over state and are linted by its tests (`EmergentCharacterGuardTest`, `EmergentLintTest`), not at run time; at run time that would lint the agent's own memories as if they were author text.

Basis: the rule is the owner's; the classification and the patterns are design choices. Every pattern is a heuristic that catches wording, not intent: a brief written entirely as third-person description, or written as a memory, passes.

---

## 2. Appraisal

### 2.1 Stimulus evaluation checks

The appraisal strategy scores an observation on Scherer's stimulus evaluation checks: relevance, novelty, urgency, conduciveness, controllability, adjustability, internal standards, external standards. Two causal-attribution checks were added: `self-agency` and `other-agency`, each 0 to 1.

Basis: published model. Scherer (2001), component process model; the causal-attribution check is part of Scherer's implication assessment and of Roseman's (1996) agency dimension.

### 2.2 From checks to emotions

`EmotionMapper` maps the check vector to OCC emotion types (Ortony, Clore & Collins 1988).

| Emotion | Condition | Why |
|---|---|---|
| Fear | Obstructive, low control, and still to come (when the appraisal says) | OCC prospect emotion; low coping potential (Scherer) |
| Anger | Obstructive, high control, not self-blame, not "nobody caused it" | Other-accountability (Roseman 1996; Lazarus 1991) |
| Distress | Obstructive with neither fear nor anger, including the share of a low-control loss that has already happened | OCC well-being emotion |
| Joy | Conducive (> 0.2) | OCC well-being emotion |
| Hope | Novel and desirable (conducive > 0.2), and still to come (when the appraisal says) | OCC prospect emotion: the prospect of a desirable event |
| Interest | Novel and not obstructive | Interest as a knowledge emotion (Silvia 2006) |
| Shame, remorse | Internal standards violated; remorse when controllable | OCC attribution emotions |
| Reproach | External standards violated by someone | OCC attribution emotion |
| Pride | Standards met, clearly conducive, and self-caused | OCC: approving of one's own praiseworthy act |
| Gratitude | Conducive (> 0.2) and other-caused | OCC compound emotion |
| Admiration | External standards met, clearly conducive (> 0.6), and other-caused; intensity relevance × standards × conduciveness | OCC attribution emotion, the counterpart of pride for another's doing |

When an appraisal supplies no agency values, the older conditions apply (standards and control stand in for attribution), so existing callers behave as before.

**Each positive emotion fires on the mirror of its negative counterpart's condition.** Joy and distress, hope and fear, gratitude and anger use the same conduciveness threshold on either side of zero (`EmotionMapper.VALENCE_THRESHOLD`, 0.2, the value distress, fear and anger already used) and the same attribution test. The standards checks are one-sided (1.0 means nothing was violated): they measure blame, the size of a violation, and cannot show praise. Reproach and shame read the violation; pride and admiration need a clearly good outcome of one's own or another's act as the evidence of a praiseworthy act, and that outcome's size scales their intensity. The long-run audit found admiration at relevance × standards, 0.55 for any mildly good event someone caused, against 0.22 for each negative emotion of the mirror event, so that equal numbers of equal and opposite events held mood at P +0.48 (+0.21 after the saturation fixes); joy needed conduciveness above 0.3 where distress needed below −0.2, gratitude above 0.6 where anger needed below −0.2, and hope fired on any novel, merely non-obstructive event. Now the mild good and bad events of that scenario give JOY and GRATITUDE 0.22 against ANGER 0.22, emotion centres +0.088 and −0.112, and mean pleasure over 400 alternating events is −0.078 (−0.029 after a good event, −0.124 after a bad one). The remaining tilt is the ALMA projection itself (anger −0.51 against joy and gratitude +0.40, Gebhard 2005), not a firing condition. Distress is still replaced by fear or anger while joy is kept beside gratitude; because the mood signal is the intensity-weighted centre, the number of emotions does not change its size. The prior-less satisfaction and disappointment rules are not mirrors of each other; the prospect emotions proper are settled from priors (§2.3). Basis: published model for the pairs (OCC 1988); the shared threshold is a design choice.

The thresholds on each condition are design choices. Since the first real-model run each is the centre of a short ramp, not a step (§2.11).

**Prospect against outcome.** Fear and hope are prospect-based in the OCC model (Ortony, Clore & Collins 1988): displeasure or pleasure about the prospect of an event; the reaction to an undesirable event that has occurred is distress. The mapper fired fear on any bad, low-control event, so a loss that had already happened was felt as fear: 16 of 16 real-model loss appraisals (first real-model run, finding 1). The appraisal now gives one more check, `still-to-come` (`SecDimensions.STILL_TO_COME`, in [0, 1]: 1 still ahead, 0 already happened and settled); the prompt asks for it with two calibration anchors (a loss that cannot be undone ≤ 0.2; a danger that has not struck ≥ 0.7). Fear and hope are weighted by `prospect = ramp(still-to-come; centre 0.5, half-width 0.2)`; the share of a bad, low-control event that is not prospect is distress, and the avoidance tendency is weighted by the same prospect (there is no sadness-family readiness in the `ActionReadiness` vocabulary, so a past loss adds none). Absent (scripted vectors, replies recorded before the check, a host strategy that does not supply it, a non-numeric value), prospect is 1 and fear, hope and avoidance fire exactly as before. Prospect settling (§2.3) still composes: a fear about a coming event, then the event appraised as happened and bad, gives fears-confirmed and distress and no new fear (`EmotionMapperRampTest.aFearAboutAComingEventSettlesWhenTheEventOccurs`). The first-run report names Scherer's outcome-probability check as the appraisal information this stands for; the names of Scherer's individual checks were not verified (citation audit). Basis: published model for the prospect/outcome distinction; the check's name, scale, anchors and ramp are design choices. Measured (one small model; first-run report, "Since this run"): the loss gave distress in 20 of 20 trials and fear in none (still-to-come 0.10–0.20); the attack gave fear in 5 of 5 (still-to-come 0.8–0.9).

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

**Note added 2026-12-13.** The formula and the second bullet above describe the law until 2026-12-13. It is now a fixed share per repetition with one constant per valence:

    remaining = (1 − share) ^ repetitions
    share = constant × rate / 0.2        constant: 0.017 (pleasure negative), 0.04 (pleasure positive)

A weak response no longer habituates faster than a strong one, and a response at full intensity fades like any other. Basis: published finding (Yartsev, John & Ayduk 2026, full text and supplement read 2026-12-13) under the linking assumptions in `2026-12-13-habituation-experiment-protocol.md`, which also gives the evidence against the `(1 − intensity)` factor. The recovery rule and the 30-minute half-life are unchanged; the half-life is unsourced. The class Javadoc of `HabituationResponse` carries the full statement.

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

These weights no longer reach the appraisal prompt. They were rendered as an "Appraisal biases" block of instructions ("Weight urgency more heavily", …) computed from the same facets the prompt already lists, so within the appraisal the same trait was given twice; removing the block halved the hostile profile's urgency inflation and kept the trait-congruent emotion-type shifts (report `2026-11-29-where-personality-and-relationship-act.md`, Q1). In the observation path they now act nowhere; they still act mechanically in goal appraisal (`HeuristicGoalAppraisal`).

Basis: published finding for the direction of each term. Which trait leads each weight is read from the PID-5 facet definitions; no effect sizes are cited for these weights, so every coefficient and their order are design choices. The Jungian cognitive-function terms (±0.05 on fear and urgency, ±0.075 on the relationship weight) have no literature basis and are labelled so in the code. Before this pass the fear threshold was led by a Sensing/Intuition term spanning 0.1 to 2.5.

---

### 2.7 What an appraisal leaves behind

An appraisal is of a moment. What it left is felt less as time passes.

    remaining = 0.5 ^ (time since the appraisal / half-life)

- Each emotion's intensity, and the situation inputs the appraisal gave the CAPS network, are scaled by what remains. An emotion below 0.05 is no longer felt. When none is left the agent has no current appraisal, and nothing is being regulated.
- The wording written for the moment (the appraisal's narrative, and the regulated wording) is used only while at least half remains. After that the state is described from the faded intensities.
- The fear or hope the previous appraisal contributes as a prior (§2.3) is what remains of it, so a fear from hours ago does not turn the next piece of good news into relief.
- The tick that produced an appraisal still acts on it in full (`freshResult`).

Status: that emotion is the short-lived state and mood the longer one is the ALMA layering (Gebhard 2005). The half-life of ten minutes and the floor are design choices; the half-life is set below the time mood takes to recover (`AppraisalTickParticipant.setEmotionHalfLife`). The long-run audit found that without this the last appraisal stayed the agent's current emotion indefinitely: ten hours after an attack the agent was still at fear 0.95, its search was still narrowed and its prompt still described regulating.

### 2.8 Reaction size

Personality also scales how strongly an appraised event is felt. The appraisal resolves the situation into stimulus-evaluation numbers and the emotion mapper turns them into intensities; then the agent's derived gains scale those intensities (`ReactivityGain`, applied in `AppraisalTickParticipant` after habituation):

    i' = 1 − (1 − i) ^ g

with `g` = `AppraisalWeights.negativeReactivity` for emotions whose ALMA pleasure is negative and `positiveReactivity` for those whose pleasure is positive. A gain above 1 raises an intensity by a share of its headroom (the form `InteractionModulation.raise` uses for the anger gain), so a strong response approaches 1 and never reaches it; a gain below 1 lowers it; at `g = 1` the result is returned untouched, so a neutral profile is bit-for-bit what it was. The emotion's PAD projection is scaled with it, so the mood push (§3) and regulation effort (§5.1) follow.

The two gains are derived with the other appraisal weights (§2.6), in the same form `1 + Σ coefficient × (facet − 0.5)`, clamped to [0.5, 1.5]:

| Gain | Terms | Basis |
|---|---|---|
| negativeReactivity | Anxiousness +0.5, Emotional Lability +0.5, Hostility +0.3, Depressivity +0.2 | Published finding for the direction: neuroticism goes with stronger negative-affect reactivity (Larsen & Ketelaar 1991); BIS sensitivity with stronger response to punishment cues (Carver & White 1994). Which PID-5 facets stand in for neuroticism / BIS, and every magnitude, are design choices. |
| positiveReactivity | Anhedonia −0.5, Withdrawal −0.3 | Published finding for the direction: extraversion goes with stronger positive-affect reactivity (Larsen & Ketelaar 1991); BAS sensitivity with stronger response to reward cues (Carver & White 1994). Low Detachment standing in for extraversion / BAS, and every magnitude, are design choices. |
| the form `1 − (1 − i)^g` | — | Design choice |

Only facets enter the two gains (no axis or Jungian terms): an agent with no PID-5 facets reacts at gain 1.

**Where a personality gain now multiplies an appraisal-derived quantity.** Each quantity gets each facet at most once.

| Quantity | Gain | Facets |
|---|---|---|
| Felt intensity of the event's emotions | `ReactivityGain` | Anxiousness, Emotional Lability, Hostility, Depressivity (negative); Anhedonia, Withdrawal (positive) |
| Per-repetition habituation decrement | derived habituation rate (§2.4) | Impulsivity, Perseveration, Rigid Perfectionism, Anxiousness. The decrement is computed from the appraisal's own intensity, before the reactivity gain, so the gain does not feed back into it. |
| Irritation increment (interaction dynamics) | `InteractionDynamics.personality().gain` | Hostility, Emotional Lability (and reappraisal capacity). Provocation is read from the appraisal before the reactivity gain is applied. |
| Anger-family intensity under interaction dynamics | `InteractionModulation.angerGain` and the floor `p·E` | none: a function of irritation and depletion (since 2026-11-29 not of sensitisation, which carries no personality and had filled the shared headroom; §2.12). Facets reach it only through the irritation they built (row above). At the first insult irritation is zero and the felt intensity is exactly `1 − (1 − i)^g` with or without interaction dynamics (`S14ReactionSizeTest.theComposedGainIsTheSingleDerivedGain`). |
| Mood push | none | follows the intensity-weighted emotion centre of the scaled emotions |
| Regulation effort and coping window | none | functions of the scaled intensity |
| Relief, fears-confirmed, satisfaction, disappointment | none | settled from the previous appraisal's fear or hope, which already carries the gain |

Situational personality displaces facets for a while (§7); the gains are derived from the current facets, so a stressed agent reacts more for as long as the displacement lasts. That is one application of the displaced facet, not a second gain.

Limits. Recovery speed (how fast mood returns) is not touched; it is still the mood decay constant for every profile. Action tendencies are not scaled. Prospects held from anticipation (§2.5) are not scaled. With a real model the appraisal prompt also describes the personality (axes and facets) and the model moves the checks with it; that is a second process, not a second count (§2.10).

Measured (long-run harness, scripted appraisals; before → after): the attack moved arousal by +0.500 for every profile; now +0.502 anxious-cautious, +0.432 bold-calm, +0.500 neutral, +0.501 hostile-labile (the attack's fear is 0.95, near the ceiling, so the reactive agent's response grows little and most of the contrast is the calm agent's smaller one). Tenth insult 0.461 → 0.536 anxious-cautious, 0.138 → 0.082 bold-calm. Highest arousal under mockery, hostile-labile 0.384 → 0.550 against neutral 0.459. A neutral agent is regulated from a slight of conduciveness −0.60 on a graded series, an agent with Emotional Lability and Hostility at 0.9 from −0.50. The most reactive profile (gain 1.5) over 300 insults, 300 mild slights and an attack peaks at intensity 0.989 and arousal 0.929, with pleasure no lower than −0.720.


### 2.9 A reproducible appraisal prompt

The appraisal user message prints every list- or map-driven block in key order (drives by name, personality facets by name) and every number to two decimals in the root locale, so the same state gives a byte-identical prompt in every JVM. It printed the drives in the iteration order of an unordered map with 17 digits; the same first-tick prompt differed between JVMs, so 254 cached prompts missed on a rerun and about 190 calls re-asked identical questions (first real-model run, finding 2). The other sub-model prompts in `cognition` with the same defect, now fixed: deductive goal formation (drives from an unordered map, now by axis name), cross-axis goal enrichment (the axis-weight map printed by its `toString`, now by axis name with two decimals), strategy reflection (dimensions and trend metrics from unordered maps, now by key, root locale), inner life (the activated-drive list given to its sections, now sorted). Checked and already ordered: coping (SEC dimensions sorted), reflection synthesis (entity mentions in a linked map), regulation, BDI extraction, mood appraisal, mental model, user model, narrative and consolidation summaries. Basis: design choice (an engineering invariant).

### 2.10 Personality acts at two processes

Each trait acts once on each of two separable processes. (1) **The appraisal itself**: the prompt describes the disposition axes and the PID-5 facets, and the model's checks move with them in trait-congruent ways (anxious: more relevant, worse, more urgent; bold: better, more controllable; hostile: more controllable and more urgent), which changes which emotion fires as well as how strong it is. (2) **The slope from appraisal to emotion**: `ReactivityGain` (§2.8) scales the mapped intensity. Tong et al. (2010) report both in one data set: neuroticism went with more negative appraisal styles and with stronger appraisal–emotion relationships for anger, sadness, fear and guilt (abstract only). Larsen & Ketelaar (1991) show stronger reactions to a fixed induction. The compound of the two is therefore intended, not a double count; its size is uncalibrated: no effect size was found, and the gain's magnitudes stay design choices. **Contested:** Verduyn & Brans (2012) found neuroticism related to the frequency and duration of negative emotion and not to its intensity, on end-of-day ratings (abstract only); duration, a third process, is not modelled separately and was not acted on. What was a duplicate is gone: the "Appraisal biases" block (§2.6). Basis: published finding for the separation and the direction (Tong et al. 2010; Larsen & Ketelaar 1991), contested for intensity (Verduyn & Brans 2012); every magnitude a design choice. Measured after the change (one small model, 5 trials, 4 negative observations; factor of the felt negative peak against the same profile with the personality text removed and no gain): anxious-cautious ×1.22, bold-calm ×0.61, hostile-labile ×1.64, against the predicted ×1.31, ×0.55 and ×1.55 (from n = 3).

### 2.11 Ramps across the emotion mapper's thresholds

Every hard threshold of `EmotionMapper.mapEmotions` is now the centre of a ramp: a condition `x > t` is a weight that is 0 at `t − w`, ½ at `t` and 1 at `t + w`, smoothstep between (the form the CAPS settler's distortion gate uses), and each intensity is multiplied by the weights of its conditions. Two emotions told apart by one check blend across its ramp: anger and distress at controllability 0.5, remorse and shame at 0.5, fear and distress at the fear limit, which itself moves from 0.4 to 0.6 across urgency 0.7. Outside every ramp the result is unchanged to the bit (weights exactly 0 or 1; values within 1e-9 of an edge count as on it); on a threshold the emotion is half-strength instead of none; a 0.01 change in any input moves any intensity by at most 0.17 (`EmotionMapperRampTest`, 20 000 random appraisals on the model's 0.05 grid). A check the appraisal leaves out keeps its old default with the old strict comparison (the defaults controllability 0.5 and conduciveness 0 sit on thresholds), so a strategy that omits a check is unchanged. The thresholds, listed in the method's Javadoc, keep their meaning as ramp centres. The tendencies (`mapTendencies`) keep their steps, apart from the prospect weight on avoidance (§2.2).

Width: design choice, `RAMP_HALF_WIDTH = 0.10`, from the evidence: the model's values lie on a 0.05 grid (99.3%), repeated asks differ by about 0.05 per dimension, and 10% of conduciveness values sat exactly on ±0.20, so emotions appeared and vanished between identical trials. 0.10 is two grid steps and about two trial differences. Measured after the change (290 within-cell trial pairs; old step mapper and new mapper applied to the same replies): on the 24 pairs whose conduciveness crossed ±0.2, the largest jump of a valence-family emotion fell from 0.132 to 0.081 on average (max 0.193 to 0.150); a valence-family emotion on in one trial and off in the other by more than 0.1 in 25% of pairs before and 15% after. The peak label differs more often (31% → 36%): blends create near-ties, so a label is a poorer summary than the intensities.

A consequence on the scripted fixtures: mood moved by the intensity-weighted centre of the emotions with each projection already scaled by intensity, so an emotion split into two halves pushed mood less than one whole. The scripted betrayal (controllability 0.40, exactly the fear limit) left mood at +0.048 just after it, not −0.012 (S10, FINDING 21). Fixed in the mood bridge (§3, "Split responses"): the members of a ramp partition are pooled before the centre is taken.

### 2.12 Personality under sustained provocation

Under fifty identical insults a minute apart (scripted appraisal, interaction dynamics wired) the felt
response of the four profiles converged: 0.53 to 0.71 at the fiftieth insult, hostile-labile 0.617
against neutral 0.587; with a real model (12 insults, n = 3) neutral caught up with hostile-labile by
the fourth insult. The stage-by-stage trace (`SustainedProvocationTraceTest`) separates three things.
(i) The states differ in the expected direction: irritation at the fifth insult 0.76 / 0.66 / 0.45
(hostile-labile / neutral / bold-calm), patience at the fiftieth 0.16 / 0.26 / 0.41. (ii) The
differences did not reach what was felt: sensitisation, which carries no personality, filled the
anger gain's shared headroom by itself (gain 1.95 to 1.99 for every profile from about the tenth
insult), and the floor's raise of irritation by sensitisation put it at 0.96 to 0.98 of the
provocation for every irritation above 0.7. (iii) Part of the convergence is in the states
themselves: irritation's asymptote is compressed (0.87 / 0.84 / 0.75 at the fiftieth), because each
provocation adds a share of a shrinking headroom; and with a real model the neutral appraisal itself
worsens over the arc (conduciveness −0.4 to −0.8) while the hostile one does not, and hostile-labile
habituates faster (rate 0.34 against 0.20).

Literature (searched 2026-11-29, abstracts; full texts not read). Established: high trait anger goes
with more state anger across many provocations and in daily life, and more frequent and intense
consequences (Deffenbacher et al. 1996, *J. Counseling Psychology* 43, 131–148); trait anger, Type A
and dissipation-rumination predict aggression only under provocation, trait aggressiveness and
irritability under both (Bettencourt et al. 2006, *Psychological Bulletin* 132, 751–777: personality
differences are revealed by provocation, not erased by it); trait anger rests on hostile
interpretation (frequency), rumination (sustains and intensifies) and weaker effortful control
(Wilkowski & Robinson 2010, *J. Personality* 78, 9–38); low agreeableness lets aggression-related
cues raise aggression (Meier, Robinson & Wilkowski 2006, *Psychological Science* 17, 136–142).
Contested: whether high trait anger lasts longer (an adolescent study and a trait-rumination thesis
say yes; a laboratory study with a modified Taylor paradigm, n = 82, found trait variables largely
unrelated to the time course; Verduyn & Brans 2012 relate neuroticism to duration, not intensity).
Not found: any study of whether different people's anger converges under extreme, sustained
provocation. Situational strength (Meyer, Dalal & Hermida 2010) concerns constraints on behaviour
and does not settle felt intensity; a secondary report that escalating provocation steepens
aggression more for high trait aggression (Anderson et al. 2008) was not confirmed and is not cited.

The process × facet matrix is in the temporal-dynamics rationale (§9a). Diagnosis: (b) for (ii),
fixed by counting each state once: sensitisation acts through the habituation decrement, irritation
through the anger gain `1 + H·(1 − (1 − E)(1 − e_d))` or the floor `p·E`, whichever is larger; no
facet was added or moved; (c) for (iii), so the properties asserted are about onset, the mid-arc
level, a state difference reaching the felt response, and how long irritation lasts, not the
asymptote. The persistence terms of the personality-dynamics design note (Depressivity and
Anxiousness lengthening mood and emotion recovery) were not implemented: the literature for anger
under provocation points to trait anger and rumination, which already act on irritation's leak, and
gives contested evidence on duration; the design note's terms rest on neuroticism and mood inertia.
Measured (scripted, 50th insult, before → after): neutral 0.587 → 0.498, hostile-labile 0.617 →
0.538, bold-calm 0.528 → 0.419, anxious-cautious 0.707 → 0.680; an "irritable" profile that reacts
to one insult exactly as neutral does (Hostility 70, Depressivity 20) now feels its higher irritation
(10th insult +0.016 against +0.009, at least half of `p·ΔE` from the tenth insult on).

## 3. Mood

Mood is a point in pleasure–arousal–dominance space (Mehrabian 1996). Emotions project to PAD through the ALMA table (Gebhard 2005).

- **Decay.** Mood decays exponentially toward the agent's baseline in wall-clock time, before new signals are applied.
- **Signals.** An appraised emotion moves mood once (`DirectShift`), by the intensity-weighted centre of its emotions' PAD projections (`EmotionCentre`). A regulated emotion moves it back by the change regulation makes to that same centre (`RegulatedShift`), so regulation takes back at most what the appraisal added. (The earlier signal was the regulated emotion's whole PAD change; for one emotion among several that removed more than the appraisal had added, and a run of regulated insults moved pleasure up.)
- **Split responses.** On a ramp of the emotion mapper (§2.11) one response is split between the members of a partition: fear, anger and distress share an obstructive event's response, remorse and shame a self-blamed one's. Because each emotion is weighted by its own intensity and its projection is already scaled by it, two halves of one response pushed mood about half as far as the whole. Measured (the scripted betrayal, controllability swept 0.20–0.70, `MoodBridgeAcrossRampsTest`): the pleasure push went from −0.337 (fear whole) to −0.226 at controllability 0.48, outside the range of the partition's whole members (−0.342 to −0.274); for a self-blamed failure, whose two members have the same ALMA projection, the push fell from −0.173 to −0.088 at controllability 0.50 with no change of type at all. The bridge now pools the members of a partition present in one appraisal before taking the centre: one emotion whose intensity is the sum of theirs (at most 1) and whose PAD is the sum of their PADs (`EmotionCentre.pooled`, used by `EmotionCentre.signal` for the appraisal's `DirectShift` in `AppraisalTickParticipant` and `CognitionCore`, and by `EmotionCentre.of` for regulation's shift). A split response now lies between its whole members (betrayal −0.337 … −0.287 across the ramps; self-blame −0.173 throughout). A list with at most one member of each partition is unchanged to the bit, so only appraisals on a ramp move. The documented purpose of the intensity weighting was that the number of emotions does not change the signal's size (§2.2); a ramp split changed the number, so pooling restores that purpose. The partitions are read off the mapper; pooling them is a design choice.
- **One tick, one push.** The signals of a tick are summed and applied once, so a regulation that undoes part of an appraisal is netted against it before any bound applies.
- **Each event has a position of its own.** A push away from the settling point moves mood toward the event's own position, `room·(1 − exp(−δ / (0.5·room)))` beyond the settling point, where `δ` is the step the event takes from rest and `room` the distance to the edge of the axis (the PAD cube and the baseline's maximum displacement): about `2δ` for a mild event, approaching but never reaching the edge for a strong one. From rest an event moves mood by exactly `δ`; mood never passes the event's position, and mood already beyond it is left alone. A steady stream therefore settles at a point set by the strength of its events and the decay between them. A push toward the settling point is applied in full. (`MoodOrchestrator.push`, `EVENT_REACH = 0.5`.)
- **Standing biases.** A condition that persists moves the point mood settles toward for as long as it lasts. Each source (goal emotions, dissonance, anticipation, irritation, social suspicion) has one bias that is replaced, not added, each time it reports, and removed when the condition ends. Several biases share the room on each side of the baseline: pulls in one direction combine as `span·(1 − Π(1 − b_i/span))`, so one bias is applied as it is and several approach the edge together without reaching it.
- **One input per event.** When appraisal is live, the separate post-turn mood appraisal does not run.
- **History.** The factory's mood persister is handed a mood only when it has moved at least 0.02 (Euclidean, in PAD) from the last mood handed to it (`CognitionCore.MOOD_HISTORY_STEP`); exponential decay never lands exactly on the baseline, and the earlier rule wrote one memory a tick for ever after a single event.

Basis: published model for the PAD space and the ALMA projection. Treating persistent conditions as a shift of the settling point follows the reading of dissonance as an aversive state that lasts until resolved (Festinger 1957; Elliot & Devine 1994). ALMA (Gebhard 2005) also moves mood toward the centre of the active emotions; it additionally pushes mood further when mood is already beyond that centre, which this model deliberately does not do. The decay rate, `EVENT_REACH`, the exponential form, the composition rule for biases, the summing of one tick's signals and the 0.02 history step are design choices.

Measured (long-run audit, scripted appraisals, one mild positive exchange a minute for 300 minutes): mood settled at P +0.854, A 0.914, D −0.615 before, and settles at P +0.347, A 0.382, D −0.129 now; the anxious-cautious profile reached A 1.000 and D −1.000 before and peaks at A 0.539, D −0.509 now; the bold-calm profile reached P 1.000 before and 0.745 now. A single attack still moves a rested mood by P −0.304. The mood memories written over 600 minutes after one attack went from 302 to 21.

**Interaction quality.** An exchange is positive or negative by the sign of its valence; arousal says how strongly it was felt. A hostile exchange is unpleasant and arousing, and is negative. The valence is the exchange's appraised conduciveness when it was appraised on that tick (`CognitionCore.deriveQualitySignal`), otherwise the valence it moved mood by. Habituation weakens how strongly a repeated insult is felt, not whether it is an insult; reading the faded felt valence recorded 36 of 50 repeated insults as neutral in the long-run audit, and all 50 are now negative. Basis: the circumplex reading of affect (Russell 1980). The 0.05 neutral band is a design choice.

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

**Precision has a ceiling.** Precision rises by a fixed step each time a connection predicts well and the learning rate is divided by it. Without a ceiling 300 confirming episodes took it from 10 to 26.6 and the weight could no longer be unlearned. It is now capped at twice the highest configured starting precision (20 with the defaults). The ceiling is a design choice.

**Starting precision follows provenance.** A connection starts at precision 10 if its weight is marked `empirical`, 5 if `consensus` and 1 if `estimated`; the three values are design choices. The citation audit of 2026-11-29 found that each of the 16 connections marked `empirical` cited an effect size for a different relation, or none, so their weights are design choices. Those 16, and one `consensus` connection whose cited source does not support it (inhibition system → response modulation), are now marked `estimated`: 17 connections in all, starting at precision 1 instead of 10 (5 for the one that was `consensus`). No weight changed. These connections now learn faster at first, by up to ten times, until their precision rises. No connection in the topology is marked `empirical` now, so the highest starting precision any connection has is 5. The ceiling stays 20, because it is computed from the configured empirical value, which is still 10. In the calibration scenarios, 30 fear episodes under physical threat now bring the fear system to 0.70 instead of 0.66 (0.70 instead of 0.67 with social threat added); the other activations in those scenarios move by less than 0.02, and extinction still removes nearly all acquired fear.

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

Basis: published model. Bosse, Pontier & Treur (2010), a computational form of Gross's process model, gives effort proportional to the discrepancy from a desired level, and the 0.3 level (the 0.3 value was not checked against the paper in the 2026-11-29 citation audit). In that model the discrepancy is signed and the desired level is pursued from both sides; counting only the excess above it (regulation turns a felt emotion down; up-regulating a faint negative emotion is not modelled) is a design choice. The long-run audit found that with the absolute discrepancy effort rose as a repeated insult habituated (0.064 at intensity 0.39, 0.210 at 0.007) and every faint repetition was regulated and charged the pool; now effort is 0.186 at 0.56, 0.064 at 0.39 and zero once the emotion has faded to 0.3 or below (all 50 repetitions regulated before, 7 now).

### 5.2 Choosing a strategy

Strategies are Gross's (1998) five families plus social strategies. The choice is a cascade.

1. **Safety gate.** High fatigue or overwhelming intensity pins attentional deployment. Basis: published finding (Sheppes et al. 2011: people prefer distraction at high intensity).
2. **CAPS cascade.** The network settles on the situation and the social context, once per fresh appraisal (the settle is also the situational-personality evidence, §7). Once its strongest regulation output is at least 0.3 strong, the strategy is chosen among the regulation outputs with probability `exp(v/T) / Σ exp(v_j/T)`, `v` each output's strength (settled activation above the no-input activation, outputs below the attractor margin included) and `T = 0.05` (`RegulationChoice`, `RegulationCascadeConfig.DEFAULT_CHOICE_TEMPERATURE`). A strategy ahead by 0.10 is chosen e² ≈ 7.4 times as often as the one behind it. The draw is a hash of the agent, the tenant and the generation of the agent's stored CAPS state (which advances with every learning step), so runs replay exactly and no per-agent counter is needed.
3. **Predictor.** Disposition-derived capacities choose when one clearly dominates, unless the agent's own outcomes show its pick failing: when the strategy's last three uses for this emotion all had effectiveness below 0.4 (among the agent's last 20 outcomes for it), the prior does not pin it (`RegulationCapacityModulator.yieldsToFeedback`). One success restores it.
4. **Model.** Otherwise the language model chooses.

Why. Regulation teaches the strategy that was used toward the effectiveness it had (§4.4), so learning can only lower a strategy that was tried and failed; a strategy never tried is never learned about. The cascade took the leader whenever it was 0.10 ahead and otherwise the prior pinned attentional deployment for every fear, whatever its outcomes. The long-run audit's 300 threatening exchanges (cognitive change effectiveness 0.9, every other strategy 0.2) were all pinned, attentional deployment 270 times and situation selection 30, and cognitive change was never tried; its strength under threat was −0.076, below everything else, because anxiety inhibits reappraisal in the topology. Now the tried strategies fall toward 0.2 and out of use, the prior yields after three failures, the model's choices include cognitive change, its strength rises (to 0.546 by the end), and the cascade chooses it: cognitive change was 0 of the first 50 episodes and 50 of the last 50 (counts over the run: cognitive change 97, attentional deployment 64, situation selection 61, response modulation 43, situation modification 20, social strategies 15).

The CAPS cascade receives the appraisal's classification of the situation, the agent's reading of the other person's distress and its trajectory, its trust in them, and its own felt dominance. Every one of these is something the agent has observed or feels.

Basis: the cascade order is a design choice. The 0.3 threshold was set against the engine's own output (leader strength 0.29 to 0.87, lead 0.01 to 0.14 across reference dispositions and situations) and is a design choice; the coping loop still uses the 0.10 dominance margin. Choosing in proportion to learned value is softmax action selection (Sutton & Barto 1998, §2.3; published model); the temperature, the three-failure rule and the window of 20 are design choices. Regulatory flexibility includes noticing that a strategy is not working and changing it (Bonanno & Burton 2013; published model for the principle). Effectiveness is still reported by the model that chose the strategy.

### 5.3 Coping

When an emotion is strong enough to work on but not overwhelming (above 0.6, up to 0.75), the coping loop takes the episode: choose a strategy, apply it, re-appraise, repeat up to three times. Strategies that change the emotion route to regulation; problem-focused strategies change goals, drives and attention, and their re-interpretation becomes the felt state.

If coping finds nothing to act on, ordinary regulation applies.

Basis: published model. Lazarus & Folkman (1984): coping is a cycle of appraisal, action and re-appraisal. The strategy list follows Carver, Scheier & Weintraub (1989). The 0.6 to 0.75 window and the limit of three iterations are design choices.

**Coping teaches CAPS and shifts mood from the next tick (fix batch B1/B2, 2026-12-12).** A coping episode that ends
in a direct strategy teaches the CAPS network once per episode, at the strategy's output node, with effectiveness
(peak − after) / peak, the definition regulation already uses (no new constant). Its regulated mood shift is recorded
for the next mood tick (`MoodOrchestrator.recordForNextTick`), so the felt response registers on its own tick and
coping changes what follows. Basis: published finding (direction only): Folkman & Lazarus (1985, 1988), abstracts seen,
coping goes with emotion change between stages of an encounter; Gross (1998), abstract seen, response-focused
regulation acts once an emotion is under way. One tick per stage is a design choice. The deferred shift is sized to
the contribution it undoes: the share of the felt tick's push mood kept (the displacement bound damps a large push)
times the decay retained between the two ticks, exp(−Δt/τ) with the mood time constant (design choice implementing the
A1 contract: a regulated shift is opposite to the regulated emotion and no larger than its contribution,
`EmotionCentre.shiftWhenRegulated`). Without that sizing a coping shift could lift mood past the level it would have had without the
emotion (found in S12: P −0.61 → +0.006 and A below baseline one tick after a feared event). Ordinary regulation still
shifts mood on its own tick: no confirmed source settles that order.

### 5.4 Effects of regulation

A successful regulation records the outcome, replaces the felt-state wording, charges the shared resource pool, writes history, shifts mood by the change it makes to the appraisal's emotion centre (§3), and teaches the CAPS network.

**History is bounded.** Each outcome is a node in the knowledge graph; the 100 most recent per agent are kept and older ones erased through the store's erase operation (`EmotionRegulationMindMapAdapter.MAX_HISTORY_PER_AGENT`, design choice). Regulation reads its last 5 and the prior its last 20 for an emotion, so what is read is unchanged. The long-run audit counted one node per regulated exchange for ever; over 300 regulated exchanges the graph now holds 101 nodes (the history and the personality-state node). The history lives in the store, not in the agent snapshot, so snapshot and restore are unaffected.

Basis: published model for effort drawing on a limited resource (Hockey 1997, compensatory control). That regulation changes the emotion itself, and therefore mood, is Gross (1998).

---

**The effort pool recovers with the clock.** Effort spent on regulation and on intense search accumulates in one pool (motivated by Hockey's 1997 compensatory-control framework; the single shared pool is a design choice). The pool restores `recoveryRate` units per minute of clock time, default 0.5, so a fully spent pool of 10 is restored in twenty minutes. Recovery does not depend on how often the host ticks or on which code path a tick takes. The minute as the unit is a design choice. The long-run audit found the earlier per-call recovery never ran for some agents: fatigue of 0.44 was unchanged after 300 quiet minutes.

**How long a regulation lasts (finding 24, 2026-11-29).** A regulation strategy in use is a state of the emotion it
regulates, not a standing goal. It is current until the next appraised event (which it does not describe) or until its
emotion is no longer felt (the appraisal's own fading, ten-minute half-life, on the pipeline clock); no new duration.
A goal formed from a social or environmental strategy ends with it. The social goal is worded as plain description
("wanting comfort or advice from mara"), not with the regulation narrative (already the appraisal section's felt-state
wording) or the strategy's enum name. Remaining: the environmental goal's text is the model-supplied
`environmentalDirective`, which the regulation prompt does not ask to be descriptive.

**Coping re-appraisal that states nothing (2026-11-29).** A re-appraisal with no checks (failed or empty reply) leaves
the coping state as it was: absent is not zero. One that states its checks and maps to no emotion does end the emotion.

### 5.5 Who regulates: personality and regulation (finding 22)

The long-run audit's finding 22: under the repeated (re-based) insult the hostile-labile agent's highest arousal was 0.171 against neutral's 0.215, although it felt the insult more (0.567 against 0.480). The candidates were a regulation ceiling (a fixed onset reached sooner by a reactive agent) and a regulation effectiveness that ignores personality. The trace (`Findings2223TraceTest`, `-Dtrace=true`) rules both out as the cause:

- **Regulation does not order the profiles.** With regulation and coping off the order is the same (0.181 against 0.225). Regulation takes about 0.010 of arousal from each. In the scripted runs its effectiveness is the scripted model's 0.5 for every strategy; the hostile agent's "cognitive change" is the scripted model's free choice after the CAPS cascade stayed below its 0.3 threshold (strongest output 0.26; neutral's 0.39 pinned attentional deployment), so the label changes no number.
- **The profiles rest at different arousal.** Hostile-labile rests at A 0.040, P +0.10, neutral at A 0.100, P 0.0 (from the disposition axes). The assertion compared levels. As a change from its own resting level hostile-labile rises more (0.131 against 0.115).
- **Hostile-labile habituates faster** (rate 0.34 from the bold axis and Impulsivity, against 0.20), so its response falls faster (8th insult 0.16 against 0.23).
- **The old pass was an artefact.** On the vectors before the re-basing, only the hostile reproach (0.650) crossed the coping window (0.6); the scripted coping reply lists no remaining emotions, which the outcome handler reads as the reproach gone; removing a low-arousal emotion (ALMA reproach arousal −0.1) from the mood centre left anger: arousal 0.351 without regulation, 0.550 with it.
- **The scripted scenario hands every profile one vector.** A real model given the profile changes the appraisal itself: the hostile-labile insult has controllability +0.22 and urgency +0.31 and is anger in 4 of 5 trials, fear in 5 of 5 with the personality text removed (`2026-11-29-where-personality-and-relationship-act.md`, Q1). The scripted S07 cannot show that.

Literature on whether personality should change regulation (searched 2026-11-29): habitual reappraisal is lower in high neuroticism (Gross & John 2003, confirmed in the citation audit); high neuroticism goes with less repair of negative mood (Ng & Diener 2009, *J. Individual Differences* 30(2), abstract-level); high trait anger goes with less effortful control of hostile thoughts (Wilkowski & Robinson 2008, *PSPR* 12(1), 3–21, abstract). For instructed reappraisal success in the laboratory one study (n = 76) found no relation to neuroticism (r ≈ −0.05); no study was found showing lower success. So the evidence concerns how much and how willingly people regulate, not how well a strategy works once used. The willingness term α stays the same for every agent (the code's earlier note "high neuroticism → higher α" had no source and is removed); a personality term in α is supported for its direction but was not added, because the trace does not implicate regulation. Diagnosis: (c) the property compared levels across different resting points, and (d) the scripted scenario does not carry the appraisal bias through which hostility acts. The restated properties are in `S07PersonalityContrastTest` (felt intensity and arousal rise from rest; with interaction dynamics wired, the 50th insult felt more and arousal rising further for hostile-labile).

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

**What engages a mode.** The detector combines exogenous evidence (the situation's CAPS inputs, and how far the agent's own network has moved its mediating units from rest: the fear and inhibition systems and threat sensitivity for stress), endogenous evidence (the appraisal's checks, mood) and, for social modes, trust. The mediating evidence is the network's response to this situation as regulation settles it on a fresh appraisal (`EmotionRegulationTickParticipant.settledSituation`), with the same state's no-input response as the rest reference; it is not settled a second time. The long-run audit found that no caller supplied it, so 40% of the stress mode's exogenous weight was always zero and an armed attack scored 0.415 against the 0.50 needed. With it the attack scores exogenous 0.503, total 0.674, and stress engages; it releases below 0.42 after 57 minutes (fade time constant two hours), and the anxiousness displacement it caused (peak 0.080) returns on the six-hour return constant. A mild insult does not engage it (stress 0 over 50 repetitions). Across the four reference profiles the attack engages stress at 0.59 to 0.81. The yaml weights and thresholds are unchanged design choices.

---

## 8. Theory of mind

Two sources feed an agent's reading of another's emotional state.

- **Observation.** When the host reports that an agent saw another act (`observeCharacterState`), a Bayesian network updates on the behaviour and the threat the other is under. This reading rests on evidence about that person.
- **Impression.** With no observation, the tick infers a reading for the interaction partner from the agent's own appraisal of the exchange. It is made once per exchange and never overwrites an observed reading.

Basis: published model for inferring mental states by Bayesian inversion of observed behaviour (Baker, Saxe & Tenenbaum 2009). The impression path is egocentric inference (Epley et al. 2004), labelled as such in the code. Personality modulation of the evidence (suspiciousness shifting ambiguous behaviour toward threat) follows Combs et al. (2007).

**Only approach is evidence of approach.** On the impression path the agent's own action tendencies stand in for behaviour. Antagonism and dominance were counted with approach, and approach is the network's evidence that the other is in a positive state, so an insulter was read as positive (0.452) on every one of 50 insults. They are the agent's readiness under a negative appraisal and distinct tendencies from approach (Frijda 1986), and now count as neutral evidence; the insulter is read as neutral. The bucketing is a design choice.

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

The pipeline builder now constructs the hygiene orchestrator for experience memories when the `memoryHygiene` flag is on; §9.6 says what it retires and when.

### 9.2 Confidence decay in the knowledge graph

A node's confidence decays from the latest of its decay reference, last observation, last retrieval and last progress.

    half-life = base × originFactor × (1 + ln(1 + storageStrength))

Re-observing a node resets the clock; repeated use slows later decay; stated facts outlast inferences and speculation.

Basis: published model for the two strengths (Bjork & Bjork 1992: retrieval strength decays, storage strength grows with use and slows the decay). Ebbinghaus (1885) for the exponential form. The origin factors and the logarithmic scaling are design choices.

### 9.3 Graduation of experience into belief

An experience becomes knowledge (a node in the knowledge graph) when it is corroborated by other memories from the same agent about the same proposition. The memory does not corroborate itself, and other agents' memories do not count. A memory waiting for corroboration is held in a pending set and re-checked when new evidence about its subject arrives.

**One node per proposition.** A node's identity is (agent, what it is about, cognitive kind, valence sign, proposition). "What it is about" is the observed subject, else the action's goal, else the outcome's capability and result. The valence sign is taken from signals already resolved on the memory: its PAD pleasure, else an explicit outcome status (success, failure), else the pleasure of its recorded emotion type in the ALMA PAD table; a memory with none of these is "neutral". Valence is part of identity so that "helped me" and "insulted me" about one person stay two nodes; dissonance and belief revision need the tension. "Same proposition" is decided by the same test that decides that two memories corroborate each other (`TextSimilarityCorroborator`: embedding cosine at the configured embedding threshold, keyword Jaccard at the configured keyword threshold when no embedding model is available). No new threshold is introduced. With text similarity off (the default) agent, subject, kind and valence sign alone are the identity. Formative memories, and memories with nothing to say what they are about, remain one node each.

**Graduation.** The corroborated cluster (the memory and the other not-yet-consolidated memories with the same identity, from the current window and the pending set) graduates as one node whose observation count is the number of memories in it. Below the corroboration gate (default 2) the score is zero. At or above it:

    score = (1 − (1 − c) × 0.75ⁿ) × (0.5 + 0.5 × capacity)

where `c` is the memory's confidence (0.5 when absent), `n` the number of corroborations in the cluster, and `capacity` the agent's relational complexity. Formative memories, and memories with no entity that could be corroborated, are exempt from the gate. The same evidence is counted once: previously each memory of a cluster became its own node and counted the others as corroboration, so the graph became a copy of the episode store.

**Strengthening.** A graduating memory that matches an existing node strengthens it instead of creating another: `NodeActivity.observed` (observation count, last observed), the node's confidence recomputed as the same noisy-OR over its observation count from the origin's default value, `1 − (1 − c₀) × 0.75^(count − 1)`, the graduation score recomputed with `count − 1` corroborations, and the memory id appended to a bounded list of recent sources. The count, not the list, records how much evidence the node holds. Because the count feeds storage strength (§9.2), knowledge held on more evidence also fades more slowly.

**Learning stays per episode.** Behavioural synthesis runs one CAPS learning trial per observation of a node it has not yet learned from (`caps-processed-count` against `observationCount`), each with that observation's emotion type, intensity and valence where the node kept them, otherwise the node's own values. A node marked `caps-processed=true` before counts were kept is treated as having learned from what it held.

Constants:

| Constant | Value | Label |
|---|---|---|
| corroboration gate | 2 | design choice |
| doubt retained per corroboration | 0.75 | design choice |
| capacity term `0.5 + 0.5 × capacity` | — | design choice |
| `ExperienceConsolidationPhase.MAX_RECENT_SOURCES` | 10 | design choice |
| `ExperienceConsolidationPhase.MAX_PENDING_OBSERVATIONS` (observations kept for CAPS learning) | 20 | design choice |
| identity rule (anchor, kind, valence sign, proposition) | — | design choice |

Basis: the combination of independent pieces of evidence is noisy-OR (Pearl 1988). That episodes are consolidated into slower-learned regularities is the general principle of complementary learning systems (McClelland, McNaughton & O'Reilly 1995); every specific rule and number here is a design choice.

### 9.3a Storage by kind

Three kinds of thing are stored, each bounded by what it is for.

- **State** (what is currently true: a user profile, a mental model of someone, a strategy profile, a narrative state). Identity: who or what it is about. One current record per identity; storing a new one supersedes the previous through the CBR store's lifecycle API, so retrieval returns only the current one and the audit trail is kept (`StateRecords`). The `KEEP_SUPERSEDED_VERSIONS` = 3 most recent superseded versions per identity are kept; older ones are erased record by record. Label: design choice.
- **Knowledge** (a graduated node). Identity: what it says, about whom (§9.3). One node per proposition; further evidence strengthens it.
- **Evidence** (something that happened: an episode memory, engagement evidence for one conversation, a disposition transition). Identity: the occurrence. Kept for as long as something reads it. Engagement evidence is retired past the horizon its only reader uses, three of the agent's derived CBR decay half-lives (§9.5); with no derived defaults there is no horizon and nothing is retired. Disposition transition audit records have no reader in this repository; the newest `DispositionEvolutionPhase.KEEP_TRANSITIONS` = 20 per agent are kept. Label: design choice. Episode memories in the experience store are retired by memory hygiene once no reader can still read them (§9.6).

### 9.4 Reflection and temporal focus

- The agent's stored reflections are retrieved by salience each tick, up to five. Basis: published model (Park et al. 2023, generative agents, where reflections are retrieved with observations).
- Temporal focus ranks what is coming up and what changed in the last week, up to seven items, using the agent's derived subgraph weights. Basis: design choice; the cap follows the working-memory span (Miller 1956).

### 9.5 Strategy learning

Reflection on what worked uses the agent's own evidence, newest first, within three of its derived decay half-lives.

Basis: design choice. The half-life is personality-derived; the cut at three half-lives is where weight falls under an eighth.

### 9.5a Superseding a memory

`CaseMemoryStore` (memory-api) has supersession with the shape of the CBR store's lifecycle API: `supersede(memoryId, supersedingMemoryId, reason, tenantId)`, `reinstate(memoryId, tenantId)`, `getSupersessionStatus(memoryId, tenantId)` (`MemorySupersessionStatus`, the counterpart of the CBR `SupersessionStatus`) and `findSupersededMemories(domain, tenantId)`, gated by `MemoryCapability.SUPERSESSION`. The defaults throw `MemoryCapabilityException`, so stores outside this repository keep compiling.

- **What it keeps.** A superseded memory keeps its id, text, attributes, affect and created time. `reinstate` restores it unchanged.
- **Who sees it.** Default `query` and `scan` leave it out; `MemoryQuery.withIncludeSuperseded(true)` and `MemoryScanRequest.withIncludeSuperseded(true)` return it, under the same principal visibility rule as any memory.
- **Erasure.** Every erase operation removes superseded memories, so privacy erasure reaches them.
- **Tenancy.** The operations check the tenant like every other write; a memory of one tenant cannot be superseded through another.
- **Time.** The in-memory store stamps supersession from its own clock. SQLite, JPA (Quarkus) and Spring JPA stamp it from the JVM clock (`Instant.now()`), as they stamp `createdAt`; none uses the database clock.
- **Backends.** In-memory, SQLite (migration V4), JPA (shared migration V4 in memory-jpa-common) and Spring JPA declare the capability. The Mem0 and Graphiti adapters do not: their REST clients have no operation that marks a memory inactive without deleting it (Mem0: create, list, search, get, delete; Graphiti: messages, search, episodes, delete), and filtering superseded memories on the client would be a fake.
- **Events.** `SupersessionNotificationCaseMemoryStore` (memory, `@Decorator @Priority(44)`, beside `ErasureNotificationCaseMemoryStore`) fires `MemorySuperseded` / `MemoryReinstated`, as the CBR store's notification decorator does.

Basis: design choice. It is the CBR store's supersession (§9.3a) applied to the case memory store, and it implements forgetting as loss of access with storage intact (Bjork & Bjork 1992), as §9.1 already describes for forgotten memories.

### 9.6 Retiring experience memories

Experience memories are evidence, and evidence is kept as long as anything can still read it. `MemoryHygieneOrchestratorImpl` (constructed by `CognitivePipelineBuilder.experienceHygiene` when the `memoryHygiene` flag is on, ticked by the core on every tick, on the pipeline clock, one agent at a time with a lock per agent) retires one of an agent's experiences only when all of these hold:

1. it is older than the longest window of the registered readers (`ExperienceRetention.horizon`);
2. it is not among the agent's newest N, for the largest N any reader reads (`keepNewest`);
3. no reader still needs it: experience consolidation has read it (its id is at or before the phase's cursor), it is not pending corroboration, and it is not corroborating evidence (same agent and subject) for a pending one; the same for every other cursor reader the host runs;
4. it is not formative and not a goal-surfacing event (the surfacing aggregation reads those in full);
5. its retention score (§9.1, with a recency half-life of 12 hours and its arousal as importance) is below the retention threshold (0.1).

Rule 5 orders eligible memories and never makes an ineligible one eligible. With these defaults an unimportant consolidated episode lasts about 40 hours; an episode at arousal 0.95 about seven times longer.

Retiring supersedes the memory in the case memory store (`CaseMemoryStore.supersede`, reason `MemoryHygieneOrchestratorImpl.RETIREMENT_REASON`) when the store declares `MemoryCapability.SUPERSESSION`. A superseded memory keeps its id, text, attributes, affect and created time; default `query` and `scan` (and so text and semantic search) leave it out; `getSupersessionStatus` is the audit trail (when, why); `reinstate` restores it unchanged under the same id, so its recency is not restarted. Erasure reaches superseded memories. A store without the capability gets the earlier path as a fallback: the memory is copied into the `experience-retired` domain with `retired-from-id`, `retired-at`, `retired-reason` and `original-created-at`, erased from the experience domain, and reinstated under a new id with `reinstated-from-id`. Readers of the experience domain see the same memories on either path (`ExperienceRetirementTest.bothPathsGiveReadersTheSameView`: scan, newest-first scan, query and text search). Nothing in the pipeline reads superseded experiences or the `experience-retired` domain.

The readers of experience memories, and what protects a memory from each:

| Reader | Module | Reads | Window used by hygiene | Registered by |
|---|---|---|---|---|
| `ExperienceConsolidationPhase` (graduation, corroboration, pending set) | mindmap-intelligence | cursor over all; newest 100 per (agent, subject) as evidence for pending ones | needs: beyond cursor, pending, evidence for a pending one | builder (with a MindMap store; without one nothing is retired) |
| `SubThoughtConsolidationPhase` | mindmap-intelligence | cursor over all | needs: beyond cursor | factory, when the phase is a bean |
| `GoalRecognitionPhase` | mindmap-intelligence | cursor over all | needs: beyond cursor | factory, when the phase is a bean |
| `RecurringThoughtPhase` / `RecurringThoughtScorer` | mindmap-intelligence | agent's newest 200; per topic newest 200 within the recurrence window (7 days by default, derived per agent) | newest 200 and the agent's recurrence window | factory, when the phase is a bean |
| `EdgeInferencePhase` | mindmap-intelligence | tenant's newest 500 (off by default) | newest 500 per agent (at least as many) | factory, when the phase is a bean |
| `SurfacingAggregationPhase` | mindmap-intelligence | every goal-surfacing / goal-progress event, no bound | never retired (rule 4) | always |
| `GoalProposalOrchestrator` | cognition | agent's newest 10 | newest 10 | builder |
| `UserModelOrchestrator`, `MentalModelOrchestrator`, `StrategyLearningOrchestrator` (synthesis context), `NarrativeContentSummariser` | cognition | agent's newest 5 | newest 5 | builder |
| `GutFeelingParticipant` layer 1 | cognition | top 3 by similarity over what is kept | none (searches the kept set) | — |
| `GutFeelingParticipant` layer 2 | cognition | affect domain, not experience | — | — |
| `DomainActivationParticipant` / `DomainActivation` / `EventTriggeredAnalyzer` | cognition, cognitive-index | last 7 days | 7 days | builder, when domain activation is wired and on |
| `StrategyLearningOrchestrator` reflection | cognition | engagement evidence in the CBR store, not experience | — | — |
| `ReflectionOrchestratorCore` | memory-core | since a caller-chosen instant (24 hours in `MemoryHygieneScheduler`) | host registers a window reader if it reflects over a fixed span | host |
| `CognitiveProfile` | cognitive-index | per entity, newest `memoryLimit` per domain | none registered | — |
| `TemporalIndex` | cognitive-index | per entity, since a caller-chosen instant | none registered | — |
| `MemoryCapability` (cognitive runtime) | cognitive-runtime | agent's newest 10 | newest 10 is kept by the builder's goal-proposal reader only when goals are wired | — |

Readers that take the best matches over what is kept (gut feeling layer 1, cognitive profile, temporal index) are not given a window: with hygiene on they see the kept set, so which old episodes they can still find changes. That is the behavioural change hosts take on with the flag.

Constants: `ExperienceRetention.DEFAULT_HALF_LIFE` 12 hours (design choice), `DEFAULT_MAX_PER_PASS` 1000 (design choice), the retention threshold 0.1 and the importance protection 0.9 (§9.1).

Basis: design choice for the eligibility rules and the half-life. That availability falls with recency and use is Anderson & Schooler (1991), and that arousal slows forgetting is McGaugh (2004), as in §9.1.

**Default.** On whenever the `memoryHygiene` flag is on (it is in `CognitionConfig.all()`) and the host gives the builder a memory store (the factory does). A store that grows without bound is a defect; retiring changes what similarity readers can find among old episodes, which the rules above limit to episodes already consolidated and outside every window. Hosts that want the old behaviour turn the flag off or pass their own `MemoryHygieneOrchestrator`.

The CBR part of the orchestrator (retention eviction and consolidation of CBR records of configured case types) is not wired by the builder: it has no reader-window rule, and state records and evidence in the CBR store are bounded by §9.3a.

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

### 10.3 Affiliation

The affiliation drive is how far the need to belong is unmet, averaged over the agent's tracked relationships. For each relationship

    unmet    = 1 − (1 − absence)(1 − strain)
    absence  = 1 − exp(−(Δt / stale)²)
    strain   = 0.5 × negative share × exp(−Δt / 30 min)

with Δt the time since the last exchange and `stale` the configured staleness (a day by default). Absence is nil just after contact, barely there an hour later, 0.63 after a day and approaches 1 with diminishing increments. Strain rises with the share of hostile exchanges (each further one adding less), falls as pleasant ones are added, and eases once the hostility stops. One person's hostility leaves at most half the need unmet. The drive orchestrator then adds mood, disposition and appraisal modulation as for every drive.

Basis: published model for the principle: the need to belong is met by frequent, pleasant contact and frustrated by its absence or by aversive contact (Baumeister & Leary 1995). The functional forms, the 0.5 ceiling and the 30 minutes (the easing time of irritation, `InteractionDynamicsConfig`) are design choices. The earlier rule counted a relationship as neglected when its familiarity was below a threshold; familiarity is low both for a new friendship and for a hostile acquaintance, so with one partner the drive was 0 or 1. The long-run audit found it at 1.0 for 299 of 300 mildly hostile exchanges and still 1.0 after 300 quiet minutes, and at 1.0 for the first nine exchanges of a friendship going well. Under the same mildly hostile stream the modulated drive now peaks at 0.74 and is 0.31 300 minutes after it; it is never at 1.0. A friendship going well reads 0.64 to 0.65, all of it mood and disposition modulation (raw unmet need near zero). The configured familiarity threshold is no longer read.

### 10.4 Trust

Trust in a specific other is one value per (agent, other) in [0, 1], held by the user model (`RelationalTrust`), saved with the agent (`UserModelSnapshot.Subject.trust`) and persisted with the profile (`UserProfileSchema`). It changes only on an exchange the agent observed, at the pipeline clock's time; with no exchange it does not move (no drift toward a neutral prior). An exchange's size is its appraised conduciveness (`|conduciveness|`), or 0.5 when the signal carries only good / bad / neutral.

    good:  trust += 0.16 × trustFormationRate × size × (1 − wariness) × (1 − trust)
    bad:   trust −= 0.5 × conflict × size × trust
           wariness += (1 − wariness) × size × trust before
    good:  wariness ×= (1 − 0.3 × size)

`trustFormationRate` and `conflict` (REPAIR 0.6, INFORMATION 0.9, NEUTRAL 1.0, DISENGAGE 1.4, the multipliers the familiarity overload and the relational-schema phase already used) come from the agent's derived social-cognition defaults; no new personality constants. A bad exchange from someone trusted above the neutral prior (0.5) is a betrayal: the trust held before it is kept until trust is back at that level, and the prompt says the character has not recovered.

- **Asymmetry.** A bad exchange moves trust more than a good one of the same size. Basis: published finding for the direction (Slovic 1993, the asymmetry principle: trust is easier to destroy than to create); the gains 0.16 and 0.5 are design choices. Because a loss is a share of what is held and a gain a share of what is missing, close to zero trust (below 0.14 at a trust formation rate of 0.5, 0.18 at 0.7) a good exchange adds more than a bad one takes: there is little left to lose.
- **Betrayal costs more from higher trust.** The loss is proportional to trust held. Design choice.
- **Repair is slower than formation.** Wariness discounts every later gain and heals with good exchanges, so one act does not undo a betrayal. Design choice; no repo-cited source gives a repair rate.
- **One value, not three bases.** Mayer, Davis & Schoorman (1995) separate ability, benevolence and integrity; the exchanges the pipeline observes carry one appraised valence and nothing about which basis an act bears on, so one value is what the evidence supports. Published model for the three bases only; using one value is a design choice.

**Relationship stage.** The stage tiers (stranger 0, acquaintance 0.2, familiar 0.4, friend 0.6, confidant 0.8) are read against closeness = min(familiarity, trust): a relationship is no closer than trust allows. Familiarity is how warmly the agent holds the other (§10.5), folded in on the user-model tick; trust moves at the exchange and the stage with it. Design choice. In S10 (one exchange every two minutes) 'friend' is reached at the 16th friendly exchange as before (familiarity holds it back while trust is already 0.85), trust falls 0.890 → 0.512 at the betrayal, the stage is 'familiar' on the betrayal exchange and 'acquaintance' two exchanges later, and trust ends the cold run at 0.029. Since familiarity no longer grows with hostile exchanges (§10.5) 'friend' is not regained within the 23 repair exchanges: at the end of repair trust is 0.696, below its pre-betrayal 0.890, and familiarity 0.577 (was 0.681), so the stage is 'familiar'. (Scripted vectors before the re-basing. On the re-based vectors, longitudinal audit, "Since this audit: scripted vectors re-based on recorded replies": friend at the 16th exchange, trust 0.876 → 0.569 at the milder betrayal, 'familiar' two exchanges later, 0.117 at the end of the cold run, 0.768 at the end of repair with familiarity 0.577, stage 'familiar'.) Before that change 'friend' returned 19 exchanges after the apology (9 before trust was its own variable). At the scripted rates it would return about 27 exchanges after the apology (were the repair run longer).

**One source.** `UserModelOrchestrator.trust` is the value. After each user-model tick the core writes it, on the [-1, 1] scale (`2 × trust − 1`), into the observer's relational schema (`RelationalSchemaWriter`, marked `rel.trust-source=user-model`), which the appraisal, regulation, situational personality, interaction dynamics and the observation builder read; the relational-schema and relationship-stage consolidation phases leave a user-model trust alone and read stage against it. Social inference (`SocialBeliefs.trust`) is a different quantity: how far the agent believes, from the roles evidence, that the other is on its side in a hidden-role group. Regulation uses it where it exists and the relational trust otherwise (it took the larger of the two before). The two are not merged.

**History acts on one act once.** When the appraisal reads the relationship, the model's lower appraisal of a good act from someone distrusted already carries the history, and `RelationalTrust` takes the exchange size from that appraised conduciveness. Discounting the gain by wariness as well applies one cause (the betrayal) to one act twice: measured on one recorded post-betrayal state, the model's reading cut the repair act's size ×0.56 and wariness cut the gain ×0.525 more, a compound ×0.29 against the single discount intended (report `2026-11-29-where-personality-and-relationship-act.md`, Q2). The trust update now takes an explicit input, `relationshipAppraised` (`RelationalTrust.after(..., relationshipAppraised)`, carried by `InteractionSignal.relationshipAppraised()`): when true, a good exchange's gain is `0.16 × trustFormationRate × size × (1 − trust)` with no wariness factor; wariness still heals, the betrayal is still remembered (`betrayedFrom`, "trusted more before…") and the loss side is unchanged. It is true only when the appraisal strategy declares that it read the relationship for that exchange (`AppraisalStrategy.readsRelationship(context)`: `LlmAppraisalStrategy` built with `relationshipAware = true` and a relationship present in the prompt; the default CDI bean is built with `true` since the follow-up wording run, see below). Undeclared (scripted vectors, `NoOpAppraisalStrategy`, the one-argument `LlmAppraisalStrategy` constructor) is the previous update, so repair stays slower than formation there; the scripted S10 trust and wariness are unchanged at every row. Basis: that a prior evaluation of a person biases how a new act from them is read is a published finding, direction only (Bradbury & Fincham 1990; Rempel, Ross & Holmes 2001); that it acts on one path is a design choice.

**First wording: not supported** (one small model, 5 runs of one repair arc). With the first graded description (trust on [0, 1] with band wording, "You trusted sam more before they let you down, and that trust has not come back.", and how well known and how warmly held) the model appraised the first repair act at conduciveness 0.45–0.60 (mean 0.53): the level of no relationship block (+0.54 in Q2), not the predicted 0.33–0.39. The per-exchange trust gain was 0.036–0.047, faster than the original build. That met the Q2 report's falsifier for the single path, so the default bean was switched to `false` (wariness on).

**Which wording carries the history** (follow-up run; report `2026-11-29-where-personality-and-relationship-act.md`, "Follow-up: which wording carries relationship history"; one small model, `claude -p --model haiku`; first tick, NEUTRAL, the Q2 acts, 5 trials per cell for the repair gesture and the neutral remark, 3 or 5 for the ambiguous remark and the slight; one fixed post-betrayal state, trust 0.27, wariness 0.57). Under the current system prompt the effect exists: the repair gesture is appraised at +0.62 with no block, +0.32 with Q2's threat block and +0.34 with Q2's graded block, but +0.53 with the first implemented block. Each single difference between the implemented and Q2's graded block moved the repair act by −0.09 to −0.16 (signed trust −0.16, the betrayal named −0.16, no warmth line −0.14, trust in words only −0.12; system-prompt paragraph, its last sentence, block position and in-arc context −0.08 to −0.10), none passing the criterion stated after the controls and before the factor cells (a shift of at least half the threat block's 0.30 and no overlap with the no-block range at n = 5). Combined, signed trust + the betrayal named + no warmth line gave +0.34 (range 0.30–0.40, n = 5; no block 0.50–0.70): it passes. The same block with the warmth line kept gave +0.52: "You know sam a little and feel some warmth toward them" lifts the act back almost to the no-block level, so liking counteracts low trust in this model's reading.

**Graded relationship in the appraisal prompt (shipped).** The appraisal is told the relationship in graded terms, not by the relational schema's role word, in that measured wording: trust on the signed scale the relational schema holds (`2 × trust − 1`, two decimals) followed by the user-model band wording read from trust on [0, 1]; an unrecovered betrayal named as what happened ("You trusted sam until they betrayed you, and that trust has not come back."; held as `betrayedFrom`, no time of the betrayal is held, so no "recently"); intimacy, utility and the schema's description. How well the other is known and how warmly held (§10.5) is not shown to the appraisal; it is shown to the actor by the user-model section. No new thresholds. The role word ("threat" from signed trust ≤ −0.3 until ≥ 0.5) was sticky, added −0.07 to −0.09 of conduciveness beyond the numbers on good and neutral acts, and doubled the between-trial noise (Q2). `resolveRole` and its hysteresis stay for the role's other readers: `RelationalSchemaWriter` and `RelationalSchemaEvolutionPhase` (which maintain it); `EmotionRegulationTickParticipant` (shame context: the regulation sub-model prompt names the role in "Relationally charged shame: The subject (role, intimacy=…)" when intimacy ≥ 0.5 — not changed: it names before whom the shame is felt, not how far they are trusted); `CognitionObservationBuilder` (drive targeting and role-keyed drive descriptions, not printed as a word); and, in `mindmap-intelligence`, `DriveDescriptionGenerationPhase` (role-keyed drive descriptions generated at consolidation; another module, not changed). The system prompt's relationship paragraph was left as measured; it still says the relationship describes "how well they know them and how close they feel", which the block no longer shows (open). Basis: design choice; the direction from the sources above.

**The default switched back to relationship-aware.** Criterion stated before the repair arcs: over 3 repair acts × 5 runs with the shipped wording and the flag on, the mean trust gain per exchange must be below formation (0.029, the build gain at the real model's friendly conduciveness 0.59) and at least 0.75 × the scripted wariness path (0.0226, the scripted repair 0.55 with wariness from the same state). Measured: flag on 0.0278 per exchange (0.0153–0.0324, n = 15; conduciveness 0.20–0.45, mean 0.37); flag off 0.0144 (0.0070–0.0175, n = 15; history applied twice). Met, narrowly: the mean is 0.0012 below formation, about one standard error, and the third repair act (0.0291) is not below it. The default CDI bean is therefore built with `true`. Caveats: the arc declares the strategy relationship-aware from the start, so the scripted apology's gain was also undiscounted (trust at the first repair 0.295 against 0.27); the arcs were recorded before the mood-bridge change (§3), which lowers the pre-repair mood in that arc (P −0.02 against +0.06), so they do not replay under the current code; one model.

**Open: is a binary flag the right design?** Current state: the default is relationship-aware (wariness dropped on a
good exchange the appraisal sized while reading the relationship); it passed its criterion by about one standard error
at n = 15 (repair gain per exchange 0.0278 against formation 0.029). The intended single discount is about 0.0226; the
two settings bracket it (on 0.0278, off 0.0144), so the appraisal carries part of the history, not all or none.
Derivation: let `f` be the share of the discount the appraisal already applied, `f = (size without relationship −
size with) / (intended discount)`. The principled design would have wariness supply only `1 − f`. The pipeline cannot
observe the counterfactual no-relationship appraisal per exchange, so `f` is not estimable online; a per-exchange
estimate would be a fudge. A fixed complement (`(1 − f̄)·wariness`, `f̄` measured offline from recorded repair arcs and
stated as a design constant) is honest only if `f̄` is stable across acts and trust levels; otherwise the binary flag
is the defensible choice. Experiment for a later session (no calls made 2026-11-29): repair arcs re-sampled to n ≥ 30
per setting (on/off) with the shipped wording; pre-stated criterion: "on" stays only if its mean gain is below
formation by more than one standard error; then estimate `f̄` per repair act from the same recordings against the
no-relationship appraisal, and test the fixed complement only if `f̄` varies by less than its own standard error
across acts.

**Prompt.** The user-model section states how far the character trusts the other ("You trust sam deeply.", "You are wary of sam.") and, after a betrayal, "You trusted sam more before they let you down, and that trust has not come back." The wording bands use the stage cut points (design choice).


### 10.5 Acquaintance, familiarity and trust

Three values about one other person, each its own quantity (`UserProfile`):

- **Acquaintance** — how well the agent knows the other: how much of them it has seen. `acquaintance = 1 − 1 / (1 + 0.1 × exchanges)`, the volume term familiarity always had (half known after 10 exchanges). It grows with every exchange whatever its tone — a persistent tormentor is known well — and does not fade with absence. Derived from `totalInteractions`; not stored, so no snapshot or persistence format changed. Design choice (the rate 0.1, and no fading at the time scales modelled).
- **Familiarity** — how warmly the agent holds the other (closeness, liking): the value the stage tiers are read against. Each exchange carries a warmth: good `½ + w⁺/2`, neutral `½`, bad `−w⁻/2`; familiarity is the clamped mean warmth times acquaintance, times the existing absence decay. Written on the affect term as coded: `tone = clamp01((affect + exposure) / 2)`, `affect = (P × w⁺ − N × w⁻) / n`, `exposure = (P + U) / n`, with `w⁺ = min(1, 1.0 × (0.5 + trustFormationRate))`, `w⁻ = min(1, 0.5 × (1.5 − trustFormationRate) × conflict)` (1 and 0.5 for the neutral disposition, so good 1, neutral ½, bad −¼). Never above acquaintance.
- **Trust** — how far the agent trusts the other (§10.4).

**Root cause of finding 9.** The coded familiarity was `clamp01((affect + 1) / 2) × volume`: every exchange, an insult included, earned the full mere-exposure half, so with the bad-exchange weight 0.5 an insult still carried `½ − 0.25 = +¼` of warmth. Someone who did nothing but insult the agent became steadily more familiar (S05: 0.071 after 5 insults, 0.208 after 50, 0.339 after the 50 neutral remarks that followed). The fix: an unpleasant exchange earns no exposure credit (`exposure` counts only good and neutral exchanges). A run with no bad exchange computes exactly what it did before.

Basis, for the direction only:
- Neutral exposure raises liking (mere exposure: Zajonc 1968). Published finding.
- Exposure in a negative context does not produce the increase (Perlman & Oskamp 1971): no exposure credit for a bad exchange. Published finding.
- Repeated exposure to a punisher decreases attraction (Swap 1977): a bad exchange's tone lowers familiarity. Published finding.
- Every formula and number — the warmth values, the halving, the cap of each weight at 1, the rate 0.1, no recency weighting — is a design choice.

**One path.** The user model and the relationship-stage consolidation phase use the same formula, with the agent's derived trust formation rate and conflict interpretation (the existing couplings `0.5 + rate`, `1.5 − rate` and the conflict multipliers of §10.4; no new coefficients). Before, the user model used the neutral form and only the phase read the disposition; the six-argument overload was called only by tests. The neutral disposition reproduces the old neutral numbers bit for bit. Each weight is capped at 1 so that one exchange's affect lies in [−1, 1]: with only the mean clamped, a trusting agent's surplus warmth from good exchanges absorbed a later bad one and familiarity rose on a betrayal (design choice).

**Not a second trust update.** Familiarity moves with the counted tone of exchanges; trust moves with the size of each good or bad exchange, with formation, loss, wariness and betrayal memory (§10.4). The stage reads the lesser. Running mean over all history, no recency weighting (as coded before), so a hostile history yields to sustained warmth gradually: after 50 insults familiarity stays 0 for the first 12 good exchanges, passes 0.2 after 31 and 0.6 after 122. One insult in 20 friendly exchanges takes familiarity 0.667 → 0.637. No step anywhere: one more exchange moves familiarity by at most `1.5 / (exchanges + 10)`.

**The pairs diverge** (neutral disposition, scripted exchanges):

| Case | Acquaintance | Familiarity | Trust | Stage |
|------|-------------:|------------:|------:|-------|
| The insulter: 50 insults | 0.833 | 0.000 | 0.000 | stranger |
| A warm first meeting: one good exchange | 0.091 | 0.091 | 0.526 | stranger |
| A charming person who let you down: 20 good, 1 betrayal | 0.677 | 0.637 | 0.476 | familiar |

Known well, disliked, distrusted; liked as far as one meeting allows and already trusted, barely known; liked but no longer trusted.

**Readers.** The stage tiers (user model and relationship-stage phase) read familiarity; the user-model prompt section reads both and can now say "You know sam well and dislike them." where before it could only say "stranger" (acquaintance bands below 0.2 barely / below 0.5 a little / well; familiarity bands at the stage cut points 0.2 and 0.4; all design choices). Affiliation reads neither (time since contact and negative share, §10.3).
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

A full audit of the citations in the code and in these documents was made on 2026-11-29: `2026-11-29-citation-audit.md`. It supersedes this section where they differ.

---

## 13. References

Every entry was audited on 2026-11-29; the result for each, and what was not checked, is in `2026-11-29-citation-audit.md`. Entries marked "(not checked against the source)" could not be confirmed online in that audit.

Anderson, J. R., & Schooler, L. J. (1991). Reflections of the environment in memory. *Psychological Science*, 2, 396–408.

Baker, C. L., Saxe, R., & Tenenbaum, J. B. (2009). Action understanding as inverse planning. *Cognition*, 113, 329–349.

Baumeister, R. F., & Leary, M. R. (1995). The need to belong: Desire for interpersonal attachments as a fundamental human motivation. *Psychological Bulletin*, 117, 497–529. (not checked against the source)

Blackford, J. U., Allen, A. H., Cowan, R. L., & Avery, S. N. (2013). Amygdala and hippocampus fail to habituate to faces in individuals with an inhibited temperament. *Social Cognitive and Affective Neuroscience*, 8, 143–150.

Berlyne, D. E. (1960). *Conflict, Arousal, and Curiosity*. McGraw-Hill.

Bjork, R. A., & Bjork, E. L. (1992). A new theory of disuse and an old theory of stimulus fluctuation. In *From Learning Processes to Cognitive Processes*. Erlbaum.

Bonanno, G. A., & Burton, C. L. (2013). Regulatory flexibility: An individual differences perspective on coping and emotion regulation. *Perspectives on Psychological Science*, 8, 591–612.

Bosse, T., Pontier, M., & Treur, J. (2010). A computational model based on Gross' emotion regulation theory. *Cognitive Systems Research*, 11, 211–230.

Botvinick, M. M., Braver, T. S., Barch, D. M., Carter, C. S., & Cohen, J. D. (2001). Conflict monitoring and cognitive control. *Psychological Review*, 108, 624–652.

Brosschot, J. F., Gerin, W., & Thayer, J. F. (2006). The perseverative cognition hypothesis. *Journal of Psychosomatic Research*, 60, 113–124. (not checked against the source)

Bouton, M. E. (2004). Context and behavioral processes in extinction. *Learning & Memory*, 11, 485–494. (Given from memory; not checked against the source in this revision.)

Bradbury, T. N., & Fincham, F. D. (1990). Attributions in marriage: Review and critique. *Psychological Bulletin*, 107(1), 3–33. (abstract confirmed by search, 2026-11-29)

Carver, C. S., & White, T. L. (1994). Behavioral inhibition, behavioral activation, and affective responses to impending reward and punishment: The BIS/BAS scales. *Journal of Personality and Social Psychology*, 67, 319–333.

Carver, C. S., Scheier, M. F., & Weintraub, J. K. (1989). Assessing coping strategies. *Journal of Personality and Social Psychology*, 56, 267–283. (not checked against the source)

Combs, D. R., Penn, D. L., Wicher, M., & Waldheter, E. (2007). The Ambiguous Intentions Hostility Questionnaire. *Cognitive Neuropsychiatry*, 12, 128–143.

Corr, P. J. (2004). Reinforcement sensitivity theory and personality. *Neuroscience and Biobehavioral Reviews*, 28, 317–332. (not checked against the source)

Cowan, N. (2001). The magical number 4 in short-term memory. *Behavioral and Brain Sciences*, 24, 87–114. (not checked against the source)

Ebbinghaus, H. (1885). *Über das Gedächtnis*. Duncker & Humblot. (not checked against the source)

Elliot, A. J., & Devine, P. G. (1994). On the motivational nature of cognitive dissonance. *Journal of Personality and Social Psychology*, 67, 382–394. (not checked against the source)

Epley, N., Keysar, B., Van Boven, L., & Gilovich, T. (2004). Perspective taking as egocentric anchoring and adjustment. *Journal of Personality and Social Psychology*, 87, 327–339. (not checked against the source)

Festinger, L. (1957). *A Theory of Cognitive Dissonance*. Stanford University Press. (not checked against the source)

Fleeson, W. (2001). Toward a structure- and process-integrated view of personality. *Journal of Personality and Social Psychology*, 80, 1011–1027. (not checked against the source)

Frijda, N. H. (1986). *The Emotions*. Cambridge University Press. (not checked against the source)

Gebhard, P. (2005). ALMA: a layered model of affect. *Proceedings of AAMAS 2005*.

Gilbert, D. T., & Wilson, T. D. (2007). Prospection: experiencing the future. *Science*, 317, 1351–1354.

Gray, J. A., & McNaughton, N. (2000). *The Neuropsychology of Anxiety* (2nd ed.). Oxford University Press. (not checked against the source)

Gross, J. J. (1998). The emerging field of emotion regulation. *Review of General Psychology*, 2, 271–299. (not checked against the source)

Higgins, E. T., King, G. A., & Mavin, G. H. (1982). Individual construct accessibility and subjective impressions and recall. *Journal of Personality and Social Psychology*, 43, 35–47.

Hockey, G. R. J. (1997). Compensatory control in the regulation of human performance under stress and high workload. *Biological Psychology*, 45, 73–93.

Joormann, J., & Gotlib, I. H. (2010). Emotion regulation in depression: relation to cognitive inhibition. *Cognition and Emotion*, 24, 281–298.

Kamin, L. J. (1969). Predictability, surprise, attention, and conditioning. In *Punishment and Aversive Behavior*. Appleton-Century-Crofts. (not checked against the source)

Krueger, R. F., Derringer, J., Markon, K. E., Watson, D., & Skodol, A. E. (2012). Initial construction of a maladaptive personality trait model and inventory for DSM-5. *Psychological Medicine*, 42, 1879–1890.

Larsen, R. J., & Ketelaar, T. (1991). Personality and susceptibility to positive and negative emotional states. *Journal of Personality and Social Psychology*, 61, 132–140.

Lazarus, R. S. (1991). *Emotion and Adaptation*. Oxford University Press.

Lazarus, R. S., & Folkman, S. (1984). *Stress, Appraisal, and Coping*. Springer. (not checked against the source)

Litman, J. A. (2005). Curiosity and the pleasures of learning. *Cognition and Emotion*, 19, 793–814.

Loewenstein, G. (1987). Anticipation and the valuation of delayed consumption. *The Economic Journal*, 97, 666–684. (not checked against the source)

Loewenstein, G. (1994). The psychology of curiosity. *Psychological Bulletin*, 116, 75–98.

Manning, J., et al. (2014). Personality influences temporal discounting preferences: behavioral and brain evidence. *NeuroImage*, 98, 42–49.

Mayer, R. C., Davis, J. H., & Schoorman, F. D. (1995). An integrative model of organizational trust. *Academy of Management Review*, 20, 709–734.

Mazur, J. E. (1987). An adjusting procedure for studying delayed reinforcement. In *Quantitative Analyses of Behavior, Vol. 5*. Erlbaum. (not checked against the source)

McClelland, J. L., McNaughton, B. L., & O'Reilly, R. C. (1995). Why there are complementary learning systems in the hippocampus and neocortex. *Psychological Review*, 102, 419–457.

McClelland, J. L., & Rumelhart, D. E. (1981). An interactive activation model of context effects in letter perception. *Psychological Review*, 88, 375–407. (not checked against the source)

McGaugh, J. L. (2004). The amygdala modulates the consolidation of memories of emotionally arousing experiences. *Annual Review of Neuroscience*, 27, 1–28. (not checked against the source)

Mehrabian, A. (1996). Pleasure-arousal-dominance: a general framework for describing and measuring individual differences in temperament. *Current Psychology*, 14, 261–292.

Miller, G. A. (1956). The magical number seven, plus or minus two. *Psychological Review*, 63, 81–97. (not checked against the source)

Miller, N. E. (1944). Experimental studies of conflict. In *Personality and the Behavior Disorders*. Ronald Press. (not checked against the source)

Mischel, W., & Shoda, Y. (1995). A cognitive-affective system theory of personality. *Psychological Review*, 102, 246–268.

Nolen-Hoeksema, S. (1991). Responses to depression and their effects on the duration of depressive episodes. *Journal of Abnormal Psychology*, 100, 569–582. (not checked against the source)

Ortony, A., Clore, G. L., & Collins, A. (1988). *The Cognitive Structure of Emotions*. Cambridge University Press. (not checked against the source)

Park, J. S., O'Brien, J. C., Cai, C. J., Morris, M. R., Liang, P., & Bernstein, M. S. (2023). Generative agents: interactive simulacra of human behavior. *Proceedings of UIST 2023*. (not checked against the source)

Pearl, J. (1988). *Probabilistic Reasoning in Intelligent Systems*. Morgan Kaufmann. (not checked against the source)

Perlman, D., & Oskamp, S. (1971). The effects of picture content and exposure frequency on evaluations of Negroes and whites. *Journal of Experimental Social Psychology*, 7, 503–514.

Pearce, J. M., & Hall, G. (1980). A model for Pavlovian learning. *Psychological Review*, 87, 532–552.

Pulcu, E., et al. (2014). Temporal discounting in major depressive disorder. *Psychological Medicine*, 44, 1825–1834.

Rankin, C. H., et al. (2009). Habituation revisited: an updated and revised description of the behavioral characteristics of habituation. *Neurobiology of Learning and Memory*, 92, 135–138.

Rescorla, R. A., & Wagner, A. R. (1972). A theory of Pavlovian conditioning. In *Classical Conditioning II*. Appleton-Century-Crofts. (not checked against the source)

Rempel, J. K., Ross, M., & Holmes, J. G. (2001). Trust and communicated attributions in close relationships. *Journal of Personality and Social Psychology*, 81(1), 57–64. (abstract confirmed by search, 2026-11-29)

Roseman, I. J. (1996). Appraisal determinants of emotions. *Cognition and Emotion*, 10, 241–277.

Russell, J. A. (1980). A circumplex model of affect. *Journal of Personality and Social Psychology*, 39, 1161–1178. (not checked against the source)

Scherer, K. R. (2001). Appraisal considered as a process of multilevel sequential checking. In *Appraisal Processes in Emotion*. Oxford University Press. (not checked against the source)

Sheppes, G., Scheibe, S., Suri, G., & Gross, J. J. (2011). Emotion-regulation choice. *Psychological Science*, 22, 1391–1396.

Slovic, P. (1993). Perceived risk, trust, and democracy. *Risk Analysis*, 13, 675–682.

Swap, W. C. (1977). Interpersonal attraction and repeated exposure to rewarders and punishers. *Personality and Social Psychology Bulletin*, 3, 248–251.

Sutton, R. S., & Barto, A. G. (1998). *Reinforcement Learning: An Introduction*. MIT Press. (not checked against the source)

Silvia, P. J. (2006). *Exploring the Psychology of Interest*. Oxford University Press.

Thompson, R. F., & Spencer, W. A. (1966). Habituation: a model phenomenon for the study of neuronal substrates of behavior. *Psychological Review*, 73, 16–43.

Tong, E. M. W., et al. (2010). Personality influences in appraisal–emotion relationships: The role of neuroticism. *Journal of Personality*, 78(2). Co-authors beyond the first not confirmed. (abstract confirmed by search, 2026-11-29)

Verduyn, P., & Brans, K. (2012). The relationship between extraversion, neuroticism and aspects of trait affect. *Personality and Individual Differences*, 52(6), 664–669. (abstract confirmed by search, 2026-11-29)

Widrow, B., & Hoff, M. E. (1960). Adaptive switching circuits. *IRE WESCON Convention Record*, 4, 96–104. (not checked against the source)

Zajonc, R. B. (1968). Attitudinal effects of mere exposure. *Journal of Personality and Social Psychology Monograph Supplement*, 9(2, Pt. 2), 1–27. (not checked against the source)
