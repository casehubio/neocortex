---
layout: post
title: "Teaching the Compiler What a Relationship Looks Like"
date: 2027-01-02
entry_type: note
subtype: diary
projects: [casehubio/neocortex]
tags: [bioml, compiler, relationship-domain, goal-extraction, cognitive-pipeline]
---

# Teaching the Compiler What a Relationship Looks Like

The BioML compiler had a blind spot. It knew how to create edges between entities — `> friend-of darwin` produced a graph edge with a type and a target. But it never created a *memory* from that relationship. The Python extraction pipeline, by contrast, produced 26 relationship-domain memories from the same source material. Java had zero.

The root cause was straightforward: the compiler's `storePsychMemories` always routed patterns, mechanisms, and triggers to the reflection domain. Even when those psych blocks sat under a period that had explicit relationship declarations, even when they described trust dynamics or attachment patterns between two named people — reflection, every time.

## Relational context as a domain signal

The fix introduces a `relational` flag that flows through the compilation path. Two contexts set it to true: entity periods that carry inline relationships (`> friend-of darwin`), and multi-participant events (where the interaction between participants is the point). When the flag is set, patterns, mechanisms, and triggers route to the relationship domain instead of reflection. Felt stays mood. Behavioral stays experience. Those are personal states — they belong to the individual even when the context is relational.

![Relational psych routing](images/2027-01-02-relational-psych-routing.svg)

Inline relationships themselves now produce a relationship memory too — a sentence capturing who, what type, and with whom, with scope attributes linking both entities. And multi-participant events generate an interaction memory that names the participants and describes the dynamic.

The sulivan fixture went from 0 relationship memories to 10. The full Darwin engram moved 70 memories from reflection to relationship, landing at 158 relationship-domain memories.

## Cognitive periods were invisible

A separate gap: `@goal` and `@belief` blocks in BioML can carry sub-periods with events — a goal held across a timespan, with things happening within it. The compiler's `compileCognitive` method ignored the `periods()` list entirely. Those events, their psych blocks, their temporal context — all silently dropped.

The fix is four lines. Iterate `cognitive.periods()`, delegate to the existing `compilePeriod` method. The cognitive node itself stays dateless (per the metamodel's D3 decision — stances have temporal scope, not moment), but events nested within it get full MemoryScope with date attributes, developmental period, the works.

## The goal system couldn't see authored goals

The more interesting discovery was in the goal extraction pipeline. The issue called for wiring LLM-based goal recognition into the generation pipeline's gestation phase — replacing a no-op lambda with a real recognizer. But reading the code revealed something else: `BiomlCompiler` was putting authored `@goal` blocks into the COGNITIVE subgraph, while the entire goal system — `GoalRecognitionPhase`, `GoalResolutionPhase`, `CognitiveGoalOrchestrator` — looks exclusively at the GOAL subgraph. Authored goals were invisible to the BDI pipeline.

![Goal subgraph routing](images/2027-01-02-goal-subgraph-routing.svg)

The fix routes `@goal` blocks to `SubgraphTypes.GOAL` and sets the properties the goal system expects: `description`, `status`, `recognitionSource`. The LLM recognizer was already built — `LlmCognitiveGoalRecognizer` existed in mindmap-intelligence with a complete prompt and parser. It just wasn't wired in because `GenerationPipeline` had no `SessionPipeline` to give it. Adding that optional parameter and calling `setSessionPipeline` on each gestation phase connects the entire LLM-backed consolidation stack.

The recognizer's prompt now also requests four structured properties per goal — content domain, subdomain, motivation origin, and status — validated against the `GoalVocabulary` sets. `RecognizedGoal` grew from a 4-field record to 8, with a backward-compatible convenience constructor preserving every existing call site.

The real payoff is downstream. An agent with 101 classified goals in the right subgraph will produce fundamentally different behavioral synthesis than one with 10 unclassified goals the BDI pipeline can't even see.
