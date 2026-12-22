# Decisions — the cognitive TCK as a grid (#1411)

Design: `docs/specs/issue-1411-constructs-audit/2026-12-22-cognitive-tck-grid-design.md`.
All seventeen were reached in discussion, with no written exploration, so each is marked `quick`. D1 to D12 used no outside search; D13 followed the reading recorded in `docs/research/2026-12-22-citation-audit-3.md`. D11, D12, D16 and D17 followed a reading of the code named in their sources; D17 also rests on a check of the account and on one model call, both recorded in `cognitive-tck/NOTES.md` (2026-12-22).

## D1: The unit is one moment with one golden

**Choice:** An entry is one character at one moment, with a golden written by hand before any run: the brief the model would ideally be told, the psyche that should result (as directions), and the response.
**Alternatives:**
- Composite entries like GB-001 to GB-004 only — each holds several things and asks for an unprompted act, so a failure cannot be traced to one link.
- Long transcripts scored for quality — needs a model judge, which has failed in this project.
**Rationale:** A failure has to name the link that broke. One thing held, one moment, is the smallest unit that can do that.
**Trade-offs:** Many more entries, each showing little by itself. GB-001 to GB-004 are kept as composites at the far corner.
**Sources:** `cognitive-tck/GB-001.yaml` to `GB-004.yaml` (constructs audit: 34 items over four entries); the single-moment targets of the wacky-manor demo (`docs/eval/golden-prose-20261030/methodology.md` in that repository).
**Exploration:** quick
**Status:** captured

## D2: Coverage is a grid taken from the engine's own models and behaviours

**Choice:** Rows come from the rationale document's mechanisms and the provenance register's terms, crossed with what flips, how many things are held, what is asked, setting, check and model. A scene is one sample of a cell.
**Alternatives:**
- A hand-picked list of scenes — no denominator, and open to picking what works.
- One world with one cast — everything rests on one wording.
**Rationale:** A reviewer asks how many cases exist, how many were run and how they were chosen. Only an enumerated source answers that.
**Trade-offs:** The grid is far larger than can be run; it has to be sampled, and the sampling rule stated.
**Sources:** `docs/research/2026-11-28-cognitive-model-rationale.md` (sections 2 to 11); `docs/research/provenance-register.yaml`.
**Exploration:** quick
**Status:** captured

## D3: One fixed sequence of arms and checks per cell, cheapest first

**Choice:** Six, in order: B psyche by hand (no calls), C prompt against brief (no calls), A pure brief, P plain history, D engine prompt to the model, E the model also reads the moment.
**Alternatives:**
- Briefed and emergent only, as today — the emergent arm has a stand-in at the reading step and is never shown the moment, so only "psyche to response" has been run.
- Internal assertions only — shows the arithmetic, not that a model follows it.
**Rationale:** Each step isolates one or two of the six links from moment to response, so an outcome names where it broke.
**Trade-offs:** Up to 200 calls a cell, a model and a word order when every arm is run.
**Depends on:** D1
**Sources:** `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/ScriptedSeams.java`, `Engine.java`.
**Exploration:** quick
**Status:** captured

## D4: The measure is a pair and a counted word; prose and internal values are kept and read

**Choice:** Two forms differing in one stored thing; the reply ends in one of a few fixed words, which is counted. The prose and the engine's internal values are stored beside each reply and read by a person. No model judges a reply.
**Alternatives:**
- A model judge scoring the prose — how the wacky-manor targets were checked; failed here (protocol 36.9 to 38.1, 44.7).
- The counted word alone, as today — throws away what the reply and the psyche show.
**Rationale:** The pair cancels what the model already knows. The word gives a number without a judge. The prose and values say why.
**Trade-offs:** A forced word is crude, and a person reading unblinded is not evidence; blind readers are needed on a sample before publication.
**Sources:** `cognitive-tck/README.md` ("Rules that do not bend").
**Exploration:** quick
**Status:** captured

## D5: The engine is primed with what happened, never with what it means

**Choice:** A cell's past goes into the engine as events with the feeling they carried at the time. A sentence that states a trait, a disposition or a present feeling is brief, and stays out of the engine.
**Alternatives:**
- Prime with the brief's own sentences — the engine arm would then be the briefed arm.
**Rationale:** Both arms get the same person; the test is whether the engine gets from the past to the state.
**Trade-offs:** Needs a line drawn for each entry between event and reading; the emergent lint already refuses authored prose on character nodes.
**Sources:** `CLAUDE.md` (Critical Gotchas, character drives); `cognitive-tck/README.md` (two kinds of character).
**Exploration:** quick
**Status:** captured; tightened by D11 (the past is given as what happened only; how it felt is derived)

## D6: Setting and cast are an axis; nothing replaces the seed house

**Choice:** Three settings: the seed house (W and mara, as now), plain everyday settings, and the house of a hidden-role game in the Traitors format. Proposed default: the game house is the held-out setting.
**Alternatives:**
- Move everything to the game — rests on one wording and discards the results there are.
- Everyday settings only — leaves out the world the engine's social parts were built for.
**Rationale:** A behaviour that holds in one setting and not another is about wording. A setting never run during development is what answers "built against its own tests".
**Trade-offs:** Three casts to write and keep. Whether the game house is the held-out one or a development one is the owner's call (`docs/HANDOVER.md` section 8 thread 1 names it as where emergence is to be proved).
**Sources:** `docs/HANDOVER.md` section 8; `cognitive-tck/characters/W.yaml`.
**Exploration:** quick
**Status:** captured; the held-out setting is replaced by D10
**Amended:** the settings are a range, chosen to differ on stated dimensions: company (alone, one other, a group); tie (stranger, colleague, friend, kin); who has say over whom (nobody, they over me, I over them); what is at stake; whether anything is hidden; how long the shared past is. The range includes a workplace team, a circle of friends and a family outing as well as people who work alone and the game house. The first draft's everyday settings were almost all people working alone, which suits the tiers with one person and one event and left ties between people to the game alone. Family and friendship scenes carry strong defaults in a model (people are kind to their children, friends forgive), so the rule for the game's roles holds there too: a cell whose golden is what anyone would do shows nothing.

## D7: Additions for outside review

**Choice:** A plain-history arm (the same past as raw text, no psyche); held-out cells; a basis label on every golden, using the register's labels; counts with intervals and the analysis stated first; blind readers on a sample; each composite predicted from its parts before it is run.
**Alternatives:**
- Pass or fail on twenty replies, as today — some of hundreds of cells pass by chance, and nothing shows the engine does better than the raw past.
**Rationale:** These are the questions a reviewer would put first. The plain-history arm is also where the claim lives: the engine should pull ahead only as time, accumulation and the number of things held grow.
**Trade-offs:** More calls a cell; unsourced goldens need human answers to the same items before a paper can lean on them.
**Depends on:** D3, D6
**Sources:** `docs/research/provenance-register.yaml` (284 terms; 207 unsourced, counted 2026-12-22); `cognitive-tck/README.md` ("What a paper would still need").
**Exploration:** quick
**Status:** captured; held-out cells are replaced by D10

## D8: The game's own words may be used

**Choice:** No real contestants and no real episodes. The format's vocabulary is allowed; a few cells are run in two wordings (the format's and plain ones) to measure whether it matters.
**Alternatives:**
- Never name the format — buys little, since the structure is recognisable under any words, and makes the prompts stranger.
**Rationale:** The model knows the rules, not the cast. In a pair, what it knows is the same in both forms: it can hide a difference, not make one.
**Trade-offs:** A cell whose golden is what the role alone predicts shows nothing; the role label may overpower the make-up, which a pair shows as no difference.
**Depends on:** D4, D6
**Sources:** wacky-manor `docs/eval/layer-b-eval-2026-10-14/RESULTS.md` (a known character overpowering its make-up).
**Exploration:** quick
**Status:** captured

## D9: A cell opens only when the cells it is built from hold

**Choice:** Start with one model, one behaviour, one thing held and a feeling asked; turn one axis at a time. Where a golden and a design value disagree, the term goes through the provenance process; no number is tuned.
**Alternatives:**
- Run the whole grid at once — failures at the top cannot be read.
**Rationale:** The same reason as D1, applied to the order of work.
**Trade-offs:** Slow to reach the composites that matter most to the product.
**Depends on:** D1, D2
**Sources:** `cognitive-tck/README.md` ("Levels"); `CLAUDE.md` (Provenance of Cognitive Rules and Constants).
**Exploration:** quick
**Status:** captured

## D10: Generality is shown by first runs on new batches, not by one held-out setting

**Choice:** The kit keeps growing in batches of new situations and new people. Each case's first result, against an engine that has never been run on it, is recorded with the engine's commit and is never overwritten. The share of a new batch that passes at its first run is the measure of generality, reported for every batch. A fix made after a failure is stated as a general rule and is confirmed on cases written after it, not on the case that failed. No setting is withheld; the game house is developed on like the others.
**Alternatives:**
- One setting held out, as in D6 and D7 — it answers the question once; after the first look and the first fix it is spent.
- Growth without a first-run record — a case that fails, is fixed and then shows as a pass is a larger set to build against, which is the complaint itself.
**Rationale:** "Built against its own tests" is true of any engine developed with a test kit. What answers it is how the engine does on cases it has not met. A growing kit supplies those without end, provided the first meeting is what is counted.
**Trade-offs:** Cases written by someone who knows the engine lean towards what it can do. Batches are therefore drawn from the grid by a rule stated first, with settings and people not used before; cases from someone who has not seen the engine, or from published vignettes, would be stronger still. No number of cases shows the engine is universal: the claim is "held at first run on this many new settings and people". It is still a claim about following our goldens, not about people.
**Depends on:** D2, D9
**Sources:** `cognitive-tck/README.md` ("Rules that do not bend": only a model reads a situation; a result's entry is not edited); `cognitive-tck/TODO.md` (the census of mechanical code that decides what a situation means, M1).
**Exploration:** quick
**Status:** captured

## D11: The engine writes its own memories by one rule; nothing remembered is authored

**Choice:** An engine change is allowed when it is a rule that applies the same to any person and any event. Nothing in the engine, the kit's host or a character file carries knowledge of a kind of person or a kind of situation, and no remembered text is hand-written, slot-filled or scripted. A past is given as events only: when, what happened and who was there, as an onlooker would put it. Each event is put through the engine at its time, and the engine records it by one rule: the event as given, with what was felt at it taken from that moment's appraisal. The same writer serves a past given at the start and an event met during a test. A fixed record structure, and a fixed sentence that states a value the engine computed, count as rules and not as templates.
**Alternatives:**
- Prime with hand-written memories that carry a hand-set feeling (D5 as first written; the kit's `EnginePrompt` today) — the author's words and reading become the character's memory, so the engine's arm is partly briefed.
- A model writes each memory in the character's own words — no template, but a model call for every event, and a no-call arm would need a scripted stand-in for it. To be tried as a cell of its own (the same past stored as given, or in the character's words) before it is adopted.
- Seed from the experience-to-behaviour catalogue (`FormativeExperience`) — its entries are clinical patterns tied to situation types, with optional prose templates: a briefed route, not one for an emergent character.
**Rationale:** If a memory is authored, a pass shows only that an author can brief through the memory store. One writer that knows nothing of content is what lets a new person or a new situation be given to the engine unchanged (D10).
**Trade-offs:** The engine has no such writer today. A host stores the text, and an ordinary event is stored with no feeling: `ExperienceEvents.toMemoryInput` sets pleasure, arousal and dominance only for a formative experience, which requires a catalogue entry and situation types, while the gut-feeling step keeps only memories that have a pleasure value. Cells about the past cannot be run by this rule until the writer exists. A distant past put through the engine at its date has to survive years of simulated forgetting, which is a test of its own. The emergent results of GB-001 and GB-002 were obtained with seven hand-written memory lines (`EnginePrompt.SITS`); they stand as recorded and are to be labelled so. Not yet surveyed: every other place that writes a memory or a node's text, and who composes it.
**Depends on:** D5, D10
**Sources:** `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/EnginePrompt.java` and `Engine.java` (`exchange`); `memory-api/src/main/java/io/casehub/neocortex/memory/experience/ExperienceEvents.java`, `ExperienceEvent.java`, `FormativeExperience.java`; `memory-api/src/main/java/io/casehub/neocortex/memory/mood/MoodEvents.java`; `cognition/src/main/java/io/casehub/neocortex/cognition/gut/GutFeelingParticipant.java` (the query and the pleasure filter); `docs/guides/contributor-guide.md` (Experience-to-Behaviour Catalogue; Agent Memory Event Streams).
**Exploration:** quick
**Status:** captured

## D12: Three kinds of engine change, each found by its own check; emphasis is measured, not judged

**Choice:** A fault is placed before it is fixed. (1) Propagation: a value the engine holds does not reach a later step or the prompt; found by arms B and C, no calls. (2) Composition: the value is in the prompt as a number, out of order or buried among the rest; found by C, then D. (3) Emphasis: the prompt says it plainly and the model still does not act on it; found by A against D. Emphasis is changed only for (3). For each facet a pair flips that facet alone: arm A gives what the model can show when told plainly, arm D what survives the engine's wording. An emphasis change is a rule over a facet for every character, never over a situation; it is written with its prediction before the run, stops when D reaches A, and is confirmed at first run on new cases (D10). D above A, or a control cell moving, is too much. It is recorded for each model as `own experiment`.
**Alternatives:**
- Raise a facet until the failing cell passes — tuning to the test, and it hides a propagation or composition fault under a louder prompt.
- No emphasis changes at all — a facet a model under-reads then has no effect, and the engine's arm fails for a reason that is not the engine's psychology.
**Rationale:** What a facet is worth in a reply depends on the reader as well as on the value held. That is a fact about the model, not about minds, so it is measured against the brief arm and kept apart from the psychological terms, which are never fitted.
**Trade-offs:** Emphasis that suits a small model may overdrive a large one, so emphasis and results are per model. A change to how the prompt is composed can move other facets: check C is rerun for every entry (no calls), the model arms for a stated sample. A facet that arm A cannot show cannot be judged in arm D with that question.
**Depends on:** D3, D4, D10
**Sources:** the constructs audit's counts for GB-001 to GB-004 (34 items: 14 with a place that nothing filled, 8 said as a number, 6 held and not said); `cognitive-tck/results.yaml` (emergent GB-001 and GB-002: the small model fails, the two larger pass); `CLAUDE.md` (provenance labels; never tune a number to make a test pass).
**Exploration:** quick
**Status:** captured

## D13: The kit shows how far the architecture takes each model class; every difficulty is an ordered scale

**Choice:** The purpose is to show that the architecture takes a model to its present ceiling, and to use the result to direct further work. It is not to solve what models cannot yet do. Three comparisons carry it, on the same model and the same moment: the hand-written brief (arm A) is what the model can show when told plainly; the engine's prompt (arms D and E) against A is the architecture's shortfall; the engine against plain history (arm P) is what the architecture adds. Cells are ordered on scales: how fine a distinction in the reading, how many things held at once, how many characters kept apart, how small a difference in make-up, how long a span. For each step the kit reports the lowest model class at which it holds, for each role (the model that reads the moment, the model that writes the reply), including "none yet". A step no current model passes stays in the kit, including one that fails with the hand-written brief. A failure is read as a ceiling only when an easier step on the same scale passes on that model and the no-call checks show the engine's own values are right; otherwise the item is suspect. Which steps get calls is chosen from measured data (where a model's readings fall, which distinctions it holds on repeats), with most calls near each class's edge.
**Alternatives:**
- Leave out what a model cannot resolve — loses the cells that locate the ceiling; what one class cannot resolve another may.
- Run every region derived from the code (103,680 for the reading alone) — a model's readings reach few of them (273 of 51,840 in 1,704 stored readings from the small model), so most calls would teach nothing.
- Aim at matching people — needs human reference data the project does not hold; the claim here is about the architecture and the model.
**Rationale:** A fail has three possible owners: the engine, the model, the item. The arms separate the first two on one model; the scale separates the third, because a hard step is only believed when the easier ones below it pass. Fidelity differs by model class, so one figure for "the model" would be wrong for all of them.
**Trade-offs:** Results are per class and per role, so every class is a run of its own. "The right architecture" cannot be shown without other architectures to compare; what can be shown is that this one reaches the told-plainly ceiling on stated steps and adds to plain history on stated steps. When both arms saturate (every reply one way) the comparison says nothing, so the kit needs steps hard enough that the strongest class does not pass them all: at present all four entries pass on the two larger classes. Nothing here says how people respond.
**Depends on:** D2, D3, D9, D12
**Sources:** `docs/specs/issue-1411-constructs-audit/2026-12-22-engine-inventory.md` sections 6.2, 6.7 and 13; `cognitive-tck/results.yaml` (the engine's prompt fails on the small model and passes on the two larger; the strongest class not yet run); `docs/research/2026-12-22-citation-audit-3.md` source 1 (read in full: paired comparisons that change one thing, effect size beside rank agreement, variance between characters against variance within one, limits stated).
**Exploration:** quick
**Status:** captured

## D14: Ceilings are found from the bottom up, for each role; the strongest class comes last

**Choice:** Harder briefed steps are added on each scale until sonnet stops and then until opus stops, so the three classes in hand are parted from each other and from the small one. A class that has failed a scale is not run on that scale's harder steps, bar an occasional check. For now a class is also not run on a cell that the class below it passes: each cell is run from the smallest class up and stops at the first pass. A cell skipped this way is recorded as not run, never as passed. A later sweep runs the skipped cells, to catch a stronger model doing worse than a weaker one. The strongest class is run only after that, on the steps opus fails or leaves unclear and a few below them as controls. A ceiling is recorded for each role: the model that reads the moment, the model that writes the reply, and each of the engine's other model steps.
**Alternatives:**
- Run the strongest class now on the four entries (240 calls) — sonnet and opus pass all four, so it would pass too; the calls part nothing.
- One ceiling per model class — the cognitive system is several model calls, and a host may give each a different class; one figure hides which role needs the stronger model.
**Rationale:** The kit cannot yet tell sonnet from opus on anything: all their cells are at the top. Where each class stops when briefed is the result with the most use: it is the public test's content, it says which class a role needs, and it gives the engine's arm a ceiling to be measured against on each class.
**Trade-offs:** Stopping at the first pass rests on an assumption that nothing here has tested: that a stronger class passes what a weaker one passes. Until the sweep is run the table has gaps above each first pass, and one published study of smaller open models found the larger ones exaggerating more (citation audit 3, source 1). The harder steps have to be written before any class can fail them, and a step is only believed when the easier ones on its scale pass. Results for a role through the engine wait on real model clients for the engine's seams, which are scripted stand-ins today. The strongest class's ceiling is known last.
**Depends on:** D9, D13
**Sources:** `cognitive-tck/FINDINGS.md` (briefed GB-003: small model 4, sonnet 18, opus 20; sonnet and opus do not differ on any of the four entries); `cognitive-tck/roles.yaml` (one role today, `character`; the engine's seams scripted); `cognitive-tck/TODO.md` (the items on level 3 entries, on a model for each of the engine's seams, and on which model each role needs).
**Exploration:** quick
**Status:** captured

## D15: The game is a demonstration; its requirements are a named slice of the kit, proven first

**Choice:** A whole hidden-role game is played by emergent characters once four things hold on the model class used for each role. (1) The behaviours the game needs are a named list of the kit's rows, derived from the game's rules: each event the rules produce, for each role, and what a character has to do in it. (2) Each holds through the engine at or near the mark its hand-written brief sets. (3) The cast is no larger than the number of characters that class keeps apart, as the kit measures it. (4) The game's host runs end to end on scripted stand-ins and passes its flow checks before any model call. A short game comes first, with predictions written before it. The game is a demonstration, meant to be fun and to draw attention; the kit stays the evidence. Stated generally: what an application needs is written as a list of the kit's rows with a model class and a cast size, and the kit proves it.
**Alternatives:**
- Play the game when the kit feels far enough along — a poor game then says nothing about which part failed.
- Make the game the proof — it has no brief to compare against and no counted measure, and a result in one setting may be about that setting's wording (D6).
- Wait for the whole kit to hold — the game needs a slice of it; waiting for every row delays the game for behaviours it never uses.
**Rationale:** A kit of this kind exists to prove that an implementation meets stated requirements. Naming the game's requirements turns "good enough" into a list that can be checked, sets the cast size and the model class for each role from measurement, and lets a failed game be traced to a row.
**Trade-offs:** The list is derived from the game's rules by argument, so it can miss a behaviour; whatever a played game shows was missing goes back to the kit as a new row. Rows that hold one at a time do not show that they compose over days with several people: only the game and the multi-agent work (#1420) show that. The kit's rows are not chosen to suit the game, which remains one setting among several.
**Depends on:** D6, D13, D14
**Sources:** issue #1419 (the requirements written out); `docs/HANDOVER.md` section 8, threads 1 and 6; `cognitive-tck/TODO.md` (Q5, telling characters apart; Q21, what the game is and where its host lives).
**Exploration:** quick
**Status:** captured

## D16: The kit reaches every model through the platform's agent provider

**Choice:** The kit's own client (`RealModel`, a hand-written call of the Claude Code command line) is replaced by the platform's `AgentProvider` (`casehub-platform-agent-api`), for the character's reply and for the engine's model steps alike. Which model serves which role, pooling, and when a session is cleared are stated in `agent-config.yaml`. Every trial starts from nothing: a pooled session cleared on every call, which re-uses the running process and is the fast route (a single-shot call where no pool is configured). What is cleared is the conversation; whatever the backend loads when it starts stays, which is why the token check below is kept. The kit keeps one check of its own: it stores the token counts each call returns and refuses a run in which the input exceeds what the prompt accounts for.
**Alternatives:**
- Write a direct client in the kit — duplicates what the platform already has (backends for several makers, sampling settings, token counts, pools, rate limits), against the rule that work goes in the repository that owns it.
- Keep the kit's command and add options to it — mends one maker's route only, and leaves the kit on a different route from the engine it tests.
**Rationale:** The engine under test already reaches models through this interface (`cognition/pom.xml` depends on the agent API; the consolidation phases use `SessionPipeline`), so the kit was the odd one out. One route gives other makers' models, stated sampling settings and token counts on every result, and turns the table of role against model class (D14) into configuration.
**Trade-offs:** This does not by itself give a clean call to a Claude model. The platform's `claude` backend is the same command line run as a subprocess, from the JVM's working directory; it passes on the system prompt and the model but not the sampling settings (`ClaudeAgentClient`, lines 163 to 190). What it adds to a call has not been measured. A clean call needs either the platform's direct backend (`AnthropicNativeChatModel`, which needs an API key) or a change to the `claude` backend, made in the platform for every consumer. A session that keeps its conversation would be a second memory beside the engine's and would hide whether the engine's memory works, so no pool that keeps turns is used for a character. The kit takes on a dependency it did not have, and the stored results were obtained on the old route.
**Depends on:** D14
**Sources:** platform `agent-api` (`AgentProvider`, `AgentSessionConfig`, `ModelParameters`, `AgentInvocationResult`); platform `agent-claude-core` (`ClaudeAgentClient`); platform `docs/guides/consumer-guide.md` (Agent infrastructure; pool configuration and clearing policies); `cognition/pom.xml`; `cognitive-tck/NOTES.md` 2026-12-22 (the one-call measurement).
**Exploration:** quick
**Status:** captured

## D17: Claude models are reached on Vertex AI, with the machine's Google credentials

**Choice:** For Claude models the kit's route is Anthropic on Google Vertex AI. It signs in with the machine's Google application default credentials; the project and region come from the platform's agent configuration (`vendor: vertex`). No Anthropic API key is used. The call the kit needs is a direct one to the Messages API on Vertex: the system prompt and the user message the kit wrote, and nothing else.
**Alternatives:**
- An Anthropic API key with the platform's direct Anthropic client — no key is held for this work.
- The logged-in Claude Code account — the route on which a two-letter prompt was charged as 71,894 input tokens.
**Rationale:** It is the account this work is billed on, and the platform already knows the vendor: its agent configuration takes a `vertex` provider and its catalogue lists Claude models on Vertex (platform issue #376).
**Measured:** One call, 2026-12-22, on the owner's go-ahead: the Messages API on Vertex called directly (Anthropic Python client 1.11.0), a one-letter system prompt and a one-letter message. `claude-haiku-4-5` answered as `claude-haiku-4-5-20251001`: 9 input tokens, 46 output, no cache written or read. The same two letters through the command line had been charged as 71,894 input tokens. `claude-haiku-5-5` was not found on the account, in its configured region or the global one.
**Trade-offs:** Choosing Vertex does not by itself give a clean call. The platform's Vertex route today is the Claude command line started with Vertex settings (`ClaudeVertexBackendFactory` sets three environment variables for the subprocess): it changes who is billed, not what is sent. A clean call needs a backend in the platform that calls the Messages API on Vertex directly. The agent provider's only Claude backend (`ClaudeAgentProvider`) uses the library that starts the command line; the library that calls the maker directly is used only on the platform's chat-model route. A direct call is stateless at the model's interface, so the kit's own call for a reply starts from nothing when it is made as one call. That does not cover the engine's own steps: they reach the model through sessions, which are conversations whatever the backend, and eleven of them never clear theirs (engine inventory, section 4.3); the clearing of D16 is still needed there. The small model the account answers to is Haiku 4.5, and the middle and large classes are likewise served in earlier versions than the 5.5 models of the stored results (known for the account; shown by a call for the small class only). So results on this route are new results on named models. No stored result can be one side of a comparison with them: both sides of every comparison are run on one route and one model. Nothing about the newest models can be claimed from this account until it serves them. The platform builds against the Anthropic Java client (`anthropic-java-client-okhttp` 2.40.1) and has a direct client that takes an API key only (`AnthropicNativeChatModel`); it has no Vertex one. The client library publishes a Vertex module at that same version (`anthropic-java-vertex` 2.40.1, seen on Maven Central 2026-12-22), which the platform does not yet build against. That is platform work, not kit work. Token counting is refused on the account used here (an organisation rule on which models may be called), so what a model was sent can only be read from each call's own usage record, after the call. Which names the account answers to for the middle and large classes is not established, and cannot be read from a list: the platform's catalogue lists Opus 5, Sonnet 5 and Haiku 4.5 on Vertex and the kit's results were recorded on the 5.5 models, but model lists for Vertex are not reliable, and a request that names a model wrongly can be answered as a quota error (known from earlier use of the account; not reproduced in this work). So neither a list nor a quota error is evidence of what the account serves or of quota being spent; only a call that answers is, and the name the reply carries is the one recorded. A run stops at a quota error and reports it as a possible wrong name; it is not retried. The machine's agent configuration names one region; whether the newer models are served in a single region or only from the global one was not checked by a call. Someone else running the public test uses whatever route they have: the kit's check is on the token counts, not on the vendor.
**Depends on:** D16
**Sources:** platform `docs/specs/issue-376-gcp-adc-vertex/2026-09-21-gcp-adc-vertex-transport-design.md`; platform `agent-claude` (`ClaudeVertexBackendFactory`); platform `llm-config-vertex` (`VertexClient`); platform `agent-claude-core` (`AnthropicNativeChatModel`); platform `pom.xml` line 298 and `platform/src/main/resources/models/seed-catalog.yaml` (Anthropic via Vertex AI); platform `agent-claude-core` (`ClaudeAgentClient`, `ClaudeAgentProvider`) and `agent-claude` (`ClaudeBeans`, lines 101 to 112); the shape of the machine's agent configuration, values not read; a check of the account and one model call on 2026-12-22 (`cognitive-tck/NOTES.md`).
**Exploration:** quick
**Status:** captured
