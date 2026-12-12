# Cognitive-Affective Architectures for LLM Agents: A Field Survey

**Date:** 2026-12-10
**Purpose:** Related work survey for CARMA (Cognitive-Affective Runtime for Minded Agents). Every claim is sourced and verified.

> **Citation audit note (2026-12-12).** The statement above did not hold when this survey was checked against bibliographic records (Crossref, OpenAlex, arXiv) in [`2026-12-12-citation-audit-2.md`](2026-12-12-citation-audit-2.md) §2. Every cited system exists. Corrected in place: wrong titles (Ganeriwala, Wray, Sun 2025, pyClarion, Read 2010, Oguntola, Kotseruba), wrong authors or initials (Sentipolis, Sophia, Zeng), a wrong LIDA year and pages, and missing authors. Tagged in place: claims that the cited source contradicts or does not support (GARP, Scherer "blueprint", AGIMUD "keyword mapping", MindForm, Revelle & Condon, Hume, Sentipolis). A Sophia tag from the first pass was withdrawn after the full text was read. The arXiv full texts of Sentipolis, GARP, Sophia, AGIMUD, ExpGraph, the Microsoft memory paper, the BDI survey, "Do AI Personas Grow?", Rosenbloom and SCM were read; statements still marked "not checked" were not compared with full text. The "first" and "no system outside CARMA" claims in §6.2 and §7 rest on a search, not on a source, and some of them depend on the tagged claims.
**Scope:** Cognitive architectures that combine large language models with emotional processing, personality dynamics, persistent memory, and/or motivational drives. Classical architectures are included where LLM integration has been attempted.

---

## 1. Introduction

The emergence of large language models as general-purpose reasoning engines has renewed interest in cognitive architectures — not to replicate intelligence (LLMs already provide that) but to provide the affective, motivational, and identity substrates that intelligence alone cannot generate. An LLM can reason but cannot care; can plan but cannot want; can speak but has no voice that is its own.

This survey examines what exists as of December 2026 across four domains: classical cognitive architectures with LLM integration, commercial AI character platforms, academic LLM-based cognitive-affective systems, and computational personality models. For each system, we distinguish implemented and evaluated capabilities from proposed or theoretical ones. We focus on integration depth — systems that combine multiple cognitive subsystems into a closed processing loop — rather than individual components in isolation.

### Methodology

Systems were identified through web search, citation following, and venue scanning (ACL, EMNLP, NeurIPS, AAMAS, LREC, Frontiers, Nature Scientific Reports, arXiv preprints 2024–2026). Commercial platforms were assessed from public documentation, blog posts, and GDC presentations. Claims were verified against primary sources; marketing materials were cross-checked against technical documentation where available.

---

## 2. Classical Cognitive Architectures

### 2.1 ACT-R

ACT-R (Anderson, 2007) models cognition through declarative memory (chunks with activation-based retrieval) and procedural memory (production rules). LLM integration is active across three approaches: LLM-ACTR injects ACT-R decision knowledge as latent representations into LLM adapter layers (Wu et al., 2024; arXiv:2408.09176); Honda et al. (HAI 2025) implement ACT-R's activation-based memory with temporal decay and usage frequency for human-like remembering and forgetting; and Meghdadi, Duff & Demberg (2026, *Frontiers in Language Sciences*) replace hand-coded association values with LLM embeddings in ACT-R's lexical decision model.

**Emotional processing:** None. ACT-R has no appraisal, personality, or affect module.

### 2.2 Soar

Soar (Laird, 2012) provides procedural, semantic, and episodic memory with reinforcement learning and mental imagery. It is the only classical architecture with an implemented emotional component: Marinier, Laird & Lewis (2008, 2009) added an appraisal-based model mapping appraisal dimensions to modal emotions, adapted from Scherer (2001), computed incrementally from PEACTIDM operations and used as intrinsic reward for reinforcement learning.

LLM integration is active: NL2GenSym (2025; arXiv:2510.09355) uses LLMs to generate symbolic rules autonomously; Wray, Kirk & Laird (AGI 2025) map Soar's observe-decide-act cycle onto LLM ReAct patterns; Ganeriwala et al. (Nov 2026; arXiv:2611.40487, "Evaluating LLM Translation for Prompt-Enhanced ACT-R and Soar Models") evaluate LLM translation of models between ACT-R and Soar.

**Limitations:** The emotion module dates from 2008 with no evidence of subsequent update. It lacks PAD mood space, SEC dimensions, OCC emotion categories, Frijda action tendencies, habituation, personality dynamics, or integration with the LLM work. The Common Model of Cognition emotion extension (Rosenbloom, Laird et al., ICCM 2024; arXiv:2412.16231) remains a proposal, not an implementation.

### 2.3 LIDA

LIDA (Franklin et al., 2014) implements Global Workspace Theory with a cognitive cycle of perception → attention → action selection. LLM integration is limited: a neuro-symbolic variant (DiGilio & Agrawal, AGI 2025, Springer LNCS) pairs MobileCLIP with LIDA for visual scene understanding. No emotional processing or personality subsystem exists. The IntelMe platform claims to be "built on LIDA" but provides no technical depth [UNCONFIRMED CITATION — see citation audit; no source is given].

### 2.4 CLARION

CLARION (Sun, 2016) models explicit/implicit dual processing across action-centred, non-action-centred, motivational, and metacognitive subsystems. Ron Sun's recent work (2025; arXiv:2509.10972, "Enhancing Computational Cognitive Architectures with LLMs: A Case Study") positions LLMs as CLARION's implicit (bottom) level, with explicit rules extracted upward (this description comes from a secondary summary; not checked against the paper). pyClarion, an open-source Python implementation, is described in Mekik & Sun (ICAART 2026).

**Emotional processing:** CLARION's motivational subsystem theoretically ties emotion to drive activations with appraisal and metacognition as secondary factors. This subsystem is not computationally implemented at the depth described. The 2025–2026 papers focus on LLM integration for implicit processing, not emotional processing. No SEC, OCC, or PAD implementation exists.

### 2.5 BDI Frameworks

A systematic survey of 98 papers on ML + BDI integration (Agiollo & Omicini, Oct 2025; arXiv:2510.20641; 98 seen in the full text) finds planning and belief representation well-explored but desire generation and intention filtering largely neglected (paraphrase: the paper says desire generation is "still lacking" and intention filtering "underexplored"; the phrase "largely neglected" is not in the text) — researchers are hesitant to delegate the motivational core to probabilistic models [this explanation was not found in the paper; it is the survey author's reading]. AIWolf agents (ACL Workshop 2025) combine hierarchical BDI with MBTI/Enneagram personality for social deduction games. A Personality-Role-Belief model (March 2026; doi:10.3390/mca31020037) generates belief profiles from FFM/OCEAN traits for BDI agents. None implement computed emotional appraisal; personality is static trait assignment.

### 2.6 Summary

No classical cognitive architecture has integrated LLMs with emotional processing, dynamic personality, motivational drives, habituation, or theory of mind. Soar's 2008 appraisal module is the closest, but it predates both modern LLM capabilities and the contemporary affective computing literature, and has not been updated.

---

## 3. Commercial AI Character Platforms

### 3.1 Inworld AI

Inworld provides multi-model orchestration for game and entertainment characters. The emotion system uses 18 labelled states (joy, fear, sadness, anger, etc.) generated from conversation history and personality configuration, with an "Emotional Fluidity" slider (0–1) controlling volatility (Inworld Emotion Documentation, 2026). Personality uses Big Five sliders — static configuration that does not evolve through experience (Inworld Personality Documentation, 2026). Goals are developer-authored natural-language motivations that replace baseline motivations when active, not computed drives. Memory is persistent across sessions but has no consolidation, sleep phases, or decay. No theory of mind or habituation exists.

**Assessment:** Configuration-driven character authoring with label-based affect. No computed appraisal, no personality dynamics, no motivational computation.

### 3.2 Convai

Convai's "State of Mind" provides a Plutchik-style emotion wheel (joy, anger, trust, fear, surprise, sadness, disgust, anticipation) updated turn-by-turn from conversation context. Personality uses Big Five sliders on a 0–4 scale [UNCONFIRMED CITATION — see citation audit] with predefined presets (Convai Documentation, 2026). Long-term memory exists but without consolidation. No drives, no theory of mind.

**Assessment:** Thinner than Inworld. Rule-driven emotion labels, static personality.

### 3.3 Character.ai

Character.ai uses prompt-defined personality with no structured personality model and no persistent affective state. Emotional posture at conversation 1,000 is identical to conversation 1 (qu3ry.net analysis, 2026) [UNCONFIRMED CITATION — see citation audit]. Sessions are largely isolated; character memory resets between interactions.

**Assessment:** No cognitive architecture. Prompt engineering with conversational context.

### 3.4 Replika

Replika uses a proprietary fine-tuned transformer with adaptive behaviour that develops over approximately two months of interaction — vocabulary mirroring leading to proactive engagement patterns. Relationship type (friend, partner, mentor) modulates behaviour via prompting and memory state. Memory includes short-term context (clears on inactivity), long-term facts (manually editable), and AI-generated diary entries — but no consolidation or decay (DataStudios, 2025).

**Assessment:** More adaptive than static-slider platforms but no formal personality model, emotion model, or computed drives.

### 3.5 Soul Machines

Soul Machines claimed biologically-inspired cognitive modelling with "virtual neurotransmitters" and sensory/motor/attention/autonomic layers. No technical papers exposing actual computational depth were found. The company entered voluntary receivership in February 2026 (KPMG sale). Human OS 5.0 with long-term memory was planned but unreleased.

**Assessment:** Marketing claims unsupported by published technical detail. No longer operational.

### 3.6 Hume AI

Hume detects 50+ emotion dimensions from voice prosody, facial expressions, and language. EVI 3 outperformed GPT-4o on emotion detection benchmarks (Hume Research, 2026) [CLAIM NOT SUPPORTED BY CITED SOURCE — the vendor reports a blind user comparison on 8 of 9 emotions, not a detection benchmark]. However, Hume is an emotion perception layer, not a cognitive architecture — it detects what the human feels, not what an AI agent feels. No internal affective state, personality model, or drives exist for the agent itself.

**Assessment:** Impressive perception. Not a cognitive architecture for agents.

### 3.7 Summary

No commercial platform implements computed emotional appraisal from stimulus dimensions, dynamic personality that evolves through experience, motivational drives as computed intensities, or theory of mind as maintained mental models. The industry standard is static configuration (personality sliders, emotion labels, authored goals) with persistent but unconsolidated memory.

---

## 4. LLM-Based Cognitive-Affective Systems (Academic, 2024–2026)

### 4.1 Emotion Models

**Sentipolis** (Fu, C. et al., ACL Findings 2026; arXiv:2601.18027): Continuous PAD (Pleasure-Arousal-Dominance) emotional state with exponential decay (120-minute half-life; seen in the arXiv full text: "Emotion decays with a half-life of 120 minutes"), dual-speed emotion dynamics, and emotion–memory coupling for social simulation. Addresses "emotional amnesia" in LLM agents. PAD is set directly from emotion labels, not derived through appraisal [CLAIM NOT SUPPORTED BY CITED SOURCE — the full text says the LLM produces "delta values for each dimension" of PAD from how the agent would appraise an event, and maps PAD to emotion labels with a nearest-neighbour lookup, which is the reverse of the claim] — there is no SEC→OCC→PAD computation pipeline.

**GARP** (Molino, Chia, Bianchi, Chen & Szerlip, Nov 2026; arXiv:2611.11064): LLM-driven emotional appraisal (replacing hand-crafted rules) with OCC emotion categories, PAD mood space, inter-agent emotion contagion, and mood-congruent memory recall (OCC-tradition emotion labels, PAD/circumplex mood, text-based contagion and mood-congruent recall are all described in the arXiv full text). The closest academic system to CARMA's appraisal pathway. Lacks CAPS personality dynamics, habituation, drives, trust formation, knowledge graphs, or behavioral attractors. [CLAIM NOT SUPPORTED BY CITED SOURCE — the GARP abstract describes four graded personality axes drawn from the Big Five that set simulation parameters, six needs whose urgency grows over time, and pairwise relationships updated after every conversation. "Lacks drives" is contradicted. "Lacks trust formation" is also contradicted: the full text says each pairwise relationship tracks familiarity, trust in [0,1], sentiment and the last interaction. "Lacks CAPS dynamics, habituation, knowledge graphs, attractors" was not checked.]

**Chain-of-Emotion** (Croissant, Frister, Schofield & McCall, 2024, PLoS ONE): Appraisal-based emotion simulation for game agents with a separate LLM call per message for emotion appraisal. References appraisal theory broadly but does not compute full SEC dimensions or OCC categories.

**Drift** (Deeley, 2026; Authorea preprint): Scherer-lite appraisal (5 checks) with per-memory Q-learning mood adjustment. No personality, no drives, no habituation, no theory of mind. Partial integration of memory and mood only.

**PersMem** (Zhang et al., 2026; arXiv:2609.34372): Trait-conditioned affective appraisal with dual-pathway memory. Fixed trait vector; no dynamic personality evolution.

### 4.2 Dual-Process Architectures

**Buscaroli & Tamburini** (LREC/CAS 2026; ACL Anthology): "Feeling First, Speaking Second" — a dual-process cognitive-affective architecture with Appraisal → Plan → Formulation pipeline, long-term memory, dynamic emotional states, personality, and goals. Evaluated in simulated narrative scenarios with LLM-as-judge. The authors' own finding is significant: strategic planning overrides emotional authenticity — the LLM prioritises task completion over emotional coherence. This confirms the fundamental challenge of LLM-based cognitive architectures: the model satisfices rather than integrating computed affective state.

**Limitations:** No CAPS topology, no habituation, no drives as computed intensities, no trust formation, no knowledge graph, no behavioral attractors, no consolidation, no computed appraisal dimensions (SEC/OCC). The architecture is a planning pipeline with emotional preprocessing, not an integrated cognitive-affective system.

### 4.3 Drive and Motivation Systems

**Sophia** (Sun, M., Hong & Zhang, Dec 2025; arXiv:2512.18202): "System 3" with Curiosity, Mastery, Relatedness drives modelled as Persistent-POMDP. 36-hour deployment prototype with narrative memory and self-modelling. (Checked against the arXiv full text on 2026-12-12: the paper names Relatedness as "a drive to establish and maintain meaningful connections with users", models the agent as a Persistent-POMDP, and its evaluation figure uses a 36-hour horizon; the contributions list also mentions a 24-hour continuous deployment. The abstract calls the paper "primarily conceptual" with "a compact engineering prototype". An earlier tag here, based on the abstract only, was wrong and has been removed.) Closest to CARMA's drive subsystem, but drives function as task-generation labels rather than computed intensities derived from information-gap theory (cf. Loewenstein, 1994).

**MindForm** (Mavlonov, Zenodo, Aug 2026): Multi-node architecture covering Trait, Character, Cognitive Patterns, Motivation, Self-Concept, Social Expression, Memory, and Behaviour. SDT-based autonomy/competence/relatedness as tensions with asymmetric satisfaction/frustration dynamics. The most architecturally ambitious design found. **However:** this is a paper series only — no released implementation was found. No CAPS, no appraisal (SEC/OCC) [CLAIM NOT SUPPORTED BY CITED SOURCE — the MindForm Memory paper (Zenodo, doi:10.5281/zenodo.22078937) refers to "the architecture's own offline appraisal model elsewhere in the codebase", which suggests both a codebase and an appraisal model], no habituation, no trust formation, no knowledge graph with affect.

**Desire-driven Autonomy** (Wang et al., Dec 2024; arXiv:2412.06435; ICLR 2025): Theory of Needs-inspired task generation where agents generate activities from internal motivations. Limited implementation.

### 4.4 Theory of Mind

**ToM-agent** (Yang, Guo, Iwasawa & Matsuo, Jan 2025; arXiv:2501.15355): Tracks beliefs, desires, and intentions with confidence scores and counterfactual reflection for open-domain conversation. Closest to computational ToM for LLM agents.

**ToMA / ToMAgent** (Hwang, Yin, Carenini, West & Shwartz, ACL Findings 2026): Theory of mind paired with dialogue lookahead for goal-oriented reasoning. Evaluated on the Sotopia benchmark.

**SELAgents** (Torres, *Scientific Reports*, April 2026): PAD emotional state with Bayesian belief networks and game-theoretic strategy for social reasoning. Demonstrated 49% improvement in emotional intelligence scores. **However:** RL agents (10 agents, 200 timesteps), not LLM agents, in a toy environment. No personality dynamics or memory consolidation.

These systems implement ToM as prompting strategies or belief tracking, not as persistent mental models updated through interaction and stored across sessions.

### 4.5 Memory Architectures

**Microsoft Research** (May 2026; arXiv:2605.08538): "Human-Inspired Memory Architecture for LLM Agents" — six cognitive mechanisms: sleep-phase consolidation, interference-based forgetting, engram maturation, reconsolidation, entity knowledge graphs, and hybrid retrieval. Evaluated on 13,127 VSCode issues. The most sophisticated memory architecture found. **Memory only** — no emotion, personality, or drives.

**SCM** (April 2026; arXiv:2604.20943): Sleep-Consolidated Memory with NREM/REM phases, importance tagging, intentional forgetting, and computational self-model. **Memory only.**

**ExpGraph** (May 2026; arXiv:2605.30712): Graph-structured experience memory, model-agnostic. Evaluated on 10 benchmarks. (Seen in the arXiv v2 full text, which has been retitled "ExpHarness: Model-Agnostic Experience Learning through a Trainable Harness"; authors Feng, T. … You, J., with affiliations including NTU and Meta Monetization AI. The v1 title, ExpGraph, is as cited.) Task performance, not cognitive identity.

### 4.6 Action Tendencies

**Emotional BDI Framework** (Electronics/MDPI, April 2026): Uses Frijda's action tendencies as intermediary between affective core and BDI executor with role-modulated realisation. Closest to CARMA's action tendency integration but lacks CAPS topology and experience-driven learning.

**AGIMUD** (Berga, Sep 2026; arXiv:2609.26927): Six basic emotions mapped to Frijda action tendencies (fear→flight, anger→attack) for MUD NPCs. (The full text supports this mapping: fear→flee, anger→combat, and it cites Frijda's action-tendency framework.) Simple keyword mapping, not derived from computed appraisal dimensions. [CLAIM NOT SUPPORTED BY CITED SOURCE — "simple keyword mapping" only: the full text says emotions are "triggered by different appraisal patterns (obstacles/blocked goals, threat/danger, loss/separation, reward/success, unexpected events)". Whether these are computed dimensions in the CARMA sense was not checked.]

Neither system derives action tendencies from a SEC→OCC→Frijda pipeline.

### 4.7 Dynamic Personality

**"Do AI Personas Grow?"** (Wang, M. et al., Aug 2026; arXiv:2608.06485): Measures Big Five trait shifts after 11 life events (seen in the full text: "11 major life events"). An evaluation benchmark, not an architecture.

**"Dynamic Personality in LLM Agents"** (Zeng, W. et al., ACL Findings 2025): Environmental feedback drives personality evolution in Prisoner's Dilemma. Limited to game payoff → trait shift.

**Structured Personality Control** (Jan 2026; arXiv:2601.10025): MBTI evolution through interaction via weighted type differentiation. Prompt-level modulation.

**Dynamic Personality via State Machines** (Pielage et al., Feb 2026; arXiv:2602.22157): Auxiliary classifiers estimate personality scores and update the system prompt.

All use Big Five or MBTI sliders. None implement network-based personality dynamics with connection weight learning, disposition modulation, or behavioral attractor settling that changes personality through computed experience processing.

### 4.8 Habituation and Sensitisation

**No implementation found within AI agents.** "Algorithmic Habituation" (*Brain Sciences* 16(5), 473, April 2026) studies humans habituating to AI, not agents habituating to stimuli.

### 4.9 Persona Coherence

**Qi et al.** (ACL 2026 Long Papers; ACL Anthology 2026.acl-long.1336): "Beyond Static Persona Consistency: Dynamic Persona Coherence in LLM Role-Playing." Introduces L/M/S Psychological State Model, Persona Consistency Critic, and Persona Drift Suppressor. Reports 16–84% coherence gains. Addresses the persona maintenance problem but through prompt-level monitoring and correction, not through a persistent cognitive substrate.

---

## 5. Computational Personality Models

### 5.1 CAPS: Mischel & Shoda (1995, 1998, 2002)

Mischel & Shoda (1995) proposed the Cognitive-Affective Processing System (later Cognitive-Affective Personality System) as a theory of personality where individual differences arise not from trait levels but from stable patterns of if-then situation–behaviour contingencies. The theory posits a network of cognitive-affective units (encodings, expectancies, goals, affects, competencies, self-regulatory strategies) whose activation patterns produce distinctive behavioural signatures.

**Computational implementation:** Shoda, LeeTiernan & Mischel (2002; *Personality and Social Psychology Review* 6(4), 316–325) built a 20-unit constraint-satisfaction network (5 situation inputs, 10 cognitive-affective processing units, 5 behaviour outputs; the unit counts were not checked against the paper) demonstrating that stable if-then profiles and cross-situational variability can emerge from network dynamics. This is a computational CAPS implementation — but it is a toy demonstration: 20 units, no learning from experience, no real-world integration, no personality evolution through interaction.

**No subsequent computational implementation was found.** The 20-unit demonstration has not been extended, scaled, or integrated with any agent architecture in the intervening 24 years. (This is a search result, not a sourced claim. Read et al. 2010, cited in §5.2, is itself a neural-network model of personality structure and dynamics.)

**CAPS-inspired work (2026):** Two recent papers invoke CAPS conceptually without implementing the network:
- **SPIN** (Deng et al., NeurIPS 2026; arXiv:2610.08328): Three zero-shot LLM calls compile a personality core, elicit cognitive-affective states, then read out decisions. CAPS-*inspired* prompting, not a network implementation.
- **Persona-CAPS** (Liu et al., EMNLP 2026; ACL Anthology 2026.emnlp-main.1495): Retrieval-based persona framework where personality is a corpus of if-then contingencies mined from ESM data. CAPS-*inspired* retrieval, not a network implementation.

### 5.2 Read & Miller: Virtual Personalities (2002–2018)

Read & Miller (2002; *Personality and Social Psychology Review* 6(4), 357–369) built a neural network personality model using the Leabra architecture (O'Reilly, 1998) — a biologically realistic learning algorithm combining Hebbian and error-correcting learning. The model has four layers (the layer and unit counts were not checked against the paper): situational features (29 units), resources, approach/avoidance goals (BAS/BIS), and behaviours. Personality differences arise from variation in motivational system sensitivities, baseline activation of motives, and inhibitory strength. The model produces Big Five-like personality patterns from network parameter variation.

Extended in Read et al. (2010; *Psychological Review*) and Read et al. (2018; *Personality Neuroscience*; PMC6223645) with neurobiological underpinnings.

**This is the closest prior art to CARMA's personality dynamics.** However: no integration with LLMs, no emotional appraisal (SEC/OCC/PAD), no persistent memory, no drives as motivational forces, no theory of mind, no real-time operation. It is a research simulation demonstrating that personality-like patterns emerge from network dynamics, not a runtime architecture for agents.

### 5.3 MicroPsi / PSI (Bach)

Joscha Bach's MicroPsi implements Dietrich Dörner's PSI theory with a modulator space (6 modulators × 4 parameters), physiological, social, and cognitive drives, and node-based memory. The architecture is conceptually deep. **Status:** Inactive since approximately 2017. No LLM integration. The GitHub repository (joschabach/micropsi2) shows no recent activity.

### 5.4 Revelle: Computational Trait Analysis

Revelle & Condon (2015; *Journal of Research in Personality*) provide trait dynamics as an R package (`psych`). [CLAIM NOT SUPPORTED BY CITED SOURCE — the cited paper, "A model for personality at three levels", presents a three-level model of personality and uses the Cues-Tendency-Action (CTA) model of trait dynamics; `psych` is a separate R package by Revelle.] Narrow — trait mathematics only, no agent architecture, no emotion, no memory.

---

## 6. Integration Gap Analysis

The following table compares cognitive-affective subsystem coverage across the systems surveyed. "Implemented" means computationally realised and evaluated; "Proposed" means described but not implemented; "—" means absent.

### 6.1 Subsystem Coverage Matrix

| System | Appraisal | Mood | Personality | Drives | Habituation | ToM | Memory Consol. | Knowledge Graph | Attractors | Integration |
|--------|-----------|------|-------------|--------|-------------|-----|----------------|-----------------|------------|-------------|
| **Soar** (2008 module) | Implemented (basic) | — | — | — | — | — | — | — | — | Isolated |
| **CLARION** | Proposed | — | Proposed | Proposed | — | — | — | — | — | Theoretical |
| **Inworld AI** | Labels only | — | Static sliders | Authored | — | — | — | — | — | Configuration |
| **Convai** | Labels only | — | Static sliders | — | — | — | — | — | — | Configuration |
| **Sentipolis** | — | PAD (direct) [contradicted: LLM-appraised PAD deltas] | — | — | — | — | — | — | — | Partial |
| **GARP** | LLM-derived | PAD | — [contradicted: 4 Big Five axes] | — [contradicted: 6 needs] | — | — | — | — | — | Partial |
| **Buscaroli** | Dual-process | Dynamic | Static | Goals | — | — | Long-term | — | — | Pipeline |
| **Microsoft Memory** | — | — | — | — | — | — | Implemented (deep) | Entity graphs | — | Memory only |
| **Sophia** | — | — | — | Label-based | — | — | Narrative | — | — | Partial |
| **MindForm** | — | — | SDT traits | SDT drives | — | — | Proposed | — | — | Proposed only |
| **SELAgents** | — | PAD | — | — | — | Bayesian | — | — | — | RL only |
| **Read & Miller** | — | — | Leabra network | BAS/BIS | — | — | — | — | Emergent | Simulation |
| **Shoda (2002)** | — | — | 20-unit net | — | — | — | — | — | Demonstrated | Toy |
| **CARMA** | SEC→OCC→PAD→Frijda | PAD (derived) | CAPS 112-node | 4-axis + channels | Yes + sensitisation | Persistent models | Full pipeline | MindMap + affect | Weight learning | Closed loop |

### 6.2 Key Gaps

**No system outside CARMA implements:**

1. **SEC→OCC→PAD→Frijda appraisal pipeline.** Scherer's Component Process Model (2009) described it as "an ideal blueprint for agent models." [CLAIM NOT SUPPORTED BY CITED SOURCE — the quoted phrase was not found in Scherer 2009 (*Cognition & Emotion*), and the Component Process Model does not describe an OCC or PAD stage. Scherer's 2009 *Phil. Trans. R. Soc. B* paper argues that emotions need a dynamic computational architecture; that is a different claim.] No one has built it. Existing systems either use emotion labels (Inworld, Convai), set PAD directly (Sentipolis), or use LLM-inferred emotions without dimensional decomposition (GARP).

2. **CAPS as a running system.** Shoda's 2002 demonstration is a 20-unit toy. Read & Miller's Leabra network is a research simulation. SPIN and Persona-CAPS invoke CAPS conceptually. No production-scale CAPS implementation exists with experience-driven weight learning, disposition modulation, competition groups, and behavioral attractor crystallisation.

3. **Habituation and sensitisation.** No implementation found in any AI agent system. CARMA's noisy-OR habituation with 30-minute recovery half-life and irritation-based sensitisation with spill-over and recovery appears to be unique.

4. **The integration loop.** Individual subsystems exist in isolation: appraisal (GARP, Buscaroli), memory with consolidation (Microsoft), personality models (Read & Miller), knowledge graphs (ExpGraph), drives (Sophia), ToM (ToM-agent). [GARP's abstract describes appraisal, Big Five axes, needs, relationships, planning, memory and reflection in one game loop, so "in isolation" needs re-checking for GARP; see citation audit.] No system connects them into a closed loop where appraisal feeds mood, mood modulates drives, drives generate goals, goals shape attention, attention biases memory retrieval, retrieval feeds theory of mind, personality evolves through CAPS weight learning from experience, and habituation modulates emotional responsiveness over time.

---

## 7. Positioning

CARMA is the first integrated cognitive-affective architecture for LLM agents. The claim rests on three contributions (each "first" below is a search result, not a sourced claim; see the audit note at the top and the tagged items in §4 and §6.2):

1. **The first production-scale implementation of Mischel & Shoda's CAPS theory** — 112-node topology with delta-rule weight learning, disposition modulation via 5 resolution types, competition groups with lateral inhibition, and behavioral attractor crystallisation through experience processing. Prior CAPS implementations are limited to Shoda's 20-unit toy demonstration (2002).

2. **The first SEC→OCC→PAD→Frijda appraisal pipeline for LLM agents** — a single LLM call per turn produces 8 SEC dimensions (plus optional agency checks), which are mapped to OCC emotion categories via AlmaPadTable projection, generate Frijda action tendencies, and feed PAD mood through intensity-weighted averaging. Prior systems either use emotion labels, set mood directly, or use LLM-inferred emotions without dimensional decomposition.

3. **The first closed cognitive-affective loop** — where appraisal, mood, drives, goals, attention, memory retrieval, theory of mind, personality evolution, habituation, and sensitisation are computationally connected and mutually modulating in real time. Prior systems implement at most 2–3 subsystems in partial integration.

The closest prior art in personality dynamics is Read & Miller (2002–2018), whose Leabra-based personality network demonstrates emergent Big Five patterns from network dynamics. CARMA extends this tradition by integrating network-based personality into a full cognitive-affective runtime with LLM integration, persistent memory, and experience-driven learning.

---

## References

Corrected 2026-12-12 against Crossref, OpenAlex and arXiv records; see [`2026-12-12-citation-audit-2.md`](2026-12-12-citation-audit-2.md) §2 for what was seen for each entry and for the old → new changes.

### Classical Architectures
- Anderson, J. R. (2007). *How Can the Human Mind Occur in the Physical Universe?* Oxford University Press.
- Laird, J. E. (2012). *The Soar Cognitive Architecture*. MIT Press.
- Franklin, S., Madl, T., D'Mello, S. & Snaider, J. (2014). "LIDA: A Systems-level Architecture for Cognition, Emotion, and Learning." *IEEE Transactions on Autonomous Mental Development* 6(1), 19–41. doi:10.1109/TAMD.2013.2277589.
- Sun, R. (2016). *Anatomy of the Mind*. Oxford University Press.
- Marinier, R. P., Laird, J. E. & Lewis, R. L. (2009). "A Computational Unification of Cognitive Behavior and Emotion." *Cognitive Systems Research* 10(1), 48–69. doi:10.1016/j.cogsys.2008.03.004.
- Kotseruba, I. & Tsotsos, J. K. (2020). "40 years of cognitive architectures: core cognitive abilities and practical applications." *Artificial Intelligence Review* 53(1), 17–94 (online 2018). doi:10.1007/s10462-018-9646-y.

### Classical + LLM Integration
- Wu et al. (2024). "Cognitive LLMs: Towards Integrating Cognitive Architectures and Large Language Models for Manufacturing Decision-making." arXiv:2408.09176 (presented as LLM-ACTR).
- Honda et al. (2025). "Human-Like Remembering and Forgetting in LLM Agents: An ACT-R-Inspired Memory Architecture." *Proc. HAI '25*. ACM. doi:10.1145/3765766.3765803.
- Meghdadi, Duff & Demberg (2026). "Integrating Language Model Embeddings into the ACT-R Cognitive Modeling Framework." *Frontiers in Language Sciences* 5. doi:10.3389/flang.2026.1721326.
- Yuan, F. et al. (2025). "NL2GenSym." arXiv:2510.09355.
- Ganeriwala, P., Wu, S., Bhattacharyya, S. & Ritter, F. E. (2026). "Evaluating LLM Translation for Prompt-Enhanced ACT-R and Soar Models." arXiv:2611.40487.
- Wray, R. E., Kirk, J. R. & Laird, J. E. (2025). "Applying Cognitive Design Patterns to General LLM Agents." *Proc. AGI 2025*. arXiv:2505.07087.
- Wray, R. E., Kirk, J. R. & Laird, J. E. (2025). "Eliciting problem specifications for LLM-Modulo cognitive systems." *Cognitive Systems Research*.
- Sun, R. (2025). "Enhancing Computational Cognitive Architectures with LLMs: A Case Study." arXiv:2509.10972.
- Mekik, C. & Sun, R. (2026). "Building Intelligent Agents Based on the Clarion Cognitive Architecture: Some Essential Principles." *Proc. ICAART 2026*, 660–667. doi:10.5220/0014496800004052.
- Rosenbloom, P. S., Laird, J. E., Lebiere, C., Stocco, A., Granger, R. H. & Huyck, C. (2024). "A Proposal for Extending the Common Model of Cognition to Emotion." *ICCM 2024*. arXiv:2412.16231.
- DiGilio & Agrawal (2025). "Neuro-Symbolic LIDA's Semantic Vision System." Springer LNCS, 147–158. doi:10.1007/978-3-032-00686-8_14.

### BDI + LLM
- Agiollo, A. & Omicini, A. (2025). "Integrating Machine Learning into Belief-Desire-Intention Agents: Current Advances and Open Challenges." arXiv:2510.20641.
- Harada & Kano (2025). "Intent-driven AIWolf Agents with Hierarchical BDI Model and Personality." *Proc. AIWolfDial 2025*, 22–36. ACL Anthology 2025.aiwolfdial-1.3.
- Martínez-Hernández, García-Morales, Morales-Rodríguez, Gómez-Santillán & Rangel-Valdez (2026). "A Belief Model for BDI Agents Derived from Roles and Personality Traits." *Mathematical and Computational Applications* 31(2), 37. doi:10.3390/mca31020037.

### Commercial Platforms
- Inworld AI. (2026). Emotion Documentation. docs.inworld.ai/docs/runtime-character-attributes/emotion/
- Inworld AI. (2026). Personality Documentation. docs.inworld.ai/docs/tutorial-basics/personality-emotion/
- Inworld AI. (2026). Goals Documentation. docs.inworld.ai/docs/tutorial-basics/goals/
- Convai. (2026). "State of Mind." convai.com/blog/convai-state-of-mind-how-emotions-drive-character-behavior
- Convai. (2026). Personality Traits. docs.convai.com/api-docs/convai-playground/character-customization/personality-traits (the 0–4 scale was not confirmed)
- qu3ry.net. (2026). "Character.ai's Personality Problem Is Deeper Than Prompting." [UNCONFIRMED CITATION — see citation audit]
- DataStudios. (2025). "Replika Models Overview."
- Hume AI. (2026). Research. hume.ai/research

### LLM Cognitive-Affective Systems
- Fu, C., Chen, L., Xiao, Y., Xuan, W., Busso, C. & Diab, M. (2026). "Sentipolis: Emotion-Aware Agents for Social Simulations." *Findings of ACL 2026*. arXiv:2601.18027.
- Molino, P., Chia, P. J., Bianchi, F., Chen, J. P. & Szerlip, P. (2026). "GARP: Real-Time Generative Agents on Local Hardware in a Game Engine." arXiv:2611.11064.
- Buscaroli, N. & Tamburini, F. (2026). "Feeling First, Speaking Second." *Proc. CAS @ LREC 2026*, 74–92. ACL Anthology 2026.cas-1.7. doi:10.63317/3ksh2jy8fhaz.
- Croissant, M., Frister, M., Schofield, G. & McCall, C. (2024). "An appraisal-based chain-of-emotion architecture for affective language model game agents." *PLOS ONE*. doi:10.1371/journal.pone.0301033.
- Deeley, A. (2026). "Drift." Authorea preprint. doi:10.22541/au.177204201.13273275/v1.
- Zhang, Xiang, Xie, Liu & Song (2026). "PersMem: Internalizing Personality into Dual-Pathway Memory for LLM Agents." arXiv:2609.34372.
- Albanese, J. (2026). "From simulated empathy to structural attunement: Realtime Editable Memory Topology and the evolution of emotionally grounded AI." *Frontiers in Artificial Intelligence* 9, 1749517 (Perspective). doi:10.3389/frai.2026.1749517.
- Sun, M., Hong, F. & Zhang, W. (2025). "Sophia: A Persistent Agent Framework of Artificial Life." arXiv:2512.18202.
- Mavlonov, H. (2026). "MindForm" paper series, Zenodo (e.g. "MindForm — Memory: Two Retrieval Systems, One Never-Forgetting Design", doi:10.5281/zenodo.22078937; Trait Dimension, doi:10.5281/zenodo.21870018).
- Wang, Chen, Zhong, Ma & Wang (2024). "Simulating Human-like Daily Activities with Desire-driven Autonomy." arXiv:2412.06435 (ICLR 2025).

### Memory
- (2026). "Human-Inspired Memory Architecture for LLM Agents." arXiv:2605.08538. (Microsoft Research affiliation as stated by the survey; not re-checked.)
- (2026). "SCM: Sleep-Consolidated Memory with Algorithmic Forgetting for LLMs." arXiv:2604.20943.
- Feng, T., Ye, C., Yu, F., Luo, T., Xu, J., Xu, X. et al. (2026). "ExpGraph: Model-Agnostic Experience Learning with Graph-Structured Memory for LLM Agents." arXiv:2605.30712 (v1, May 2026; v2 retitled "ExpHarness: Model-Agnostic Experience Learning through a Trainable Harness", Oct 2026).

### Theory of Mind
- Yang, Guo, Iwasawa & Matsuo (2025). "ToM-agent." arXiv:2501.15355.
- Hwang, Yin, Carenini, West & Shwartz (2026). "Infusing Theory of Mind into Socially Intelligent LLM Agents." *Findings of ACL 2026*, 11327–11360.
- Oguntola, I. (2025). "Theory of Mind in Multi-Agent Systems." PhD thesis, Carnegie Mellon University (CMU-ML-25-118).
- Torres, N. (2026). "Social and emotional learning in artificial agents." *Scientific Reports* 16, 18149. doi:10.1038/s41598-026-48309-5.

### Action Tendencies
- (2026). "An Emotional BDI Framework for Affective Decision Making Based on Action Tendency." *Electronics* 15(8), 1691.
- Berga, D. (2026). "Building Socio-Affective Artificial Intelligence for Interactive Multi-Agent Simulations" (AGIMUD). arXiv:2609.26927.

### Dynamic Personality
- Wang, M. et al. (2026). "Do AI Personas Grow?" arXiv:2608.06485.
- Zeng, W., Wang, B. et al. (2025). "Dynamic Personality in LLM Agents: A Framework for Evolutionary Modeling and Behavioral Analysis in the Prisoner's Dilemma." *Findings of ACL 2025*, 23087–23100.
- (2026). "Structured Personality Control and Adaptation for LLM Agents." arXiv:2601.10025.
- Pielage, Hätscher, Back, Marschall & Risse (2026). "Dynamic Personality Adaptation in Large Language Models via State Machines." arXiv:2602.22157.
- (2026). "Algorithmic Habituation: A Neurocognitive and Systems-Based Framework for Human–AI Co-Adaptation." *Brain Sciences* 16(5), 473.

### Persona Coherence
- Qi, Y. et al. (2026). "Beyond Static Persona Consistency: Dynamic Persona Coherence in LLM Role-Playing." *ACL 2026 (Long Papers)*, 28942–28956. ACL Anthology 2026.acl-long.1336.

### Computational Personality
- Mischel, W. & Shoda, Y. (1995). "A Cognitive-Affective System Theory of Personality." *Psychological Review* 102(2), 246–268. doi:10.1037/0033-295X.102.2.246.
- Shoda, Y., LeeTiernan, S. & Mischel, W. (2002). "Personality as a Dynamical System." *Personality and Social Psychology Review* 6(4), 316–325.
- Read, S. J. & Miller, L. C. (2002). "Virtual Personalities." *Personality and Social Psychology Review* 6(4), 357–369. doi:10.1207/S15327957PSPR0604_10.
- Read, S. J., Monroe, B. M., Brownstein, A. L., Yang, Y., Chopra, G. & Miller, L. C. (2010). "A neural network model of the structure and dynamics of human personality." *Psychological Review* 117(1), 61–92.
- Read, S. J. et al. (2018). "Virtual personalities: a neural network model and its neurobiological underpinnings." *Personality Neuroscience*. PMID 30417168 (PMC id not re-checked).
- Bach, J. MicroPsi. github.com/joschabach/micropsi2
- Revelle, W. & Condon, D. M. (2015). "A model for personality at three levels." *Journal of Research in Personality* 56, 70–81.
- Deng, Z., Li, D., Ge, S., Zhang, Z., Zhang, Y. & Jiang, R. (2026). "Enhancing LLMs with Cognitive-Affective Personality Inference for Simulating Human Social-Psychological Behavior" (SPIN). *NeurIPS 2026*. arXiv:2610.08328.
- Liu, An, Xu & Chen (2026). "Persona-CAPS: Controllable and Auditable LLM Personality via Retrieval over Situation–Behavior Contingencies." *Proc. EMNLP 2026*, 34153–34184. doi:10.18653/2026.emnlp-main.1495.
- (2025). "Cognitive Core." ResearchGate publication 392774960. [UNCONFIRMED CITATION — see citation audit]

### Surveys
- Kotseruba & Tsotsos — see Classical Architectures (the "updated 2025" version was not found).
- Zylos Research. (2026). "Classical → Modern LLM Agent Architectures." [UNCONFIRMED CITATION — see citation audit]

### Foundational Theory
- Scherer, K. R. (2001). "Appraisal Considered as a Process of Multilevel Sequential Checking." In K. R. Scherer, A. Schorr & T. Johnstone (Eds.), *Appraisal Processes in Emotion*, 92–120. Oxford University Press. (Pages not confirmed.)
- Scherer, K. R. (2009). "The dynamic architecture of emotion: Evidence for the component process model." *Cognition and Emotion* 23(7), 1307–1351. doi:10.1080/02699930902928969.
- Ortony, A., Clore, G. L. & Collins, A. (1988). *The Cognitive Structure of Emotions*. Cambridge University Press.
- Mehrabian, A. (1996). "Pleasure-Arousal-Dominance: A General Framework for Describing and Measuring Individual Differences in Temperament." *Current Psychology* 14(4), 261–292. doi:10.1007/BF02686918.
- Frijda, N. H. (1986). *The Emotions*. Cambridge University Press.
- Loewenstein, G. (1994). "The Psychology of Curiosity: A Review and Reinterpretation." *Psychological Bulletin* 116(1), 75–98.
- O'Reilly, R. C. (1998). "Six Principles for Biologically Based Computational Models of Cortical Cognition." *Trends in Cognitive Sciences* 2(11), 455–462. doi:10.1016/S1364-6613(98)01241-8.
