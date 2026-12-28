---
layout: post
title: "Where Each Thought Belongs"
date: 2026-12-28
entry_type: note
subtype: diary
projects: [casehubio/neocortex]
tags: [generation-pipeline, bioml, mode-separation, orchestrator, architecture]
series: issue-1442-orchestrator-fresh-llms
---

# Where Each Thought Belongs

The generation pipeline has a problem that looks like a performance issue but is really a design question: when you ask an LLM to simultaneously discover what events happened, what goals were pursued, what beliefs were held, AND generate rich psychological prose for each one — in a single call — the prose comes out thin. The model is in analytical mode and narrative mode at the same time, and analytical wins. The spike we ran earlier proved this: a targeted brief about one specific event, handed to a fresh LLM with no other task, produces richer psychological annotations than the monolithic call produces for that same event buried in a list of twenty.

The question is what to do with that finding.

The obvious move is to split generation into many small calls. But "many small calls" is not an architecture — it is an observation that the monolithic call is wrong. The architecture requires deciding what each call receives, what order they run in, and what each one's brief should contain. And underneath all of that is a prior question: which content types belong in seed generation at all?

BioML has ten content types that carry psychological prose. Events are grounded in specific moments. Goals, beliefs, and fears are internal states — some period-bound, some lifelong. Reflections are meta-observations across multiple events. Relationships are arcs between people. And developmental dimensions — wounds, tensions, drives, muses — are deep patterns that only emerge from seeing the whole life.

The existing BioML spec already answered part of this. D15 says developmental dimensions are discovered by gestation from the compiled connectome graph, not generated in the seed. The spec was right: a wound is a structural pattern — which events cluster around pain, which beliefs trace back to an early loss. The graph reveals this through node co-occurrence and edge structure. An LLM reading prose can produce the obvious ones from parametric knowledge (any model knows about Darwin's religious crisis), but it misses the structural patterns.

What the spec got wrong — or rather, what it couldn't have gotten right before the spike — was D14: no psych at seed time. That constraint existed because the monolithic call couldn't do both structure and richness in one shot. The orchestrator removes that constraint. Each prose call generates one item with full psychological depth because it is not splitting attention across twenty items. So the seed can now produce events with per-participant psych, goals with period-wise evolution, beliefs grounded in specific experiences, relationships with interaction history — everything except the developmental dimensions that need the graph.

The layered structure fell out of the dependency analysis. L0 generates events — these are grounded in time and place, discoverable from passages and parametric knowledge. L1 generates goals, beliefs, and fears — these need the events from L0 as context. L2 generates reflections and relationships — these need both events and inner states to identify patterns and arcs. Each layer's discovery call identifies what exists (analytical mode); each layer's prose calls generate each item with a targeted brief (narrative mode). Mode separation is structural, not advisory.

The hardest part was reconciling this with the existing pipeline. The BioML spec's scope identification (D13) is superseded — with per-event generation, scopes are unnecessary. The seed restructure (dedup) is preserved — cross-period event overlap still needs semantic dedup. The import loop is preserved — the enriched seed feeds gestation a richer graph, but convergence still matters. The orchestrator replaces one step in the pipeline and leaves everything downstream unchanged.

Five of the eight implementation tasks are done — the foundation layer is built: data records, discovery parsers, passage routing, condensation formats, and all four brief assemblers. The remaining three tasks wire them together into the main orchestrator with concurrency and integration tests. Those are for next session.

What made this design session different from the previous attempts at this architecture was the insistence on first principles over gut feel. Each content type was placed by asking what information it needs for richness and where that information becomes available. That is a question with a checkable answer, not a judgment call. Events need participants and context — available at seed time. Developmental dimensions need graph structure — available after compilation. The boundary is not arbitrary; it is determined by what each processing stage can see.
